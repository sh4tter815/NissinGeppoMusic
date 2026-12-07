package com.example.nissingeppomusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.nissingeppomusic.ui.components.DialogBlurBehind
import com.example.nissingeppomusic.ui.components.LocalLauncherFontFamily
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideListMusic
import kotlinx.coroutines.delay

/**
 * ライブラリの構築中／更新中オーバーレイ（M380）。
 * 構築中（初回起動）は、短時間で終わる通常起動では出ないよう少し待ってから表示する。
 * 更新中（次回以降の起動で追加・変更が判明した時）は、LaunchBooster 側の短い表示時間そのまま出す。
 * M419: 全面ダイアログで出し、背後をぼかして操作を受け付けないようにした。
 * レイアウトはアイコン＋文言を中央に縦並びにし、ぐるぐるは文言の下に置く。
 */
@Composable
fun LibraryLoadingOverlay(loading: Boolean, updating: Boolean) {
    var showLoading by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        if (loading) {
            delay(600)
            showLoading = true
        } else {
            showLoading = false
        }
    }
    val show = updating || showLoading
    if (!show) return
    val fontFamily = LocalLauncherFontFamily.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        DialogBlurBehind()
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LucideIcon(icon = LucideListMusic, size = 28.dp, color = Color.White)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (updating) "ライブラリを最新情報に更新中…" else "ライブラリを構築中…",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "しばらくお待ちください",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
                Spacer(modifier = Modifier.height(18.dp))
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
        }
    }
}
