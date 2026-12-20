package com.pocketkb.android.ai

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

internal data class ModelState(
    val model: ChoiceModelKind, val mode: ComputeMode,
    val modelBusy: Boolean = false, val modelStatus: String = "", val modelStatusIsError: Boolean = false,
    val downloadingModel: Boolean = false, val downloadProgress: Float? = null, val downloadBytesText: String = "",
    val e2bDownloaded: Boolean = false, val partialBytes: Long = 0, val freeBytes: Long = 0,
    val loading: Boolean = false, val execution: Execution? = null, val problem: String? = null,
    val corrupt: Boolean = false, val supported: Boolean = true,
    val selectionEpoch: Long = 0, val selectionChanging: Boolean = false,
) {
    val summary get() = when {
        model == ChoiceModelKind.OFF -> "AI 已停用，可直接查閱"
        model != ChoiceModelKind.E2B -> "目前選用 ${model.label}，引導需 E2B"
        !supported -> "裝置不支援 E2B，可直接查閱"
        downloadingModel -> downloadBytesText.ifBlank { modelStatus }
        modelBusy && modelStatus.isNotBlank() -> modelStatus
        loading -> "E2B 驗證及載入中"
        execution != null -> "E2B 已載入 · " + execution.label
        corrupt -> "模型驗證失敗，請重新下載"
        problem != null -> problem
        e2bDownloaded -> "E2B 已下載，提問時載入"
        partialBytes > 0 -> "E2B 未完成，可續傳"
        else -> "E2B 未下載，可直接查閱"
    }
}

