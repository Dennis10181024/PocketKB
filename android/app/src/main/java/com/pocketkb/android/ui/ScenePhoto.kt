package com.pocketkb.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import com.pocketkb.android.BuildConfig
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.net.URL
import java.net.HttpURLConnection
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
            Image(it.asImageBitmap(), "情境示意圖，" + description, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().heightIn(max = 188.dp).aspectRatio(2.1f))
            Text(if (custom == null) "AI 情境示意圖" else "你的情境示意圖 · 僅限本次開場", style = MaterialTheme.typography.labelMedium)
        }
    }
}

internal class OpeningPhoto {
    // Kept only in the current Compose screen, never in saved state, Room or exports.
    var invitation by mutableStateOf("")
    var image by mutableStateOf<Bitmap?>(null)
    var pending by mutableStateOf(false)
    var message by mutableStateOf("")
    var job: Job? = null
    @Volatile var connection: HttpURLConnection? = null
    val records = mutableListOf<Map<String, Any?>>()
    var attempt: PhotoAttempt? = null
    fun finish(result: String) {
        attempt?.let { records.add(it.record(result)) }
        attempt = null
    }
    fun clear() {
        finish("cancelled")
        invitation = ""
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

private const val USB_ROOT = "http://127.0.0.1:4173"

internal fun invitedEndpoint(invitation: String): URL? {
    val project = Regex("""PK14\.([1-9][0-9]{4,19})\.[0-9a-f]{32}""")
        .matchEntire(invitation)?.groupValues?.get(1) ?: return null
    return photoEndpoint("https://pocketkb-images-$project.asia-east1.run.app", false)
}

internal fun photoEndpoint(root: String, usb: Boolean): URL {
    if (usb) {
        require(BuildConfig.DEBUG)
        return URL("$USB_ROOT/opening-image")
    }
    val uri = java.net.URI(root)
    require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null &&
        uri.rawPath in listOf("", "/") && uri.rawQuery == null && uri.rawFragment == null)
    return uri.resolve("/opening-image").toURL()
}

private class PhotoError(val status: Int) : Exception()
private fun photoMessage(status: Int) = when (status) {
    403 -> "邀請碼或配對碼不符，請向主辦人確認。"
    413 -> "照片太大，請換一張。"
    424 -> "請管理員檢查 Gemini 金鑰、圖片模型與帳單權限。"
    429 -> "圖片生成次數已用完或服務忙碌，仍可用內建圖開始。"
    503 -> "圖片服務尚未就緒，請改用內建圖或聯絡主辦人。"
    504 -> "生成逾時，請改用內建圖。"
    else -> "沒有取得圖片，請檢查伺服器連線或改用內建圖。"
}

internal fun readPreview(context: Context, uri: Uri) =
    if (android.os.Build.VERSION.SDK_INT >= 28)
        decodePhoto(ImageDecoder.createSource(context.contentResolver, uri), 1024)
    else legacyBitmap({ requireNotNull(context.contentResolver.openInputStream(uri)) }, 1024)

private suspend fun renderOpening(bitmap: Bitmap, url: URL, code: String, id: String,
                                  photo: OpeningPhoto, metrics: PhotoAttempt): Bitmap = withContext(Dispatchers.IO) {
    fun connect(): HttpURLConnection {
        val connection = url.openConnection() as HttpURLConnection
        check(connection is HttpsURLConnection || (BuildConfig.DEBUG && url.toString() == "$USB_ROOT/opening-image"))
        photo.connection = connection
        return connection.apply {
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = 15000
            readTimeout = 25000
            setRequestProperty("X-Play-Code", code)
            setRequestProperty("X-Scenario", id)
        }
    }
    val probe = connect()
    try {
        probe.requestMethod = "HEAD"
        ensureActive()
        metrics.http = probe.responseCode
        if (probe.responseCode != 204) throw PhotoError(probe.responseCode)
    } finally {
        metrics.checked = android.os.SystemClock.elapsedRealtime()
        probe.disconnect()
        if (photo.connection === probe) photo.connection = null
    }
    ensureActive()
    val jpeg = ByteArrayOutputStream().use {
        check(bitmap.compress(Bitmap.CompressFormat.JPEG, 84, it))
        it.toByteArray()
    }
    ensureActive()
    val connection = connect()
    try {
        with(connection) {
            readTimeout = 65000
            requestMethod = "POST"
            doOutput = true
            setFixedLengthStreamingMode(jpeg.size)
            setRequestProperty("Content-Type", "image/jpeg")
            setRequestProperty("X-Photo-Consent", "one-opening")
            ensureActive()
            metrics.sent = android.os.SystemClock.elapsedRealtime()
            metrics.http = 0
            metrics.upload = jpeg.size
            outputStream.use { it.write(jpeg) }
            metrics.http = responseCode
            if (responseCode != 200) throw PhotoError(responseCode)
            check(contentType?.startsWith("image/") == true)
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
            metrics.received = data.size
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
internal fun OpeningPanel(id: String, frame: Int?, photo: OpeningPhoto, formal: Boolean) {
    key(photo) { PhotoContent(id, frame, photo, formal) }
}

@Composable
private fun PhotoContent(id: String, frame: Int?, photo: OpeningPhoto, formal: Boolean) {
    if (photo.image != null) ScenePhoto(frame, "故事開場", photo.image)
    var consent by remember { mutableStateOf(false) }
    if (formal && photo.image == null) {
        Text("選填・個人化開場")
        Text("可直接開始演練，拒絕拍照不影響參與或評分。請拍空景，避開人臉、證件、門牌及研究碼。")
        Text("按下上傳後，PocketKB 會核對研究碼，把重編碼的照片縮圖與情境交給 Google Gemini 生成示意圖。雲端處理依服務商政策，圖片可能失真。紀錄只保留同意版本、來源類型、耗時、大小和結果，不含照片或研究碼。")
        Row {
            Checkbox(consent, modifier = Modifier.testTag("photo_consent"), enabled = !photo.pending, onCheckedChange = { consent = it; if (!it) photo.clear() })
            Text("我同意為這次開場拍照或選圖並上傳處理", Modifier.padding(top = 12.dp))
        }
        if (!consent) {
            ScenePhoto(frame, "故事開場")
            return
        }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember(id) { mutableStateOf<Uri?>(null) }
    var capture by remember(id) { mutableStateOf<Bitmap?>(null) }
    var cloud by remember(id) { mutableStateOf(false) }
    var server by remember(id) { mutableStateOf("") }
    var manual by remember(id) { mutableStateOf(false) }
    var usb by remember(id) { mutableStateOf(false) }
    var code by remember(id) { mutableStateOf("") }
    var open by remember(id) { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) { capture = null; uri = it; open = true; cloud = formal; photo.clear() }
    }
    // A camera preview stays in memory. No storage permission or shared photo file.
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) {
        if (it != null) { uri = null; capture = it; open = true; cloud = formal; photo.clear() }
    }
    DisposableEffect(id) { onDispose { photo.clear() } }
    val preview by key(uri, capture) { produceState<Bitmap?>(capture) {
        val source = uri ?: return@produceState
        value = withContext(Dispatchers.IO) { runCatching { readPreview(context, source) }.getOrNull() }
        if (value == null) photo.message = "無法讀取這張照片，請重新選擇。"
    } }
    if (photo.image == null) {
        if (preview == null) ScenePhoto(frame, "故事開場")
        else if (!formal) LocalOpening(id, requireNotNull(preview))
    }
    if (!photo.pending) {
        Text("請避開人臉與個資。拍照會使用相機縮圖，想要較清楚的畫面可從相簿選圖。")
        OutlinedButton(onClick = {
            try { camera.launch(null) }
            catch (_: android.content.ActivityNotFoundException) { photo.message = "找不到相機，請從相簿選圖。" }
            catch (_: SecurityException) { photo.message = "相機無法使用，請從相簿選圖。" }
        }) { Text(if (formal) "拍攝情境照片" else "拍照預覽開場（離線）") }
        TextButton(onClick = { picker.launch("image/*") }) {
            Text(if (!open) "用自己的照片生成開場（選填）" else "重新選擇照片")
        }
        if (!formal && preview != null && photo.image == null) TextButton(onClick = { cloud = !cloud }) {
            Text(if (cloud) "收起雲端設定" else "另用雲端 AI 生成（需邀請碼）")
        }
    }
    if (open && cloud && !photo.pending && photo.image == null) {
        Text("請避開人臉、門牌和私人資訊。僅使用研究團隊提供的可信網址。")
        preview?.let {
            Image(it.asImageBitmap(), "尚未上傳的照片", modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp))
            Text("上傳前預覽 · 請確認整張照片都不含個資。")
        }
        if (!formal) Row {
            FilterChip(selected = !manual, onClick = { manual = false; usb = false; code = "" },
                label = { Text("雲端邀請碼") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = manual, onClick = { manual = true },
                label = { Text("自訂伺服器") })
        }
        if (manual && BuildConfig.DEBUG) {
            Row {
                Checkbox(usb, onCheckedChange = { usb = it; code = "" })
                Text("USB 本機試玩（已連線自己的電腦）", Modifier.padding(top = 12.dp))
            }
        }
        val endpoint = if (manual) runCatching { photoEndpoint(server, usb) }.getOrNull()
            else invitedEndpoint(photo.invitation)
        if (manual) {
            if (!usb) OutlinedTextField(server, { server = it.trim() }, singleLine = true, label = { Text("試玩伺服器 https://…") })
            OutlinedTextField(code, { code = it.trim() }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), label = { Text("試玩配對碼") })
        } else {
            StudyQr(photo)
            if (!formal) Text("貼上研究團隊私下提供的 PK14 邀請碼。可用行動網路，無須電腦。請勿輸入 API 金鑰。")
            if (!formal) OutlinedTextField(photo.invitation, { photo.invitation = it.trim().take(64) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                isError = photo.invitation.isNotEmpty() && endpoint == null,
                label = { Text("個人邀請碼") })
            if (endpoint != null) Text("圖片服務 · " + endpoint.host, style = MaterialTheme.typography.bodySmall)
            else if (photo.invitation.isNotEmpty()) Text("格式不符，請貼上完整的 PK14 邀請碼。")
            if (photo.invitation.isNotEmpty()) TextButton(onClick = { photo.invitation = "" }) { Text("清除邀請碼") }
        }
        Text("同意後，照片縮圖會經試玩伺服器送至 Google Gemini，生成一張開場圖。照片不寫入演練紀錄，外部處理由服務商政策規範。送達服務後即使用一次額度，生成失敗也可能扣次，取消無法撤回已送出的照片。可直接用內建圖開始。")
        val credential = if (manual) code else photo.invitation
        OutlinedButton(enabled = preview != null && endpoint != null && credential.length >= 12, onClick = {
            val input = preview ?: return@OutlinedButton
            val url = endpoint ?: return@OutlinedButton
            val metrics = PhotoAttempt(capture != null, formal)
            photo.attempt = metrics
            photo.pending = true
            photo.message = "正在生成開場圖…"
            photo.job = scope.launch {
                try {
                    photo.image = renderOpening(input, url, credential, id, photo, metrics)
                    photo.finish("success")
                    photo.invitation = ""
                    capture = null
                    uri = null
                    code = ""
                    photo.message = "已生成，接下來使用內建場景。"
                } catch (cancel: CancellationException) { throw cancel }
                catch (error: PhotoError) { ensureActive(); photo.finish("http_error"); photo.message = photoMessage(error.status) }
                catch (_: Exception) { ensureActive(); photo.finish("failed"); photo.message = "生成未完成，請檢查照片、連線及配對碼。仍可用預設圖開始。" }
                finally { if (isActive) photo.pending = false }
            }
        }) { Text("同意上傳並生成一張") }
    }
    if (photo.pending) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    if (photo.message.isNotEmpty()) Text(photo.message)
    if (open) TextButton(onClick = { photo.clear(); uri = null; capture = null; open = false; cloud = false; code = "" }) {
        Text(if (photo.pending) "停止等待，改用內建圖" else "改用預設圖")
    }
}
