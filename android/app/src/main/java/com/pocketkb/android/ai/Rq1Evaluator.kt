package com.pocketkb.android.ai

import android.app.Application
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketkb.android.core.KnowledgeBase
import com.pocketkb.android.core.RagEngine
import com.pocketkb.android.core.json
import com.pocketkb.android.core.parsePackJson
import com.pocketkb.android.core.rows
import com.pocketkb.android.core.text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

internal data class Rq1Generation(
    val answer: String,
    val durationMs: Double,
    val firstFragmentMs: Double?,
    val nativeTtftMs: Double?,
    val outputTokens: Int?,
    val decodeTokensPerSecond: Double?,
    val modelLoadMs: Double? = null,
    val execution: Execution? = null,
)

internal data class Rq1ScreenState(
    val running: Boolean = false,
    val completed: Int = 0,
    val status: String = "尚未執行。需要 ARM64 實機與完整下載的 Gemma 4 E2B。",
    val exportFile: File? = null,
)

private val rq1Headers = listOf("run_id", "run_kind", "row_role", "dataset_version", "dataset_sha256",
    "prompt_version", "case_id", "question", "reference_answer", "evidence_chunk_ids",
    "retrieved_chunk_ids", "retrieved_context", "prompt", "prompt_sha256", "model", "model_sha256",
    "runtime", "precision", "backend", "device", "is_emulator", "sample", "status", "answer",
    "duration_ms", "first_fragment_ms", "ttft_ms", "output_tokens", "tokens_per_second",
    "peak_pss_bytes_sampled", "process_lifetime_peak_rss_bytes", "memory_scope", "error")

private fun csvCell(value: Any?): String = "\"" + value?.toString().orEmpty().replace("\"", "\"\"") + "\""
private fun digest(value: ByteArray) = MessageDigest.getInstance("SHA-256").digest(value).joinToString("") { "%02x".format(it) }

