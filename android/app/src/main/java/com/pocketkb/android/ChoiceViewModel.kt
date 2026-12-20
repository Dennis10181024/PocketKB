package com.pocketkb.android

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketkb.android.core.*
import com.pocketkb.android.ai.ComputeMode
import com.pocketkb.android.ai.benchCases
import com.pocketkb.android.ai.benchSummary
import com.pocketkb.android.ai.runBenchRound
import com.pocketkb.android.ai.ChoiceKnowledgeAnswer
import com.pocketkb.android.ai.ChoiceModelKind
import com.pocketkb.android.ai.ChoiceModelServices
import com.pocketkb.android.ai.ModelNetwork
import com.pocketkb.android.ai.ChoiceRequestKey
import com.pocketkb.android.ai.ChoiceReplyGate
import com.pocketkb.android.ai.DebriefRag
import com.pocketkb.android.ai.scenarioRags
import com.pocketkb.android.ai.RagReply
import com.pocketkb.android.ai.CoachContext
import com.pocketkb.android.ai.CoachResult
import com.pocketkb.android.ai.coachContext
import com.pocketkb.android.ai.coachFeedback
import com.pocketkb.android.ai.reasonLength
import com.pocketkb.android.ai.gemmaDownloads
import com.pocketkb.android.data.ChoiceResumeEntity
import com.pocketkb.android.data.DrillHistoryRepository
import com.pocketkb.android.data.DrillSessionEntity
import com.pocketkb.android.data.PocketKbDatabase
import com.pocketkb.android.data.choiceSessionSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.Locale

internal data class ChoiceScreenState(
    val packs: List<PackObject> = emptyList(), val busy: Boolean = true, val preview: PackObject? = null,
    val title: String = "", val view: PackObject? = null, val review: PackObject? = null,
    val observation: String? = null, val error: String? = null,
    val model: ChoiceModelKind = ChoiceModelKind.E2B, val modelStatus: String = "",
    val mode: ComputeMode = ComputeMode.CPU, val comparing: Boolean = false,
    val benchResult: String? = null, val benchStatus: String = "",
    val modelBusy: Boolean = false, val answer: ChoiceKnowledgeAnswer? = null, val answerBusy: Boolean = false,
    val ragSuggestions: List<String> = emptyList(), val ragReply: RagReply? = null,
    val readingSize: Int = 0, val highContrast: Boolean = false,
    val immersive: ChoiceImmersiveSettings = ChoiceImmersiveSettings(),
    val optionsVisible: Boolean = false, val reducedCue: Boolean = false,
    val transferQuiz: PackObject? = null,
    val coach: CoachTurn? = null, val coachRecords: List<PackObject> = emptyList(),
    val e2bDownloaded: Boolean = false, val downloadingModel: Boolean = false,
    val downloadProgress: Float? = null, val downloadBytesText: String = "", val modelStatusIsError: Boolean = false,
)

internal data class CoachTurn(
    val input: ChoiceInput, val optionText: String, val keyDecision: Boolean, val request: ChoiceRequestKey,
    val context: CoachContext, val activeStarted: Long, val reason: String = "", val invalid: Boolean = false,
    val generating: Boolean = false, val result: CoachResult? = null,
)

internal data class ChoiceImmersiveSettings(
    val audio: Boolean = true, val haptic: Boolean = true, val buffer: Int = 3,
    val formal: Boolean = false, val retries: Int = 1, val knowledge: Boolean = false,
    val showScore: Boolean = true, val optionalReasons: Boolean = true,
    val formalOptionalReasons: Boolean = false,
) {
    val asksOptionalReasons get() = if (formal) formalOptionalReasons else optionalReasons
    fun toggleOptionalReasons() = if (formal) copy(formalOptionalReasons = !formalOptionalReasons)
        else copy(optionalReasons = !optionalReasons)
}

