package com.pocketkb.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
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
internal fun GuideEntry(openReview: () -> Unit, open: (Boolean) -> Unit) {
    val controls = ChoiceModelServices.get(LocalContext.current).controls
    val state by controls.state.collectAsState()
    Surface(Modifier.fillMaxWidth(), color = PocketColors.Surface, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("離線 AI 災時引導", color = PocketColors.SafetyOrange, fontWeight = FontWeight.Bold, fontSize = 21.sp)
            Text("教授展示版・工程合成教材，非正式指引", fontSize = 14.sp)
            Text(state.summary, color = PocketColors.Info)
            Button(onClick = { open(true) }, modifier = Modifier.fillMaxWidth().testTag("guide_open")) {
                Text("描述目前情況")
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { open(false) }, modifier = Modifier.testTag("guide_direct")) { Text("直接查閱") }
                GuideSettings(controls)
            }
            TextButton(onClick = openReview, modifier = Modifier.testTag("guide_candidate_review")) {
                Text("審查官方來源候選")
            }
        }
    }
}

@Composable
private fun GuideSettings(controls: ModelControls) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { controls.refreshFile(); open = true }, modifier = Modifier.testTag("guide_settings")) {
        Text("模型設定")
    }
    if (!open) return
    val state by controls.state.collectAsState()
    val requestDownload = rememberDownloadRequest(controls)
    AlertDialog(onDismissRequest = { open = false }, title = { Text("離線模型設定") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.summary, color = PocketColors.Info)
                Text("與演練共用設定。未載入時仍可查閱，資料只在手機上處理。")
                if (state.model == ChoiceModelKind.E2B) {
                    E2BControls(state, controls) { requestDownload(ChoiceModelKind.E2B) }
                    TextButton(onClick = { controls.selectModel(ChoiceModelKind.OFF) }, enabled = !state.modelBusy) {
                        Text("停用 AI，保留模型檔")
                    }
                } else {
                    Button(onClick = { controls.selectModel(ChoiceModelKind.E2B) }, enabled = !state.modelBusy) {
                        Text("選用 Gemma 4 E2B")
                    }
                    DownloadStatus(state)
                    if (state.downloadingModel) TextButton(onClick = controls::pauseModelDownload) { Text("暫停下載") }
                }
            }
        }, confirmButton = { TextButton(onClick = { open = false }) { Text("返回應急") } })
}

@Composable
internal fun DisasterGuide(initialAi: Boolean, candidateReview: Boolean, back: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val engine = ChoiceModelServices.get(app)
    val session = remember(candidateReview) {
        val book = runCatching {
            if (candidateReview) {
                val hash = app.assets.open(CANDIDATE_DIGEST_PATH).bufferedReader().use { it.readText().trim() }
                app.assets.open(CANDIDATE_PATH).use { GuideCatalog.loadCandidate(it.readBytes(), hash) }
            } else {
                app.assets.open(GUIDE_PATH).use { GuideCatalog.load(it.readBytes()) }
            }
        }.getOrNull()
        GuideSession(scope, book, engine.localAiService(scope),
            modelChanging = { engine.controls.state.value.selectionChanging }) {
            engine.controls.state.value.selectionEpoch.toString()
        }
    }
    DisposableEffect(session) { onDispose { session.close() } }
    key(session) { GuideChat(session, engine.controls, initialAi, candidateReview, back) }
}

