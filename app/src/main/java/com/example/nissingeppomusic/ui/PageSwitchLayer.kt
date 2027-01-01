package com.example.nissingeppomusic.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.nissingeppomusic.ui.components.BottomPageDial
import com.example.nissingeppomusic.ui.components.LucideFolder
import com.example.nissingeppomusic.ui.components.LucideHome
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideListMusic
import com.example.nissingeppomusic.ui.components.LucideSettings
import com.example.nissingeppomusic.ui.components.pressScale
import com.example.nissingeppomusic.ui.components.PeekPageDial
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ページ切り替えまわりの状態ホルダー（M216）。
 * MergeScreen の最大ラムダの捕捉を減らすため、ダイヤル関連の状態を集約する。
 */
class PageSwitchState(initialDialVisibility: String) {
    var dialVisibility by mutableStateOf(initialDialVisibility)
    var dialLastTouchMs by mutableLongStateOf(System.currentTimeMillis())
    /** 下ダイヤルを押して拡大している間は true（リピート/シャッフルボタンを隠す判定に使う） */
    var isDialPressed by mutableStateOf(false)

    // ===== M247: ダイヤルのタッチ追跡をルート直下の観測で行うための状態 =====
    // ダイヤル自身の pointerInput は、前面の円盤ジェスチャ（右シーク円盤の右半分・全高の
    // タッチ領域や、ライブラリ/フォルダの全画面円盤）に判定を奪われて右半分や
    // ライブラリ/フォルダで反応しなかった。ルートの観測は全タッチを最初に見るため奪われない。
    /** ダイヤル式かつダイヤル表示中のときだけ true（PageSwitchLayer が毎回書く） */
    var dialTrackingActive by mutableStateOf(false)
    /** ダイヤル帯の上端 Y（ルート座標）。これより下で始まったタッチだけをダイヤル操作として扱う */
    var dialStripTopPx by mutableFloatStateOf(Float.MAX_VALUE)
    /** 現在のページ（PageSwitchLayer が毎回書く） */
    var dialCurrentStop by mutableIntStateOf(1)
    /** ダイヤルが向かっているストップ（追跡側が更新し、PeekPageDial が見て回転とページ切替を行う） */
    var dialTargetStop by mutableIntStateOf(1)
    /** ストップ総数とスクロール反転（PeekPageDial が登録する） */
    var dialTotalStops by mutableIntStateOf(4)
    var dialReverseScroll by mutableStateOf(false)
    /** ダイヤルが自動で引っ込んでいるか（M249: 呼び出しもルート観測側で行うためホルダーへ移設） */
    var dialRetracted by mutableStateOf(false)
    /** ページ遷移の実行中に来た次の遷移リクエスト（最新のものだけ保持、M282）。
     *  高速でページを切り替えると遷移側がリクエストを取りこぼし、ダイヤルの表示と
     *  実際のページがずれる問題への対策。changePageWithTransition が読み書きする */
    var pendingPage by mutableIntStateOf(-1)
    /** M504: ページ遷移の方向（+1: 後ろのページへ / -1: 前のページへ）。ヘッダーのパララックス用 */
    var transitionDirection by mutableIntStateOf(0)

    // 追跡中の指の状態（再コンポーズ不要なので通常の var で持つ）
    private var dialActivePointerId: PointerId? = null
    private var dialLastX = 0f
    private var dialAccumulatedDx = 0f
    private var dialDidSwipe = false

