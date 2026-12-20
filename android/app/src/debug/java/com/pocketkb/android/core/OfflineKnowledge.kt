package com.pocketkb.android.core

import java.security.MessageDigest
import java.text.Normalizer
import java.util.UUID
import org.json.JSONException
import org.json.JSONObject

internal enum class OfflinePurpose { LOOKUP, DRILL, DISASTER, CANDIDATE_REVIEW }

internal enum class OfflinePhase(val label: String) { DURING("災害中"), AFTER("災後") }
internal enum class OfflineEnvironment(val label: String) { INDOOR("室內"), OUTDOOR("戶外"), TRANSIT("交通工具或場站") }
internal enum class OfflineCondition(val label: String) {
    REGION("適用地區"), PHASE("災害階段"), ENVIRONMENT("所處環境"),
    CALL_119("報案是否撥 119"), MOBILE_CALL("是否使用手機"), CALL_CONNECTED("電話是否已接通"),
    OUTSIDE_BASEMENT("人在地下室外或裡面"), BEFORE_UNDERPASS("是否尚未駛入地下道"),
    TYPHOON_ACTIVE("目前是否為颱風期間"), SMOKE_BLOCKS_ESCAPE("濃煙是否已阻斷逃生路徑"),
    EVACUATION_AHEAD("是否在撤離前考慮搭電梯"), STURDY_TABLE("身旁是否有可掩護的穩固桌子"),
    WIND_WEAKENED("風勢是否突然減弱"),
}
internal enum class OfflineStatus { OK, NO_MATCH, UNAVAILABLE, CLARIFICATION_REQUIRED }

internal data class OfflineSearchInput(
    val query: String = "",
    val category: DisasterCategory? = null,
    val region: String = "",
    val phase: OfflinePhase? = null,
    val environment: OfflineEnvironment? = null,
    val candidateFacts: Map<OfflineCondition, Boolean> = emptyMap(),
)

internal data class OfflineSearchRequest(
    val purpose: OfflinePurpose,
    val input: OfflineSearchInput,
    val id: UUID = UUID.randomUUID(),
)

internal data class OfflineSearchResult(
    val requestId: UUID,
    val status: OfflineStatus,
    val cards: List<OfflineCard> = emptyList(),
    val missing: Set<OfflineCondition> = emptySet(),
    val catalogGeneration: UUID? = null,
)

internal data class OfflineSourceVersion(val id: String, val version: String)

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

internal data class OfflineSourceDetails(
    val officialUrl: String,
    val publicationDate: String,
    val lastModifiedAt: String,
    val verifiedAt: String,
    val license: String,
    val rightsUrl: String,
    val restrictions: List<String>,
)

internal data class OfflineReading(
    val card: OfflineCard,
    val body: String,
    val conditions: List<String>,
    val figure: ByteArray?,
    val figureDescription: String?,
    val sourceDetails: OfflineSourceDetails? = null,
)

