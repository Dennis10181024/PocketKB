package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Single UI owner. No database, saved-state or remote transport. Confine actions to the UI dispatcher. */
internal class GuideSession(
    private val scope: CoroutineScope, private val catalog: GuideCatalog?, private val ai: LocalAiService,
    private val selected: () -> String
) {
    private val data = MutableStateFlow(GuideState(model = ai.status(), available = catalog != null))
    val state = data.asStateFlow()
    private var situation = Situation()
    private var job: Job? = null
    private var request: String? = null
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

    fun cancel() {
        val key = request ?: return
        request = null
        job?.cancel()
        ai.cancel(key)
        val view = data.value
        val item = view.turns.lastOrNull()
        if (item != null && item.pending) {
            val end = item.copy(label = "已取消", answer = if (item.sources.isEmpty()) "查詢已停止。" else "已停止生成，可開啟本輪來源。", pending = false)
            data.value = view.copy(turns = view.turns.dropLast(1) + end, busy = false, model = ai.status())
        }
    }

    fun submit(input: String, generate: Boolean = true) {
        val q = input.trim().take(240)
        if (q.isEmpty()) return
        if (model != selected() || generation !== catalog?.service?.catalog?.value) reset() else cancel()
        val key = UUID.randomUUID().toString()
        request = key
        val snap = generation
        val plan = planTurn(situation, q)
        situation = plan.situation
        val before = data.value.turns.takeLast(15)
        fun current() = request == key && model == selected() && snap === catalog?.service?.catalog?.value
        fun show(label: String, body: String, refs: List<GuideSource> = emptyList(), pending: Boolean = false,
                 metrics: String = "") {
            if (!current()) return
            data.value = GuideState(before + GuideTurn(q, label, body, refs, pending, metrics), pending,
                listOf(situation.hazard, situation.place, situation.smoke).filter(String::isNotBlank).joinToString("、"),
                ai.status(), snap?.pack != null)
            if (!pending) request = null
        }
        fun failure() = show("本機資料故障", "教材無法開啟或版本不符。請返回應急頁查看內建快速指引。")
        if (snap?.pack == null || catalog == null) return failure()
        if (plan.message.isNotEmpty()) return show(plan.label, plan.message)
        show("本機檢索中", "正在核對教材版本與段落。", pending = true)
        job = scope.launch {
            var refs = emptyList<GuideSource>()
            fun direct(reason: String, metrics: String = "") {
                show("直查 · " + reason, refs.mapIndexed { i, src -> src.reading.body + " [" + (i+1) + "]" }
                    .joinToString("\n"), refs, metrics = metrics)
            }
            try {
                refs = catalog.lookup(plan, snap) ?: return@launch failure()
                if (!current()) return@launch
                if (refs.isEmpty()) return@launch show("證據不足", "目前沒有符合條件的可用段落，已停止生成。")
                if (!generate) return@launch direct("僅查原文")
                if (ai.status() !in setOf("ready", "cached")) return@launch direct("模型未就緒")
                show("等待 Gemma 4 E2B", "已找到資料，可先閱讀來源。", refs, pending = true)
                yield()
                val result = ai.generate(guidedRequest(plan, refs, key))
                if (!current()) return@launch
                val metrics = listOfNotNull(result.execution?.label, result.latencyMs?.let { "模型耗時 " + it + " ms" },
                    result.ttftMs?.let { "首字 " + it.toLong() + " ms" },
                    result.tokensPerSec?.let { "%.1f token/s".format(it) }).joinToString("，")
                if (result.failureReason == "timeout") return@launch direct("推論逾時", metrics)
                if (result.failureReason != null) return@launch direct("模型不可用", metrics)
                val safe = validatedAnswer(result.text.orEmpty(), refs)
                    ?: return@launch direct("回答或引用未通過核對", metrics)
                val selectedOnly = refs.indices.all { i ->
                    !safe.contains("[" + (i+1) + "]") || safe.contains(refs[i].reading.body.replace(" ", ""))
                }
                show(if (selectedOnly) "Gemma 選段" else "Gemma 受限生成", safe, refs, metrics = metrics)
            } catch (e: CancellationException) {
                if (current()) cancel()
                throw e
            } catch (_: OutOfMemoryError) {
                if (refs.isEmpty()) failure() else direct("記憶體不足")
            } catch (_: LinkageError) {
                if (refs.isEmpty()) failure() else direct("模型元件無法啟動")
            } catch (_: Exception) {
                if (refs.isEmpty()) failure() else direct("推論失敗")
            } finally {
                if (key == request && !current()) reset()
            }
        }
    }
}
