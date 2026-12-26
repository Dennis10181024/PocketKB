package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import com.pocketkb.android.ChoiceImmersiveSettings
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class DebriefRagTest {
    @Test fun localReflectionNeverAdoptsAdviceOrUnrelatedAnswers() = runBlocking {
        val pack = parsePackJson(asset("choice/fire-dorm.json"))
        val ctx = coachContext(pack, "door", "elevator", emptyMap())
        val reason = "電梯亮著就能下樓吧"
        for (row in rows("followup-vectors.json")) {
            val result = coachFollowUp(rag, ctx, reason, "備用問題", "trial-follow", FakeService {
                assertTrue(it.prompt.contains(reason))
                assertEquals("trial-follow", it.requestId)
                assertEquals(1, it.passages.size)
                assertFalse(it.prompt.contains("結局："))
                AiResult(text = row["text"] as String?, failureReason = row["failure"] as String?)
            })
            assertEquals(row["source"], result["source"])
            assertEquals(if (row["source"] == "model") row["text"] else "備用問題", result["question"])
        }
        val out = coachFollowUp(rag, ctx, reason, "備用問題", "none",
            FakeService { error("無依據不可生成") }, provider = KnowledgeProvider { _,_,_ -> emptyList() })
        assertEquals("no_match",out["validation"])
    }

    @Test fun offDirectionAndUntrustedReasonUseTheSameTeachingAnchor() = runBlocking {
        val pack = parsePackJson(asset("choice/guided/fire-dorm.json"))
        val ctx = coachContext(pack, "window", "elevator", emptyMap())
        val question = "如果途中停電或進煙，轎廂裡有哪條退路？"
        for (reason in listOf("我想快點下樓", "電梯還亮就能搭", "我想筷點走", "今天吃飯", "我不知道", "不想回答")) {
            val out = coachFollowUp(rag, ctx, reason, question, "test", FakeService {
                assertTrue(it.prompt.contains(reason))
                AiResult(text="你怎麼想像明天午餐的位置？")
            })
            assertEquals(question, out["question"])
            assertEquals("script", out["source"])
        }
        val answer = "我剛剛只看了電梯的亮燈"
        val feedback = coachFeedback(rag, ctx, "怕走太慢", null, "test", FakeService {
            assertTrue(it.prompt.contains(question) && it.prompt.contains(answer))
            AiResult(text="你應該搭電梯下樓。")
        }, reflection=mapOf("question" to question,"answer" to answer))
        assertTrue(feedback.fallback)
    }

    @Test fun photoEndpointRequiresTrustedHttpsOrDebugLoopback() {
        fun endpoint(s: String, usb: Boolean = false) = com.pocketkb.android.ui.photoEndpoint(s,usb).toString()
        assertEquals("https://test.example:4173/opening-image",endpoint("https://test.example:4173/"))
        assertEquals("http://127.0.0.1:4173/opening-image",endpoint("http://external.example",true))
        for (bad in listOf("http://example.com","https://x@example.com","https://example.com/path","https://a.b?a=b","https://a.b#abc"))
            assertTrue(runCatching { endpoint(bad) }.isFailure)
    }
    @Test fun trialInvitationOnlyResolvesToTheDedicatedCloudRunService() {
        val token = "PK14.1234567890." + "ab".repeat(16)
        val endpoint = com.pocketkb.android.ui.invitedEndpoint(token)!!
        assertEquals("https://pocketkb-images-1234567890.asia-east1.run.app/opening-image", endpoint.toString())
        assertFalse(endpoint.toString().contains(token))
        for (bad in listOf("", "PK14.", token+"?x", token+"@evil.org", token.dropLast(1), token.replace("1234567890","example.org")))
            assertNull(com.pocketkb.android.ui.invitedEndpoint(bad))
    }
    @Test fun floodCoachRejectsWrongLocationAndVehicleAdvice() {
        val pack = parsePackJson(asset("choice/flood-low-home-draft.json"))
        val kb = scenarioRags(parsePackJson(asset("fire.json")), parsePackJson(asset("profiles.json"))).getValue("flood_low_home_draft")
        fun check(id: String, reply: String) = kb.validateCoach("這個判斷需要調整。" + reply, emptyList(),
            coachContext(pack, id, id + "_myth", emptyMap(), kb.profile), "想先試試")
        assertEquals("scene_mismatch", check("flood_basement_repair","先叫回阿哲，再確認車輛狀況。"))
        assertEquals("scene_mismatch", check("flood_basement_repair","叫回阿哲，請他檢查坡道。"))
        assertEquals("scene_mismatch", check("flood_road_repair","停止行駛，往高處走。"))
        assertEquals("scene_mismatch", check("flood_wet_panel_repair","退回乾處能避免水接觸電箱。"))
        assertEquals("pass", check("flood_wet_panel_repair","離開濕滑區域，避免觸電。"))
    }

    @Test fun operatorDoesNotReverseCallerAndDispatcher() {
        val pack = parsePackJson(asset("choice/fire-dorm.json"))
        val context = coachContext(pack, "operator", "operator_myth", mapOf("facts" to mapOf("called" to true)))
        assertEquals("scene_mismatch", rag.validateCoach("你的想法可以理解。精確詢問樓層與煙況，縮小搜尋範圍是關鍵。", emptyList(), context, "比較快"))
    }

    @Test fun fireContextBeforeChoiceRejectsReversedFacts() = runBlocking {
        val pack = parsePackJson(asset("choice/fire-dorm.json"))
        for (reported in listOf(false,true)) {
            val state = mapOf("facts" to mapOf("room" to reported, "called" to true))
            val context = coachContext(pack, "contact", "keep_room", state)
            val reply = coachFeedback(rag, context, "我想留住電力", null, "case", FakeService { req ->
                assertTrue(req.prompt.contains(if (reported) "已向119報過房號" else "尚未向119報出"))
                assertFalse(req.prompt.contains("消防員再次喊"))
                AiResult(text = "你的想法可以理解。你忘了報房號。")
            })
            if (reported) {
                assertEquals("scene_mismatch",reply.validation)
                assertTrue(reply.text.contains("已報過房號"))
            }
        }
        val burn = coachContext(pack, "burn_help", "burn_help_ok", emptyMap())
        assertEquals("scene_mismatch", rag.validateCoach("選得好！你沒有受傷。",emptyList(),burn,"測試"))
    }

    private class Probe(val fail: Boolean = false) : ChoiceModel {
        var closed = false
        override suspend fun complete(prompt: String) = if (fail) error("unsupported") else "測試"
        override suspend fun evaluate(prompt: String, maxTokens: Int) =
            Rq1Generation(complete(prompt), 20.0, 11.0, 10.0, 2, 5.0)
        override fun close() { closed = true }
    }

    @Test fun backendRecoveryAndCancellation() = runBlocking {
        val gpu = Probe(true)
        val routes = mutableListOf<ComputeMode>()
        val engine = BackendModel(ComputeMode.GPU, {
            routes.add(it)
            if (it == ComputeMode.GPU) gpu else { assertTrue(gpu.closed); Probe() }
        })
        repeat(2) { assertEquals("gpu_generation",engine.evaluate("same").execution?.fallback) }
        assertEquals(listOf(ComputeMode.GPU,ComputeMode.CPU),routes)
        engine.close()
        val init = BackendModel(ComputeMode.GPU, { if(it==ComputeMode.GPU) throw UnsatisfiedLinkError() else Probe() })
        assertEquals("gpu_init", init.evaluate("same").execution?.fallback)
        init.close()
        org.junit.Assert.assertThrows(CancellationException::class.java) {
            BackendModel(ComputeMode.GPU, { if(it==ComputeMode.GPU) throw CancellationException() else Probe() })
        }
        Unit
    }

    @Test fun sameBenchPromptsAndNoFallbackInGpuScore() = runBlocking {
        val packs = listOf("fire-dorm","earthquake-school","flood-low-home-draft").associate { file ->
            val pack = ChoicePack(parsePackJson(asset("choice/$file.json")), "fixture")
            pack.id to ChoiceRuntime(pack)
        }
        val cases = benchCases(packs,scenarioRags(parsePackJson(asset("fire.json")),parsePackJson(asset("profiles.json"))))
        assertEquals(6,cases.map { it.id }.distinct().size)
        val rows = mutableListOf<PackObject>()
        for(mode in listOf(ComputeMode.CPU,ComputeMode.GPU)) {
            val engine = BackendModel(mode,{Probe()})
            runBenchRound(mode,cases,engine,15.0,{}, {rows.add(it)})
            engine.close()
        }
        assertEquals(14, rows.size)
        assertEquals(rows.take(7).map { it["promptSha256"] },rows.drop(7).map { it["promptSha256"] })
        assertTrue(benchSummary(rows).contains("GPU 首字中位數 10 ms，低於 3 秒 6/6"))
        assertTrue(benchSummary(rows.map { it + ("actualBackend" to "CPU") }).contains("GPU 無有效"))
    }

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

    @Test fun nineScenariosUseTheirOwnEvidence() = runBlocking {
        val rags = scenarioRags(parsePackJson(asset("fire.json")), parsePackJson(asset("profiles.json")))
        for (file in listOf("fire-dorm","earthquake-school","flood-low-home-draft","metro-attack-draft","earthquake-fire-draft","earthquake-home-trapped-draft","landslide-mountain-road-draft","barrier-lake-downstream-draft","typhoon-outage-draft")) {
            val pack = parsePackJson(asset("choice/$file.json"))
            val kb = rags.getValue(pack.getValue("meta").obj().text("id"))
            val runtime = ChoiceRuntime(ChoicePack(pack, "fixture"))
            val state = runtime.snapshot(runtime.start())["state"].obj()
            val config = kb.profile ?: pack.getValue("coach").obj()
            assertTrue(pack.rows("decisions").count { d -> d.rows("options").any { it["followUp"] != null } } >= 5)
            if (file == "typhoon-outage-draft") {
                val scene = coachContext(pack, "typhoon_fridge_repair", "typhoon_fridge_repair_risk", state, config)
                assertEquals("contradiction", kb.validateCoach("你的想法可以理解。保持冰箱關閉，將易腐食物移至常溫保存。", emptyList(), scene, "想保冷"))
            }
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
                if (file != "fire-dorm" && context.notes.isNotEmpty()) {
                    val note = context.notes.first()
                    val wrongScene = note.getValue("reject").list().first()
                    val guarded = coachFeedback(kb, context, "我想先確認安全", null, "bad-scene", FakeService { req ->
                        assertTrue(req.prompt.contains(note.text("scene")))
                        AiResult(text = "這個決定值得想一想。$wrongScene。")
                    })
                    assertTrue(guarded.fallback)
                    assertEquals(result.text, guarded.text)
                    assertFalse(guarded.text.contains(wrongScene.toString()))
                    assertEquals(config.getValue("anchors").obj()[d.text("id")], guarded.passages.single().id)
                }
                if (context.optionId == "close_only") {
                    assertEquals("taipei-door", result.passages.first().id)
                    assertEquals("scene_mismatch", kb.validateCoach("你的想法可以理解。引導小岑避難到有窗戶的居室。", result.passages, context, "測試"))
                    assertEquals("missing_peer_action", kb.validateCoach("你的想法可以理解。關門可以隔煙。", result.passages, context, "測試"))
                    assertEquals("pass", kb.validateCoach("你的想法可以理解。還要請小岑退回房裡。", result.passages, context, "測試"))
                }
            }
            if (file in listOf("earthquake-school","flood-low-home-draft")) {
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
