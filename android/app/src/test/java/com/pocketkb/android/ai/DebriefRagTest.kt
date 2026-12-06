package com.pocketkb.android.ai

import com.pocketkb.android.core.parsePackJson
import com.pocketkb.android.core.rows
import com.pocketkb.android.core.text
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DebriefRagTest {
    private fun asset(file: String) = checkNotNull(javaClass.getResourceAsStream("/$file")).bufferedReader().use { it.readText() }
    private val rag = DebriefRag(parsePackJson(asset("fire.json")))

    @Test fun sharedVectors() = runBlocking {
        val rows = parsePackJson("{\"vectors\":${asset("fire-vectors.json")}}").rows("vectors")
        for (row in rows) {
            val id = row.text("id")
            val expected = row["expected"] as List<*>
            val generated = (row["model"] as? String)?.repeat(row["repeat"] as? Int ?: 1)
            var called = 0
            val result = rag.answer(row.text("question"), true, "fake", { 123.0 }) {
                called++
                generated?.let { Rq1Generation(it, 60.0, 31.0, 30.0, 17, 12.0) }
            }
            val status = row.text("validation")
            assertEquals(id, expected, result.record["passageIds"])
            assertEquals(id, status, result.record["validation"])
            assertEquals(id, expected.isNotEmpty() && status != "pass", result.record["fallback"])
            assertEquals(id, if (expected.isEmpty()) 0 else 1, called)
            assertEquals(id, generated, result.record["modelAnswer"])
            assertEquals(id, generated?.let { 30.0 }, result.record["ttftMs"])
            assertEquals(id, generated?.let { 12.0 }, result.record["tokensPerSecond"])
            assertEquals(id, when (status) {
                "pass" -> generated
                "no_match" -> "目前知識庫沒有相關資料"
                else -> null
            }, result.answer)
        }
    }

    @Test fun personalizesAndFallsBackWhenGenerationThrows() = runBlocking {
        val suggested = rag.suggestions(listOf("bathroom_phone", "elevator", "bathroom"))
        assertTrue(suggested[0].contains("浴室"))
        assertTrue(suggested[1].contains("電梯"))
        val result = rag.answer(suggested.first(), true, "fake", {0.0}) { error("fake") }
        assertEquals("model_error", result.record["validation"])
        assertEquals(true, result.record["fallback"])
    }
}
