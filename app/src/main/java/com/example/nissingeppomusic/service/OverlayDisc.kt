package com.example.nissingeppomusic.service

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.ui.components.MusicVinylWidget

/** オーバーレイ円盤の表示状態（サービスが書き、ホストの Compose が読む） */
object OverlayDiscState {
    // ウィジェットには画面全体ぶんのキャンバスを渡し、窓はその見える範囲だけを切り取る。
    // これでウィジェット側の座標の基準がアプリ内・ランチャー内と完全に一致する。
    // canvasShift は、窓の位置ぶんだけキャンバスをずらす量（キャンバスの原点を画面の原点に合わせる）
    val canvasWPx = mutableStateOf(0)
    val canvasHPx = mutableStateOf(0)
    val canvasShiftXPx = mutableStateOf(0)
    val canvasShiftYPx = mutableStateOf(0)
    // ラック表示中は窓を全画面に広げる
    val rackMode = mutableStateOf(false)
    // ウィジェットへ渡す円盤の幾何（dp）。常に画面上の中心と半径
    val centerXDp = mutableStateOf(15f)
    val centerYDp = mutableStateOf(452f)
    val radiusDp = mutableStateOf(165f)
    // 色（サービスが曲ごとに抽出して入れる。paletteKey は色が追いついた曲のキー）
    val accentArgb = mutableStateOf(0xFFE53935.toInt())
    val subArgb = mutableStateOf(0xFFE53935.toInt())
    val thirdArgb = mutableStateOf(0xFFE53935.toInt())
    val paletteKey = mutableStateOf("")
    // PV歌詞が出ている間は円形タイトルの開始角を変える（アプリ内と同じルール）
    val pvShowing = mutableStateOf(false)
}

/**
 * ランチャーのホーム画面に重ねて出す円盤。
 * 中身は既存の MusicVinylWidget そのもので、テーマ・トーンアーム・タップ系アクション・ラックは
 * すべてウィジェット側の設定と実装がそのまま効く。
 * 「アプリを開く」アクションだけはホスト（サービス）に委譲し、飛び先を設定で選べるようにする。
 */
@Composable
fun OverlayDiscView(
    onOpenAppRequest: () -> Unit,
    onRackVisibilityChanged: (Boolean) -> Unit,
    onThemeSettingsRequest: () -> Unit,
) {
    val context = LocalContext.current
    val tilt3d = remember { AppPreferenceManager(context).isDisc3dEnabled() }
    val rackMode by OverlayDiscState.rackMode
    val canvasW by OverlayDiscState.canvasWPx
    val canvasH by OverlayDiscState.canvasHPx
    val shiftX by OverlayDiscState.canvasShiftXPx
    val shiftY by OverlayDiscState.canvasShiftYPx
    val centerX by OverlayDiscState.centerXDp
    val centerY by OverlayDiscState.centerYDp
    val radius by OverlayDiscState.radiusDp
    val density = LocalDensity.current
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = if (rackMode) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .offset { IntOffset(shiftX, shiftY) }
                    .then(
                        if (canvasW > 0 && canvasH > 0) {
                            Modifier.requiredSize(
                                with(density) { canvasW.toDp() },
                                with(density) { canvasH.toDp() }
                            )
                        } else {
                            Modifier.fillMaxSize()
                        }
                    )
            }
        ) {
            MusicVinylWidget(
                discCenterXDp = centerX,
                discCenterYDp = centerY,
                discRadiusDp = radius,
                accentColor = Color(OverlayDiscState.accentArgb.value),
                subColor = Color(OverlayDiscState.subArgb.value),
                thirdColor = Color(OverlayDiscState.thirdArgb.value),
                textStartAngle = if (OverlayDiscState.pvShowing.value) 0f else -90f,
                artworkTilt3d = tilt3d,
                onRackVisibilityChanged = onRackVisibilityChanged,
                onThemeSettingsRequest = onThemeSettingsRequest,
                onOpenAppRequest = onOpenAppRequest,
                paletteArtKey = OverlayDiscState.paletteKey.value
            )
        }
    }
}
