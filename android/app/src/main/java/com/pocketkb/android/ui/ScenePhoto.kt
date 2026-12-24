package com.pocketkb.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.math.roundToInt

@Composable
internal fun ScenePhoto(frame: Int?, description: String, custom: Bitmap? = null) {
    val context = LocalContext.current
    if (frame == null) return
    key(frame, custom) {
        val bitmap by produceState<Bitmap?>(custom) {
            if (custom == null) value = withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open("frames/" + frame / 16 + ".png").use {
                        val sheet = requireNotNull(BitmapFactory.decodeStream(it))
                        val w = sheet.width / 4
                        val h = sheet.height / 4
                        Bitmap.createBitmap(sheet, frame % 4 * w + w/16, frame % 16 / 4 * h + h/12,
                            w - w/8, h - h/6).also { sheet.recycle() }
                    }
                }.getOrNull()
            }
        }
        bitmap?.let {
            Image(it.asImageBitmap(), "AI 情境示意圖，" + description, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().heightIn(max = 188.dp).aspectRatio(2.1f))
            Text(if (custom == null) "AI 情境示意圖" else "你的情境示意圖 · 僅限本次開場", style = MaterialTheme.typography.labelMedium)
        }
    }
}

internal class OpeningPhoto {
    var image by mutableStateOf<Bitmap?>(null)
    var pending by mutableStateOf(false)
    var message by mutableStateOf("")
    var job: Job? = null
    @Volatile var connection: HttpsURLConnection? = null
    fun clear() {
        job?.cancel()
        job = null
        val old = connection
        if (old != null) java.util.concurrent.Executors.newSingleThreadExecutor().apply {
            execute { old.disconnect() }
            shutdown()
        }
        connection = null
        image = null
        pending = false
        message = ""
    }
}

private fun legacyBitmap(open: () -> java.io.InputStream, max: Int): Bitmap {
    val opt = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, opt) }
    require(opt.outWidth > 0 && opt.outHeight > 0)
    while (maxOf(opt.outWidth, opt.outHeight) / opt.inSampleSize.coerceAtLeast(1) > max) {
        opt.inSampleSize = opt.inSampleSize.coerceAtLeast(1) * 2
    }
    opt.inJustDecodeBounds = false
    return open().use { requireNotNull(BitmapFactory.decodeStream(it, null, opt)) }
}

@androidx.annotation.RequiresApi(28)
private fun decodePhoto(source: ImageDecoder.Source, max: Int) =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val size = info.size
        val scale = minOf(1.0, max.toDouble() / maxOf(size.width, size.height))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetSize((size.width * scale).roundToInt().coerceAtLeast(1),
            (size.height * scale).roundToInt().coerceAtLeast(1))
    }

private suspend fun renderOpening(context: Context, uri: Uri, url: URL, code: String, id: String,
                                  photo: OpeningPhoto): Bitmap = withContext(Dispatchers.IO) {
    require(url.protocol == "https" && url.host.isNotBlank() && url.userInfo == null)
    val bitmap = if (android.os.Build.VERSION.SDK_INT >= 28)
        decodePhoto(ImageDecoder.createSource(context.contentResolver, uri), 1024)
    else legacyBitmap({ requireNotNull(context.contentResolver.openInputStream(uri)) }, 1024)
    val jpeg = ByteArrayOutputStream().use {
        check(bitmap.compress(Bitmap.CompressFormat.JPEG, 84, it))
        it.toByteArray()
    }
    bitmap.recycle()
    ensureActive()
    val connection = url.openConnection() as HttpsURLConnection
    photo.connection = connection
    try {
        with(connection) {
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = 10000
            readTimeout = 65000
            requestMethod = "POST"
            doOutput = true
            setFixedLengthStreamingMode(jpeg.size)
            setRequestProperty("Content-Type", "image/jpeg")
            setRequestProperty("X-Photo-Consent", "one-opening")
            setRequestProperty("X-Play-Code", code)
            setRequestProperty("X-Scenario", id)
            ensureActive()
            outputStream.use { it.write(jpeg) }
            check(responseCode == 200 && contentType?.startsWith("image/") == true)
            val data = inputStream.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16384)
                while (true) {
                    ensureActive()
                    val n = stream.read(buf)
                    if (n < 0) break
                    check(out.size() + n <= 8500000)
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
            if (android.os.Build.VERSION.SDK_INT >= 28)
                decodePhoto(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(data)), 1280)
            else legacyBitmap({ data.inputStream() }, 1280)
        }
    } finally {
        connection.disconnect()
        if (photo.connection === connection) photo.connection = null
    }
}

@Composable
internal fun OpeningPanel(id: String, frame: Int?, photo: OpeningPhoto, enabled: Boolean) {
    ScenePhoto(frame, "故事開場", if (enabled) photo.image else null)
    if (!enabled) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember(id) { mutableStateOf<Uri?>(null) }
    var server by remember(id) { mutableStateOf("") }
    var code by remember(id) { mutableStateOf("") }
    var open by remember(id) { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) { uri = it; open = true; photo.clear() }
    }
    DisposableEffect(id) { onDispose { photo.clear() } }
    if (!photo.pending) TextButton(onClick = { picker.launch("image/*") }) {
        Text(if (uri == null) "用自己的照片生成開場（選填）" else "重新選擇照片")
    }
    if (open && !photo.pending && photo.image == null) {
        Text("請避開人臉、門牌和私人資訊。僅使用研究團隊提供的可信網址。")
        OutlinedTextField(server, { server = it.trim() }, singleLine = true, label = { Text("試玩伺服器 https://…") })
        OutlinedTextField(code, { code = it.trim() }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), label = { Text("試玩配對碼") })
        Text("按下同意後，縮圖會經上述伺服器送到 Google Gemini 生成一張情境圖。照片不寫入演練紀錄，外部處理由服務商政策規範。可直接開始使用預設圖。")
        OutlinedButton(enabled = server.startsWith("https://") && code.length >= 12, onClick = {
            val input = uri ?: return@OutlinedButton
            photo.pending = true
            photo.message = "正在生成開場圖…"
            photo.job = scope.launch {
                try {
                    photo.image = renderOpening(context, input, URL(server.trimEnd('/') + "/opening-image"), code, id, photo)
                    photo.message = "已生成，接下來使用內建場景。"
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { ensureActive(); photo.message = "生成未完成，請檢查照片、連線及配對碼。仍可用預設圖開始。" }
                finally { if (isActive) photo.pending = false }
            }
        }) { Text("同意上傳並生成一張") }
    }
    if (photo.message.isNotEmpty()) Text(photo.message)
    if (open) TextButton(onClick = { photo.clear(); uri = null; open = false; code = "" }) { Text("改用預設圖") }
}
