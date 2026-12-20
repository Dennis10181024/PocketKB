package com.pocketkb.android.ai

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.pocketkb.android.BuildConfig
import com.pocketkb.android.core.KnowledgeBase
import com.pocketkb.android.core.KnowledgeSource
import com.pocketkb.android.core.RagEngine
import com.pocketkb.android.core.RetrievalResult
import com.pocketkb.android.core.json
import com.pocketkb.android.core.parsePackJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resumeWithException

internal interface ChoiceModel : AutoCloseable {
    suspend fun complete(prompt: String): String
    suspend fun evaluate(prompt: String, maxTokens: Int = 256): Rq1Generation = error("此模型不支援 RQ1 遙測")
}

internal suspend fun collectAsyncMessage(
    maxChars: Int,
    elapsedMs: () -> Double,
    start: (onFragment: (String) -> Unit, onDone: () -> Unit, onError: (Throwable) -> Unit) -> Unit,
    cancel: () -> Unit,
): Pair<String, Double?> = suspendCancellableCoroutine { continuation ->
    val lock = Any()
    val output = StringBuilder()
    var firstFragmentMs: Double? = null
    var finished = false
    var starting = false
    var cancelAfterStart = false

    fun claimCompletion(): Boolean = synchronized(lock) {
        if (finished) false else {
            finished = true
            true
        }
    }

    fun stop() {
        // Cancellation can arrive before the native call registers its request.
        val cancelNow = synchronized(lock) {
            if (starting) cancelAfterStart = true
            !starting
        }
        if (cancelNow) runCatching(cancel)
    }

    fun fail(error: Throwable) {
        if (claimCompletion()) runCatching { continuation.resumeWithException(error) }
    }

    fun onFragment(fragment: String) {
        try {
            val failure = synchronized(lock) {
                if (finished || fragment.isEmpty()) return
                try {
                    check(fragment.length <= maxChars - output.length) { "模型輸出超出上限（$maxChars 字元）" }
                    if (firstFragmentMs == null) firstFragmentMs = elapsedMs()
                    output.append(fragment)
                    null
                } catch (error: Throwable) {
                    finished = true
                    error
                }
            }
            if (failure != null) {
                stop()
                continuation.resumeWithException(failure)
            }
        } catch (error: Throwable) {
            fail(error)
        }
    }

    fun onDone() {
        try {
            val result = synchronized(lock) {
                if (finished) return
                finished = true
                runCatching { output.toString() to firstFragmentMs }
            }
            continuation.resumeWith(result)
        } catch (error: Throwable) {
            fail(error)
        }
    }

    continuation.invokeOnCancellation { if (claimCompletion()) stop() }
    synchronized(lock) {
        if (finished) return@suspendCancellableCoroutine
        starting = true
    }
    try {
        start(::onFragment, ::onDone, ::fail)
    } catch (error: Throwable) {
        fail(error)
    } finally {
        val cancelPending = synchronized(lock) {
            starting = false
            cancelAfterStart
        }
        if (cancelPending) runCatching(cancel)
    }
}

@OptIn(ExperimentalApi::class)
private class GemmaChoiceModel(path: File, backend: ComputeMode) : ChoiceModel {
    private val engine = Engine(EngineConfig(modelPath = path.absolutePath, backend = if (backend == ComputeMode.GPU) Backend.GPU() else Backend.CPU()))

    init {
        try {
            ExperimentalFlags.enableBenchmark = true
            engine.initialize()
        }
        catch (error: Throwable) {
            runCatching { engine.close() }
            throw error
        }
        finally { ExperimentalFlags.enableBenchmark = false }
    }

    override suspend fun complete(prompt: String): String = engine.createConversation().use { conversation ->
        val started = SystemClock.elapsedRealtimeNanos()
        collectMessage(conversation, prompt, 2048, started).first
    }

