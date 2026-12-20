package com.pocketkb.android.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.pocketkb.android.MainActivity
import org.junit.Rule
import org.junit.Test

class DisasterGuideTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun emergencySettingsAndDirectModeWithoutDrill() {
        rule.onNodeWithText("應急").performClick()
        rule.onNodeWithTag("guide_settings").performClick()
        rule.onNodeWithText("離線模型設定").assertExists()
        rule.onNodeWithText("返回應急").performClick()
        rule.onNodeWithTag("guide_direct").performClick()
        rule.onNodeWithText("只看原文").assertIsSelected()
        rule.onNodeWithTag("guide_settings").performClick()
        rule.onNodeWithText("離線模型設定").assertExists()
    }

    @Test fun directReadingFollowUpResetAndLeave() {
        rule.onNodeWithText("應急").performClick()
        rule.onNodeWithTag("guide_open").performClick()
        rule.onNodeWithText("只看原文").performClick()
        fun submit(text: String, id: String) {
            rule.onNodeWithTag("guide_input").performTextInput(text)
            rule.onNodeWithTag("guide_send").performClick()
            rule.waitUntil(8000) { rule.onAllNodesWithTag("guide_source_" + id).fetchSemanticsNodes().isNotEmpty() }
        }
        submit("宿舍走廊有濃煙", "F1")
        rule.onNodeWithTag("guide_source_F1").performScrollTo().performClick()
        rule.onNodeWithText("離線原文・工程合成示例").assertExists()
        rule.onNodeWithText("返回對話").performClick()
        submit("電梯呢？", "F3")
        submit("怎麼報案？", "R1")
        rule.onNodeWithTag("guide_reset").performClick()
        rule.onNodeWithText("現在遇到什麼情況？").assertExists()
        rule.onNodeWithContentDescription("返回應急").performClick()
        rule.onNodeWithTag("guide_open").assertExists()
    }
}
