package com.example.nissingeppomusic.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.data.BitPerfectConfig
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.data.PlaybackTuningConfig
import java.util.Locale
import kotlin.math.*

@Composable
fun MusicSeekBarDisc(
    modifier: Modifier = Modifier,
    playerManager: MusicPlayerManager,
    focusedTrack: AppInfo? = null,
    discCenterXDp: Float,
    discCenterYDp: Float,
    discRadiusDp: Float = 165f,
    accentColor: Color = Color(0xFFE53935),
    accentGlow: Boolean = false,
    // 通知セッション（外部アプリ）再生時はこちらを使う。null の間はローカルプレイヤーが対象
    externalPositionMs: Long? = null,
    externalDurationMs: Long? = null,
    externalIsPlaying: Boolean? = null,
    onExternalSeek: ((Long) -> Unit)? = null,
    onExternalToggle: (() -> Unit)? = null,
    // 再生/一時停止のたびに中央バースト用へ通知する（M220。左円と同じ "play"/"pause"）
    onPlaybackFeedback: ((String) -> Unit)? = null,
    // 何も再生されていない（一時停止は除く）ときの空状態: 数字を消し、操作不可にして案内文を出す
    emptyState: Boolean = false
) {
    val context = LocalContext.current
    val prefManager = remember { AppPreferenceManager(context) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val currentPositionMs = externalPositionMs ?: playerManager.currentPosition
    val isPlaying = externalIsPlaying ?: playerManager.isPlaying
    // pointerInput 内では組成時の値が古いまま残ることがあるため、タップ判定用に最新値を保持する（M231）
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val durationMs = (externalDurationMs ?: playerManager.duration).coerceAtLeast(1000L)
    val totalSeconds = (durationMs / 1000f).coerceAtLeast(1f)
    val currentSeconds = (currentPositionMs / 1000f).coerceIn(0f, totalSeconds)

    val centerPx = with(density) {
        Offset(discCenterXDp.dp.toPx(), discCenterYDp.dp.toPx())
    }
    val radiusPx = with(density) { discRadiusDp.dp.toPx() }

    var isDragging by remember { mutableStateOf(false) }
    LaunchedEffect(isDragging) { DiscInteractionState.seekDragging = isDragging } // M621
    var dragSeekSeconds by remember { mutableFloatStateOf(currentSeconds) }
    // シーク直後のチカチカ防止: プレイヤーの位置報告が移動先に追いつくまで、表示を移動先に固定する
    var seekTargetMs by remember { mutableLongStateOf(-1L) }
    var seekHoldUntilMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(currentPositionMs) {
        if (!isDragging && seekTargetMs < 0L) {
            dragSeekSeconds = currentSeconds
        }
    }

    // 現在位置はポーリング間隔（ローカル200ms／外部はセッション間隔）で届くため、そのまま描くと回転が段付きになる。
    // 届いたサンプルをアンカーにしてフレームごとに外挿し、滑らかに回す。レートはサンプル間隔から実測するので速度変更にも追随する
    var anchorPosMs by remember { mutableLongStateOf(currentPositionMs) }
    var anchorTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // M229: 外挿レートはサンプル間隔からの実測（揺れの原因）をやめ、プレイヤーの実際の再生速度を使う
    val playbackRate = if (externalPositionMs != null || BitPerfectConfig.enabled) 1f else PlaybackTuningConfig.speed
    LaunchedEffect(currentPositionMs) {
        val nowMs = System.currentTimeMillis()
        if (seekTargetMs >= 0L) {
            val arrived = kotlin.math.abs(currentPositionMs - seekTargetMs) <= 750L
            if (arrived || nowMs >= seekHoldUntilMs) {
                // プレイヤーが移動先に到達した（または時間切れ）。ここから通常のアンカーに戻す
                seekTargetMs = -1L
                anchorPosMs = currentPositionMs
                anchorTimeMs = nowMs
                return@LaunchedEffect
            }
            // まだ追いついていない: 古い位置のサンプルで表示を戻さないよう、アンカーは移動先に置いたままにする
            anchorPosMs = seekTargetMs
            anchorTimeMs = nowMs
            return@LaunchedEffect
        }
        // M229: 表示位置を後退させない。サンプルが外挿値より進んでいればサンプルへ、
        // 500ms以内の遅れなら外挿値を維持して時刻だけ付け替える（大きな後退はシークとみなして追従）
        val estMs = anchorPosMs + ((nowMs - anchorTimeMs) * playbackRate).toLong()
        if (currentPositionMs >= estMs || estMs - currentPositionMs > 500L) {
            anchorPosMs = currentPositionMs
        } else {
            anchorPosMs = estMs
        }
        anchorTimeMs = nowMs
    }
    val smoothPosState = remember { mutableLongStateOf(currentPositionMs) }
    var smoothPosMs by smoothPosState
    LaunchedEffect(isPlaying, isDragging, durationMs) {
        if (isDragging) return@LaunchedEffect
        if (!isPlaying) {
            smoothPosMs = if (seekTargetMs >= 0L) seekTargetMs else currentPositionMs
            return@LaunchedEffect
        }
        while (true) {
            withFrameMillis { }
            if (seekTargetMs >= 0L) {
                // シークの追いつき待ち: 表示は移動先に固定する（外挿で先行しない）
                smoothPosMs = seekTargetMs
            } else {
                val est = anchorPosMs + ((System.currentTimeMillis() - anchorTimeMs) * playbackRate).toLong()
                smoothPosMs = est.coerceIn(0L, durationMs)
            }
        }
    }
    val totalSpanDegrees = 300f // 1周（360度）より少し足りない300度にして0と終端が被らないようにする
    val anglePerSecond = totalSpanDegrees / totalSeconds
    // M589: 現在位置はCanvasの描画フェーズでのみ読む。コンポジションで読むと
    // 毎フレーム全体が再構成されてPVのかくつきの原因になる
    fun activeSecondsNow(): Float {
        val smoothSeconds = (smoothPosState.longValue / 1000f).coerceIn(0f, totalSeconds)
        return if (isDragging) dragSeekSeconds else if (isPlaying || seekTargetMs >= 0L) smoothSeconds else currentSeconds
    }

    // 現在位置の丸ぽちの鼓動（パルス）アニメーション
    val infiniteTransition = rememberInfiniteTransition(label = "DotPulse")
    // 現在地点マーカーの三角の向き（M467）: 再生中は進行方向（上向き）、一時停止したら右向きへ回転する
    val markerRotation by animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) -90f else 0f, // M505: シーク中は一時停止と同じ右向き（▶）
        animationSpec = tween(durationMillis = 250),
        label = "seekMarkerRotation"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseScale"
    )

    // M589: 描画用Paintは使い回す（以前は毎フレーム目盛りの数だけ生成していた）
    val tickPaintMajor = remember { android.graphics.Paint().apply { color = android.graphics.Color.WHITE; strokeWidth = 2f; isAntiAlias = true } }
    val tickPaintMedium = remember { android.graphics.Paint().apply { color = android.graphics.Color.WHITE; strokeWidth = 1.5f; isAntiAlias = true } }
    val tickPaintMinor = remember { android.graphics.Paint().apply { color = android.graphics.Color.WHITE; strokeWidth = 0.8f; isAntiAlias = true } }
    val endTickPaint = remember { android.graphics.Paint().apply { color = android.graphics.Color.WHITE; strokeWidth = 3f; isAntiAlias = true; setShadowLayer(3f, 0f, 0f, android.graphics.Color.BLACK) } }
    val iconPaint = remember { android.graphics.Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true; style = android.graphics.Paint.Style.FILL; setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK) } }

    val fontChoice = prefManager.getFontChoice()
    val customFontPath = if (prefManager.isUseCustomFont()) prefManager.getCustomFontPath() else null
    val customTypeface = remember(fontChoice, customFontPath) {
        parseNativeTypeface(context, fontChoice, customFontPath)
    }

    // M499: 中央の時刻表示を正面へ戻すための傾き共有と、逆回転の支点計算用の実寸
    val tiltSrc = LocalDiscTilt.current
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier.fillMaxSize().onSizeChanged { rootSize = it }
    ) {
        // 画面右側（幅の半分）専用のタッチ入力エリア（空状態では操作できない）
        // M247: 下部はページダイヤルの帯と重なるため除外する（ダイヤル操作で再生/停止が暴発しないように）
        // M265: 除外量は固定100dpではなく、ダイヤル帯の実寸（ナビバー余白＋4＋ダイヤル72＋余裕8）に合わせる。
        // 固定100dpだとナビバーが高い端末で帯の上端がはみ出し、ダイヤルのタップがここへ届いて暴発していた
        val dialStripBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() } + 84.dp
        if (!emptyState) Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .align(Alignment.CenterEnd)
                .padding(bottom = dialStripBottomDp)
                .pointerInput(totalSeconds, centerPx, radiusPx) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            // M527: ダイヤル帯で始まったタッチはルート観測（PageSwitchState）が
                            // Initialパスで消費済み。消費済みの指はここでは扱わない
                            // （ダイヤルをタップすると再生/停止が暴発していた）
                            if (down.isConsumed) continue
                            var moved = false
                            var lastY = down.position.y
                            var lastHapticSec = dragSeekSeconds.toInt()

                            drag(down.id) { change ->
                                val deltaY = change.position.y - lastY
                                if (abs(deltaY) > 2f) {
                                    moved = true
                                    isDragging = true
                                }
                                lastY = change.position.y
                                if (moved) {
                                    val timeDelta = deltaY * 0.15f
                                    dragSeekSeconds = (dragSeekSeconds + timeDelta).coerceIn(0f, totalSeconds)
                                    val currentSecInt = dragSeekSeconds.toInt()
                                    if (currentSecInt != lastHapticSec) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        lastHapticSec = currentSecInt
                                    }
                                }
                                change.consume()
                            }

                            if (!moved) {
                                // タップされた場合は再生/一時停止をトグル（M231: 判定はトグル前の最新状態で。逆アイコン防止）
                                val wasPlaying = latestIsPlaying
                                if (onExternalToggle != null) onExternalToggle() else playerManager.togglePlayPause()
                                onPlaybackFeedback?.invoke(if (wasPlaying) "pause" else "play")
                            } else {
                                isDragging = false
                                val seekTarget = (dragSeekSeconds * 1000L).toLong()
                                // 表示を移動先に固定し、プレイヤーの報告が追いつくまで古い位置に戻さない
                                seekTargetMs = seekTarget
                                seekHoldUntilMs = System.currentTimeMillis() + 2000L
                                anchorPosMs = seekTarget
                                anchorTimeMs = System.currentTimeMillis()
                                smoothPosMs = seekTarget
                                if (onExternalSeek != null) onExternalSeek(seekTarget) else playerManager.seekTo(seekTarget)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    }
                }
        )

        if (emptyState) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "楽曲を再生してください",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 18.dp)
                        .offset(y = discCenterYDp.dp - maxHeight / 2)
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val activeSeconds = activeSecondsNow()
            // 一番左（180度）に activeSeconds が来るような回転角度
            val rotationDegrees = 180f - (activeSeconds * anglePerSecond)
            val cx = centerPx.x
            val cy = centerPx.y
            val r = radiusPx

            // 外周リング（M498: 後ろに薄いハローを敷いて軌道全体をほんのり光らせる）
            if (!emptyState) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 8f)
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = if (emptyState) 0.35f else 0.85f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 2f)
            )

            if (!emptyState) {
            // 内側の進行状況インジケーターリング（300度スパン）
            val progressSweepAngle = activeSeconds * anglePerSecond
            // M498: 進行アークのグローは常時かける（太い半透明の弧を下に敷く）
            drawArc(
                color = accentColor.copy(alpha = 0.30f),
                startAngle = rotationDegrees,
                sweepAngle = progressSweepAngle,
                useCenter = false,
                topLeft = Offset(cx - r + 8f, cy - r + 8f),
                size = androidx.compose.ui.geometry.Size((r - 8f) * 2f, (r - 8f) * 2f),
                style = Stroke(width = 15f)
            )
            drawArc(
                color = accentColor,
                startAngle = rotationDegrees,
                sweepAngle = progressSweepAngle,
                useCenter = false,
                topLeft = Offset(cx - r + 8f, cy - r + 8f),
                size = androidx.compose.ui.geometry.Size((r - 8f) * 2f, (r - 8f) * 2f),
                style = Stroke(width = 4f)
            )

            // 一番左（現在地点）に表示する白いパルスする丸い点
            val leftDotX = cx - r
            val leftDotY = cy
            // 鼓動する外側の光のリング
            drawCircle(
                color = Color.White.copy(alpha = 0.35f),
                radius = 12.dp.toPx() * if (isPlaying) pulseScale else 1.0f, // M505: 脈動は再生中だけ（停止中は静止）
                center = Offset(leftDotX, leftDotY)
            )

            val nativeCanvas = drawContext.canvas.nativeCanvas

            // 現在地点マーカーは再生アイコンだけにし、向きで状態を表す（M467）。
            // 再生中は進行方向（この円では現在地点から上方向）へ、一時停止では右向きへ回転する
            // M600: マーカーの形はテーマ設定で選べる
            val markerKind = prefManager.getSeekMarker()
            nativeCanvas.save()
            nativeCanvas.rotate(markerRotation, leftDotX, leftDotY)
            when (markerKind) {
                "rocket" -> {
                    val s = 1.dp.toPx()
                    val rk = android.graphics.Path().apply {
                        moveTo(leftDotX, leftDotY - 11f * s)
                        lineTo(leftDotX + 5f * s, leftDotY + 3f * s)
                        lineTo(leftDotX + 2f * s, leftDotY + 3f * s)
                        lineTo(leftDotX + 2f * s, leftDotY + 7f * s)
                        lineTo(leftDotX - 2f * s, leftDotY + 7f * s)
                        lineTo(leftDotX - 2f * s, leftDotY + 3f * s)
                        lineTo(leftDotX - 5f * s, leftDotY + 3f * s)
                        close()
                    }
                    nativeCanvas.drawPath(rk, iconPaint)
                    val flamePaint = android.graphics.Paint(iconPaint).apply { color = android.graphics.Color.rgb(255, 170, 60) }
                    val fl = android.graphics.Path().apply {
                        moveTo(leftDotX - 2f * s, leftDotY + 8f * s)
                        lineTo(leftDotX + 2f * s, leftDotY + 8f * s)
                        lineTo(leftDotX, leftDotY + 13f * s)
                        close()
                    }
                    nativeCanvas.drawPath(fl, flamePaint)
                }
                "star" -> {
                    val st = android.graphics.Path()
                    for (k in 0 until 10) {
                        val a = -Math.PI / 2 + k * Math.PI / 5
                        val rr = if (k % 2 == 0) 9.dp.toPx() else 4.dp.toPx()
                        val px = leftDotX + (rr * kotlin.math.cos(a)).toFloat()
                        val py = leftDotY + (rr * kotlin.math.sin(a)).toFloat()
                        if (k == 0) st.moveTo(px, py) else st.lineTo(px, py)
                    }
                    st.close()
                    val starPaint = android.graphics.Paint(iconPaint).apply { color = android.graphics.Color.rgb(255, 220, 90) }
                    nativeCanvas.drawPath(st, starPaint)
                }
                "note" -> {
                    val s = 1.dp.toPx()
                    nativeCanvas.drawCircle(leftDotX - 3f * s, leftDotY + 6f * s, 4f * s, iconPaint)
                    val stemPaint = android.graphics.Paint(iconPaint).apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 2.2f * s }
                    nativeCanvas.drawLine(leftDotX + 0.8f * s, leftDotY + 6f * s, leftDotX + 0.8f * s, leftDotY - 9f * s, stemPaint)
                    val flag = android.graphics.Path().apply {
                        moveTo(leftDotX + 0.8f * s, leftDotY - 9f * s)
                        lineTo(leftDotX + 7f * s, leftDotY - 6f * s)
                        lineTo(leftDotX + 0.8f * s, leftDotY - 2f * s)
                        close()
                    }
                    nativeCanvas.drawPath(flag, iconPaint)
                }
                "dot" -> {
                    nativeCanvas.drawCircle(leftDotX, leftDotY, 6.dp.toPx(), iconPaint)
                }
                "walk" -> {
                    // 輪郭を地面に立って歩く人。足元が現在地点、体は円の外側へ。
                    // 再生中は足踏み（脚の開きが脈動に連動）
                    val s = 1.dp.toPx()
                    val swing = if (isPlaying) (pulseScale - 1.225f) * 14f * s else 0f
                    val limbPaint = android.graphics.Paint(iconPaint).apply {
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 2.6f * s
                        strokeCap = android.graphics.Paint.Cap.ROUND
                    }
                    // 頭と胴（外側=左へ倒れる向きに、進行方向=上へ歩く）
                    nativeCanvas.drawCircle(leftDotX - 7f * s, leftDotY - 10f * s, 4.2f * s, iconPaint)
                    nativeCanvas.drawLine(leftDotX - 6f * s, leftDotY - 6f * s, leftDotX - 3f * s, leftDotY + 1f * s, limbPaint)
                    // 腕
                    nativeCanvas.drawLine(leftDotX - 5.5f * s, leftDotY - 4f * s, leftDotX - 1f * s + swing * 0.6f, leftDotY, limbPaint)
                    nativeCanvas.drawLine(leftDotX - 5.5f * s, leftDotY - 4f * s, leftDotX - 9f * s - swing * 0.6f, leftDotY + 1f * s, limbPaint)
                    // 脚（足は輪郭=現在地点付近に着く）
                    nativeCanvas.drawLine(leftDotX - 3f * s, leftDotY + 1f * s, leftDotX + swing, leftDotY + 6f * s, limbPaint)
                    nativeCanvas.drawLine(leftDotX + swing, leftDotY + 6f * s, leftDotX + swing - 1f * s, leftDotY + 11f * s, limbPaint)
                    nativeCanvas.drawLine(leftDotX - 3f * s, leftDotY + 1f * s, leftDotX - 6f * s - swing, leftDotY + 6f * s, limbPaint)
                    nativeCanvas.drawLine(leftDotX - 6f * s - swing, leftDotY + 6f * s, leftDotX - 8f * s - swing, leftDotY + 10f * s, limbPaint)
                }
                else -> {
                    val triW = 10.dp.toPx()
                    val triH = 12.dp.toPx()
                    val triPath = android.graphics.Path().apply {
                        moveTo(leftDotX - triW / 2f + 1.dp.toPx(), leftDotY - triH / 2f)
                        lineTo(leftDotX - triW / 2f + 1.dp.toPx(), leftDotY + triH / 2f)
                        lineTo(leftDotX + triW / 2f + 1.dp.toPx(), leftDotY)
                        close()
                    }
                    nativeCanvas.drawPath(triPath, iconPaint)
                }
            }
            nativeCanvas.restore()


            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 11.sp.toPx()
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                if (customTypeface != null) typeface = customTypeface
            }

            // 触っていない時は15秒刻み、触っている時は1秒刻みの細線を表示（テキスト表示は常に15秒単位 1:00, 1:15, 1:30... で統一）
            val step = if (isDragging) 1 else 15
            val maxSeconds = totalSeconds.toInt()

            for (sec in 0..maxSeconds step step) {
                val secAngleDeg = sec * anglePerSecond
                val totalDeg = secAngleDeg + rotationDegrees
                val rad = Math.toRadians(totalDeg.toDouble())

                val is15SecMajor = (sec % 15 == 0)
                val is5SecMedium = (sec % 5 == 0)

                val tickRadius = when {
                    is15SecMajor -> r - 18.dp.toPx()
                    is5SecMedium -> r - 13.dp.toPx()
                    else -> r - 9.dp.toPx()
                }
                val textRadius = r + 14.dp.toPx()

                val x1 = cx + tickRadius * cos(rad).toFloat()
                val y1 = cy + tickRadius * sin(rad).toFloat()
                val x2 = cx + r * cos(rad).toFloat()
                val y2 = cy + r * sin(rad).toFloat()

                // 目盛り線
                nativeCanvas.drawLine(
                    x1, y1, x2, y2,
                    if (is15SecMajor) tickPaintMajor else if (is5SecMedium) tickPaintMedium else tickPaintMinor
                )

                // タイムスタンプテキストは常に15秒単位（0s, 15s, 30s, 45s, 1:00, 1:15, 1:30...）で統一描画
                if (is15SecMajor) {
                    val minutes = sec / 60
                    val seconds = sec % 60
                    val timeStr = if (minutes > 0) String.format(Locale.getDefault(), "%d:%02d", minutes, seconds) else "${sec}s"

                    val tx = cx + textRadius * cos(rad).toFloat()
                    val ty = cy + textRadius * sin(rad).toFloat() + 4.dp.toPx()

                    nativeCanvas.drawText(timeStr, tx, ty, paint)
                }
            }

            // 終端（曲の終わり）の位置に、太めの目盛り線と「END」ラベルを描く
            val endRad = Math.toRadians((rotationDegrees + totalSpanDegrees).toDouble())
            val endTickInnerRadius = r - 22.dp.toPx()
            nativeCanvas.drawLine(
                cx + endTickInnerRadius * cos(endRad).toFloat(),
                cy + endTickInnerRadius * sin(endRad).toFloat(),
                cx + r * cos(endRad).toFloat(),
                cy + r * sin(endRad).toFloat(),
                endTickPaint
            )
            val endTextRadius = r + 14.dp.toPx()
            nativeCanvas.drawText(
                "END",
                cx + endTextRadius * cos(endRad).toFloat(),
                cy + endTextRadius * sin(endRad).toFloat() + 4.dp.toPx(),
                android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 10.sp.toPx()
                    isAntiAlias = true
                    textAlign = android.graphics.Paint.Align.CENTER
                    isFakeBoldText = true
                    setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK)
                    if (customTypeface != null) typeface = customTypeface
                }
            )

            // 始端（0秒）の位置にも、太めの目盛り線と「START」ラベルを描く
            val startRad = Math.toRadians(rotationDegrees.toDouble())
            nativeCanvas.drawLine(
                cx + endTickInnerRadius * cos(startRad).toFloat(),
                cy + endTickInnerRadius * sin(startRad).toFloat(),
                cx + r * cos(startRad).toFloat(),
                cy + r * sin(startRad).toFloat(),
                endTickPaint
            )
            nativeCanvas.drawText(
                "START",
                cx + endTextRadius * cos(startRad).toFloat(),
                cy + endTextRadius * sin(startRad).toFloat() + 4.dp.toPx(),
                android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 10.sp.toPx()
                    isAntiAlias = true
                    textAlign = android.graphics.Paint.Align.CENTER
                    isFakeBoldText = true
                    setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK)
                    if (customTypeface != null) typeface = customTypeface
                }
            )
            }
        }

        // M499→M500: 時刻表示だけを別キャンバスに分け、円盤の傾きで潰れる分を引き伸ばして正面の形に戻す
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (tiltSrc != null) Modifier.graphicsLayer {
                        if (rootSize.width > 0 && rootSize.height > 0) {
                            transformOrigin = TransformOrigin(centerPx.x / rootSize.width, centerPx.y / rootSize.height)
                        }
                        val rx = tiltSrc.baseX + (tiltSrc.x?.value ?: 0f)
                        val ry = tiltSrc.y?.value ?: 0f
                        scaleY = 1f / cos(Math.toRadians(rx.toDouble())).toFloat().coerceIn(0.5f, 1f)
                        scaleX = 1f / cos(Math.toRadians(ry.toDouble())).toFloat().coerceIn(0.5f, 1f)
                    } else Modifier
                )
        ) {
            if (!emptyState) { // M506: 未再生（空状態）では時刻を出さない
            val activeSeconds = activeSecondsNow()
            val nativeCanvas = drawContext.canvas.nativeCanvas
            // 右の円の画面に見えているアーチエリアの中に「経過時間」と「曲の長さ」を2行で直線区切り表示
            val activeMin = activeSeconds.toInt() / 60
            val activeSec = activeSeconds.toInt() % 60
            val totalMin = totalSeconds.toInt() / 60
            val totalSec = totalSeconds.toInt() % 60

            val elapsedText = String.format(Locale.getDefault(), "%d:%02d", activeMin, activeSec)
            val totalText = String.format(Locale.getDefault(), "%d:%02d", totalMin, totalSec)

            // 画面右端（size.width）から左へ38dpの位置（円の中）
            val textX = size.width - 38.dp.toPx()

            val elapsedPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 13.sp.toPx()
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK)
                if (customTypeface != null) typeface = customTypeface
            }

            // M497: 間の横棒だけアクセント色で発光させる（2行表示自体は従来のまま）
            // M498: 発光を強める（シャドウを広げ、下に半透明の太線を重ねてハローにする）
            val accentArgb = accentColor.toArgb()
            val linePaint = android.graphics.Paint().apply {
                color = accentArgb
                strokeWidth = 1.2f.dp.toPx()
                isAntiAlias = true
                setShadowLayer(14f, 0f, 0f, accentArgb)
            }
            val lineHaloPaint = android.graphics.Paint().apply {
                color = accentArgb
                alpha = 90
                strokeWidth = 3.5f.dp.toPx()
                isAntiAlias = true
                setShadowLayer(12f, 0f, 0f, accentArgb)
            }

            val totalPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.LTGRAY
                textSize = 11.sp.toPx()
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK)
                if (customTypeface != null) typeface = customTypeface
            }

            // 1行目: 現在の経過時間 (例: "1:23")
            nativeCanvas.drawText(elapsedText, textX, centerPx.y - 5.dp.toPx(), elapsedPaint)

            // 直線区切り線（M498: ハローを先に描いてから芯の線を重ねる）
            val lineWidth = 34.dp.toPx()
            nativeCanvas.drawLine(textX - lineWidth / 2f, centerPx.y, textX + lineWidth / 2f, centerPx.y, lineHaloPaint)
            nativeCanvas.drawLine(textX - lineWidth / 2f, centerPx.y, textX + lineWidth / 2f, centerPx.y, linePaint)

            // 2行目: 曲の長さ (例: "3:45")
            nativeCanvas.drawText(totalText, textX, centerPx.y + 13.dp.toPx(), totalPaint)
            }
        }
    }
}
