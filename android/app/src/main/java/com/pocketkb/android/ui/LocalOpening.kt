package com.pocketkb.android.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlin.random.Random

// Render cues over the preview only. Neither the source nor the upload is modified.
internal enum class Cue(val label: String) {
    SMOKE("火警與濃煙"), QUAKE("震動與揚塵"), WATER("水位上升"), OUTAGE("風雨停電"),
    ALERT("車廂警示燈"), SLIDE("山坡落石"), COMBINED("震後煙塵")
}

internal fun openingCue(id: String) = when (id) {
    "drill_fire_dorm" -> Cue.SMOKE
    "earthquake_school", "earthquake_home_trapped_draft" -> Cue.QUAKE
    "earthquake_fire_draft" -> Cue.COMBINED
    "flood_low_home_draft", "barrier_lake_downstream_draft" -> Cue.WATER
    "typhoon_outage_draft" -> Cue.OUTAGE
    "metro_attack_draft" -> Cue.ALERT
    "landslide_mountain_road_draft" -> Cue.SLIDE
    else -> null
}

@Composable
internal fun LocalOpening(id: String, source: Bitmap) {
    val cue = openingCue(id)
    val title = cue?.label ?: "照片"
    Image(source.asImageBitmap(), "離線開場預覽，$title", contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)
            .aspectRatio(source.width.toFloat() / source.height).drawWithCache {
                val w = size.width
                val h = size.height
                val random = Random(13)
                val clear = Color.Transparent
                val points = List(100) { Offset(random.nextFloat()*w, random.nextFloat()*h) }
                val haze = points.take(14).map {
                    Brush.radialGradient(listOf(Color(0x88504D49), clear), Offset(it.x, it.y*.31f), w*.38f)
                }
                onDrawWithContent {
                    drawContent()
                    when (cue) {
                        Cue.WATER -> {
                            drawRect(Brush.verticalGradient(0f to clear, .61f to clear,
                                .62f to Color(0xA88AA6AF), 1f to Color(0xED213943)))
                            points.take(38).forEach {
                                val p = Offset(it.x, h*.62f + it.y*.38f)
                                drawLine(Color(0x779FE2EC), p, p + Offset(w*.06f, 0f), 1.dp.toPx())
                            }
                        }
                        Cue.ALERT -> drawRect(Brush.horizontalGradient(listOf(Color(0xBDDD2D12), clear, Color(0x99085BAD))))
                        Cue.OUTAGE -> {
                            drawRect(Color(0xA20A152B))
                            points.forEach { drawLine(Color(0x707FC7F2), it, it + Offset(-w*.02f, h*.08f), 1.dp.toPx()) }
                        }
                        Cue.SMOKE, Cue.COMBINED -> {
                            drawRect(Brush.radialGradient(listOf(Color(0xD9FF8122), clear), Offset(w, h*.4f), w*.56f))
                            haze.forEach { drawRect(it) }
                        }
                        Cue.QUAKE, Cue.SLIDE -> {
                            drawRect(Brush.verticalGradient(listOf(Color(0x997E725C), clear)))
                            points.forEachIndexed { i, p ->
                                drawCircle(Color(0xB35F5143), (1+i%5).dp.toPx() * (if (cue == Cue.SLIDE) 2 else 1), p)
                                drawLine(Color(0x88E7DDC3), p, p+Offset(-w*.03f, -h*.04f), 1.dp.toPx())
                            }
                        }
                        null -> Unit
                    }
                }
            })
    Text("本機特效示意 · $title · 未上傳，非 AI 生成，僅供本次開場")
}
