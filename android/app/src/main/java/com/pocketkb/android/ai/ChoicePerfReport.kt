package com.pocketkb.android.ai

import com.pocketkb.android.core.PackObject
import com.pocketkb.android.core.parsePackJson

internal fun choicePerformanceReport(
    manufacturer: String, model: String, androidVersion: String, sdk: Int,
    totalRam: Long, availableRam: Long, appVersion: String, appBuild: Int,
    modelVersion: String, lastLoadMs: Double?, researchRows: List<String>,
): PackObject {
    val responseTypes = setOf("coach_feedback", "coach_feedback_late", "rag_qa")
    val validationCodes = setOf(
        "pass", "scene_mismatch", "missing_peer_action", "user_skipped", "not_asked", "skipped", "timeout", "model_unavailable", "model_error",
        "cancelled", "duplicate_request", "no_match", "model_no_answer", "too_long", "simplified",
        "bad_citation", "missing_citation", "spoiler", "personal_attack", "wrong_choice_approval",
        "contradiction", "fact_conflict", "missing_correction", "wrong_verdict",
    )
    val photos = mutableListOf<PackObject>()
    val responses = researchRows.mapNotNull { encoded ->
        val row = runCatching { parsePackJson(encoded) }.getOrNull() ?: return@mapNotNull null
        val type = row["eventType"] as? String ?: return@mapNotNull null
        fun metric(key: String) = (row[key] as? Number)?.toDouble()?.takeIf { it.isFinite() && it >= 0 }
        if (type == "opening_photo") {
            photos.add(mapOf("status" to row["status"]?.takeIf { it in setOf("success","cancelled","failed","http_error") },
                "httpStatus" to metric("httpStatus"), "preflightMs" to metric("preflightMs"),
                "requestMs" to metric("requestMs"), "totalMs" to metric("totalMs"),
                "jpegBytes" to metric("jpegBytes"), "receivedBytes" to metric("receivedBytes")))
        }
        if (type !in responseTypes) return@mapNotNull null
        val validation = (row["validation"] as? String)?.takeIf(validationCodes::contains)
        mapOf(
            "kind" to type,
            "requestedBackend" to (row["requestedBackend"] as? String)?.takeIf { it in setOf("CPU","GPU") },
            "actualBackend" to (row["actualBackend"] as? String)?.takeIf { it in setOf("CPU","GPU") },
            "backendFallback" to (row["backendFallback"] as? String)?.takeIf { it in setOf("gpu_init","gpu_generation") }, "validation" to validation,
            "fallback" to (row["fallback"] as? Boolean), "modelLoadMs" to metric("modelLoadMs"),
            "promptChars" to metric("promptChars"), "ttftMs" to metric("ttftMs"), "tokensPerSecond" to metric("tokensPerSecond"),
            "totalMs" to metric("totalMs")?.takeUnless { it == 0.0 && validation in setOf("skipped", "not_asked") },
        )
    }
    return mapOf(
        "schemaVersion" to 1, "appVersion" to appVersion, "appBuild" to appBuild,
        "device" to mapOf(
            "manufacturer" to manufacturer, "model" to model, "androidVersion" to androidVersion,
            "apiLevel" to sdk, "totalRamBytes" to totalRam, "availableRamBytesAtExport" to availableRam,
        ),
        "localModel" to mapOf("version" to modelVersion, "lastLoadMsInProcess" to lastLoadMs),
        "responses" to responses, "openingPhotos" to photos,
    )
}
