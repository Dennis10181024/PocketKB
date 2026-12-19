package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToLong

internal data class KnowledgePassage(val id: String, val title: String, val sourceUrl: String, val text: String)
internal fun interface KnowledgeProvider {
    suspend fun retrieve(query: String, hazard: String, k: Int): List<KnowledgePassage>
}
internal enum class AiType { COACH, QA, GUIDE }
internal data class AiRequest(
    val type: AiType, val prompt: String, val passages: List<KnowledgePassage>, val maxTokens: Int,
    val timeoutMs: Long?, val requestId: String,
    val skip: Deferred<Unit>? = null,
)
internal data class AiResult(
    val text: String? = null, val citations: List<Int> = emptyList(), val latencyMs: Long? = null,
    val ttftMs: Double? = null, val tokensPerSec: Double? = null, val model: String? = null,
    val failureReason: String? = null, val late: Deferred<AiResult>? = null,
    val modelLoadMs: Double? = null,
)
internal interface LocalAiService {
    suspend fun generate(request: AiRequest): AiResult
    fun cancel(requestId: String)
    fun status(): String
}

internal class CoordinatorAiService(
    private val scope: CoroutineScope, private val now: () -> Double,
    private val modelStatus: () -> String, private val modelVersion: String?,
    private val evaluate: suspend (prompt: String, maxTokens: Int) -> Rq1Generation?,
) : LocalAiService {
    private val requests = ConcurrentHashMap<String, Deferred<AiResult>>()
    override fun status() = modelStatus()
    override fun cancel(requestId: String) { requests[requestId]?.cancel() }

    override suspend fun generate(request: AiRequest): AiResult {
        val started = now()
        fun elapsed() = (now() - started).roundToLong()
        if (status() in listOf("unavailable", "not_downloaded", "unsupported"))
            return AiResult(failureReason = "model_unavailable", latencyMs = elapsed())
        val task = scope.async(start = CoroutineStart.LAZY) {
            try {
                val context = request.passages.mapIndexed { index, source ->
                    "[" + (index + 1) + "] " + source.title + "\n" + source.text
                }.joinToString("\n\n")
                val prompt = when {
                    context.isBlank() -> request.prompt
                    request.type == AiType.GUIDE -> request.prompt + "\n\n本輪模擬教材：\n" + context
                    request.type == AiType.COACH -> "官方資料：\n" + context + "\n\n" + request.prompt
                    else -> request.prompt + "\n\n官方資料：\n" + context
                }
                val generation = evaluate(prompt, request.maxTokens)
                    ?: return@async AiResult(failureReason = "model_unavailable", latencyMs = elapsed())
                AiResult(generation.answer, citationNumbers(generation.answer), elapsed(),
                    generation.nativeTtftMs ?: generation.firstFragmentMs, generation.decodeTokensPerSecond, modelVersion,
                    modelLoadMs = generation.modelLoadMs)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { AiResult(failureReason = "model_error", latencyMs = elapsed()) }
        }
        if (requests.putIfAbsent(request.requestId, task) != null) {
            task.cancel()
            return AiResult(failureReason = "duplicate_request")
        }
        task.invokeOnCompletion { requests.remove(request.requestId, task) }
        // Interactive requests wait until completion or a deliberate skip.
        if (request.timeoutMs == null) {
            val skip = request.skip ?: return task.await()
            return select {
                task.onAwait { it }
                skip.onAwait {
                    task.cancel()
                    AiResult(failureReason = "user_skipped", latencyMs = elapsed())
                }
            }
        }
        return withTimeoutOrNull(request.timeoutMs) { task.await() }
            ?: AiResult(failureReason = "timeout", latencyMs = elapsed(), late = task)
    }
}

internal data class CoachContext(
    val decisionId: String, val fixed: String, val spoilers: List<String>, val choiceClass: String, val input: PackObject,
    val saferOptionText: String?,
)
internal data class CoachResult(
    val text: String, val validation: String, val fallback: Boolean,
    val generation: AiResult? = null, val passages: List<KnowledgePassage> = emptyList(),
    val saferOptionText: String? = null,
    val misconceptionIds: List<String> = emptyList(),
)

internal fun coachContext(pack: PackObject, decisionId: String, optionId: String, state: PackObject): CoachContext {
    val decision = pack.rows("decisions").first { it["id"] == decisionId }
    val options = decision.rows("options")
    val correct = options.first { it["class"] == "correct" }
    val chosen = options.first { it["id"] == optionId }
    val review = decision.getValue("review").obj()
    val tips = correct.rows("steps").filter { it["kind"] == "principle" }.map { step ->
        pack.getValue("catalog").obj().rows("principles").first { it["id"] == step["id"] }
            .getValue("review").obj().text("tip")
    }
    val coach = pack.getValue("coach").obj()
    val spoilerTerms = coach.rows("spoilers").filter { rule ->
        when {
            "beat" in rule -> state.rows("beats").none { it["id"] == rule["beat"] }
            "event" in rule -> state.rows("events").none { it["id"] == rule["event"] }
            "hazard" in rule -> state["downhill"]?.obj()?.get("hazardId") != rule["hazard"]
            else -> state["ending"] == null
        }
    }.flatMap { it.getValue("terms").list().map { term -> term as String } }
    return CoachContext(decisionId, coach.getValue("feedback").obj().text(optionId), spoilerTerms, chosen.text("class"),
        mapOf("question" to decision["prompt"], "options" to options.map { mapOf("text" to it["text"], "classification" to it["class"]) },
            "choice" to mapOf("text" to chosen["text"], "classification" to chosen["class"]),
            "why" to review["why"], "tip" to tips) +
            (review.getValue("mistakes").obj()[optionId]?.obj().orEmpty()),
        correct.text("text").takeIf { chosen.text("class") != "correct" })
}

internal suspend fun coachFeedback(
    rag: DebriefRag, context: CoachContext, reason: String, skipped: String?, requestId: String,
    service: LocalAiService, provider: KnowledgeProvider = rag, timeoutMs: Long? = null,
    skip: Deferred<Unit>? = null,
): CoachResult {
    val fallback = rag.coachFallback(context, reason)
    if (skipped != null) return CoachResult(fallback, skipped, true)
    val input = context.input + ("reason" to reason)
    val query = listOf(input["question"], input["choice"].obj()["text"], input["why"]).joinToString(" ") +
        input.getValue("tip").list().joinToString(" ", prefix = " ")
    val passages = provider.retrieve(query, "fire", 3).ifEmpty { rag.defaultPassage() }
    val rules = rag.misconceptions(reason, context.decisionId)
    val coachInput = input + ("tip" to (input.getValue("tip").list() + rag.coachTips(context.decisionId) + rules.map { it.text }))
    val instruction = "\n\n" + rag.coachInstruction(context.choiceClass == "correct", rules)
    val generated = service.generate(AiRequest(AiType.COACH, rag.coachPrompt + "\n\n" + coachInput.json() + instruction,
        passages, 160, timeoutMs, requestId, skip))
    val validation = generated.failureReason ?: rag.validateCoach(generated.text?.trim().orEmpty(), passages, context, reason)
    return CoachResult(if (validation == "pass") generated.text.orEmpty().trim() else fallback,
        validation, validation != "pass", generated, passages,
        context.saferOptionText.takeIf { validation == "pass" || rules.isNotEmpty() }, rules.map { it.id })
}
