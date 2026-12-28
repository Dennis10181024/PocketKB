package com.pocketkb.android

import android.app.Application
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
import com.pocketkb.android.ai.ChoiceRequestKey
import com.pocketkb.android.ai.ChoiceReplyGate
import com.pocketkb.android.ai.DebriefRag
import com.pocketkb.android.ai.scenarioRags
import com.pocketkb.android.ai.RagReply
import com.pocketkb.android.ai.CoachContext
import com.pocketkb.android.ai.CoachResult
import com.pocketkb.android.ai.coachContext
import com.pocketkb.android.ai.coachFeedback
import com.pocketkb.android.ai.coachFollowUp
import com.pocketkb.android.ai.reasonLength
import com.pocketkb.android.data.ChoiceResumeEntity
import com.pocketkb.android.data.DrillHistoryRepository
import com.pocketkb.android.data.DrillSessionEntity
import com.pocketkb.android.data.PocketKbDatabase
import com.pocketkb.android.data.choiceSessionSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

internal data class ChoiceScreenState(
    val study: List<PackObject> = emptyList(), val packs: List<PackObject> = emptyList(), val busy: Boolean = true, val preview: PackObject? = null,
    val title: String = "", val view: PackObject? = null, val review: PackObject? = null,
    val chat: List<PackObject> = emptyList(), val observations: List<String> = emptyList(),
    val previewOption: String? = null, val draft: String = "",
    val observation: String? = null, val error: String? = null,
    val comparing: Boolean = false,
    val benchResult: String? = null, val benchStatus: String = "",
    val answer: ChoiceKnowledgeAnswer? = null, val answerBusy: Boolean = false,
    val ragSuggestions: List<String> = emptyList(), val ragReply: RagReply? = null,
    val readingSize: Int = 0, val highContrast: Boolean = false,
    val immersive: ChoiceImmersiveSettings = ChoiceImmersiveSettings(),
    val optionsVisible: Boolean = false, val reducedCue: Boolean = false,
    val transferQuiz: PackObject? = null,
    val coach: CoachTurn? = null, val coachRecords: List<PackObject> = emptyList(),
)

