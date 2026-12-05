package com.pocketkb.android.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.pocketkb.android.core.OfflineKnowledge
import com.pocketkb.android.core.OfflinePurpose
import com.pocketkb.android.core.OfflineReading
import java.io.IOException

private const val PACK_SHA256 = "ab91aaa0691716648167c66cb488a2c3bf1b89b1e2a8f7a6a769041a855f9eb5"

@Composable
internal fun EmergencyOfflineEntry(guides: @Composable (entry: (@Composable () -> Unit)?) -> Unit) {
    var showOfflineKnowledge by rememberSaveable { mutableStateOf(false) }
    val guidesState = rememberSaveableStateHolder()
    if (showOfflineKnowledge) {
        DisasterOfflineKnowledge(onBack = { showOfflineKnowledge = false })
    } else {
        guidesState.SaveableStateProvider("emergency-guides") {
            guides {
                TextButton(onClick = { showOfflineKnowledge = true }) {
                    Text("災時／災後離線查閱（合成測試）")
                }
            }
        }
    }
}

@Composable
private fun DisasterOfflineKnowledge(onBack: () -> Unit) {
    val assets = LocalContext.current.assets
    val keyboard = LocalSoftwareKeyboardController.current
    val catalog = remember(assets) {
        readKnowledgeAsset(assets, "pack.json")?.let { OfflineKnowledge.load(it, PACK_SHA256) }
    }
    var region by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val session = remember(catalog, submitted, region, query.text) {
        catalog?.takeIf { submitted && region.isNotBlank() }?.session(OfflinePurpose.DISASTER)
    }
    val cards = remember(session) { session?.lookup(query.text, region = region).orEmpty() }
    var reading by remember(session) { mutableStateOf<OfflineReading?>(null) }
    var assetUnavailable by remember(session) { mutableStateOf(false) }
    val resultPosition = rememberLazyListState()

    fun back() {
        if (reading != null) reading = null else onBack()
    }
    val canSubmit = region.isNotBlank() && query.composition == null
    fun submit() {
        if (canSubmit) {
            submitted = true
            assetUnavailable = false
            keyboard?.hide()
        }
    }
    BackHandler(onBack = ::back)

    reading?.let {
        OfflineSourceReader(it, ::back)
        return
    }
    LazyColumn(
        state = resultPosition,
        modifier = Modifier.testTag("disaster-offline-lookup"),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("返回應急") }
            Text("災時／災後離線查閱", style = MaterialTheme.typography.headlineSmall)
            Text("此頁僅供工程測試，所有地點均為虛構。")
        }
        if (catalog == null) {
            item { Text("本機知識包無法讀取。") }
        } else {
            item {
                OutlinedTextField(
                    value = region,
                    onValueChange = {
                        if (region != it) submitted = false
                        region = it
                    },
                    label = { Text("地區（縣市及行政區）") },
                    placeholder = { Text("例如：臺中市西區") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        if (query.text != it.text) submitted = false
                        query = it
                    },
                    label = { Text("關鍵字（選填）") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
                Button(onClick = ::submit, enabled = canSubmit) { Text("搜尋") }
            }
            if (session != null && cards.isEmpty()) item { Text("沒有找到適用的離線來源。") }
            if (assetUnavailable) item { Text("此來源的本機閱讀資料無法使用。") }
            items(cards, key = { it.citation.chunkId }) { card ->
                Column {
                    TextButton(onClick = {
                        reading = session?.open(card.citation) { readKnowledgeAsset(assets, it) }
                        assetUnavailable = reading == null
                    }) { Text(card.title) }
                    Text("${card.publisher}｜${card.sourceTitle}｜${card.citation.sourceVersion}")
                    Text("適用地區 ${card.regions.joinToString("、") { if (it == "*") "不限地區" else it }}")
                }
            }
        }
    }
}

@Composable
private fun OfflineSourceReader(reading: OfflineReading, onBack: () -> Unit) {
    val figure = remember(reading) {
        reading.figure?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    LazyColumn(
        modifier = Modifier.testTag("offline-knowledge-reader"),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("返回搜尋結果") }
            Text(reading.card.title, style = MaterialTheme.typography.headlineSmall)
            val citation = reading.card.citation
            Text("${reading.card.sourceTitle}｜${citation.locator}｜${citation.sourceVersion}")
        }
        if (reading.figure != null && figure == null) {
            item { Text("此來源的本機閱讀資料無法使用。") }
        } else {
            item { Text(reading.body) }
            items(reading.conditions) { Text(it) }
            if (figure != null) item { Image(figure, contentDescription = reading.figureDescription) }
        }
    }
}

private fun readKnowledgeAsset(assets: AssetManager, name: String): ByteArray? = try {
    assets.open("offline-knowledge/$name").use { it.readBytes() }
} catch (_: IOException) {
    null
}
