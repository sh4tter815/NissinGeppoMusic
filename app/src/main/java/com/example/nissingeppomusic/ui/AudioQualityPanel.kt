package com.example.nissingeppomusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.ui.components.LucideDisc
import com.example.nissingeppomusic.ui.components.LucideEqual
import com.example.nissingeppomusic.ui.components.LucideChevronsDownUp
import com.example.nissingeppomusic.ui.components.LucideExpand
import com.example.nissingeppomusic.ui.components.LucideVolume2
import com.example.nissingeppomusic.ui.components.LucideFlame
import com.example.nissingeppomusic.ui.components.LucideCassetteTape
import com.example.nissingeppomusic.ui.components.LucideMoon
import com.example.nissingeppomusic.ui.components.LucideMicOff
import com.example.nissingeppomusic.ui.components.LucideSettings
import com.example.nissingeppomusic.ui.components.LucideBinary
import com.example.nissingeppomusic.ui.components.LucideMusic
import com.example.nissingeppomusic.ui.components.LucideTimer
import com.example.nissingeppomusic.ui.components.LucideDraw
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideMic
import com.example.nissingeppomusic.ui.components.LucideSparkles
import com.example.nissingeppomusic.ui.components.pressScale

/**
 * 音質ダイアログの中身。
 * 上段はジャンル別のエフェクターペダル（チェーン図）で、ペダル自体は英字名とアイコンだけを表示する。
 * 選択中ジャンルの日本語名はチェーン図の下に区切り線つきの見出しとして出し、
 * そのジャンルの項目だけを下のスクロールエリアに表示する（M276）。ビットパーフェクトは最下部に独立表示し、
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
    enhancerAutoCompressed: Boolean,
    surroundEnabled: Boolean,
    surroundLevel: Float,
    analogAmpEnabled: Boolean,
    analogAmpLevel: Float,
    cassetteEnabled: Boolean,
    cassetteLevel: Float,
    vinylNoiseEnabled: Boolean,
    vinylNoiseLevel: Float,
    pitch432Enabled: Boolean,
    vocalCancelEnabled: Boolean,
    vocalCancelLevel: Float,
    vocalCancelWidth: Float,
    vocalCancelMidBoost: Float,
    vocalSideSuppress: Float,
    guideMelodyEnabled: Boolean = false,
    karaokeSurroundEnabled: Boolean = true,
    vocalBandLowHz: Float,
    vocalBandHighHz: Float,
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
    onToggleEnhancerAuto: () -> Unit,
    onToggleSurround: () -> Unit,
    onSurroundLevelChange: (Float) -> Unit,
    onToggleAnalogAmp: () -> Unit,
    onAnalogAmpLevelChange: (Float) -> Unit,
    onToggleCassette: () -> Unit,
    onCassetteLevelChange: (Float) -> Unit,
    onToggleVinylNoise: () -> Unit,
    onVinylNoiseLevelChange: (Float) -> Unit,
    onTogglePitch432: () -> Unit,
    onToggleVocalCancel: () -> Unit,
    onVocalCancelLevelChange: (Float) -> Unit,
    onVocalCancelWidthChange: (Float) -> Unit,
    onVocalCancelMidBoostChange: (Float) -> Unit,
    onVocalSideSuppressChange: (Float) -> Unit,
    onToggleGuideMelody: () -> Unit = {},
    onToggleKaraokeSurround: () -> Unit = {},
    onVocalBandChange: (Float, Float) -> Unit,
    onKeyMinus: () -> Unit,
    onKeyPlus: () -> Unit,
    onSpeedMinus: () -> Unit,
    onSpeedPlus: () -> Unit,
    onToggleBitPerfect: () -> Unit,
    externalPlayback: Boolean = false,
    initialCategory: Int = 0,
    modifier: Modifier = Modifier
) {
    var category by remember { mutableIntStateOf(initialCategory) }
    Box(modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().then(if (externalPlayback) Modifier.graphicsLayer { alpha = 0.35f } else Modifier)) {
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
                ChainJack(label = "Source", dotColor = Color.White.copy(alpha = 0.85f))
                ChainLink()
                CategoryPedal(
                    english = "Dynamics",
                    icon = LucideAudioLinesIcon,
                    anyOn = normalizeEnabled || compressorEnabled,
                    selected = category == 0,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f)
                ) { category = 0 }
                ChainLink()
                CategoryPedal(
                    english = "Hi-Fi",
                    icon = LucideSparkles,
                    anyOn = enhancerEnabled || bandwidthExtEnabled || surroundEnabled,
                    selected = category == 1,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f)
                ) { category = 1 }
                ChainLink()
                CategoryPedal(
                    english = "Lo-Fi",
                    icon = LucideDisc,
                    anyOn = analogAmpEnabled || cassetteEnabled || pitch432Enabled || vinylNoiseEnabled,
                    selected = category == 2,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f)
                ) { category = 2 }
                ChainLink()
                CategoryPedal(
                    english = "Karaoke",
                    icon = LucideMic,
                    anyOn = vocalCancelEnabled || keySemitones != 0 || playbackSpeed != 1.0f,
                    selected = category == 3,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f)
                ) { category = 3 }
                ChainLink(arrow = true)
                ChainJack(label = "Output", dotColor = accentColor.copy(alpha = 0.9f))
            }
            // 選択中ジャンルの日本語名を、区切り線つきの見出しとして出す（M276）
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().then(
                    if (bitPerfectEnabled) Modifier.graphicsLayer { alpha = 0.35f } else Modifier
                )
            ) {
                Box(Modifier.weight(1f).height(2.dp).background(Color.White.copy(alpha = 0.8f)))
                Text(
                    text = "  " + listOf("音量調整", "高音質化", "アナログ", "カラオケ")[category] + "  ",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(Modifier.weight(1f).height(2.dp).background(Color.White.copy(alpha = 0.8f)))
            }
            Spacer(Modifier.height(10.dp))
            // チェーン図は上の固定部に残し、設定項目だけをこの中でスクロールさせる（M272）
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            when (category) {
                0 -> {
                    EffectToggleRow("ノーマライズ", normalizeEnabled, accentColor, onToggleNormalize, desc = "曲ごとの音量差を整えます", icon = LucideEqual)
                    EffectToggleRow("コンプレッサー", compressorEnabled, accentColor, onToggleCompressor, desc = "曲中の音量差を整えます", icon = LucideChevronsDownUp)
                    EffectLevelSlider("強さ", compressorLevel, compressorEnabled, onCompressorLevelChange, accentColor)
                }
                1 -> {
                    EffectToggleRow("エンハンサー", enhancerEnabled, accentColor, onToggleEnhancer, desc = "音にメリハリを足します", icon = LucideSparkles)
                    EffectLevelSlider("強さ", enhancerLevel, enhancerEnabled, onEnhancerLevelChange, accentColor)
                    EffectToggleRow("300kbps以下の圧縮音源で自動で有効化", enhancerAutoCompressed, accentColor, onToggleEnhancerAuto, desc = "圧縮音源では自動でONにします")
                    EffectToggleRow("帯域拡張（DSP）", bandwidthExtEnabled, accentColor, onToggleBandwidthExt, desc = "失われた高音を補います", icon = LucideExpand)
                    EffectLevelSlider("強さ", bandwidthExtLevel, bandwidthExtEnabled, onBandwidthLevelChange, accentColor)
                    EffectToggleRow("サラウンド", surroundEnabled, accentColor, onToggleSurround, desc = "音の広がりを足します", icon = LucideVolume2)
                    EffectLevelSlider("広がり", surroundLevel, surroundEnabled, onSurroundLevelChange, accentColor)
                }
                2 -> {
                    EffectToggleRow("アナログアンプ", analogAmpEnabled, accentColor, onToggleAnalogAmp, desc = "低音を丸く温かくします", icon = LucideFlame)
                    EffectLevelSlider("強さ", analogAmpLevel, analogAmpEnabled, onAnalogAmpLevelChange, accentColor)
                    EffectToggleRow("カセットモード", cassetteEnabled, accentColor, onToggleCassette, desc = "テープの劣化と揺れを再現します", icon = LucideCassetteTape)
                    EffectLevelSlider("劣化ぐあい", cassetteLevel, cassetteEnabled, onCassetteLevelChange, accentColor)
                    EffectToggleRow("432Hzモード", pitch432Enabled, accentColor, onTogglePitch432, desc = "落ち着くのに効果的な低い音にします", icon = LucideMoon)
                    EffectToggleRow("レコードノイズ", vinylNoiseEnabled, accentColor, onToggleVinylNoise, desc = "レコードの針ノイズを足します", icon = LucideDisc)
                    EffectLevelSlider("ノイズ量", vinylNoiseLevel, vinylNoiseEnabled, onVinylNoiseLevelChange, accentColor)
                }
                else -> {
                    KaraokeCategoryControls(
                        vocalCancelEnabled = vocalCancelEnabled,
                        onToggleVocalCancel = onToggleVocalCancel,
                        vocalCancelLevel = vocalCancelLevel,
                        onVocalCancelLevelChange = onVocalCancelLevelChange,
                        vocalCancelWidth = vocalCancelWidth,
                        onVocalCancelWidthChange = onVocalCancelWidthChange,
                        vocalCancelMidBoost = vocalCancelMidBoost,
                        vocalSideSuppress = vocalSideSuppress,
                        onVocalCancelMidBoostChange = onVocalCancelMidBoostChange,
                        onVocalSideSuppressChange = onVocalSideSuppressChange,
                        guideMelodyEnabled = guideMelodyEnabled,
                        onToggleGuideMelody = onToggleGuideMelody,
                        karaokeSurroundEnabled = karaokeSurroundEnabled,
                        onToggleKaraokeSurround = onToggleKaraokeSurround,
                        surroundLevel = surroundLevel,
                        onSurroundLevelChange = onSurroundLevelChange,
                        vocalBandLowHz = vocalBandLowHz,
                        vocalBandHighHz = vocalBandHighHz,
                        onVocalBandChange = onVocalBandChange,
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
            }
            // ビットパーフェクトはスクロールエリアの外に出し、区切り線つきで画面下部に常時固定する
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.8f)))
            Spacer(Modifier.height(10.dp))
            EffectToggleRow("ビットパーフェクト", bitPerfectEnabled, accentColor, onToggleBitPerfect, desc = "加工せず元の音で出します", icon = LucideBinary)
            if (bitPerfectEnabled) {
                Text(
                    if (outputSampleRate > 0) "出力サンプルレート: ${outputSampleRate} Hz（DSP全バイパス中）" else "DSP全バイパス中",
                    color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp
                )
            }
        }
        if (externalPlayback) {
            // 外部アプリ再生中は音質エフェクトが効かないため、操作を受け付けず理由を表示する
            Box(
                Modifier
                    .matchParentSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            )
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "外部アプリで再生中のため使用できません",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "音質エフェクトは、このアプリで再生している曲にだけ効きます",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** 入力／出力ジャック */
@Composable
private fun ChainJack(label: String, dotColor: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 13.dp).width(20.dp)
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(dotColor))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 7.sp, maxLines = 1, softWrap = false)
    }
}

