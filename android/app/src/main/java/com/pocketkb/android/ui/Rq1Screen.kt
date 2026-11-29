package com.pocketkb.android.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pocketkb.android.ai.Rq1ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun Rq1Route(onClose: () -> Unit, modifier: Modifier = Modifier, model: Rq1ViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var exportStatus by remember { mutableStateOf("") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val file = state.exportFile
        if (uri != null && file != null) scope.launch {
            exportStatus = try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri)).use { destination ->
                        file.inputStream().use { it.copyTo(destination) }
                    }
                }
                "CSV 已匯出。批次資訊保存在手機 rq1 資料夾的同名 JSON。"
            } catch (_: Exception) { "匯出失敗，原始紀錄仍保存在手機。請再試一次。" }
        }
    }
    BackHandler(state.running) { model.cancel() }
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) model.cancel()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            model.cancel()
        }
    }
    Surface(modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text("RQ1 Evaluation", style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() })
                Text("開發者研究工具", style = MaterialTheme.typography.labelLarge)
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("50 題知識庫問答", style = MaterialTheme.typography.titleMedium)
                        Text("先在模型設定完成 Gemma 4 E2B 下載，再切到飛航模式執行。測試會暖機一次，逐題保存原始回答、檢索片段與效能資料。")
                        Text("請保持前景操作。離開 App 會停止批次並保留已完成紀錄。")
                    }
                }
            }
            item {
                Text(state.status)
                if (state.running) LinearProgressIndicator(
                    progress = { state.completed / 50f },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            item {
                if (state.running) {
                    OutlinedButton(onClick = model::cancel, modifier = Modifier.fillMaxWidth()) {
                        Text("停止並保留紀錄")
                    }
                } else {
                    Button(onClick = model::start, modifier = Modifier.fillMaxWidth()) { Text("執行本機 50 題") }
                }
            }
            item {
                OutlinedButton(onClick = { export.launch(state.exportFile!!.name) },
                    enabled = !state.running && state.exportFile != null, modifier = Modifier.fillMaxWidth()) {
                    Text("匯出最近批次 CSV")
                }
                if (exportStatus.isNotEmpty()) Text(exportStatus)
                TextButton(onClick = onClose, enabled = !state.running) { Text("回到開發者設定") }
            }
            item {
                Text("資料解讀", style = MaterialTheme.typography.titleMedium)
                Text("CSV 來自實際本機推論。缺少的原生 token 或時間數值會留白。完整比較與 ROUGE-L、BLEU 由 scripts/rq1-eval 工具執行，仍需桌面未量化參考模型與人工核對主張。")
            }
        }
    }
}
