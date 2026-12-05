package com.pocketkb.android.core

import java.security.MessageDigest
import java.text.Normalizer
import java.util.UUID
import org.json.JSONException
import org.json.JSONObject

internal enum class OfflinePurpose { LOOKUP, DRILL, DISASTER }

internal data class OfflineCitation(
    val requestId: UUID,
    val datasetId: String,
    val datasetVersion: String,
    val packDigest: String,
    val chunkId: String,
    val chunkDigest: String,
    val sourceId: String,
    val sourceVersion: String,
    val locator: String,
)

internal data class OfflineCard(
    val citation: OfflineCitation,
    val title: String,
    val sourceTitle: String,
    val publisher: String,
    val regions: List<String>,
)

internal data class OfflineReading(
    val card: OfflineCard,
    val body: String,
    val conditions: List<String>,
    val figure: ByteArray?,
    val figureDescription: String?,
)

/** A pinned, preloaded synthetic pack. Construct a separate session for each entry point. */
internal class OfflineKnowledge private constructor(
    private val datasetId: String,
    private val datasetVersion: String,
    private val packDigest: String,
    private val records: Map<String, Record>,
) {
    private data class Figure(val file: String, val sha256: String, val description: String)

    private data class Record(
        val chunk: KnowledgeChunk,
        val sourceId: String,
        val sourceVersion: String,
        val locator: String,
        val digest: String,
        val purposes: Set<OfflinePurpose>,
        val regions: List<String>,
        val conditions: List<String>,
        val figure: Figure?,
    )

    fun session(purpose: OfflinePurpose): Session = Session(purpose)

    inner class Session internal constructor(private val purpose: OfflinePurpose) {
        private var cards: Map<String, OfflineCard> = emptyMap()

        fun lookup(query: String, category: DisasterCategory? = null, region: String? = null): List<OfflineCard> {
            val requestId = UUID.randomUUID()
            val requestedRegion = region?.let(::normalizeRegion)?.takeIf { it.isNotBlank() }
            if (purpose == OfflinePurpose.DISASTER && requestedRegion == null) {
                cards = emptyMap()
                return emptyList()
            }
            val eligible = records.values.filter { record ->
                purpose in record.purposes &&
                    (category == null || record.chunk.category == category) &&
                    (requestedRegion == null || record.regions.any { it == "*" || normalizeRegion(it) == requestedRegion })
            }
            val text = normalize(query).trim()
            val orderedIds = if (text.isEmpty()) {
                eligible.map { it.chunk.id }
            } else {
                // Keep exact registered terms ahead of partial CJK token overlap.
                // RagEngine supplies the order within each group.
                val ranked = RagEngine(eligible.map { it.chunk }).retrieve(text, eligible.size)
                val (exact, partial) = ranked.partition { result ->
                    text == normalize(result.chunk.title) || text in result.chunk.tags
                }
                val needsPhraseMatch = text.count { it.code in 0x4E00..0x9FFF } > 1
                val relevant = partial.filter { result ->
                    val record = records.getValue(result.chunk.id)
                    if (record.regions.any { it != "*" }) {
                        matchesRegionalQuery(text, record)
                    } else {
                        val chunk = result.chunk
                        val fields = (chunk.tags + listOf(chunk.title, chunk.content, chunk.source.title, chunk.source.agency))
                            .map { normalize(it).lowercase() }
                        !needsPhraseMatch || result.matchedTerms.any { term ->
                            term.length >= 2 && fields.any { term in it }
                        }
                    }
                }
                (exact + relevant).map { it.chunk.id }
            }
            val results = orderedIds.map { id ->
                val record = records.getValue(id)
                OfflineCard(
                    citation = OfflineCitation(
                        requestId, datasetId, datasetVersion, packDigest, id, record.digest,
                        record.sourceId, record.sourceVersion, record.locator,
                    ),
                    title = record.chunk.title,
                    sourceTitle = record.chunk.source.title,
                    publisher = record.chunk.source.agency,
                    regions = record.regions,
                )
            }
            cards = results.associateBy { it.citation.chunkId }
            return results
        }

        fun open(citation: OfflineCitation, readAsset: (String) -> ByteArray?): OfflineReading? {
            val card = cards[citation.chunkId]?.takeIf { it.citation == citation } ?: return null
            val record = records.getValue(citation.chunkId)
            val figure = record.figure?.let {
                readAsset(it.file)?.takeIf { bytes -> sha256(bytes) == it.sha256 } ?: return null
            }
            if (cards[citation.chunkId]?.citation != citation) return null
            return OfflineReading(card, record.chunk.content, record.conditions, figure, record.figure?.description)
        }
    }

    private fun matchesRegionalQuery(query: String, record: Record): Boolean {
        val districts = record.regions.filterNot { it == "*" }.map(::normalizeRegion)
        val localNames = districts + record.chunk.tags.map(::normalizeRegion).filter { tag ->
            tag.length >= 2 && districts.any { it.endsWith(tag) }
        }
        val normalizedQuery = normalizeRegion(query)
        val districtPrefix = localNames.filter { normalizedQuery.startsWith(it) }.maxByOrNull { it.length }
        val topic = normalizedQuery.removePrefix(districtPrefix.orEmpty()).trim()
        if (topic.isEmpty()) return districtPrefix != null
        val labels = record.chunk.tags + record.chunk.title + districts
        return labels.any { topic in normalizeRegion(it) }
    }

    companion object {
        fun load(bytes: ByteArray, expectedSha256: String): OfflineKnowledge? {
            if (sha256(bytes) != expectedSha256) return null
            return try {
                val pack = JSONObject(bytes.toString(Charsets.UTF_8))
                if (pack.get("schema") != 1 || pack.required("contentKind") != "SYNTHETIC_ENGINEERING") return null
                val rows = pack.getJSONArray("records")
                val records = linkedMapOf<String, Record>()
                val ids = mutableSetOf<String>()
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    val id = row.required("id")
                    require(ids.add(id))
                    when (row.required("admission")) {
                        "NOT_REVIEWED", "REVOKED" -> continue
                        "SYNTHETIC_ENGINEERING" -> records[id] = parseRecord(id, row)
                        else -> return null
                    }
                }
                OfflineKnowledge(
                    pack.required("dataset"), pack.required("version"), expectedSha256,
                    records.toSortedMap(),
                )
            } catch (_: JSONException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private fun parseRecord(id: String, row: JSONObject): Record {
            val source = row.getJSONObject("source")
            val title = row.required("title")
            val body = row.required("body")
            val figure = if (row.has("figure")) row.getJSONObject("figure").let {
                val file = it.required("file")
                val digest = it.required("sha256")
                require(file.matches(Regex("[a-z0-9-]+\\.png")) && digest.matches(Regex("[a-f0-9]{64}")))
                Figure(file, digest, it.required("description"))
            } else null
            return Record(
                chunk = KnowledgeChunk(
                    id, title, body, DisasterCategory.valueOf(row.required("category")),
                    row.strings("tags").map(::normalize),
                    KnowledgeSource(source.required("publisher"), source.required("title"), url = ""),
                ),
                sourceId = source.required("id"),
                sourceVersion = source.required("version"),
                locator = row.required("locator"),
                digest = sha256(body.toByteArray(Charsets.UTF_8)),
                purposes = row.strings("purposes").map(OfflinePurpose::valueOf).toSet(),
                regions = row.strings("regions"),
                conditions = row.strings("conditions"),
                figure = figure,
            )
        }

        private fun JSONObject.required(key: String): String =
            (get(key) as? String)?.takeIf { it.isNotBlank() } ?: throw JSONException("Invalid $key")

        private fun JSONObject.strings(key: String): List<String> {
            val array = getJSONArray(key)
            return List(array.length()) { index ->
                (array.get(index) as? String)?.takeIf { it.isNotBlank() } ?: throw JSONException("Invalid $key")
            }
        }

        private fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC)

        private fun normalizeRegion(text: String): String = normalize(text).trim().replace('台', '臺')

        private fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
    }
}
