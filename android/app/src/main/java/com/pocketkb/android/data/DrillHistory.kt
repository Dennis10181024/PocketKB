package com.pocketkb.android.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pocketkb.android.core.ChatMessage
import com.pocketkb.android.core.ChatRole
import com.pocketkb.android.core.DrillAnalytics
import com.pocketkb.android.core.DrillOutcome
import com.pocketkb.android.core.SafetyLevel
import com.pocketkb.android.core.PackObject
import com.pocketkb.android.core.parsePackJson
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "drill_sessions")
data class DrillSessionEntity(
    @PrimaryKey val id: String,
    val scenarioId: String,
    val scenarioTitle: String,
    val category: String,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val outcome: String = DrillOutcome.CONTINUE.name,
    val finalSafety: String = SafetyLevel.MEDIUM.name,
    val finalStep: Int = 1,
    val totalSteps: Int = 6,
    val userTurns: Int = 0,
    val userWordCount: Int = 0,
    val timeoutCount: Int = 0,
    val fatalErrorCount: Int = 0,
)

@Entity(
    tableName = "drill_messages",
    foreignKeys = [
        ForeignKey(
            entity = DrillSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class DrillMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,
    val content: String,
    val timestampMs: Long,
    val safety: String?,
    val progressDelta: Int?,
    val outcome: String?,
    val judgeReason: String?,
)

@Entity(tableName = "drill_turns", primaryKeys = ["sessionId", "ordinal"])
data class DrillTurnEntity(val sessionId: String, val ordinal: Int, val json: String)

@Entity(tableName = "choice_resume")
data class ChoiceResumeEntity(@PrimaryKey val slot: Int = 1, val scenarioId: String, val payload: String)

@Dao
interface DrillHistoryDao {
    @Query("SELECT * FROM choice_resume WHERE slot = 1")
    suspend fun choiceResume(): ChoiceResumeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveChoice(row: ChoiceResumeEntity)

    @Query("DELETE FROM choice_resume WHERE slot = 1")
    suspend fun clearChoice()

    @Transaction
    suspend fun persistChoice(
        resume: ChoiceResumeEntity, sessionId: String, turnJson: String?, summary: DrillSessionEntity? = null,
        openingRows: List<String> = emptyList(),
    ) {
        openingRows.forEach { appendChoiceTurn(sessionId, it) }
        if (turnJson != null) appendChoiceTurn(sessionId, turnJson)
        if (summary != null) upsertChoiceSession(summary)
        saveChoice(resume)
    }

    @Transaction
    suspend fun exitChoice(sessionId: String, turnJson: String?, summary: DrillSessionEntity? = null) {
        if (turnJson != null) appendChoiceTurn(sessionId, turnJson)
        if (summary != null) upsertChoiceSession(summary)
        clearChoice()
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTurn(turn: DrillTurnEntity)

    @Query("SELECT COALESCE(MAX(ordinal), 0) + 1 FROM drill_turns WHERE sessionId = :id")
    suspend fun nextChoiceOrdinal(id: String): Int

    @Transaction
    suspend fun appendChoiceTurn(id: String, json: String) {
        insertTurn(DrillTurnEntity(id, nextChoiceOrdinal(id), json))
    }

    @Query("SELECT json FROM drill_turns WHERE sessionId = :id ORDER BY ordinal")
    suspend fun researchTurns(id: String): List<String>

    @Query("SELECT DISTINCT t.sessionId FROM drill_turns t WHERE NOT EXISTS (SELECT 1 FROM drill_sessions s WHERE s.id = t.sessionId)")
    suspend fun sessionsMissingSummary(): List<String>

    @Upsert
    suspend fun upsertChoiceSession(session: DrillSessionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecoveredChoiceSession(session: DrillSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: DrillSessionEntity)

    @Update
    suspend fun updateSession(session: DrillSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: DrillMessageEntity)

    @Query("SELECT * FROM drill_sessions ORDER BY startedAtMs DESC LIMIT :limit")
    fun recentSessions(limit: Int = 20): Flow<List<DrillSessionEntity>>

    @Query("SELECT * FROM drill_messages WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    suspend fun messagesForSession(sessionId: String): List<DrillMessageEntity>

    @Query("SELECT * FROM drill_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun sessionById(sessionId: String): DrillSessionEntity?

    @Query("SELECT * FROM drill_sessions ORDER BY startedAtMs, id")
    suspend fun archiveSessions(): List<DrillSessionEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM drill_sessions) OR EXISTS(SELECT 1 FROM drill_turns) OR EXISTS(SELECT 1 FROM choice_resume)")
    fun hasArchiveRows(): Flow<Boolean>

    @Query("SELECT * FROM drill_turns ORDER BY sessionId, ordinal")
    suspend fun archiveTurns(): List<DrillTurnEntity>

    @Query("SELECT * FROM drill_messages ORDER BY sessionId, timestampMs, id")
    suspend fun archiveMessages(): List<DrillMessageEntity>

    @Transaction
    suspend fun archiveSnapshot() = DrillSnapshot(archiveSessions(), archiveTurns(), archiveMessages(), choiceResume())

    @Query("DELETE FROM drill_turns")
    suspend fun deleteResearchRows()

    @Query("DELETE FROM drill_sessions")
    suspend fun deleteSessionsAndMessages()

    @Transaction
    suspend fun clearExported(snapshot: DrillSnapshot) {
        check(snapshot == archiveSnapshot()) { "History changed since export" }
        deleteResearchRows()
        clearChoice()
        deleteSessionsAndMessages()
        check(archiveSnapshot() == DrillSnapshot(emptyList(), emptyList(), emptyList(), null))
    }
}

@Database(
    entities = [DrillSessionEntity::class, DrillMessageEntity::class, DrillTurnEntity::class, ChoiceResumeEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class PocketKbDatabase : RoomDatabase() {
    abstract fun drillHistoryDao(): DrillHistoryDao

    companion object {
        @Volatile private var instance: PocketKbDatabase? = null

        fun get(context: Context): PocketKbDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PocketKbDatabase::class.java,
                    "pocketkb_android.db",
                ).addMigrations(object : Migration(1, 2) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS drill_turns (sessionId TEXT NOT NULL, ordinal INTEGER NOT NULL, json TEXT NOT NULL, PRIMARY KEY(sessionId, ordinal))")
                    }
                }, object : Migration(2, 3) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS choice_resume (slot INTEGER NOT NULL, scenarioId TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(slot))")
                    }
                }).build().also { instance = it }
            }
        }
    }
}