/** Immutable, digest-pinned offline pack. Request and UI state live outside the catalog. */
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
        val phases: Set<OfflinePhase>,
        val environments: Set<OfflineEnvironment>,
        val conditions: List<String>,
        val candidateChecks: Set<OfflineCondition>,
        val figure: Figure?,
        val sourceDetails: OfflineSourceDetails?,
    )

    fun search(request: OfflineSearchRequest, revoked: Set<OfflineSourceVersion>): OfflineSearchResult {
        val input = request.input
        val region = normalizeRegion(input.region).takeIf { it.isNotBlank() }
        val candidates = records.values.filter { record ->
            request.purpose in record.purposes &&
                OfflineSourceVersion(record.sourceId, record.sourceVersion) !in revoked &&
                (input.category == null || record.chunk.category == input.category) &&
                (region == null || !record.regional || record.regions.any { normalizeRegion(it) == region }) &&
                (input.phase == null || record.phases.isEmpty() || input.phase in record.phases) &&
                (input.environment == null || record.environments.isEmpty() || input.environment in record.environments) &&
                record.candidateChecks.none { input.candidateFacts[it] == false }
        }
        val missing = linkedSetOf<OfflineCondition>()
        val cards = rankedRecords(input.query, candidates).mapNotNull { record ->
            val needs = buildSet {
                if (region == null && record.regional) add(OfflineCondition.REGION)
                if (input.phase == null && record.phases.isNotEmpty()) add(OfflineCondition.PHASE)
                if (input.environment == null && record.environments.isNotEmpty()) add(OfflineCondition.ENVIRONMENT)
                addAll(record.candidateChecks.filterNot(input.candidateFacts::containsKey))
            }
            missing.addAll(needs)
            if (needs.isEmpty()) card(request.id, record) else null
        }
        val status = when {
            cards.isNotEmpty() -> OfflineStatus.OK
            missing.isNotEmpty() -> OfflineStatus.CLARIFICATION_REQUIRED
            else -> OfflineStatus.NO_MATCH
        }
        return OfflineSearchResult(request.id, status, cards, missing)
    }

    private val Record.regional: Boolean get() = regions.isNotEmpty() && "*" !in regions

    private fun rankedRecords(query: String, candidates: List<Record>): List<Record> {
        val text = normalize(query).trim().lowercase()
        if (text.isEmpty()) return candidates.filter { it.sourceDetails == null }

        // Keep exact registered terms ahead of partial CJK token overlap.
        val eligible = candidates.filter { row ->
            row.sourceDetails == null || row.chunk.tags.any { it in text }
        }
        val ranked = RagEngine(eligible.map { it.chunk }).retrieve(text, eligible.size)
        val (exact, partial) = ranked.partition { result ->
            text == normalize(result.chunk.title).lowercase() || text in result.chunk.tags
        }
        val needsPhraseMatch = text.count { it.code in 0x4E00..0x9FFF } > 1
        val relevant = partial.filter { result ->
            val record = records.getValue(result.chunk.id)
            if (record.sourceDetails != null) {
                true // Candidates already require a cataloged phrase, in addition to the BM25 match.
            } else if (record.regional) {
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
        return (exact + relevant).map { records.getValue(it.chunk.id) }
    }

    private fun card(requestId: UUID, record: Record): OfflineCard = OfflineCard(
        citation = OfflineCitation(
            requestId, datasetId, datasetVersion, packDigest, record.chunk.id, record.digest,
            record.sourceId, record.sourceVersion, record.locator,
        ),
        title = record.chunk.title,
        sourceTitle = record.chunk.source.title,
        publisher = record.chunk.source.agency,
        regions = record.regions,
    )

    fun openCitation(
        citation: OfflineCitation,
        revoked: Set<OfflineSourceVersion>,
        readAsset: (String) -> ByteArray?,
    ): OfflineReading? {
        val record = records[citation.chunkId] ?: return null
        if (OfflineSourceVersion(record.sourceId, record.sourceVersion) in revoked) return null
        val card = card(citation.requestId, record).takeIf { it.citation == citation } ?: return null
        val figure = record.figure?.let {
            readAsset(it.file)?.takeIf { bytes -> sha256(bytes) == it.sha256 } ?: return null
        }
        return OfflineReading(card, record.chunk.content, record.conditions, figure, record.figure?.description,
            record.sourceDetails)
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
        private const val SYNTHETIC = "SYNTHETIC_ENGINEERING"
        private const val CANDIDATE = "REAL_SOURCE_CANDIDATE"

        fun load(bytes: ByteArray, expectedSha256: String): OfflineKnowledge? =
            load(bytes, expectedSha256, SYNTHETIC)

        fun loadCandidate(bytes: ByteArray, expectedSha256: String): OfflineKnowledge? =
            load(bytes, expectedSha256, CANDIDATE)

        private fun load(bytes: ByteArray, expectedSha256: String, kind: String): OfflineKnowledge? {
            if (sha256(bytes) != expectedSha256) return null
            return try {
                val pack = JSONObject(bytes.toString(Charsets.UTF_8))
                if (pack.get("schema") != 1 || pack.required("contentKind") != kind) return null
                val rows = pack.getJSONArray("records")
                val records = linkedMapOf<String, Record>()
                val ids = mutableSetOf<String>()
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    val id = row.required("id")
                    require(ids.add(id))
                    val admission = row.required("admission")
                    val inactive = if (kind == CANDIDATE) setOf("SUSPENDED", "WITHDRAWN")
                        else setOf("NOT_REVIEWED", "REVOKED")
                    if (admission in inactive) continue
                    if (admission != kind) return null
                    val record = parseRecord(id, row, kind == CANDIDATE)
                    if (kind == CANDIDATE && record.purposes != setOf(OfflinePurpose.CANDIDATE_REVIEW)) return null
                    if (kind == SYNTHETIC && OfflinePurpose.CANDIDATE_REVIEW in record.purposes) return null
                    records[id] = record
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

        private fun parseRecord(id: String, row: JSONObject, candidate: Boolean): Record {
            val source = row.getJSONObject("source")
            val title = row.required("title")
            val body = row.required("body")
            val digest = sha256(body.toByteArray(Charsets.UTF_8))
            val sourceDetails = if (candidate) {
                require(row.required("contentDigest") == digest && !row.has("figure"))
                require(source.strings("usage_rights").toSet() ==
                    setOf("LOCAL_STORAGE", "REVIEW_DISPLAY", "LOCAL_INFERENCE_REVIEW"))
                OfflineSourceDetails(
                    source.https("url"), source.required("publication_date"), source.required("last_modified_at"),
                    source.required("verified_at"), source.required("license"), source.https("rights_url"),
                    row.strings("restrictions"),
                )
            } else null
            val figure = if (row.has("figure")) row.getJSONObject("figure").let {
                val file = it.required("file")
                val digest = it.required("sha256")
                require(file.matches(Regex("[a-z0-9-]+\\.png")) && digest.matches(Regex("[a-f0-9]{64}")))
                Figure(file, digest, it.required("description"))
            } else null
            return Record(
                chunk = KnowledgeChunk(
                    id, title, body, DisasterCategory.valueOf(row.required("category")),
                    row.strings("tags").map { normalize(it).lowercase() },
                    KnowledgeSource(source.required("publisher"), source.required("title"), url = ""),
                ),
                sourceId = source.required("id"),
                sourceVersion = source.required("version"),
                locator = row.required("locator"),
                digest = digest,
                purposes = row.strings("purposes").map(OfflinePurpose::valueOf).toSet(),
                regions = row.strings("regions"),
                phases = if (row.has("phases")) row.strings("phases").map(OfflinePhase::valueOf).toSet() else emptySet(),
                environments = if (row.has("environments")) {
                    row.strings("environments").map(OfflineEnvironment::valueOf).toSet()
                } else emptySet(),
                conditions = row.strings("conditions"),
                candidateChecks = if (candidate) {
                    row.strings("candidateChecks").map(OfflineCondition::valueOf).toSet()
                        .also { require(it.isNotEmpty() && it.none { check -> check in setOf(
                            OfflineCondition.REGION, OfflineCondition.PHASE, OfflineCondition.ENVIRONMENT,
                        ) }) }
                } else emptySet(),
                figure = figure,
                sourceDetails = sourceDetails,
            )
        }

        private fun JSONObject.https(key: String): String = required(key).also {
            val url = java.net.URI.create(it)
            require(url.scheme == "https" && url.host != null && url.userInfo == null)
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