internal class ChoiceViewModel(app: Application) : AndroidViewModel(app) {
    private val assets = app.assets
    private val dao = PocketKbDatabase.get(app).drillHistoryDao()
    private val history = DrillHistoryRepository(dao)
    private val models = ChoiceModelServices.get(app)
    private val ai by lazy { models.localAiService(viewModelScope) }
    private val readingPreferences = app.getSharedPreferences("choice-reading", 0)
    private val mutableState = MutableStateFlow(ChoiceScreenState())
    val state = mutableState.asStateFlow()
    private var runtime: ChoiceRuntime? = null
    private var session: ChoiceRuntime.Session? = null
    private var decisionStarted = SystemClock.elapsedRealtime()
    private var pausedAt: Long? = null
    private var inspectionStarted: Long? = null
    private var pausedTotal = 0L
    private val replies = ChoiceReplyGate()
    private var answerJob: Job? = null
    private var ragRequest: String? = null
    private var coachJob: Job? = null
    private var skipSignal: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    internal fun historyBusy() = state.value.busy || coachJob?.isActive == true || answerJob?.isActive == true

    internal fun forgetDrills() {
        invalidateModelReplies()
        session = null
        runtime = null
        inspectionStarted = null
        pausedAt = null
        bufferEndedAtMs = null
        mutableState.update { it.copy(preview = null, title = "", view = null, review = null,
            observation = null, error = null, answer = null, answerBusy = false, ragSuggestions = emptyList(),
            ragReply = null, optionsVisible = false, transferQuiz = null, coach = null, coachRecords = emptyList()) }
    }

    fun skipCoachGeneration() {
        if (state.value.coach?.generating == true) skipSignal?.complete(Unit)
    }

    private var downloadJob: Job? = null
    private var bufferEndedAtMs: Long? = null
    private val schema by lazy { assets.open("packs/schema-v1.json").bufferedReader().use { parsePackJson(it.readText()) } }
    private var transfers: PackObject? = null
    private var rags = emptyMap<String, DebriefRag>()
    private val debriefRag get() = rags[runtime?.pack?.id]
    fun supportsCoach(id: String?) = id in rags

    init {
        execute(force = true) {
            mutableState.value = mutableState.value.copy(model = models.selected, mode = models.mode, benchResult = withContext(Dispatchers.IO) { runCatching { benchFile.takeIf { it.isFile }?.readText() }.getOrNull() })
            val packs = withContext(Dispatchers.IO) {
                transfers = runCatching { assets.open("packs/transfer-v1.json").bufferedReader().use { parsePackJson(it.readText()) } }.getOrNull()
                fun kb(name: String) = assets.open("kb/$name.json").bufferedReader().use { parsePackJson(it.readText()) }
                rags = scenarioRags(kb("fire"), kb("profiles"))
                assets.open("packs/manifest.json").bufferedReader().use { parsePackJson(it.readText()).rows("packs") }
            }
            val (readingSize, highContrast) = withContext(Dispatchers.IO) {
                readingPreferences.getInt("size", 0).coerceIn(0, 2) to readingPreferences.getBoolean("contrast", false)
            }
            val immersive = ChoiceImmersiveSettings(
                readingPreferences.getBoolean("audio", true), readingPreferences.getBoolean("haptic", true),
                readingPreferences.getInt("buffer", 3).coerceIn(0, 8), readingPreferences.getBoolean("formal", false),
                readingPreferences.getInt("retries", 1).coerceIn(1, 3), readingPreferences.getBoolean("knowledge", false),
                showScore = readingPreferences.getBoolean("showScore", true),
                optionalReasons = readingPreferences.getBoolean("optionalReasons", true),
                formalOptionalReasons = readingPreferences.getBoolean("formalOptionalReasons", false),
            )
            val e2bDownloaded = withContext(Dispatchers.IO) { models.models.hasModelFile(gemmaDownloads.getValue(ChoiceModelKind.E2B)) }
            mutableState.value = mutableState.value.copy(packs = packs, readingSize = readingSize, highContrast = highContrast,
                immersive = immersive, e2bDownloaded = e2bDownloaded)
            val saved = dao.choiceResume() ?: return@execute
            val entry = packs.firstOrNull { it["id"] == saved.scenarioId }
            if (entry != null) {
                val loaded = load(entry)
                val restored = runCatching { loaded.restore(saved.payload) }.getOrNull()
                if (restored != null) {
                    val records = dao.researchTurns(restored.id).filter { it.contains("coach_feedback") }.mapNotNull {
                        runCatching { parsePackJson(it) }.getOrNull()?.takeIf { row -> row["eventType"] == "coach_feedback" }
                    }
                    mutableState.update { it.copy(coachRecords = records) }
                    display(loaded, restored)
                    return@execute
                }
            }
            dao.clearChoice()
        }
    }

