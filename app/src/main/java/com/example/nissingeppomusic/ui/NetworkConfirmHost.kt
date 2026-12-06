package com.example.nissingeppomusic.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.NetworkGate
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.BlurDialogButtonRow
import com.example.nissingeppomusic.ui.components.BlurDialogTitle

/**
 * モバイルデータ取得の確認ポップアップのホスト（M348）。
 * MainActivity の最前面に置き、NetworkGate の確認待ちがある間だけポップアップを出す。
 */
@Composable
fun NetworkConfirmHost() {
    if (!NetworkGate.pendingVisible) return
    BlurDialog(onDismissRequest = { NetworkGate.resolve(false) }) {
        BlurDialogTitle(
            text = "モバイルデータで取得しますか？",
            onClose = { NetworkGate.resolve(false) }
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "いまはモバイルデータ接続です。「モバイルデータでの取得を制限」がオンのため、取得の前に確認しています。",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))
        BlurDialogButtonRow(
            confirmText = "取得する",
            onConfirm = { NetworkGate.resolve(true) },
            dismissText = "やめる",
            onDismiss = { NetworkGate.resolve(false) }
        )
    }
}
