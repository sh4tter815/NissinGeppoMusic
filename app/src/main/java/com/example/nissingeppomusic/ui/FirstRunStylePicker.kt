package com.example.nissingeppomusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/**
 * 初回起動時の見た目選択（M516）。円盤／リストのプレビューカードを並べ、
 * タップで選んで「はじめる」で確定する。選んだ値は全エリア（ライブラリ／フォルダ／
 * 設定／ポップアップ）の UI の形へ一括で書き込まれる（あとから設定で個別に変更できる）
 */
@Composable
fun FirstRunStylePickerScreen(
    accentColor: Color,
    fontFamily: FontFamily?,
    onChosen: (String) -> Unit
) {
    var selected by remember { mutableStateOf("disc") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0F))
            .padding(start = 24.dp, end = 24.dp, top = 72.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "どちらの見た目で始める？",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "あとから設定で、画面ごとに変更できます",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(36.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StylePreviewCard(
                title = "円盤",
                desc = "回して選ぶスタイル",
                selected = selected == "disc",
                accentColor = accentColor,
                fontFamily = fontFamily,
                onClick = { selected = "disc" },
                modifier = Modifier.weight(1f)
            ) {
                DiscPreview(accentColor)
            }
            StylePreviewCard(
                title = "リスト",
                desc = "一覧でサッと選ぶスタイル",
                selected = selected == "list",
                accentColor = accentColor,
                fontFamily = fontFamily,
                onClick = { selected = "list" },
                modifier = Modifier.weight(1f)
            ) {
                ListPreview(accentColor)
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(accentColor)
                .clickable { onChosen(selected) }
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "この見た目ではじめる",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
        }
    }
}

@Composable
private fun StylePreviewCard(
    title: String,
    desc: String,
    selected: Boolean,
    accentColor: Color,
    fontFamily: FontFamily?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) accentColor.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.04f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accentColor else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            preview()
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            color = if (selected) accentColor else Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = desc,
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 11.5.sp,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )
    }
}

/** 円盤のプレビュー: リング状の項目ドット＋中央のレコード */
@Composable
private fun DiscPreview(accentColor: Color) {
    Canvas(modifier = Modifier.size(150.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val ringR = size.minDimension / 2f * 0.94f
        drawCircle(
            color = accentColor.copy(alpha = 0.45f),
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )
        val dotOrbit = ringR * 0.80f
        for (i in 0 until 8) {
            val ang = Math.toRadians((-90 + i * 45).toDouble())
            val dx = cx + (cos(ang) * dotOrbit).toFloat()
            val dy = cy + (sin(ang) * dotOrbit).toFloat()
            if (i == 0) {
                drawCircle(color = accentColor, radius = 9.dp.toPx(), center = Offset(dx, dy))
            } else {
                drawCircle(color = Color.White.copy(alpha = 0.45f), radius = 5.5.dp.toPx(), center = Offset(dx, dy))
            }
        }
        drawCircle(color = accentColor.copy(alpha = 0.9f), radius = ringR * 0.36f, center = Offset(cx, cy))
        drawCircle(color = Color(0xFF0B0B0F), radius = ringR * 0.13f, center = Offset(cx, cy))
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 2.5.dp.toPx(), center = Offset(cx, cy))
    }
}

/** リストのプレビュー: ジャケット＋2行テキストの行を4つ */
@Composable
private fun ListPreview(accentColor: Color) {
    Column(
        modifier = Modifier.width(132.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (i in 0 until 4) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (i == 0) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f))
                )
                Spacer(modifier = Modifier.width(9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .width(if (i == 0) 78.dp else 64.dp)
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(if (i == 0) accentColor.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.5f))
                    )
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                    )
                }
            }
        }
    }
}
