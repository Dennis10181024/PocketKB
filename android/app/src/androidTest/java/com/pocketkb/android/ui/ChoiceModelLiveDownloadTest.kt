package com.pocketkb.android.ui

import android.net.ConnectivityManager
import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketkb.android.MainActivity
import com.pocketkb.android.ai.AiRequest
import com.pocketkb.android.ai.AiType
import com.pocketkb.android.ai.ChoiceModelKind
import com.pocketkb.android.ai.ChoiceModelServices
import com.pocketkb.android.ai.DebriefRag
import com.pocketkb.android.ai.coachContext
import com.pocketkb.android.ai.coachFeedback
import com.pocketkb.android.ai.gemmaDownloads
import com.pocketkb.android.core.obj
import com.pocketkb.android.core.parsePackJson
import com.pocketkb.android.data.PocketKbDatabase
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ChoiceModelLiveDownloadTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun officialE2BDownloadPausesAndResumesFromTheApp() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("pocketkbLiveDownload") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val artifact = gemmaDownloads.getValue(ChoiceModelKind.E2B)
        val directory = File(context.noBackupFilesDir, "choice-models")
        val verified = File(directory, artifact.file)
        val part = File(directory, artifact.file + ".part")
        assumeTrue("Use a test device without a finished E2B file.", !verified.exists())
        runBlocking { PocketKbDatabase.get(context).drillHistoryDao().clearChoice() }
        rule.onNodeWithText("開始情境演練").performClick()
        rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
        val download = hasTestTag("choice_model_download")
        val pause = hasTestTag("choice_model_pause")
        val status = hasTestTag("choice_model_status")
        val list = rule.onNode(hasScrollAction())
        fun tapDownload() {
            list.performScrollToNode(download)
            rule.onNode(download).performClick()
            rule.onNodeWithText("確認下載").performClick()
        }
        fun statusText() = rule.onAllNodes(status).fetchSemanticsNodes().firstOrNull()
            ?.config?.getOrNull(SemanticsProperties.Text)?.joinToString().orEmpty()
        fun waitForTransfer(timeout: Long, complete: () -> Boolean) {
            val terminal = { statusText().contains("中斷") || statusText().contains("Wi-Fi") || statusText().contains("不符") }
            rule.waitUntil(timeout) { complete() || terminal() }
            assertTrue("Download stopped: ${statusText()}, partial bytes=${part.length()}", complete())
        }
        tapDownload()
        waitForTransfer(90_000) { part.length() >= 512 * 1024 }
        list.performScrollToNode(pause)
        rule.onNode(pause).performClick()
        rule.waitUntil(30_000) { statusText().startsWith("已暫停") }
        val offset = part.length()
        assertTrue(offset in 1 until artifact.bytes)
        println("PocketKB paused partial bytes: $offset")
        tapDownload()
        waitForTransfer(480_000) { verified.length() == artifact.bytes }
        assertEquals(artifact.bytes, verified.length())
        assertTrue(!part.exists())
        rule.waitUntil(30_000) { statusText().contains("可離線使用") || statusText().contains("問答仍可查閱原文") }
        println("PocketKB verified bytes: ${verified.length()}; ${statusText()}")
    }
}

class ChoiceModelOfflineGenerationTest {
    @Test fun verifiedModelGeneratesCoachAndRagWhileOffline() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("pocketkbLiveGeneration") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.getSystemService(ConnectivityManager::class.java).activeNetwork == null)
        val services = ChoiceModelServices.get(context)
        val previous = services.selected
        try {
            services.select(ChoiceModelKind.E2B)
            check(services.prepareDebrief()) { "Verified E2B could not load on this device." }
            fun asset(name: String) = context.assets.open(name).bufferedReader().use { parsePackJson(it.readText()) }
            val rag = DebriefRag(asset("kb/fire.json"))
            val pack = asset("packs/fire-dorm.json")
            val state = mapOf("beats" to emptyList<Any>(), "events" to emptyList<Any>())
            val coach = coachFeedback(rag, coachContext(pack, "door", "close_warn", state.obj()),
                "走廊有煙，先關門減少濃煙進來。", null, "phone-model-coach", services.localAiService(this))
            val generation = coach.generation?.let { it.late?.await() ?: it }
            check(generation?.text?.isNotBlank() == true) { "Coach generated no text: ${coach.validation}" }
            println("PocketKB Android coach: ${coach.validation}; loadMs=${generation?.modelLoadMs}; ttftMs=${generation?.ttftMs}; tokensPerSec=${generation?.tokensPerSec}; totalMs=${generation?.latencyMs}")
            val reply = rag.answer("受困時打119要說哪些資訊？", false, "phone-model-qa",
                now = { SystemClock.elapsedRealtimeNanos() / 1_000_000.0 }, service = services.localAiService(this))
            check((reply.record["modelAnswer"] as? String)?.isNotBlank() == true) { "RAG generated no text: ${reply.record["validation"]}" }
            println("PocketKB Android RAG: ${reply.record["validation"]}; loadMs=${reply.record["modelLoadMs"]}; ttftMs=${reply.record["ttftMs"]}; tokensPerSec=${reply.record["tokensPerSecond"]}; totalMs=${reply.record["totalMs"]}")
        } finally {
            services.select(previous)
        }
    }
}

class ChoiceModelTranslatedDeviceTest {
    @Test fun translatedDeviceFallsBackBeforeNativeModelInit() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("pocketkbCheckTranslated") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val models = ChoiceModelServices.get(context)
        assertEquals(false, models.debriefAbiSupported)
        val previous = models.selected
        try {
            models.select(ChoiceModelKind.E2B)
            assertEquals(false, models.prepareDebrief())
            val service = models.localAiService(this)
            assertEquals("unsupported", service.status())
            val response = service.generate(AiRequest(AiType.COACH,
                "fixture", emptyList(), 10, 100, "translated-device"))
            assertEquals("model_unavailable", response.failureReason)
        } finally {
            models.select(previous)
        }
    }
}
