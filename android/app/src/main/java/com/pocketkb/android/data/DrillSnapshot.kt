package com.pocketkb.android.data

import java.io.OutputStream
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

data class DrillSnapshot(
    val sessions: List<DrillSessionEntity>,
    val turns: List<DrillTurnEntity>,
    val messages: List<DrillMessageEntity>,
    val resume: ChoiceResumeEntity?,
) {
    // The restore payload can contain hidden state. Only read its metadata.
    private val saved get() = resume?.let { JSONObject(it.payload) }
    val sessionIds get() = (sessions.map { it.id } + turns.map { it.sessionId } +
        messages.map { it.sessionId } + listOfNotNull(saved?.getString("id"))).distinct()
    val matchId get() = UUID.nameUUIDFromBytes(JSONArray(sessionIds.sorted()).toString().toByteArray()).toString()

    fun writeZip(output: OutputStream, version: String, performance: (List<String>) -> String) {
        val ids = sessionIds
        require(ids.isNotEmpty())
        val entries = JSONArray()
        val files = JSONArray()
        val manifest = JSONObject().put("schemaVersion", 1).put("appVersion", version)
            .put("exportedAt", Instant.now().toString()).put("externalMatchId", matchId)
            .put("sessions", entries).put("files", files).put("energy", "unavailable")
        val summaries = sessions.associateBy { it.id }
        val grouped = turns.groupBy { it.sessionId }
        val chats = messages.groupBy { it.sessionId }
        val restored = saved
        ZipOutputStream(output.buffered()).use { zip ->
            fun write(path: String, text: String): Int {
                val data = text.toByteArray()
                zip.putNextEntry(ZipEntry(path))
                zip.write(data)
                zip.closeEntry()
                return data.size
            }
            ids.forEachIndexed { index, id ->
                val session = summaries[id]
                val rows = grouped[id].orEmpty().map { it.json }
                val parsed = rows.map { require('\n' !in it && '\r' !in it); JSONObject(it) }
                require(parsed.all { !it.has("sessionId") || it.getString("sessionId") == id })
                val active = restored?.optString("id") == id
                fun field(name: String) = parsed.mapNotNull {
                    if (it.isNull(name)) null else it.getString(name)
                }.distinct().let { require(it.size <= 1); it.firstOrNull() }
                val choice = session == null || session.category == CHOICE_HISTORY
                val scenario = session?.scenarioId ?: field("scenarioId") ?: resume?.scenarioId?.takeIf { active }
                    ?: error("Unpaired session")
                if (active) {
                    require(resume?.scenarioId == scenario)
                    require(field("packDigest")?.let { it == restored?.optString("digest") } != false)
                }
                if (choice) require(field("scenarioId")?.let { it == scenario } != false)
                val directory = "S" + (index + 1).toString().padStart(2, '0') + "_" +
                    scenario.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80)
                val entry = JSONObject().put("sessionId", id).put("scenarioId", scenario)
                    .put("scenarioTitle", session?.scenarioTitle ?: scenario)
                    .put("packVersion", field("packVersion") ?: JSONObject.NULL)
                    .put("packDigest", field("packDigest") ?: restored?.optString("digest")?.takeIf { active } ?: JSONObject.NULL)
                    .put("order", index + 1).put("directory", directory)
                    .put("startedAtMs", session?.startedAtMs ?: JSONObject.NULL)
                    .put("endedAtMs", session?.endedAtMs ?: JSONObject.NULL)
                    .put("outcome", session?.outcome ?: "UNKNOWN").put("hasResume", active)
                entries.put(entry)
                fun record(name: String, kind: String, body: String): JSONObject {
                    val path = "$directory/$name"
                    val file = JSONObject().put("path", path).put("kind", kind).put("sessionId", id)
                        .put("bytes", write(path, body))
                    files.put(file)
                    return file
                }
                val lines = buildString {
                    rows.forEach { appendLine(it) }
                    chats[id].orEmpty().forEach { msg ->
                        appendLine(JSONObject().put("eventType","legacy_message").put("sessionId", id)
                            .put("role", msg.role).put("content", msg.content).put("timestampMs", msg.timestampMs)
                            .put("safety", msg.safety).put("progressDelta", msg.progressDelta)
                            .put("outcome", msg.outcome).put("judgeReason", msg.judgeReason).toString())
                    }
                }
                if (lines.isEmpty()) entry.put("status", "empty").put("reason", "no_recorded_turns")
                record("choice.jsonl", "choice", lines)
                val perf = JSONObject(performance(rows))
                record("device-performance.json", "device-performance", perf.toString())
                    .put("responsesScope", "session").put("deviceAndModelScope", "export_snapshot")
                    .put("responseCount", perf.getJSONArray("responses").length())
            }
            write("manifest.json", manifest.toString(2))
        }
    }
}
