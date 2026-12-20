package com.pocketkb.android.ai

internal enum class GuideRetrieval { NOT_RUN, OK, NO_MATCH, CLARIFICATION_REQUIRED, UNAVAILABLE }
internal enum class GuideAnswerMode { PENDING, TEMPLATE, REFUSAL, DIRECT, MODEL_SELECTION, MODEL_CONSTRAINED, FALLBACK, CANCELLED }

internal data class GuideDiagnostics(
    val retrievalStatus: GuideRetrieval = GuideRetrieval.NOT_RUN,
    val knownFacts: List<String> = emptyList(),
    val retrievalQuery: String? = null,
    val retrievedChunkIds: List<String> = emptyList(),
    val missingConditions: List<String> = emptyList(),
    val generationAttempted: Boolean = false,
    val generationSuccess: Boolean? = null,
    val promptChars: Int? = null,
    val outputChars: Int? = null,
    val answerMode: GuideAnswerMode = GuideAnswerMode.PENDING,
    val fallbackReason: String? = null,
    val citationVerified: Boolean? = null,
    val modelCitationVerified: Boolean? = null,
    val result: AiResultMetrics? = null,
    val totalLatencyMs: Long? = null,
) {
    fun display(): String = listOf(
        "retrieval_status" to retrievalStatus,
        "known_conditions" to knownFacts.joinToString("、"),
        "retrieval_query" to retrievalQuery,
        "retrieved_chunk_ids" to retrievedChunkIds.joinToString(", ").ifEmpty { "[]" },
        "missing_conditions" to missingConditions.joinToString("、"),
        "generation_attempted" to generationAttempted,
        "generation_success" to generationSuccess,
        "prompt_characters" to promptChars,
        "model_output_characters" to outputChars,
        "answer_mode" to answerMode,
        "fallback_reason" to fallbackReason,
        "citation_verified" to citationVerified,
        "model_citation_verified" to modelCitationVerified,
        "backend_used" to result?.backend,
        "backend_fallback" to result?.backendFallback,
        "ttft_ms" to result?.nativeTtftMs,
        "first_fragment_ms" to result?.firstFragmentMs,
        "input_tokens" to null,
        "output_tokens" to result?.outputTokens,
        "decode_tokens_per_second" to result?.tokensPerSec,
        "model_latency_ms" to result?.latencyMs,
        "total_latency_ms" to totalLatencyMs,
    ).joinToString("\n") { (field, value) -> "$field = ${value ?: "unavailable"}" }
}

// Retain only measurements returned by the shared runtime, without the answer or prompt.
internal data class AiResultMetrics(
    val backend: ComputeMode?,
    val backendFallback: String?,
    val nativeTtftMs: Double?,
    val firstFragmentMs: Double?,
    val outputTokens: Int?,
    val tokensPerSec: Double?,
    val latencyMs: Long?,
)

internal fun AiResult.guideMetrics() = AiResultMetrics(
    execution?.actual, execution?.fallback, nativeTtftMs, firstFragmentMs, outputTokens, tokensPerSec, latencyMs,
)