    private suspend fun collectMessage(conversation: Conversation, prompt: String, maxChars: Int, started: Long) =
        collectAsyncMessage(maxChars, elapsedMs = { (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0 },
            start = { appendFragment, finish, reportError ->
                // LiteRT-LM 0.16.1's Flow wrapper calls an incompatible SendChannel.close default method.
                conversation.sendMessageAsync(prompt, object : MessageCallback {
                    override fun onMessage(message: Message) {
                        try { appendFragment(message.toString()) }
                        catch (error: Throwable) { reportError(error) }
                    }

                    override fun onDone() = finish()
                    override fun onError(throwable: Throwable) = reportError(throwable)
                })
            }, cancel = conversation::cancelProcess)

    override fun close() { engine.close() }

    override suspend fun evaluate(prompt: String, maxTokens: Int): Rq1Generation {
        val config = ConversationConfig(samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0, seed = 0),
            maxOutputToken = maxTokens, thinkingConfig = ThinkingConfig(enableThinking = false))
        return engine.createConversation(config).use { conversation ->
            val started = SystemClock.elapsedRealtimeNanos()
            val (answer, firstFragmentMs) = collectMessage(conversation, prompt, 16_384, started)
            val durationMs = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0
            val metrics = runCatching { conversation.getBenchmarkInfo() }.getOrNull()
            Rq1Generation(answer, durationMs, firstFragmentMs,
                metrics?.timeToFirstTokenInSecond?.takeIf { it.isFinite() && it > 0 }?.times(1000),
                metrics?.lastDecodeTokenCount?.takeIf { it > 0 },
                metrics?.lastDecodeTokensPerSecond?.takeIf { it.isFinite() && it > 0 })
        }
    }
}

private class LlamaChoiceModel(private val engine: LlamaCppEngine) : ChoiceModel {
    override suspend fun complete(prompt: String): String {
        val output = StringBuilder()
        engine.generate(prompt, null, emptyList()) { output.append(it) }.getOrThrow()
        return output.toString()
    }
    override fun close() = engine.unload()
}

internal class ChoiceModelCoordinator(
    initial: ChoiceModelKind, private val open: suspend (ChoiceModelKind) -> ChoiceModel?,
) {
    var onRelease: () -> Unit = {}
    var onMemoryFailure: () -> Unit = {}
    private val lock = Mutex()
    @Volatile private var selected = initial
    private var active: ChoiceModel? = null
    @Volatile private var loaded: ChoiceModelKind? = null
    @Volatile var lastDebriefLoadMs: Double? = null
        private set
    fun isDebriefReady() = selected == ChoiceModelKind.E2B && loaded == ChoiceModelKind.E2B

    suspend fun select(kind: ChoiceModelKind) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (selected != kind) {
                release()
                selected = kind
            }
        }
    }

    private fun release() {
        val old = active
        active = null
        loaded = null
        runCatching { old?.close() }
        onRelease()
    }

    suspend fun changeBackend(change: () -> Unit) = withContext(Dispatchers.IO) {
        lock.withLock {
            release()
            lastDebriefLoadMs = null
            change()
        }
    }

    private suspend fun ensureModel(): ChoiceModel? {
        if (loaded != selected) {
            release()
            val started = System.nanoTime()
            active = open(selected)
            if (active != null) {
                if (selected == ChoiceModelKind.E2B)
                    lastDebriefLoadMs = (System.nanoTime() - started) / 1_000_000.0
                loaded = selected
            }
        }
        return active
    }

    suspend fun prepareDebrief(): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            if (selected != ChoiceModelKind.E2B) return@withLock false
            try {
                ensureModel() != null
            } catch (cancelled: CancellationException) {
                release()
                throw cancelled
            } catch (_: Exception) {
                release()
                false
            } catch (_: OutOfMemoryError) {
                release()
                onMemoryFailure()
                false
            } catch (_: LinkageError) {
                release()
                false
            }
        }
    }

    suspend fun answerDebrief(prompt: String, maxTokens: Int): Rq1Generation? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (selected != ChoiceModelKind.E2B) return@withLock null
            try {
                ensureModel()?.evaluate(prompt, maxTokens)?.copy(modelLoadMs = lastDebriefLoadMs)
            } catch (cancelled: CancellationException) {
                release()
                throw cancelled
            } catch (_: OutOfMemoryError) {
                release()
                onMemoryFailure()
                null
            } catch (_: LinkageError) {
                release()
                null
            } catch (error: Exception) {
                release()
                throw error
            }
        }
    }

    suspend fun generate(prompt: String): String? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (selected == ChoiceModelKind.OFF) return@withLock null
            try {
                ensureModel()?.complete(prompt)
            } catch (error: CancellationException) {
                release()
                throw error
            } catch (_: Exception) {
                release()
                null
            } catch (_: LinkageError) {
                release()
                null
            } catch (_: OutOfMemoryError) {
                release()
                onMemoryFailure()
                null
            }
        }
    }

    suspend fun <T> evaluateBatch(factory: suspend (ChoiceModelKind) -> ChoiceModel? = open, work: suspend (ChoiceModelKind, ChoiceModel, Double) -> T): T = withContext(Dispatchers.IO) {
        lock.withLock {
            require(selected == ChoiceModelKind.E2B) { "RQ1 主試驗請先選擇 Gemma 4 E2B" }
            // Start with a fresh engine so every batch has an explicit model-load measurement.
            release()
            val started = SystemClock.elapsedRealtimeNanos()
            try {
                active = factory(selected)
                val model = checkNotNull(active) { "模型尚未完整下載，或裝置記憶體不足" }
                loaded = selected
                val loadMs = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0
                work(selected, model, loadMs)
            } finally {
                release()
            }
        }
    }
}