internal const val CHOICE_HISTORY = "CHOICE"

private fun parseTurn(json: String): PackObject? = runCatching { parsePackJson(json) }.getOrNull()

internal fun choiceSessionSummary(
    id: String, scenarioId: String, title: String, rows: List<PackObject>,
    startedAtMs: Long? = null, endedAtMs: Long? = null, outcome: String? = null, totalSteps: Int? = null,
): DrillSessionEntity {
    fun isAnswer(row: PackObject) = row["inputSource"] == "choice" &&
        row["decisionId"] is String && row["optionId"] is String && row["eventType"] == null
    val choices = rows.filter(::isAnswer)
    val timestamps = choices.mapNotNull { (it["bufferEndedAtMs"] as? Number)?.toLong()?.takeIf { time -> time > 0L } }
    val last = rows.lastOrNull {
        isAnswer(it) || it["ending"] == "EXITED" ||
            (it["inputSource"] == null && it["retryFrom"] is Map<*, *>)
    }
    val result = outcome ?: if (last?.get("ending") == "EXITED") "EXITED"
        else (last?.get("ending") as? Map<*, *>)?.get("type") as? String ?: "CONTINUE"
    return DrillSessionEntity(
        id = id, scenarioId = scenarioId, scenarioTitle = title, category = CHOICE_HISTORY,
        startedAtMs = startedAtMs ?: timestamps.firstOrNull() ?: 0L,
        endedAtMs = if (result == "CONTINUE") null else endedAtMs ?: timestamps.lastOrNull() ?: 0L,
        outcome = result, finalStep = choices.size, totalSteps = totalSteps ?: choices.size,
        userTurns = choices.size, fatalErrorCount = choices.count { it["fatal"] == true },
    )
}

