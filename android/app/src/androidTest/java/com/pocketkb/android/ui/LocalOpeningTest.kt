package com.pocketkb.android.ui

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketkb.android.MainActivity
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test

class LocalOpeningTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun studyConsentAndQrWithoutUploading() {
        val inst = InstrumentationRegistry.getInstrumentation()
        rule.onNodeWithText("開始情境演練").performClick()
        rule.waitUntil(10000) { rule.onAllNodesWithTag("toggle_study").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("toggle_study").performScrollTo().performClick()
        try {
            rule.waitUntil(10000) { rule.onAllNodesWithText("切換到原版自主練習").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("choice_pack_drill_fire_dorm").performScrollTo().performClick()
            rule.onNodeWithText("拍攝情境照片").assertDoesNotExist()
            rule.onNodeWithTag("photo_consent").assertIsOff().performScrollTo().performClick()
            fun capture(label: String, image: Bitmap) {
                val result = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().putExtra("data", image))
                val monitor = inst.addMonitor(IntentFilter(MediaStore.ACTION_IMAGE_CAPTURE), result, true)
                try {
                    rule.onNodeWithText(label).performScrollTo().performClick()
                    rule.waitUntil(10000) { monitor.hits > 0 }
                    rule.waitForIdle()
                } finally { inst.removeMonitor(monitor) }
            }
            val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
            capture("拍攝情境照片", bitmap)
            rule.waitUntil(10000) { rule.onAllNodesWithText("同意上傳並生成一張").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("同意上傳並生成一張").assertIsNotEnabled()
            val matrix = com.google.zxing.qrcode.QRCodeWriter().encode("PK14.1056938096983." + "0".repeat(32),
                com.google.zxing.BarcodeFormat.QR_CODE, 240, 240)
            for (y in 0..239) for (x in 0..239) bitmap.setPixel(x,y,if (matrix[x,y]) -16777216 else -1)
            capture("拍攝受試者 QR Code", bitmap)
            rule.waitUntil(10000) { rule.onAllNodesWithText("已讀取研究碼", substring=true).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("同意上傳並生成一張").assertIsEnabled()
            rule.onNodeWithTag("photo_consent").performScrollTo().performClick()
            rule.onNodeWithText("同意上傳並生成一張").assertDoesNotExist()
            rule.onNodeWithTag("choice_start").assertIsEnabled()
        } finally {
            rule.onNodeWithText("回到情境清單").performScrollTo().performClick()
            rule.onNodeWithTag("toggle_study").performScrollTo().performClick()
        }
    }

    @Test fun cameraPreviewStaysLocalAndCanBeCleared() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val packs = inst.targetContext.assets.open("packs/manifest.json").bufferedReader().use {
            JSONObject(it.readText()).getJSONArray("packs")
        }
        for (i in 0 until packs.length()) checkNotNull(openingCue(packs.getJSONObject(i).getString("id")))
        rule.onNodeWithText("開始情境演練").performClick()
        val fire = "choice_pack_drill_fire_dorm"
        rule.waitUntil(10000) { rule.onAllNodesWithTag(fire).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag(fire).performClick()
        val camera = "拍照預覽開場（離線）"
        rule.waitUntil(10000) { rule.onAllNodesWithText(camera).fetchSemanticsNodes().isNotEmpty() }
        val intent = Intent().putExtra("data", Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888))
        val monitor = inst.addMonitor(IntentFilter(MediaStore.ACTION_IMAGE_CAPTURE),
            Instrumentation.ActivityResult(Activity.RESULT_OK, intent), true)
        try {
            rule.onNodeWithText(camera).performScrollTo().performClick()
            val label = hasText("本機特效示意 · 火警與濃煙", substring = true)
            rule.waitUntil(10000) { rule.onAllNodes(label).fetchSemanticsNodes().isNotEmpty() }
            rule.onNode(label).performScrollTo().assertIsDisplayed()
            rule.onNodeWithText("同意上傳並生成一張").assertDoesNotExist()
            rule.onNodeWithText("改用預設圖").performScrollTo().performClick()
            rule.onNode(label).assertDoesNotExist()
            rule.onNodeWithTag("choice_start").performScrollTo().performClick()
            rule.waitUntil(10000) { rule.onAllNodesWithTag("choice_start").fetchSemanticsNodes().isEmpty() }
        } finally { inst.removeMonitor(monitor) }
    }
}