/** ペダル同士をつなぐ接続。間は普通の線で、出力の所だけ矢印にする（M279） */
@Composable
private fun ChainLink(arrow: Boolean = false) {
    if (!arrow) {
        Box(Modifier.padding(top = 13.dp).width(5.dp).height(2.dp).background(Color.White.copy(alpha = 0.35f)))
        return
    }
    Canvas(Modifier.padding(top = 13.dp).width(9.dp).height(10.dp)) {
        val color = Color.White.copy(alpha = 0.55f)
        val midY = size.height / 2f
        val sw = 2.dp.toPx()
        drawLine(color, Offset(0f, midY), Offset(size.width, midY), strokeWidth = sw)
        val ah = 3.5.dp.toPx()
        drawLine(color, Offset(size.width - ah, midY - ah), Offset(size.width, midY), strokeWidth = sw)
        drawLine(color, Offset(size.width - ah, midY + ah), Offset(size.width, midY), strokeWidth = sw)
    }
}

/** Dynamics ペダル用アイコン（Lucide "audio-lines" のパスデータ） */
private val LucideAudioLinesIcon = LucideDraw(
    listOf("M2 10v3", "M6 6v11", "M10 3v18", "M14 8v7", "M18 5v13", "M22 10v3")
)

/** ジャンルペダル: LED＋英字名とアイコンだけを表示する（日本語名は下の見出しに出す、M276）。タップで選択 */
@Composable
private fun CategoryPedal(
    english: String,
    icon: LucideDraw,
    anyOn: Boolean,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // 選択中のペダルの上に小さな▽を出して、どれを選んでいるか分かりやすくする
        Box(Modifier.height(13.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Text("▽", color = accentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = if (selected) 0.16f else if (anyOn) 0.11f else 0.05f))
                .border(
                    if (selected) 2.dp else 1.dp,
                    if (selected) accentColor else if (anyOn) accentColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f),
                    RoundedCornerShape(12.dp)
                )
                .pressScale().clickable { onClick() }
                .padding(vertical = 9.dp, horizontal = 2.dp)
        ) {
            Box(
                Modifier.size(7.dp).clip(CircleShape)
                    .background(if (anyOn) accentColor else Color.White.copy(alpha = 0.25f))
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = english,
                color = if (selected || anyOn) accentColor else Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(Modifier.height(6.dp))
            LucideIcon(
                icon = icon,
                size = 22.dp,
                color = if (selected || anyOn) accentColor else Color.White.copy(alpha = 0.5f)
            )
        }
    }
}

