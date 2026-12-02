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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
 * 音質ダイアログ用: 信号の流れをギターのエフェクターボード風に図示する。
 * 実際の処理順（ボーカルキャンセル→帯域拡張→カセット→キー/速度→出力）に沿ってペダルを並べ、
 * DSPペダルはタップでON/OFFできる。ビットパーフェクト中は全ペダルをバイパス表示にする。
 */
@Composable
fun AudioChainBoard(
    vocalCancelEnabled: Boolean,
    vocalCancelLevel: Float,
    bandwidthExtEnabled: Boolean,
    bandwidthExtLevel: Float,
    cassetteEnabled: Boolean,
    cassetteLevel: Float,
    keySemitones: Int,
    playbackSpeed: Float,
    bitPerfectEnabled: Boolean,
    accentColor: Color,
    onToggleVocalCancel: () -> Unit,
    onToggleBandwidthExt: () -> Unit,
    onToggleCassette: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            // 入力ジャック
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(26.dp)
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                Spacer(Modifier.height(4.dp))
                Text("ソース", color = Color.White.copy(alpha = 0.6f), fontSize = 8.sp)
            }
            ChainLink()
            ChainPedal(
                label = "ボーカル\nキャンセル",
                value = "${(vocalCancelLevel * 100).toInt()}%",
                on = vocalCancelEnabled,
                accentColor = accentColor,
                modifier = Modifier.weight(1f),
                onClick = onToggleVocalCancel
            )
            ChainLink()
            ChainPedal(
                label = "帯域\n拡張",
                value = "${(bandwidthExtLevel * 100).toInt()}%",
                on = bandwidthExtEnabled,
                accentColor = accentColor,
                modifier = Modifier.weight(1f),
                onClick = onToggleBandwidthExt
            )
            ChainLink()
            ChainPedal(
                label = "カセット",
                value = "${(cassetteLevel * 100).toInt()}%",
                on = cassetteEnabled,
                accentColor = accentColor,
                modifier = Modifier.weight(1f),
                onClick = onToggleCassette
            )
            ChainLink()
            ChainPedal(
                label = "キー\n速度",
                value = "${when { keySemitones > 0 -> "+$keySemitones"; keySemitones < 0 -> "$keySemitones"; else -> "±0" }}\n${String.format("%.2f倍", playbackSpeed)}",
                on = keySemitones != 0 || playbackSpeed != 1.0f,
                accentColor = accentColor,
                modifier = Modifier.weight(1f),
                onClick = null
            )
            ChainLink()
            // 出力ジャック
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(26.dp)
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.9f)))
                Spacer(Modifier.height(4.dp))
                Text("出力", color = Color.White.copy(alpha = 0.6f), fontSize = 8.sp)
            }
        }
    }
}

/** ペダル同士をつなぐパッチケーブル風の線 */
@Composable
private fun ChainLink() {
    Box(Modifier.width(8.dp).height(2.dp).background(Color.White.copy(alpha = 0.35f)))
}

/** エフェクターのペダル1台分: LED＋名前＋値。onClick が null のペダルは表示専用 */
@Composable
private fun ChainPedal(
    label: String,
    value: String,
    on: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = if (on) 0.13f else 0.06f))
            .border(
                1.dp,
                if (on) accentColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(10.dp)
            )
            .then(if (onClick != null) Modifier.pressScale().clickable { onClick() } else Modifier)
            .padding(vertical = 7.dp, horizontal = 2.dp)
    ) {
        Box(
            Modifier.size(6.dp).clip(CircleShape)
                .background(if (on) accentColor else Color.White.copy(alpha = 0.25f))
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            color = if (on) Color.White else Color.White.copy(alpha = 0.55f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 11.sp
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = if (on) accentColor else Color.White.copy(alpha = 0.4f),
            fontSize = 8.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 10.sp
        )
    }
}
