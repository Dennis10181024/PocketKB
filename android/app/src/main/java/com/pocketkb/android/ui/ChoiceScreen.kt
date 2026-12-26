package com.pocketkb.android.ui

import android.content.Context
import android.media.MediaPlayer
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketkb.android.ChoiceViewModel
import com.pocketkb.android.ChoiceScreenState
import com.pocketkb.android.ChoiceImmersiveSettings
import com.pocketkb.android.CoachTurn
import com.pocketkb.android.suggestions
import com.pocketkb.android.ai.CoachResult
import com.pocketkb.android.ai.ChoiceModelKind
import com.pocketkb.android.ai.ModelNetwork
import com.pocketkb.android.ai.ModelState
import com.pocketkb.android.ai.ModelControls
import com.pocketkb.android.ai.gemmaDownloads
import com.pocketkb.android.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ChoiceRoute(onLegacy: () -> Unit, onKnowledge: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier, model: ChoiceViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val baseTypography = MaterialTheme.typography
    val typography = remember(baseTypography, state.readingSize) {
        baseTypography.readingScale(choiceReadingSizes[state.readingSize].second)
    }
    val colors = if (state.highContrast) choiceHighContrast else MaterialTheme.colorScheme
    MaterialTheme(colorScheme = colors, typography = typography) {
        Surface(modifier = modifier.fillMaxSize().testTag("choice_read_canvas"), color = colors.background) {
            ChoiceScreenContent(state, model, onLegacy, onKnowledge)
        }
    }
}

