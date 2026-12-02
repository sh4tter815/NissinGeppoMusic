package com.example.nissingeppomusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.ui.components.pressScale

/**
 * 音質ダイアログの中身。
 * 上段はジャンル別のエフェクターペダル（音量調整／高音質化／アナログ／カラオケ）で、
 * ペダル下にそのジャンルの項目と ON/OFF（●/○）を小さく出す。
 * 選択中ジャンルの項目だけを下のエリアに表示する。ビットパーフェクトは最下部に独立表示し、
 * ON の間はペダル列をバイパス表示（減光）にする。
 */
@Composable
fun AudioQualityPanel(
    accentColor: Color,
    normalizeEnabled: Boolean,
    compressorEnabled: Boolean,
    compressorLevel: Float,
    bandwidthExtEnabled: Boolean,
    bandwidthExtLevel: Float,
    enhancerEnabled: Boolean,
    enhancerLevel: Float,
    analogAmpEnabled: Boolean,
    analogAmpLevel: Float,
    cassetteEnabled: Boolean,
    cassetteLevel: Float,
    vocalCancelEnabled: Boolean,
    vocalCancelLevel: Float,
    keySemitones: Int,
    playbackSpeed: Float,
    bitPerfectEnabled: Boolean,
    outputSampleRate: Int,
    onToggleNormalize: () -> Unit,
    onToggleCompressor: () -> Unit,
    onCompressorLevelChange: (Float) -> Unit,
    onToggleBandwidthExt: () -> Unit,
    onBandwidthLevelChange: (Float) -> Unit,
    onToggleEnhancer: () -> Unit,
    onEnhancerLevelChange: (Float) -> Unit,
    onToggleAnalogAmp: () -> Unit,
    onAnalogAmpLevelChange: (Float) -> Unit,
    onToggleCassette: () -> Unit,
    onCassetteLevelChange: (Float) -> Unit,
    onToggleVocalCancel: () -> Unit,
    onVocalCancelLevelChange: (Float) -> Unit,
    onKeyMinus: () -> Unit,
    onKeyPlus: () -> Unit,
    onSpeedMinus: () -> Unit,
    onSpeedPlus: () -> Unit,
    onToggleBitPerfect: () -> Unit,
    modifier: Modifier = Modifier
) {
    var category by remember { mutableIntStateOf(0) }
    Column(modifier = modifier.fillMaxWidth()) {
        if (bitPerfectEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            ) {
                Box(Modifier.weight(1f).height(2.dp).background(accentColor.copy(alpha = 0.8f)))
                Text(
                    text = " バイパス中 ",
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(Modifier.weight(1f).height(2.dp).background(accentColor.copy(alpha = 0.8f)))
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().then(
                if (bitPerfectEnabled) Modifier.graphicsLayer { alpha = 0.35f } else Modifier
            )
        ) {
            ChainJack(label = "ソース", dotColor = Color.White.copy(alpha = 0.85f))
            ChainLink()
            CategoryPedal(
                label = "音量調整",
                items = listOf("ノーマライズ" to normalizeEnabled, "コンプレッサー" to compressorEnabled),
                anyOn = normalizeEnabled || compressorEnabled,
                selected = category == 0,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { category = 0 }
            ChainLink()
            CategoryPedal(
                label = "高音質化",
                items = listOf("エンハンサー" to enhancerEnabled, "帯域拡張" to bandwidthExtEnabled),
                anyOn = enhancerEnabled || bandwidthExtEnabled,
                selected = category == 1,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { category = 1 }
            ChainLink()
            CategoryPedal(
                label = "アナログ",
                items = listOf("アナログアンプ" to analogAmpEnabled, "カセット" to cassetteEnabled),
                anyOn = analogAmpEnabled || cassetteEnabled,
                selected = category == 2,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { category = 2 }
            ChainLink()
            CategoryPedal(
                label = "カラオケ",
                items = listOf(
                    "ボーカルキャンセル" to vocalCancelEnabled,
                    "キー変更" to (keySemitones != 0),
                    "スピード変更" to (playbackSpeed != 1.0f)
                ),
                anyOn = vocalCancelEnabled || keySemitones != 0 || playbackSpeed != 1.0f,
                selected = category == 3,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { category = 3 }
            ChainLink()
            ChainJack(label = "出力", dotColor = accentColor.copy(alpha = 0.9f))
        }
        Spacer(Modifier.height(10.dp))
        when (category) {
            0 -> {
                EffectToggleRow("ノーマライズ", normalizeEnabled, accentColor, onToggleNormalize)
                EffectToggleRow("コンプレッサー", compressorEnabled, accentColor, onToggleCompressor)
                EffectLevelSlider("強さ", compressorLevel, compressorEnabled, onCompressorLevelChange, accentColor)
            }
            1 -> {
                EffectToggleRow("エンハンサー", enhancerEnabled, accentColor, onToggleEnhancer)
                EffectLevelSlider("強さ", enhancerLevel, enhancerEnabled, onEnhancerLevelChange, accentColor)
                EffectToggleRow("帯域拡張（DSP）", bandwidthExtEnabled, accentColor, onToggleBandwidthExt)
                EffectLevelSlider("強さ", bandwidthExtLevel, bandwidthExtEnabled, onBandwidthLevelChange, accentColor)
            }
            2 -> {
                EffectToggleRow("アナログアンプ", analogAmpEnabled, accentColor, onToggleAnalogAmp)
                EffectLevelSlider("強さ", analogAmpLevel, analogAmpEnabled, onAnalogAmpLevelChange, accentColor)
                EffectToggleRow("カセットモード", cassetteEnabled, accentColor, onToggleCassette)
                EffectLevelSlider("劣化ぐあい", cassetteLevel, cassetteEnabled, onCassetteLevelChange, accentColor)
            }
            else -> {
                EffectToggleRow("ボーカルキャンセル", vocalCancelEnabled, accentColor, onToggleVocalCancel)
                EffectLevelSlider("強さ", vocalCancelLevel, vocalCancelEnabled, onVocalCancelLevelChange, accentColor)
                KeySpeedRow(
                    keySemitones = keySemitones,
                    playbackSpeed = playbackSpeed,
                    bitPerfectEnabled = bitPerfectEnabled,
                    accentColor = accentColor,
                    onKeyMinus = onKeyMinus,
                    onKeyPlus = onKeyPlus,
                    onSpeedMinus = onSpeedMinus,
                    onSpeedPlus = onSpeedPlus
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        EffectToggleRow("ビットパーフェクト", bitPerfectEnabled, accentColor, onToggleBitPerfect)
        if (bitPerfectEnabled) {
            Text(
                if (outputSampleRate > 0) "出力サンプルレート: ${outputSampleRate} Hz（DSP全バイパス中）" else "DSP全バイパス中",
                color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp
            )
        }
    }
}

/** 入力／出力ジャック */
@Composable
private fun ChainJack(label: String, dotColor: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(26.dp)
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(dotColor))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 8.sp)
    }
}

/** ペダル同士をつなぐパッチケーブル風の線 */
@Composable
private fun ChainLink() {
    Box(Modifier.width(8.dp).height(2.dp).background(Color.White.copy(alpha = 0.35f)))
}

/** ジャンルペダル: LED＋ジャンル名＋項目リスト（●=ON／○=OFF）。タップで選択 */
@Composable
private fun CategoryPedal(
    label: String,
    items: List<Pair<String, Boolean>>,
    anyOn: Boolean,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = if (selected) 0.16f else if (anyOn) 0.11f else 0.05f))
            .border(
                1.dp,
                if (selected) accentColor else if (anyOn) accentColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(10.dp)
            )
            .pressScale().clickable { onClick() }
            .padding(vertical = 7.dp, horizontal = 2.dp)
    ) {
        Box(
            Modifier.size(6.dp).clip(CircleShape)
                .background(if (anyOn) accentColor else Color.White.copy(alpha = 0.25f))
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            color = if (selected || anyOn) Color.White else Color.White.copy(alpha = 0.6f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        items.forEach { (name, on) ->
            Text(
                text = (if (on) "●" else "○") + name,
                color = if (on) accentColor else Color.White.copy(alpha = 0.45f),
                fontSize = 7.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 9.5.sp,
                maxLines = 1
            )
        }
    }
}

/** 項目の ON/OFF 行（行全体がタップ対象） */
@Composable
private fun EffectToggleRow(
    label: String,
    on: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(
            if (on) "ON" else "OFF",
            color = if (on) accentColor else Color.White.copy(alpha = 0.5f),
            fontSize = 14.sp, fontWeight = FontWeight.Bold
        )
    }
}

/** 項目の強さスライダー */
@Composable
private fun EffectLevelSlider(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    accentColor: Color
) {
    Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = 0f..1f,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
        )
    )
}

/** キーとスピードのステッパー（同じ高さに横並び） */
@Composable
private fun KeySpeedRow(
    keySemitones: Int,
    playbackSpeed: Float,
    bitPerfectEnabled: Boolean,
    accentColor: Color,
    onKeyMinus: () -> Unit,
    onKeyPlus: () -> Unit,
    onSpeedMinus: () -> Unit,
    onSpeedPlus: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("キー", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        Spacer(Modifier.width(5.dp))
        StepperButton("♭", enabled = !bitPerfectEnabled && keySemitones > -6, onClick = onKeyMinus)
        Spacer(Modifier.width(5.dp))
        Text(
            when { keySemitones > 0 -> "+$keySemitones"; keySemitones < 0 -> "$keySemitones"; else -> "±0" },
            color = accentColor, fontSize = 15.sp, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(5.dp))
        StepperButton("♯", enabled = !bitPerfectEnabled && keySemitones < 6, onClick = onKeyPlus)
        Spacer(Modifier.width(8.dp))
        Text("スピード", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        Spacer(Modifier.width(5.dp))
        StepperButton("−", enabled = !bitPerfectEnabled && playbackSpeed > 0.5f, onClick = onSpeedMinus)
        Spacer(Modifier.width(5.dp))
        Text(String.format("%.2f倍", playbackSpeed), color = accentColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(5.dp))
        StepperButton("+", enabled = !bitPerfectEnabled && playbackSpeed < 1.5f, onClick = onSpeedPlus)
    }
}

/** 丸いステッパーボタン */
@Composable
private fun StepperButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))
            .pressScale().clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
