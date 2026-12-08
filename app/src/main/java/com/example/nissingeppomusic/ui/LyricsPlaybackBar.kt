package com.example.nissingeppomusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucidePause
import com.example.nissingeppomusic.ui.components.LucidePlay
import com.example.nissingeppomusic.ui.components.LucideSkipBack
import com.example.nissingeppomusic.ui.components.LucideSkipForward
import com.example.nissingeppomusic.ui.components.pressScale

private fun formatBarMs(ms: Long): String {
    val totalSec = (ms / 1000L).toInt()
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

/**
 * 歌詞ページ用の控えめな再生コントロール（M468）:
 * 前へ／再生・一時停止／次へ＋細いシークバー＋時刻。ローカル再生専用（呼び出し側で出し分ける）
 */
@Composable
fun LyricsPlaybackBar(
    player: MusicPlayerManager,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isPlaying = player.isPlaying
    val durationMs = player.duration
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val liveFraction = if (durationMs > 0L) {
        (player.currentPosition.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val fraction = dragFraction ?: liveFraction
    val shownMs = (fraction * durationMs.toFloat()).toLong()
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(34.dp).pressScale()
                .clickable { player.playAtQueuePosition(player.playOrderCurrentPos - 1) },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(icon = LucideSkipBack, size = 17.dp, color = Color.White.copy(alpha = 0.85f))
        }
        Box(
            modifier = Modifier.size(38.dp).pressScale()
                .clickable { player.togglePlayPause() },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(icon = if (isPlaying) LucidePause else LucidePlay, size = 20.dp, color = Color.White)
        }
        Box(
            modifier = Modifier.size(34.dp).pressScale()
                .clickable { player.playAtQueuePosition(player.playOrderCurrentPos + 1) },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(icon = LucideSkipForward, size = 17.dp, color = Color.White.copy(alpha = 0.85f))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(20.dp)
                .pointerInput(durationMs) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (durationMs > 0L) {
                            dragFraction = (down.position.x / size.width).coerceIn(0f, 1f)
                        }
                        var released = false
                        while (!released) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull()
                            if (change == null) {
                                released = true
                            } else {
                                if (durationMs > 0L) {
                                    dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                }
                                if (!change.pressed) released = true
                            }
                        }
                        val target = dragFraction
                        if (target != null && durationMs > 0L) {
                            player.seekTo((target * durationMs.toFloat()).toLong())
                        }
                        dragFraction = null
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f))
            )
            Box(
                modifier = Modifier.fillMaxWidth(fraction).height(3.dp).clip(CircleShape)
                    .background(accentColor)
            )
            Box(
                modifier = Modifier.fillMaxWidth(fraction),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color.White))
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = formatBarMs(shownMs) + " / " + formatBarMs(durationMs),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 10.5.sp
        )
    }
}