// Process-scoped download and settings only. Never hold a screen, question or drill session.
internal class ModelControls(private val context: Context, private val models: ChoiceModelServices) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(ModelState(models.selected, models.mode, supported = models.debriefAbiSupported))
    val state = mutableState.asStateFlow()
    private var downloadJob: Job? = null
    private val artifact = gemmaDownloads.getValue(ChoiceModelKind.E2B)

    init { refreshFile() }

    fun refreshFile() {
        val downloaded = models.models.hasModelFile(artifact)
        val partial = models.models.partialBytes(artifact)
        val free = context.noBackupFilesDir.usableSpace
        mutableState.update { it.copy(e2bDownloaded = downloaded, partialBytes = partial, freeBytes = free) }
    }

    fun runtime(loading: Boolean = false, execution: Execution? = null, problem: String? = null, corrupt: Boolean = false) {
        mutableState.update { it.copy(loading = loading, execution = execution, problem = problem,
            corrupt = corrupt || (it.corrupt && execution == null),
            modelStatus = if (it.modelBusy) it.modelStatus else "", modelStatusIsError = false) }
    }

    fun beginComparison(): Boolean {
        val current = state.value
        if (current.modelBusy || current.corrupt || !current.e2bDownloaded || current.model != ChoiceModelKind.E2B) return false
        mutableState.update { it.copy(modelBusy = true, modelStatus = "正在比較 CPU 與 GPU") }
        return true
    }

    fun endComparison() {
        mutableState.update { it.copy(modelBusy = false, modelStatus = "已選擇 ${it.mode.label} 模式。") }
    }

    fun selectModel(kind: ChoiceModelKind) = modelWork("正在切換模型", changesSelection = true) {
        models.select(kind)
        mutableState.value = state.value.copy(model = kind, modelStatus = when {
            kind == ChoiceModelKind.OFF -> "使用固定旁白與知識庫原文。"
            kind == ChoiceModelKind.LLAMA && !models.gguf.isFile -> "選擇本機 GGUF 檔案後才可使用。"
            else -> "已選擇 ${kind.label}，首次使用時檢查模型。"
        })
    }

    fun modelNetwork() = models.models.networkType()

    fun downloadModel(kind: ChoiceModelKind, confirmed: Boolean, allowMetered: Boolean = false) {
        if (!confirmed || state.value.modelBusy) return
        if (modelNetwork() == ModelNetwork.NONE) {
            mutableState.update { it.copy(modelStatus = "目前沒有可用的網際網路連線，請連上 Wi-Fi 或行動網路後再試。",
                modelStatusIsError = true, downloadProgress = null, downloadBytesText = "") }
            return
        }
        modelWork("準備下載", download = true) {
            val artifact = gemmaDownloads.getValue(kind)
            var lastPercent = -1L
            models.models.download(artifact, allow = true, allowMetered = allowMetered) { downloaded ->
                val percent = downloaded * 100 / artifact.bytes
                if (lastPercent != percent) {
                    lastPercent = percent
                    val bytes = String.format(Locale.TAIWAN, "%,d / %,d MB", downloaded / 1_000_000, artifact.bytes / 1_000_000)
                    mutableState.update { it.copy(
                        modelStatus = if (percent == 100L) "下載完成，正在驗證 SHA-256…" else "正在下載模型",
                        downloadProgress = percent / 100f, downloadBytesText = "已下載 $percent%（$bytes）",
                    ) }
                }
            }
            mutableState.update { it.copy(e2bDownloaded = it.e2bDownloaded || kind == ChoiceModelKind.E2B, downloadingModel = false,
                corrupt = it.corrupt && kind != ChoiceModelKind.E2B,
                modelStatus = "模型已通過 SHA-256 驗證。", downloadProgress = null, downloadBytesText = "") }
            if (kind == ChoiceModelKind.E2B && state.value.model == kind) prepareDebrief()
        }
    }

    fun pauseModelDownload() { if (state.value.downloadingModel) downloadJob?.cancel() }

    fun setBackend(mode: ComputeMode) = modelWork("正在切換運算模式", changesSelection = true) {
        models.setMode(mode)
        mutableState.update { it.copy(mode = mode, modelStatus = "已選擇 ${mode.label}，下次載入時套用。") }
    }

    fun loadDebriefModel() = modelWork("正在載入 Gemma 4 E2B…") { prepareDebrief() }

    private suspend fun prepareDebrief() {
        mutableState.update { it.copy(modelStatus = "正在載入 Gemma 4 E2B…") }
        val loaded = models.prepareDebrief()
        val problem = state.value.problem
        val status = when {
            loaded -> "Gemma 4 E2B 已載入，可離線使用。" + models.lastExecution?.label.orEmpty()
            problem != null -> problem
            !models.debriefAbiSupported -> "此裝置的原生架構不支援載入 Gemma。教練會提供固定回饋，問答仍可查閱原文。"
            else -> "模型檔已下載，但這台裝置目前無法載入。教練會提供固定回饋，問答仍可查閱原文。"
        }
        mutableState.update { it.copy(modelStatus = status, modelStatusIsError = !loaded) }
    }

    fun importModel(uri: Uri) = modelWork("匯入本地 GGUF", changesSelection = true) {
        models.select(ChoiceModelKind.OFF)
        mutableState.value = state.value.copy(model = ChoiceModelKind.OFF)
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val part = File(models.gguf.parentFile, models.gguf.name+".part")
            try {
                requireNotNull(resolver.openInputStream(uri)).use { input ->
                    val header = ByteArray(4)
                    require(input.read(header) == 4 && header.decodeToString() == "GGUF") { "請選擇有效的 GGUF 檔案" }
                    part.outputStream().use { output -> output.write(header); input.copyTo(output) }
                }
                Files.move(part.toPath(), models.gguf.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } finally {
                part.delete()
            }
        }
        models.select(ChoiceModelKind.LLAMA)
        mutableState.value = state.value.copy(model = ChoiceModelKind.LLAMA, modelStatus = "GGUF 已匯入。")
    }

    private fun modelWork(
        message: String, download: Boolean = false, changesSelection: Boolean = false, work: suspend () -> Unit,
    ) {
        if (state.value.modelBusy) return
        mutableState.update { it.copy(modelBusy = true, downloadingModel = download, modelStatus = message,
            modelStatusIsError = false, selectionChanging = changesSelection,
            selectionEpoch = it.selectionEpoch + if (changesSelection) 1 else 0) }
        val job = scope.launch {
            try { work() }
            catch (cancelled: CancellationException) {
                if (download) mutableState.update { it.copy(modelStatus = "已暫停。再次選擇下載或續傳即可繼續。") }
                throw cancelled
            }
            catch (error: Exception) {
                val detail = error.message?.takeIf { it.length < 90 && it.any { ch -> ch in '\u4e00'..'\u9fff' } }
                mutableState.update { it.copy(modelStatus = detail ?: if (download)
                    "下載中斷。請確認網路，然後選擇續傳。"
                else "無法完成模型準備，可繼續使用固定回饋與原文。", modelStatusIsError = true) }
            }
            finally {
                refreshFile()
                mutableState.update { it.copy(modelBusy = false, downloadingModel = false, selectionChanging = false,
                    downloadProgress = null, downloadBytesText = "") }
            }
        }
        if (download) downloadJob = job
    }
}