/** 項目の ON/OFF 行（行全体がタップ対象）。desc はラベルの下に出す超短い説明文 */
@Composable
private fun EffectToggleRow(
    label: String,
    on: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    desc: String? = null,
    // エフェクター本体の行だけアイコンを付ける（内部のオプション行と見分けられるように、M288）
    icon: LucideDraw? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            LucideIcon(icon, size = 22.dp, color = if (on) accentColor else Color.White.copy(alpha = 0.85f))
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, color = Color.White, fontSize = 15.sp)
            if (desc != null) {
                Text(desc, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
            }
        }
        Switch(
            checked = on,
            onCheckedChange = { onClick() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.25f),
                checkedBorderColor = accentColor,
                uncheckedBorderColor = Color.White.copy(alpha = 0.35f)
            )
        )
    }
}

/** 項目の強さスライダー。エフェクトOFFでも先に調整できるよう常に操作可能にしておく（M276） */
@Composable
private fun EffectLevelSlider(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    accentColor: Color
) {
    Text(label, color = Color.White.copy(alpha = if (enabled) 0.7f else 0.45f), fontSize = 12.sp)
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = 0f..1f,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
            disabledThumbColor = Color.White.copy(alpha = 0.35f),
            disabledActiveTrackColor = Color.White.copy(alpha = 0.35f),
            disabledInactiveTrackColor = Color.White.copy(alpha = 0.12f)
        )
    )
}

