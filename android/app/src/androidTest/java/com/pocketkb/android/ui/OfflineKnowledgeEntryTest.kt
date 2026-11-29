package com.pocketkb.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.pocketkb.android.MainActivity
import org.junit.Rule
import org.junit.Test

class OfflineKnowledgeEntryTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun resourceLookupOpensLocalSourceAndReturnsToQuery() {
        rule.onNodeWithText("知識").performClick()
        rule.onNodeWithText("離線來源查閱（合成測試）").performClick()
        rule.onNodeWithText("搜尋離線來源").performTextInput("房間示意圖")
        rule.onNodeWithText("搜尋").performClick()
        rule.onNodeWithText("怎麼讀演練房間示意圖？").performClick()
        rule.onNodeWithText("合成講義第 1 頁", substring = true).assertIsDisplayed()
        val reader = rule.onNodeWithTag("offline-knowledge-reader")
        val body = hasText("藍色圓點位於圖的左下方", substring = true)
        val figure = hasContentDescription("虛構房間示意圖。兩個矩形代表家具，藍色和橘色圓點代表觀察位置。")
        reader.performScrollToNode(body)
        rule.onNode(body).assertIsDisplayed()
        reader.performScrollToNode(figure)
        rule.onNode(figure).assertIsDisplayed()
        reader.performScrollToNode(hasText("返回搜尋結果"))
        rule.onNodeWithText("返回搜尋結果").performClick()
        rule.onNodeWithText("房間示意圖").assertIsDisplayed()
        rule.onNodeWithText("怎麼讀演練房間示意圖？").assertIsDisplayed()
    }

    @Test fun disasterModeClearsPriorQueryAndShowsOnlyStaticSyntheticData() {
        rule.onNodeWithText("知識").performClick()
        rule.onNodeWithText("離線來源查閱（合成測試）").performClick()
        rule.onNodeWithText("搜尋離線來源").performTextInput("房間示意圖")
        rule.onNodeWithText("搜尋").performClick()
        rule.onNodeWithText("災時查閱（西區合成）").performClick()
        rule.onNodeWithText("房間示意圖").assertDoesNotExist()
        rule.onNodeWithText("西區甲號收容點（虛構）").performClick()
        rule.onNodeWithText("開設狀態、可用名額、座標與路線均未知。").assertIsDisplayed()
    }

    @Test fun leavingPreviewRestoresExistingKnowledgeQueryAndCategory() {
        rule.onNodeWithText("知識").performClick()
        rule.onNodeWithText("想了解什麼？").performTextInput("餘震")
        val earthquakeChip = rule.onNode(hasText("地震") and isSelectable())
        earthquakeChip.performClick()
        val list = rule.onNodeWithTag("knowledge-resources-list")
        list.performScrollToNode(hasText("地震後撤離"))
        rule.onNodeWithText("地震後撤離").performClick()
        list.performScrollToNode(hasText("離線來源查閱（合成測試）"))
        rule.onNodeWithText("離線來源查閱（合成測試）").performClick()
        rule.onNodeWithText("返回防災資料").performClick()
        rule.onNodeWithText("餘震").assertIsDisplayed()
        earthquakeChip.assertIsSelected()
        list.performScrollToNode(hasText("地震後撤離"))
        rule.onNode(hasText("地震後撤離") and hasText("收合內容")).assertIsDisplayed()
    }
}
