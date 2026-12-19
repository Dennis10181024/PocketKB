package com.pocketkb.android.data

import androidx.test.platform.app.InstrumentationRegistry
import com.pocketkb.android.ai.choicePerformanceReport
import com.pocketkb.android.core.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class ChoiceHistoryUpgradeTest {
    @Test fun choiceRowsSurviveInPlaceUpgrade() = runBlocking<Unit> {
        val arguments = InstrumentationRegistry.getArguments()
        val phase = arguments.getString("historyUpgrade")
        assumeTrue(phase == "seed" || phase == "verify")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dao = PocketKbDatabase.get(context).drillHistoryDao()
        val id = "upgrade-fixture-${arguments.getString("historyUpgradeFrom", "legacy")}"
        val rows = listOf(
            """{"sessionId":"$id","scenarioId":"drill_fire_dorm","inputSource":"choice","decisionId":"door","optionId":"close_warn","bufferEndedAtMs":1800000000000,"ending":{"type":"SAFE_RESCUE"},"score":{"total":100}}""",
            """{"sessionId":"$id","eventType":"coach_feedback","requestId":"coach-fixture","reason":"測試理由","response":"測試回饋","ttftMs":120}""",
            """{"sessionId":"$id","eventType":"coach_feedback_late","requestId":"coach-fixture","modelAnswer":"測試遲到回覆"}""",
            """{"sessionId":"$id","eventType":"rag_qa","requestId":"rag-fixture","question":"測試問題","modelAnswer":"測試問答回覆"}""",
        )
        if (phase == "seed") {
            assertEquals(null, dao.sessionById(id))
            assertEquals(emptyList<String>(), dao.researchTurns(id))
            rows.forEach { dao.appendChoiceTurn(id, it) }
        } else {
            assertEquals(rows, dao.researchTurns(id))
            val history = DrillHistoryRepository(dao)
            repeat(2) { history.backfillChoiceSessions(mapOf("drill_fire_dorm" to "宿舍火災")) }
            val summary = history.recentSessions().first().single { it.id == id }
            assertEquals("SAFE_RESCUE", summary.outcome)
            assertEquals(1, summary.userTurns)
            assertEquals(100, history.choiceScore(id))
            assertEquals(rows.joinToString("\n", postfix = "\n"), history.exportResearch(id))
            val performance = choicePerformanceReport("Fixture", "Test", "15", 35,
                8_000L, 4_000L, "0.1.3", 4, "Gemma", null, dao.researchTurns(id)).json().toString()
            for (key in listOf("sessionId", "requestId", "reason", "question", "response", "modelAnswer")) {
                check("\"$key\"" !in performance)
            }
            for (value in listOf(id, "coach-fixture", "rag-fixture", "測試理由", "測試回饋", "測試問題", "測試遲到回覆", "測試問答回覆")) {
                check(value !in performance)
            }
            assertEquals(rows, dao.researchTurns(id))
        }
    }
}