/** ボーカル帯域の2つまみスライダー（対数スケール 100Hz〜10kHz、M322）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BandRangeRow(
    lowHz: Float,
    highHz: Float,
    enabled: Boolean,
    onChange: (Float, Float) -> Unit,
    accentColor: Color
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("ボーカル帯域", color = Color.White.copy(alpha = if (enabled) 0.7f else 0.45f), fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(
            "${formatBandHz(lowHz)} 〜 ${formatBandHz(highHz)}",
            color = Color.White.copy(alpha = if (enabled) 0.9f else 0.5f),
            fontSize = 12.sp
        )
    }
    RangeSlider(
        value = hzToBandPos(lowHz)..hzToBandPos(highHz),
        onValueChange = { range ->
            var lo = bandPosToHz(range.start)
            var hi = bandPosToHz(range.endInclusive)
            if (hi < lo * 1.5f) hi = lo * 1.5f
            if (lo > hi / 1.5f) lo = hi / 1.5f
            onChange(lo.coerceIn(100f, 10000f), hi.coerceIn(100f, 10000f))
        },
        valueRange = 0f..1f,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
            disabledThumbColor = Color.White.copy(alpha = 0.35f),
            disabledActiveTrackColor = Color.White.copy(alpha = 0.35f),
            disabledInactiveTrackColor = Color.White.copy(alpha = 0.12f)
        )
    )
}

private fun hzToBandPos(hz: Float): Float =
    (kotlin.math.ln(hz.coerceIn(100f, 10000f) / 100f) / kotlin.math.ln(100f)).toFloat()

private fun bandPosToHz(pos: Float): Float =
    100f * Math.pow(100.0, pos.coerceIn(0f, 1f).toDouble()).toFloat()

private fun formatBandHz(hz: Float): String =
    if (hz < 1000f) "${hz.toInt()}Hz"
    else String.format(java.util.Locale.US, "%.1fkHz", hz / 1000f)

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
        LucideIcon(LucideMusic, size = 18.dp, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.width(4.dp))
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
        LucideIcon(LucideTimer, size = 18.dp, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.width(4.dp))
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

/**
 * カラオケカテゴリの操作一式（M325で共通化）。
 * 音質ページと歌詞ページのカラオケパネルで共用する。ここへ行を足せば両方に反映される。
 */
