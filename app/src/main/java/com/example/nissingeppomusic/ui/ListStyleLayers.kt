package com.example.nissingeppomusic.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.ui.components.DiscEntry
import com.example.nissingeppomusic.ui.components.DiscItem

/**
 * リスト式の曲一覧（M511。UIの形=リスト式のとき、ライブラリの右円盤の代わりに出す）。
 * 円盤と同じ DiscItem 列を使い、索引行は見出しとして描く。
 * タップ=円盤でフォーカス中をタップしたときと同じ動作、長押し=円盤の長押しと同じ動作（呼び出し側が配線）。
 * 索引円で選んだ文字へは jumpChar 経由でスクロールする（円盤の索引連動と同じ対象計算）。
 */
@Composable
fun TrackListColumn(
    items: List<DiscItem>,
    jumpChar: String?,
    jumpEnabled: Boolean,
    groupOf: (AppInfo) -> String,
    playingKey: String?,
    accentColor: Color,
    onItemClick: (AppInfo) -> Unit,
    onItemLongClick: (AppInfo) -> Unit,
    // M535: 画面真ん中らへんにある項目をフォーカス対象として報告する（ヘッダー・背景連動用）
    onCenterItemChange: (AppInfo?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val jumpIndex = remember(items, jumpChar, jumpEnabled) {
        if (!jumpEnabled || jumpChar.isNullOrEmpty()) -1 else items.indexOfFirst { item ->
            when (item) {
                is DiscItem.IndexEntry -> item.char.equals(jumpChar, ignoreCase = true)
                is DiscItem.AppEntry -> (groupOf(item.app) == jumpChar) || (item.app.initialJapanese == jumpChar)
            }
        }
    }
    LaunchedEffect(jumpIndex) {
        if (jumpIndex >= 0) listState.animateScrollToItem(jumpIndex)
    }
    // M535: ビューポート中央に一番近い曲項目をフォーカス対象として報告する
    LaunchedEffect(listState, items) {
        snapshotFlow {
            val info = listState.layoutInfo
            val centerY = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo
                .filter { items.getOrNull(it.index) is DiscItem.AppEntry }
                .minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - centerY) }
                ?.let { (items[it.index] as DiscItem.AppEntry).app }
        }.distinctUntilChanged().collect { onCenterItemChange(it) }
    }
    LazyColumn(state = listState, modifier = modifier) {
        itemsIndexed(
            items,
            key = { idx, item ->
                when (item) {
                    is DiscItem.IndexEntry -> "idx-$idx-${item.char}"
                    is DiscItem.AppEntry -> "app-$idx-${item.app.packageName}"
                }
            }
        ) { _, item ->
            when (item) {
                is DiscItem.IndexEntry -> Text(
                    text = item.char,
                    color = accentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 4.dp)
                )
                is DiscItem.AppEntry -> TrackListRow(
                    app = item.app,
                    isPlaying = playingKey != null && item.app.packageName == playingKey,
                    accentColor = accentColor,
                    onClick = { onItemClick(item.app) },
                    onLongClick = { onItemLongClick(item.app) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackListRow(
    app: AppInfo,
    isPlaying: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isPlaying) accentColor.copy(alpha = 0.16f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            val art = app.albumArt
            if (art != null) {
                Image(
                    bitmap = art.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter, // M536: アーティスト立ち絵は上寄せ
                    modifier = Modifier.fillMaxSize()
                )
            } else if (app.iconBitmap != null) {
                Image(
                    bitmap = app.iconBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter, // M536: アーティスト立ち絵は上寄せ
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = app.label.take(1),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 16.sp
                )
            }
            if (app.isFavorite) {
                Text(
                    text = "♡",
                    color = Color(0xFFFF7BAC),
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                color = if (isPlaying) accentColor else Color.White,
                fontSize = 14.sp,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (app.artist.isNotBlank()) {
                Text(
                    text = app.artist,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (app.isNigate) {
            Text(
                text = "苦手",
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 10.sp
            )
        }
    }
}

/**
 * リスト式のフォルダ選択（M512。UIの形=リスト式のとき、フォルダ画面の左ダイヤルの代わりに出す）。
 * 円盤と同じ DiscEntry 列を使い、タップでフォーカス（=右側の中身の切り替え）と同じ動作にする
 */
@Composable
fun FolderListColumn(
    entries: List<DiscEntry>,
    selectedIndex: Int,
    accentColor: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier) {
        itemsIndexed(entries, key = { idx, e -> "f-$idx-${e.id}" }) { idx, entry ->
            val selected = idx == selectedIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) accentColor.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    entry.icon()
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = entry.label,
                    color = if (selected) accentColor else Color.White,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                entry.valueText?.let {
                    Text(
                        text = it,
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

/**
 * リスト式の索引（M518。UIの形=リスト式のとき、ライブラリ左の索引円の代わりに出す）。
 * タップで円盤のフォーカス移動と同じ indexSelected を進める（呼び出し側が配線）
 */
@Composable
fun IndexListColumn(
    chars: List<String>,
    selectedIndex: Int,
    accentColor: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier) {
        itemsIndexed(chars, key = { idx, c -> "ix-$idx-$c" }) { idx, ch ->
            val selected = idx == selectedIndex
            // M522: 行の組み立てを FolderListColumn と同じにする（左に30dpのアイコン枠ぶんの余白を取り、
            // 文字の開始位置・行の幅感をフォルダ側のラベル位置に揃える）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(30.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = ch,
                    color = if (selected) accentColor else Color.White.copy(alpha = 0.75f),
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}
