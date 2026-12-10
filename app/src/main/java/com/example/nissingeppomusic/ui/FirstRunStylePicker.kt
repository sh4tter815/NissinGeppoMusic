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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
 * 初回起動時の見た目選択（M516／M517でエリア別に変更）。エリア（ライブラリ／フォルダ／
 * 設定／ポップアップ）ごとに、円盤／リストのプレビューカードから個別に選ぶ。
 * 既定は全エリア円盤。「はじめる」で各エリアの UI の形へ個別に書き込む
 * （あとから設定でも画面ごとに変更できる）
 */
@Composable
fun FirstRunStylePickerScreen(
    accentColor: Color,
    fontFamily: FontFamily?,
    onChosen: (library: String, folder: String, settingsStyle: String, popup: String) -> Unit
) {
    var library by remember { mutableStateOf("disc") }
    var folder by remember { mutableStateOf("disc") }
    var settingsStyle by remember { mutableStateOf("disc") }
    var popup by remember { mutableStateOf("disc") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0F))
            .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "見た目のスタイルを選んでください",
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "画面ごとに円盤／リストを選べます。あとから設定でも変更できます",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.5.sp,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            StyleAreaSection(
                areaLabel = "ライブラリ",
                selected = library,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSelect = { library = it }
            )
            StyleAreaSection(
                areaLabel = "フォルダ",
                selected = folder,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSelect = { folder = it }
            )
            StyleAreaSection(
                areaLabel = "設定",
                selected = settingsStyle,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSelect = { settingsStyle = it }
            )
            StyleAreaSection(
                areaLabel = "ポップアップ",
                selected = popup,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSelect = { popup = it }
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(accentColor)
                .clickable { onChosen(library, folder, settingsStyle, popup) }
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

/** エリア1つ分の選択セクション: 見出し＋円盤／リストのプレビューカード2枚 */
@Composable
private fun StyleAreaSection(
    areaLabel: String,
    selected: String,
    accentColor: Color,
    fontFamily: FontFamily?,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = areaLabel,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StylePreviewCard(
                title = "円盤",
                selected = selected == "disc",
                accentColor = accentColor,
                fontFamily = fontFamily,
                onClick = { onSelect("disc") },
                modifier = Modifier.weight(1f)
            ) {
                DiscPreview(accentColor)
            }
            StylePreviewCard(
                title = "リスト",
                selected = selected == "list",
                accentColor = accentColor,
                fontFamily = fontFamily,
                onClick = { onSelect("list") },
                modifier = Modifier.weight(1f)
            ) {
                ListPreview(accentColor)
            }
        }
    }
}

@Composable
private fun StylePreviewCard(
    title: String,
    selected: Boolean,
    accentColor: Color,
    fontFamily: FontFamily?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accentColor.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.04f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accentColor else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.height(104.dp),
            contentAlignment = Alignment.Center
        ) {
            preview()
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = if (selected) accentColor else Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily
        )
    }
}

/** 円盤のプレビュー: リング状の項目ドット＋中央のレコード */
@Composable
private fun DiscPreview(accentColor: Color) {
    Canvas(modifier = Modifier.size(100.dp)) {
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
                drawCircle(color = accentColor, radius = 7.dp.toPx(), center = Offset(dx, dy))
            } else {
                drawCircle(color = Color.White.copy(alpha = 0.45f), radius = 4.5.dp.toPx(), center = Offset(dx, dy))
            }
        }
        drawCircle(color = accentColor.copy(alpha = 0.9f), radius = ringR * 0.36f, center = Offset(cx, cy))
        drawCircle(color = Color(0xFF0B0B0F), radius = ringR * 0.13f, center = Offset(cx, cy))
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(cx, cy))
    }
}

/** リストのプレビュー: ジャケット＋2行テキストの行を4つ */
@Composable
private fun ListPreview(accentColor: Color) {
    Column(
        modifier = Modifier.width(108.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (i in 0 until 4) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (i == 0) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .width(if (i == 0) 62.dp else 52.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (i == 0) accentColor.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.5f))
                    )
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                    )
                }
            }
        }
    }
}
