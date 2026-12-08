package com.example.nissingeppomusic.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.nissingeppomusic.ui.components.LucideHeart

/**
 * お気に入りの登録/解除のたびに画面中央へハートを弾ませて出す（M171）。
 * アニメーション本体は共通部品 CenterBurstOverlay（M208）。
 * favorited=true は登録（ピンク）、false は解除（白）の表示。
 */
@Composable
fun FavoriteBurstOverlay(trigger: Int, favorited: Boolean) {
    CenterBurstOverlay(
        trigger = trigger,
        icon = LucideHeart,
        color = if (favorited) Color(0xFFFF5C8A) else Color.White.copy(alpha = 0.85f),
        // M436: ソート変更と同じく、アイコンの下に文字を出す
        label = if (favorited) "お気に入りに追加" else "お気に入りから削除"
    )
}
