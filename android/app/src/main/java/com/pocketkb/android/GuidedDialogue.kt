package com.pocketkb.android

import com.pocketkb.android.ai.*
import com.pocketkb.android.core.*

internal val researchIds = setOf("earthquake_school","drill_fire_dorm","flood_low_home_draft","metro_attack_draft","earthquake_fire_draft")

internal fun CoachTurn.suggestions(answer: Boolean): List<String> {
    val values = guide?.get(if (answer) "answerSuggestions" else "reasonSuggestions") as? List<*>
    return values?.filterIsInstance<String>()?.filter(String::isNotBlank)?.distinct()
        ?.takeIf { it.size in 2..4 } ?: listOf("我還不確定","我想先保留看法")
}

internal fun ChoiceScreenState.archive(scenes: PackObject?, input: ChoiceInput): List<PackObject> {
    val current = view ?: return chat
    val decision = current["decision"].obj()
    val frame = scenes?.get("decisions")?.obj()?.get(input.decisionId)?.obj()?.get("frame")
    val choice = decision.rows("options").first { it["id"] == input.optionId }
    return chat + mapOf("id" to listOf(current["sessionId"],current["attempt"],input.revision).joinToString("/"),
        "frame" to frame, "prompt" to decision["prompt"], "lines" to current["lines"],
        "observations" to observations, "choice" to choice["text"], "reason" to coach?.reason,
        "question" to coach?.reflection?.get("question"), "answer" to coach?.reflection?.get("answer"),
        "reasonStatus" to coach?.reasonStatus, "reasonIndex" to coach?.reasonIndex,
        "reasonEdited" to coach?.let { t -> t.reasonIndex?.let { t.suggestions(false).getOrNull(it)!=t.reason } },
        "answerStatus" to coach?.reflection?.get("status"), "answerIndex" to coach?.answerIndex,
        "answerEdited" to coach?.let { t -> t.answerIndex?.let { t.suggestions(true).getOrNull(it)!=t.answerDraft } },
        "feedback" to coach?.result?.text, "principle" to coach?.context?.fixed)
}

// Keep UI drafts outside engine state, scoring, and research exports.
internal fun dialoguePayload(payload: String, dialogue: PackObject) =
    org.json.JSONObject(payload).put("dialogue", dialogue.json()).toString()

private fun Long.elapsed() = coerceIn(0L,Int.MAX_VALUE.toLong()).toInt()

internal fun ChoiceScreenState.pendingDialogue(now: Long, start: Long): PackObject = mapOf(
    "version" to 1, "chat" to chat, "observations" to observations, "preview" to previewOption, "draft" to draft,
    "visible" to optionsVisible, "elapsed" to if(optionsVisible) (now-start).elapsed() else 0,
    "pending" to coach?.let { t -> mapOf("decision" to t.input.decisionId,"option" to t.input.optionId,
        "revision" to t.input.revision,"input" to t.input.inputId,"ms" to t.input.responseTimeMs,
        "inspection" to t.input.observationTimeMs,"background" to t.input.backgroundTimeMs,"buffer" to t.input.bufferEndedAtMs,
        "key" to t.keyDecision,"reason" to t.reason,"answerDraft" to t.answerDraft,"question" to t.followQuestion,
        "reasonIndex" to t.reasonIndex, "answerIndex" to t.answerIndex, "reasonStatus" to t.reasonStatus,
        "requestId" to t.request.requestId,"generating" to t.generating,"asking" to t.asking,"reflecting" to t.reflecting,
        "askInfo" to t.askInfo,"reflection" to t.reflection,"result" to t.result?.text,"validation" to t.result?.validation,
        "fallback" to t.result?.fallback,"reasonElapsed" to (now-t.activeStarted).elapsed(),"reasonMs" to t.reasonMs,
        "answerElapsed" to if(t.reflecting) (now-t.askStarted).elapsed() else 0) })

internal fun restoreTurn(p: PackObject, engine: ChoiceRuntime, view: PackObject, request: ChoiceRequestKey,
    scenes: PackObject?, profile: PackObject?, now: Long, records: List<PackObject>): CoachTurn? {
    val id = request.decisionId
    if (p["revision"] != view["revision"] || p["decision"] != id) return null
    val option = p.text("option")
    val choice = view["decision"].obj().rows("options").firstOrNull { it["id"] == option } ?: return null
    val config = engine.pack.data["coach"]?.obj() ?: profile ?: return null
    val context = coachContext(engine.pack.data,id,option,view["state"].obj(),config)
    val input = ChoiceInput(id,option,p.text("input"),p.number("revision"),p["ms"] as? Int,
        p.number("inspection"),p.number("background"),(p["buffer"] as? Number)?.toLong())
    val asking = p.flag("asking")
    val logged = records.lastOrNull { it["requestId"] == p["requestId"] }
    val result = when {
        logged != null -> CoachResult(logged.text("response"), logged.text("validation"), logged.flag("fallback"))
        p["result"] != null -> CoachResult(p.text("result"),p.text("validation"),p.flag("fallback"))
        p.flag("generating") && !asking -> CoachResult(context.fixed,"interrupted",true)
        else -> null
    }
    return CoachTurn(input,choice.text("text"),p.flag("key"),request,context,
        now-p.number("reasonElapsed"),reason=p.text("reason"),answerDraft=p.text("answerDraft"),
        reasonIndex=p["reasonIndex"] as? Int, answerIndex=p["answerIndex"] as? Int,
        reasonStatus=p["reasonStatus"] as? String ?: "draft",
        scene=scenes?.get("decisions")?.obj()?.get(id)?.obj(), followQuestion=p["question"] as? String,
        reflecting=result==null && (asking || p.flag("reflecting")),
        askInfo=if(asking) mapOf("source" to "script","validation" to "interrupted") else p["askInfo"].obj(),
        askStarted=now-p.number("answerElapsed"), reflection=p["reflection"]?.obj(),
        reasonMs=(p["reasonMs"] as? Number)?.toLong(), result=result)
}
