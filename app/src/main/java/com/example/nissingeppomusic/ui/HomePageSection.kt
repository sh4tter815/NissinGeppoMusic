package com.example.nissingeppomusic.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.nissingeppomusic.MainActivity
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.CurrentArtworkHolder
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.data.LyricsManager
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.data.UpdateChecker
import com.example.nissingeppomusic.ui.components.*
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
/**
 * ホーム画面（ページ1）の表示ブロック。MainLauncherScreen の Method too large 回避のため切り出し（M72）。
 * 状態は引数で受け取り、書き込みが必要なものだけ MutableState で受けて by 委譲で元の名前のまま使う。
 */
@Composable
fun HomePageSection(
    accentColor: Color,
    accentGlow: Boolean,
    activeLyricsLines: List<LyricLine>?,
    activeLyricsLoading: Boolean,
    activeOffsetMs: Long,
    activePositionMs: Long,
    activeTranslations: List<String>?,
    animatedDisc1CenterX: Float,
    animatedDisc2CenterX: Float,
    artworkViewerOpenState: MutableState<Boolean>,
    bandwidthExtEnabled: Boolean,
    disc1CenterY: Float,
    disc1RadiusDp: Float,
    disc2CenterY: Float,
    disc2RadiusDp: Float,
    disc3d: Boolean,
    discTiltX: MutableFloatState,
    discTiltY: MutableFloatState,
    homeLyricWeight: FontWeight,
    isLocalPlayback: Boolean,
    isLyricsBrowsing: Boolean,
    isRackShownState: MutableState<Boolean>,
    lyricsDisplayMode: String,
    lyricsEnFontFamily: FontFamily,
    lyricsFontFamily: FontFamily,
    lyricsNotFound: Boolean,
    music: MusicController,
    musicPlayerManager: MusicPlayerManager,
    notFoundMsgVisible: Boolean,
    pvFullscreen: Boolean,
    repo: AppRepository,
    screenHeightDp: Float,
    screenWidthDp: Float,
    showLyrics: Boolean,
    subColor: Color,
    thirdColor: Color,
    topPaddingDp: Dp,
    translationEnabled: Boolean,
    changePageWithTransition: (Int) -> Unit,
    onEnterLayoutEdit: () -> Unit = {},
    onLyricsButtonTap: () -> Unit = {},
    onLyricsButtonLongPress: () -> Unit = {},
    onAudioQualityClick: () -> Unit = {},
    isFavorite: Boolean = false,
    onFavoriteClick: () -> Unit = {},
    // 再生操作のフィードバック通知（M208）: 円盤側の再生/一時停止/次曲/前曲をホストへ伝える
    onPlaybackFeedback: ((String) -> Unit)? = null
) {
    var artworkViewerOpen by artworkViewerOpenState
    var isRackShown by isRackShownState
    // --- 1: ホーム画面 ---
    var focusedTrackPreview by remember { mutableStateOf<AppInfo?>(null) }
    val displayTitle = focusedTrackPreview?.label ?: (if (isLocalPlayback) musicPlayerManager.currentTitle else music.trackTitle).ifBlank { "楽曲未選択" }
    val displayArtist = focusedTrackPreview?.artist ?: (if (isLocalPlayback) musicPlayerManager.currentArtist else music.trackArtist).ifBlank { "アーティスト名" }
    val displayAlbum = focusedTrackPreview?.album ?: (if (isLocalPlayback) musicPlayerManager.currentAlbum else music.trackAlbum).ifBlank { "アルバム名" }

    Column(
        modifier = Modifier
            .padding(start = 28.dp, top = topPaddingDp + 48.dp)
            .zIndex(10f)
            .fillMaxWidth()
            .heightIn(min = 190.dp)
            // 画面上部（ヘッダー帯）の長押しでレイアウト編集モードに入る（ランチャーと同じ入り方）
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { onEnterLayoutEdit() })
            }
    ) {
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.height(IntrinsicSize.Max)) {
            val headerArt = if (focusedTrackPreview != null) null else if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art
            if (headerArt != null) {
                Image(
                    bitmap = headerArt.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { artworkViewerOpen = true }
                )
                Spacer(modifier = Modifier.width(12.dp))
            } else if (focusedTrackPreview == null) {
                // 未再生・画像なしでも枠を出して、ヘッダーのレイアウトが詰まらないようにする
                Box(
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    DiscGlyph("music", Color.White.copy(alpha = 0.5f))
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                // 未再生でも「楽曲未選択」などの仮表示で出し続ける
                Text(
                    text = displayTitle,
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
                    text = displayArtist,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    letterSpacing = 1.5.sp,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = displayAlbum,
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp,
                    letterSpacing = 1.0.sp,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (focusedTrackPreview == null && !isLocalPlayback && music.sourceAppName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "From ${music.sourceAppName}",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 11.sp,
                        letterSpacing = 1.0.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
        }
            // 右端の2ボタン: 曲名ブロック（曲名たち）の上下に揃える。
            // 上端=歌詞ボタン、下端=音質ボタンがブロックの端と一致するよう SpaceBetween で開く
            if (!isLyricsBrowsing && !isRackShown) {
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { onLyricsButtonTap() },
                                onLongPress = { onLyricsButtonLongPress() }
                            )
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        if (accentGlow) {
                            LucideIcon(
                                icon = LucideListMusic,
                                size = 24.dp,
                                color = accentColor,
                                modifier = Modifier.blur(6.dp)
                            )
                        }
                        LucideIcon(
                            icon = LucideListMusic,
                            size = 24.dp,
                            color = accentColor
                        )
                    }
                    Box(
                        modifier = Modifier.size(44.dp).pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { onAudioQualityClick() },
                                onLongPress = {}
                            )
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        if (accentGlow && bandwidthExtEnabled) {
                            LucideIcon(
                                icon = LucideSparkles,
                                size = 24.dp,
                                color = accentColor,
                                modifier = Modifier.blur(6.dp)
                            )
                        }
                        LucideIcon(
                            icon = LucideSparkles,
                            size = 24.dp,
                            color = if (bandwidthExtEnabled) accentColor else Color.White.copy(alpha = 0.55f)
                        )
                    }
                    Box(
                        modifier = Modifier.size(44.dp).pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { onFavoriteClick() },
                                onLongPress = {}
                            )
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
                Spacer(modifier = Modifier.width(22.dp))
            }
        }
        if (showLyrics && lyricsDisplayMode == "line") { // 小さい歌詞行は「現在の行」モード専用
            Spacer(modifier = Modifier.height(10.dp))
            val lines = activeLyricsLines
            when {
                activeLyricsLoading -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = accentColor, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(
                            text = "取得中…",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            letterSpacing = 1.0.sp,
                            textAlign = TextAlign.Start,
                            style = LocalTextStyle.current.copy(fontFamily = lyricsFontFamily)
                        )
                    }
                }
                lines != null -> {
                    // 同期歌詞の現在の1行を、行の切り替わりにフェードをかけて表示
                    // 間奏（次の行まで間が空いている区間）では歌詞の代わりに音符マークを出す
                    val posNow = activePositionMs + activeOffsetMs
                    val currentLyricIndex = lines.indexOfLast { it.timeMs <= posNow }
                    val curLine = lines.getOrNull(currentLyricIndex)
                    val nextLine = lines.getOrNull(currentLyricIndex + 1)
                    val inInterlude = when {
                        curLine == null -> nextLine != null && (nextLine.timeMs - posNow) > 5000
                        nextLine == null -> (posNow - curLine.timeMs) > 8000
                        else -> (nextLine.timeMs - curLine.timeMs) > 15000 && (posNow - curLine.timeMs) > 5000 // 行間が長い間奏だけ。次の行が近づいたら前の行に戻る、をしない
                    }
                    Crossfade(
                        targetState = if (inInterlude) -2 else currentLyricIndex,
                        animationSpec = tween(durationMillis = 350),
                        label = "lyricFade"
                    ) { idx ->
                        val fadeLineObj = if (idx >= 0) lines.getOrNull(idx) else null
                        if (fadeLineObj != null && fadeLineObj.words.isNotEmpty()) {
                            KaraokeLyricText(
                                line = fadeLineObj,
                                positionMs = activePositionMs + activeOffsetMs,
                                sungColor = accentColor,
                                baseColor = Color.White,
                                fontSize = fitFontSizeSp(fadeLineObj.text, 15f, screenWidthDp - 116f).sp,
                                fontWeight = homeLyricWeight,
                                fontFamily = lyricsFontFamily,
                                enFontFamily = lyricsEnFontFamily,
                                letterSpacing = 2.0.sp,
                                textAlign = TextAlign.Start,
                                shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 16f)
                            )
                        } else {
                            Text(
                                text = when {
                                    idx == -2 -> "♪"
                                    idx >= 0 -> lines[idx].text
                                    else -> ""
                                },
                                color = Color.White,
                                fontSize = fitFontSizeSp(
                                    when {
                                        idx == -2 -> "♪"
                                        idx >= 0 -> lines[idx].text
                                        else -> ""
                                    },
                                    15f,
                                    screenWidthDp - 116f
                                ).sp,
                                fontWeight = homeLyricWeight,
                                letterSpacing = 2.0.sp,
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                style = LocalTextStyle.current.copy(
                                    fontFamily = lyricsFontFamily,
                                    shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 16f)
                                )
                            )
                        }
                    }
                    if (translationEnabled && !inInterlude && currentLyricIndex >= 0) {
                        val tr = activeTranslations?.getOrNull(currentLyricIndex)
                        if (!tr.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tr,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                letterSpacing = 1.0.sp,
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = LocalTextStyle.current.copy(fontFamily = lyricsFontFamily),
                                modifier = Modifier.padding(end = 76.dp)
                            )
                        }
                    }
                }
                lyricsNotFound && notFoundMsgVisible -> {
                    Text(
                        text = "歌詞が見つかりませんでした",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 12.sp,
                        letterSpacing = 1.0.sp,
                        textAlign = TextAlign.Start
                    )
                }
            }
        }
    }

    if (!isRackShown && !pvFullscreen) {
        MusicSeekBarDisc(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                                                if (disc3d) {
                                                transformOrigin = TransformOrigin((animatedDisc2CenterX / screenWidthDp).coerceIn(-2f, 3f), (disc2CenterY / screenHeightDp).coerceIn(-2f, 3f))
                                                rotationX = 27f + discTiltX.value
                                                rotationY = discTiltY.value
                                                cameraDistance = 6.5f * density
                                            }
            },
            playerManager = musicPlayerManager,
            externalPositionMs = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music.positionMs else null,
            externalDurationMs = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music.durationMs else null,
            externalIsPlaying = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music.isPlaying else null,
            onExternalSeek = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music::seekTo else null,
            onExternalToggle = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music::togglePlayback else null,
            onPlaybackFeedback = onPlaybackFeedback,
            focusedTrack = focusedTrackPreview,
            discCenterXDp = animatedDisc2CenterX,
            discCenterYDp = disc2CenterY,
            discRadiusDp = disc2RadiusDp,
            accentColor = accentColor,
            accentGlow = accentGlow,
            emptyState = musicPlayerManager.currentSongUri == null && music.trackTitle.isBlank()
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .graphicsLayer {
                                                                                if (disc3d) {
                                                transformOrigin = TransformOrigin((animatedDisc1CenterX / screenWidthDp).coerceIn(-2f, 3f), (disc1CenterY / screenHeightDp).coerceIn(-2f, 3f))
                                                rotationX = 27f + discTiltX.value
                                                rotationY = discTiltY.value
                                                cameraDistance = 6.5f * density
                                            }
            }
    ) {
        MusicVinylWidget(
            modifier = Modifier.fillMaxSize(),
            discCenterXDp = animatedDisc1CenterX,
            discCenterYDp = disc1CenterY,
            discRadiusDp = disc1RadiusDp,
            accentColor = accentColor,
            subColor = subColor,
            thirdColor = thirdColor,
            artworkTilt3d = disc3d,
            spinFrozen = isLyricsBrowsing || pvFullscreen,
            localPlayerManager = musicPlayerManager,
            onPlaybackFeedback = onPlaybackFeedback,
            onRackVisibilityChanged = { isRackShown = it },
            onThemeSettingsRequest = {
                repo.prefManager.requestSettingsPath("lyrics,music_art,music_theme")
                changePageWithTransition(0)
            }
        )
    }

}