    private fun execute(force: Boolean = false, work: suspend () -> Unit) {
        if (!force && state.value.busy) return
        mutableState.value = state.value.copy(busy = true, error = null)
        viewModelScope.launch {
            try { work() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { mutableState.value = state.value.copy(error = "無法載入或儲存演練，請再試一次。") }
            finally { mutableState.value = state.value.copy(busy = false) }
        }
    }

    private suspend fun load(entry: PackObject) = withContext(Dispatchers.IO) {
        val file = entry.text("file")
        require(Regex("[a-z0-9-]+\\.json").matches(file))
        val pack = assets.open("packs/$file").use { ChoicePack.load(it.readBytes(), entry.text("sha256"), schema) }
        require(pack.id == entry["id"] && pack.title == entry["title"] &&
            pack.meta["status"] == entry["status"] && pack.meta["contentNotice"] == entry["contentNotice"])
        ChoiceRuntime(pack)
    }

    fun preview(entry: PackObject?) { mutableState.value = state.value.copy(preview = entry, error = null) }
    fun setReadingPreferences(size: Int, contrast: Boolean) {
        require(size in 0..2)
        readingPreferences.edit().putInt("size", size).putBoolean("contrast", contrast).apply()
        mutableState.update { it.copy(readingSize = size, highContrast = contrast) }
    }
    fun setImmersive(value: ChoiceImmersiveSettings) {
        if (value.formal) invalidateModelReplies()
        readingPreferences.edit().putBoolean("audio", value.audio).putBoolean("haptic", value.haptic)
            .putInt("buffer", value.buffer).putBoolean("formal", value.formal).putInt("retries", value.retries)
            .putBoolean("knowledge", value.knowledge).putBoolean("showScore", value.showScore)
            .putBoolean("optionalReasons", value.optionalReasons)
            .putBoolean("formalOptionalReasons", value.formalOptionalReasons).apply()
        mutableState.update { it.copy(immersive = value) }
    }
    fun start() = execute {
        val entry = state.value.preview ?: return@execute
        val loaded = load(entry)
        val fresh = loaded.start()
        persist(loaded, fresh)
        display(loaded, fresh)
    }

    private fun display(engine: ChoiceRuntime, target: ChoiceRuntime.Session) {
        val view = engine.snapshot(target)
        val review = if (view["decision"] == null) engine.debrief(target) else null
        val hazard = engine.pack.meta.text("hazard")
        val quiz = transfers?.get("hazards")?.obj()?.get(hazard)?.obj()?.let { it + ("locations" to transfers?.get("locations")) }
        val previous = engine.records(target).lastOrNull { it["optionId"] != null && it["eventType"] != "transfer" }
        val decision = view["decision"]?.obj()
        val suggestions = if (review != null && supportsCoach(engine.pack.id)) {
            val mistakes = target.data.rows("history").filter { it["optionClass"] != "correct" }.map { it.text("optionId") }
            rags[engine.pack.id]?.suggestions(mistakes).orEmpty()
        } else emptyList()
        runtime = engine
        session = target
        bufferEndedAtMs = null
        mutableState.value = state.value.copy(title = engine.pack.title, view = view + ("hazard" to hazard), review = review, preview = null,
            observation = null, optionsVisible = false, transferQuiz = quiz, ragSuggestions = suggestions, coach = null,
            reducedCue = previous?.get("hazards")?.list().orEmpty().isNotEmpty() || decision?.get("id") in setOf("main", "aftershock"))
        inspectionStarted = null
        invalidateModelReplies()
    }

    private fun invalidateModelReplies() {
        replies.clear()
        ragRequest?.let(ai::cancel)
        ragRequest = null
        answerJob?.cancel()
        mutableState.value = state.value.copy(answer = null, answerBusy = false, ragReply = null)
    }

    fun cancelReviewQuestion() = invalidateModelReplies()

    private fun key(engine: ChoiceRuntime, target: ChoiceRuntime.Session, view: PackObject): ChoiceRequestKey {
        val data = view.getValue("state").obj()
        val decision = data.text("decisionId")
        val occurrence = target.data.rows("history").count { it["decisionId"] == decision } + 1
        return ChoiceRequestKey(engine.pack.digest, target.id, view.number("attempt"), decision, occurrence, UUID.randomUUID().toString())
    }

    fun reveal(revision: Int) {
        val view = state.value.view ?: return
        if (view["decision"] == null || view["revision"] != revision || state.value.optionsVisible) return
        decisionStarted = SystemClock.elapsedRealtime()
        bufferEndedAtMs = System.currentTimeMillis()
        pausedTotal = 0
        if (pausedAt != null) pausedAt = decisionStarted
        inspectionStarted = null
        mutableState.update { it.copy(optionsVisible = true) }
    }

    fun transfer(locationId: String, option: PackObject) = execute {
        val engine = runtime ?: return@execute
        val target = session ?: return@execute
        engine.recordTransfer(target, locationId, option.text("id"), option.flag("safe"))
        persist(engine, target, record = true)
    }

    fun askKnowledge(question: String) {
        val text = question.trim().take(160)
        if (text.isBlank() || state.value.review == null) return
        val engine = runtime ?: return
        val target = session ?: return
        val request = key(engine, target, engine.snapshot(target))
        answerJob?.cancel()
        replies.expect(ChoiceReplyGate.Slot.KNOWLEDGE, request)
        mutableState.value = state.value.copy(answer = null, answerBusy = true)
        answerJob = viewModelScope.launch {
            val outcome = models.assistant.answer(text)
            if (replies.accept(ChoiceReplyGate.Slot.KNOWLEDGE, request)) mutableState.value = state.value.copy(answer = outcome, answerBusy = false)
        }
    }

    fun askRag(question: String, suggested: Boolean) {
        val engine = runtime ?: return
        val target = session ?: return
        val rag = debriefRag ?: return
        if (state.value.review == null || state.value.immersive.formal ||
            state.value.answerBusy || state.value.busy || question.isBlank()) return
        val view = engine.snapshot(target)
        val request = key(engine, target, view)
        ragRequest = request.requestId
        replies.expect(ChoiceReplyGate.Slot.KNOWLEDGE, request)
        mutableState.update { it.copy(ragReply = null, answerBusy = true) }
        answerJob = viewModelScope.launch {
            val result = rag.answer(question, suggested, request.requestId,
                now = { SystemClock.elapsedRealtimeNanos() / 1_000_000.0 }, service = ai)
            if (!replies.accept(ChoiceReplyGate.Slot.KNOWLEDGE, request)) return@launch
            val row = result.record + mapOf("sessionId" to target.id, "attempt" to view["attempt"],
                "revision" to view["revision"], "scenarioId" to engine.pack.id, "packVersion" to engine.pack.meta["version"],
                "packDigest" to engine.pack.digest, "requestId" to request.requestId)
            val saved = try { dao.appendChoiceTurn(target.id, row.json().toString()); true }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { false }
            mutableState.update { it.copy(ragReply = result, answerBusy = false,
                error = if (saved) it.error else "這次問答可查看，但紀錄儲存失敗。") }
        }
    }

    fun selectModel(kind: ChoiceModelKind) = modelWork("正在切換模型") {
        invalidateModelReplies()
        models.select(kind)
        mutableState.value = state.value.copy(model = kind, modelStatus = when {
            kind == ChoiceModelKind.OFF -> "使用固定旁白與知識庫原文。"
            kind == ChoiceModelKind.LLAMA && !models.gguf.isFile -> "選擇本機 GGUF 檔案後才可使用。"
            else -> "將在下一次教練回饋或回顧問答檢查模型。"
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
                modelStatus = "模型已通過 SHA-256 驗證。", downloadProgress = null, downloadBytesText = "") }
            if (kind == ChoiceModelKind.E2B && state.value.model == kind) prepareDebrief()
        }
    }

