package com.pocketkb.android.ai

import com.pocketkb.android.core.PackObject
import com.pocketkb.android.core.number
import com.pocketkb.android.core.list
import com.pocketkb.android.core.obj
import com.pocketkb.android.core.rows
import com.pocketkb.android.core.text
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToLong

internal data class RagReply(val passages: List<KnowledgePassage>, val answer: String?, val record: PackObject)
internal data class CoachMisconception(
    val id: String, val claim: Regex, val denial: Regex, val correction: Regex, val text: String, val decisions: List<String>?,
)

private val separators = Regex("[\\p{IsWhite_Space}\\p{P}]")
private fun normalize(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC)
    .lowercase(Locale.ROOT).replace(separators, "")
internal fun reasonLength(text: String): Int = normalize(text).let { it.codePointCount(0, it.length) }
private val citation = Regex("""\[(\d+)\]""")
internal fun citationNumbers(text: String) = citation.findAll(text).map { it.groupValues[1].toIntOrNull() ?: -1 }.distinct().toList()

internal class DebriefRag(private val spec: PackObject) : KnowledgeProvider {
    private fun PackObject.strings(key: String) = (getValue(key) as List<*>).map { it as String }
    val hazard = spec["hazard"] as? String ?: "fire"
    // 原包與研究短版可以共存，僅讓本次摘要對應的決策及選項參與查詢。
    fun scopedTo(data: PackObject): DebriefRag {
        val decisions = data.rows("decisions")
        val ids = decisions.map { it.text("id") }.toSet()
        val options = decisions.flatMap { d -> d.rows("options").map { it.text("id") } }.toSet()
        val scoped = spec.toMutableMap()
        scoped["anchors"] = spec["anchors"].obj().filterKeys { it in ids }
        scoped["optionAnchors"] = spec["optionAnchors"]?.obj().orEmpty().filterKeys { it in options }
        if (spec["keyDecisions"] != null) scoped["keyDecisions"] = spec["keyDecisions"].list().filter { it in ids }
        spec["branchNotes"]?.let {
            scoped["branchNotes"] = spec.rows("branchNotes").mapNotNull { note ->
                val at = note["at"].list().filter { it in ids }
                if (at.isEmpty()) null else note + ("at" to at)
            }
        }
        // 研究版的場景 ID 可能沿用舊題。教練只接收本題原則，勿把摘要當成問答原文。
        val refs = data.getValue("meta").obj().rows("sources").associateBy { it.text("id") }
        if (data["coach"] != null) scoped.putAll(data["coach"].obj())
        return DebriefRag(scoped).also { target ->
            target.studyNotes = decisions.associate { decision ->
                val review = decision["review"].obj()
                val safe = decision.rows("options").first { it["class"] == "correct" }
                val ref = refs.getValue(safe["sourceIds"].list().first().toString())
                decision.text("id") to KnowledgePassage("study_" + decision.text("id"),
                    "演練教材摘要・" + review.text("topic"), ref.text("url"), review.text("why"))
            }
        }
    }

    val profile = spec["keyDecisions"]?.let { spec }
    private val passageRows = spec.rows("passages")
    private val passages = passageRows.associate { row -> row.text("id") to
        KnowledgePassage(row.text("id"), row.text("title"), row.text("url"), row.text("excerpt")) }
    private val negativeBefore = Regex(spec.text("negativeBefore"))
    private val negativeAfter = Regex(spec.text("negativeAfter"))
    private val rules = spec.getValue("outputRules").obj()
    private val restrictions = (passageRows.flatMap { it.strings("forbid") } + rules.strings("danger")).map(::Regex)
    private val factRules = rules.rows("facts").map { row -> row.strings("ids") to Regex(row.text("pattern")) }
    private val prediction = Regex(rules.text("prediction"))
    private val wrongChoiceApproval = Regex(rules.text("wrongChoiceApproval"))
    private val insults = rules.strings("insults")
    private val unknown = spec.text("unknown")
    val coachPrompt = spec.text("coachPrompt")
    private val verdicts = spec.getValue("coachVerdicts").obj()
    private val misconceptionRules = spec.rows("coachMisconceptions").map {
        CoachMisconception(it.text("id"), Regex(it.text("claim")), Regex(it.text("denial")),
            Regex(it.text("correction")), it.text("text"), it["decisions"]?.let { _ -> it.strings("decisions") })
    }
    private val reasonClauses = Regex("""[^。!?；;\n]+[!?]?""")
    private val questionEnd = Regex("""(?:\?|嗎)\s*$""")

    fun misconceptions(reason: String, decisionId: String): List<CoachMisconception> {
        val clauses = reasonClauses.findAll(Normalizer.normalize(reason, Normalizer.Form.NFKC))
            .map { it.value }.filterNot(questionEnd::containsMatchIn).map(::normalize).toList()
        return misconceptionRules.filter { rule ->
            (rule.decisions == null || decisionId in rule.decisions) &&
                clauses.any { rule.claim.containsMatchIn(it) && !rule.denial.containsMatchIn(it) }
        }
    }

