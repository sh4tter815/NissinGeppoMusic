package com.example.nissingeppomusic.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.BlurDialogTitle
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideX
import com.example.nissingeppomusic.ui.components.LucideSlidersHorizontal
import com.example.nissingeppomusic.ui.components.pressScale

/**
 * 音質（DSP帯域拡張）ダイアログ: 再生中に切り替えて聞き比べる用（M194 で Main から切り出し）。
 * 中身は AudioQualityPanel、状態と切り替え処理は AudioQualityState が持つ。動作は変えていない。
 */
@Composable
fun AudioQualityDialog(
    aq: AudioQualityState,
    accentColor: Color,
    externalPlayback: Boolean,
    outputSampleRate: Int,
    onDismiss: () -> Unit,
    initialCategory: Int = 0
) {
    // 開くたびに保存値を読み直す（M345: 歌詞ページ側で変えたカラオケ設定が、音質ページに反映されない問題の修正）
    LaunchedEffect(Unit) { aq.reloadFromPrefs() }
    BlurDialog(onDismissRequest = onDismiss, modifier = Modifier.fillMaxHeight()) {
        // 画面上部に固定するヘッダー（タイトル＋✕）。下の内容だけがスクロールする
        // M228: タイトルはホームのヘッダーの曲名（左端=アートワーク右隣、上端=ヘッダー上端）、
        // ✕の中心は検索ボタン（44dp・右端20dp・ヘッダー上端）の中心にぴったり合わせる。
        // BlurDialog の内側余白（左右20dp・幅94%）と実機の表示位置から逆算した補正値を使う
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 23.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                LucideIcon(icon = LucideSlidersHorizontal, size = 24.dp, color = Color.White)
                Spacer(modifier = Modifier.width(10.dp))
                BlurDialogTitle(text = "音質エフェクト")
            }
            Box(
                modifier = Modifier.size(40.dp).offset(x = 10.dp).pressScale().clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(icon = LucideX, size = 26.dp, color = Color.White)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            // ジャンル別ペダル＋選択中ジャンルの項目（AudioQualityPanel）
            AudioQualityPanel(
                initialCategory = initialCategory,
                accentColor = accentColor,
                externalPlayback = externalPlayback,
                normalizeEnabled = aq.normalizeEnabled,
                compressorEnabled = aq.compressorEnabled,
                compressorLevel = aq.compressorLevel,
                bandwidthExtEnabled = aq.bandwidthExtEnabled,
                bandwidthExtLevel = aq.bandwidthExtLevel,
                enhancerEnabled = aq.enhancerEnabled,
                enhancerLevel = aq.enhancerLevel,
                enhancerAutoCompressed = aq.enhancerAutoCompressed,
                surroundEnabled = aq.surroundEnabled,
                surroundLevel = aq.surroundLevel,
                analogAmpEnabled = aq.analogAmpEnabled,
                analogAmpLevel = aq.analogAmpLevel,
                cassetteEnabled = aq.cassetteEnabled,
                cassetteLevel = aq.cassetteLevel,
                vinylNoiseEnabled = aq.vinylNoiseEnabled,
                vinylNoiseLevel = aq.vinylNoiseLevel,
                pitch432Enabled = aq.pitch432Enabled,
                vocalCancelEnabled = aq.vocalCancelEnabled,
                vocalCancelLevel = aq.vocalCancelLevel,
                vocalCancelWidth = aq.vocalCancelWidth,
                vocalCancelMidBoost = aq.vocalCancelMidBoost,
                vocalSideSuppress = aq.vocalSideSuppress,
                guideMelodyEnabled = aq.guideMelodyEnabled,
                karaokeSurroundEnabled = aq.karaokeSurroundEnabled,
                vocalBandLowHz = aq.vocalBandLowHz,
                vocalBandHighHz = aq.vocalBandHighHz,
                keySemitones = aq.keySemitones,
                playbackSpeed = aq.playbackSpeed,
                bitPerfectEnabled = aq.bitPerfectEnabled,
                outputSampleRate = outputSampleRate,
                onToggleNormalize = { aq.toggleNormalize() },
                onToggleCompressor = { aq.toggleCompressor() },
                onCompressorLevelChange = { v -> aq.applyCompressorLevel(v) },
                onToggleBandwidthExt = { aq.toggleBandwidthExt() },
                onBandwidthLevelChange = { v -> aq.setBandwidthLevel(v) },
                onToggleEnhancer = { aq.toggleEnhancer() },
                onEnhancerLevelChange = { v -> aq.applyEnhancerLevel(v) },
                onToggleEnhancerAuto = { aq.toggleEnhancerAuto() },
                onToggleSurround = { aq.toggleSurround() },
                onSurroundLevelChange = { v -> aq.applySurroundLevel(v) },
                onToggleAnalogAmp = { aq.toggleAnalogAmp() },
                onAnalogAmpLevelChange = { v -> aq.applyAnalogAmpLevel(v) },
                onToggleCassette = { aq.toggleCassette() },
                onCassetteLevelChange = { v -> aq.applyCassetteLevel(v) },
                onToggleVinylNoise = { aq.toggleVinylNoise() },
                onVinylNoiseLevelChange = { v -> aq.applyVinylNoiseLevel(v) },
                onTogglePitch432 = { aq.togglePitch432() },
                onToggleVocalCancel = { aq.toggleVocalCancel() },
                onVocalCancelLevelChange = { v -> aq.applyVocalCancelLevel(v) },
                onVocalCancelWidthChange = { v -> aq.applyVocalCancelWidth(v) },
                onVocalCancelMidBoostChange = { v -> aq.applyVocalCancelMidBoost(v) },
                onVocalSideSuppressChange = { v -> aq.applyVocalSideSuppress(v) },
                onToggleGuideMelody = { aq.applyGuideMelodyEnabled(!aq.guideMelodyEnabled) },
                onToggleKaraokeSurround = { aq.applyKaraokeSurroundEnabled(!aq.karaokeSurroundEnabled) },
                onVocalBandChange = { lo, hi -> aq.applyVocalBand(lo, hi) },
                onKeyMinus = { aq.keyMinus() },
                onKeyPlus = { aq.keyPlus() },
                onSpeedMinus = { aq.speedMinus() },
                onSpeedPlus = { aq.speedPlus() },
                onToggleBitPerfect = { aq.toggleBitPerfect() },
                modifier = Modifier.padding(top = 26.dp, bottom = 8.dp)
            )
        }
    }
}
