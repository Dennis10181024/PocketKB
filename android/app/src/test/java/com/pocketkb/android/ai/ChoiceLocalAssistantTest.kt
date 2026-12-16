package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

class ChoiceLocalAssistantTest {
    @get:Rule val tmp = TemporaryFolder()
    @Test fun usesGroundedExtractsOnMissingOrFailingModel() = runBlocking {
        val official = KnowledgeSource("消防署", "防災", "https://www.nfa.gov.tw/")
        val result = RetrievalResult(KnowledgeChunk("test", "火災", "走廊有濃煙時關門隔煙。", DisasterCategory.FIRE, emptyList(), official),
            4.0, listOf("濃煙", "關門"))
        for (out in listOf(null, "malformed", "{\"index\":9}")) {
            val assist = ChoiceLocalAssistant({ out }) { listOf(result) }
            assertEquals(ChoiceKnowledgeAnswer(result.chunk.content, listOf(official)), assist.answer("濃煙關門？"))
        }
        val fail = ChoiceLocalAssistant({ error("fake GPU failure") }) { listOf(result) }
        assertEquals(listOf(official), fail.answer("濃煙關門？").sources)
        var invoked = false
        val empty = ChoiceLocalAssistant({ invoked = true; null }) { emptyList() }
        assertEquals("目前知識庫沒有相關資料", empty.answer("測試離題").text)
        assertFalse(invoked)
        val slow = ChoiceLocalAssistant({ awaitCancellation() }, timeoutMs = 20) { listOf(result) }
        assertEquals(result.chunk.content, slow.answer("濃煙關門？").text)
    }

    @Test fun onlyOneModelIsLoadedAndMemoryFailureFallsBack() = runBlocking {
        var live = 0
        var releases = 0
        val models = ChoiceModelCoordinator(ChoiceModelKind.E2B) { kind ->
            assertEquals(0, live)
            if (kind == ChoiceModelKind.E4B) throw OutOfMemoryError()
            live++
            object : ChoiceModel {
                override suspend fun complete(prompt: String) = kind.name
                override fun close() { live--; releases++ }
            }
        }
        assertEquals("E2B", models.generate("request"))
        models.select(ChoiceModelKind.LLAMA)
        assertEquals("LLAMA", models.generate("request"))
        assertEquals(1, releases)
        models.select(ChoiceModelKind.E4B)
        assertNull(models.generate("request"))
        assertEquals(0, live)
        models.select(ChoiceModelKind.OFF)
        assertNull(models.generate("request"))
        assertEquals(2, releases)
    }

    @Test fun preparingDebriefRecordsTheLoadOnceAndReusesItForBothRequests() = runBlocking {
        var opened = 0
        val model = ChoiceModelCoordinator(ChoiceModelKind.E2B) {
            opened++
            object : ChoiceModel {
                override suspend fun complete(prompt: String) = prompt
                override suspend fun evaluate(prompt: String, maxTokens: Int) = Rq1Generation(prompt, 15.0, 5.0, 4.0, 3, 8.0)
                override fun close() {}
            }
        }
        assertTrue(model.prepareDebrief())
        val initialLoad = requireNotNull(model.lastDebriefLoadMs)
        assertTrue(initialLoad >= 0)
        assertEquals(initialLoad, model.answerDebrief("教練", 80)?.modelLoadMs)
        assertEquals(initialLoad, model.answerDebrief("問答", 80)?.modelLoadMs)
        assertEquals(1, opened)
        model.select(ChoiceModelKind.OFF)
        assertFalse(model.prepareDebrief())
    }

    @Test fun performanceExportKeepsOnlyAllowedFieldsAndNullableTiming() {
        val secret = "do-not-copy@example.test"
        val data = choicePerformanceReport("Test", "Phone", "15", 35, 8_000, 4_000,
            "0.1.1", 2, "pinned-model", 61.2, listOf(
                "not JSON",
                """{"eventType":"choice","reason":"$secret"}""",
                """{"eventType":"coach_feedback","sessionId":"$secret","requestId":"$secret","reason":"$secret","modelAnswer":"$secret","ttftMs":15,"tokensPerSecond":9.5,"totalMs":420,"modelLoadMs":61.2,"validation":"pass","fallback":false}""",
                """{"eventType":"rag_qa","question":"$secret","validation":"$secret","fallback":true,"ttftMs":-1,"totalMs":30}""",
                """{"eventType":"coach_feedback","totalMs":0,"validation":"skipped"}""",
                """{"eventType":"coach_feedback_late","totalMs":9200,"response":"$secret"}""",
            ))
        val responses = data.rows("responses")
        assertEquals(listOf("coach_feedback", "rag_qa", "coach_feedback", "coach_feedback_late"), responses.map { it["kind"] })
        assertEquals(15.0, responses[0]["ttftMs"])
        assertEquals(61.2, responses[0]["modelLoadMs"])
        assertNull(responses[1]["ttftMs"])
        assertNull(responses[1]["tokensPerSecond"])
        assertNull(responses[1]["validation"])
        assertNull(responses[2]["totalMs"])
        assertEquals(9200.0, responses.last()["totalMs"])
        assertFalse(data.json().toString().contains(secret))
    }

    @Test fun lateRepliesMustMatchAllRequestFieldsAndAreConsumedOnce() {
        val gate = ChoiceReplyGate()
        val slot = ChoiceReplyGate.Slot.KNOWLEDGE
        val key = ChoiceRequestKey("digest", "session", 1, "door", 1, "request")
        gate.expect(slot, key)
        val old = listOf(key.copy(packDigest = "other"), key.copy(sessionId = "other"), key.copy(attempt = 2),
            key.copy(decisionId = "other"), key.copy(occurrence = 2), key.copy(requestId = "other"))
        assertTrue(old.none { gate.accept(slot, it) })
        assertTrue(gate.accept(slot, key))
        assertFalse(gate.accept(slot, key))
        gate.expect(slot, key)
        gate.clear()
        assertFalse(gate.accept(slot, key))
    }

