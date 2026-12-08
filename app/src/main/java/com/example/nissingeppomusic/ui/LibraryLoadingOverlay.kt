package com.example.nissingeppomusic.ui

import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.nissingeppomusic.data.LibraryBuildProgress
import com.example.nissingeppomusic.ui.components.DialogBlurBehind
import com.example.nissingeppomusic.ui.components.LocalLauncherFontFamily
import kotlinx.coroutines.delay

/**
 * ライブラリの構築中／更新中オーバーレイ（M380）。
 * 構築中（初回起動）は、短時間で終わる通常起動では出ないよう少し待ってから表示する。
 * 更新中（次回以降の起動で追加・変更が判明した時）は、LaunchBooster 側の短い表示時間そのまま出す。
 * M419: 全面ダイアログで出し、背後をぼかして操作を受け付けないようにした。
 * M436: アイコンを廃止し、ぐるぐるは文言の左へ。何を読み取っているかの小さいログと
 * 件数（N/M）を文言の下に出し、画面の一番下に進行状況のバーを出す。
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
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (updating) "ライブラリを最新情報に更新中…" else "ライブラリを構築中…",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
                if (LibraryBuildProgress.total > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${LibraryBuildProgress.done} / ${LibraryBuildProgress.total}",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontFamily = fontFamily
                    )
                }
                if (LibraryBuildProgress.logLines.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LibraryBuildProgress.logLines.forEach { line ->
                            Text(
                                text = line,
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 11.sp,
                                fontFamily = fontFamily,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            // 画面の一番下に進行状況のバー（総数が分かるまでは不定形）
            if (LibraryBuildProgress.total > 0) {
                LinearProgressIndicator(
                    progress = LibraryBuildProgress.done.toFloat() / LibraryBuildProgress.total.toFloat(),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                )
            } else {
                LinearProgressIndicator(
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                )
            }
        }
    }
}