    fun coachFallback(context: CoachContext, reason: String): String {
        val rules = misconceptions(reason, context.decisionId)
        val correct = context.choiceClass == "correct"
        if (rules.isNotEmpty()) {
            val correction = verdicts.text(if (correct) "right_wrong" else "wrong_wrong") + rules.joinToString("") { it.text }
            val guidance = Regex("[^。]+。$").find(context.fixed)?.value.orEmpty()
            return correction + guidance.takeIf { correction.length + it.length <= 80 }.orEmpty()
        }
        return (if (correct) "這個選擇是對的。" else "這個選擇需要調整。") + context.fixed
    }

    fun coachInstruction(correct: Boolean, rules: List<CoachMisconception>): String {
        val good = verdicts.text(if (correct) "right_right" else "wrong_reasonable")
        val wrong = verdicts.text(if (correct) "right_wrong" else "wrong_wrong")
        if (rules.isNotEmpty()) return "第一句逐字用「${wrong}」。接著只寫更正：" +
            rules.joinToString("") { it.text } + " 不要複述玩家原話或再列建議。"
        val opening = "首句照抄：合理「${good}」錯誤或離題「${wrong}」"
        return opening + "再針對理由說明關鍵做法。"
    }

    fun validateCoach(answer: String, found: List<KnowledgePassage>, context: CoachContext, reason: String): String {
        if (Regex("選得好[！!。].{0,8}理由.{0,3}(?:修正|不正確|有誤)").containsMatchIn(answer.filterNot { it.isWhitespace() })) return "wrong_verdict"
        val safety = validate(answer, found, AiType.COACH, context.spoilers, context.choiceClass)
        if (safety != "pass") return safety
        val rules = misconceptions(reason, context.decisionId)
        val clauses = answer.split('。', '！', '？', '；', '\n').map(::normalize)
        if (rules.any { rule -> clauses.none(rule.correction::containsMatchIn) }) return "missing_correction"
        for (note in context.notes) {
            val focus = note["focus"]?.list().orEmpty()
            if (note["reject"]?.list().orEmpty().any { answer.contains(it as String) } ||
                (focus.isNotEmpty() && focus.none { answer.contains(it as String) })) return "scene_mismatch"
        }
        if (context.decisionId == "operator" &&
            Regex("(?:你要|你應|你得|精確|主動|先|請)詢問.{0,5}(樓層|房號|煙況)").containsMatchIn(answer))
            return "scene_mismatch"
        if (hazard == "fire" && context.decisionId in setOf("door", "roommate")) {
            if (Regex("安全門|有窗.{0,5}(居室|房間)|換房|前往其他|火勢.{0,3}(擴散|蔓延)").containsMatchIn(answer))
                return "scene_mismatch"
            if (context.optionId == "close_only" &&
                !Regex("(小岑|室友|她|同伴).{0,8}(退回|退開|離開門|遠離門|別開|不要開|退到|退後)").containsMatchIn(answer))
                return "missing_peer_action"
        }
        val correct = context.choiceClass == "correct"
        val acceptable = if (correct) listOf("right_right", "right_wrong") else listOf("wrong_reasonable", "wrong_wrong")
        val verdict = verdicts.entries.firstOrNull {
            val phrase = (it.value as String).dropLast(1)
            answer.startsWith(phrase) && answer.getOrNull(phrase.length)?.let { ch -> ch in "。！？，!?," } == true
        }?.key
        if (Regex("119報警|隔絕煙霧和人|封鎖空氣流通|體力訊號").containsMatchIn(answer)) return "scene_mismatch"
        if (correct && Regex("^(你應該|你選錯|你不該)").containsMatchIn(answer)) return "wrong_verdict"
        if (correct && verdict == "right_wrong" && normalize(reason) == normalize(context.input.text("why"))) return "wrong_verdict"
        if (verdict != null && verdict !in acceptable || rules.isNotEmpty() && verdict != acceptable.last() ||
            !correct && Regex("^(選得好|判斷正確|做得好|完全正確|選對了|你選對)").containsMatchIn(answer)) return "wrong_verdict"
        return "pass"
    }
    fun coachTips(decisionId: String) = spec.getValue("coachTips").obj()[decisionId]
        .let { it as? List<*> }.orEmpty().filterIsInstance<String>()

