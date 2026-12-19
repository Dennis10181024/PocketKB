package com.pocketkb.android.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.pocketkb.android.ai.ModelNetwork
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModelDownloadDialogTest {
    @get:Rule val rule = createComposeRule()

    @Test fun cellularRequiresAnExplicitCheck() {
        var allowed: Boolean? = null
        rule.setContent { ModelDownloadDialog("Gemma 4 E2B", "2.59", ModelNetwork.CELLULAR, {}) { allowed = it } }
        val download = rule.onNodeWithText("仍用行動網路下載")
        download.assertIsNotEnabled()
        rule.onNodeWithText("我了解將消耗約 2.59 GB 行動網路流量").assertIsOff().performClick()
        download.assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals(true, allowed) }
    }

    @Test fun noValidatedNetworkShowsTheErrorWithoutAConfirmButton() {
        rule.setContent { ModelDownloadDialog("Gemma 4 E2B", "2.59", ModelNetwork.NONE, {}) {} }
        rule.onNodeWithText("目前沒有可用的網際網路連線", substring = true).assertIsDisplayed()
        rule.onNodeWithText("確認下載").assertDoesNotExist()
    }
}