    /**
     * ルート直下の Initial パス観測から全タッチイベントを受け取り、ダイヤル帯の中で
     * 始まった横スワイプをストップ移動に変換する。対象の指のイベントは消費し、
     * 背後の円盤ジェスチャが同じ指で暴発しないようにする。
     */
    fun handleDialEvent(event: PointerEvent) {
        val downChange = event.changes.firstOrNull { it.pressed && !it.previousPressed }
        if (downChange != null) {
            if (dialTrackingActive && dialActivePointerId == null && downChange.position.y >= dialStripTopPx) {
                dialRetracted = false
                dialActivePointerId = downChange.id
                dialLastX = downChange.position.x
                dialAccumulatedDx = 0f
                dialDidSwipe = false
                dialTargetStop = dialCurrentStop
                isDialPressed = true
                downChange.consume()
            }
            return
        }
        val activeId = dialActivePointerId ?: return
        val change = event.changes.firstOrNull { it.id == activeId } ?: return
        if (!change.pressed) {
            // スワイプしなかった指は現在のページに戻す（ページ切替はステップ時点で済んでいる）
            if (!dialDidSwipe) dialTargetStop = dialCurrentStop
            isDialPressed = false
            dialActivePointerId = null
            change.consume()
            return
        }
        val dx = change.position.x - dialLastX
        dialLastX = change.position.x
        dialAccumulatedDx += dx
        // 右スワイプで前のストップ、左スワイプで次のストップ（反転オプション時は逆）
        val stepForRight = if (dialReverseScroll) 1 else -1
        val stepThresholdPx = 28f
        while (dialAccumulatedDx >= stepThresholdPx) {
            dialAccumulatedDx -= stepThresholdPx
            val next = dialTargetStop + stepForRight
            if (next in 0 until dialTotalStops) {
                dialTargetStop = next
                dialDidSwipe = true
            }
        }
        while (dialAccumulatedDx <= -stepThresholdPx) {
            dialAccumulatedDx += stepThresholdPx
            val next = dialTargetStop - stepForRight
            if (next in 0 until dialTotalStops) {
                dialTargetStop = next
                dialDidSwipe = true
            }
        }
        change.consume()
    }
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
    LaunchedEffect(currentPage) { state.dialLastTouchMs = System.currentTimeMillis() }
    LaunchedEffect(isRackShown) { state.dialLastTouchMs = System.currentTimeMillis() }
    LaunchedEffect(state.dialVisibility) {
        while (true) {
            if (state.dialVisibility == "auto" && !state.dialRetracted && System.currentTimeMillis() - state.dialLastTouchMs > 4000) {
                state.dialRetracted = true
            }
            delay(500)
        }
    }
    val dialOut = state.dialVisibility == "always" || !state.dialRetracted
    // M247: ルート観測側の追跡に必要な現在値を登録する
    state.dialCurrentStop = currentPage
    val dialAnim by animateFloatAsState(
        targetValue = if (dialOut) 1f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "dialAnim"
    )
    val dialBlockVisible = !isRackShown && !isLyricsBrowsing && !pvFullscreen && state.dialVisibility != "hidden" && (state.dialVisibility == "auto" || dialOut || dialAnim > 0.01f)
    state.dialTrackingActive = dialBlockVisible && pageSwitchStyle == "dial"
    if (dialBlockVisible) {
        // M697: タブ／ボタンはタップが要るので前面へ（-1fだと円盤ジェスチャ層に食われて押せなかった）。
        // ダイヤルはルート追跡で拾うので背面のままでよい
        val dialModifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = bottomPaddingDp + 4.dp)
            .zIndex(if (pageSwitchStyle == "dial") -1f else 50f)
            .onGloballyPositioned { state.dialStripTopPx = it.positionInRoot().y }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed && !it.previousPressed }) {
                            state.dialRetracted = false
                            state.dialLastTouchMs = System.currentTimeMillis()
                        }
                    }
                }
            }
            .graphicsLayer {
                alpha = dialAnim
                if (disc3d) {
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    rotationX = 40f + discTiltX.value
                    rotationY = discTiltY.value
                    cameraDistance = 6.5f * density
                }
            }
        if (pageSwitchStyle == "dial") {
            // ダイヤルは6ストップ: 0=設定, 1=ホーム(再生中), 2=曲名, 3=アーティスト, 4=アルバム, 5=プレイリスト(フォルダ)
            androidx.compose.runtime.CompositionLocalProvider(
                com.example.nissingeppomusic.ui.components.LocalDiscTilt provides
                    if (disc3d) com.example.nissingeppomusic.ui.components.DiscTiltSource(discTiltX, discTiltY, 40f) else null
            ) {
                PeekPageDial(
                    currentStop = currentPage,
                    onStopSelected = { stop -> onPageSelected(stop) },
                    accentColor = accentColor,
                    modifier = dialModifier,
                    switchState = state,
                    accentGlow = accentGlow
                )
            }
        } else if (pageSwitchStyle == "tabs") {
            // M696: タブ式。選択中だけ文字が出る（アプリ全体のタブ共通ルール）
            val tabStops = listOf(
                Triple(LucideSettings, "設定", 0),
                Triple(LucideHome, "再生中", 1),
                Triple(LucideListMusic, "曲一覧", 2),
                Triple(LucideFolder, "プレイリスト", 3)
            )
            Row(
                modifier = dialModifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabStops.forEachIndexed { i, (icon, label, stop) ->
                    if (i > 0) {
                        Box(modifier = Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.25f)))
                    }
                    val selected = currentPage == stop
                    val tint = if (selected) accentColor else Color.White.copy(alpha = 0.55f)
                    Row(
                        modifier = Modifier
                            .pressScale()
                            .clickable { onPageSelected(stop) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LucideIcon(icon, size = 18.dp, color = tint)
                        AnimatedVisibility(
                            visible = selected,
                            enter = expandHorizontally() + fadeIn(),
                            exit = shrinkHorizontally() + fadeOut()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }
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

/**
 * ページ遷移の実行（M387: MergeScreen から切り出し）。
 * 遷移の実行中に来たリクエストは捨てずに「最新の1件だけ」保持する（M282）。
 * 捨てると、高速でダイヤルを回したときにダイヤルの表示だけ進んで実際のページが
 * 追いつかず、両者がずれる（2026-12-05 実機報告）
 */
fun requestPageChange(
    scope: CoroutineScope,
    pageState: MutableIntState,
    transitionState: MutableState<Boolean>,
    switchState: PageSwitchState,
    targetPage: Int,
    speed: Float,
    clearHolds: () -> Unit,
    clearSearch: () -> Unit
) {
    if (transitionState.value) {
        switchState.pendingPage = targetPage
        return
    }
    if (pageState.intValue == targetPage) return
    scope.launch {
        clearHolds()
        switchState.transitionDirection = if (targetPage > pageState.intValue) 1 else -1
        transitionState.value = true
        delay((220 / speed).toLong().coerceAtLeast(0L))
        pageState.intValue = targetPage
        clearSearch()
        delay(60)
        transitionState.value = false
        val pending = switchState.pendingPage
        if (pending >= 0) {
            switchState.pendingPage = -1
            if (pending != pageState.intValue) {
                requestPageChange(scope, pageState, transitionState, switchState, pending, speed, clearHolds, clearSearch)
            }
        }
    }
}