internal class Rq1ViewModel(app: Application) : AndroidViewModel(app) {
    private val mutableState = MutableStateFlow(Rq1ScreenState())
    val state = mutableState.asStateFlow()
    private var job: Job? = null
    private val directory = File(app.getExternalFilesDir(null) ?: app.filesDir, "rq1")

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = directory.listFiles()?.filter { it.extension == "csv" }?.maxByOrNull { it.lastModified() }
            if (saved != null) mutableState.update { if (it.running) it else it.copy(exportFile = saved) }
        }
    }

    fun cancel() { job?.cancel() }

    fun start() {
        if (state.value.running) return
        mutableState.update { it.copy(running = true, completed = 0, status = "核對題庫、模型與裝置，準備記錄。") }
        job = viewModelScope.launch {
            try {
                evaluate()
                mutableState.update { it.copy(status = "50 題已完成。請匯出 CSV 後執行桌面參考模型與評分。") }
            } catch (cancelled: CancellationException) {
                mutableState.update { it.copy(status = "已停止，完成的回合保留在 CSV。重新執行會建立新的批次。") }
                throw cancelled
            } catch (error: Exception) {
                mutableState.update { it.copy(status = "評估停止。"+(error.message ?: error.javaClass.simpleName).take(140)) }
            } catch (_: LinkageError) {
                mutableState.update { it.copy(status = "模型執行環境不適用這台裝置。請使用 ARM64 Android 實機。") }
            } catch (_: OutOfMemoryError) {
                mutableState.update { it.copy(status = "裝置記憶體不足，已停止評估。") }
            } finally {
                mutableState.update { it.copy(running = false) }
            }
        }
    }

    private suspend fun evaluate() = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val bytes = app.assets.open("rq1/dataset.json").use { it.readBytes() }
        val dataset = parsePackJson(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"))
        val cases = dataset.rows("cases")
        check(cases.size == 50) { "題庫應有 50 題" }
        val corpus = dataset.rows("corpus").associateBy { it.text("id") }
        check(KnowledgeBase.chunks.size == corpus.size && KnowledgeBase.chunks.all {
            corpus[it.id]?.get("content") == it.content && corpus[it.id]?.get("title") == it.title
        }) { "題庫與目前知識庫不同，請先重新產生題庫" }
        val services = ChoiceModelServices.get(app)
        check(services.selected == ChoiceModelKind.E2B) { "請先在模型設定選擇 Gemma 4 E2B" }
        val artifact = gemmaDownloads.getValue(ChoiceModelKind.E2B)
        check(services.models.localPath(artifact) != null) { "請先完整下載 Gemma 4 E2B" }
        check(directory.mkdirs() || directory.isDirectory)
        val runId = "rq1-"+System.currentTimeMillis()+"-"+UUID.randomUUID().toString().take(8)
        val output = File(directory, "$runId.csv")
        val metadataFile = File(directory, "$runId.json")
        val metadata = mutableMapOf<String, Any?>("run_id" to runId, "run_kind" to "real",
            "dataset_sha256" to digest(bytes), "dataset_version" to dataset.text("version"),
            "status" to "RUNNING", "started_utc" to java.time.Instant.now().toString(),
            "model" to artifact.file, "model_sha256" to artifact.sha256,
            "model_load_ms" to null, "warmup_rows" to 1, "sampling" to "greedy; topK=1; topP=1; temperature=0; seed=0; maxOutputTokens=256",
            "completed" to 0, "memory_note" to "PSS 100ms samples; VmHWM is process-lifetime peak RSS. GPU allocations may be excluded.")
        fun saveMetadata() { metadataFile.writeText(metadata.json().toString(), Charsets.UTF_8) }
        saveMetadata()
        val runPeakPss = AtomicLong(0)
        try {
            output.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writer.appendLine(rq1Headers.joinToString(",", transform = ::csvCell))
                writer.flush()
                mutableState.update { it.copy(exportFile = output) }
                coroutineScope {
                    val sampler = launch(Dispatchers.IO) {
                        while (true) {
                            runPeakPss.updateAndGet { old -> maxOf(old, Debug.getPss().toLong() * 1024) }
                            delay(100)
                        }
                    }
                    try {
                        services.evaluateBatch { kind, model, loadMs ->
                            metadata["model_load_ms"] = loadMs
                            saveMetadata()
                            val rag = RagEngine()
                            // Warm-up is logged explicitly and excluded from the 50-item scoring set.
                            val rows = listOf(cases.first()) + cases
                            rows.forEachIndexed { index, item ->
                                coroutineContext.ensureActive()
                                val warmup = index == 0
                                mutableState.update { it.copy(status = if (warmup) "暖機中，模型載入已另行計時。" else "第 $index / 50 題，本機生成中。") }
                                val matches = rag.retrieve(item.text("question"), topK = 3)
                                val context = matches.joinToString("\n\n") {
                                    "[${it.chunk.id}] ${it.chunk.title}\n${it.chunk.content}\n來源 ${it.chunk.source.agency}｜${it.chunk.source.title}｜${it.chunk.source.url}"
                                }
                                val prompt = "只依據下列知識庫片段，用繁體中文直接簡短回答問題。資料沒有答案時回答「目前知識庫沒有相關資料」。不要補充片段外的主張。\n\n知識庫片段\n$context\n\n問題\n${item.text("question")}"
                                val row = mutableMapOf<String, Any?>("run_id" to runId, "run_kind" to "real",
                                    "row_role" to if (warmup) "warmup" else "evaluation",
                                    "dataset_version" to dataset.text("version"), "dataset_sha256" to digest(bytes),
                                    "prompt_version" to dataset.text("prompt_version"), "case_id" to item.text("id"),
                                    "question" to item.text("question"), "reference_answer" to item.text("reference_answer"),
                                    "evidence_chunk_ids" to item["evidence_chunk_ids"].json(),
                                    "retrieved_chunk_ids" to matches.map { it.chunk.id }.json(), "retrieved_context" to context,
                                    "prompt" to prompt, "prompt_sha256" to digest(prompt.toByteArray()),
                                    "model" to artifact.file, "model_sha256" to artifact.sha256,
                                    "runtime" to "LiteRT-LM 0.16.1", "precision" to "prequantized_litertlm; see pinned artifact",
                                    "backend" to "CPU", "device" to "${Build.MANUFACTURER} ${Build.MODEL}; SDK ${Build.VERSION.SDK_INT}; ${Build.SUPPORTED_ABIS.joinToString()}",
                                    "is_emulator" to (Build.FINGERPRINT.contains("generic") || Build.MODEL.contains("Emulator")),
                                    "sample" to 1, "memory_scope" to "batch_peak_pss_sampled_100ms; process_lifetime_VmHWM",
                                    "status" to "error")
                                try {
                                    val generated = withTimeout(120_000) { model.evaluate(prompt) }
                                    check(generated.answer.isNotBlank()) { "模型回傳空白" }
                                    row.putAll(mapOf("status" to "ok", "answer" to generated.answer,
                                        "duration_ms" to generated.durationMs, "first_fragment_ms" to generated.firstFragmentMs,
                                        "ttft_ms" to generated.nativeTtftMs, "output_tokens" to generated.outputTokens,
                                        "tokens_per_second" to generated.decodeTokensPerSecond))
                                } catch (error: Throwable) {
                                    row["error"] = error.javaClass.simpleName
                                    throw error
                                } finally {
                                    row["peak_pss_bytes_sampled"] = runPeakPss.get()
                                    row["process_lifetime_peak_rss_bytes"] = runCatching {
                                        File("/proc/self/status").useLines { lines ->
                                            lines.firstOrNull { it.startsWith("VmHWM:") }?.trim()?.split(Regex("\\s+"))?.getOrNull(1)?.toLongOrNull()?.times(1024)
                                        }
                                    }.getOrNull()
                                    writer.appendLine(rq1Headers.joinToString(",") { csvCell(row[it]) })
                                    writer.flush()
                                }
                                if (!warmup) {
                                    metadata["completed"] = index
                                    saveMetadata()
                                    mutableState.update { it.copy(completed = index) }
                                }
                            }
                        }
                    } finally { withContext(NonCancellable) { sampler.cancelAndJoin() } }
                }
            }
            metadata["status"] = "COMPLETE"
        } catch (error: Throwable) {
            metadata["status"] = if (error is CancellationException) "CANCELLED" else "FAILED"
            throw error
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                metadata["finished_utc"] = java.time.Instant.now().toString()
                metadata["peak_pss_bytes_sampled"] = runPeakPss.get()
                saveMetadata()
            }
        }
    }
}
