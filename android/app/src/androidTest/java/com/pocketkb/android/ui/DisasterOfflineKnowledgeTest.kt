package com.pocketkb.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.pocketkb.android.MainActivity
import org.junit.Rule
import org.junit.Test

class DisasterOfflineKnowledgeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun emergencyEntryOpensARegionalSourceAndReturnsToTheSameSearch() {
        openLookup()
        val lookup = rule.onNodeWithTag("disaster-offline-lookup")
        rule.onNodeWithText("搜尋").assertIsNotEnabled()
        rule.onNodeWithText("地區（縣市及行政區）").performTextInput("台中市西區")
        rule.onNodeWithText("關鍵字（選填）").performTextInput("避難所")
        lookup.performScrollToNode(hasText("搜尋"))
        rule.onNodeWithText("搜尋").performClick()

        val source = "西區甲號收容點（虛構）"
        lookup.performScrollToNode(hasText("適用地區 臺中市西區"))
        rule.onNodeWithText("適用地區 臺中市西區").assertIsDisplayed()
        lookup.performScrollToNode(hasText(source))
        rule.onNodeWithText(source).performClick()

        val reader = rule.onNodeWithTag("offline-knowledge-reader")
        val location = hasText("fixture/places/P1｜0.1.0", substring = true)
        reader.performScrollToNode(location)
        rule.onNode(location).assertIsDisplayed()
        val unknown = "開設狀態、可用名額、座標與路線均未知。"
        reader.performScrollToNode(hasText(unknown))
        rule.onNodeWithText(unknown).assertIsDisplayed()

        reader.performScrollToNode(hasText("返回搜尋結果"))
        rule.onNodeWithText("返回搜尋結果").performClick()
        lookup.performScrollToNode(hasText("避難所"))
        rule.onNodeWithText("避難所").assertIsDisplayed()
        lookup.performScrollToNode(hasText("返回應急"))
        rule.onNodeWithText("返回應急").performClick()
        rule.onNodeWithText("先找到下一步").assertIsDisplayed()
        openLookup()
        rule.onNodeWithText("搜尋").assertIsNotEnabled()
        rule.onNodeWithText("避難所").assertDoesNotExist()
    }

    @Test fun unmatchedOrChangedRegionCannotShowThePreviousSource() {
        openLookup()
        val lookup = rule.onNodeWithTag("disaster-offline-lookup")
        val regionLabel = "地區（縣市及行政區）"
        val source = "西區甲號收容點（虛構）"
        val noMatch = "沒有找到適用的離線來源。"
        rule.onNodeWithText(regionLabel).performTextInput("臺中市西區")
        lookup.performScrollToNode(hasText("搜尋"))
        rule.onNodeWithText("搜尋").performClick()
        lookup.performScrollToNode(hasText(source))
        rule.onNodeWithText(source).assertIsDisplayed()

        lookup.performScrollToNode(hasText(regionLabel))
        rule.onNodeWithText(regionLabel).performTextReplacement("臺中市東區")
        rule.onNodeWithText(source).assertDoesNotExist()
        rule.onNodeWithText(noMatch).assertDoesNotExist()
        lookup.performScrollToNode(hasText("搜尋"))
        rule.onNodeWithText("搜尋").performClick()
        lookup.performScrollToNode(hasText(noMatch))
        rule.onNodeWithText(noMatch).assertIsDisplayed()
        rule.onNodeWithText(source).assertDoesNotExist()
    }

    private fun openLookup() {
        rule.onNodeWithText("應急").performClick()
        rule.onNodeWithText("災時／災後離線查閱（合成測試）").performClick()
    }
}
