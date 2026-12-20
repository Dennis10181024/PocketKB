package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import kotlinx.coroutines.*
import java.security.MessageDigest

internal data class BenchCase(val id: String, val request: AiRequest, val validate: (String) -> String)

// Freeze the same inputs as an ordinary turn before either backend is loaded.
internal suspend fun benchCases(packs: Map<String, ChoiceRuntime>, rags: Map<String, DebriefRag>): List<BenchCase> {
    val result = mutableListOf<BenchCase>()
    val fixture = listOf(
        listOf("drill_fire_dorm","door","close_only","我想先關門隔煙，看看小岑有沒有跟上。","受困時打119要先說什麼？"),
        listOf("earthquake_school","main","take_cover","桌子會移動，所以要抓穩桌腳。","發生餘震怎麼辦？"),
        listOf("flood_low_home_draft","flood_power","flood_power_ok","我想趁還乾燥時先確認能不能安全斷電。","退水後可以自己試電嗎？")
    )
    for ((id, decision, option, reason, question) in fixture) {
        val kb = rags.getValue(id)
        val runtime = packs.getValue(id)
        val context = coachContext(runtime.pack.data, decision, option, runtime.snapshot(runtime.start())["state"].obj(), kb.profile)
        val capture = object : LocalAiService {
            override fun status() = "ready"
            override fun cancel(requestId: String) = Unit
            override suspend fun generate(request: AiRequest): AiResult {
                result += BenchCase(request.requestId, request) { text ->
                    if (request.type == AiType.QA) kb.validate(text, request.passages)
                    else kb.validateCoach(text, request.passages, context, reason)
                }
                return AiResult(failureReason = "fixture")
            }
        }
        coachFeedback(kb, context, reason, null, "$id-coach", capture)
        kb.answer(question, false, "$id-qa", { 0.0 }, capture)
    }
    check(result.size == 6)
    return result
}

internal suspend fun runBenchRound(
    mode: ComputeMode, cases: List<BenchCase>, model: ChoiceModel, loadMs: Double,
    progress: (Int) -> Unit, record: (PackObject) -> Unit,
) {
    (listOf(cases.first()) + cases).forEachIndexed { index, item ->
        currentCoroutineContext().ensureActive()
        progress(index)
        val prompt = item.request.renderPrompt()
        val header = mapOf("caseId" to item.id, "warmup" to (index == 0), "requestedBackend" to mode.name,
            "loadMs" to loadMs, "promptChars" to prompt.length, "maxTokens" to item.request.maxTokens,
            "promptSha256" to MessageDigest.getInstance("SHA-256").digest(prompt.toByteArray()).joinToString("") { "%02x".format(it) })
        val start = System.nanoTime()
        try {
            val g = model.evaluate(prompt, item.request.maxTokens)
            val elapsed = (System.nanoTime() - start) / 1e6
            val route = checkNotNull(g.execution)
            record(header + mapOf("actualBackend" to route.actual.name, "backendFallback" to route.fallback,
                "ttftMs" to g.nativeTtftMs, "firstFragmentMs" to g.firstFragmentMs,
                "tokensPerSecond" to g.decodeTokensPerSecond, "outputTokens" to g.outputTokens,
                "totalMs" to elapsed, "validation" to item.validate(g.answer.trim()), "status" to "ok"))
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            record(header + mapOf("status" to "error", "error" to e.javaClass.simpleName))
            throw e
        }
    }
}

internal fun benchSummary(rows: List<PackObject>) = listOf("CPU","GPU").joinToString("　") { backend ->
    val samples = rows.filter { it["warmup"] == false && it["status"] == "ok" &&
        it["requestedBackend"] == backend && it["actualBackend"] == backend }
    val times = samples.mapNotNull { (it["ttftMs"] as? Number)?.toDouble() }.sorted()
    when {
        times.isEmpty() -> "$backend 無有效首字數據"
        else -> {
            val p50 = (times[(times.size-1)/2] + times[times.size/2]) / 2
            "$backend 首字中位數 ${p50.toInt()} ms，低於 3 秒 ${times.count { it < 3000 }}/${times.size}"
        }
    }
} + if (rows.any { it["backendFallback"] != null }) "。GPU 已退回 CPU，退回的題目不列入比較。" else ""
