package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.nissingeppomusic.ui.components.LucideX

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
    onInfoLongPress: (() -> Unit)? = null,
    // 文字部分のタップ（M289: アーティスト情報ポップアップ用）
    onInfoClick: (() -> Unit)? = null,
    sampleRateHz: Int = 0,
    bitsPerSample: Int = 0,
    bitrateKbps: Int = 0,
    // 選択中／再生中のステータス表示（M368。再生中画面のヘッダーでは使わない）
    status: SongHeaderStatus = SongHeaderStatus.NONE,
    accentColor: Color = Color(0xFFE53935),
    // 曲オプションダイアログ用: 右上ボタンを検索ではなく✕（閉じる）にする（M281）
    onCloseClick: (() -> Unit)? = null,
    // 4:3時など横幅が狭いとき、アートワークの下に曲情報を縦積みする（M691）
    stacked: Boolean = false,
    modifier: Modifier = Modifier
) {
    // ラック表示などでボタンを隠すときは、ぱっと消さずフェードで消す（M295）
    val buttonsFade by animateFloatAsState(
        targetValue = if (showButtons) 1f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "headerButtonsFade"
    )
    Box(modifier = modifier.padding(end = 20.dp)) {
        Crossfade(targetState = info, animationSpec = tween(250), label = "songInfoDissolve") { cur ->
            if (stacked) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Top) {
                        if (cur.artwork != null) {
                            Image(
                                bitmap = cur.artwork.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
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
                        Spacer(modifier = Modifier.weight(1f))
                        if (buttonsFade > 0.001f) Box(
                            modifier = Modifier.size(44.dp).graphicsLayer { alpha = buttonsFade }.pointerInput(Unit) {
                                detectTapGestures(onTap = { if (showButtons) onFavoriteClick() }, onLongPress = {})
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            LucideIcon(
                                icon = LucideHeart,
                                size = 24.dp,
                                color = if (isFavorite) Color(0xFFFF5C8A) else Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = cur.title.ifBlank { "楽曲未選択" },
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.0.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.basicMarquee()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = cur.artist.ifBlank { "アーティスト名" },
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        letterSpacing = 1.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (cur.album.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = cur.album,
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 12.sp,
                            letterSpacing = 1.0.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (bitrateKbps > 0 || status != SongHeaderStatus.NONE) {
                        Spacer(modifier = Modifier.height(4.dp))
                        SongSpecLine(
                            sampleRateHz = sampleRateHz,
                            bitsPerSample = bitsPerSample,
                            bitrateKbps = bitrateKbps,
                            status = status,
                            accentColor = accentColor
                        )
                    }
                }
            } else Row(
                verticalAlignment = Alignment.Top,
                // M246: ラック表示中（showButtons=false）は右上に✕が出るため、ボタンが無くても同じ余白を確保する
                modifier = Modifier.padding(end = if (onSearchClick != null || onCloseClick != null) 52.dp else 0.dp)
            ) {
                if (cur.artwork != null) {
                    Image(
                        bitmap = cur.artwork.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter, // M536: アーティスト立ち絵は上寄せ（正方形ジャケットには無影響）
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                            .then(if (onArtworkClick != null) Modifier.pointerInput(onArtworkClick, onInfoLongPress) { detectTapGestures(onTap = { onArtworkClick() }, onLongPress = { onInfoLongPress?.invoke() }) } else Modifier)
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
                Column(
                    modifier = Modifier.weight(1f)
                        .then(if (onInfoLongPress != null || onInfoClick != null) Modifier.pointerInput(onInfoLongPress, onInfoClick) { detectTapGestures(onTap = { onInfoClick?.invoke() }, onLongPress = { onInfoLongPress?.invoke() }) } else Modifier)
                ) {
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
                    if (bitrateKbps > 0 || status != SongHeaderStatus.NONE) {
                        Spacer(modifier = Modifier.height(4.dp))
                        SongSpecLine(
                            sampleRateHz = sampleRateHz,
                            bitsPerSample = bitsPerSample,
                            bitrateKbps = bitrateKbps,
                            status = status,
                            accentColor = accentColor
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
                if (buttonsFade > 0.001f) Box(
                    modifier = Modifier.size(44.dp).graphicsLayer { alpha = buttonsFade }.pointerInput(Unit) {
                        detectTapGestures(onTap = { if (showButtons) onFavoriteClick() }, onLongPress = {})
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
        if ((onSearchClick != null || onCloseClick != null) && buttonsFade > 0.001f) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).size(44.dp).graphicsLayer { alpha = buttonsFade }.pointerInput(Unit) {
                    detectTapGestures(onTap = { if (showButtons) (onCloseClick ?: onSearchClick)?.invoke() }, onLongPress = {})
                },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(
                    icon = if (onCloseClick != null) LucideX else LucideSearch,
                    size = 24.dp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

/** ヘッダーに表示する曲のステータス（M368） */
enum class SongHeaderStatus { NONE, SELECTED, NOW_PLAYING }

/**
 * スペック行の共通部品（M368）: サンプリングレート／ビット深度／ビットレート＋Hi-Res マークに、
 * 選択中（▷ Selected）／再生中（▷ Now Playing）のステータスを添える。
 * スペックが無い場合でも、ステータスだけなら行を出す。
 */
@Composable
fun SongSpecLine(
    sampleRateHz: Int,
    bitsPerSample: Int,
    bitrateKbps: Int,
    status: SongHeaderStatus = SongHeaderStatus.NONE,
    accentColor: Color = Color(0xFFE53935)
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (bitrateKbps > 0) {
            val specParts = buildList {
                if (sampleRateHz > 0) add(formatSampleRate(sampleRateHz))
                if (bitsPerSample > 0) add("${bitsPerSample}bit")
                add("${bitrateKbps}kbps")
            }
            Text(
                text = specParts.joinToString(" / "),
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 10.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1
            )
            if (sampleRateHz > 48000 || bitsPerSample >= 24) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Hi-Res",
                    color = Color(0xFFFFD54F),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.border(1.dp, Color(0xFFFFD54F), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        if (status != SongHeaderStatus.NONE) {
            if (bitrateKbps > 0) Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (status == SongHeaderStatus.NOW_PLAYING) "▷ Now Playing" else "▷ Selected",
                color = if (status == SongHeaderStatus.NOW_PLAYING) accentColor else Color.White.copy(alpha = 0.55f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                maxLines = 1
            )
        }
    }
}

/** サンプリングレート表示（M232）: 44100→"44.1kHz"、48000→"48kHz" */
private fun formatSampleRate(hz: Int): String = when {
    hz <= 0 -> ""
    hz % 1000 == 0 -> "${hz / 1000}kHz"
    hz % 100 == 0 -> "${hz / 1000}.${(hz % 1000) / 100}kHz"
    else -> "${hz}Hz"
}
