package com.example.nissingeppomusic.service

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** オーバーレイ円盤の表示状態（サービスが書き、円盤の Compose が読む） */
object OverlayDiscState {
    val art = mutableStateOf<Bitmap?>(null)
    val playing = mutableStateOf(false)
    // 窓は画面の見える範囲だけにし、円盤は窓の中でこの分だけずらして描く（負の窓座標が使えない端末向け）
    val discSizePx = mutableStateOf(0)
    val shiftXPx = mutableStateOf(0)
    val shiftYPx = mutableStateOf(0)
}

/**
 * ランチャーのホーム画面に重ねて出す円盤。
 * タップ=再生/停止、ダブルタップ=アプリを開く、上下スワイプ=次/前の曲、長押し=ラックを開く合図。
 * ジェスチャを受ける外側の Box は動かさず、絵だけをドラッグでずらす（座標の食い違いで震えるのを防ぐ）。
 */
@Composable
fun OverlayDiscView(
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onDoubleTapAction: () -> Unit,
    onRackRequest: () -> Unit,
) {
    val art by OverlayDiscState.art
    val playing by OverlayDiscState.playing
    val discSizePx by OverlayDiscState.discSizePx
    val shiftX by OverlayDiscState.shiftXPx
    val shiftY by OverlayDiscState.shiftYPx
    val density = LocalDensity.current
    val discSizeDp = if (discSizePx > 0) with(density) { discSizePx.toDp() } else 0.dp
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        if (playing) {
            while (true) {
                rotation.animateTo(
                    rotation.value + 360f,
                    animationSpec = tween(durationMillis = 5450, easing = LinearEasing)
                )
            }
        }
    }
    val dragState = remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var tapCount = 0
                    var lastTapUpMs = 0L
                    var pressInProgress = false
                    var singleTapJob: Job? = null
                    while (true) {
                        val downChange = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.changedToDown() } ?: continue
                        pressInProgress = true
                        val downPos = downChange.position
                        var dragY = 0f
                        var moved = false
                        var longFired = false
                        val longJob = scope.launch {
                            delay(500)
                            if (pressInProgress && !moved && !longFired) {
                                longFired = true
                                onRackRequest()
                            }
                        }
                        var released = false
                        while (!released) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull() ?: continue
                            if (ch.pressed) {
                                dragY = ch.position.y - downPos.y
                                if (abs(dragY) > 8f) {
                                    moved = true
                                    dragState.floatValue = dragY
                                }
                            } else if (ch.changedToUp()) {
                                released = true
                            }
                        }
                        pressInProgress = false
                        longJob.cancel()
                        val upMs = SystemClock.elapsedRealtime()
                        val swipeThreshold = size.height * 0.30f
                        when {
                            longFired -> {
                                tapCount = 0
                                singleTapJob?.cancel()
                                scope.launch {
                                    animate(dragState.floatValue, 0f, animationSpec = tween(durationMillis = 160)) { v, _ -> dragState.floatValue = v }
                                }
                            }
                            abs(dragY) > swipeThreshold -> {
                                if (dragY < 0f) onNext() else onPrev()
                                tapCount = 0
                                singleTapJob?.cancel()
                                scope.launch {
                                    animate(dragState.floatValue, 0f, animationSpec = tween(durationMillis = 180)) { v, _ -> dragState.floatValue = v }
                                }
                            }
                            else -> {
                                dragState.floatValue = 0f
                                if (tapCount == 1 && upMs - lastTapUpMs < 320L) {
                                    singleTapJob?.cancel()
                                    tapCount = 0
                                    onDoubleTapAction()
                                } else {
                                    tapCount = 1
                                    lastTapUpMs = upMs
                                    singleTapJob?.cancel()
                                    singleTapJob = scope.launch {
                                        delay(320)
                                        if (tapCount == 1 && !pressInProgress) {
                                            tapCount = 0
                                            onPlayPause()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(shiftX, shiftY) }
                .then(if (discSizeDp > 0.dp) Modifier.requiredSize(discSizeDp) else Modifier.fillMaxSize())
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dragState.floatValue.roundToInt()) }
                .clip(CircleShape)
                .background(Color(0xFF101319))
        ) {
            val bmp = art
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = rotation.value }
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize(0.16f)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            )
        }
        }
    }
}