@Composable
private fun ChoiceScreenContent(state: ChoiceScreenState, model: ChoiceViewModel, onLegacy: () -> Unit,
    onKnowledge: (String, String) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var exit by remember { mutableStateOf(false) }
    var seeSettings by remember { mutableStateOf(false) }
    var readingSettings by rememberSaveable { mutableStateOf(false) }
    var showDrafts by rememberSaveable { mutableStateOf(true) }
    var evaluation by rememberSaveable { mutableStateOf(false) }
    var knowledgeOpen by rememberSaveable { mutableStateOf(false) }
    val controls = model.controls
    val settings by controls.state.collectAsStateWithLifecycle()
    val requestDownload = rememberDownloadRequest(controls)
    var performanceSession by rememberSaveable { mutableStateOf<String?>(null) }
    var performanceStatus by remember { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf("") }
    val view = state.view
    var researchStatus by rememberSaveable(view?.get("sessionId")) { mutableStateOf("") }
    val opening = remember { OpeningPhoto() }
    val scenes = (view?.get("scenarioId") as? String ?: state.preview?.get("id") as? String)?.let { model.scenesFor(it) }
    LaunchedEffect(state.preview,view,state.immersive.formal) {
        if (state.immersive.formal || state.preview == null) opening.clear()
        if (state.immersive.formal) opening.invitation = ""
    }
    val progress = view?.get("state")?.obj()
    val decision = view?.get("decision")?.obj()
    val review = state.review
    val preferences = state.immersive
    val hazard = view?.get("hazard") as? String
    val revision = view?.get("revision") as? Int
    val dormRag = state.ragSuggestions.isNotEmpty()
    var ragQuestion by rememberSaveable(view?.get("sessionId"), revision) { mutableStateOf("") }
    val retryAvailable = !preferences.formal || (view?.number("attempt") ?: 1) <= preferences.retries
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    var locationId by rememberSaveable(view?.get("sessionId"), revision) { mutableStateOf("") }
    var transferAnswer by rememberSaveable(view?.get("sessionId"), revision) { mutableStateOf("") }
    val list = rememberLazyListState()
    if (evaluation) {
        Rq1Route(onClose = { evaluation = false })
        return
    }
    val coachTurn = state.coach
    val tail = 1 + state.chat.size
    LaunchedEffect(view?.get("sessionId"), state.preview, revision, state.previewOption,
        coachTurn?.request?.requestId, coachTurn?.result != null, coachTurn?.reflecting) {
        if (view == null) list.scrollToItem(0)
        else if (list.firstVisibleItemIndex >= (tail - 1).coerceAtLeast(0)) {
            list.scrollToItem(if (coachTurn != null || state.previewOption != null) tail + 1 else tail)
        }
    }
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) { foreground = true; model.background(false) }
            if (event == Lifecycle.Event.ON_STOP) { foreground = false; model.background(true) }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); model.background(true); model.cancelReviewQuestion() }
    }
    LaunchedEffect(revision, view?.get("sessionId"), foreground) {
        if (decision != null && revision != null && foreground && !state.optionsVisible) {
            delay(preferences.buffer * 1_000L)
            model.reveal(revision)
        }
    }
    val profile = when (hazard) {
        "fire", "earthquake_fire" -> "fire"
        "earthquake" -> "earthquake"
        "flood", "landslide", "typhoon", "barrier_lake" -> "flood"
        "manmade" -> "metro"
        else -> null
    }
    val track = profile?.let { "$it-${if ((progress?.number("clock") ?: 0) >= 3) 2 else 1}" }
        ?.takeIf { foreground && decision != null && preferences.audio }
    DisposableEffect(track) {
        val player = if (track == null) null else MediaPlayer()
        if (player != null) runCatching {
            context.assets.openFd("choice-audio/$track.wav").use { source ->
                player.setDataSource(source.fileDescriptor, source.startOffset, source.length)
            }
            player.isLooping = true
            player.setVolume(.22f, .22f)
            player.setOnPreparedListener { it.start() }
            player.prepareAsync()
        }
        onDispose { player?.release() }
    }
    LaunchedEffect(revision, view?.get("sessionId")) {
        val animations = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (foreground && preferences.haptic && state.reducedCue && animations > 0f) {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.vibrate(VibrationEffect.createOneShot(95, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
    BackHandler(view != null || state.preview != null) {
        if (!state.busy) {
            if (state.preview != null) model.preview(null)
            else if (review != null) model.exit()
            else exit = true
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-ndjson")) { uri ->
        val sessionId = view?.text("sessionId")
        if (uri != null && sessionId != null) scope.launch {
            try {
                val data = model.export(sessionId)
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(data) }
                }
                researchStatus = "本場研究紀錄已匯出。"
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                researchStatus = "無法寫入研究紀錄，請另選儲存位置。"
            }
        }
    }
    val exportPerformance = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val sessionId = performanceSession
        if (uri != null) scope.launch {
            try {
                val data = model.exportPerformance(sessionId)
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(data) }
                }
                performanceStatus = "裝置資訊與效能紀錄已匯出。"
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                performanceStatus = "無法寫入效能紀錄，請另選儲存位置。"
            }
        }
    }
    val exportComparison = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val report = state.benchResult
        if (uri != null && report != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(report) }
                }
                performanceStatus = "CPU／GPU 比較紀錄已匯出。"
            } catch (_: java.io.IOException) { performanceStatus = "無法匯出，請另選位置。" }
            catch (_: SecurityException) { performanceStatus = "無法寫入該位置。" }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) { model.cancelReviewQuestion(); controls.importModel(uri) } }
    if (exit) AlertDialog(onDismissRequest = { exit = false }, title = { Text("停止這次演練？") },
        confirmButton = { TextButton(onClick = { exit = false; model.exit() }) { Text("停止並回到清單") } },
        dismissButton = { TextButton(onClick = { exit = false }) { Text("繼續") } })
    if (readingSettings) ChoiceReadingDialog(state.readingSize, state.highContrast,
        onChange = model::setReadingPreferences, onClose = { readingSettings = false })
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(state.preview?.text("title") ?: state.title.takeIf { view != null } ?: "情境演練",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }.testTag("choice_heading"))
            TextButton(onClick = { readingSettings = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("閱讀設定") }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (performanceStatus.isNotBlank()) Text(performanceStatus, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        items(state.chat, key = { it.text("id") }) { row ->
            OutlinedCard(Modifier.fillMaxWidth().testTag("history_" + row.text("id"))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScenePhoto(row["frame"] as? Int, row.text("prompt"))
                    row["lines"].list().forEach { Text(it.toString()) }
                    row["observations"].list().forEach { Text(it.toString(),color=MaterialTheme.colorScheme.primary) }
                    Text(row.text("prompt"), fontWeight=FontWeight.Bold)
                    for ((field,label) in listOf("choice" to "我","reason" to "理由","question" to "教練",
                        "answer" to "我的想法","feedback" to "回饋","principle" to "重點")) {
                        val text = row[field] as? String ?: continue
                        if (text.isBlank() || field=="principle" && text==row["feedback"]) continue
                        Text("$label　$text", modifier=Modifier.fillMaxWidth().background(
                            if(field in listOf("choice","reason","answer")) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,MaterialTheme.shapes.medium).padding(12.dp))
                    }
                }
            }
        }
        when {
            review != null -> {
                item {
                    SectionTitle(review.text("type"))
                    (review["injury"] as? String)?.let { Text("本人傷勢｜$it", modifier = Modifier.testTag("choice_grade")) }
                    Text(review.text("summary"))
                    if (preferences.showScore) review["score"]?.obj()?.let { EscapeScore(it, review["firstScore"] as? Int) }
                    view?.get("lines").list().forEach { Text(it.toString()) }
                    SectionTitle("傷勢清單")
                    val injuries = review.rows("injuries")
                    if (injuries.isEmpty()) Text("本場無紀錄的傷勢事件。")
                    for ((pair, group) in injuries.groupBy { it.text("subjectName") to it.text("label") }) {
                        Text(pair.first+"｜"+pair.second+if (group.size > 1) "（${group.size} 次）" else "")
                    }
                    SectionTitle("演練回顧")
                }
                scenes?.get("lessons")?.list()?.forEach { lesson -> item { Text(lesson.toString()) } }
                val episodes = state.transferQuiz?.rows("episodes").orEmpty()
                if (episodes.isNotEmpty()) item { SectionTitle("換個情況，哪些原則還適用？") }
                items(episodes, key = { "episode_" + it.text("at") }) {
                    Text(it.text("title"), fontWeight=FontWeight.Bold)
                    Text(it.text("lesson"))
                    StoryPractice(it, false, scenes)
                }
                if (review.rows("mistakes").isNotEmpty()) item { SectionTitle("錯誤逐條解析") }
                items(review.rows("mistakes")) { mistake ->
                    SectionTitle(mistake.text("topic"))
                    Text("我選了：「${mistake.text("optionText")}」")
                    val coach = state.coachRecords.lastOrNull { row ->
                        listOf("decisionId", "optionId", "attempt", "occurrence").all { row[it] == mistake[it] }
                    }
                    if (coach == null) Text("哪裡有問題｜"+mistake.text("problem")) else {
                        Text("你當時的理由｜"+coach.text("reason").ifBlank { "未填寫" })
                        Text("教練當時的回應｜"+coach.text("response"))
                        coach["reflection"]?.obj()?.let { Text("當時的追問｜" + it.text("question")); Text("追問時的回答｜" + it.text("answer")) }
                    }
                    Text("可能導致｜"+mistake.text("risk"))
                    (mistake["actual"] as? String)?.let { Text("本場記錄：$it") }
                    if (coach == null) Text("為什麼另一個做法較好｜「${mistake.text("betterText")}」 "+mistake.text("why"))
                    else Text("較安全的選項｜「${mistake.text("betterText")}」")
                    mistake.rows("sources").forEach {
                        TextButton(onClick = { uriHandler.openUri(it.text("url")) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(it.text("title"))
                        }
                    }
                }
                if (dormRag && !preferences.formal) item(key = "dorm-rag") {
                    SectionTitle("問口袋知識庫")
                    Text("離線查詢。問題與回答會保存在試玩紀錄，請勿輸入個人資料。")
                    for (suggestion in state.ragSuggestions) OutlinedButton(
                        onClick = { ragQuestion = suggestion; model.askRag(suggestion, true) },
                        enabled = !state.answerBusy, modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(suggestion) }
                    OutlinedTextField(value = ragQuestion, onValueChange = { ragQuestion = it.take(160) },
                        label = { Text("輸入你的問題") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                    Button(onClick = { model.askRag(ragQuestion, false) }, enabled = ragQuestion.isNotBlank() && !state.answerBusy,
                        modifier = Modifier.heightIn(min = 48.dp)) { Text("查詢") }
                    if (state.answerBusy) {
                        GenerationWait("本地模型生成中…")
                        TextButton(onClick = model::cancelReviewQuestion) { Text("取消查詢") }
                    }
                    state.ragReply?.let { reply ->
                        val record = reply.record
                        Text("查詢完成，耗時 ${record["totalMs"]} 毫秒", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        if (record["backendFallback"] != null) Text("GPU 無法使用，已切換為 CPU")
                        else record["actualBackend"]?.let { Text("使用 $it") }
                        reply.answer?.let { Text(it) }
                        val evidence = if (record["kbVersion"].toString().startsWith("fire-")) "原始資料" else "官方資料摘要"
                        if (record["fallback"] == true) Text(when (record["validation"]) {
                            "model_unavailable" -> "未載入 Gemma 4 E2B，以下為${evidence}。"
                            "model_error" -> "本地模型無法完成查詢，以下為${evidence}。"
                            else -> "模型回答未通過檢查，以下為${evidence}。"
                        })
                        reply.passages.forEachIndexed { index, source ->
                            TextButton(onClick = { uriHandler.openUri(source.sourceUrl) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("[${index + 1}] ${source.title}")
                            }
                            if (record["fallback"] == true) Text(source.text)
                        }
                    }
                }
                item {
                    if (review.rows("goodDecisions").isNotEmpty()) {
                        SectionTitle("做對的決定")
                        review.rows("goodDecisions").forEach { Text(it.text("topic")+"｜"+it.text("why")) }
                    }
                    (review["companion"] as? String)?.let { Text(it) }
                    (review["copingWhy"] as? String)?.let {
                        SectionTitle("和同伴一起穩住")
                        Text(it)
                    }
                    val downhillGood = (review["downhillGood"] as? List<*>).orEmpty()
                    if (downhillGood.isNotEmpty()) {
                        SectionTitle("受困後做對的事")
                        downhillGood.forEach { Text(it.toString()) }
                    }
                    val groups = listOf("做對的決定" to "good", "下次可以補上的" to "improvements", "這次的危險選擇與後果" to "dangers")
                    if ("mistakes" !in review) for ((label, key) in groups) {
                        val rows = review.rows(key)
                        if (rows.isEmpty()) continue
                        SectionTitle(label)
                        for (row in rows) {
                            (row["optionText"] as? String)?.let { Text("「$it」") }
                            for (field in listOf("why", "text", "outcome", "tip")) (row[field] as? String)?.let { Text(it) }
                        }
                    }
                    review["turning"]?.obj()?.takeIf { "mistakes" !in review || review.flag("fatalTurning") }?.let {
                        SectionTitle("關鍵轉折")
                        Text("「"+it.text("optionText")+"」")
                        Text(it.text("outcome"))
                        Text(it.text("tip"))
                    }
                    SectionTitle("官方依據")
                    review.rows("sources").forEach {
                        TextButton(onClick = { uriHandler.openUri(it.text("url")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(it.text("title")) }
                    }
                }
                item {
                    if (!preferences.formal || preferences.knowledge) TextButton(onClick = {
                        val keyword = when (hazard) {
                            "fire" -> "濃煙"
                            "earthquake" -> "掩護"
                            "flood" -> "積水"
                            "manmade" -> "捷運"
                            else -> "疏散"
                        }
                        question = keyword
                        if (dormRag || settings.model == ChoiceModelKind.OFF) onKnowledge(hazard.orEmpty(), keyword)
                        else knowledgeOpen = !knowledgeOpen
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("在口袋知識庫查看／提問") }
                    if (!dormRag && knowledgeOpen && (!preferences.formal || preferences.knowledge)) {
                    SectionTitle("離線知識庫問答")
                    TextButton(onClick = { onKnowledge(hazard.orEmpty(), question) }) { Text("查看知識庫搜尋結果") }
                    OutlinedTextField(value = question, onValueChange = { question = it.take(160) },
                        label = { Text("我想查找的問題") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                    TextButton(onClick = { model.askKnowledge(question) }, enabled = question.isNotBlank() && !state.answerBusy,
                        modifier = Modifier.heightIn(min = 48.dp)) { Text(if (state.answerBusy) "查詢中" else "查找依據") }
                    state.answer?.let { answer ->
                        Text(answer.text)
                        for (source in answer.sources) TextButton(onClick = { uriHandler.openUri(source.url) },
                            modifier = Modifier.heightIn(min = 48.dp)) { Text(source.agency+"｜"+source.title) }
                    }
                    }
                    val transfer = state.transferQuiz
                    if (transfer != null) {
                        SectionTitle("換個場所再想一次")
                        for (place in transfer.rows("locations")) {
                            FilterChip(selected = place["id"] == locationId,
                                onClick = { locationId = place.text("id"); transferAnswer = "" },
                                label = { Text(place.text("label")) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                        if (locationId.isNotEmpty()) {
                            Text(transfer.text("prompt"))
                            for (option in transfer.rows("choices")) OutlinedButton(enabled = !state.busy && transferAnswer.isEmpty(),
                                onClick = { model.transfer(locationId, option); transferAnswer = option.text("feedback") },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(option.text("text")) }
                            if (transferAnswer.isNotEmpty()) Text(transferAnswer, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                    } else {
                        SectionTitle("帶走一個思考題")
                        Text(review.text("reflection"))
                    }
                    if (preferences.formal && retryAvailable && progress?.get("ending")?.obj()?.get("type") !in setOf("SAFE_RESCUE", "SELF_EVACUATION")) {
                        Text("請從關鍵決定再試一次，練習走到安全結局。")
                    }
                    if (review.flag("canRetry") && retryAvailable) Button(onClick = { knowledgeOpen = false; model.retry() },
                        enabled = !state.busy, modifier = Modifier.testTag("choice_retry").heightIn(min = 48.dp)) {
                        Text("從這個決定重來")
                    }
                    TextButton(onClick = { researchStatus = ""; export.launch("pocketkb-choice.jsonl") }) { Text("匯出本場研究紀錄") }
                    if (researchStatus.isNotBlank()) Text(researchStatus,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    TextButton(onClick = {
                        performanceSession = view?.text("sessionId")
                        performanceStatus = ""
                        exportPerformance.launch("pocketkb-device-performance.json")
                    }, modifier = Modifier.heightIn(min = 48.dp).testTag("choice_perf_export")) {
                        Text("匯出裝置資訊與效能紀錄")
                    }
                    TextButton(onClick = model::exit, enabled = !state.busy) { Text("回到情境清單") }
                }
            }
            decision != null && progress != null -> {
                item {
                    SectionTitle("現在發生什麼")
                    ScenePhoto(scenes?.get("decisions")?.obj()?.get(decision["id"])?.obj()?.get("frame") as? Int, decision.text("prompt"))
                    val exposed = progress.getValue("exposure").obj().values.any { (it as? Int ?: 0) > 0 }
                    val cue = if (state.highContrast || !exposed) Color.Transparent else when (profile) {
                        "fire" -> Color.Gray.copy(alpha = .23f)
                        "flood" -> Color(0xFF517C9C).copy(alpha = .24f)
                        else -> Color.Black.copy(alpha = .08f)
                    }
                    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, cue))).padding(bottom = 8.dp)) {
                        view.getValue("lines").list().forEach { Text(it.toString()) }
                        val cue = if (scenes?.get("research") == true) null else state.transferQuiz?.rows("episodes")?.firstOrNull { it["at"] == decision["id"] }?.get("cue")
                        if (cue is String) Text(cue)
                    }
                    val status = view.getValue("status").list().take(2)
                    if (status.isNotEmpty()) Text("現場狀態｜"+status.joinToString("、"))
                    SectionTitle("我面臨什麼決定")
                    Text(decision.text("prompt"),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("choice_prompt"))
                }
                if (!state.optionsVisible && state.coach == null) item {
                    TextButton(onClick = { model.reveal(view.number("revision")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("我想好了") }
                }
                state.previewOption?.let { id ->
                    item(key="preview") {
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                Text("我打算這麼做", fontWeight=FontWeight.Bold)
                                Text(decision.rows("options").first { it["id"]==id }.text("text"))
                                OutlinedTextField(state.draft,model::editDraft,label={ Text("補充理由（選填）") },
                                    modifier=Modifier.fillMaxWidth().testTag("choice_note"))
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Button(onClick={model.choose(id,view.number("revision"))},enabled=!state.busy,
                                        modifier=Modifier.testTag("choice_confirm")) { Text("確認行動") }
                                    TextButton(onClick={model.previewAction(null)}) { Text("取消，重新選擇") }
                                }
                            }
                        }
                    }
                }
                val coach = state.coach
                if (coach != null) item(key = "coach") {
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("教練回饋")
                            val reply = coach.result
                            when {
                                reply != null -> {
                                    CoachConversation(coach, reply)
                                    if (scenes?.get("research") != true) state.transferQuiz?.rows("episodes")?.firstOrNull { it["at"] == coach.context.decisionId }?.let {
                                        Text(it.text("lesson"))
                                    }
                                    Button(onClick = model::continueCoach, enabled = !state.busy,
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("choice_coach_continue")) {
                                        Text("繼續看結果")
                                    }
                                }
                                coach.reflecting -> {
                                    Text("我選了「" + coach.optionText + "」")
                                    Text("我的理由　" + coach.reason)
                                    Text(if(coach.askInfo["source"]=="model") "本地 Gemma" else "劇本引導")
                                    Text(coach.followQuestion!!)
                                    GuidedInput(coach,true,model)
                                }
                                coach.generating -> {
                                    GenerationWait(if (coach.asking) "本地模型正在讀你的理由…" else "本地模型正在回應…")
                                    OutlinedButton(onClick = model::skipCoachGeneration,
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("choice_skip_ai")) {
                                        Text(if (coach.asking) "改用劇本追問" else "跳過 AI 回應，查看預設回饋")
                                    }
                                }
                                else -> {
                                    Text(coach.optionText)
                                    Text("你為什麼選這個做法？")
                                    GuidedInput(coach,false,model)
                                }
                            }
                        }
                    }
                }
                items(if (state.optionsVisible && coach == null && state.previewOption == null) decision.rows("options") else emptyList(), key = { it.text("id") }) { option ->
                    OutlinedButton(onClick = { model.previewAction(option.text("id")) }, enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("choice_"+option.text("id")),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Box(Modifier.fillMaxWidth()) { Text(option.text("text")) }
                    }
                }
                item {
                    if (coach == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { model.inspect(false) }, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) { Text("先看看四周") }
                        TextButton(onClick = { model.inspect(true) }, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) { Text("問同伴") }
                    }
                    state.observations.distinct().forEach {
                        Text(it, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("choice_inspection"))
                    }
                    TextButton(onClick = { model.setImmersive(preferences.copy(audio = !preferences.audio)) },
                        modifier = Modifier.heightIn(min = 48.dp)) { Text(if (preferences.audio) "靜音" else "開啟環境音") }
                    TextButton(onClick = { exit = true }, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) { Text("停止演練") }
                }
            }
            state.preview != null -> item {
                Text("演練中可能出現受傷的結果，你可以隨時停止。")
                Text("劇情與評分為草稿，待人工審查。")
                (state.preview?.get("contentNotice") as? String)?.let { Text(it) }
                Text(if (model.supportsCoach(state.preview?.get("id") as? String)) "確認行動後，部分選擇會請你說明理由。教練可能再問一句，原本的決定仍會生效。"
                    else "點一個做法就會送出。想先取得線索，可以看看四周或問同伴。")
                OpeningPanel(state.preview!!.text("id"), scenes?.get("opening") as? Int, opening, !preferences.formal)
                Button(onClick = { opening.clear(); model.start() }, enabled = !state.busy, modifier = Modifier.testTag("choice_start").heightIn(min = 48.dp)) { Text("開始演練") }
                TextButton(onClick = { model.preview(null) }, enabled = !state.busy) {
                    Text(if (state.preview?.get("status") == "draft" || state.preview?.get("contentNotice") != null) "跳過此情境" else "回到情境清單")
                }
                if (model.supportsCoach(state.preview?.get("id") as? String)) {
                    if (settings.model != ChoiceModelKind.E2B) TextButton(onClick = { model.cancelReviewQuestion(); controls.selectModel(ChoiceModelKind.E2B) },
                        enabled = !settings.modelBusy, modifier = Modifier.heightIn(min = 48.dp)) { Text("切換至 Gemma 4 E2B") }
                    else E2BControls(settings, controls, editable = false, onDownload = { requestDownload(ChoiceModelKind.E2B) })
                }
            }
            else -> {
                val packs = if (preferences.formal) state.study else state.packs.filterNot { it["status"] in setOf("practice_review", "draft") }
                val extras = if (preferences.formal) emptyList() else state.packs.filter { it["status"] == "practice_review" }
                val drafts = if (showDrafts && !preferences.formal) state.packs.filter { it["status"] == "draft" } else emptyList()
                item(key = "study_mode") {
                    OutlinedButton(onClick = { model.setImmersive(preferences.copy(formal = !preferences.formal)) },
                        enabled = !state.busy && !state.comparing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("toggle_study")) {
                        Text(if (preferences.formal) "切換到原版自主練習" else "切換到新版五場研究劇情")
                    }
                }
                items(packs + extras + drafts, key = { it.text("id") }) { pack ->
                    if (preferences.formal && pack == packs.firstOrNull()) SectionTitle("新版研究劇情・五場（待審查）")
                    if (pack == extras.firstOrNull()) SectionTitle("自主練習")
                    if (pack == drafts.firstOrNull()) SectionTitle("草稿情境")
                    OutlinedButton(onClick = { model.preview(pack) }, enabled = !state.busy && !state.comparing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("choice_pack_"+pack.text("id"))) {
                        val prefix = when (pack["status"]) {
                            "draft" -> "草稿・"
                            "pending_review" -> "待審查・"
                            "practice_review" -> "待專家審查・"
                            else -> ""
                        }
                        Text(prefix + pack.text("title"))
                    }
                }
                item {
                    TextButton(onClick = { seeSettings = !seeSettings }) { Text("演練設定") }
                    if (seeSettings) {
                        TextButton(onClick = onLegacy) { Text("顯示舊版對話劇本") }
                        if (state.packs.any { it["status"] == "draft" }) FilterChip(selected = showDrafts, onClick = { showDrafts = !showDrafts },
                            label = { Text("顯示草稿情境") }, modifier = Modifier.heightIn(min = 48.dp))
                        SectionTitle("離線模型")
                        for (kind in ChoiceModelKind.entries) {
                            FilterChip(selected = settings.model == kind, onClick = { model.cancelReviewQuestion(); controls.selectModel(kind) }, enabled = !settings.modelBusy,
                                label = { Text(kind.label) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                        if (settings.model == ChoiceModelKind.E2B) {
                            E2BControls(settings, controls, onDownload = { requestDownload(ChoiceModelKind.E2B) })
                            SectionTitle("CPU／GPU 效能比較")
                            Text("各暖機一次，再用相同的 3 題教練與 3 題問答測速。請留在此頁，測試會取代上次比較紀錄。")
                            if (state.comparing) {
                                OutlinedButton(onClick = model::stopComparison) { Text("停止比較") }
                            } else {
                                Button(onClick = model::compare, enabled = !settings.modelBusy && settings.e2bDownloaded && !settings.corrupt && !state.busy,
                                    modifier = Modifier.testTag("compare_backends")) { Text("開始同題比較") }
                                if (state.benchResult != null) TextButton(onClick = {
                                    exportComparison.launch("pocketkb-cpu-gpu.json")
                                }) { Text("匯出上次 CPU／GPU 比較紀錄") }
                            }
                            if (state.benchStatus.isNotBlank()) Text(state.benchStatus)
                        }
                        else if (settings.model in gemmaDownloads) TextButton(onClick = { requestDownload(settings.model) }, enabled = !settings.modelBusy) {
                            Text("下載或續傳 ${settings.model.label}")
                        }
                        if (settings.model == ChoiceModelKind.LLAMA) TextButton(onClick = { import.launch(arrayOf("application/octet-stream", "*/*")) },
                            enabled = !settings.modelBusy) { Text("匯入 GGUF") }
                        if (settings.model != ChoiceModelKind.E2B) DownloadStatus(settings)
                        if (settings.model != ChoiceModelKind.E2B && settings.downloadingModel)
                            TextButton(onClick = controls::pauseModelDownload) { Text("暫停下載") }
                        TextButton(onClick = {
                            performanceSession = null
                            performanceStatus = ""
                            exportPerformance.launch("pocketkb-device-performance.json")
                        }, modifier = Modifier.heightIn(min = 48.dp)) { Text("匯出裝置資訊與效能紀錄") }
                        var developer by rememberSaveable { mutableStateOf(false) }
                        TextButton(onClick = { developer = !developer }) { Text("開發者設定") }
                        if (developer) TextButton(onClick = { evaluation = true }, enabled = !settings.modelBusy) { Text("RQ1 評估模式") }
                        ImmersiveSettings(preferences, model::setImmersive)
                    }
                }
            }
        }
    }
}

@Composable
private fun GenerationWait(label: String) {
    val start = remember { android.os.SystemClock.elapsedRealtime() }
    var seconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(start) {
        while (true) {
            delay(1000)
            seconds = (android.os.SystemClock.elapsedRealtime() - start) / 1000
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(18.dp))
        Text("$label 已等待 $seconds 秒")
    }
}

@Composable
private fun CoachConversation(coach: CoachTurn, reply: CoachResult) {
    val colors = MaterialTheme.colorScheme
    val bubble = MaterialTheme.shapes.medium
    Surface(Modifier.fillMaxWidth(), shape = bubble, color = colors.secondaryContainer) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(when (coach.context.choiceClass) {
                "correct" -> "判斷正確"
                "partial" -> "做對了一部分"
                else -> "這個選擇有風險"
            }, fontWeight = FontWeight.SemiBold)
            Text(coach.optionText)
            if (coach.reason.isNotBlank()) Text("你的理由　" + coach.reason)
            coach.reflection?.let {
                Text("教練追問　" + it.text("question"), fontWeight = FontWeight.SemiBold)
                Text("你再想過後　" + it.text("answer"))
                if (it.text("reply") != reply.text) Text(it.text("reply"))

            }
        }
    }
    Surface(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = bubble, color = colors.surfaceVariant) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = MaterialTheme.shapes.small, color = colors.primaryContainer) {
                Text(if (reply.fallback) "系統預設回饋" else "本地模型即時回饋",
                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp), fontWeight = FontWeight.SemiBold)
            }
            if (reply.fallback && reply.validation != "principle") Text(when (reply.validation) {
                "model_unavailable", "model_unsupported", "model_memory" ->
                    "尚未載入本地模型，暫時無法針對你的理由個別回應，以下為本題預設回饋。於開場下載並載入模型後即可獲得即時個別回饋。"
                "interrupted" -> "上次產生回應時中斷，以下是固定教材。"
                "declined" -> "以下是本題的固定教材。"
                "user_skipped" -> "你已跳過本次 AI 回應，以下為預設回饋。"
                "model_error" -> "本地模型生成失敗，以下為預設回饋。"
                "skipped", "not_asked" -> "已略過理由輸入，以下為本題預設回饋。"
                else -> "本地模型已完成生成，回覆未通過安全檢查，改顯示本題預設回饋。"
            })
            reply.generation?.execution?.let { Text(it.label) }
            reply.generation?.latencyMs?.let { Text("本次耗時 $it 毫秒") }
            if (!reply.fallback && reply.text != coach.context.fixed && coach.reflection == null)
                Text(coach.context.fixed)
            Text(reply.text, modifier = Modifier.testTag("choice_coach_reply"))
            reply.saferOptionText?.takeIf(String::isNotBlank)?.let {
                Text("較安全的選擇", fontWeight = FontWeight.SemiBold)
                Text(it)
            }
        }
    }
}

@Composable
internal fun ModelDownloadDialog(label: String, gb: String, network: ModelNetwork, onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit) {
    var consent by rememberSaveable(network) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("下載 $label？") },
        text = {
            when (network) {
                ModelNetwork.WIFI -> Text("模型約 $gb GB。目前使用 Wi-Fi，請預留至少 6 GB 空間並讓 App 保持開啟。中斷後可續傳，驗證完成後才能載入。")
                ModelNetwork.CELLULAR -> Column {
                    Text("⚠️ 目前使用行動網路。模型約 $gb GB，使用行動網路下載可能產生高額流量費。建議改連 Wi-Fi。若確定繼續，請勾選下方同意後下載，中斷後可續傳。",
                        color = MaterialTheme.colorScheme.error)
                    Row(Modifier.toggleable(consent, role = Role.Checkbox) { consent = it },
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(consent, onCheckedChange = null)
                        Text("我了解將消耗約 $gb GB 行動網路流量", modifier = Modifier.padding(start = 8.dp))
                    }
                }
                ModelNetwork.ETHERNET -> Text("模型約 $gb GB。目前使用有線網路。請預留至少 6 GB 空間並讓 App 保持開啟，中斷後可續傳。")
                ModelNetwork.NONE -> Text("目前沒有可用的網際網路連線，請連上 Wi-Fi 或行動網路後再試。",
                    color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            if (network == ModelNetwork.NONE) TextButton(onClick = onDismiss) { Text("關閉") }
            else TextButton(onClick = { onConfirm(network == ModelNetwork.CELLULAR) },
                enabled = network != ModelNetwork.CELLULAR || consent) {
                Text(if (network == ModelNetwork.CELLULAR) "仍用行動網路下載" else "確認下載")
            }
        },
        dismissButton = { if (network != ModelNetwork.NONE) TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
internal fun rememberDownloadRequest(model: ModelControls): (ChoiceModelKind) -> Unit {
    var confirmModel by remember { mutableStateOf<ChoiceModelKind?>(null) }
    var confirmNetwork by remember { mutableStateOf(ModelNetwork.NONE) }
    fun requestDownload(kind: ChoiceModelKind) {
        confirmNetwork = model.modelNetwork()
        confirmModel = kind
    }
    confirmModel?.let { kind ->
        val artifact = gemmaDownloads.getValue(kind)
        val gb = String.format(java.util.Locale.ROOT, "%.2f", artifact.bytes / 1_000_000_000.0)
        ModelDownloadDialog(kind.label, gb, confirmNetwork, onDismiss = { confirmModel = null }) { allowMetered ->
            confirmModel = null
            model.downloadModel(kind, confirmed = true, allowMetered = allowMetered)
        }
    }
    return ::requestDownload
}

@Composable
internal fun E2BControls(state: ModelState, model: ModelControls, editable: Boolean = true, onDownload: () -> Unit) {
    if (editable) {
        Text("運算模式（GPU 不支援時自動改用 CPU）")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (mode in com.pocketkb.android.ai.ComputeMode.entries)
                FilterChip(selected = state.mode == mode, enabled = !state.modelBusy,
                    onClick = { if (state.mode != mode) model.setBackend(mode) }, label = { Text(mode.label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("backend_" + mode.name))
        }
    } else Text("運算模式 · " + state.mode.label)
    Text("Gemma 4 E2B · %.2f GB · 可用空間 %.2f GB".format(
        gemmaDownloads.getValue(ChoiceModelKind.E2B).bytes / 1e9, state.freeBytes / 1e9))
    if (state.partialBytes > 0 && !state.downloadingModel) Text("已保留 ${state.partialBytes / 1_000_000} MB，可續傳")
    if (state.e2bDownloaded && !state.corrupt) TextButton(onClick = model::loadDebriefModel,
        enabled = !state.modelBusy && !state.loading && state.execution == null,
        modifier = Modifier.heightIn(min = 48.dp)) { Text(if (state.execution != null || state.loading) state.summary else "載入已下載的 Gemma 4 E2B") }
    else TextButton(onClick = onDownload, enabled = !state.modelBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("choice_model_download")) { Text(if (state.corrupt) "重新下載並修復 Gemma 4 E2B" else "下載或續傳 Gemma 4 E2B") }
    if (state.downloadingModel) TextButton(onClick = model::pauseModelDownload,
        modifier = Modifier.heightIn(min = 48.dp).testTag("choice_model_pause")) { Text("暫停下載") }
    DownloadStatus(state)
}

@Composable
internal fun DownloadStatus(state: ModelState) {
    state.downloadProgress?.let { value ->
        LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth())
        Text(state.downloadBytesText)
    }
    if (state.modelStatus.isNotBlank()) {
        val status = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("choice_model_status")
        if (state.modelStatusIsError) Surface(
            color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(state.modelStatus, color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = status.padding(12.dp))
        } else Text(state.modelStatus, modifier = status)
    }
}

@Composable
private fun EscapeScore(score: PackObject, firstScore: Int?) {
    var expanded by rememberSaveable(score.number("total"), firstScore) { mutableStateOf(false) }
    SectionTitle("逃生評分")
    Text("${score.number("total")} / 100 · ${score.text("rating")}", modifier = Modifier.testTag("choice_score"))
    firstScore?.let { Text("首次分數 $it → 重來後分數 ${score.number("total")}") }
    TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(if (expanded) "收合計分明細" else "計分明細")
    }
    if (expanded) {
        val decision = score.getValue("decision").obj()
        val result = score.getValue("result").obj()
        Text("決策品質 ${decision.number("points")} / ${decision.number("max")}｜正確 ${decision.number("correct")} 題、不完整 ${decision.number("partial")} 題、錯誤 ${decision.number("wrong")} 題、未作答 ${decision.number("unanswered")} 題。正確給全分、不完整給半分。")
        score["descent"]?.obj()?.let {
            Text("受困應變 ${it["points"]} / ${it.number("max")}。受困後做對的事有被計分，但無法彌補最初的致命選擇。")
        }
        Text("結果 ${result.number("points")} / ${result.number("max")}｜結局基礎 ${result.number("base")} 分、本人傷勢扣 ${result.number("injuryDeduction")} 分、同伴傷勢扣 ${result.number("companionDeduction")} 分。此項最低為 0 分。")
        (score["cap"] as? Int)?.let { Text("總分四捨五入至整數。致命路線總分上限 $it 分。") }
    }
}

@Composable
private fun ImmersiveSettings(value: ChoiceImmersiveSettings, onChange: (ChoiceImmersiveSettings) -> Unit) {
    val toggles = listOf(
        "播放環境音" to (value.audio to value.copy(audio = !value.audio)),
        "觸覺提示" to (value.haptic to value.copy(haptic = !value.haptic)),
        "正式實驗模式" to (value.formal to value.copy(formal = !value.formal)),
        "正式實驗可開啟知識庫" to (value.knowledge to value.copy(knowledge = !value.knowledge)),
        "顯示逃生評分" to (value.showScore to value.copy(showScore = !value.showScore)),
        "非關鍵題詢問理由（可略過）" to (value.asksOptionalReasons to value.toggleOptionalReasons()),
    )
    for ((label, setting) in toggles) FilterChip(selected = setting.first, onClick = { onChange(setting.second) },
        label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
    SectionTitle("作答前緩衝（秒）")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (seconds in listOf(0, 3, 5, 8)) FilterChip(value.buffer == seconds, { onChange(value.copy(buffer = seconds)) },
            { Text(seconds.toString()) }, modifier = Modifier.heightIn(min = 48.dp))
    }
    SectionTitle("正式實驗重來上限")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (count in 1..3) FilterChip(value.retries == count, { onChange(value.copy(retries = count)) },
            { Text(count.toString()) }, modifier = Modifier.heightIn(min = 48.dp))
    }
}

@Composable
private fun SectionTitle(label: String) {
    Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp).semantics { heading() })
}

private val choiceReadingSizes = listOf("標準" to 1f, "大" to 1.18f, "特大" to 1.36f)
private val choiceAccent = Color(0xFFFFE58C)
private val choiceLink = Color(0xFFAEE9FF)
private val choiceHighContrast = darkColorScheme(
    primary = choiceAccent, onPrimary = Color.Black, primaryContainer = choiceAccent, onPrimaryContainer = Color.Black,
    secondary = choiceLink, onSecondary = Color.Black, secondaryContainer = choiceLink, onSecondaryContainer = Color.Black,
    background = Color.Black, onBackground = Color.White, surface = Color.Black, onSurface = Color.White,
    surfaceVariant = Color.Black, onSurfaceVariant = Color.White,
    surfaceContainer = Color.Black, surfaceContainerHigh = Color.Black,
    outline = Color.White, outlineVariant = Color.White, error = Color(0xFFFFB4AB),
)

private fun Typography.readingScale(factor: Float): Typography {
    if (factor == 1f) return this
    fun TextStyle.scaled() = copy(
        fontSize = if (fontSize.type == TextUnitType.Sp) fontSize * factor else fontSize,
        lineHeight = if (lineHeight.type == TextUnitType.Sp) lineHeight * factor else lineHeight,
    )
    return copy(
        displayLarge = displayLarge.scaled(), displayMedium = displayMedium.scaled(), displaySmall = displaySmall.scaled(),
        headlineLarge = headlineLarge.scaled(), headlineMedium = headlineMedium.scaled(), headlineSmall = headlineSmall.scaled(),
        titleLarge = titleLarge.scaled(), titleMedium = titleMedium.scaled(), titleSmall = titleSmall.scaled(),
        bodyLarge = bodyLarge.scaled(), bodyMedium = bodyMedium.scaled(), bodySmall = bodySmall.scaled(),
        labelLarge = labelLarge.scaled(), labelMedium = labelMedium.scaled(), labelSmall = labelSmall.scaled(),
    )
}

@Composable
private fun ChoiceReadingDialog(size: Int, contrast: Boolean, onChange: (Int, Boolean) -> Unit, onClose: () -> Unit) {
    AlertDialog(onDismissRequest = onClose, title = { Text("閱讀設定") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionTitle("文字大小")
                Column(Modifier.selectableGroup()) {
                    for ((index, option) in choiceReadingSizes.withIndex()) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(size == index, role = Role.RadioButton, onClick = { onChange(index, contrast) })
                            .testTag("choice_read_size_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RadioButton(selected = size == index, onClick = null)
                            Text(option.first)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(contrast, role = Role.Switch, onValueChange = { onChange(size, it) })
                    .testTag("choice_read_contrast"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Switch(checked = contrast, onCheckedChange = null)
                    Text("高對比")
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("完成") } })
}


@Composable
private fun StoryPractice(scene: PackObject, inline: Boolean, scenes: PackObject?) {
    val uri = LocalUriHandler.current
    var expanded by rememberSaveable(scene.text("at")) { mutableStateOf(inline) }
    var selected by rememberSaveable(scene.text("at")) { mutableStateOf(-1) }
    OutlinedCard(Modifier.fillMaxWidth().testTag("episode_" + scene.text("at"))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text((if (inline) "換個情況 · " else "") + scene.text("title") + if (expanded) "  收合" else "  展開")
            }
            if (expanded) {
                ScenePhoto(scenes?.get("episodes")?.obj()?.get(scene.text("at")) as? Int, scene.text("title"))
                Text(scene.text("scene"))
                val choices = scene.rows("choices")
                choices.forEachIndexed { index, choice ->
                    OutlinedButton(onClick = { selected = index }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text((if (selected == index) "已選 · " else "") + choice.text("text"))
                    }
                }
                choices.getOrNull(selected)?.let { answer ->
                    Text((if (answer.flag("safe")) "這樣做的效果｜" else "可能的代價｜") + answer.text("effect"),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Text(scene.text("lesson"))
                    scene.rows("sources").forEach { source ->
                        TextButton(onClick = { uri.openUri(source.text("url")) }) { Text(source.text("title")) }
                    }
                }
                Text("可試兩種做法，不影響主線或分數。", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun GuidedInput(coach: CoachTurn, answer: Boolean, model: ChoiceViewModel) {
    val text = if(answer) coach.answerDraft else coach.reason
    val edit: (String) -> Unit = if(answer) model::editAnswer else model::editCoachReason
    Text("點選想法後可以修改，再按送出",style=MaterialTheme.typography.bodySmall)
    coach.suggestions(answer).forEachIndexed { index, suggestion ->
        OutlinedButton(onClick={model.fillSuggestion(answer,index)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)
            .testTag("suggestion_$index")) { Text(suggestion) }
    }
    OutlinedTextField(text,edit,label={ Text(if(answer) "我的回答" else "我的理由") },
        modifier=Modifier.fillMaxWidth().testTag(if(answer) "choice_answer" else "choice_coach_reason"))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(enabled=text.isNotBlank(),onClick={if(answer) model.reflectOn() else model.sendCoachReason()},
            modifier=Modifier.testTag("choice_coach_send")) { Text("送出") }
        TextButton(onClick={edit("")}) { Text("清空") }
        TextButton(onClick={if(answer) model.reflectOn("skipped") else model.sendCoachReason("skipped")},
            modifier=Modifier.testTag("choice_coach_skip")) { Text("略過") }
    }
    Row {
        TextButton(onClick={edit("我不知道")}) { Text("不知道") }
        TextButton(onClick={if(answer) model.reflectOn("declined") else model.sendCoachReason("declined")}) { Text("不想回答") }
    }
}