    fun pauseModelDownload() { if (state.value.downloadingModel) downloadJob?.cancel() }

    private val benchFile get() = File(getApplication<Application>().noBackupFilesDir, "backend-comparison.json")
    private var comparison: Job? = null
    fun stopComparison() { comparison?.cancel() }

    fun setBackend(mode: ComputeMode) = modelWork("正在切換運算模式") {
        models.setMode(mode)
        mutableState.update { it.copy(mode = mode, modelStatus = "已選擇 ${mode.label}，下次載入時套用。") }
    }

    fun compare() {
        if (state.value.modelBusy || state.value.busy || !state.value.e2bDownloaded ||
            state.value.model != ChoiceModelKind.E2B || state.value.view != null) return
        mutableState.update { it.copy(modelBusy = true, comparing = true, benchStatus = "正在準備同一組題目…", modelStatus = "") }
        comparison = viewModelScope.launch(Dispatchers.IO) {
            val rows = mutableListOf<PackObject>()
            var outcome = "completed"
            try {
                val inputs = state.value.packs.filter { it["id"] in setOf("drill_fire_dorm","earthquake_school","flood_low_home_draft") }.associate { it.text("id") to load(it) }
                val cases = benchCases(inputs, rags)
                for (mode in listOf(ComputeMode.CPU, ComputeMode.GPU)) {
                    mutableState.update { it.copy(benchStatus = "${mode.label} 載入模型中…") }
                    models.compareBatch(mode) { _, model, loadMs ->
                        runBenchRound(mode, cases, model, loadMs, { i ->
                            val progress = if (i == 0) "暖機中" else "第 $i / 6 題"
                            mutableState.update { it.copy(benchStatus = "${mode.label} · ${models.lastExecution?.label} · $progress") }
                        }, { rows.add(it) })
                    }
                }
            } catch (e: CancellationException) {
                outcome = "cancelled"
                throw e
            } catch (e: Throwable) {
                if (e !is Exception && e !is LinkageError && e !is OutOfMemoryError) throw e
                outcome = "error"
            } finally {
                val status = when (outcome) {
                    "completed" -> "比較完成。"
                    "cancelled" -> "已停止比較。"
                    else -> "比較中斷，請確認模型已下載、裝置支援且記憶體足夠。"
                }
                val report = (parsePackJson(models.performanceDocument(emptyList())) + mapOf(
                    "suite" to "offline-6-v1", "status" to outcome, "startedOrder" to listOf("CPU", "GPU"),
                    "responses" to rows)).json().toString()
                val saved = runCatching { benchFile.writeText(report) }.isSuccess
                mutableState.update { it.copy(modelBusy = false, comparing = false, benchResult = report,
                    benchStatus = status + benchSummary(rows) + if (saved) "" else "未能保存紀錄，請先匯出。", modelStatus = "演練將使用${models.mode.label}模式。") }
            }
        }
    }