    @Test fun requiresConsentWifiAndDigestThenResumesByByteRange() = runBlocking {
        val bytes = "test fake model data".toByteArray()
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val artifact = GemmaDownload("fixture.litertlm", "https://example.test/fixture", bytes.size.toLong(), hash)
        val dir = tmp.root
        var connected = false
        var requested: Long? = null
        val store = ChoiceModelStore(dir, { if (connected) ModelNetwork.WIFI else ModelNetwork.NONE }) { _, offset, _ ->
            requested = offset
            ModelTransfer(206, "bytes $offset-${bytes.lastIndex}/${bytes.size}", ByteArrayInputStream(bytes.drop(offset.toInt()).toByteArray()))
        }
        assertTrue(runCatching { store.download(artifact, false) {} }.isFailure)
        assertTrue(runCatching { store.download(artifact, true) {} }.isFailure)
        assertNull(requested)
        connected = true
        File(dir, artifact.file+".part").writeBytes(bytes.take(4).toByteArray())
        assertArrayEquals(bytes, store.download(artifact, true) {}.readBytes())
        assertEquals(4L, requested)
        assertNotNull(store.localPath(artifact))
        val bad = artifact.copy(file = "invalid.litertlm", sha256 = "0".repeat(64))
        assertTrue(runCatching { store.download(bad, true) {} }.isFailure)
        assertNull(store.localPath(bad))
    }

    @Test fun requiresSeparateConsentForCellularAndRejectsNoInternet() = runBlocking {
        val bytes = byteArrayOf(1, 2, 3)
        val artifact = GemmaDownload("metered.litertlm", "https://example.test/fixture", bytes.size.toLong(),
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
        var network = ModelNetwork.CELLULAR
        val policies = mutableListOf<Boolean>()
        val store = ChoiceModelStore(tmp.root, { network }) { _, _, allowMetered ->
            policies += allowMetered
            ModelTransfer(200, null, ByteArrayInputStream(bytes))
        }
        assertTrue(runCatching { store.download(artifact, true) {} }.isFailure)
        network = ModelNetwork.NONE
        assertEquals("目前沒有可用的網際網路連線",
            runCatching { store.download(artifact, true, allowMetered = true) {} }.exceptionOrNull()?.message)
        assertTrue(policies.isEmpty())
        network = ModelNetwork.CELLULAR
        assertArrayEquals(bytes, store.download(artifact, true, allowMetered = true) {}.readBytes())
        assertEquals(listOf(true), policies)
        assertTrue(ModelNetwork.ETHERNET.allowsDownload(true))
        assertTrue(ModelNetwork.ETHERNET.allowsDownload(false))
    }

    @Test fun switchingOffWifiStopsUnapprovedTransferAndKeepsPartialBytes() = runBlocking {
        val bytes = byteArrayOf(1, 2, 3)
        val artifact = GemmaDownload("interrupted.litertlm", "https://example.test/fixture", bytes.size.toLong(),
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
        var network = ModelNetwork.WIFI
        val stream = object : ByteArrayInputStream(bytes) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                super.read(buffer, offset, minOf(length, 1)).also { network = ModelNetwork.CELLULAR }
        }
        val store = ChoiceModelStore(tmp.root, { network }) { _, _, _ -> ModelTransfer(200, null, stream) }
        val error = runCatching { store.download(artifact, true) {} }.exceptionOrNull()
        assertEquals("Wi-Fi 中斷，已保留續傳進度", error?.message)
        assertArrayEquals(byteArrayOf(1), File(tmp.root, artifact.file + ".part").readBytes())
        assertFalse(store.hasModelFile(artifact))
    }

    @Test fun switchingFromEthernetToCellularRequiresNewConsentBeforeResume() = runBlocking {
        val bytes = byteArrayOf(1, 2, 3)
        val artifact = GemmaDownload("ethernet.litertlm", "https://example.test/fixture", bytes.size.toLong(),
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
        var network = ModelNetwork.ETHERNET
        val transfers = mutableListOf<Pair<Long, Boolean>>()
        val store = ChoiceModelStore(tmp.root, { network }) { _, offset, allowMetered ->
            transfers += offset to allowMetered
            if (offset == 0L) {
                ModelTransfer(200, null, object : ByteArrayInputStream(bytes) {
                    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                        super.read(buffer, offset, minOf(length, 1)).also { network = ModelNetwork.CELLULAR }
                })
            } else {
                ModelTransfer(206, "bytes $offset-${bytes.lastIndex}/${bytes.size}",
                    ByteArrayInputStream(bytes, offset.toInt(), bytes.size - offset.toInt()))
            }
        }
        val stopped = runCatching { store.download(artifact, allow = true, allowMetered = false) {} }
        assertEquals("網路中斷，已保留續傳進度", stopped.exceptionOrNull()?.message)
        assertArrayEquals(byteArrayOf(1), File(tmp.root, artifact.file + ".part").readBytes())
        assertFalse(store.hasModelFile(artifact))
        assertTrue(runCatching { store.download(artifact, allow = true, allowMetered = false) {} }.isFailure)
        assertEquals(listOf(0L to false), transfers)
        assertArrayEquals(bytes, store.download(artifact, allow = true, allowMetered = true) {}.readBytes())
        assertEquals(listOf(0L to false, 1L to true), transfers)
    }
}
