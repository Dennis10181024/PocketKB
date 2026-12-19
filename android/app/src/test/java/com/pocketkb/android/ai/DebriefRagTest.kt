package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import com.pocketkb.android.ChoiceImmersiveSettings
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class DebriefRagTest {
    private fun asset(file: String) = checkNotNull(javaClass.getResourceAsStream("/$file")).bufferedReader().use { it.readText() }
    private fun rows(file: String) = parsePackJson("{\"vectors\":" + asset(file) + "}").rows("vectors")
    private val rag = DebriefRag(parsePackJson(asset("fire.json")))

    private class FakeService(val make: (AiRequest) -> AiResult) : LocalAiService {
        override suspend fun generate(request: AiRequest) = make(request)
        override fun cancel(requestId: String) = Unit
        override fun status() = "available"
    }

    @Test fun formalReasonsDefaultOffAndHaveAnIndependentPreference() {
        val practice = ChoiceImmersiveSettings()
        assertTrue(practice.asksOptionalReasons)
        val formal = practice.copy(formal = true)
        assertFalse(formal.asksOptionalReasons)
        assertTrue(formal.toggleOptionalReasons().asksOptionalReasons)
        assertTrue(formal.copy(formal = false).asksOptionalReasons)
        assertFalse(practice.toggleOptionalReasons().copy(formal = true).asksOptionalReasons)
    }

    @Test fun threeScenariosUseTheirOwnEvidence() = runBlocking {
        val rags = scenarioRags(parsePackJson(asset("fire.json")), parsePackJson(asset("profiles.json")))
        for (file in listOf("fire-dorm","earthquake-school","flood-low-home-draft")) {
            val pack = parsePackJson(asset("choice/$file.json"))
            val kb = rags.getValue(pack.getValue("meta").obj().text("id"))
            val runtime = ChoiceRuntime(ChoicePack(pack, "fixture"))
            val state = runtime.snapshot(runtime.start())["state"].obj()
            val config = kb.profile ?: pack.getValue("coach").obj()
            assertEquals(4, config.getValue("keyDecisions").list().size)
            for (d in pack.rows("decisions")) for (o in d.rows("options")) {
                val context = coachContext(pack, d.text("id"), o.text("id"), state, config)
                val result = coachFeedback(kb, context, "我想先確認安全", null, "test", FakeService {
                    assertNull(it.timeoutMs)
                    assertEquals(1, it.passages.size)
                    assertTrue(it.prompt.contains(o.text("text")))
                    AiResult(failureReason = "model_unavailable")
                })
                assertTrue(result.fallback && result.text.isNotBlank())
                if (context.optionId == "close_only") {
                    assertEquals("taipei-door", result.passages.first().id)
                    assertEquals("scene_mismatch", kb.validateCoach("你的想法可以理解。引導小岑避難到有窗戶的居室。", result.passages, context, "測試"))
                    assertEquals("missing_peer_action", kb.validateCoach("你的想法可以理解。關門可以隔煙。", result.passages, context, "測試"))
                    assertEquals("pass", kb.validateCoach("你的想法可以理解。還要請小岑退回房裡。", result.passages, context, "測試"))
                }
            }
            if (kb.hazard != "fire") {
                val quake = kb.hazard == "earthquake"
                val id = if (quake) "aftershock" else "flood_wet_panel"
                val choice = if (quake) "cover_aftershock" else "flood_wet_panel_ok"
                val reason = if (quake) "餘震不用掩護" else "穿雨鞋就能關電"
                val context = coachContext(pack, id, choice, state, config)
                val bad = coachFeedback(kb, context, reason, null, "bad", FakeService {
                    AiResult(text = "選對了，理由要修正。先看現場。")
                })
                assertEquals("missing_correction", bad.validation)
                val valid = coachFeedback(kb, context, reason, null, "good", FakeService {
                    AiResult(text = "選對了，理由要修正。" + kb.misconceptions(reason,id).single().text)
                })
                assertEquals("pass", valid.validation)
            }
            for (question in kb.suggestions(emptyList())) {
                val answer = kb.answer(question,true,"qa",{0.0},FakeService {
                    assertNull(it.timeoutMs)
                    AiResult(text=it.passages.first().text+"[1]")
                })
                assertTrue(question,answer.passages.isNotEmpty())
                assertEquals(question, "pass",answer.record["validation"])
            }
        }
    }

    @Test fun sharedVectors() = runBlocking {
        for (row in rows("fire-vectors.json")) {
            val id = row.text("id")
            val expected = row["expected"] as List<*>
            val generated = (row["model"] as? String)?.repeat(row["repeat"] as? Int ?: 1)
            var called = 0
            val result = rag.answer(row.text("question"), true, id, { 123.0 }, FakeService {
                assertNull(it.timeoutMs)
                called++
                if (generated == null) AiResult(failureReason = "model_unavailable")
                else AiResult(text = generated, ttftMs = 30.0, tokensPerSec = 12.0, model = "fake")
            })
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

    @Test fun sharedCoachVectors() = runBlocking {
        val pack = parsePackJson(asset("choice/fire-dorm.json"))
        val runtime = ChoiceRuntime(ChoicePack(pack, "fixture"))
        val session = runtime.start()
        val view = runtime.snapshot(session)
        for (row in rows("coach-vectors.json")) {
            val id = row.text("id")
            val reason = row.text("reason")
            val skipped = row["skipped"] as? String
            assertEquals(id, row["keyValid"] as? Boolean ?: (skipped == null), reasonLength(reason) >= 4)
            if (row["keyValid"] == false) continue
            val context = coachContext(pack, row.text("decisionId"), row.text("optionId"), view["state"].obj())
            val model = (row["model"] as? String)?.repeat(row["repeat"] as? Int ?: 1)
            var called = 0
            val slow = row["delayMs"] as? Int
            val service = if (slow == null) FakeService { request ->
                called++
                assertEquals(160, request.maxTokens)
                assertTrue(request.passages.size in 1..3)
                assertTrue(request.prompt.contains(reason))
                assertFalse(Regex("arriveAt|rescuerAskedAgain|spoilers|endingId|exposure").containsMatchIn(request.prompt))
                if (model == null) AiResult(failureReason = "model_unavailable") else AiResult(text = model)
            } else CoordinatorAiService(this, { System.nanoTime()/1_000_000.0 }, { "available" }, "fake") { _, _ ->
                called++
                delay(slow.toLong())
                Rq1Generation(model!!, slow.toDouble(), 30.0, null, null, null)
            }
            val result = coachFeedback(rag, context, reason, skipped, id, service, timeoutMs = if (slow == null) null else 10)
            assertEquals(id, row["validation"], result.validation)
            assertEquals(id, if (result.fallback) rag.coachFallback(context, reason) else model, result.text)
            if ("misconceptions" in row) assertEquals(id, row["misconceptions"], result.misconceptionIds)
            val decision = pack.rows("decisions").first { it["id"] == row["decisionId"] }
            val options = decision.rows("options")
            val selected = options.first { it["id"] == row["optionId"] }
            val saferOption = options.first { it["class"] == "correct" }.text("text")
            assertEquals(id, saferOption.takeIf { (!result.fallback || result.misconceptionIds.isNotEmpty()) &&
                selected["class"] != "correct" }, result.saferOptionText)
            if (slow != null) assertEquals(id, model, result.generation?.late?.await()?.text)
            assertEquals(id, if (skipped == null) 1 else 0, called)
            assertEquals(view, runtime.snapshot(session))
        }
    }

    @Test fun interactiveGenerationCanFinishAfterFortySeconds() = runBlocking {
        val service = CoordinatorAiService(this, { System.nanoTime()/1e6 }, { "available" }, "fake") { _, _ ->
            delay(41_000)
            Rq1Generation("finished", 41000.0, 30.0, null, null, null)
        }
        val result = service.generate(AiRequest(AiType.COACH, "", emptyList(), 160, null, "slow", CompletableDeferred()))
        assertEquals("finished", result.text)
        assertTrue(result.latencyMs!! >= 40_000)
        assertNull(result.failureReason)
    }

    @Test fun skippingCancelsOnlyCurrentGeneration() = runBlocking {
        val skip = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val service = CoordinatorAiService(this, { 0.0 }, { "available" }, "fake") { prompt, _ ->
            if (prompt == "first") {
                skip.complete(Unit)
                try { awaitCancellation() } finally { cancelled.complete(Unit) }
            }
            Rq1Generation("next", 10.0, 30.0, null, null, null)
        }
        val result = service.generate(AiRequest(AiType.COACH, "first", emptyList(), 160, null, "one", skip))
        assertEquals("user_skipped", result.failureReason)
        assertNull(result.late)
        withTimeout(2000) { cancelled.await() }
        val next = service.generate(AiRequest(AiType.COACH, "second", emptyList(), 160, null, "two"))
        assertEquals("next", next.text)
    }

    @Test fun personalizesAndFallsBackWhenGenerationThrows() = runBlocking {
        val suggested = rag.suggestions(listOf("bathroom_phone", "elevator", "bathroom"))
        assertTrue(suggested[0].contains("浴室"))
        assertTrue(suggested[1].contains("電梯"))
        val service = CoordinatorAiService(this, { 0.0 }, { "available" }, "fake") { _, _ -> error("fake") }
        val result = rag.answer(suggested.first(), true, "fake", { 0.0 }, service)
        assertEquals("model_error", result.record["validation"])
        assertEquals(true, result.record["fallback"])
    }
}
