package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class GuideSessionTest {
    private val bytes get() = javaClass.getResourceAsStream("/guide/examples.json")!!.use { it.readBytes() }
    private fun book() = GuideCatalog.load(bytes)!!
    private class Model(var statusText: String = "ready") : LocalAiService {
        var reply: suspend (AiRequest) -> AiResult = { request ->
            check(request.passages.size == 1)
            AiResult("1S", latencyMs = 12)
        }
        val calls = mutableListOf<AiRequest>()
        val cancelled = mutableListOf<String>()
        override fun status() = statusText
        override fun cancel(requestId: String) { cancelled.add(requestId) }
        override suspend fun generate(request: AiRequest): AiResult { calls.add(request); return reply(request) }
    }
    private suspend fun GuideSession.ask(text: String, gen: Boolean = true): GuideTurn {
        submit(text, gen)
        return withTimeout(5000) { state.first { !it.busy }.turns.last() }
    }
    private fun GuideTurn.id() = sources.first().reading.card.citation.chunkId

    @Test fun sharedColdStartSerializesGuideAndCoachAndReusesFallback() = runBlocking {
        var opened = 0
        var active = 0
        val entered = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val coordinator = ChoiceModelCoordinator(ChoiceModelKind.E2B) {
            opened++
            BackendModel(ComputeMode.GPU, { backend ->
                if (backend == ComputeMode.GPU) error("fake GPU failure")
                object : ChoiceModel {
                    override suspend fun complete(prompt: String) = prompt
                    override suspend fun evaluate(prompt: String, maxTokens: Int): Rq1Generation {
                        check(++active == 1)
                        entered.complete(Unit)
                        resume.await()
                        active--
                        return Rq1Generation(prompt, 15.0, 5.0, 4.0, 3, 8.0)
                    }
                    override fun close() { check(active == 0) }
                }
            })
        }
        fun client() = CoordinatorAiService(this, { 0.0 },
            { if (coordinator.isDebriefReady()) "ready" else "cached" }, "fixture", coordinator::answerDebrief)
        val guide = client()
        val drill = client()
        val source = KnowledgePassage("synthetic", "示例", "", "示例內文")
        assertEquals(0, opened)
        val a = async { guide.generate(AiRequest(AiType.GUIDE, "guide", listOf(source), 8, null, "a")) }
        withTimeout(5000) { entered.await() }
        val b = async { drill.generate(AiRequest(AiType.COACH, "drill-secret", emptyList(), 8, null, "b")) }
        yield()
        assertFalse(b.isCompleted)
        resume.complete(Unit)
        val result = a.await()
        assertEquals(Execution(ComputeMode.GPU, ComputeMode.CPU, "gpu_init"), result.execution)
        assertTrue(result.text!!.contains("本輪模擬教材"))
        assertFalse(result.text.contains("官方資料") || result.text.contains("drill-secret"))
        assertEquals("drill-secret", b.await().text)
        assertTrue(coordinator.prepareDebrief())
        assertEquals(1, opened)
        coordinator.select(ChoiceModelKind.OFF)
        assertNull(coordinator.answerDebrief("guide", 8))
        assertEquals(1, opened)
    }

    @Test fun guideTimeoutCancelsWorkAndKeepsVerifiedReading() = runBlocking {
        val stopped = CompletableDeferred<Unit>()
        val ai = CoordinatorAiService(this, { 0.0 }, { "cached" }, "fixture") { _, _ ->
            try { awaitCancellation() } finally { stopped.complete(Unit) }
        }
        val short = object : LocalAiService by ai {
            override suspend fun generate(request: AiRequest): AiResult {
                assertEquals(60_000L, request.timeoutMs)
                return ai.generate(request.copy(timeoutMs = 100)).also { assertNull(it.late) }
            }
        }
        val session = GuideSession(this, book(), short) { "E2B" }
        try {
            session.submit("走廊有濃煙")
            val pending = withTimeout(5000) { session.state.first { it.busy && it.turns.last().sources.isNotEmpty() } }
            val turn = withTimeout(5000) { session.state.first { !it.busy }.turns.last() }
            withTimeout(5000) { stopped.await() }
            assertEquals("備用原文 · 推論逾時", turn.label)
            assertEquals(pending.turns.last().sources, turn.sources)
            assertTrue(turn.answer.contains(turn.sources.first().reading.body))
        } finally { session.close() }
    }

    @Test fun replacementAndDisabledModeKeepLocalSourcesWithoutStaleAnswers() = runBlocking {
        val ai = Model("cached")
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        ai.reply = {
            started.complete(Unit)
            withContext(NonCancellable) { release.await() }
            AiResult("late")
        }
        var mode = "E2B"
        val session = GuideSession(this, book(), ai) { mode }
        try {
            session.submit("宿舍走廊有濃煙")
            withTimeout(5000) { started.await() }
            val stale = session.state.value.turns.last().sources.first()
            assertSame(stale, session.openSource(stale))
            assertEquals("W1", session.ask("地下室淹水可以牽車嗎？", false).id())
            assertNull(session.openSource(stale))
            assertTrue(session.state.value.turns.first().sources.isEmpty())
            release.complete(Unit)
            yield()
            assertEquals("W1", session.state.value.turns.last().id())
            assertEquals(1, ai.cancelled.size)
            ai.statusText = "unavailable"
            mode = "OFF"
            session.syncModel()
            assertEquals("W3", session.ask("電箱呢？").id())
            assertEquals(1, ai.calls.size)
        } finally { release.complete(Unit); session.close() }
    }

    @Test fun cancelAndBeginModelSwitchInvalidateLinksBeforeBlockedModelCanReturn() = runBlocking {
        for (switching in listOf(false, true)) {
            val ai = Model("cached")
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            ai.reply = { request ->
                started.complete(Unit)
                withContext(NonCancellable) { release.await() }
                AiResult(request.passages.first().text.substringAfter("短句：") + " [1]")
            }
            var epoch = "0"
            val session = GuideSession(this, book(), ai) { epoch }
            try {
                session.submit("宿舍走廊有濃煙")
                withTimeout(5000) { started.await() }
                val source = session.state.value.turns.last().sources.first()
                assertSame(source, session.openSource(source))
                if (switching) {
                    epoch = "1"
                    assertNull(session.openSource(source))
                    session.syncModel()
                } else session.cancel()
                assertNull(session.openSource(source))
                assertTrue(session.state.value.turns.last().sources.isEmpty())
                release.complete(Unit)
                yield()
                assertEquals(GuideAnswerMode.CANCELLED, session.state.value.turns.last().diagnostics.answerMode)
            } finally {
                release.complete(Unit)
                session.close()
            }
        }
    }

    @Test fun syntheticShortFormIsNeverPairedWithAReplacementPackUsingSameChunkId() = runBlocking {
        val catalog = book()
        val ai = Model()
        val session = GuideSession(this, catalog, ai) { "E2B" }
        try {
            val source = session.ask("走廊有濃煙", false).sources.first()
            val edited = bytes.decodeToString().replace("火場通道有濃煙時", "合成換版測試：火場通道有濃煙時")
            val updated = edited.encodeToByteArray()
            val sha = java.security.MessageDigest.getInstance("SHA-256").digest(updated).toHexString()
            catalog.service.publish(checkNotNull(OfflineKnowledge.load(updated, sha)), emptySet())
            assertNull(session.openSource(source))
            assertEquals(GuideRetrieval.UNAVAILABLE, session.ask("走廊有濃煙").diagnostics.retrievalStatus)
            assertTrue(ai.calls.isEmpty())
        } finally { session.close() }
    }

    @Test fun statusDistinguishesExplicitOffAndRecoverableFailures() {
        val cached = ModelState(ChoiceModelKind.E2B, ComputeMode.GPU, e2bDownloaded = true)
        assertTrue(cached.summary.contains("提問時載入"))
        assertTrue(cached.copy(model = ChoiceModelKind.OFF).summary.contains("停用"))
        assertTrue(cached.copy(loading = true).summary.contains("載入中"))
        assertTrue(cached.copy(corrupt = true).summary.contains("重新下載"))
        assertTrue(cached.copy(problem = "記憶體不足").summary.contains("記憶體不足"))
        assertTrue(cached.copy(e2bDownloaded = false, partialBytes = 42).summary.contains("續傳"))
        assertTrue(cached.copy(execution = Execution(ComputeMode.GPU, ComputeMode.CPU, "gpu_init")).summary.contains("切換為 CPU"))
    }

    @Test fun corridorAndRoomFactsChangeTheActualRequestWithoutRepeatingClarification() = runBlocking {
        val ai = Model()
        ai.reply = { request -> AiResult(if ("房間內起火" in request.prompt) "1F" else "1S") }
        val session = GuideSession(this, book(), ai) { "E2B" }
        try {
            val corridor = session.ask("宿舍走廊有濃煙，怎麼辦？")
            val fire = session.ask("可是我房間櫃子也起火了。")
            val smoke = session.ask("房間也有煙霧。")
            assertEquals(listOf("F1", "F1", "F1"), listOf(corridor.id(), fire.id(), smoke.id()))
            assertEquals(GuideAnswerMode.MODEL_CONSTRAINED, corridor.diagnostics.answerMode)
            assertEquals(GuideAnswerMode.MODEL_SELECTION, fire.diagnostics.answerMode)
            assertEquals(GuideAnswerMode.MODEL_SELECTION, smoke.diagnostics.answerMode)
            assertTrue(fire.answer.contains("房間內的狀況缺少適用資料"))
            assertTrue(smoke.answer.contains("房間有煙"))
            assertEquals(3, ai.calls.size)
            assertEquals(3, ai.calls.map { it.renderPrompt() }.distinct().size)
            assertTrue(ai.calls.all { it.passages.single().id == "F1" && "走廊有煙" in it.prompt && it.maxTokens == 24 })
            assertTrue("房間內起火" in ai.calls[1].prompt)
            assertTrue("房間有煙" in ai.calls[2].prompt)
            assertFalse("櫃子" in ai.calls[2].renderPrompt())
            assertEquals(true, smoke.diagnostics.modelCitationVerified)
            assertEquals("火場 走廊 濃煙 出口", smoke.diagnostics.retrievalQuery)
            assertEquals(2, smoke.diagnostics.outputChars)

            val changed = session.ask("房間的火已熄滅了，房間沒有煙了，接下來呢？")
            assertEquals("F1", changed.id())
            assertTrue(ai.calls.last().prompt.contains("房間目前無煙"))
            assertFalse(ai.calls.last().prompt.contains("房間內起火"))
            val unrelated = session.ask("想買珍珠奶茶")
            assertTrue(unrelated.sources.isEmpty())
            assertEquals(4, ai.calls.size)
            assertEquals("E1", session.ask("教室正在地震搖晃").id())
            assertFalse(ai.calls.last().prompt.contains("房間"))
        } finally { session.close() }
    }

    @Test fun roomFireWithoutApplicableEvidenceAndInsteadOfAssumingThePhoneWorks() = runBlocking {
        val ai = Model()
        val session = GuideSession(this, book(), ai) { "E2B" }
        try {
            assertEquals("證據不足", session.ask("我房間起火了，也有煙霧").label)
            assertEquals("證據不足", session.ask("手機打110報案怎麼說").label)
            assertEquals("證據不足", session.ask("手機打119還沒接通，怎麼報案").label)
            assertTrue(ai.calls.isEmpty())
        } finally { session.close() }
    }

    @Test fun threeTurnsRequeryWithoutUserDataOrModelHistory() = runBlocking {
        val ai = Model()
        val session = GuideSession(this, book(), ai) { "E2B" }
        try {
            val first = session.ask("私人房號9876，宿舍走廊有濃煙怎麼辦？")
            assertEquals("F1", first.id())
            assertEquals("Gemma 選用精簡段落", first.label)
            assertEquals(GuideAnswerMode.MODEL_CONSTRAINED, first.diagnostics.answerMode)
            assertEquals("F3", session.ask("電梯呢？").id())
            assertEquals("R1", session.ask("手機打119要說什麼？").id())
            assertEquals(3, ai.calls.map { it.requestId }.distinct().size)
            assertTrue(ai.calls.all { it.type == AiType.GUIDE && !it.prompt.contains("9876") })
            assertFalse(ai.calls.last().toString().contains(first.answer))
            assertEquals("F2", session.ask("所有出口都有煙").id())
            assertEquals("F5", session.ask("現在沒有煙了").id())
            assertEquals("W1", session.ask("地下室淹水可以牽車嗎？").id())
            assertEquals("W3", session.ask("電箱呢？").id())
            assertFalse(ai.calls.last().prompt.contains("火災"))
            session.reset()
            assertTrue(session.state.value.turns.isEmpty())
            assertEquals("需要補充", session.ask("電梯呢？").label)
        } finally { session.close() }
    }

    @Test fun detailsAreNotRequestsAndConditionsTakePrecedence() {
        fun plan(q: String) = planTurn(Situation(), q)
        assertEquals("F1", plan("房號119，走廊有濃煙").primary)
        assertEquals("F1", plan("地址不清楚，走廊冒煙").primary)
        assertEquals("R1", plan("報案要提供地址嗎").primary)
        assertEquals("W2", plan("地下室淹水，我受困出不去").primary)
        assertEquals("證據不足", plan("教室地震，身邊沒有桌子").label)
        assertEquals("證據不足", plan("地震後又有濃煙").label)
        assertEquals("證據不足", plan("淹水電線掉下來").label)
        assertEquals("F5", plan("目前沒有濃煙了").primary)
        assertEquals("無命中", plan("看不清字").label)
    }

    @Test fun conditionsAndMiss() = runBlocking {
        val ai = Model("not_downloaded")
        val session = GuideSession(this, book(), ai) { "OFF" }
        try {
            assertEquals("無命中", session.ask("鐵板燒").label)
            assertEquals("需要補充", session.ask("地震了").label)
            assertEquals("E1", session.ask("人在教室").id())
            assertEquals("E2", session.ask("現在在車站等車").id())
            assertEquals("證據不足", session.ask("在戶外").label)
            assertEquals("證據不足", session.ask("地震和火災一起").label)
            assertEquals("無命中", session.ask("明天的天氣").label)
            assertEquals("需要補充", session.ask("火災！").label)
            assertEquals("F4", session.ask("可以躲浴室嗎？").id())
            assertEquals("W2", session.ask("淹水出不去").id())
            assertEquals("W4", session.ask("地下道積水可以開車嗎").id())
            assertTrue(ai.calls.isEmpty())
            assertTrue(session.state.value.turns.last().label.startsWith("直查"))
        } finally { session.close() }
    }

    @Test fun pinBytesRequestAndSourceAndRejectRevokedReading() = runBlocking {
        assertNull(GuideCatalog.load(bytes + 0))
        val service = book().service
        val snap = service.catalog.value
        val result = service.search(OfflineSearchRequest(OfflinePurpose.DISASTER, OfflineSearchInput("濃煙")), snap)
        val c = result.cards.first().citation
        assertNotNull(service.openCitation(c, result, snap))
        assertNull(service.openCitation(c.copy(chunkDigest = "0"), result, snap))
        assertNull(service.openCitation(c.copy(sourceVersion = "2"), result, snap))
        assertNull(service.openCitation(c.copy(datasetVersion = "2"), result, snap))
        service.publish(snap.pack, setOf(OfflineSourceVersion(c.sourceId, c.sourceVersion)))
        assertNull(service.openCitation(c, result, snap))
        val other = service.search(OfflineSearchRequest(OfflinePurpose.DRILL, OfflineSearchInput("火災")), service.catalog.value)
        assertTrue(other.cards.isEmpty())
        val broken = GuideSession(this, null, Model()) { "E2B" }
        try { assertEquals("本機資料故障", broken.ask("火災").label) } finally { broken.close() }
    }

    @Test fun rejectWrongNumbersUnsupportedClaimsAndLostConditions() = runBlocking {
        val ai = Model()
        val session = GuideSession(this, book(), ai) { "E2B" }
        try {
            val turn = session.ask("走廊有濃煙", false)
            assertTrue(ai.calls.isEmpty())
            assertEquals(1, turn.sources.size)
            val tone = turn.sources[0].reading.body.replace("不要", "請勿")
            assertNotNull(validatedAnswer(tone + "[1]", turn.sources))
            val text = turn.sources[0].brief
            assertNotNull(validatedAnswer(text + "[1]", turn.sources))
            assertEquals(text + "[1]", validatedAnswer("1S", turn.sources))
            assertEquals(turn.sources[0].reading.body + "[1]", validatedAnswer("1F", turn.sources))
            for (bad in listOf("2S", "1S 可以穿越", text+"[2]", text+"[3]", "可以穿過濃煙。[1]",
                text.substringAfter("才")+"[1]", text+"[1]保證安全"))
                assertNull(validatedAnswer(bad, turn.sources))
            ai.reply = { AiResult("錯誤建議[1]") }
            assertFalse(session.ask("電梯呢？").answer.contains("錯誤建議"))
            ai.reply = { throw OutOfMemoryError("test") }
            assertTrue(session.ask("火場電梯").label.contains("記憶體"))
            ai.reply = { throw IllegalStateException() }
            assertTrue(session.ask("火場電梯").label.contains("推論失敗"))
            ai.reply = { AiResult(failureReason = "model_unavailable") }
            assertTrue(session.ask("火場電梯").label.contains("模型不可用"))
        } finally { session.close() }
    }

    @Test fun cancellationResetModeAndWithdrawalSuppressLateResults() = runBlocking {
        for (action in 0..4) {
            val book = book()
            val ai = Model()
            val signal = CompletableDeferred<Unit>()
            val done = CompletableDeferred<Unit>()
            var mode = "E2B"
            ai.reply = { request ->
                withContext(NonCancellable) { signal.await() }
                done.complete(Unit)
                AiResult(request.passages.first().text.substringAfter("短句：") + "[1]")
            }
            val session = GuideSession(this, book, ai) { mode }
            try {
                session.submit("走廊有濃煙")
                withTimeout(5000) { while (ai.calls.isEmpty()) yield() }
                assertTrue(session.state.value.turns.last().sources.isNotEmpty())
                when (action) {
                    0 -> session.cancel()
                    1 -> session.reset()
                    2 -> mode = "OFF"
                    3 -> book.service.publish(null)
                    else -> session.close()
                }
                signal.complete(Unit)
                withTimeout(5000) { done.await(); yield(); yield() }
                assertFalse(session.state.value.busy)
                if (action == 0 || action == 2) {
                    assertEquals("已取消", session.state.value.turns.last().label)
                    assertEquals(1, ai.cancelled.size)
                } else assertTrue(session.state.value.turns.isEmpty())
            } finally { signal.complete(Unit); session.close() }
        }
    }
}
