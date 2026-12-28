package com.pocketkb.android.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.*

internal fun studyCode(image: Bitmap): String? = runCatching {
    val pixels = IntArray(image.width * image.height)
    image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
    val source = RGBLuminanceSource(image.width, image.height, pixels)
    QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), mapOf(DecodeHintType.TRY_HARDER to true))
        .text.takeIf { Regex("""PK14\.1056938096983\.[0-9a-f]{32}""").matches(it) }
}.getOrNull()

@Composable
internal fun StudyQr(photo: OpeningPhoto) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun read(load: () -> Bitmap) {
        photo.invitation = ""
        busy = true
        scope.launch {
            val code = withContext(Dispatchers.IO) { runCatching { studyCode(load()) }.getOrNull() }
            photo.invitation = code.orEmpty()
            photo.message = if (code == null) "讀不到研究碼，請靠近 QR Code 正面拍攝，或選取原始圖檔。" else ""
            busy = false
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) {
        if (it != null) read { it }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) read { readPreview(context, it) }
    }
    Text("每人一張研究卡，五場共用一次。QR Code 只在手機上辨識。")
    OutlinedButton(enabled = !busy, onClick = {
        runCatching { camera.launch(null) }.onFailure { photo.message = "無法開啟相機，請選取研究碼圖檔。" }
    }) { Text("拍攝受試者 QR Code") }
    TextButton(enabled = !busy, onClick = { picker.launch("image/*") }) { Text("從相簿讀取研究碼") }
    if (busy) Text("辨識中…")
    if (photo.invitation.isNotEmpty()) Text("已讀取研究碼，送出前將核對額度。")
}

internal class PhotoAttempt(val camera: Boolean, val formal: Boolean) {
    private val start = SystemClock.elapsedRealtime()
    @Volatile var checked: Long? = null
    @Volatile var sent: Long? = null
    @Volatile var upload = 0
    @Volatile var received = 0
    @Volatile var http = 0
    fun record(result: String): Map<String, Any?> {
        val end = SystemClock.elapsedRealtime()
        return mapOf("eventType" to "opening_photo", "status" to result, "formal" to formal,
            "consentVersion" to "one-opening-v1", "source" to if (camera) "camera" else "gallery",
            "preflightMs" to checked?.minus(start), "requestMs" to sent?.let { end - it },
            "totalMs" to end - start, "jpegBytes" to upload, "receivedBytes" to received, "httpStatus" to http)
    }
}
