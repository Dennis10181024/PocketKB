package com.pocketkb.android.ui

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.pocketkb.android.ai.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.Rule
import org.junit.Test

class GuideSourceLifecycleTest {
    @get:Rule val rule = createComposeRule()

    @Test fun cancellationClosesOpenReadingAndReplacementInvalidatesLinks() {
        val release = CompletableDeferred<Unit>()
        val model = object : LocalAiService {
            override fun status() = "cached"
            override fun cancel(requestId: String) = Unit
            override suspend fun generate(request: AiRequest): AiResult = withContext(NonCancellable) {
                release.await()
                AiResult("1S")
            }
        }
        lateinit var session: GuideSession
        rule.setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val controls = remember { ChoiceModelServices.get(context.applicationContext).controls }
            session = remember {
                val book = context.assets.open(GUIDE_PATH).use { GuideCatalog.load(it.readBytes()) }
                GuideSession(scope, book, model) { "fixture" }
            }
            DisposableEffect(session) { onDispose { session.close() } }
            GuideChat(session, controls, initialAi = true, candidateReview = false, back = {})
        }
        try {
            fun submit(text: String, id: String) {
                rule.onNodeWithTag("guide_input").performTextInput(text)
                rule.onNodeWithTag("guide_send").performClick()
                rule.waitUntil(8000) { rule.onAllNodesWithTag("guide_source_$id").fetchSemanticsNodes().isNotEmpty() }
            }
            submit("宿舍走廊有濃煙", "F1")
            rule.onNodeWithTag("guide_source_F1").performScrollTo().performClick()
            rule.onNodeWithText("離線原文・工程合成示例").assertExists()
            rule.runOnIdle { session.cancel() }
            rule.onNodeWithText("離線原文・工程合成示例").assertDoesNotExist()
            rule.onNodeWithTag("guide_source_F1").assertDoesNotExist()
            release.complete(Unit)
            rule.onNodeWithText("已取消").assertExists()

            rule.onNodeWithText("只看原文").performClick()
            submit("走廊濃煙", "F1")
            submit("電梯呢？", "F3")
            rule.onNodeWithTag("guide_source_F1").assertDoesNotExist()
            rule.onNodeWithText("只看原文").performClick()
            rule.onNodeWithTag("guide_source_F3").assertDoesNotExist()
        } finally { release.complete(Unit) }
    }
}
