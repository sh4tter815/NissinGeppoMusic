package com.example.nissingeppomusic.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.ui.components.DiscGlyph
import com.example.nissingeppomusic.ui.components.DiscMiniSwitch
import kotlinx.coroutines.delay

/**
 * リスト式の設定画面（M513。UIの形=リスト式のとき、2円ナビの代わりに出す）。
 * 状態（階層・フォーカス・選択）は円盤版と共有し、ここは表示とタップの配線だけを持つ。
 * 行タップ=円盤の leftEntryClick、子タップ=右円の子クリック、選択肢タップ= onSelect、
 * スライダー= SimpleTickSlider（円盤版 DiscValueWheel と同じ部品体系）で保存する
 */
@Composable
fun SettingsListBody(
    currentList: List<SettingNode>,
    focusedNode: SettingNode?,
    currentItem: SettingItem?,
    focusId: String?,
    showBack: Boolean,
    accentColor: Color,
    onRowClick: (Int) -> Unit,
    onBackClick: () -> Unit,
    onChildClick: (SettingNode) -> Unit,
    onChoiceClick: (SettingChoice) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier) {
        if (showBack) {
            item(key = "__back") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onBackClick() }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(30.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        DiscGlyph("back", accentColor)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "戻る",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }
        }
        itemsIndexed(currentList, key = { _, n -> "n-" + n.id }) { idx, node ->
            SettingsListNodeRow(
                node = node,
                focused = node.id == focusId,
                accentColor = accentColor,
                onClick = { onRowClick(idx) }
            )
        }
        val fNode = focusedNode
        if (fNode != null && fNode.item == null && fNode.children.isNotEmpty()) {
            item(key = "__detail-head") {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.18f))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = fNode.label,
                        color = accentColor,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
            items(fNode.children, key = { "c-" + it.id }) { child ->
                SettingsListNodeRow(
                    node = child,
                    focused = false,
                    accentColor = accentColor,
                    onClick = { onChildClick(child) }
                )
            }
        }
        val item = currentItem
        if (item != null && item.choices.isNotEmpty()) {
            item(key = "__choices-head") {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.18f))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = item.label,
                        color = accentColor,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
            items(item.choices, key = { "ch-" + it.id }) { choice ->
                SettingsListChoiceRow(
                    choice = choice,
                    itemGlyph = item.glyph,
                    accentColor = accentColor,
                    onClick = { onChoiceClick(choice) }
                )
            }
        }
        if (item != null && item.slider != null) {
            item(key = "__slider-" + item.id) {
                SettingsListSliderRow(
                    item = item,
                    accentColor = accentColor
                )
            }
        }
    }
}

@Composable
private fun SettingsListNodeRow(
    node: SettingNode,
    focused: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val item = node.item
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) accentColor.copy(alpha = 0.16f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            if (node.catIcon) {
                SettingsCategoryIcon(kind = node.id, accentColor = accentColor)
            } else {
                DiscGlyph(node.glyph ?: item?.glyph ?: "toggle", accentColor)
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = node.label,
                color = if (focused) accentColor else Color.White,
                fontSize = 14.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val desc = item?.desc?.ifBlank { null } ?: node.desc.ifBlank { null }
            if (desc != null) {
                Text(
                    text = desc,
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (item != null && item.onToggle != null) {
            DiscMiniSwitch(item.valueText == "オン", accentColor)
        } else if (item != null && item.valueText.isNotBlank()) {
            Text(
                text = item.valueText,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsListChoiceRow(
    choice: SettingChoice,
    itemGlyph: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (choice.checked) accentColor.copy(alpha = 0.16f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            val cHex = choice.colorHex
            val cFont = choice.fontSample
            val cIllo = choice.illo
            when {
                choice.id == "on" || choice.id == "off" -> DiscMiniSwitch(choice.id == "on", accentColor)
                cHex != null -> Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(parseHexColor(cHex))
                )
                cFont != null -> Text("あ", fontFamily = cFont, color = Color.White, fontSize = 19.sp)
                cIllo != null -> Box(modifier = Modifier.graphicsLayer { scaleX = 0.78f; scaleY = 0.78f }) {
                    ChoiceIllustration(cIllo, accentColor, choice.checked)
                }
                else -> DiscGlyph(itemGlyph, accentColor)
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = choice.label,
            color = if (choice.checked) accentColor else Color.White,
            fontSize = 14.sp,
            fontWeight = if (choice.checked) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (choice.checked) {
            Text(
                text = "✓",
                color = accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SettingsListSliderRow(
    item: SettingItem,
    accentColor: Color
) {
    val slider = item.slider ?: return
    var localVal by remember(item.id) { mutableFloatStateOf(slider.value) }
    LaunchedEffect(localVal) {
        delay(350)
        if (localVal != slider.value) slider.onSave(localVal)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = item.label,
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = slider.format(localVal),
                color = accentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        SimpleTickSlider(
            value = localVal,
            onValueChange = { localVal = it },
            valueRange = slider.range,
            steps = slider.steps,
            accentColor = accentColor
        )
    }
}
