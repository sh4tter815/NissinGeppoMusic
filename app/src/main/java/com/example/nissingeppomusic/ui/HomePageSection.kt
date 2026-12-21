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
import androidx.compose.runtime.CompositionLocalProvider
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
    hideDiscs: Boolean = false,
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
    // M504: ページ遷移パララックス用
    isTransitioning: Boolean = false,
    pageTransitionDirection: Int = 0,
    onEnterLayoutEdit: () -> Unit = {},
    onLyricsButtonTap: () -> Unit = {},
    onLyricsButtonLongPress: () -> Unit = {},
    onAudioQualityClick: () -> Unit = {},
    effectsActive: Boolean = false,
    onHeaderInfoLongPress: (() -> Unit)? = null,
    // ヘッダーの文字部分タップ（M294: 表示中アーティストの情報ポップアップ用）
    onHeaderInfoClick: ((String) -> Unit)? = null,
    isFavorite: Boolean = false,
    onFavoriteClick: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    // 再生操作のフィードバック通知（M208）: 円盤側の再生/一時停止/次曲/前曲をホストへ伝える
    onPlaybackFeedback: ((String) -> Unit)? = null
) {
    var artworkViewerOpen by artworkViewerOpenState
    var isRackShown by isRackShownState
    // ラック表示で隠れる要素（アイコンバー・シーク円盤）は、ぱっと消さずフェードで消す（M295）
    val rackChromeFade by animateFloatAsState(
        targetValue = if (isRackShown) 0f else 1f,
        animationSpec = tween(durationMillis = 250),
        label = "rackChromeFade"
    )
    // --- 1: ホーム画面 ---
    var focusedTrackPreview by remember { mutableStateOf<AppInfo?>(null) }
    // ホームのラックボタンから MusicVinylWidget のラックを開くための要求カウンタ（M213）
    var rackOpenRequest by remember { mutableIntStateOf(0) }
    var rackCloseRequest by remember { mutableIntStateOf(0) }
    // M504: ページ遷移パララックス（ヘッダーは円盤より小さく・遅れて動く）
    val headerParallaxX by animateFloatAsState(
        targetValue = if (isTransitioning) -26f * pageTransitionDirection else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "HomeHeaderParallaxX"
    )
    // M504: 再生中だけアートワーク円盤のグローをゆっくり明滅させる
    val glowPulse = remember { Animatable(0f) }
    val isPlayingNow = if (isLocalPlayback) musicPlayerManager.isPlaying else music.isPlaying
    LaunchedEffect(isPlayingNow) {
        if (isPlayingNow) {
            while (true) {
                glowPulse.animateTo(1f, tween(durationMillis = 2600, easing = FastOutSlowInEasing))
                glowPulse.animateTo(0f, tween(durationMillis = 2600, easing = FastOutSlowInEasing))
            }
        } else {
            glowPulse.animateTo(0f, tween(durationMillis = 700))
        }
    }
    val displayTitle = focusedTrackPreview?.label ?: (if (isLocalPlayback) musicPlayerManager.currentTitle else music.trackTitle).ifBlank { "楽曲未選択" }
    val displayArtist = focusedTrackPreview?.artist ?: (if (isLocalPlayback) musicPlayerManager.currentArtist else music.trackArtist).ifBlank { "アーティスト名" }
    val displayAlbum = focusedTrackPreview?.album ?: (if (isLocalPlayback) musicPlayerManager.currentAlbum else music.trackAlbum).ifBlank { "アルバム名" }

    Column(
        modifier = Modifier
            .padding(start = 28.dp, top = topPaddingDp + 48.dp)
            .zIndex(10f)
            .graphicsLayer {
                // M504: ページ遷移パララックス
                translationX = headerParallaxX * density
                // M526: 端末の傾きは横移動ではなく3D回転で効かせる（円盤と同じ1.0倍。M525の移動は撤回。傾き連動オフ時は値が0で無効）
                rotationX = discTiltX.value
                rotationY = discTiltY.value
                transformOrigin = TransformOrigin(0.5f, 0f)
                cameraDistance = 8f * density
            }
            .fillMaxWidth()
            .heightIn(min = 190.dp)
            // 画面上部（ヘッダー帯）の長押しでレイアウト編集モードに入る（ランチャーと同じ入り方）
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { onEnterLayoutEdit() })
            }
    ) {
        if (!isLyricsBrowsing) {
            SongInfoHeader(
                info = SongHeaderInfo(
                    key = focusedTrackPreview?.packageName ?: ("playing:" + displayTitle + "|" + displayArtist),
                    artwork = focusedTrackPreview?.albumArt ?: (if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art),
                    title = displayTitle,
                    artist = displayArtist,
                    album = displayAlbum
                ),
                isFavorite = isFavorite,
                accentGlow = accentGlow,
                onFavoriteClick = onFavoriteClick,
                onSearchClick = onSearchClick,
                showButtons = !isRackShown,
                sampleRateHz = if (isLocalPlayback && focusedTrackPreview == null) musicPlayerManager.currentSampleRate else 0,
                bitsPerSample = if (isLocalPlayback && focusedTrackPreview == null) musicPlayerManager.currentBitsPerSample else 0,
                bitrateKbps = if (isLocalPlayback && focusedTrackPreview == null) musicPlayerManager.currentBitrateKbps else 0,
                sourceApp = if (focusedTrackPreview == null && !isLocalPlayback) music.sourceAppName.ifBlank { null } else null,
                onArtworkClick = { artworkViewerOpen = true },
                onInfoClick = onHeaderInfoClick?.let { cb -> { cb(displayArtist) } },
                onInfoLongPress = onHeaderInfoLongPress,
                modifier = Modifier.fillMaxWidth()
            )
        }
        // M248: 3ボタン（ラック／歌詞／エフェクト）をヘッダー内のバーに移設。見た目はラックのリピート｜シャッフルバーに統一（背景なし・区切り線）
        // M252: 文字ラベルを無くしてアイコンだけにし、色も白に統一してシンプルな見た目にした
        // M496: 小さい英字ラベル（QUEUE／LYRICS／EFFECTS）をアイコン下へ復活。発光や選択ドットは付けない
        if (rackChromeFade > 0.001f && !isLyricsBrowsing && !pvFullscreen) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 20.dp).graphicsLayer { alpha = rackChromeFade },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).clickable { rackOpenRequest++ }.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LucideIcon(icon = LucideListVideo, size = 24.dp, color = Color.White.copy(alpha = 0.85f))
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "QUEUE", color = Color.White.copy(alpha = 0.65f), fontSize = 8.5.sp, letterSpacing = 1.5.sp)
                    }
                }
                Box(modifier = Modifier.width(1.dp).height(30.dp).background(Color.White.copy(alpha = 0.25f)))
                Row(
                    modifier = Modifier.weight(1f).pointerInput(Unit) {
                        detectTapGestures(onTap = { onLyricsButtonTap() }, onLongPress = { onLyricsButtonLongPress() })
                    }.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LucideIcon(icon = LucideListMusic, size = 24.dp, color = Color.White.copy(alpha = 0.85f))
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "LYRICS", color = Color.White.copy(alpha = 0.65f), fontSize = 8.5.sp, letterSpacing = 1.5.sp)
                    }
                }
                Box(modifier = Modifier.width(1.dp).height(30.dp).background(Color.White.copy(alpha = 0.25f)))
                Row(
                    modifier = Modifier.weight(1f).clickable { onAudioQualityClick() }.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LucideIcon(icon = LucideSlidersHorizontal, size = 24.dp, color = if (effectsActive) accentColor else Color.White.copy(alpha = 0.85f))
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "EFFECTS", color = Color.White.copy(alpha = 0.65f), fontSize = 8.5.sp, letterSpacing = 1.5.sp)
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

    // M245: ラック表示中は端末の傾き検知を切り、円盤の傾きを滑らかにゼロへ戻す
    // M621: シーク操作中は右円盤を少し大きく
    val seekScaleAnim by animateFloatAsState(
        targetValue = if (DiscInteractionState.seekDragging) 1.12f else 1.0f,
        animationSpec = tween(durationMillis = 180),
        label = "seekScale"
    )
    val rackTiltFactor by animateFloatAsState(
        targetValue = if (isRackShown) 0f else 1f,
        animationSpec = tween(durationMillis = 250),
        label = "rackTiltFactor"
    )

    // M499: ホーム円盤の項目・時刻表示を正面へ戻すための傾き共有
    val homeTiltSource = remember(discTiltX, discTiltY, disc3d) {
        if (disc3d) DiscTiltSource(discTiltX, discTiltY, 40f) else null
    }

    if (rackChromeFade > 0.001f && !pvFullscreen && !hideDiscs) {
        CompositionLocalProvider(LocalDiscTilt provides homeTiltSource) {
        MusicSeekBarDisc(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                                                alpha = rackChromeFade
                                                scaleX = seekScaleAnim
                                                scaleY = seekScaleAnim
                                                if (!disc3d) transformOrigin = TransformOrigin((animatedDisc2CenterX / screenWidthDp).coerceIn(0f, 1f), (disc2CenterY / screenHeightDp).coerceIn(0f, 1f))
                                                if (disc3d) {
                                                // M530/M531: 支点の横は画面中央で左右を同じ水平面に揃え、縦は円盤中心の高さに
                                                // 合わせる（画面中央だと円盤が手前に来て大きく見えてしまうため）
                                                transformOrigin = TransformOrigin(0.5f, (disc2CenterY / screenHeightDp).coerceIn(-2f, 3f))
                                                rotationX = 40f + discTiltX.value * rackTiltFactor
                                                rotationY = discTiltY.value * rackTiltFactor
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
    }

    if (!hideDiscs) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .graphicsLayer {
                                                // M622: シーク拡大中は左アートワークを少し引っ込める
                                                val ls = 1f - (seekScaleAnim - 1f) * 0.65f
                                                scaleX = ls; scaleY = ls
                                                                                if (disc3d) {
                                                // M530/M531: 支点の横は画面中央で左右を同じ水平面に揃え、縦は円盤中心の高さに
                                                // 合わせる（画面中央だと円盤が手前に来て大きく見えてしまうため）
                                                transformOrigin = TransformOrigin(0.5f, (disc1CenterY / screenHeightDp).coerceIn(-2f, 3f))
                                                rotationX = 40f + discTiltX.value * rackTiltFactor
                                                rotationY = discTiltY.value * rackTiltFactor
                                                cameraDistance = 6.5f * density
                                            }
            }
    ) {
        if (!isRackShown) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val discC = Offset(animatedDisc1CenterX.dp.toPx(), disc1CenterY.dp.toPx())
                val discR = disc1RadiusDp.dp.toPx()
                // M496: 奥行き。円盤の下に落ちる柔らかい影と、ディスクだけにかけるアクセントのグロー
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent),
                        center = Offset(discC.x, discC.y + 16.dp.toPx()),
                        radius = discR * 1.05f
                    ),
                    radius = discR * 1.05f,
                    center = Offset(discC.x, discC.y + 16.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.30f + 0.16f * glowPulse.value), Color.Transparent),
                        center = discC,
                        radius = discR * (1.28f + 0.06f * glowPulse.value)
                    ),
                    radius = discR * (1.28f + 0.06f * glowPulse.value),
                    center = discC
                )
            }
        }
        CompositionLocalProvider(LocalDiscTilt provides homeTiltSource) {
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
            rackOpenRequest = rackOpenRequest,
            rackCloseRequest = rackCloseRequest,
            onThemeSettingsRequest = {
                repo.prefManager.requestSettingsPath("lyrics,music_art,music_theme")
                changePageWithTransition(0)
            }
        )
        }
    }
    }

    // ラック表示中の上部クローム（M227）: ✕とリピート｜シャッフルバー。傾く円盤側には置かず、曲一覧のソートバーの見た目（背景なし）に揃える
    if (isRackShown) {
        val barRepeatMode = if (isLocalPlayback) musicPlayerManager.repeatMode else music.externalRepeatMode
        val barShuffle = if (isLocalPlayback) musicPlayerManager.shuffleEnabled else music.externalShuffleEnabled
        Box(modifier = Modifier.fillMaxSize().zIndex(300f)) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = topPaddingDp + 48.dp, end = 20.dp).size(44.dp)
                    .clickable { rackCloseRequest++ },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(icon = LucideX, size = 24.dp, color = Color.White.copy(alpha = 0.9f))
            }
            Row(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 216.dp).fillMaxWidth().padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).clickable {
                        if (isLocalPlayback) musicPlayerManager.cycleRepeatMode() else music.cycleExternalRepeatMode()
                    }.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LucideIcon(
                        icon = if (barRepeatMode == 2) LucideRepeatOne else LucideRepeat,
                        size = 20.dp,
                        color = if (barRepeatMode != 0) accentColor else Color.White.copy(alpha = 0.55f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "リピート",
                        color = if (barRepeatMode != 0) accentColor else Color.White.copy(alpha = 0.85f),
                        fontSize = 15.sp,
                        letterSpacing = 1.0.sp
                    )
                }
                Box(modifier = Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.25f)))
                Row(
                    modifier = Modifier.weight(1f).clickable {
                        if (isLocalPlayback) musicPlayerManager.toggleShuffle() else music.toggleExternalShuffle()
                    }.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LucideIcon(
                        icon = LucideShuffle,
                        size = 20.dp,
                        color = if (barShuffle) accentColor else Color.White.copy(alpha = 0.55f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "シャッフル",
                        color = if (barShuffle) accentColor else Color.White.copy(alpha = 0.85f),
                        fontSize = 15.sp,
                        letterSpacing = 1.0.sp
                    )
                }
            }
        }
    }
}