internal data class ChoiceRequestKey(
    val packDigest: String, val sessionId: String, val attempt: Int, val decisionId: String,
    val occurrence: Int, val requestId: String,
)

internal class ChoiceReplyGate {
    enum class Slot { KNOWLEDGE }
    private val pending = mutableMapOf<Slot, ChoiceRequestKey>()
    fun expect(slot: Slot, key: ChoiceRequestKey) { pending[slot] = key }
    fun accept(slot: Slot, key: ChoiceRequestKey): Boolean = pending.remove(slot, key)
    fun clear() = pending.clear()
}

internal data class ChoiceKnowledgeAnswer(val text: String, val sources: List<KnowledgeSource>)

internal class ChoiceLocalAssistant(
    private val generate: suspend (String) -> String?,
    private val timeoutMs: Long = 6_000,
    private val retrieve: (String) -> List<RetrievalResult>,
) {
    private suspend fun request(prompt: String): String? = try {
        withTimeoutOrNull(timeoutMs) { generate(prompt) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }


    suspend fun answer(question: String): ChoiceKnowledgeAnswer {
        val matches = withContext(Dispatchers.Default) {
            retrieve(question).filter { it.score > 0 && it.matchedTerms.size >= 2 && it.chunk.source.url.startsWith("https://") }.take(3)
        }
        if (matches.isEmpty()) return ChoiceKnowledgeAnswer("目前知識庫沒有相關資料", emptyList())
        val passages = matches.map { it.chunk.content.take(420) }
        val input = mapOf("question" to question.take(160), "passages" to passages).json()
        val prompt = "只用列出的依據。選最相關段落的零起算索引，只回 JSON 物件，欄位 index 為整數。\n$input"
        val modelIndex = request(prompt)?.takeIf { it.length <= 80 }?.let { raw ->
            runCatching { parsePackJson(raw)["index"] as Int }.getOrNull()
        }
        val index = modelIndex?.takeIf { it in matches.indices } ?: 0
        return ChoiceKnowledgeAnswer(passages[index], listOf(matches[index].chunk.source))
    }
}

internal class ChoiceModelServices private constructor(private val context: Context) {
    private val preferences = context.getSharedPreferences("choice-model", Context.MODE_PRIVATE)
    val models = ChoiceModelStore.onDevice(context)
    val gguf = File(context.noBackupFilesDir, "choice-local.gguf")
    val selected get() = ChoiceModelKind.entries.find { it.name == preferences.getString("selected", null) } ?: ChoiceModelKind.E2B
    val debriefModelVersion = gemmaDownloads.getValue(ChoiceModelKind.E2B).let { "${it.file}@${it.sha256} (LiteRT-LM Android 0.16.1)" }
    val debriefAbiSupported = Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a"
    val lastDebriefLoadMs get() = coordinator.lastDebriefLoadMs
    fun performanceDocument(rows: List<String>): String {
        val manager = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        return choicePerformanceReport(Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT,
            memory.totalMem, memory.availMem, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE,
            debriefModelVersion, lastDebriefLoadMs, rows).json().toString()
    }

    suspend fun prepareDebrief() = coordinator.prepareDebrief()
    fun localAiService(scope: kotlinx.coroutines.CoroutineScope): LocalAiService = CoordinatorAiService(scope,
        now = { SystemClock.elapsedRealtimeNanos() / 1_000_000.0 },
        modelStatus = {
            when {
                selected != ChoiceModelKind.E2B -> "unavailable"
                !debriefAbiSupported -> "unsupported"
                coordinator.isDebriefReady() -> "ready"
                controls.state.value.corrupt -> "unavailable"
                models.hasModelFile(gemmaDownloads.getValue(ChoiceModelKind.E2B)) -> "cached"
                else -> "not_downloaded"
            }
        },
        modelVersion = debriefModelVersion, evaluate = coordinator::answerDebrief)
    val mode get() = ComputeMode.entries.firstOrNull { it.name == preferences.getString("backend", null) } ?: ComputeMode.CPU
    @Volatile var lastExecution: Execution? = null
        private set
    suspend fun setMode(value: ComputeMode) = coordinator.changeBackend {
        lastExecution = null
        preferences.edit().putString("backend", value.name).apply()
    }
    val controls by lazy { ModelControls(context, this) }
    private val coordinator = ChoiceModelCoordinator(selected) { kind -> openModel(kind, mode) }.apply {
        onRelease = { controls.runtime() }
        onMemoryFailure = { controls.runtime(problem = "記憶體不足，可直接查閱") }
    }
    private suspend fun openModel(kind: ChoiceModelKind, requested: ComputeMode): ChoiceModel? {
        val am = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        fun unavailable(reason: String, corrupt: Boolean = false): ChoiceModel? {
            if (kind == ChoiceModelKind.E2B) controls.runtime(problem = reason, corrupt = corrupt)
            return null
        }
        if (info.lowMemory) return unavailable("記憶體不足，可直接查閱")
        return if (kind == ChoiceModelKind.LLAMA) {
            if (!gguf.isFile) return null
            val llama = LlamaCppEngine(context)
            if (llama.loadModel(gguf.absolutePath).isFailure) {
                llama.unload()
                null
            } else LlamaChoiceModel(llama)
        } else {
            if (!debriefAbiSupported) return unavailable("裝置架構不支援，可直接查閱")
            val artifact = gemmaDownloads[kind] ?: return null
            if (info.availMem < artifact.bytes + 512L * 1024 * 1024) return unavailable("記憶體不足，可直接查閱")
            if (kind == ChoiceModelKind.E2B) controls.runtime(loading = true)
            try {
                val local = models.localPath(artifact) ?: return unavailable(
                    "模型未完整下載", corrupt = models.hasModelFile(artifact))
                BackendModel(requested, { backend -> GemmaChoiceModel(local, backend) }) {
                    lastExecution = it
                    if (kind == ChoiceModelKind.E2B) controls.runtime(execution = it)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                unavailable("模型無法載入，可重試或直接查閱")
            } catch (_: LinkageError) {
                unavailable("模型元件無法啟動，可直接查閱")
            }
        }
    }
    private val rag by lazy { RagEngine().apply { rebuild(KnowledgeBase.chunks) } }
    val assistant = ChoiceLocalAssistant(coordinator::generate) { question -> rag.retrieve(question, topK = 3) }

    suspend fun select(kind: ChoiceModelKind) {
        coordinator.select(kind)
        preferences.edit().putString("selected", kind.name).apply()
    }

    suspend fun <T> evaluateBatch(work: suspend (ChoiceModelKind, ChoiceModel, Double) -> T): T =
        coordinator.evaluateBatch({ openModel(it, ComputeMode.CPU) }, work)

    suspend fun <T> compareBatch(mode: ComputeMode, work: suspend (ChoiceModelKind, ChoiceModel, Double) -> T): T =
        coordinator.evaluateBatch({ openModel(it, mode) }, work)

    companion object {
        @Volatile private var instance: ChoiceModelServices? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: ChoiceModelServices(context.applicationContext).also { instance = it }
        }
    }
}
