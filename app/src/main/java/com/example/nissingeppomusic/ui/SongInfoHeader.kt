package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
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

/** ヘッダーに出す曲情報（M224。key が変わると情報がディゾルブで切り替わる） */
data class SongHeaderInfo(
    val key: String,
    val artwork: Bitmap?,
    val title: String,
    val artist: String,
    val album: String
)

/**
 * アートワーク＋曲情報＋ハートの共通ヘッダー（Component、M218）。
 * ホームのヘッダーと同じデザインで、曲一覧・フォルダではハイライト中の曲を表示する。
 * ボタンはハート（その曲のお気に入り切替）だけを置く。
 * 曲情報の切り替わりはディゾルブ（クロスフェード）でつなぐ（M224）。
 */
@Composable
fun SongInfoHeader(
    info: SongHeaderInfo,
    isFavorite: Boolean,
    accentGlow: Boolean,
    onFavoriteClick: () -> Unit,
    onSearchClick: (() -> Unit)? = null,
    showButtons: Boolean = true,
    sourceApp: String? = null,
    onArtworkClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.padding(end = 20.dp)) {
        Crossfade(targetState = info, animationSpec = tween(250), label = "songInfoDissolve") { cur ->
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(end = if (onSearchClick != null && showButtons) 52.dp else 0.dp)
            ) {
                if (cur.artwork != null) {
                    Image(
                        bitmap = cur.artwork.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                            .then(if (onArtworkClick != null) Modifier.clickable { onArtworkClick() } else Modifier)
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
                        text = cur.title.ifBlank { "楽曲未選択" },
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.0.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.basicMarquee()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = cur.artist.ifBlank { "アーティスト名" },
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        letterSpacing = 1.5.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (cur.album.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = cur.album,
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 12.sp,
                            letterSpacing = 1.0.sp,
                            textAlign = TextAlign.Start,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (sourceApp != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "From $sourceApp",
                            color = Color.White.copy(alpha = 0.45f),
                            fontSize = 11.sp,
                            letterSpacing = 1.0.sp,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (showButtons) Box(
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
        }
        if (onSearchClick != null && showButtons) {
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
