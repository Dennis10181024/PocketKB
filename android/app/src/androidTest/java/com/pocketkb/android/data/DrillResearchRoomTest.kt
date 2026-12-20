package com.pocketkb.android.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketkb.android.ai.choicePerformanceReport
import com.pocketkb.android.core.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class DrillResearchRoomTest {
    @Test fun zipPairsEveryAttemptAndRefusesStaleClear() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, PocketKbDatabase::class.java).build()
        try {
            val dao = database.drillHistoryDao()
            for (i in 1..21) {
                val id = "same-$i"
                dao.insertSession(DrillSessionEntity(id, "drill_fire_dorm", "宿舍火災", "CHOICE", i.toLong()))
                val row = JSONObject().put("sessionId", id).put("attempt", 1)
                    .put("eventType", "coach_feedback").put("reason", "原因$i").put("ttftMs", i)
                dao.appendChoiceTurn(id, row.toString())
                if (i == 1) dao.appendChoiceTurn(id, """{"sessionId":"same-1","attempt":2,"retryFrom":{"revision":1}}""")
            }
            dao.saveChoice(ChoiceResumeEntity(scenarioId = "drill_fire_dorm",
                payload = """{"id":"same-21","digest":"example","data":{"private":"unrevealed"}}"""))
            dao.insertSession(DrillSessionEntity("old","../old","舊版","legacy",22L))
            dao.insertMessage(DrillMessageEntity("a","old","USER","舊訊息",1,null,null,null,null))
            val snapshot = dao.archiveSnapshot()
            val buffer = java.io.ByteArrayOutputStream()
            snapshot.writeZip(buffer, "test") { rows ->
                choicePerformanceReport("X","Y","15",35, 10, 5,"test",1,"fake",null,rows).json().toString()
            }
            val files = mutableMapOf<String, ByteArray>()
            java.util.zip.ZipInputStream(buffer.toByteArray().inputStream()).use { zip ->
                while (true) {
                    val path = zip.nextEntry?.name ?: break
                    check(".." !in path && !path.startsWith("/") && path !in files)
                    files[path] = zip.readBytes()
                }
            }
            assertEquals(45, files.size)
            val manifest = JSONObject(files.getValue("manifest.json").decodeToString())
            assertEquals(22,manifest.getJSONArray("sessions").length())
            val entries = manifest.getJSONArray("files")
            assertEquals(44, entries.length())
            for (n in 0 until entries.length()) {
                val item = entries.getJSONObject(n)
                val bytes = files.getValue(item.getString("path"))
                assertEquals(item.getInt("bytes"),bytes.size)
                val body = bytes.decodeToString()
                check("unrevealed" !in body)
                val id = item.getString("sessionId")
                if (item.getString("kind") == "choice") {
                    val lines = body.trim().lines().map { JSONObject(it) }
                    check(lines.all { it.getString("sessionId") == id })
                    if (id == "same-1") assertEquals(2, lines.last().getInt("attempt"))
                    if (id == "old") assertEquals("舊訊息", lines.single().getString("content"))
                } else {
                    check("原因" !in body && "sessionId" !in body)
                    val results = JSONObject(body).getJSONArray("responses")
                    if (id != "old") assertEquals(id.substringAfter("-").toInt(),results.getJSONObject(0).getInt("ttftMs"))
                }
            }
            dao.appendChoiceTurn("same-1", """{"sessionId":"same-1","eventType":"coach_feedback_late"}""")
            check(runCatching { dao.clearExported(snapshot) }.isFailure)
            val updated = dao.archiveSnapshot()
            assertEquals(22, updated.sessions.size)
            dao.clearExported(updated)
            check(dao.archiveSnapshot().sessionIds.isEmpty())
            check(dao.choiceResume() == null)
            dao.insertSession(DrillSessionEntity("new","drill_fire_dorm","新一場","CHOICE",30))
            assertEquals(listOf("new"), dao.archiveSnapshot().sessionIds)
        } finally { database.close() }
    }

    @Test fun legacyChoiceRowsRecoverOnceAndOnlyPerformanceOmitsPlayerText() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, PocketKbDatabase::class.java).build()
        try {
            val dao = database.drillHistoryDao()
            val history = DrillHistoryRepository(dao)
            val id = "legacy-choice"
            val rows = listOf(
                """{"sessionId":"legacy-choice","inputSource":"choice","scenarioId":"drill_fire_dorm","decisionId":"door","optionId":"close","bufferEndedAtMs":100}""",
                """{"sessionId":"legacy-choice","inputSource":"choice","eventType":"coach_feedback","decisionId":"door","optionId":"close","reason":"測試理由","response":"測試回饋","requestId":"opaque-coach","ttftMs":140}""",
                """{"sessionId":"legacy-choice","inputSource":"choice","scenarioId":"drill_fire_dorm","decisionId":"rescue","optionId":"answer","bufferEndedAtMs":300,"ending":{"type":"SAFE_RESCUE"},"score":{"total":100}}""",
                """{"sessionId":"legacy-choice","inputSource":"choice","eventType":"coach_feedback_late","requestId":"opaque-coach","modelAnswer":"測試遲到回覆","totalMs":350}""",
                """{"sessionId":"legacy-choice","eventType":"rag_qa","requestId":"opaque-rag","question":"測試問題","modelAnswer":"測試問答回覆","totalMs":400}""",
            )
            rows.forEach { dao.appendChoiceTurn(id, it) }
            dao.appendChoiceTurn("legacy-chat", """{"turn":1}""")
            assertEquals(emptyList<DrillSessionEntity>(), history.recentSessions().first())
            val titles = mapOf("drill_fire_dorm" to "宿舍火災")
            repeat(2) { history.backfillChoiceSessions(titles) }
            val saved = history.recentSessions().first().single()
            assertEquals("宿舍火災", saved.scenarioTitle)
            assertEquals(CHOICE_HISTORY, saved.category)
            assertEquals(100L, saved.startedAtMs)
            assertEquals(300L, saved.endedAtMs)
            assertEquals("SAFE_RESCUE", saved.outcome)
            assertEquals(2, saved.userTurns)
            assertEquals(100, history.choiceScore(id))
            dao.upsertChoiceSession(saved.copy(outcome = "CONTINUE", endedAtMs = null))
            history.backfillChoiceSessions(titles)
            assertEquals("CONTINUE", dao.sessionById(id)?.outcome)

            assertEquals(rows.joinToString("\n", postfix = "\n"), history.exportResearch(id))
            val performance = choicePerformanceReport("Fixture", "Test", "15", 35,
                8_000L, 4_000L, "0.1.3", 4, "Gemma", null, dao.researchTurns(id)).json().toString()
            val responses = JSONObject(performance).getJSONArray("responses")
            assertEquals(3, responses.length())
            assertEquals(140.0, responses.getJSONObject(0).getDouble("ttftMs"), 0.0)
            for (key in listOf("sessionId", "requestId", "reason", "question", "response", "modelAnswer")) {
                check("\"$key\"" !in performance)
            }
            for (value in listOf(id, "opaque-coach", "opaque-rag", "測試理由", "測試回饋", "測試問題", "測試遲到回覆", "測試問答回覆")) {
                check(value !in performance)
            }
            assertEquals(rows, dao.researchTurns(id))
        } finally {
            database.close()
        }
    }

    @Test fun retryWithoutChoiceSourceReopensRecoveredSummary() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, PocketKbDatabase::class.java).build()
        try {
            val dao = database.drillHistoryDao()
            val history = DrillHistoryRepository(dao)
            val id = "retry-legacy-choice"
            dao.appendChoiceTurn(id, """{"inputSource":"choice","scenarioId":"drill_fire_dorm","decisionId":"door","optionId":"bad","ending":{"type":"CRITICAL_FAILURE"},"score":{"total":5}}""")
            dao.appendChoiceTurn(id, """{"scenarioId":"drill_fire_dorm","attempt":2,"retryFrom":{"attempt":1,"decisionId":"door"}}""")
            history.backfillChoiceSessions(emptyMap())
            val saved = history.recentSessions().first().single()
            assertEquals(0L, saved.startedAtMs)
            assertEquals("CONTINUE", saved.outcome)
            assertEquals(null, saved.endedAtMs)
            assertEquals(1, saved.userTurns)
            assertEquals(5, history.choiceScore(id))
        } finally {
            database.close()
        }
    }

    @Test fun questionAndRetryBothRemainInExport() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, PocketKbDatabase::class.java).build()
        try {
            val dao = database.drillHistoryDao()
            val session = "dorm-replay"
            val resume = ChoiceResumeEntity(scenarioId = "drill_fire_dorm", payload = "end")
            dao.persistChoice(resume, session, """{"eventType":"choice"}""")
            dao.appendChoiceTurn(session, """{"eventType":"rag_qa"}""")
            dao.persistChoice(resume.copy(payload = "retry"), session, """{"eventType":"retry"}""")
            dao.exitChoice(session, """{"eventType":"exit"}""")
            assertEquals(listOf("choice", "rag_qa", "retry", "exit"),
                dao.researchTurns(session).map { JSONObject(it).getString("eventType") })
            assertEquals(null, dao.choiceResume())
        } finally {
            database.close()
        }
    }

    @Test fun exportsOnlyRequestedSessionInTurnOrder() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, PocketKbDatabase::class.java).build()
        try {
            val history = DrillHistoryRepository(database.drillHistoryDao())
            history.appendResearchTurn("test-session", 2, """{"turn":2,"fallbackReason":null}""")
            history.appendResearchTurn("other-session", 1, """{"turn":1,"fallbackReason":"NOT_CONFIGURED"}""")
            history.appendResearchTurn("test-session", 1, """{"turn":1,"fallbackReason":"TURN_TIMEOUT"}""")
            val turns = history.exportResearch("test-session").lineSequence().filter { it.isNotBlank() }
                .map(::JSONObject).toList()
            assertEquals(listOf(1, 2), turns.map { it.getInt("turn") })
            assertEquals("TURN_TIMEOUT", turns.first().getString("fallbackReason"))
        } finally {
            database.close()
        }
    }
}