@Composable
fun KaraokeCategoryControls(
    vocalCancelEnabled: Boolean,
    onToggleVocalCancel: () -> Unit,
    vocalCancelLevel: Float,
    onVocalCancelLevelChange: (Float) -> Unit,
    vocalCancelWidth: Float,
    onVocalCancelWidthChange: (Float) -> Unit,
    vocalCancelMidBoost: Float,
    onVocalCancelMidBoostChange: (Float) -> Unit,
    vocalSideSuppress: Float = 0f,
    onVocalSideSuppressChange: (Float) -> Unit = {},
    compact: Boolean = false,
    onOpenDetailSettings: (() -> Unit)? = null,
    guideMelodyEnabled: Boolean = false,
    karaokeSurroundEnabled: Boolean = true,
    onToggleGuideMelody: () -> Unit = {},
    onToggleKaraokeSurround: () -> Unit = {},
    surroundLevel: Float = 0.5f,
    onSurroundLevelChange: (Float) -> Unit = {},
    vocalBandLowHz: Float,
    vocalBandHighHz: Float,
    onVocalBandChange: (Float, Float) -> Unit,
    keySemitones: Int,
    playbackSpeed: Float,
    bitPerfectEnabled: Boolean,
    accentColor: Color,
    onKeyMinus: () -> Unit,
    onKeyPlus: () -> Unit,
    onSpeedMinus: () -> Unit,
    onSpeedPlus: () -> Unit
) {
    EffectToggleRow("ボーカルキャンセル", vocalCancelEnabled, accentColor, onToggleVocalCancel, desc = "歌声を消してカラオケ風にします", icon = LucideMicOff)
    if (!compact) {
        EffectToggleRow("カラオケ時サラウンド", karaokeSurroundEnabled, accentColor, onToggleKaraokeSurround, desc = "ボーカルキャンセル中は、サラウンドを内部で自動オンにします（強さはサラウンドの「広がり」と共用）", icon = LucideVolume2)
        EffectLevelSlider("広がり", surroundLevel, karaokeSurroundEnabled, onSurroundLevelChange, accentColor)
        EffectLevelSlider("強さ", vocalCancelLevel, vocalCancelEnabled, onVocalCancelLevelChange, accentColor)
        EffectLevelSlider("センター幅", vocalCancelWidth, vocalCancelEnabled, onVocalCancelWidthChange, accentColor)
        EffectLevelSlider("中域ブースト", vocalCancelMidBoost, vocalCancelEnabled, onVocalCancelMidBoostChange, accentColor)
        EffectLevelSlider("サイド抑制", vocalSideSuppress, vocalCancelEnabled, onVocalSideSuppressChange, accentColor)
        EffectToggleRow(
            "ガイドメロディ表示", guideMelodyEnabled, accentColor, onToggleGuideMelody,
            desc = "消した声の音程を歌詞ページに表示", icon = LucideMusic
        )
        BandRangeRow(vocalBandLowHz, vocalBandHighHz, vocalCancelEnabled, onVocalBandChange, accentColor)
    }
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
