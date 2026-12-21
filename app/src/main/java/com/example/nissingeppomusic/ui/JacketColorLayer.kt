package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ジャケット色検索（M605）: ジャケットの平均色で曲を色分けし、
 * 色チップのタップでその色の曲一覧、曲タップで再生。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JacketColorLayer(
    tracks: List<AppInfo>,
    onPlaySong: (String, List<AppInfo>) -> Unit
) {
    var colorSongs by remember { mutableStateOf<Map<String, List<AppInfo>>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var selectedColor by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tracks) {
        loading = true
        colorSongs = withContext(Dispatchers.Default) {
            val map = mutableMapOf<String, MutableList<AppInfo>>()
            for (t in tracks) {
                val bmp = t.albumArt ?: continue
                val name = jacketColorName(bmp) ?: continue
                map.getOrPut(name) { mutableListOf() }.add(t)
            }
            map.entries.sortedByDescending { it.value.size }.associate { it.key to it.value }
        }
        loading = false
    }

    val chipColors = mapOf(
        "赤" to Color(0xFFFF6B6B), "青" to Color(0xFF5B8DEF), "緑" to Color(0xFF51CF66),
        "黄" to Color(0xFFFFD43B), "紫" to Color(0xFFB197FC), "ピンク" to Color(0xFFFF8FAB),
        "オレンジ" to Color(0xFFFFA94D), "水色" to Color(0xFF66D9E8),
        "白" to Color(0xFFF1F3F5), "黒" to Color(0xFF495057), "茶" to Color(0xFFB08968)
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)) // M645: ぼかしポップアップ風に画面いっぱい
            .padding(start = 16.dp, end = 16.dp, top = 80.dp, bottom = 40.dp)
    ) {
        when {
            loading -> Text("ジャケットを読み込み中…", color = Color.White, fontSize = 14.sp)
            colorSongs.isEmpty() -> Text("ジャケットのある曲がまだないよ", color = Color.White, fontSize = 14.sp)
            selectedColor != null -> {
                val songs = colorSongs[selectedColor] ?: emptyList()
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "「$selectedColor」の曲（${songs.size}）　← 戻る",
                        color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { selectedColor = null }.padding(vertical = 4.dp)
                    )
                    for (song in songs) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                .clickable { onPlaySong(song.packageName, songs) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column {
                                Text(song.label, color = Color.White, fontSize = 15.sp)
                                Text(song.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            else -> {
                val maxCount = colorSongs.values.maxOfOrNull { it.size } ?: 1
                FlowRow(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for ((name, songs) in colorSongs) {
                        val frac = songs.size.toFloat() / maxCount
                        val color = chipColors[name] ?: Color.White
                        val shape = RoundedCornerShape(999.dp)
                        Box(
                            modifier = Modifier
                                .background(color.copy(alpha = 0.25f), shape)
                                .border(1.dp, color.copy(alpha = 0.9f), shape)
                                .clickable { selectedColor = name }
                                .padding(horizontal = (12 + frac * 8).dp, vertical = (6 + frac * 5).dp)
                        ) {
                            Text(
                                text = "$name ${songs.size}",
                                color = Color.White,
                                fontSize = (13 + frac * 9).sp,
                                fontWeight = if (frac > 0.5f) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

/** ジャケットの平均色から色名を決める */
private fun jacketColorName(bmp: Bitmap): String? {
    val small = try { Bitmap.createScaledBitmap(bmp, 16, 16, true) } catch (e: Exception) { return null }
    var r = 0L; var g = 0L; var b = 0L; var n = 0
    for (y in 0 until 16) for (x in 0 until 16) {
        val p = small.getPixel(x, y)
        r += android.graphics.Color.red(p)
        g += android.graphics.Color.green(p)
        b += android.graphics.Color.blue(p)
        n++
    }
    if (n == 0) return null
    val rf = r.toFloat() / n / 255f
    val gf = g.toFloat() / n / 255f
    val bf = b.toFloat() / n / 255f
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV((rf * 255).toInt(), (gf * 255).toInt(), (bf * 255).toInt(), hsv)
    val hue = hsv[0]; val sat = hsv[1]; val value = hsv[2]
    return when {
        value < 0.18f -> "黒"
        sat < 0.15f && value > 0.8f -> "白"
        sat < 0.12f -> if (value > 0.5f) "白" else "黒"
        hue < 12f || hue >= 345f -> if (sat < 0.45f && value > 0.75f) "ピンク" else "赤"
        hue < 38f -> if (value < 0.45f) "茶" else "オレンジ"
        hue < 68f -> "黄"
        hue < 165f -> "緑"
        hue < 195f -> "水色"
        hue < 255f -> "青"
        hue < 300f -> "紫"
        else -> "ピンク"
    }
}
