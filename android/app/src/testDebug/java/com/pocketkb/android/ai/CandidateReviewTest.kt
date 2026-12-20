package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import java.security.MessageDigest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CandidateReviewTest {
    private fun asset(path: String) = checkNotNull(javaClass.classLoader?.getResource(path)).readBytes()
    private val pack = asset(CANDIDATE_PATH)
    private val hash = asset(CANDIDATE_DIGEST_PATH).decodeToString().trim()
    private fun book() = checkNotNull(GuideCatalog.loadCandidate(pack, hash))

    private class Model(var stage: String = "not_downloaded") : LocalAiService {
        val calls = mutableListOf<AiRequest>()
        var invalid = false
        override fun status() = stage
        override fun cancel(requestId: String) = Unit
        override suspend fun generate(request: AiRequest): AiResult {
            calls += request
            return AiResult(
                text = request.passages.first().text + if (invalid) " [2]" else " [1]",
                nativeTtftMs = null, firstFragmentMs = 31.0, outputTokens = 22,
                tokensPerSec = 7.5, execution = Execution(ComputeMode.GPU, ComputeMode.CPU, "gpu_init"),
            )
        }
    }

    private suspend fun GuideSession.ask(question: String, generate: Boolean = true): GuideTurn {
        submit(question, generate)
        return withTimeout(5000) { state.first { !it.busy }.turns.last() }
    }

    private fun GuideTurn.id() = sources.first().reading.card.citation.chunkId

    @Test fun traditionalChineseConditionsFollowupsAndDirectReading() = runBlocking {
        val ai = Model()
        val session = GuideSession(this, book(), ai) { "E2B" }
        try {
            // Existing RQ1 development questions 001, 002 and 017. Explicit indoor condition added.
            val expectedFirst = "地震強烈搖晃時第一個反應是什麼？"
            val clarifies = session.ask(expectedFirst)
            assertEquals(GuideRetrieval.CLARIFICATION_REQUIRED, clarifies.diagnostics.retrievalStatus)
            assertEquals(GuideAnswerMode.TEMPLATE, clarifies.diagnostics.answerMode)
            assertEquals("eq-indoor-shaking", session.ask("我在教室").id())
            val earthquake = session.ask("地震搖晃時應保護哪個身體部位？")
            assertEquals("eq-indoor-shaking", earthquake.id())
            assertEquals("nfa-earthquake-10534", earthquake.sources.first().reading.card.citation.sourceId)
            assertTrue(earthquake.sources.first().url.contains("article_id=10534"))
            assertEquals("2022-06-21", earthquake.sources.first().reading.sourceDetails?.lastModifiedAt)
            assertEquals(GuideAnswerMode.DIRECT, earthquake.diagnostics.answerMode)
            assertEquals("model_unavailable", earthquake.diagnostics.fallbackReason)
            assertEquals(true, earthquake.diagnostics.citationVerified)
            assertEquals("證據不足", session.ask("我人在戶外").label)

            assertEquals("fire-elevator", session.ask("火災時可以收拾財物或搭電梯嗎？").id())
            assertEquals("fire-smoke", session.ask("走廊有濃煙呢？").id())
            assertEquals("flood-basement", session.ask("地下室淹水了可以牽車嗎？").id())
            assertEquals("flood-underpass", session.ask("地下道呢？", generate = false).id())
            assertEquals("typhoon-eye", session.ask("颱風時風變小了怎麼看？").id())
            assertEquals("需要補充", session.ask("119 要說什麼？").label)
            assertEquals("report-mobile-location", session.ask("我是用手機").id())
            assertEquals(GuideRetrieval.NOT_RUN, session.ask("番茄炒蛋").diagnostics.retrievalStatus)
            val noHit = session.ask("颱風怎麼繳房租")
            assertEquals("無命中", noHit.label)
            assertEquals(GuideRetrieval.NO_MATCH, noHit.diagnostics.retrievalStatus)
            assertTrue(noHit.sources.isEmpty())
            assertEquals("證據不足", session.ask("地下室淹水我受困了").label)
            assertEquals("證據不足", session.ask("地震時我在教室，只有玻璃桌").label)
            assertTrue(ai.calls.isEmpty())
        } finally { session.close() }
    }

    @Test fun modelSeesOnlyThisQuestionAndSameVersionExcerptAndFallsBackOnInvalidCitation() = runBlocking {
        val ai = Model("cached")
        val session = GuideSession(this, book(), ai) { "E2B" }
        try {
            val firstQuestion = "宿舍走廊有濃煙，第一輪測試"
            val selected = session.ask(firstQuestion)
            assertEquals(GuideAnswerMode.MODEL_SELECTION, selected.diagnostics.answerMode)
            assertEquals(true, selected.diagnostics.generationSuccess)
            assertEquals(true, selected.diagnostics.modelCitationVerified)
            val first = ai.calls.single()
            assertTrue(first.renderPrompt().contains(firstQuestion))
            assertTrue(first.renderPrompt().contains("本輪待審官方引文"))
            assertEquals(selected.sources.single().reading.body, first.passages.single().text)
            assertEquals(selected.sources.single().url, first.passages.single().sourceUrl)

            ai.invalid = true
            val fallback = session.ask("電梯呢？")
            val second = ai.calls.last()
            assertTrue(second.prompt.contains("電梯呢？") && second.prompt.contains("火災"))
            assertFalse(second.renderPrompt().contains(firstQuestion))
            assertFalse(second.renderPrompt().contains(first.passages.single().text))
            assertEquals(GuideAnswerMode.FALLBACK, fallback.diagnostics.answerMode)
            assertEquals(true, fallback.diagnostics.generationSuccess)
            assertEquals(false, fallback.diagnostics.modelCitationVerified)
            assertEquals(true, fallback.diagnostics.citationVerified)
            assertEquals("validation_failed", fallback.diagnostics.fallbackReason)
            assertEquals(fallback.sources.single().reading.body + " [1]", fallback.answer)
            val diagnostics = fallback.diagnostics.display()
            assertTrue(diagnostics.contains("backend_used = CPU"))
            assertTrue(diagnostics.contains("ttft_ms = unavailable"))
            assertTrue(diagnostics.contains("first_fragment_ms = 31.0"))
            assertTrue(diagnostics.contains("output_tokens = 22"))
            assertFalse(diagnostics.contains("電梯呢"))
            assertFalse(diagnostics.contains(fallback.sources.single().reading.body))
        } finally { session.close() }
    }

    @Test fun packPurposeAdmissionDigestAndCitationFailClosed() = runBlocking {
        val catalog = book()
        val service = catalog.service
        val snap = service.catalog.value
        val input = OfflineSearchInput("煙霧", DisasterCategory.FIRE, phase = OfflinePhase.DURING)
        for (purpose in listOf(OfflinePurpose.DISASTER, OfflinePurpose.DRILL, OfflinePurpose.LOOKUP)) {
            assertEquals(OfflineStatus.NO_MATCH, service.search(OfflineSearchRequest(purpose, input), snap).status)
        }
        val review = OfflineSearchRequest(OfflinePurpose.CANDIDATE_REVIEW, input)
        val result = service.search(review, snap)
        val citation = result.cards.single().citation
        assertEquals(hash, citation.packDigest)
        assertNotNull(service.openCitation(citation, result, snap))
        assertNull(service.openCitation(citation.copy(datasetVersion = "wrong"), result, snap))
        assertNull(service.openCitation(citation.copy(sourceVersion = "wrong"), result, snap))
        assertNull(service.openCitation(citation.copy(chunkDigest = "wrong"), result, snap))
        assertNull(service.openCitation(citation.copy(locator = "wrong"), result, snap))
        service.publish(snap.pack, setOf(OfflineSourceVersion(citation.sourceId, citation.sourceVersion)))
        assertEquals(OfflineStatus.NO_MATCH, service.search(review, service.catalog.value).status)
        assertNull(service.openCitation(citation, result, snap))
        assertNull(GuideCatalog.loadCandidate(pack + 0, hash))
        assertNull(GuideCatalog.load(pack))
        assertNull(OfflineKnowledge.load(pack, hash))
        assertNull(GuideCatalog.loadCandidate(asset(GUIDE_PATH), GUIDE_HASH))

        fun altered(change: (JSONObject) -> Unit): OfflineKnowledge? {
            val edited = JSONObject(pack.decodeToString())
            val rows = edited.getJSONArray("records")
            val target = (0 until rows.length()).map(rows::getJSONObject).single { it.getString("id") == citation.chunkId }
            change(target)
            val bytes = edited.toString().encodeToByteArray()
            val sha = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
            return OfflineKnowledge.loadCandidate(bytes, sha)
        }
        assertNull(altered { it.put("body", "changed") })
        assertNull(altered { it.put("admission", "APPROVED") })
        assertNull(altered { it.put("purposes", org.json.JSONArray(listOf("DISASTER"))) })
        assertNull(altered { it.getJSONObject("source").remove("usage_rights") })
        for (status in listOf("SUSPENDED", "WITHDRAWN")) {
            val retired = checkNotNull(altered { it.put("admission", status) })
            assertEquals(OfflineStatus.NO_MATCH, retired.search(review, emptySet()).status)
        }
    }

    @Test fun withdrawalDuringCandidateGenerationClearsSourcesAndDropsLateAnswer() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val returning = CompletableDeferred<Unit>()
        val catalog = book()
        val ai = object : LocalAiService {
            override fun status() = "cached"
            override fun cancel(requestId: String) = Unit
            override suspend fun generate(request: AiRequest): AiResult = withContext(NonCancellable) {
                started.complete(Unit)
                release.await()
                returning.complete(Unit)
                AiResult(request.passages.first().text + " [1]")
            }
        }
        val session = GuideSession(this, catalog, ai) { "E2B" }
        try {
            session.submit("火災可以搭電梯嗎？")
            withTimeout(5000) { started.await() }
            val id = session.state.value.turns.last().sources.single().reading.card.citation
            val snap = catalog.service.catalog.value
            catalog.service.publish(snap.pack, setOf(OfflineSourceVersion(id.sourceId, id.sourceVersion)))
            withTimeout(5000) { session.state.first { it.turns.isEmpty() } }
            release.complete(Unit)
            withTimeout(5000) { returning.await() }
            yield()
            assertTrue(session.state.value.turns.isEmpty())
            assertEquals("無命中", session.ask("火災可以搭電梯嗎？").label)
        } finally {
            release.complete(Unit)
            session.close()
        }
    }
}
