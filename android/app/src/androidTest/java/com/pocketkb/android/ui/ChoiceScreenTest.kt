package com.pocketkb.android.ui

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketkb.android.MainActivity
import com.pocketkb.android.ai.ChoiceModelServices
import com.pocketkb.android.ai.ModelNetwork
import com.pocketkb.android.data.PocketKbDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import org.json.JSONObject

class ChoiceScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Before fun startFromCleanChoiceFixture() {
        if (InstrumentationRegistry.getArguments().getString("choiceRestart") == "verify") return
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking { PocketKbDatabase.get(context).drillHistoryDao().clearChoice() }
    }

    private fun choose(id: String, expectCoach: Boolean = false) {
        val list = rule.onNode(hasScrollToIndexAction())
        val option = hasTestTag("choice_$id")
        val reveal = hasText("我想好了", substring = false)
        list.performScrollToNode(reveal.or(option))
        rule.onAllNodes(reveal).fetchSemanticsNodes().singleOrNull()?.let {
            rule.onNode(reveal).performClick()
        }
        list.performScrollToNode(option)
        rule.onNode(option).performClick()
        list.performScrollToNode(hasTestTag("choice_confirm"))
        rule.onNodeWithTag("choice_confirm").performClick()
        val next = hasTestTag("choice_coach_continue")
        val suggestion = hasTestTag("suggestion_0")
        repeat(2) {
            list.performScrollToNode(next.or(suggestion))
            if (rule.onAllNodes(suggestion).fetchSemanticsNodes().isNotEmpty()) {
                rule.onNode(suggestion).performClick()
                val field = if (it==0) "choice_coach_reason" else "choice_answer"
                list.performScrollToNode(hasTestTag(field))
                if (InstrumentationRegistry.getArguments().getString("route") == null) rule.onNodeWithTag(field).performTextInput("。")
                list.performScrollToNode(hasTestTag("choice_coach_send"))
                rule.onNodeWithTag("choice_coach_send").performClick()
            }
        }
        list.performScrollToNode(next)
        rule.onNode(next).performClick()
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[com.pocketkb.android.ChoiceViewModel::class.java]
        rule.waitUntil(10_000) { vm.state.value.coach == null && !vm.state.value.busy }
        rule.waitForIdle()
        rule.onNode(next).assertDoesNotExist()
    }

    @Test fun backendSwitchAndOfflineComparisonGate() {
        rule.onNodeWithText("開始情境演練").performClick()
        val list = rule.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("演練設定"))
        rule.onNodeWithText("演練設定").performClick()
        for (backend in listOf("GPU", "CPU")) {
            val chip = hasTestTag("backend_" + backend)
            list.performScrollToNode(chip)
            rule.onNode(chip).performScrollTo().performClick()
            rule.waitUntil(10000) { rule.onAllNodes(chip.and(isSelected()).and(isEnabled())).fetchSemanticsNodes().isNotEmpty() }
        }
        list.performScrollToNode(hasTestTag("compare_backends"))
        if (rule.onAllNodesWithTag("choice_model_download").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("compare_backends").assertIsNotEnabled()
    }

    @Test fun downloadDialogMatchesNetworkAndDoesNotStartWithoutConsent() {
        rule.onNodeWithText("開始情境演練").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
        val download = hasTestTag("choice_model_download")
        val list = rule.onNode(hasScrollToIndexAction())
        list.performScrollToNode(download.or(hasText("載入已下載的 Gemma 4 E2B")))
        if (rule.onAllNodes(download).fetchSemanticsNodes().isEmpty()) return
        val network = rule.runOnIdle { ChoiceModelServices.get(rule.activity.applicationContext).controls.modelNetwork() }
        rule.onNode(download).performClick()
        when (network) {
            ModelNetwork.NONE -> {
                rule.onNodeWithText("目前沒有可用的網際網路連線", substring = true).assertIsDisplayed()
                rule.onNodeWithText("確認下載").assertDoesNotExist()
                rule.onNodeWithText("關閉").performClick()
            }
            ModelNetwork.CELLULAR -> {
                rule.onNodeWithText("模型約 2.59 GB", substring = true).assertIsDisplayed()
                rule.onNodeWithText("仍用行動網路下載").assertIsNotEnabled()
                rule.onNodeWithText("取消", substring = false).performClick()
            }
            else -> {
                rule.onNodeWithText("模型約 2.59 GB", substring = true).assertIsDisplayed()
                rule.onNodeWithText("確認下載").assertIsDisplayed()
                rule.onNodeWithText("取消", substring = false).performClick()
            }
        }
        rule.onNodeWithTag("choice_model_pause").assertDoesNotExist()
        rule.onNode(download).assertIsEnabled()
    }

    @Test fun performanceDocumentContainsMetricsWithoutPlayerText() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val fixture = File.createTempFile("pocketkb-perf-test-", ".json", instrumentation.targetContext.cacheDir)
        val filter = IntentFilter(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            addDataType("application/json")
        }
        val choice = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(fixture)))
        val monitor = instrumentation.addMonitor(filter, choice, true)
        try {
            rule.onNodeWithText("開始情境演練").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
            rule.onNodeWithTag("choice_start").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_prompt").fetchSemanticsNodes().isNotEmpty() }
            for (id in listOf("elevator", "elevator_d1_ok", "elevator_d2_risk")) choose(id)
            val button = hasTestTag("choice_perf_export")
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(button)
            rule.onNode(button).performClick()
            rule.waitUntil(10_000) { runCatching { JSONObject(fixture.readText()).has("responses") }.getOrDefault(false) }
            val raw = fixture.readText()
            val data = JSONObject(raw)
            check(data.getJSONObject("device").getLong("totalRamBytes") > 0L)
            check(data.getJSONArray("responses").length() == 3)
            for (text in listOf("我看到走廊有煙", "reason", "sessionId", "modelAnswer", "requestId"))
                check(!raw.contains(text))
        } finally {
            instrumentation.removeMonitor(monitor)
            fixture.delete()
        }
    }

    @Test fun archiveFromHistoryRequiresReceiptAndDoesNotClearOnCancel() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val ctx = instrumentation.targetContext
        val dao = PocketKbDatabase.get(ctx).drillHistoryDao()
        val id = java.util.UUID.randomUUID().toString()
        runBlocking {
            dao.insertSession(com.pocketkb.android.data.DrillSessionEntity(
                id, "drill_fire_dorm", "宿舍火災", "CHOICE", System.currentTimeMillis()))
            dao.appendChoiceTurn(id, JSONObject().put("sessionId",id).put("attempt",1).toString())
        }
        val file = File(ctx.cacheDir, "archive-$id.zip")
        val monitor = instrumentation.addMonitor(IntentFilter(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            addDataType("application/zip")
        }, Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file))), true)
        try {
            rule.onNodeWithText("紀錄").performClick()
            val clear = rule.onNodeWithText("清空演練紀錄")
            clear.assertIsNotEnabled()
            val export = rule.onNodeWithText("全部匯出")
            rule.waitUntil(10000) { rule.onAllNodes(hasText("全部匯出").and(isEnabled())).fetchSemanticsNodes().isNotEmpty() }
            export.performClick()
            rule.waitUntil(15000) { rule.onAllNodes(hasText("清空演練紀錄").and(isEnabled())).fetchSemanticsNodes().isNotEmpty() }
            java.util.zip.ZipFile(file).use { zip ->
                check(zip.getInputStream(zip.getEntry("manifest.json")).bufferedReader().readText().contains(id))
            }
            clear.performClick()
            rule.onNodeWithText("確認永久清除").assertIsNotEnabled()
            rule.onNodeWithText("取消").performClick()
            runBlocking { check(dao.sessionById(id) != null) }
            // Only attempt deletion against an intentionally invalidated test receipt.
            file.appendText("changed")
            clear.performClick()
            rule.onNode(isToggleable()).performClick()
            rule.onNodeWithText("確認永久清除").performClick()
            rule.waitUntil(10000) {
                rule.onAllNodes(hasText("未清除", substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
            runBlocking { check(dao.sessionById(id) != null) }
        } finally {
            instrumentation.removeMonitor(monitor)
            file.delete()
        }
    }

    @Test fun completedChoiceRemainsInHistoryWithBothExports() {
        rule.onNodeWithText("開始情境演練").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
        rule.onNodeWithTag("choice_start").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_prompt").fetchSemanticsNodes().isNotEmpty() }
        for (id in listOf("elevator", "elevator_d1_ok", "elevator_d2_risk")) choose(id)
        val list = rule.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("回到情境清單"))
        rule.onNodeWithText("回到情境清單").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("紀錄", substring = false).performClick()
        val completed = hasText("宿舍火災", substring = false)
            .and(hasText("危急後獲救", substring = true).or(hasText("危急失敗", substring = true)))
        rule.waitUntil(10_000) { rule.onAllNodes(completed).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(completed).onFirst().performClick()
        list.performScrollToNode(hasText("已作答 3 回合", substring = true))
        rule.onNodeWithText("已作答 3 回合", substring = true).assertIsDisplayed()
        for (label in listOf("匯出研究紀錄（JSONL）", "匯出裝置資訊與效能紀錄（JSON）")) {
            list.performScrollToNode(hasText(label))
            rule.onNodeWithText(label).assertIsDisplayed()
        }
        rule.onNodeWithText("查看完整對話").assertDoesNotExist()
    }

    @Test fun reasonClockExcludesTimeAwayAcrossRepeatedStops() {
        rule.onNodeWithText("開始情境演練").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
        rule.onNodeWithTag("choice_start").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_prompt").fetchSemanticsNodes().isNotEmpty() }
        val list = rule.onNode(hasScrollToIndexAction())
        val close = hasTestTag("choice_elevator")
        val reveal = hasText("我想好了", substring = false)
        list.performScrollToNode(reveal.or(close))
        if (rule.onAllNodes(reveal).fetchSemanticsNodes().isNotEmpty()) rule.onNode(reveal).performClick()
        list.performScrollToNode(close)
        val start = android.os.SystemClock.elapsedRealtime()
        rule.onNode(close).performClick()
        list.performScrollToNode(hasTestTag("choice_confirm"))
        rule.onNodeWithTag("choice_confirm").performClick()
        val reason = hasTestTag("choice_coach_reason")
        list.performScrollToNode(reason)
        rule.onNode(reason).performTextInput("我想把走廊的煙隔開")
        repeat(2) {
            rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            android.os.SystemClock.sleep(1500)
            rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            rule.waitForIdle()
        }
        list.performScrollToNode(hasTestTag("choice_coach_send"))
        rule.onNodeWithTag("choice_coach_send").performClick()
        list.performScrollToNode(hasTestTag("choice_answer"))
        rule.onNodeWithTag("choice_answer").performTextInput("想要快點離開")
        list.performScrollToNode(hasTestTag("choice_coach_send"))
        rule.onNodeWithTag("choice_coach_send").performClick()
        val next = hasTestTag("choice_coach_continue")
        list.performScrollToNode(next)
        rule.waitUntil(12_000) { rule.onAllNodes(next).fetchSemanticsNodes().isNotEmpty() }
        val elapsed = android.os.SystemClock.elapsedRealtime() - start
        rule.runOnIdle {
            val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[com.pocketkb.android.ChoiceViewModel::class.java]
            val row = vm.state.value.coachRecords.last()
            val active = (row["reasonTimeMs"] as Number).toLong()
            check(row["reason"] == "我想把走廊的煙隔開")
            check(active in 1..(elapsed - 3000)) { "Active=$active elapsed=$elapsed" }
        }
    }

    @Test fun coachShowsReasonAndExplainsFallbackWithoutModel() {
        rule.onNodeWithText("開始情境演練").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
        rule.onNodeWithTag("choice_start").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_prompt").fetchSemanticsNodes().isNotEmpty() }
        val list = rule.onNode(hasScrollToIndexAction())
        val close = hasTestTag("choice_elevator")
        val reveal = hasText("我想好了", substring = false)
        list.performScrollToNode(reveal.or(close))
        if (rule.onAllNodes(reveal).fetchSemanticsNodes().isNotEmpty()) rule.onNode(reveal).performClick()
        list.performScrollToNode(close)
        rule.onNode(close).performClick()
        list.performScrollToNode(hasTestTag("choice_confirm"))
        rule.onNodeWithTag("choice_confirm").performClick()
        val reason = hasTestTag("choice_coach_reason")
        list.performScrollToNode(reason)
        rule.onNode(reason).performTextInput("我想把走廊的煙隔開")
        list.performScrollToNode(hasTestTag("choice_coach_send"))
        rule.onNodeWithTag("choice_coach_send").performClick()
        list.performScrollToNode(hasTestTag("choice_answer"))
        rule.onNodeWithTag("choice_answer").performTextInput("想要快點離開")
        list.performScrollToNode(hasTestTag("choice_coach_send"))
        rule.onNodeWithTag("choice_coach_send").performClick()
        val next = hasTestTag("choice_coach_continue")
        list.performScrollToNode(next)
        rule.waitUntil(12_000) { rule.onAllNodes(next).fetchSemanticsNodes().isNotEmpty() }
        val statement = hasText("你的理由　我想把走廊的煙隔開")
        list.performScrollToNode(statement)
        rule.onNode(statement).assertExists()
        list.performScrollToNode(hasTestTag("choice_coach_reply"))
        rule.onNodeWithText("尚未載入本地模型", substring = true).assertExists()
        rule.onNodeWithText("系統預設回饋").assertExists()
        rule.onNodeWithTag("choice_coach_reply").assertExists()
        list.performScrollToNode(next)
        rule.onNode(next).assertTextContains("繼續看結果")
        rule.onNode(next).performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(next).fetchSemanticsNodes().isEmpty() }
    }

    private fun capture(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (InstrumentationRegistry.getArguments().getString("pocketkbScreens") != "true") return
        val target = requireNotNull(instrumentation.targetContext.getExternalFilesDir(null))
        val image = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(target, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }

    @Test fun operatorAsksForRoomAndReturnsToDoorGap() {
        rule.onNodeWithText("開始情境演練").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
        rule.onNodeWithTag("choice_start").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_prompt").fetchSemanticsNodes().isNotEmpty() }
        for (id in listOf("close_warn", "help_roommate", "partial_call")) choose(id)
        rule.onNodeWithTag("choice_prompt").assertTextContains("接線員追問", substring = true)
        choose("operator_ok")
        rule.onNodeWithTag("choice_prompt").assertTextContains("焦味", substring = true)
    }

    @Test fun choicePathObservationFatalRetryAndSafeRescue() {
        rule.onNodeWithText("開始情境演練").performClick()
        fun await(tag: String) = rule.waitUntil(10_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        await("choice_pack_drill_fire_dorm")
        rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
        rule.onNodeWithText("演練中可能出現受傷的結果，你可以隨時停止。").assertIsDisplayed()
        capture("step52-notice")
        rule.onNodeWithTag("choice_start").performClick()
        await("choice_prompt")
        rule.onNodeWithText("消防隊是不是已經知道了", substring = true).assertExists()
        capture("step52-choice")
        val list = rule.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("先看看四周"))
        rule.onNodeWithText("先看看四周").performScrollTo().performClick()
        rule.onNodeWithTag("choice_inspection").assertTextContains("房門還開著一條縫", substring = true)
        for (id in listOf("elevator", "elevator_d1_ok", "elevator_d2_risk")) choose(id)
        rule.waitUntil(10_000) { rule.onAllNodesWithText("受困電梯，等待救援").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("choice_grade").assertTextContains("重傷", substring = true)
        rule.onNodeWithTag("choice_score").assertTextContains("8 / 100", substring = true)
        list.performScrollToNode(hasTestTag("choice_perf_export"))
        rule.onNodeWithTag("choice_perf_export").assertIsDisplayed()
        val scoreDetail = hasText("計分明細")
        list.performScrollToNode(scoreDetail)
        rule.onNode(scoreDetail).performClick()
        val descentDetail = hasText("受困應變 7.5 / 15", substring = true)
        list.performScrollToNode(descentDetail)
        rule.onNode(descentDetail).assertIsDisplayed()
        capture("step52-fatal")
        list.performScrollToNode(hasText("錯誤逐條解析"))
        rule.onNodeWithText("錯誤逐條解析").assertIsDisplayed()
        val elevatorQuestion = hasText("為什麼火災時不能搭電梯？", substring = false)
        list.performScrollToNode(elevatorQuestion)
        rule.onNode(elevatorQuestion).performScrollTo().performClick()
        val fallback = hasText("以下為原始資料", substring = true)
        rule.waitUntil(10_000) { rule.onAllNodes(fallback).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(fallback).performScrollTo().assertIsDisplayed()
        list.performScrollToNode(hasTestTag("choice_retry"))
        rule.onNodeWithTag("choice_retry").performClick()
        await("choice_prompt")
        val safe = listOf("close_warn", "help_roommate", "full_call", "seal_gap", "window_signal", "keep_line", "stay_ready", "answer_rescuer")
        for (id in safe) choose(id)
        await("choice_grade")
        rule.onNodeWithTag("choice_grade").assertTextContains("無傷", substring = true)
        list.performScrollToNode(hasText("首次分數 8 → 重來後分數 100"))
        rule.onNodeWithText("首次分數 8 → 重來後分數 100").assertIsDisplayed()
        capture("step52-safe")
        list.performScrollToNode(hasText("回到情境清單"))
        rule.onNodeWithText("回到情境清單").performClick()
    }

    @Test fun allPracticePacksAreListedAndMetroCanBeSkipped() {
        rule.onNodeWithText("開始情境演練").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        for (id in listOf("typhoon_outage_draft", "earthquake_home_trapped_draft", "landslide_mountain_road_draft", "barrier_lake_downstream_draft")) {
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("choice_pack_$id"))
            rule.onNodeWithTag("choice_pack_$id").assertIsDisplayed()
        }
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("choice_pack_flood_low_home_draft"))
        rule.onNodeWithTag("choice_pack_flood_low_home_draft").assertTextContains("待審查", substring = true)
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("自主練習"))
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("choice_pack_metro_attack_draft"))
        rule.onNodeWithTag("choice_pack_metro_attack_draft").performClick()
        rule.onNodeWithText("包含突發攻擊", substring = true).assertIsDisplayed()
        rule.onNodeWithText("跳過此情境").performClick()
        rule.onNodeWithTag("choice_pack_drill_fire_dorm").assertIsDisplayed()
    }

    @Test fun fiveStudyRoutesWithNoKeyboard() {
        rule.onNodeWithText("開始情境演練").performClick()
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[com.pocketkb.android.ChoiceViewModel::class.java]
        rule.waitUntil(10000) { vm.state.value.study.size == 5 && !vm.state.value.busy }
        val settings = vm.state.value.immersive
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val vectors = context.assets.open("packs/guided/routes.json").bufferedReader().use {
            JSONObject(it.readText()).getJSONArray("vectors")
        }
        val list = rule.onNode(hasScrollToIndexAction())
        try {
            rule.runOnIdle { vm.setImmersive(settings.copy(formal=true, buffer=0, audio=false)) }
            var count = 0
            for (i in 0 until vectors.length()) {
                val vector = vectors.getJSONObject(i)
                if (vector.getString("kind") != (InstrumentationRegistry.getArguments().getString("route") ?: "safe")) continue
                val tag = hasTestTag("choice_pack_" + vector.getString("id"))
                list.performScrollToNode(tag)
                rule.onNode(tag).performClick()
                list.performScrollToNode(hasTestTag("choice_start"))
                rule.onNodeWithTag("choice_start").performClick()
                rule.waitUntil(10000) { vm.state.value.view != null && !vm.state.value.busy }
                val steps = vector.getJSONArray("steps")
                for (j in 0 until steps.length()) {
                    choose(steps.getJSONObject(j).getString("option"))
                    rule.waitUntil(10000) { vm.state.value.chat.size == j+1 && !vm.state.value.busy }
                }
                check(vm.state.value.review != null)
                list.performScrollToNode(hasText("回到情境清單"))
                rule.onNodeWithText("回到情境清單").performClick()
                rule.waitUntil(10000) { vm.state.value.view == null && !vm.state.value.busy }
                count++
            }
            check(count == 5)
        } finally {
            rule.runOnIdle { vm.setImmersive(settings) }
        }
    }

    @Test fun allEightPracticeRoutesCanRecoverOffline() {
        rule.onNodeWithText("開始情境演練").performClick()
        val paths = mapOf(
            "earthquake_school" to listOf("use_triangle", "cover_retry_ok"),
            "metro_attack_draft" to listOf("metro_distance_myth", "metro_distance_repair_ok"),
            "flood_low_home_draft" to listOf("flood_power_ok", "flood_wet_panel_myth", "flood_wet_panel_repair_ok"),
            "typhoon_outage_draft" to listOf("typhoon_light_myth", "light_retry_ok"),
            "earthquake_home_trapped_draft" to listOf("home_cover_myth", "home_cover_repair_ok"),
            "landslide_mountain_road_draft" to listOf("slide_alert_myth", "slide_alert_repair_ok"),
            "barrier_lake_downstream_draft" to listOf("lake_alert_myth", "lake_alert_repair_ok"),
            "earthquake_fire_draft" to listOf("quakefire_cover_myth", "quakefire_cover_repair_ok"),
        )
        for ((pack, path) in paths) {
            val list = rule.onNode(hasScrollToIndexAction())
            val tag = hasTestTag("choice_pack_$pack")
            rule.waitForIdle()
            list.performScrollToNode(tag)
            rule.onNode(tag).performClick()
            list.performScrollToNode(hasTestTag("choice_start"))
            rule.onNodeWithTag("choice_start").performClick()
            for (id in path) {
                rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_prompt").fetchSemanticsNodes().isNotEmpty() }
                choose(id, expectCoach = true)
            }
            list.performScrollToNode(hasText("停止演練"))
            rule.onNodeWithText("停止演練").performClick()
            rule.onNodeWithText("停止並回到清單").performClick()
            rule.waitUntil(10000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        }
    }

    @Test fun schoolAndFloodCoachWithoutModel() {
        rule.onNodeWithText("開始情境演練").performClick()
        for ((pack, option) in listOf("earthquake_school" to "take_cover", "flood_low_home_draft" to "flood_power_ok")) {
            val list = rule.onNode(hasScrollToIndexAction())
            val entry = hasTestTag("choice_pack_$pack")
            rule.waitForIdle()
            list.performScrollToNode(entry)
            rule.onNode(entry).performClick()
            list.performScrollToNode(hasTestTag("choice_start"))
            rule.onNodeWithTag("choice_start").performClick()
            rule.waitUntil(10000) { rule.onAllNodesWithTag("choice_prompt").fetchSemanticsNodes().isNotEmpty() }
            choose(option)
            val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[com.pocketkb.android.ChoiceViewModel::class.java]
            rule.waitUntil(10000) { vm.state.value.optionsVisible }
            list.performScrollToNode(hasText("停止演練"))
            rule.onNodeWithText("停止演練").performClick()
            rule.onNodeWithText("停止並回到清單").performClick()
            rule.waitUntil(10000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
        }
    }

    @Test fun resumesAfterForceStop() {
        val args = InstrumentationRegistry.getArguments()
        val phase = args.getString("choiceRestart")
        assumeTrue(phase == "prepare" || phase == "verify")
        rule.onNodeWithText("開始情境演練").performClick()
        fun await(tag: String) = rule.waitUntil(10_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[com.pocketkb.android.ChoiceViewModel::class.java]
        val list = rule.onNode(hasScrollToIndexAction())
        val draft = "我想知道走廊有什麼"
        if (phase == "prepare") {
            await("choice_pack_earthquake_school")
            rule.onNodeWithTag("choice_pack_earthquake_school").performClick()
            rule.onNodeWithTag("choice_start").performClick()
            await("choice_prompt")
            choose("take_cover")
            rule.waitUntil(10_000) {
                rule.onAllNodesWithText("小維說：「我想拉開後門，叫隔壁班一起走。」我怎麼回他？").fetchSemanticsNodes().isNotEmpty()
            }
            val option = hasTestTag("choice_watch_door")
            val reveal = hasText("我想好了")
            list.performScrollToNode(reveal.or(option))
            if (rule.onAllNodes(reveal).fetchSemanticsNodes().isNotEmpty()) rule.onNode(reveal).performClick()
            for(tag in listOf("choice_watch_door","choice_confirm","suggestion_0","choice_coach_send")){
                list.performScrollToNode(hasTestTag(tag))
                rule.onNodeWithTag(tag).performClick()
            }
            list.performScrollToNode(hasTestTag("choice_answer"))
            rule.onNodeWithTag("choice_answer").performTextInput(draft)
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            rule.waitUntil(10000) { runBlocking {
                PocketKbDatabase.get(context).drillHistoryDao().choiceResume()?.payload?.contains(draft)==true
            } }
        } else {
            rule.waitUntil(10000) { vm.state.value.coach?.answerDraft == draft }
            check(vm.state.value.chat.size == 1)
            check(vm.state.value.coach?.input?.optionId == "watch_door")
            list.performScrollToNode(hasTestTag("choice_answer"))
            rule.onNodeWithTag("choice_answer").assertTextContains(draft)
            rule.onNodeWithTag("choice_confirm").assertDoesNotExist()
            list.performScrollToNode(hasTestTag("choice_prompt"))
            rule.onNodeWithTag("choice_prompt").assertTextContains("小維說：「我想拉開後門", substring = true)
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("停止演練"))
            rule.onNodeWithText("停止演練").performClick()
            rule.onNodeWithText("停止並回到清單").performClick()
            await("choice_pack_earthquake_school")
        }
    }

    @Test fun readingSettingsEnlargeTextAndExposeSemantics() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("choice-reading", 0)
        val previousSize = preferences.getInt("size", 0)
        val previousContrast = preferences.getBoolean("contrast", false)
        preferences.edit().putInt("size", 0).putBoolean("contrast", false).commit()
        try {
            rule.onNodeWithText("開始情境演練").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_pack_drill_fire_dorm").fetchSemanticsNodes().isNotEmpty() }
            val heading = rule.onNodeWithTag("choice_heading")
            val baseline = heading.fetchSemanticsNode().boundsInRoot.height
            rule.onNodeWithText("閱讀設定").performClick()
            val larger = rule.onNodeWithTag("choice_read_size_2")
            larger.assertIsNotSelected().performClick().assertIsSelected()
            val contrast = rule.onNodeWithTag("choice_read_contrast")
            contrast.assertIsOff().performClick().assertIsOn()
            rule.onNodeWithText("完成").performClick()
            check(heading.fetchSemanticsNode().boundsInRoot.height > baseline)
            check(rule.onNodeWithTag("choice_read_canvas").captureToImage().toPixelMap()[0, 0] == Color.Black)
            check(preferences.getInt("size", 0) == 2 && preferences.getBoolean("contrast", false))
            rule.onNodeWithTag("choice_pack_drill_fire_dorm").performClick()
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("choice_start"))
            rule.onNodeWithTag("choice_start").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithTag("choice_prompt").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("choice_prompt")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("停止演練"))
            rule.onNodeWithText("停止演練").performClick()
            rule.onNodeWithText("停止並回到清單").performClick()
        } finally {
            preferences.edit().putInt("size", previousSize).putBoolean("contrast", previousContrast).commit()
        }
    }
}