internal data class CoachTurn(
    val input: ChoiceInput, val optionText: String, val keyDecision: Boolean, val request: ChoiceRequestKey,
    val context: CoachContext, val activeStarted: Long, val reason: String = "", val invalid: Boolean = false,
    val generating: Boolean = false, val result: CoachResult? = null,
    val scene: PackObject? = null, val followQuestion: String? = null, val reflecting: Boolean = false,
    val reflection: PackObject? = null, val reasonMs: Long? = null,
    val answerDraft: String = "",
    val reasonIndex: Int? = null, val answerIndex: Int? = null,
    val reasonStatus: String = "draft",
    val askInfo: PackObject = emptyMap(), val askStarted: Long = 0L,
) {
    val guide get() = scene?.get("guidance")?.obj()?.get(input.optionId)?.obj()
    val asking get() = generating && followQuestion != null && reflection == null
    val activeRequestId get() = request.requestId + if (asking) "-follow" else ""
    fun responseFor(option: PackObject) = scene?.get("responses")?.obj()?.get(option["id"]) as? String ?: option.text("text")
    val needsReason get() = keyDecision || followQuestion != null
}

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

    private val writes = kotlinx.coroutines.sync.Mutex()
    private var saving: Job? = null
    private var epoch = 0
    private fun stopSaving() { epoch++; saving?.cancel() }

    private fun abandonCoach() {
        val turn = state.value.coach ?: return
        mutableState.update { it.copy(coach = null) }
        if (turn.generating) {
            coachJob?.cancel()
            ai.cancel(turn.activeRequestId)
        }
        skipSignal = null
    }

    internal fun forgetDrills() {
        abandonCoach()
        stopSaving()
        invalidateModelReplies()
        session = null
        runtime = null
        debriefRag = null
        inspectionStarted = null
        pausedAt = null
        bufferEndedAtMs = null
        mutableState.update { it.copy(chat = emptyList(), observations = emptyList(), draft = "", previewOption = null, preview = null, title = "", view = null, review = null,
            observation = null, error = null, answer = null, answerBusy = false, ragSuggestions = emptyList(),
            ragReply = null, optionsVisible = false, transferQuiz = null, coach = null, coachRecords = emptyList()) }
    }

    fun skipCoachGeneration() {
        if (state.value.coach?.generating == true) skipSignal?.complete(Unit)
    }

    val controls = models.controls
    private var bufferEndedAtMs: Long? = null
    private val schema by lazy { assets.open("packs/schema-v1.json").bufferedReader().use { parsePackJson(it.readText()) } }
    private var transfers: PackObject? = null
    private var scenes: PackObject = emptyMap()
    private var studyScenes: PackObject = emptyMap()
    fun scenesFor(id: String): PackObject? {
        val preview = state.value.preview
        val study = if (preview != null) preview.flag("guided")
            else state.value.study.any { it["sha256"] == runtime?.pack?.digest }
        return if (study) studyScenes[id]?.obj() else scenes[id]?.obj()
    }
    private var rags = emptyMap<String, DebriefRag>()
    private var debriefRag: DebriefRag? = null
    fun supportsCoach(id: String?) = id in rags

    init {
        execute(force = true) {
            mutableState.value = mutableState.value.copy(benchResult = withContext(Dispatchers.IO) { runCatching { benchFile.takeIf { it.isFile }?.readText() }.getOrNull() })
            val study = withContext(Dispatchers.IO) {
                fun guided(file: String) = assets.open("packs/guided/$file.json").bufferedReader().use { parsePackJson(it.readText()) }
                studyScenes = guided("scenes")
                guided("manifest").rows("packs").map { it + ("guided" to true) }.also { entries ->
                    require(entries.size == 5 && entries.map { it.text("id") }.toSet() == researchIds)
                }
            }
            val packs = withContext(Dispatchers.IO) {
                scenes = assets.open("packs/scenes.json").bufferedReader().use { parsePackJson(it.readText()) }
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
            mutableState.value = mutableState.value.copy(study = study, packs = packs, readingSize = readingSize, highContrast = highContrast,
                immersive = immersive)
            val saved = dao.choiceResume() ?: return@execute
            val digest = parsePackJson(saved.payload)["digest"]
            val entry = (packs + study).firstOrNull { it["id"] == saved.scenarioId && it["sha256"] == digest }
            if (entry != null) {
                val loaded = load(entry)
                val restored = runCatching { loaded.restore(saved.payload) }.getOrNull()
                if (restored != null) {
                    val records = dao.researchTurns(restored.id).filter { it.contains("coach_feedback") }.mapNotNull {
                        runCatching { parsePackJson(it) }.getOrNull()?.takeIf { row -> row["eventType"] == "coach_feedback" }
                    }
                    mutableState.update { it.copy(coachRecords = records) }
                    display(loaded, restored)
                    val chat = parsePackJson(saved.payload)["dialogue"]?.obj()
                    if (chat?.get("version") == 1) {
                        val view = loaded.snapshot(restored)
                        if (view["decision"] != null && chat.flag("visible")) {
                            reveal(view.number("revision"))
                            decisionStarted -= chat.number("elapsed")
                        }
                        val turn = chat["pending"]?.obj()?.let {
                            restoreTurn(it, loaded, view, key(loaded, restored, view), scenesFor(loaded.pack.id),
                                debriefRag?.profile, activeTime(SystemClock.elapsedRealtime()), records)
                        }
                        mutableState.update { it.copy(chat=chat.rows("chat"), previewOption=chat["preview"] as? String,
                            draft=chat.text("draft"), coach=turn, observations=chat["observations"].list().map(Any?::toString)) }
                    }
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
        val folder = if (entry.flag("guided")) "packs/guided" else "packs"
        val pack = assets.open("$folder/$file").use { ChoicePack.load(it.readBytes(), entry.text("sha256"), schema) }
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
    fun start(photos: List<PackObject> = emptyList()) = execute {
        val entry = state.value.preview ?: return@execute
        val loaded = load(entry)
        val fresh = loaded.start()
        mutableState.update { it.copy(chat = emptyList(), observations = emptyList(), coachRecords = emptyList()) }
        persist(loaded, fresh, photos = photos)
        display(loaded, fresh)
    }

    private fun display(engine: ChoiceRuntime, target: ChoiceRuntime.Session) {
        val view = engine.snapshot(target)
        val review = if (view["decision"] == null) engine.debrief(target) else null
        val hazard = engine.pack.meta.text("hazard")
        val quiz = transfers?.get("hazards")?.obj()?.get(hazard)?.obj()?.let { it + ("locations" to transfers?.get("locations")) +
            ("episodes" to (transfers?.get("episodes")?.obj()?.get(engine.pack.id) ?: emptyList<PackObject>())) }
        val previous = engine.records(target).lastOrNull { it["optionId"] != null && it["eventType"] != "transfer" }
        val decision = view["decision"]?.obj()
        val suggestions = if (review != null && supportsCoach(engine.pack.id)) {
            val mistakes = target.data.rows("history").filter { it["optionClass"] != "correct" }.map { it.text("optionId") }
            rags[engine.pack.id]?.suggestions(mistakes).orEmpty()
        } else emptyList()
        if (runtime !== engine) debriefRag = rags[engine.pack.id]?.let {
            if (state.value.study.any { e -> e["sha256"] == engine.pack.digest }) it.scopedTo(engine.pack.data) else it
        }
        runtime = engine
        session = target
        bufferEndedAtMs = null
        mutableState.value = state.value.copy(title = engine.pack.title, view = view + mapOf("hazard" to hazard, "scenarioId" to engine.pack.id), review = review, preview = null,
            observation = null, observations = emptyList(), previewOption = null, draft = "", optionsVisible = false, transferQuiz = quiz, ragSuggestions = suggestions, coach = null,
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

    private val benchFile get() = File(getApplication<Application>().noBackupFilesDir, "backend-comparison.json")
    private var comparison: Job? = null
    fun stopComparison() { comparison?.cancel() }

    fun compare() {
        if (state.value.busy || state.value.view != null || !controls.beginComparison()) return
        mutableState.update { it.copy(comparing = true, benchStatus = "正在準備同一組題目…") }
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
                mutableState.update { it.copy(comparing = false, benchResult = report,
                    benchStatus = status + benchSummary(rows) + if (saved) "" else "未能保存紀錄，請先匯出。") }
            }
        }.also { job -> job.invokeOnCompletion { controls.endComparison() } }
    }

    private fun checkpoint() {
        val engine = runtime ?: return
        val target = session ?: return
        val value = state.value
        val generation = ++epoch
        saving?.cancel()
        saving = viewModelScope.launch {
            try {
                val data = value.pendingDialogue(activeTime(SystemClock.elapsedRealtime()), decisionStarted)
                val payload = withContext(Dispatchers.Default) { dialoguePayload(engine.save(target), data) }
                writes.withLock {
                    if (generation == epoch && session === target)
                        dao.saveChoice(ChoiceResumeEntity(scenarioId = engine.pack.id, payload = payload))
                }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutableState.update { it.copy(error = "對話尚未儲存，請先不要關閉。") } }
        }
    }

    private suspend fun persist(engine: ChoiceRuntime, target: ChoiceRuntime.Session, record: Boolean = false, chat: List<PackObject> = state.value.chat, photos: List<PackObject> = emptyList()) {
        stopSaving()
        val (payload, rows) = withContext(Dispatchers.Default) { engine.save(target) to engine.records(target) }
        val turn = if (record) rows.lastOrNull()?.json()?.toString() else null
        val saved = dialoguePayload(payload,mapOf("version" to 1,"chat" to chat,"draft" to "","observations" to emptyList<String>()))
        writes.withLock {
            dao.persistChoice(ChoiceResumeEntity(scenarioId = engine.pack.id, payload = saved),
                target.id, turn, historySummary(engine, target, rows), photos.map { row ->
                    (row + mapOf("sessionId" to target.id, "attempt" to 1, "scenarioId" to engine.pack.id,
                        "packDigest" to engine.pack.digest, "packVersion" to engine.pack.meta["version"])).json().toString()
                })
        }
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
        mutableState.value = state.value.copy(observation = text, observations = state.value.observations + text)
        checkpoint()
    }

    // Take both endpoints on the same foreground clock, including an open pause.
    private fun activeTime(now: Long) = (pausedAt ?: now) - pausedTotal

    fun background(paused: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (paused && pausedAt == null) { pausedAt = now; if (session!=null && !state.value.busy) checkpoint() }
        if (!paused) pausedAt?.let { pausedTotal += now - it; pausedAt = null }
    }

    fun previewAction(id: String?) {
        val current = state.value
        if (current.busy || current.coach != null || !current.optionsVisible) return
        mutableState.update { it.copy(previewOption=id, draft="") }
        checkpoint()
    }

    fun editDraft(value: String) {
        mutableState.update { it.copy(draft=value.take(320)) }
        checkpoint()
    }

    fun choose(optionId: String, revision: Int) = execute {
        val engine = runtime ?: return@execute
        val target = session ?: return@execute
        val view = engine.snapshot(target)
        if (state.value.previewOption != optionId || view.number("revision") != revision || !state.value.optionsVisible || state.value.coach != null) return@execute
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
            val scene = scenesFor(engine.pack.id)?.get("decisions")?.obj()?.get(input.decisionId)?.obj()
            val guide = scene?.get("guidance")?.obj()?.get(optionId)?.obj()
            val direct = context.choiceClass == "correct" || context.choiceClass == "partial" && guide?.flag("coreGap") != true
            val follow = if (direct) null else guide?.get("question") as? String
                ?: (scene?.get("ask") as? String)?.takeUnless { "換一個" in it || "改選" in it }
                ?: "剛才哪個現場線索影響了你的判斷？"
            val reason = state.value.draft.trim()
            mutableState.update { it.copy(previewOption=null,draft="",coach = CoachTurn(input, option.text("text"), keyDecision,
                key(engine, target, view), context, activeTime(now), reason=reason, scene = scene, followQuestion = follow)) }
            checkpoint()
            if (direct) sendCoachReason("principle")
            else if (reason.isNotBlank()) sendCoachReason()
        }
    }

    fun fillSuggestion(answer: Boolean, index: Int) {
        val turn = state.value.coach ?: return
        if (turn.generating || turn.result != null || turn.reflecting != answer) return
        val value = turn.suggestions(answer).getOrNull(index) ?: return
        mutableState.update { it.copy(coach = if (answer) turn.copy(answerDraft=value, answerIndex=index)
            else turn.copy(reason=value, reasonIndex=index)) }
        checkpoint()
    }

    fun editCoachReason(text: String) {
        val turn = state.value.coach ?: return
        if (!turn.generating && !turn.reflecting && turn.result == null)
            mutableState.update { it.copy(coach = turn.copy(reason = text.take(320), invalid = false)) }
        checkpoint()
    }

    fun editAnswer(value: String) {
        val turn = state.value.coach?.takeIf { it.reflecting } ?: return
        mutableState.update { it.copy(coach=turn.copy(answerDraft=value.take(320))) }
        checkpoint()
    }

    fun reflectOn(status: String = "submitted") {
        val turn = state.value.coach ?: return
        if (!turn.reflecting || turn.reflection != null) return
        val answer = if (status == "submitted") turn.answerDraft.trim() else ""
        if (status == "submitted" && answer.isEmpty()) return
        val record = turn.askInfo + mapOf("question" to turn.followQuestion, "directionId" to turn.guide?.get("directionId"),
            "answer" to answer, "status" to if (answer == "我不知道") "unknown" else status, "reply" to turn.context.fixed,
            "elapsedMs" to (activeTime(SystemClock.elapsedRealtime()) - turn.askStarted).coerceAtLeast(0L))
        mutableState.update { it.copy(coach = turn.copy(reflecting = false, reflection = record)) }
        sendCoachReason(if (status=="submitted") null else status)
    }

    fun sendCoachReason(skipped: String? = null) {
        val previous = state.value.coach ?: return
        if (previous.generating || previous.result != null || previous.reflecting) return

        if (skipped == null && previous.reason.isBlank() && previous.reflection == null) {
            mutableState.update { it.copy(coach = previous.copy(invalid = true)) }
            return
        }
        val rag = debriefRag ?: return
        val timing = previous.reasonMs ?: (activeTime(SystemClock.elapsedRealtime()) - previous.activeStarted).coerceAtLeast(0L)
        if (skipped == null && previous.followQuestion != null && previous.reflection == null) {
            val cue = previous.scene?.rows("reasonCues")?.firstOrNull { row ->
                row["terms"].list().any { term -> term.toString() in previous.reason }
            }
            val fallback = if (previous.guide != null) previous.followQuestion else cue?.text("ask") ?: previous.followQuestion
            val turn = previous.copy(generating = true, reasonMs = timing, invalid = false,
                reasonStatus = if (previous.reason == "我不知道") "unknown" else "submitted")
            mutableState.update { it.copy(coach = turn) }
            checkpoint()
            val skip = kotlinx.coroutines.CompletableDeferred<Unit>()
            skipSignal = skip
            coachJob = viewModelScope.launch {
                val info = if (turn.reason in listOf("我不知道","我還不確定","我想先保留看法")) mapOf(
                    "question" to fallback, "source" to "script","validation" to "unknown","requestId" to turn.activeRequestId)
                else try {
                    coachFollowUp(rag, turn.context, turn.reason, fallback, turn.activeRequestId, ai, skip)
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { mapOf("question" to fallback, "source" to "script",
                    "validation" to "retrieval_error", "requestId" to turn.activeRequestId) }
                if (state.value.coach?.activeRequestId != turn.activeRequestId) return@launch
                skipSignal = null
                mutableState.update { it.copy(coach = turn.copy(reflecting = true, generating = false,
                    askInfo = info, followQuestion = info.text("question"), askStarted = activeTime(SystemClock.elapsedRealtime()))) }
                checkpoint()
            }
            return
        }
        val turn = previous.copy(generating = true, invalid = false,
            reasonStatus = if (previous.reflection != null) previous.reasonStatus
                else if (skipped == "principle" && previous.reason.isNotBlank()) "submitted"
                else skipped ?: "submitted", reason = if (skipped in listOf("skipped","declined") && previous.reflection == null) "" else previous.reason)
        mutableState.update { it.copy(coach = turn) }
        val engine = runtime ?: return
        val target = session ?: return
        checkpoint()
        val skip = kotlinx.coroutines.CompletableDeferred<Unit>()
        skipSignal = skip
        coachJob = viewModelScope.launch {
            val request = turn.request
            val result = try {
                if (skipped=="principle") CoachResult(if (turn.context.choiceClass=="correct")
                    turn.context.input.text("why") else turn.context.fixed, "principle", true)
                else coachFeedback(rag, turn.context, turn.reason, skipped, request.requestId, ai, skip = skip, reflection=turn.reflection)
            }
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
                "reflection" to turn.reflection, "keyDecision" to turn.keyDecision, "reason" to turn.reason, "skipped" to (turn.reasonStatus in setOf("skipped","declined")),
                "generationSkipped" to (result.validation == "user_skipped"),
                "reasonLength" to reasonLength(turn.reason), "reasonTimeMs" to timing, "response" to result.text,
                "saferOptionText" to result.saferOptionText, "misconceptionIds" to result.misconceptionIds,
                "modelAnswer" to generation?.text, "validation" to result.validation, "fallback" to result.fallback,
                "requestedBackend" to generation?.execution?.requested?.name, "actualBackend" to generation?.execution?.actual?.name,
                "backendFallback" to generation?.execution?.fallback, "promptChars" to generation?.promptChars, "ttftMs" to generation?.ttftMs, "totalMs" to (generation?.latencyMs ?: 0),
                "modelLoadMs" to generation?.modelLoadMs,
                "tokensPerSecond" to generation?.tokensPerSec, "modelVersion" to generation?.model,
                "passageIds" to result.passages.map { it.id })
            mutableState.update { it.copy(coach = turn.copy(generating = false, result = result), coachRecords = it.coachRecords + row) }
            checkpoint()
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
        val archived = state.value.archive(scenesFor(engine.pack.id), input)
        persist(engine, target, record = true, chat = archived)
        mutableState.update { it.copy(chat=archived) }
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
        abandonCoach()
        stopSaving()
        writes.withLock { dao.exitChoice(target.id, turn, historySummary(engine, target, engine.records(target), exited = true)) }
        runtime = null
        debriefRag = null
        session = null
        invalidateModelReplies()
        mutableState.value = state.value.copy(chat=emptyList(), observations=emptyList(), previewOption=null, draft="", view = null, review = null, observation = null, coach = null, coachRecords = emptyList())
    }

    suspend fun export(sessionId: String): String = history.exportResearch(sessionId)

    suspend fun exportPerformance(sessionId: String?): String = withContext(Dispatchers.IO) {
        models.performanceDocument(sessionId?.let { dao.researchTurns(it) }.orEmpty())
    }
}
