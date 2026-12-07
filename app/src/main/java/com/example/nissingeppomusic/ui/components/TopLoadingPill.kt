package com.example.nissingeppomusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.nissingeppomusic.data.CacheWarmupManager

/**
 * 画面上部の読み込みピル（M389: 共通部品。このファイルが上部ピル表示の全部を担当する）。
 * 黒の角丸背景＋白いぐるぐる＋白文字。フォントは選択中のアプリフォント
 * （AppFontHolder 経由。MergeScreen の外からでも効く）。
 */
@Composable
fun TopLoadingPill(text: String?) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
        if (text != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = text, color = Color.White, fontSize = 12.sp, fontFamily = AppFontHolder.uiFamily)
        }
    }
}

/**
 * 起動時・復帰時の差分更新（M349）の進行表示（M369、M389でこのファイルへ集約）。
 * アーティスト／歌詞／サムネイルなど、CacheWarmupManager の取得状況を上部ピルで出す。
 * MainActivity には呼び出し1行だけを置く。
 */
@Composable
fun WarmupIndicator() {
    val text = CacheWarmupManager.statusText ?: return
    Box(modifier = Modifier.fillMaxSize().zIndex(500f), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.statusBarsPadding().padding(top = 10.dp)) {
            TopLoadingPill(text)
        }
    }
}
