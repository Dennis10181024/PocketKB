package com.pocketkb.android.ai

import com.pocketkb.android.core.PackObject
import com.pocketkb.android.core.number
import com.pocketkb.android.core.rows
import com.pocketkb.android.core.text
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToLong

internal data class RagPassage(
    val id: String, val title: String, val url: String, val excerpt: String, val terms: List<String>,
    val evidence: List<String>, val forbid: List<Regex>, val mistakes: List<String>, val question: String,
)

internal data class RagReply(val passages: List<RagPassage>, val answer: String?, val record: PackObject)

internal class DebriefRag(private val spec: PackObject) {
    private fun PackObject.strings(key: String) = (getValue(key) as List<*>).map { it as String }

    private val passages = spec.rows("passages").map { row ->
        RagPassage(row.text("id"), row.text("title"), row.text("url"), row.text("excerpt"),
            row.strings("terms"), row.strings("evidence"), row.strings("forbid").map(::Regex),
            row.strings("mistakes"), row.text("question"))
    }
    private val separators = Regex("[\\s\\p{Z}\\p{P}]")
    private val sentences = Regex("""([^。！？\[\]\r\n]+[。！？])((?:\[\d+\])+)""")
    private val citation = Regex("""\[(\d+)\]""")
    private val negativeBefore = Regex(spec.text("negativeBefore"))
    private val negativeAfter = Regex(spec.text("negativeAfter"))
    private val restrictions = passages.flatMap(RagPassage::forbid)
    private val unknown = spec.text("unknown")

    private fun normalize(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT).replace(separators, "")

    fun retrieve(question: String): List<RagPassage> {
        val query = normalize(question)
        return passages.map { passage -> passage to passage.terms.map(::normalize).filter(query::contains).sumOf(String::length) }
            .filter { it.second > 0 }.sortedByDescending { it.second }.take(3).map { it.first }
    }

    fun suggestions(mistakes: List<String>): List<String> {
        val related = mistakes.flatMap { id -> passages.filter { id in it.mistakes }.map(RagPassage::id) }
        return (related + spec.strings("defaults")).distinct().take(3).map { id -> passages.first { it.id == id }.question }
    }

    fun validate(answer: String, found: List<RagPassage>): String {
        if (answer == unknown) return "model_no_answer"
        if (answer.length > spec.number("maxAnswer")) return "too_long"
        if (answer.any { it in spec.text("simplified") }) return "simplified"
        val parts = sentences.findAll(answer).toList()
        if (parts.size !in 2..4 || sentences.replace(answer, "").isNotBlank()) return "format"
        for (part in parts) {
            val (_, sentence, refs) = part.groupValues
            val cited = citation.findAll(refs).toList().map { ref ->
                val index = ref.groupValues[1].toIntOrNull() ?: return "bad_citation"
                found.getOrNull(index - 1) ?: return "bad_citation"
            }
            if (restrictions.any { rule -> rule.findAll(sentence).any { match ->
                    !negativeBefore.containsMatchIn(sentence.take(match.range.first)) &&
                        !negativeAfter.containsMatchIn(sentence.drop(match.range.last + 1))
                } }) return "contradiction"
            if (cited.any { passage -> passage.evidence.none { normalize(sentence).contains(normalize(it)) } }) return "unsupported"
        }
        return "pass"
    }

    suspend fun answer(input: String, suggested: Boolean, version: String?, now: () -> Double,
        generate: suspend (String) -> Rq1Generation?): RagReply {
        val started = now()
        val question = input.trim().take(spec.number("maxQuestion"))
        val found = retrieve(question)
        var generation: Rq1Generation? = null
        val validation = if (found.isEmpty()) "no_match" else try {
            val context = found.mapIndexed { i, row -> "[${i + 1}] ${row.title}\n${row.excerpt}" }
            val prompt = (listOf(spec.text("prompt")) + context + "問題（JSON 字串）：${JSONObject.quote(question)}").joinToString("\n\n")
            generation = generate(prompt)
            generation?.answer?.trim()?.let { validate(it, found) } ?: "model_unavailable"
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { "model_error" }
        val response = when (validation) {
            "pass" -> generation?.answer?.trim()
            "no_match" -> unknown
            else -> null
        }
        return RagReply(found, response, mapOf(
            "eventType" to "rag_qa", "kbVersion" to spec.text("version"), "question" to question, "suggested" to suggested,
            "passageIds" to found.map(RagPassage::id), "modelAnswer" to generation?.answer, "validation" to validation,
            "fallback" to (found.isNotEmpty() && validation != "pass"), "ttftMs" to (generation?.nativeTtftMs ?: generation?.firstFragmentMs),
            "tokensPerSecond" to generation?.decodeTokensPerSecond, "totalMs" to (now() - started).roundToLong(),
            "modelVersion" to version.takeIf { generation != null },
        ))
    }
}