@Composable
internal fun GuideChat(
    session: GuideSession, controls: ModelControls, initialAi: Boolean, candidateReview: Boolean, back: () -> Unit,
) {
    val settings by controls.state.collectAsState()
    val state by session.state.collectAsState()
    LaunchedEffect(settings.selectionEpoch) { session.syncModel() }
    var draft by remember { mutableStateOf("") }
    var source by remember { mutableStateOf<GuideSource?>(null) }
    var diagnosticTurn by remember { mutableStateOf<GuideTurn?>(null) }
    var useAi by remember { mutableStateOf(initialAi) }
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    val active = state.turns.isNotEmpty()
    val readingSource = source?.let(session::openSource)
    LaunchedEffect(source, readingSource) { if (readingSource == null) source = null }
    fun reset() { focus.clearFocus(); draft = ""; source = null; session.reset() }
    fun submit() {
        if (draft.isBlank()) return
        session.submit(draft, useAi)
        draft = ""
        focus.clearFocus()
    }
    BackHandler {
        when {
            readingSource != null -> source = null
            diagnosticTurn != null -> diagnosticTurn = null
            else -> back()
        }
    }
    diagnosticTurn?.takeIf { it in state.turns }?.let { turn ->
        AlertDialog(onDismissRequest = { diagnosticTurn = null }, title = { Text("本輪執行診斷") },
            text = {
                SelectionContainer {
                    Text(turn.diagnostics.display(), Modifier.verticalScroll(rememberScrollState()))
                }
            },
            confirmButton = { TextButton(onClick = { diagnosticTurn = null }) { Text("關閉") } })
    }
    LaunchedEffect(state.turns) {
        if (active) list.scrollToItem(state.turns.lastIndex)
    }
    readingSource?.let { item ->
        val r = item.reading
        val id = r.card.citation
        AlertDialog(onDismissRequest = { source = null },
            title = { Text(r.card.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val details = r.sourceDetails
                    Text(if (details == null) "離線原文・工程合成示例" else "官方短引文・候選待審",
                        color = PocketColors.SafetyOrange)
                    Text(r.body, fontSize = 18.sp, lineHeight = 28.sp)
                    Text(r.conditions.joinToString("\n"))
                    Text(r.card.publisher + "\n" + r.card.sourceTitle + "\n" + id.sourceId + " / v" +
                        (if (id.sourceVersion == "unknown") "未知" else id.sourceVersion) + " / " + id.locator + "\n資料包 " + id.datasetVersion +
                        "  SHA-256 " + id.packDigest.take(12), color = PocketColors.Info)
                    if (details != null) {
                        fun known(value: String) = if (value == "unknown") "未知" else value
                        Text(details.restrictions.joinToString("\n"))
                        SelectionContainer {
                            Text("發布 ${known(details.publicationDate)}｜官方更新 ${known(details.lastModifiedAt)}" +
                                "\n核對 ${details.verifiedAt}\n原始來源 ${details.officialUrl}" +
                                "\n授權宣告 ${details.license}\n${details.rightsUrl}", fontSize = 13.sp)
                        }
                    } else {
                        Text("延伸核對網址（未連線）\n" + item.url, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { source = null }) { Text("返回對話") } })
    }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回應急") }
            Text(if (candidateReview) "官方來源候選審查" else "離線 AI 災時引導",
                Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = { reset() }, modifier = Modifier.testTag("guide_reset")) {
                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                Text("重新開始")
            }
        }
        Text(if (candidateReview) "候選待 Gate S 審查，請以測試案例操作。緊急危難請撥 119。"
            else "模擬教材，非正式指引。緊急危難請撥 119。", color = PocketColors.SafetyOrange, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text((if (state.available) "資料就緒" else "資料故障") + "  /  " + settings.summary,
                color = PocketColors.Info, fontSize = 13.sp, modifier = Modifier.weight(1f))
            GuideSettings(controls)
            FilterChip(selected = if (candidateReview) useAi else !useAi, onClick = {
                session.cancel()
                useAi = !useAi
            }, label = { Text(if (candidateReview) "Gemma 選段" else "只看原文") })
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("guide_turns"), state = list,
            verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (!active) item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (candidateReview) "查詢待審來源" else "現在遇到什麼情況？",
                        fontWeight = FontWeight.Bold, fontSize = 23.sp)
                    Text("試著說明所在位置和眼前狀況。每次追問會重新查找資料。對話只保留在本頁，請勿輸入真實個資。", color = PocketColors.MidGray)
                    val samples = if (candidateReview)
                        listOf("教室地震正在搖晃，怎麼保護自己？", "颱風時地下室淹水了，可以牽車嗎？", "手機打 119 要怎麼說？")
                    else listOf("宿舍走廊有濃煙，怎麼辦？", "教室正在地震，怎麼保護自己？", "地下室淹水了，可以牽車嗎？")
                    for (sample in samples) {
                        OutlinedButton(onClick = { draft = sample }, modifier = Modifier.fillMaxWidth()) { Text(sample) }
                    }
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
                                OutlinedButton(onClick = { source = session.openSource(ref) }, modifier = Modifier.fillMaxWidth()
                                    .testTag("guide_source_" + ref.reading.card.citation.chunkId)) {
                                    Text("[" + (i+1) + "] " + ref.reading.card.title + " ・ 閱讀")
                                }
                            }
                            if (turn.metrics.isNotBlank()) Text(turn.metrics, color = PocketColors.MidGray, fontSize = 12.sp)
                            if (!turn.pending) TextButton(onClick = { diagnosticTurn = turn }) { Text("執行診斷") }
                        }
                    }
                }
            }
        }
        if (state.topic.isNotBlank() && !state.busy && !candidateReview) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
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
            if (!state.busy || draft.isNotBlank()) FilledIconButton(onClick = { submit() }, enabled = draft.isNotBlank(),
                modifier = Modifier.size(48.dp).testTag("guide_send")) { Icon(Icons.AutoMirrored.Filled.Send, "送出") }
        }
    }
}
