package com.example.nissingeppomusic.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.awaitPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.nissingeppomusic.ui.components.BottomPageDial
import com.example.nissingeppomusic.ui.components.PeekPageDial
import kotlinx.coroutines.delay

/**
 * ページ切り替えまわりの状態ホルダー（M216）。
 * MergeScreen の最大ラムダの捕捉を減らすため、ダイヤル関連の状態を集約する。
 */
class PageSwitchState(initialDialVisibility: String) {
    var dialVisibility by mutableStateOf(initialDialVisibility)
    var dialLastTouchMs by mutableLongStateOf(System.currentTimeMillis())
    /** 下ダイヤルを押して拡大している間は true（リピート/シャッフルボタンを隠す判定に使う） */
    var isDialPressed by mutableStateOf(false)
}

/**
 * 画面下部のページ切り替え（ボタン式 / ダイヤル式を設定で切替、ラック表示中は隠す）。
 * 下ダイヤル「自動」: 4秒触らないと引っ込み、ダイヤルへのタッチで呼び出す（ランチャーから移行）。
 * M216 で MergeScreen から分離した1区分。レイアウトエディタではこの単位を1パーツとして扱う想定。
 */
@Composable
fun BoxScope.PageSwitchLayer(
    state: PageSwitchState,
    currentPage: Int,
    isRackShown: Boolean,
    isLyricsBrowsing: Boolean,
    pvFullscreen: Boolean,
    pageSwitchStyle: String,
    accentColor: Color,
    accentGlow: Boolean,
    bottomPaddingDp: Dp,
    disc3d: Boolean,
    discTiltX: MutableFloatState,
    discTiltY: MutableFloatState,
    onPageSelected: (Int) -> Unit
) {
    var dialRetracted by remember { mutableStateOf(false) }
    LaunchedEffect(currentPage) { state.dialLastTouchMs = System.currentTimeMillis() }
    LaunchedEffect(isRackShown) { state.dialLastTouchMs = System.currentTimeMillis() }
    LaunchedEffect(state.dialVisibility) {
        while (true) {
            if (state.dialVisibility == "auto" && !dialRetracted && System.currentTimeMillis() - state.dialLastTouchMs > 4000) {
                dialRetracted = true
            }
            delay(500)
        }
    }
    val dialOut = state.dialVisibility == "always" || !dialRetracted
    val dialAnim by animateFloatAsState(
        targetValue = if (dialOut) 1f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "dialAnim"
    )
    if (!isRackShown && !isLyricsBrowsing && !pvFullscreen && state.dialVisibility != "hidden" && (state.dialVisibility == "auto" || dialOut || dialAnim > 0.01f)) {
        val dialModifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = bottomPaddingDp + 4.dp)
            .zIndex(250f)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed && !it.previousPressed }) {
                            dialRetracted = false
                            state.dialLastTouchMs = System.currentTimeMillis()
                        }
                    }
                }
            }
            .graphicsLayer {
                alpha = dialAnim
                if (disc3d) {
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    rotationX = 27f + discTiltX.value
                    rotationY = discTiltY.value
                    cameraDistance = 6.5f * density
                }
            }
        if (pageSwitchStyle == "dial") {
            // ダイヤルは6ストップ: 0=設定, 1=ホーム(再生中), 2=曲名, 3=アーティスト, 4=アルバム, 5=プレイリスト(フォルダ)
            PeekPageDial(
                currentStop = currentPage,
                onStopSelected = { stop -> onPageSelected(stop) },
                accentColor = accentColor,
                modifier = dialModifier,
                onPressedChanged = { state.isDialPressed = it },
                accentGlow = accentGlow
            )
        } else {
            BottomPageDial(
                currentPage = currentPage,
                onPageSelected = { targetPage -> onPageSelected(targetPage) },
                accentColor = accentColor,
                modifier = dialModifier
            )
        }
    }
}
