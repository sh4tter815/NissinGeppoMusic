package com.example.nissingeppomusic.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.data.MusicPlayerManager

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
    disc1CenterY: Float,
    disc1RadiusDp: Float,
    disc2CenterY: Float,
    disc2RadiusDp: Float,
    disc3d: Boolean,
    discTiltX: MutableFloatState,
    discTiltY: MutableFloatState,
    dopagakiMode: Boolean,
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
    changePageWithTransition: (Int) -> Unit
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
    ) {
        Row(verticalAlignment = Alignment.Top) {
            val headerArt = if (focusedTrackPreview != null) null else if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art
            if (headerArt != null) {
                Image(
                    bitmap = headerArt.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { artworkViewerOpen = true }
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column {
                if (focusedTrackPreview != null || musicPlayerManager.currentTitle.isNotBlank() || music.trackTitle.isNotBlank()) {
                Text(
                    text = displayTitle,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.5.sp,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 76.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = displayArtist,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    letterSpacing = 1.5.sp,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 76.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = displayAlbum,
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp,
                    letterSpacing = 1.0.sp,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 76.dp)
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
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 76.dp)
                    )
                }
            }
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
            rainbowGlow = dopagakiMode,
            artworkTilt3d = disc3d,
            spinFrozen = isLyricsBrowsing || pvFullscreen,
            onRackVisibilityChanged = { isRackShown = it },
            onThemeSettingsRequest = {
                repo.prefManager.requestSettingsPath("lyrics,music_art,music_theme")
                changePageWithTransition(0)
            }
        )
    }


}