    fun loadDebriefModel() = modelWork("正在載入 Gemma 4 E2B…") { prepareDebrief() }

    private suspend fun prepareDebrief() {
        mutableState.update { it.copy(modelStatus = "正在載入 Gemma 4 E2B…") }
        val loaded = models.prepareDebrief()
        val status = when {
            loaded -> "Gemma 4 E2B 已載入，可離線使用。" + models.lastExecution?.label.orEmpty()
            !models.debriefAbiSupported -> "此裝置的原生架構不支援載入 Gemma。教練會提供固定回饋，問答仍可查閱原文。"
            else -> "模型檔已下載，但這台裝置目前無法載入。教練會提供固定回饋，問答仍可查閱原文。"
        }
        mutableState.update { it.copy(modelStatus = status, modelStatusIsError = !loaded) }
    }

    fun importModel(uri: Uri) = modelWork("匯入本地 GGUF") {
        invalidateModelReplies()
        models.select(ChoiceModelKind.OFF)
        mutableState.value = state.value.copy(model = ChoiceModelKind.OFF)
        withContext(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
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

    private fun modelWork(message: String, download: Boolean = false, work: suspend () -> Unit) {
        if (state.value.modelBusy) return
        mutableState.update { it.copy(modelBusy = true, downloadingModel = download, modelStatus = message, modelStatusIsError = false) }
        val job = viewModelScope.launch {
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
            finally { mutableState.update { it.copy(modelBusy = false, downloadingModel = false,
                downloadProgress = null, downloadBytesText = "") } }
        }
        if (download) downloadJob = job
    }

    private suspend fun persist(engine: ChoiceRuntime, target: ChoiceRuntime.Session, record: Boolean = false) {
        val (payload, rows) = withContext(Dispatchers.Default) { engine.save(target) to engine.records(target) }
        val turn = if (record) rows.lastOrNull()?.json()?.toString() else null
        dao.persistChoice(ChoiceResumeEntity(scenarioId = engine.pack.id, payload = payload),
            target.id, turn, historySummary(engine, target, rows))
    }

    private suspend fun historySummary(
        engine: ChoiceRuntime, target: ChoiceRuntime.Session, rows: List<PackObject>, exited: Boolean = false,
    ): DrillSessionEntity {
        val old = dao.sessionById(target.id)
        val ending = engine.snapshot(target)["state"]?.obj()?.get("ending")?.obj()
        val outcome = ending?.get("type") as? String ?: if (exited) "EXITED" else "CONTINUE"
        val now = System.currentTimeMillis()
        return choiceSessionSummary(target.id, engine.pack.id, engine.pack.meta.text("title"), rows,
            startedAtMs = old?.startedAtMs ?: now.takeIf { rows.isEmpty() },
            endedAtMs = old?.endedAtMs?.takeIf { old.outcome == outcome } ?: now,
            outcome = outcome, totalSteps = engine.pack.data.rows("decisions").size)
    }

    fun inspect(ask: Boolean) {
        if (state.value.busy) return
        val engine = runtime ?: return
        val target = session ?: return
        val text = if (ask) engine.ask(target) else engine.observe(target)
        if (inspectionStarted == null) inspectionStarted = SystemClock.elapsedRealtime() - pausedTotal
        mutableState.value = state.value.copy(observation = text)
    }

    // Take both endpoints on the same foreground clock, including an open pause.
    private fun activeTime(now: Long) = (pausedAt ?: now) - pausedTotal

    fun background(paused: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (paused && pausedAt == null) pausedAt = now
        if (!paused) pausedAt?.let { pausedTotal += now - it; pausedAt = null }
    }

    fun choose(optionId: String, revision: Int) = execute {
        val engine = runtime ?: return@execute
        val target = session ?: return@execute
        val view = engine.snapshot(target)
        if (view.number("revision") != revision || !state.value.optionsVisible || state.value.coach != null) return@execute
        val decision = view.getValue("decision").obj()
        val now = SystemClock.elapsedRealtime()
        fun millis(value: Long) = value.coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
        val input = ChoiceInput(decision.text("id"), optionId, "choice-$revision", revision,
            millis(now-decisionStarted-pausedTotal), inspectionStarted?.let { millis(now-pausedTotal-it) } ?: 0, millis(pausedTotal), bufferEndedAtMs)
        val config = engine.pack.data["coach"]?.obj() ?: debriefRag?.profile
        if (config == null) {
            settle(engine, target, input)
        } else {
            val keyDecision = input.decisionId in config.getValue("keyDecisions").list()
            val option = decision.rows("options").first { it["id"] == optionId }
            val context = coachContext(engine.pack.data, input.decisionId, optionId, view.getValue("state").obj(), config)
            mutableState.update { it.copy(coach = CoachTurn(input, option.text("text"), keyDecision, key(engine, target, view), context, activeTime(now))) }
            if (!keyDecision && !state.value.immersive.asksOptionalReasons) sendCoachReason("not_asked")
        }
    }

    fun editCoachReason(text: String) {
        val turn = state.value.coach ?: return
        if (!turn.generating && turn.result == null)
            mutableState.update { it.copy(coach = turn.copy(reason = text.take(320), invalid = false)) }
    }

    fun sendCoachReason(skipped: String? = null) {
        val previous = state.value.coach ?: return
        if (previous.generating || previous.result != null || skipped != null && previous.keyDecision) return
        val count = reasonLength(previous.reason)
        if (previous.keyDecision && count < 4) {
            mutableState.update { it.copy(coach = previous.copy(invalid = true)) }
            return
        }
        val rag = debriefRag ?: return
        val timing = (activeTime(SystemClock.elapsedRealtime()) - previous.activeStarted).coerceAtLeast(0L)
        val turn = previous.copy(generating = true, invalid = false, reason = if (skipped == null) previous.reason else "")
        mutableState.update { it.copy(coach = turn) }
        val engine = runtime ?: return
        val target = session ?: return
        val skip = kotlinx.coroutines.CompletableDeferred<Unit>()
        skipSignal = skip
        coachJob = viewModelScope.launch {
            val request = turn.request
            val result = try { coachFeedback(rag, turn.context, turn.reason, skipped, request.requestId, ai, skip = skip) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { CoachResult(rag.coachFallback(turn.context, turn.reason), "model_error", true) }
            if (state.value.coach?.request != request) return@launch
            skipSignal = null
            val generation = result.generation
            val row = mapOf("eventType" to "coach_feedback", "requestId" to request.requestId,
                "sessionId" to target.id, "attempt" to request.attempt, "revision" to turn.input.revision,
                "scenarioId" to engine.pack.id, "packVersion" to engine.pack.meta["version"], "packDigest" to engine.pack.digest,
                "evaluatorVersion" to 1, "inputSource" to "choice", "decisionId" to request.decisionId,
                "occurrence" to request.occurrence, "optionId" to turn.input.optionId, "optionText" to turn.optionText,
                "keyDecision" to turn.keyDecision, "reason" to turn.reason, "skipped" to (skipped != null),
                "generationSkipped" to (result.validation == "user_skipped"),
                "reasonLength" to if (skipped == null) count else 0, "reasonTimeMs" to timing, "response" to result.text,
                "saferOptionText" to result.saferOptionText, "misconceptionIds" to result.misconceptionIds,
                "modelAnswer" to generation?.text, "validation" to result.validation, "fallback" to result.fallback,
                "requestedBackend" to generation?.execution?.requested?.name, "actualBackend" to generation?.execution?.actual?.name,
                "backendFallback" to generation?.execution?.fallback, "promptChars" to generation?.promptChars, "ttftMs" to generation?.ttftMs, "totalMs" to (generation?.latencyMs ?: 0),
                "modelLoadMs" to generation?.modelLoadMs,
                "tokensPerSecond" to generation?.tokensPerSec, "modelVersion" to generation?.model,
                "passageIds" to result.passages.map { it.id })
            mutableState.update { it.copy(coach = turn.copy(generating = false, result = result), coachRecords = it.coachRecords + row) }
            saveCoachRecord(target.id, row)
            val late = generation?.late?.await() ?: return@launch
            val lateText = late.text ?: return@launch
            saveCoachRecord(target.id, row + mapOf("eventType" to "coach_feedback_late", "modelAnswer" to lateText,
                "validation" to rag.validateCoach(lateText.trim(), result.passages, turn.context, turn.reason),
                "ttftMs" to late.ttftMs, "totalMs" to late.latencyMs, "modelLoadMs" to late.modelLoadMs,
                "tokensPerSecond" to late.tokensPerSec, "modelVersion" to late.model))
        }
    }

    private suspend fun saveCoachRecord(sessionId: String, row: PackObject) {
        try { dao.appendChoiceTurn(sessionId, row.json().toString()) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            if (session?.id == sessionId) mutableState.update { it.copy(error = "這次教練回饋可查看，但紀錄儲存失敗。") }
        }
    }

    fun continueCoach() = execute {
        val turn = state.value.coach?.takeIf { it.result != null } ?: return@execute
        val engine = runtime ?: return@execute
        val target = session ?: return@execute
        if (engine.snapshot(target).number("revision") == turn.input.revision) settle(engine, target, turn.input)
    }

    private suspend fun settle(engine: ChoiceRuntime, current: ChoiceRuntime.Session, input: ChoiceInput) {
        val target = engine.restore(engine.save(current))
        engine.submitChoice(target, input)
        persist(engine, target, record = true)
        display(engine, target)
    }

    fun retry() = execute {
        val engine = runtime ?: return@execute
        val current = session ?: return@execute
        val prefs = state.value.immersive
        if (prefs.formal && engine.snapshot(current).number("attempt") - 1 >= prefs.retries) return@execute
        val target = engine.restore(engine.save(current))
        engine.retry(target)
        persist(engine, target, record = true)
        display(engine, target)
    }

    fun exit() = execute {
        val engine = runtime ?: return@execute
        val target = session ?: return@execute
        val view = engine.snapshot(target)
        val turn = if (view["decision"] == null) null else {
            val record = mapOf("sessionId" to target.id, "attempt" to view["attempt"], "revision" to view["revision"],
                "scenarioId" to engine.pack.id, "packVersion" to engine.pack.meta["version"], "packDigest" to engine.pack.digest,
                "evaluatorVersion" to 1, "inputSource" to "choice", "ending" to "EXITED")
            record.json().toString()
        }
        dao.exitChoice(target.id, turn, historySummary(engine, target, engine.records(target), exited = true))
        runtime = null
        session = null
        state.value.coach?.takeIf { it.generating }?.let { ai.cancel(it.request.requestId); coachJob?.cancel() }
        invalidateModelReplies()
        mutableState.value = state.value.copy(view = null, review = null, observation = null, coach = null, coachRecords = emptyList())
    }

    suspend fun export(sessionId: String): String = history.exportResearch(sessionId)

    suspend fun exportPerformance(sessionId: String?): String = withContext(Dispatchers.IO) {
        models.performanceDocument(sessionId?.let { dao.researchTurns(it) }.orEmpty())
    }
}
