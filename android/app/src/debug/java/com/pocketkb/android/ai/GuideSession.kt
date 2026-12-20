package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Single UI owner. No database, saved-state or remote transport. Confine actions to the UI dispatcher. */
internal class GuideSession(
    private val scope: CoroutineScope, private val catalog: GuideCatalog?, private val ai: LocalAiService,
    private val modelChanging: () -> Boolean = { false },
    private val selected: () -> String
) {
    private val data = MutableStateFlow(GuideState(model = ai.status(), available = catalog != null))
    val state = data.asStateFlow()
    private var situation = Situation()
    private var job: Job? = null
    private var request: String? = null
    private var startedNanos = 0L
    private var generation = catalog?.service?.catalog?.value
    private var model = selected()
    private val watcher = scope.launch {
        catalog?.service?.catalog?.collect { if (generation !== it) reset() }
    }

    fun reset() {
        cancel()
        situation = Situation()
        generation = catalog?.service?.catalog?.value
        model = selected()
        data.value = GuideState(model = ai.status(), available = generation?.pack != null)
    }
    fun close() { watcher.cancel(); reset() }

    fun syncModel() {
        if (model == selected()) return
        cancel()
        model = selected()
        data.value = data.value.copy(model = ai.status())
    }

    fun openSource(source: GuideSource): GuideSource? {
        if (request == null || model != selected() || generation !== catalog?.service?.catalog?.value) return null
        return data.value.turns.lastOrNull()?.sources?.firstOrNull { it === source }
    }

    fun cancel() {
        val key = request ?: return
        request = null
        val view = data.value
        val item = view.turns.last()
        val end = when {
            item.pending -> item.copy(label = "已取消", answer = "查詢已停止。", sources = emptyList(),
                pending = false, diagnostics = item.diagnostics.copy(answerMode = GuideAnswerMode.CANCELLED,
                    totalLatencyMs = elapsedMs(startedNanos)))
            item.sources.isNotEmpty() -> item.copy(label = "先前查詢", answer = "本輪來源已關閉。", sources = emptyList())
            else -> item
        }
        data.value = view.copy(turns = view.turns.dropLast(1) + end, busy = false, model = ai.status())
        if (item.pending) {
            job?.cancel()
            ai.cancel(key)
        }
    }

    fun submit(input: String, generate: Boolean = true) {
        val q = input.trim().take(240)
        if (q.isEmpty()) return
        if (generation !== catalog?.service?.catalog?.value) reset() else {
            syncModel()
            cancel()
        }
        val key = UUID.randomUUID().toString()
        request = key
        val start = System.nanoTime()
        startedNanos = start
        val snap = generation
        val candidate = catalog?.candidateReview == true
        val plan = if (candidate) planCandidateTurn(situation, q) else planTurn(situation, q)
        situation = plan.situation
        val before = data.value.turns.takeLast(15)
        val facts = plan.guideFacts()
        var diagnostics = GuideDiagnostics(knownFacts = facts,
            retrievalQuery = plan.terms.takeIf { !candidate && it.isNotBlank() })
        fun current() = request == key && model == selected() && snap === catalog?.service?.catalog?.value
        fun contextualAnswer(body: String) =
            listOf(if (plan.coverage.isBlank()) "" else facts.joinToString("、") + "。", plan.coverage, body)
                .filter(String::isNotBlank).joinToString("\n\n")
        fun show(
            label: String, body: String, mode: GuideAnswerMode, refs: List<GuideSource> = emptyList(),
            metrics: String = "",
        ) {
            if (!current()) return
            val pending = mode == GuideAnswerMode.PENDING
            val detail = diagnostics.copy(answerMode = mode, totalLatencyMs = if (pending) null else elapsedMs(start))
            data.value = GuideState(before + GuideTurn(q, label, body, refs, pending, metrics, detail), pending,
                facts.joinToString("、"), ai.status(), snap?.pack != null)
        }
        fun failure() {
            diagnostics = diagnostics.copy(retrievalStatus = GuideRetrieval.UNAVAILABLE)
            show("本機資料故障", "資料無法開啟或版本不符。", GuideAnswerMode.REFUSAL)
        }
        if (snap?.pack == null || catalog == null) return failure()
        if (plan.message.isNotEmpty()) {
            val mode = if (plan.label == "證據不足") GuideAnswerMode.REFUSAL else GuideAnswerMode.TEMPLATE
            return show(plan.label, plan.message, mode)
        }
        show("本機檢索中", "正在核對資料版本與段落。", GuideAnswerMode.PENDING)
        job = scope.launch {
            var refs = emptyList<GuideSource>()
            fun direct(label: String, reason: String? = null, metrics: String = "") {
                diagnostics = diagnostics.copy(fallbackReason = reason,
                    generationSuccess = diagnostics.generationSuccess ?: false.takeIf { diagnostics.generationAttempted })
                val body = refs.mapIndexed { i, src -> "${src.reading.body} [${i + 1}]" }.joinToString("\n")
                val mode = if (diagnostics.generationAttempted) GuideAnswerMode.FALLBACK else GuideAnswerMode.DIRECT
                val badge = if (mode == GuideAnswerMode.FALLBACK) "備用原文" else "直查"
                show("$badge · $label", contextualAnswer(body), mode, refs, metrics)
            }
            try {
                val lookup = catalog.lookup(plan, snap)
                if (!current()) return@launch
                diagnostics = diagnostics.copy(retrievalStatus = GuideRetrieval.valueOf(lookup.status.name),
                    missingConditions = lookup.missing.map { it.label })
                when (lookup.status) {
                    OfflineStatus.UNAVAILABLE -> return@launch failure()
                    OfflineStatus.CLARIFICATION_REQUIRED -> return@launch show("需要補充",
                        "請補充" + lookup.missing.joinToString("、") { it.label } + "。", GuideAnswerMode.TEMPLATE)
                    OfflineStatus.NO_MATCH -> return@launch show(if (candidate) "無命中" else "證據不足",
                        "目前沒有符合條件的可用段落，已停止生成。", GuideAnswerMode.REFUSAL)
                    OfflineStatus.OK -> refs = lookup.sources
                }
                diagnostics = diagnostics.copy(
                    retrievedChunkIds = refs.map { it.reading.card.citation.chunkId }, citationVerified = true,
                )
                if (!generate) return@launch direct("僅查原文")
                if (modelChanging() || ai.status() !in setOf("ready", "cached"))
                    return@launch direct("模型未就緒", "model_unavailable")
                show("等待 Gemma 4 E2B", "已找到資料，可先閱讀來源。", GuideAnswerMode.PENDING, refs)
                yield()
                if (!current()) return@launch
                val modelRequest = guidedRequest(plan, refs, key, q.takeIf { candidate })
                diagnostics = diagnostics.copy(generationAttempted = true, promptChars = modelRequest.renderPrompt().length)
                show("等待 Gemma 4 E2B", "已找到資料，可先閱讀來源。", GuideAnswerMode.PENDING, refs)
                val result = ai.generate(modelRequest)
                if (!current()) return@launch
                diagnostics = diagnostics.copy(generationSuccess = result.failureReason == null && !result.text.isNullOrBlank(),
                    outputChars = result.text?.length, result = result.guideMetrics())
                val metrics = listOfNotNull(result.execution?.label, result.latencyMs?.let { "模型耗時 $it ms" },
                    result.nativeTtftMs?.let { "首 token ${it.toLong()} ms" },
                    result.firstFragmentMs?.let { "首片段 ${it.toLong()} ms" },
                    result.tokensPerSec?.let { "%.1f token/s".format(it) }).joinToString("，")
                if (result.failureReason == "timeout") return@launch direct("推論逾時", "timeout", metrics)
                if (result.failureReason != null) return@launch direct("模型不可用", result.failureReason, metrics)
                val safe = validatedAnswer(result.text.orEmpty(), refs)
                diagnostics = diagnostics.copy(modelCitationVerified = safe != null)
                if (safe == null) return@launch direct("回答或引用未通過核對", "validation_failed", metrics)
                val excerpt = candidate || refs.indices.all { i ->
                    !safe.contains("[${i + 1}]") || safe.replace(" ", "").contains(refs[i].reading.body.replace(" ", ""))
                }
                if (excerpt) show("Gemma 選段", contextualAnswer(safe), GuideAnswerMode.MODEL_SELECTION, refs, metrics)
                else show("Gemma 選用精簡段落", contextualAnswer(safe), GuideAnswerMode.MODEL_CONSTRAINED, refs, metrics)
            } catch (e: CancellationException) {
                if (current()) cancel()
                throw e
            } catch (_: OutOfMemoryError) {
                if (refs.isEmpty()) failure() else direct("記憶體不足", "memory")
            } catch (_: LinkageError) {
                if (refs.isEmpty()) failure() else direct("模型元件無法啟動", "runtime_linkage")
            } catch (_: Exception) {
                if (refs.isEmpty()) failure() else direct("推論失敗", "model_error")
            } finally {
                if (key == request && !current()) {
                    if (generation !== catalog.service.catalog.value) reset() else syncModel()
                }
            }
        }
    }

    private fun elapsedMs(start: Long) = (System.nanoTime() - start) / 1_000_000
}
