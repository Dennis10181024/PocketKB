package com.pocketkb.android.data

import com.pocketkb.android.ai.choicePerformanceReport
import com.pocketkb.android.core.json
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DrillSnapshotTest {
    private fun summary(id: String, scenario: String, order: Long) =
        DrillSessionEntity(id, scenario, "合成測試場次", "CHOICE", order)

    private fun row(id: String, scenario: String, attempt: Int, latency: Int) =
        DrillTurnEntity(id, attempt, JSONObject().put("sessionId", id).put("scenarioId", scenario)
            .put("eventType", "coach_feedback").put("attempt", attempt).put("ttftMs", latency)
            .put("packVersion", "fixture").put("packDigest", "fixture-$scenario")
            .put("reason", "合成使用者理由").apply {
                if (attempt > 1) put("retryFrom", JSONObject().put("revision", 1))
            }.toString())

    private fun archive(snapshot: DrillSnapshot): Map<String, ByteArray> {
        val buffer = ByteArrayOutputStream()
        snapshot.writeZip(buffer, "0.1.9-fixture") { rows ->
            choicePerformanceReport("fixture", "fixture", "15", 35, 1, 1, "0.1.9-fixture", 10,
                "fixture", null, rows).json().toString()
        }
        return buildMap {
            ZipInputStream(buffer.toByteArray().inputStream()).use { zip ->
                while (true) {
                    val path = zip.nextEntry?.name ?: break
                    assertFalse(path.startsWith("/") || ".." in path || path in this)
                    put(path, zip.readBytes())
                }
            }
        }
    }

    @Test fun manifestPairsTwoScenariosSeparateSessionsAndRetriesWithTheirMetrics() {
        val dorm = "drill_fire_dorm"
        val school = "earthquake_school"
        val summaries = listOf(summary("dorm-1", dorm, 1), summary("school-1", school, 2),
            summary("dorm-2", dorm, 3))
        val turns = listOf(row("dorm-1", dorm, 1, 11), row("dorm-1", dorm, 2, 12),
            row("school-1", school, 1, 21), row("dorm-2", dorm, 1, 31))
        val unfinished = ChoiceResumeEntity(scenarioId = school,
            payload = """{"id":"school-empty","digest":"fixture-empty","data":"hidden-resume-fixture"}""")
        val snapshot = DrillSnapshot(summaries, turns, emptyList(), unfinished)
        val files = archive(snapshot)
        val manifest = JSONObject(files.getValue("manifest.json").decodeToString())
        assertEquals(1, manifest.getInt("schemaVersion"))
        assertEquals("0.1.9-fixture", manifest.getString("appVersion"))
        assertEquals(snapshot.matchId, manifest.getString("externalMatchId"))
        assertEquals(snapshot.matchId, snapshot.copy(sessions = summaries.reversed()).matchId)
        assertNotEquals(snapshot.matchId, snapshot.copy(resume = null).matchId)
        assertEquals(9, files.size)
        assertTrue(files.values.none { "hidden-resume-fixture" in it.decodeToString() })
        val sessions = manifest.getJSONArray("sessions")
        val listed = manifest.getJSONArray("files")
        assertEquals(4, sessions.length())
        assertEquals(8, listed.length())
        val expected = mapOf("dorm-1" to listOf(11, 12), "school-1" to listOf(21), "dorm-2" to listOf(31),
            "school-empty" to emptyList())
        val verified = mutableSetOf("manifest.json")
        for (i in 0 until sessions.length()) {
            val session = sessions.getJSONObject(i)
            val id = session.getString("sessionId")
            val directory = session.getString("directory")
            assertEquals(i + 1, session.getInt("order"))
            assertEquals(if (id.startsWith("dorm")) dorm else school, session.getString("scenarioId"))
            val entries = (0 until listed.length()).map(listed::getJSONObject).filter { it.getString("sessionId") == id }
            assertEquals(2, entries.size)
            for (file in entries) {
                val path = file.getString("path")
                assertTrue(path.startsWith("$directory/") && verified.add(path))
                val bytes = files.getValue(path)
                assertEquals(file.getInt("bytes"), bytes.size)
                val body = bytes.decodeToString()
                if (path.endsWith("/choice.jsonl")) {
                    val rows = body.lineSequence().filter(String::isNotBlank).map(::JSONObject).toList()
                    assertTrue(rows.all { it.getString("sessionId") == id })
                    assertEquals(expected.getValue(id), rows.map { it.getInt("ttftMs") })
                    if (id == "dorm-1") {
                        assertEquals(listOf(1, 2), rows.map { it.getInt("attempt") })
                        assertEquals(1, rows.last().getJSONObject("retryFrom").getInt("revision"))
                    }
                    if (id == "school-empty") assertEquals("no_recorded_turns", session.getString("reason"))
                } else {
                    assertEquals("$directory/device-performance.json", path)
                    assertFalse("合成使用者理由" in body)
                    assertEquals("session", file.getString("responsesScope"))
                    assertEquals("export_snapshot", file.getString("deviceAndModelScope"))
                    val responses = JSONObject(body).getJSONArray("responses")
                    assertEquals(file.getInt("responseCount"), responses.length())
                    assertEquals(expected.getValue(id), (0 until responses.length()).map { responses.getJSONObject(it).getInt("ttftMs") })
                }
            }
        }
        assertEquals(files.keys, verified)
    }

    @Test fun refusesCrossSessionResearchRows() {
        val session = summary("dorm-1", "drill_fire_dorm", 1)
        val unrelated = row("another-session", session.scenarioId, 1, 11).copy(sessionId = session.id)
        assertThrows(IllegalArgumentException::class.java) {
            archive(DrillSnapshot(listOf(session), listOf(unrelated), emptyList(), null))
        }
    }
}
