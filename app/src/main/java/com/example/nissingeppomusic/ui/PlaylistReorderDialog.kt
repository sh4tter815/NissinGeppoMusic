package com.example.nissingeppomusic.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.BlurDialogButtonRow
import com.example.nissingeppomusic.ui.components.BlurDialogTitle
import com.example.nissingeppomusic.ui.components.LucideArrowDown
import com.example.nissingeppomusic.ui.components.LucideListOrdered
import com.example.nissingeppomusic.ui.components.LucideArrowUp
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.pressScale

/**
 * プレイリスト（手動フォルダ）内の曲順を並び替えるダイアログ（M172）。
 * 各行の ↑/↓ で順序を入れ替え、保存でフォルダの保存順そのものを書き換える。
 * 表示順・再生キューの順番は保存順に従う。
 */
@Composable
fun PlaylistReorderDialog(
    folderName: String,
    tracks: List<AppInfo>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var order by remember { mutableStateOf(tracks) }
    BlurDialog(onDismissRequest = onDismiss) {
        BlurDialogTitle(text = "並び替え: $folderName", icon = LucideListOrdered, onClose = onDismiss)
        Spacer(modifier = Modifier.height(10.dp))
        if (order.isEmpty()) {
            Text(text = "曲が入っていません", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                order.forEachIndexed { idx, track ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.label,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (track.artist.isNotBlank()) {
                                Text(
                                    text = track.artist,
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .pressScale(0.9f)
                                .clickable(enabled = idx > 0) {
                                    val m = order.toMutableList()
                                    val tmp = m[idx - 1]
                                    m[idx - 1] = m[idx]
                                    m[idx] = tmp
                                    order = m
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            LucideIcon(
                                icon = LucideArrowUp,
                                size = 18.dp,
                                color = if (idx > 0) Color.White else Color.White.copy(alpha = 0.25f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .pressScale(0.9f)
                                .clickable(enabled = idx < order.size - 1) {
                                    val m = order.toMutableList()
                                    val tmp = m[idx + 1]
                                    m[idx + 1] = m[idx]
                                    m[idx] = tmp
                                    order = m
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            LucideIcon(
                                icon = LucideArrowDown,
                                size = 18.dp,
                                color = if (idx < order.size - 1) Color.White else Color.White.copy(alpha = 0.25f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        BlurDialogButtonRow(
            confirmText = "保存",
            onConfirm = { onSave(order.map { it.packageName }) },
            dismissText = "キャンセル",
            onDismiss = onDismiss
        )
    }
}
