package com.pocketkb.android.data

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class ChoiceHistoryUpgradeTest {
    @Test fun choiceRowsSurviveInPlaceUpgrade() = runBlocking<Unit> {
        val phase = InstrumentationRegistry.getArguments().getString("historyUpgrade")
        assumeTrue(phase == "seed" || phase == "verify")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dao = PocketKbDatabase.get(context).drillHistoryDao()
        val id = "upgrade-fixture"
        val row = """{"sessionId":"upgrade-fixture","scenarioId":"drill_fire_dorm","inputSource":"choice","decisionId":"door","optionId":"close_warn","bufferEndedAtMs":1800000000000,"ending":{"type":"SAFE_RESCUE"},"score":{"total":100}}"""
        if (phase == "seed") {
            assertEquals(null, dao.sessionById(id))
            assertEquals(emptyList<String>(), dao.researchTurns(id))
            dao.appendChoiceTurn(id, row)
        } else {
            assertEquals(listOf(row), dao.researchTurns(id))
            val history = DrillHistoryRepository(dao)
            repeat(2) { history.backfillChoiceSessions(mapOf("drill_fire_dorm" to "宿舍火災")) }
            val summary = history.recentSessions().first().single { it.id == id }
            assertEquals("SAFE_RESCUE", summary.outcome)
            assertEquals(1, summary.userTurns)
            assertEquals(100, history.choiceScore(id))
            check(!history.exportResearch(id).contains(id))
            assertEquals(listOf(row), dao.researchTurns(id))
        }
    }
}
