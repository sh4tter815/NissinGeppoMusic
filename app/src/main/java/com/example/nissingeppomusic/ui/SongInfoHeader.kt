package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.ui.components.DiscGlyph
import com.example.nissingeppomusic.ui.components.LucideHeart
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideSearch

/**
 * アートワーク＋曲情報＋ハートの共通ヘッダー（Component、M218）。
 * ホームのヘッダーと同じデザインで、曲一覧・フォルダではハイライト中の曲を表示する。
 * ボタンはハート（その曲のお気に入り切替）だけを置く。
 */
@Composable
fun SongInfoHeader(
    artwork: Bitmap?,
    title: String,
    artist: String,
    album: String,
    isFavorite: Boolean,
    accentGlow: Boolean,
    onFavoriteClick: () -> Unit,
    onSearchClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(end = if (onSearchClick != null) 52.dp else 0.dp)
        ) {
            if (artwork != null) {
                Image(
                    bitmap = artwork.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    DiscGlyph("music", Color.White.copy(alpha = 0.5f))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.ifBlank { "楽曲未選択" },
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.5.sp,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = artist.ifBlank { "アーティスト名" },
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    letterSpacing = 1.5.sp,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (album.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = album,
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        letterSpacing = 1.0.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier.size(44.dp).pointerInput(Unit) {
                    detectTapGestures(onTap = { onFavoriteClick() }, onLongPress = {})
                },
                contentAlignment = Alignment.Center
            ) {
                if (accentGlow && isFavorite) {
                    LucideIcon(
                        icon = LucideHeart,
                        size = 24.dp,
                        color = Color(0xFFFF5C8A),
                        modifier = Modifier.blur(6.dp)
                    )
                }
                LucideIcon(
                    icon = LucideHeart,
                    size = 24.dp,
                    color = if (isFavorite) Color(0xFFFF5C8A) else Color.White.copy(alpha = 0.55f)
                )
            }
        }
        if (onSearchClick != null) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).size(44.dp).pointerInput(Unit) {
                    detectTapGestures(onTap = { onSearchClick() }, onLongPress = {})
                },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(
                    icon = LucideSearch,
                    size = 24.dp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}
