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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.pocketkb.android.core.OfflineKnowledge
import com.pocketkb.android.core.OfflinePurpose
import com.pocketkb.android.core.OfflineReading
import java.io.IOException

private const val PACK_SHA256 = "ab91aaa0691716648167c66cb488a2c3bf1b89b1e2a8f7a6a769041a855f9eb5"
private const val WEST_DISTRICT = "臺中市西區"

@Composable
internal fun OfflineKnowledgePreview(onBack: () -> Unit) {
    val assets = LocalContext.current.assets
    val keyboard = LocalSoftwareKeyboardController.current
    val catalog = remember(assets) {
        readKnowledgeAsset(assets, "pack.json")?.let { OfflineKnowledge.load(it, PACK_SHA256) }
    }
    var disasterMode by rememberSaveable { mutableStateOf(false) }
    val session = remember(catalog, disasterMode) {
        catalog?.session(if (disasterMode) OfflinePurpose.DISASTER else OfflinePurpose.LOOKUP)
    }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var submitted by rememberSaveable { mutableStateOf("") }
    var reading by remember { mutableStateOf<OfflineReading?>(null) }
    var assetUnavailable by remember { mutableStateOf(false) }
    val results = remember(session, submitted, disasterMode) {
        session?.lookup(submitted, region = WEST_DISTRICT.takeIf { disasterMode }).orEmpty()
    }
    val resultPosition = rememberLazyListState()
    fun back() {
        if (reading != null) reading = null else onBack()
    }
    fun submit() {
        if (query.composition == null) {
            assetUnavailable = false
            submitted = query.text
            keyboard?.hide()
        }
    }
    BackHandler(onBack = ::back)

    val opened = reading
    if (opened != null) {
        OfflineKnowledgeReader(opened, ::back)
        return
    }
    LazyColumn(
        state = resultPosition,
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("返回防災資料") }
            Text("離線來源查閱（合成測試）", style = MaterialTheme.typography.headlineSmall)
        }
        if (session == null) {
            item { Text("本機知識包無法讀取。") }
        } else {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("搜尋離線來源") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
                Button(onClick = ::submit, enabled = query.composition == null) { Text("搜尋") }
                FilterChip(
                    selected = disasterMode,
                    onClick = {
                        query = TextFieldValue()
                        submitted = ""
                        assetUnavailable = false
                        disasterMode = !disasterMode
                        keyboard?.hide()
                    },
                    label = { Text("災時查閱（西區合成）") },
                )
            }
            if (results.isEmpty()) item { Text("沒有找到適用的離線來源。") }
            if (assetUnavailable) item { Text("此來源的本機閱讀資料無法使用。") }
            items(results, key = { it.citation.chunkId }) { card ->
                Column {
                    TextButton(onClick = {
                        reading = session.open(card.citation) { readKnowledgeAsset(assets, it) }
                        assetUnavailable = reading == null
                    }) { Text(card.title) }
                    Text(listOf(card.publisher, card.sourceTitle, card.citation.sourceVersion).joinToString("｜"))
                }
            }
        }
    }
}

@Composable
private fun OfflineKnowledgeReader(reading: OfflineReading, onBack: () -> Unit) {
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
            Text(listOf(reading.card.sourceTitle, citation.locator, citation.sourceVersion).joinToString("｜"))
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