class DrillHistoryRepository(
    private val dao: DrillHistoryDao,
) {
    fun recentSessions(): Flow<List<DrillSessionEntity>> = dao.recentSessions()
    suspend fun messagesForSession(id: String): List<DrillMessageEntity> = dao.messagesForSession(id)
    suspend fun appendResearchTurn(id: String, ordinal: Int, json: String) = dao.insertTurn(DrillTurnEntity(id, ordinal, json))
    suspend fun backfillChoiceSessions(titles: Map<String, String>) {
        for (id in dao.sessionsMissingSummary()) {
            val rows = dao.researchTurns(id).mapNotNull(::parseTurn)
            val scenario = rows.firstNotNullOfOrNull {
                if (it["inputSource"] == "choice") it["scenarioId"] as? String else null
            } ?: continue
            dao.insertRecoveredChoiceSession(choiceSessionSummary(id, scenario, titles[scenario] ?: scenario, rows))
        }
    }

    suspend fun choiceScore(id: String): Int? = dao.researchTurns(id).asReversed().firstNotNullOfOrNull {
        ((parseTurn(it)?.get("score") as? Map<*, *>)?.get("total") as? Number)?.toInt()
    }

    suspend fun exportResearch(id: String): String = dao.researchTurns(id).joinToString("\n", postfix = "\n")

    suspend fun startSession(
        id: String,
        scenarioId: String,
        scenarioTitle: String,
        category: String,
        totalSteps: Int,
    ) {
        dao.insertSession(
            DrillSessionEntity(
                id = id,
                scenarioId = scenarioId,
                scenarioTitle = scenarioTitle,
                category = category,
                startedAtMs = System.currentTimeMillis(),
                totalSteps = totalSteps,
            ),
        )
    }

    suspend fun appendMessage(sessionId: String, message: ChatMessage) {
        dao.insertMessage(
            DrillMessageEntity(
                id = message.id,
                sessionId = sessionId,
                role = message.role.name,
                content = ResearchPrivacy.scrub(message.content),
                timestampMs = message.timestampMs,
                safety = message.judgeMetadata?.safety?.name,
                progressDelta = message.judgeMetadata?.progressDelta,
                outcome = message.judgeMetadata?.outcome?.name,
                judgeReason = message.judgeMetadata?.reason?.let(ResearchPrivacy::scrub),
            ),
        )
    }

    suspend fun finishSession(
        sessionId: String,
        finalStep: Int,
        totalSteps: Int,
        finalSafety: SafetyLevel,
        outcome: DrillOutcome,
        messages: List<ChatMessage>,
    ) {
        val existing = dao.sessionById(sessionId) ?: return
        val analytics = calculateAnalytics(messages, finalStep, totalSteps, finalSafety, outcome)
        dao.updateSession(
            existing.copy(
                endedAtMs = System.currentTimeMillis(),
                outcome = analytics.outcome.name,
                finalSafety = analytics.finalSafety.name,
                finalStep = finalStep,
                totalSteps = totalSteps,
                userTurns = analytics.turns,
                userWordCount = analytics.userWordCount,
                timeoutCount = analytics.timeoutCount,
                fatalErrorCount = analytics.fatalErrorCount,
            ),
        )
    }

    fun calculateAnalytics(
        messages: List<ChatMessage>,
        finalStep: Int,
        totalSteps: Int,
        finalSafety: SafetyLevel,
        outcome: DrillOutcome,
    ): DrillAnalytics {
        val userMessages = messages.filter { it.role == ChatRole.USER }
        val timeouts = messages.count { it.judgeMetadata?.outcome == DrillOutcome.TIMEOUT }
        val fatal = messages.count { it.judgeMetadata?.outcome == DrillOutcome.FAILED }
        val userWordCount = userMessages.sumOf { countWords(it.content) }
        return DrillAnalytics(
            turns = userMessages.size,
            userWordCount = userWordCount,
            timeoutCount = timeouts,
            fatalErrorCount = fatal,
            completionRate = finalStep.toDouble() / totalSteps.coerceAtLeast(1).toDouble(),
            finalSafety = finalSafety,
            outcome = outcome,
        )
    }

    private fun countWords(text: String): Int {
        val cjkCount = text.count { it.code in 0x4E00..0x9FFF }
        val latinWords = Regex("""[A-Za-z0-9]+""").findAll(text).count()
        return cjkCount + latinWords
    }
}