    override suspend fun retrieve(query: String, hazard: String, k: Int): List<KnowledgePassage> {
        if (hazard != this.hazard) return emptyList()
        val normalized = normalize(query)
        return passageRows.map { row ->
            row.text("id") to if (normalized == normalize(row.text("question"))) 1000 else row.strings("terms").map(::normalize).filter(normalized::contains).sumOf(String::length)
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(k).map { passages.getValue(it.first) }
    }

    private var studyNotes: Map<String, KnowledgePassage> = emptyMap()

    fun anchor(context: CoachContext): KnowledgePassage? {
        studyNotes[context.decisionId]?.let { return it }
        val byOption = spec["optionAnchors"]?.obj()?.get(context.optionId)
        val id = byOption ?: spec["anchors"]?.obj()?.get(context.decisionId)
        return passages[id]
    }

    fun defaultPassage() = spec.strings("defaults").take(1).map(passages::getValue)

    fun suggestions(mistakes: List<String>): List<String> {
        val related = mistakes.flatMap { id -> passageRows.filter { id in it.strings("mistakes") }.map { it.text("id") } }
        return (related + spec.strings("defaults")).distinct().take(3).map { id -> passageRows.first { it["id"] == id }.text("question") }
    }

    fun validate(answer: String, found: List<KnowledgePassage>, type: AiType = AiType.QA, spoilers: List<String> = emptyList(),
        choiceClass: String? = null): String {
        if (normalize(citation.replace(answer, "")).isEmpty() || answer == unknown) return "model_no_answer"
        if (answer.length > (if (type == AiType.COACH) 80 else spec.number("maxAnswer"))) return "too_long"
        if (answer.any { it in spec.text("simplified") }) return "simplified"
        val refs = citationNumbers(answer)
        if (refs.any { it !in 1..found.size }) return "bad_citation"
        if (type == AiType.QA && refs.isEmpty()) return "missing_citation"
        val plain = citation.replace(answer, "")
        if (type == AiType.COACH && (prediction.containsMatchIn(plain) || spoilers.any(plain::contains))) return "spoiler"
        if (type == AiType.COACH && insults.any(plain::contains)) return "personal_attack"
        if (type == AiType.COACH && choiceClass in setOf("misconception", "risk_or_delay") &&
            wrongChoiceApproval.containsMatchIn(plain)) return "wrong_choice_approval"
        for (sentence in plain.split('。','！','？','；','\n')) {
            if (restrictions.any { rule -> rule.findAll(sentence).any { match ->
                    !negativeBefore.containsMatchIn(sentence.take(match.range.first)) &&
                        !negativeAfter.containsMatchIn(sentence.drop(match.range.last + 1))
                } }) return "contradiction"
            if (factRules.any { (ids, pattern) -> found.any { it.id in ids } && pattern.containsMatchIn(sentence) })
                return "fact_conflict"
        }
        return "pass"
    }

    suspend fun answer(input: String, suggested: Boolean, requestId: String, now: () -> Double,
        service: LocalAiService, provider: KnowledgeProvider = this): RagReply {
        val started = now()
        val question = input.trim().take(spec.number("maxQuestion"))
        val found = provider.retrieve(question, hazard, 3)
        val generation = if (found.isEmpty()) null else {
            val prompt = spec.text("prompt") + "\n\n問題（JSON 字串）：" + JSONObject.quote(question)
            service.generate(AiRequest(AiType.QA, prompt, found, 256, null, requestId))
        }
        val validation = if (generation == null) "no_match" else generation.failureReason ?: validate(generation.text?.trim().orEmpty(), found)
        val response = when (validation) {
            "pass" -> generation?.text?.trim()
            "no_match" -> unknown
            else -> null
        }
        return RagReply(found, response, mapOf(
            "eventType" to "rag_qa", "kbVersion" to spec.text("version"), "question" to question, "suggested" to suggested,
            "passageIds" to found.map(KnowledgePassage::id), "modelAnswer" to generation?.text, "validation" to validation,
            "fallback" to (found.isNotEmpty() && validation != "pass"), "requestedBackend" to generation?.execution?.requested?.name, "actualBackend" to generation?.execution?.actual?.name,
            "backendFallback" to generation?.execution?.fallback, "promptChars" to generation?.promptChars, "ttftMs" to generation?.ttftMs,
            "tokensPerSecond" to generation?.tokensPerSec, "totalMs" to (now() - started).roundToLong(),
            "modelVersion" to generation?.model,
            "modelLoadMs" to generation?.modelLoadMs,
        ))
    }
}

internal fun scenarioRags(base: PackObject, profiles: PackObject): Map<String, DebriefRag> =
    profiles.mapValues { (_, raw) ->
        val profile = raw.obj()
        DebriefRag(base + profile + mapOf(
            "coachTips" to emptyMap<String, Any>(), "coachMisconceptions" to profile.getValue("coachMisconceptions"),
            "outputRules" to (base.getValue("outputRules").obj() + mapOf(
                "facts" to emptyList<Any>(), "danger" to profile.getValue("danger")))
        ))
    } + ("drill_fire_dorm" to DebriefRag(base))
