package com.pocketkb.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketkb.android.ai.*

internal val guideEnabled = true

@Composable
internal fun GuideEntry(open: () -> Unit) {
    Surface(onClick = open, modifier = Modifier.fillMaxWidth().testTag("guide_open"),
        color = PocketColors.Surface, shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("離線 AI 災時引導", color = PocketColors.SafetyOrange, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                Text("描述情況、追問並閱讀本機來源。沒有模型也能直查。", lineHeight = 23.sp)
                Text("教授展示版・模擬教材", color = PocketColors.Info, fontSize = 14.sp)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "開始對話", tint = PocketColors.SafetyOrange)
        }
    }
}

private fun modelText(model: String) = when (model) {
    "ready" -> "E2B 已載入"
    "cached" -> "E2B 已下載，使用時驗證"
    "not_downloaded" -> "E2B 未下載"
    "unsupported" -> "此裝置不支援 E2B"
    else -> "未選用 E2B"
}

@Composable
internal fun DisasterGuide(back: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val session = remember {
        val engine = ChoiceModelServices.get(app)
        val book = runCatching { app.assets.open(GUIDE_PATH).use { GuideCatalog.load(it.readBytes()) } }.getOrNull()
        GuideSession(scope, book, engine.localAiService(scope)) { engine.selected.name }
    }
    DisposableEffect(session) { onDispose { session.close() } }
    GuideChat(session, back)
}

@Composable
internal fun GuideChat(session: GuideSession, back: () -> Unit) {
    val state by session.state.collectAsState()
    var draft by remember { mutableStateOf("") }
    var source by remember { mutableStateOf<GuideSource?>(null) }
    var useAi by remember { mutableStateOf(true) }
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    val active = state.turns.isNotEmpty()
    fun reset() { focus.clearFocus(); draft = ""; source = null; session.reset() }
    fun submit() {
        if (draft.isBlank() || state.busy) return
        session.submit(draft, useAi)
        draft = ""
        focus.clearFocus()
    }
    BackHandler { if (source != null) source = null else back() }
    LaunchedEffect(state.turns) {
        if (active) list.scrollToItem(state.turns.lastIndex)
    }
    source?.takeIf { item -> state.turns.any { item in it.sources } }?.let { item ->
        val r = item.reading
        val id = r.card.citation
        AlertDialog(onDismissRequest = { source = null },
            title = { Text(r.card.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("離線原文・工程合成示例", color = PocketColors.SafetyOrange)
                    Text(r.body, fontSize = 18.sp, lineHeight = 28.sp)
                    Text(r.conditions.joinToString("\n"))
                    Text(r.card.publisher + "\n" + r.card.sourceTitle + "\n" + id.sourceId + " / v" +
                        id.sourceVersion + " / " + id.locator + "\n資料包 " + id.datasetVersion +
                        "  SHA-256 " + id.packDigest.take(12), color = PocketColors.Info)
                    Text("延伸核對網址（未連線）\n" + item.url, fontSize = 13.sp)
                }
            },
            confirmButton = { TextButton(onClick = { source = null }) { Text("返回對話") } })
    }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回應急") }
            Text("離線 AI 災時引導", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { reset() }, modifier = Modifier.testTag("guide_reset")) {
                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                Text("重新開始")
            }
        }
        Text("模擬教材，非正式指引。緊急危難請撥 119。", color = PocketColors.SafetyOrange, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text((if (state.available) "資料就緒" else "資料故障") + "  /  " + modelText(state.model),
                color = PocketColors.Info, fontSize = 13.sp, modifier = Modifier.weight(1f))
            FilterChip(selected = !useAi, onClick = {
                session.cancel()
                useAi = !useAi
            }, label = { Text("只看原文") })
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("guide_turns"), state = list,
            verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (!active) item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("現在遇到什麼情況？", fontWeight = FontWeight.Bold, fontSize = 23.sp)
                    Text("試著說明所在位置和眼前狀況。每次追問會重新查找資料。對話只保留在本頁，請勿輸入真實個資。", color = PocketColors.MidGray)
                    for (sample in listOf("宿舍走廊有濃煙，怎麼辦？", "教室正在地震，怎麼保護自己？", "地下室淹水了，可以牽車嗎？")) {
                        OutlinedButton(onClick = { draft = sample }, modifier = Modifier.fillMaxWidth()) { Text(sample) }
                    }
                    if (state.model !in setOf("ready", "cached"))
                        Text("要使用模型，請先至「演練」的「演練設定」選擇 Gemma 4 E2B，下載並載入。現在可直接查閱。", color = PocketColors.Info)
                }
            }
            items(state.turns) { turn ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(Modifier.align(Alignment.End).padding(start = 32.dp), color = PocketColors.MutedSurface,
                        shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)) {
                        Text(turn.question, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                    }
                    Surface(color = PocketColors.Surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(turn.label, color = PocketColors.SuccessGreen, fontWeight = FontWeight.Bold)
                            if (turn.pending) LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(turn.answer, fontSize = 17.sp, lineHeight = 26.sp)
                            turn.sources.forEachIndexed { i, ref ->
                                OutlinedButton(onClick = { source = ref }, modifier = Modifier.fillMaxWidth()
                                    .testTag("guide_source_" + ref.reading.card.citation.chunkId)) {
                                    Text("[" + (i+1) + "] " + ref.reading.card.title + " ・ 閱讀")
                                }
                            }
                            if (turn.metrics.isNotBlank()) Text(turn.metrics, color = PocketColors.MidGray, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (state.topic.isNotBlank() && !state.busy) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            item { Text(state.topic, color = PocketColors.Info, fontSize = 13.sp) }
            val hints = when {
                state.topic.startsWith("火災") -> listOf("電梯呢？", "所有出口都有煙", "怎麼報案？")
                state.topic.startsWith("地震") -> listOf("我在教室", "改在車站候車", "怎麼報案？")
                else -> listOf("電箱泡水了", "受困出不去", "怎麼報案？")
            }
            items(hints) { hint -> SuggestionChip(onClick = { draft = hint }, label = { Text(hint) }) }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it.take(240) }, maxLines = 3,
                modifier = Modifier.weight(1f).testTag("guide_input"),
                label = { Text(if (active) "追問或更新情況" else "描述情況") })
            Spacer(Modifier.width(8.dp))
            if (state.busy) TextButton(onClick = session::cancel, modifier = Modifier.testTag("guide_cancel")) { Text("取消") }
            else FilledIconButton(onClick = { submit() }, enabled = draft.isNotBlank(),
                modifier = Modifier.size(48.dp).testTag("guide_send")) { Icon(Icons.AutoMirrored.Filled.Send, "送出") }
        }
    }
}
