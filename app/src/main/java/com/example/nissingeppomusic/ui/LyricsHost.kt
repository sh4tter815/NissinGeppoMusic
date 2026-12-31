package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.CurrentArtworkHolder
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.MainActivity
import com.example.nissingeppomusic.data.LyricsManager
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.data.UpdateChecker
import com.example.nissingeppomusic.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

@Composable
fun MusicMultiLineLyrics(
    lines: List<LyricLine>,
    positionMs: Long,
    lyricOffsetMs: Long,
    translationEnabled: Boolean,
    translations: List<String>?,
    fontFamily: FontFamily?,
    enFontFamily: FontFamily? = null,
    lyricWeight: FontWeight,
    accentColor: Color,
    screenWidthDp: Float
) {
    val mPos = positionMs + lyricOffsetMs
    val mRaw = lines.indexOfLast { it.timeMs <= mPos }
    val mCur = lines.getOrNull(mRaw)
    val mNext = lines.getOrNull(mRaw + 1)
    val mInterlude = when {
        mCur == null -> true
        mNext == null -> (mPos - mCur.timeMs) > 8000
        else -> (mNext.timeMs - mCur.timeMs) > 15000 && (mPos - mCur.timeMs) > 5000
    }
    Crossfade(targetState = mRaw, animationSpec = tween(250), label = "multiLyrics") { rawIdx ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 215.dp)
        ) {
            val prevText = lines.getOrNull(rawIdx - 1)?.text
            val curText = lines.getOrNull(rawIdx)?.text
            val nextText = lines.getOrNull(rawIdx + 1)?.text
            if (prevText != null) {
                Text(prevText, color = Color.White.copy(alpha = 0.45f), fontSize = fitFontSizeSp(prevText, 18f, screenWidthDp - 48f).sp, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 0.dp))
                if (translationEnabled) {
                    val trP = translations?.getOrNull(rawIdx - 1)
                    if (!trP.isNullOrBlank()) {
                        Text(trP, color = Color.White.copy(alpha = 0.35f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily))
                    }
                }
            } else {
                Spacer(Modifier.height(24.dp))
            }
            Spacer(Modifier.height(16.dp))
            val curLineObj = lines.getOrNull(rawIdx)
            if (!mInterlude && curLineObj != null && curLineObj.words.isNotEmpty()) {
                KaraokeLyricText(
                    line = curLineObj,
                    positionMs = positionMs + lyricOffsetMs,
                    sungColor = accentColor,
                    baseColor = Color.White,
                    fontSize = fitFontSizeSp(curLineObj.text, 30f, screenWidthDp - 76f).sp,
                    fontWeight = lyricWeight,
                    fontFamily = fontFamily,
                    enFontFamily = enFontFamily,
                    letterSpacing = 3.sp,
                    shadow = Shadow(color = accentColor.copy(alpha = 0.8f), blurRadius = 16f),
                    modifier = Modifier.padding(start = 28.dp)
                )
            } else {
                Text(
                    text = if (mInterlude) "♪" else (curText ?: ""),
                    color = Color.White,
                    fontSize = fitFontSizeSp(if (mInterlude) "♪" else (curText ?: ""), 30f, screenWidthDp - 76f).sp,
                    fontWeight = lyricWeight,
                    letterSpacing = 3.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = LocalTextStyle.current.copy(fontFamily = fontFamily, shadow = Shadow(color = accentColor.copy(alpha = 0.8f), blurRadius = 16f)),
                    modifier = Modifier.padding(start = 28.dp)
                )
            }
            if (translationEnabled && !mInterlude) {
                val trC = translations?.getOrNull(rawIdx)
                if (!trC.isNullOrBlank()) {
                    Text(trC, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 28.dp, top = 4.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            if (nextText != null) {
                Text(nextText, color = Color.White.copy(alpha = 0.45f), fontSize = fitFontSizeSp(nextText, 18f, screenWidthDp - 104f).sp, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 56.dp))
                if (translationEnabled) {
                    val trN = translations?.getOrNull(rawIdx + 1)
                    if (!trN.isNullOrBlank()) {
                        Text(trN, color = Color.White.copy(alpha = 0.35f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 56.dp))
                    }
                }
            }
        }
    }
}

// 横画面ボタンのアイコン（スマートフォンを横向きにした形）
private val LucideSmartphoneLandscape = LucideDraw(
    listOf(
        "M2 7a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2z",
        "M18 12h.01"
    )
)

// 歌詞ページのクローム（全体表示ボタン／表示切替タブ／マイクボタン／カラオケテロップ）。
// MainLauncherScreen から切り出し（Method too large 対策）。
@androidx.compose.runtime.Composable
fun BoxScope.LyricsBrowseChrome(
    isLyricsBrowsingState: androidx.compose.runtime.MutableState<Boolean>,
    browsePvModeState: androidx.compose.runtime.MutableState<Boolean>,
    browseFullscreenState: androidx.compose.runtime.MutableState<Boolean>,
    browseLandscapeState: androidx.compose.runtime.MutableState<Boolean>,
    browseCrt43State: androidx.compose.runtime.MutableState<Boolean>,
    karaokeVcLevelState: androidx.compose.runtime.MutableState<Float>,
    karaokeVcWidthState: androidx.compose.runtime.MutableState<Float>,
    karaokeVcHighCutState: androidx.compose.runtime.MutableState<Float>,
    karaokeInterludeBypassState: androidx.compose.runtime.MutableState<Boolean>,
    karaokeVcEnabledState: androidx.compose.runtime.MutableState<Boolean>,
    karaokeVcMidBoostState: androidx.compose.runtime.MutableState<Float>,
    karaokeBandLowState: androidx.compose.runtime.MutableState<Float>,
    karaokeBandHighState: androidx.compose.runtime.MutableState<Float>,
    onOpenKaraokeSettings: () -> Unit,
    karaokeKeyState: androidx.compose.runtime.MutableState<Int>,
    karaokeSpeedState: androidx.compose.runtime.MutableState<Float>,
    karaokeMode: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    accentGlow: Boolean,
    activeLyricsLines: List<com.example.nissingeppomusic.data.LyricLine>?,
    activePositionMs: Long,
    activeOffsetMs: Long,
    activeTitle: String,
    activeArtist: String,
    activeTitleEn: String,
    bottomPaddingDp: androidx.compose.ui.unit.Dp,
    topPaddingDp: androidx.compose.ui.unit.Dp,
    effectiveSub: androidx.compose.ui.graphics.Color,
    effectiveThird: androidx.compose.ui.graphics.Color,
    isLocalPlayback: Boolean,
    karaokeHalo: Float,
    karaokeUnderlay: Boolean,
    lyricsEnFontFamily: androidx.compose.ui.text.font.FontFamily?,
    lyricsFontFamily: androidx.compose.ui.text.font.FontFamily?,
    music: MusicController,
    musicPlayerManager: com.example.nissingeppomusic.data.MusicPlayerManager,
    pagesLyricWeight: androidx.compose.ui.text.font.FontWeight,
    repo: com.example.nissingeppomusic.data.AppRepository,
    subColor: androidx.compose.ui.graphics.Color,
    thirdColor: androidx.compose.ui.graphics.Color,
    exitKaraokeMode: () -> Unit,
    toggleKaraokeMode: () -> Unit,
    onPvMenuOpen: () -> Unit,
    activeAlbum: String,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
    tiltX: androidx.compose.runtime.State<Float>? = null,
    tiltY: androidx.compose.runtime.State<Float>? = null
) {
    var isLyricsBrowsing by isLyricsBrowsingState
    var browsePvMode by browsePvModeState
    var browseFullscreen by browseFullscreenState
    var browseLandscape by browseLandscapeState
    var browseCrt43 by browseCrt43State
    var karaokeVcLevel by karaokeVcLevelState
    var karaokeVcWidth by karaokeVcWidthState
    var karaokeVcHighCut by karaokeVcHighCutState
    var karaokeInterludeBypass by karaokeInterludeBypassState
    var karaokeVcEnabled by karaokeVcEnabledState
    var karaokeVcMidBoost by karaokeVcMidBoostState
    var karaokeBandLow by karaokeBandLowState
    var karaokeBandHigh by karaokeBandHighState
    var karaokeKey by karaokeKeyState
    var karaokeSpeed by karaokeSpeedState
    // 横画面ではナビゲーションバーが左右どちらかの端に出る。右端の余白にその分を足して、ボタンが被らないようにする
    val chromeConfig = LocalConfiguration.current
    val chromeLandscape = chromeConfig.screenWidthDp > chromeConfig.screenHeightDp
    val chromeDensity = androidx.compose.ui.platform.LocalDensity.current
    val chromeLayoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val navEndInsetDp = with(chromeDensity) {
        androidx.compose.foundation.layout.WindowInsets.navigationBars.getRight(chromeDensity, chromeLayoutDirection).toDp()
    }
    // カラオケモード中は「詳細設定」（音質ダイアログのカラオケカテゴリを開く）。切り替えバーと被らないよう、バーの上に置く（M407）
    // 中央寄せは横幅いっぱいの外箱で担保する（M411: ラップ幅の箱だと中心がズレて見えたため）
    if (isLyricsBrowsing && karaokeMode && !browseFullscreen) {
        Box(
            modifier = Modifier
                .align(if (chromeLandscape) Alignment.CenterStart else Alignment.BottomCenter)
                .then(if (chromeLandscape) Modifier.fillMaxWidth(0.36f) else Modifier.fillMaxWidth())
                .padding(top = if (chromeLandscape) 176.dp else 0.dp, bottom = if (chromeLandscape) 0.dp else bottomPaddingDp + 100.dp)
                .zIndex(300f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    // M683: 詳細設定ボタンは半透明に
                    .background(Color(0xFF263238).copy(alpha = 0.45f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                    .pressScale()
                    .clickable { onOpenKaraokeSettings() },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                ) {
                    LucideIcon(LucideSettings, size = 16.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "詳細設定",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
    // 歌詞ページ内の表示切り替えタブ（カラオケ／標準／PV の3択、M407）。没入中は隠す
    if (isLyricsBrowsing && !browseFullscreen) {
        val pillContent: @androidx.compose.runtime.Composable () -> Unit = {
            // 背景なし・区切り線のバー式に統一（ヘッダーの3ボタンと同じ見た目、M361）
            Row(verticalAlignment = Alignment.CenterVertically) {
                val segments = listOf(
                    Triple(LucideMic, "カラオケ", karaokeMode),
                    Triple(LucideListMusic, "標準", !karaokeMode && !browsePvMode),
                    Triple(LucideClapperboard, "PV", !karaokeMode && browsePvMode)
                )
                segments.forEachIndexed { idx, (icon, label, selected) ->
                    if (idx > 0) {
                        Box(modifier = Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.25f)))
                    }
                    val tint = if (selected) accentColor else Color.White.copy(alpha = 0.55f)
                    Row(
                        modifier = Modifier
                            .pressScale()
                            .clickable {
                                when (idx) {
                                    0 -> if (!karaokeMode) toggleKaraokeMode()
                                    1 -> { exitKaraokeMode(); browsePvMode = false }
                                    else -> { exitKaraokeMode(); browsePvMode = true }
                                }
                            }
                            .padding(horizontal = if (chromeLandscape) 10.dp else 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LucideIcon(
                            icon = icon,
                            size = 16.dp,
                            color = tint
                        )
                        // M695: 選択中のタブだけ文字を出す（アプリ全体のタブ共通ルール）
                        AnimatedVisibility(
                            visible = selected,
                            enter = expandHorizontally() + fadeIn(),
                            exit = shrinkHorizontally() + fadeOut()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    color = tint,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        if (chromeLandscape) {
            // M683: 横画面2カラムの左カラム内、ヘッダー＋再生バーの下に置く
            Box(
                modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(0.36f).padding(top = 116.dp).zIndex(300f),
                contentAlignment = Alignment.TopCenter
            ) { pillContent() }
        } else {
            // 横幅いっぱいの箱で中央に置く（M411: ラップ幅の箱だと中心がズレて見えたため）
            Box(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = bottomPaddingDp + 48.dp).zIndex(300f),
                contentAlignment = Alignment.Center
            ) { pillContent() }
        }
    }

    // 歌詞ページ右上: ✕／没入（ヘッダー等を隠す）／横画面ボタン（標準・PV共通の位置）
    if (isLyricsBrowsing && !karaokeMode) {
        Column(
            modifier = (if (chromeLandscape) Modifier.align(Alignment.CenterEnd)
                else Modifier.align(Alignment.TopEnd).padding(top = topPaddingDp + 48.dp))
                .padding(end = 22.dp + navEndInsetDp)
                .zIndex(300f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .pressScale()
                    .clickable { isLyricsBrowsing = false },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(LucideX, size = 26.dp, color = Color.White.copy(alpha = 0.8f))
            }
            if (!chromeLandscape && !browseFullscreen && isLocalPlayback) {
                // 再生バー（M468）と被らないよう、没入・横画面ボタンをバーの分だけ下げる（M470）
                Spacer(Modifier.height(40.dp))
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .pressScale()
                    .clickable { browseFullscreen = !browseFullscreen },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(if (browseFullscreen) LucideMinimize else LucideMaximize, size = 24.dp, color = Color.White.copy(alpha = 0.8f))
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .pressScale()
                    .clickable { browseLandscape = !browseLandscape; if (!browseLandscape) browseCrt43 = false },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(LucideSmartphoneLandscape, size = 24.dp, color = if (browseLandscape) accentColor else Color.White.copy(alpha = 0.8f))
            }
            if (chromeLandscape) {
                // ブラウン管最適化（4:3）: 横画面のときだけ出す（M688）
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .pressScale()
                        .clickable { browseCrt43 = !browseCrt43 },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "4:3", color = if (browseCrt43) accentColor else Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // PV表示中（非没入）: ホームと同じ共通ヘッダー（SongInfoHeader、M251でデザイン統一）と右下の☰を出す。
    // メニューの実体は標準側にしか無いため、☰は標準へ切り替えてメニューを開く動作にする
    if (isLyricsBrowsing && browsePvMode && !browseFullscreen && !karaokeMode) {
        if (activeTitle.isNotBlank()) {
            SongInfoHeader(
                info = SongHeaderInfo(
                    key = "pv:" + activeTitle + "|" + activeArtist,
                    artwork = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art,
                    title = activeTitle,
                    artist = activeArtist,
                    album = activeAlbum
                ),
                isFavorite = isFavorite,
                accentGlow = accentGlow,
                onFavoriteClick = onFavoriteClick,
                sampleRateHz = if (isLocalPlayback) musicPlayerManager.currentSampleRate else 0,
                bitsPerSample = if (isLocalPlayback) musicPlayerManager.currentBitsPerSample else 0,
                bitrateKbps = if (isLocalPlayback) musicPlayerManager.currentBitrateKbps else 0,
                status = SongHeaderStatus.NOW_PLAYING,
                accentColor = accentColor,
                stacked = browseCrt43 && chromeLandscape,
                sourceApp = if (!isLocalPlayback) music.sourceAppName.ifBlank { null } else null,
                modifier = if (chromeLandscape) {
                    // M683: 横画面2カラムの左カラムに収める
                    Modifier.align(Alignment.CenterStart).fillMaxWidth(0.36f).zIndex(300f).padding(start = 20.dp, bottom = 116.dp, end = 8.dp)
                } else {
                    Modifier.align(Alignment.TopStart).fillMaxWidth().zIndex(300f).padding(start = 28.dp, top = topPaddingDp + 48.dp, end = 56.dp)
                }
            )
        }
        Box(
            modifier = (if (chromeLandscape) Modifier.align(Alignment.CenterStart).fillMaxWidth(0.36f).padding(end = 64.dp, top = 176.dp)
                else Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = bottomPaddingDp + 42.dp))
                .zIndex(300f)
                .then(if (chromeLandscape) Modifier.height(52.dp) else Modifier.size(52.dp))
                .pressScale()
                .clickable { onPvMenuOpen() },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(LucideMenu, size = 26.dp, color = Color.White.copy(alpha = 0.85f))
        }
    }

    // 歌詞ページの再生コントロール（M468）: ヘッダーの真下に控えめに置く。
    // 標準・PV・カラオケ共通（M470）。外部再生（Spotify等）では出さない
    if (isLyricsBrowsing && !browseFullscreen && isLocalPlayback) {
        LyricsPlaybackBar(
            player = musicPlayerManager,
            accentColor = accentColor,
            modifier = Modifier
                .align(if (chromeLandscape) Alignment.CenterStart else Alignment.TopStart)
                .then(if (chromeLandscape) Modifier.fillMaxWidth(0.36f) else Modifier.fillMaxWidth())
                .padding(start = 28.dp, end = if (chromeLandscape) 4.dp else 28.dp, top = if (chromeLandscape) 0.dp else topPaddingDp + 122.dp)
                .offset(y = if (chromeLandscape && browseCrt43) (-56).dp else 0.dp)
                .zIndex(295f)
        )
    }

    // カラオケモード: テロップ表示（下部2行・ワイプ）
    if (isLyricsBrowsing && karaokeMode) {
        Box(modifier = Modifier.fillMaxSize().zIndex(290f)) {
            KaraokeTelopOverlay(
                lines = activeLyricsLines ?: emptyList(),
                positionMs = activePositionMs,
                lyricOffsetMs = activeOffsetMs,
                fontFamily = lyricsFontFamily,
                enFontFamily = lyricsEnFontFamily,
                lyricWeight = pagesLyricWeight,
                accentColor = accentColor,
                subColor = effectiveSub,
                thirdColor = effectiveThird,
                accentGlow = accentGlow,
                karaokeUnderlay = karaokeUnderlay,
                underlayHaloDp = karaokeHalo,
                artwork = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art,
                title = activeTitle,
                artist = activeArtist,
                subTitle = activeTitleEn,
                album = activeAlbum,
                isFavorite = isFavorite,
                onFavoriteClick = onFavoriteClick,
                topPaddingDp = topPaddingDp,
                isFullscreen = browseFullscreen,
                onToggleFullscreen = { browseFullscreen = !browseFullscreen },
                landscapeMode = browseLandscape,
                onToggleLandscape = { browseLandscape = !browseLandscape; if (!browseLandscape) browseCrt43 = false },
                crt43Mode = browseCrt43,
                onToggleCrt43 = { browseCrt43 = !browseCrt43 },
                onClose = { isLyricsBrowsing = false },
                showControls = !browseFullscreen,
                controlsEnabled = isLocalPlayback,
                vocalCancelLevel = karaokeVcLevel,
                onVocalCancelLevelChange = { karaokeVcLevel = it; repo.prefManager.setVocalCancelLevel(it) },
                vocalCancelWidth = karaokeVcWidth,
                onVocalCancelWidthChange = { karaokeVcWidth = it; repo.prefManager.setVocalCancelWidth(it) },
                vocalCancelHighCut = karaokeVcHighCut,
                onVocalCancelHighCutChange = { karaokeVcHighCut = it; repo.prefManager.setVocalCancelHighCut(it) },
                interludeBypass = karaokeInterludeBypass,
                interludeArtEnabled = repo.prefManager.isPvInterludeArtEnabled(),
                isPlaying = musicPlayerManager.isPlaying,
                onToggleInterludeBypass = { val v = !karaokeInterludeBypass; karaokeInterludeBypass = v; repo.prefManager.setInterludeBypassEnabled(v) },
                vocalCancelEnabled = karaokeVcEnabled,
                onToggleVocalCancel = { val v = !karaokeVcEnabled; karaokeVcEnabled = v; repo.prefManager.setVocalCancelEnabled(v) },
                vocalCancelMidBoost = karaokeVcMidBoost,
                onVocalCancelMidBoostChange = { karaokeVcMidBoost = it; repo.prefManager.setVocalCancelMidBoost(it) },
                vocalBandLowHz = karaokeBandLow,
                vocalBandHighHz = karaokeBandHigh,
                onVocalBandChange = { lo, hi -> karaokeBandLow = lo; karaokeBandHigh = hi; repo.prefManager.setVocalBandLowHz(lo); repo.prefManager.setVocalBandHighHz(hi) },
                onOpenKaraokeSettings = onOpenKaraokeSettings,
                keySemitones = karaokeKey,
                onKeySemitonesChange = { karaokeKey = it; repo.prefManager.setKeySemitones(it); musicPlayerManager.applyPlaybackTuning() },
                speed = karaokeSpeed,
                onSpeedChange = { karaokeSpeed = it; repo.prefManager.setPlaybackSpeed(it); musicPlayerManager.applyPlaybackTuning() }
            )
        }
    }
}

// 歌詞ブラウズ本体（LyricsBrowseOverlay への配線）。
// MainLauncherScreen から切り出し（Method too large 対策）。
@androidx.compose.runtime.Composable
fun LyricsBrowseOverlayHost(
    isLyricsBrowsingState: androidx.compose.runtime.MutableState<Boolean>,
    browseFullscreenState: androidx.compose.runtime.MutableState<Boolean>,
    browseCrt43State: androidx.compose.runtime.MutableState<Boolean>,
    pvEnabledState: androidx.compose.runtime.MutableState<Boolean>,
    lyricsMasterEnabledState: androidx.compose.runtime.MutableState<Boolean>,
    karaokeUnderlayState: androidx.compose.runtime.MutableState<Boolean>,
    lyricsBoldUiState: androidx.compose.runtime.MutableState<Boolean>,
    boldScopeUiState: androidx.compose.runtime.MutableState<String>,
    lyricOffsetMsState: androidx.compose.runtime.MutableState<Long>,
    translationEnabledState: androidx.compose.runtime.MutableState<Boolean>,
    lyricsSongUriState: androidx.compose.runtime.MutableState<String?>,
    lyricsLinesState: androidx.compose.runtime.MutableState<List<com.example.nissingeppomusic.data.LyricLine>?>,
    showLyricSearchState: androidx.compose.runtime.MutableState<Boolean>,
    lyricsRefreshTickState: androidx.compose.runtime.MutableState<Int>,
    isLocalPlayback: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    accentGlow: Boolean,
    activeAlbum: String,
    activeArtist: String,
    activeDurationMs: Long,
    activeLyricsLines: List<com.example.nissingeppomusic.data.LyricLine>?,
    activeLyricsLoading: Boolean,
    activeLyricsSource: String,
    activeOffsetMs: Long,
    activePositionMs: Long,
    activeTitle: String,
    activeTranslations: List<String>?,
    context: android.content.Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    currentFontFamily: androidx.compose.ui.text.font.FontFamily?,
    effectiveSub: androidx.compose.ui.graphics.Color,
    effectiveThird: androidx.compose.ui.graphics.Color,
    karaokeHalo: Float,
    lyricsBrowseStartIndex: Int,
    lyricsEnFontFamily: androidx.compose.ui.text.font.FontFamily?,
    lyricsFontFamily: androidx.compose.ui.text.font.FontFamily?,
    music: MusicController,
    musicPlayerManager: com.example.nissingeppomusic.data.MusicPlayerManager,
    pagesLyricWeight: androidx.compose.ui.text.font.FontWeight,
    repo: com.example.nissingeppomusic.data.AppRepository,
    subColor: androidx.compose.ui.graphics.Color,
    thirdColor: androidx.compose.ui.graphics.Color,
    topPaddingDp: androidx.compose.ui.unit.Dp,
    browseMenuSignalState: androidx.compose.runtime.MutableIntState,
    timingEditorOpenState: androidx.compose.runtime.MutableState<Boolean>,
    positionProvider: () -> Long,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
    tiltX: androidx.compose.runtime.State<Float>? = null,
    tiltY: androidx.compose.runtime.State<Float>? = null
) {
    var isLyricsBrowsing by isLyricsBrowsingState
    var browseFullscreen by browseFullscreenState
    var pvEnabled by pvEnabledState
    var lyricsMasterEnabled by lyricsMasterEnabledState
    var launcherOverlayMode by remember { mutableStateOf(repo.prefManager.getPvOverlayMode()) }
    var karaokeUnderlay by karaokeUnderlayState
    var lyricsBoldUi by lyricsBoldUiState
    var boldScopeUi by boldScopeUiState
    var lyricOffsetMs by lyricOffsetMsState
    var translationEnabled by translationEnabledState
    var lyricsSongUri by lyricsSongUriState
    var lyricsLines by lyricsLinesState
    var showLyricSearch by showLyricSearchState
    var lyricsRefreshTick by lyricsRefreshTickState
    val timingSaveLocal: ((String, String?, (String) -> Unit) -> Unit)? = if (isLocalPlayback) {
        { text: String, chorusSub: String?, report: (String) -> Unit ->
            val localPath = musicPlayerManager.queue.getOrNull(musicPlayerManager.currentQueueIndex)?.filePath ?: ""
            report(if (LyricsManager.saveLocalLrcFile(localPath, text, chorusSub)) "OK" else "保存できませんでした")
        }
    } else null
    // M327: この曲の同名 .lrc（あれば）とその無視状態。歌詞メニューの「ローカルファイルを無視」用
    val localLrcPath = if (isLocalPlayback) {
        val fp = musicPlayerManager.queue.getOrNull(musicPlayerManager.currentQueueIndex)?.filePath
        LyricsManager.localLrcFile(fp)?.absolutePath
    } else {
        null
    }
    var localLrcIgnored by remember(localLrcPath) {
        mutableStateOf(localLrcPath?.let { repo.prefManager.isLocalLrcIgnored(it) } ?: false)
    }
    LyricsBrowseOverlay(
        lines = activeLyricsLines ?: emptyList(),
        tiltX = tiltX, tiltY = tiltY,
        timingEditorOpenState = timingEditorOpenState,
        positionProvider = positionProvider,
        emptyMessage = when {
            activeLyricsLines != null -> ""
            activeLyricsLoading -> "取得中…"
            else -> "歌詞なし"
        },
        startIndex = lyricsBrowseStartIndex,
        positionMs = activePositionMs,
        lyricOffsetMs = activeOffsetMs,
        onOffsetChange = { newOffset ->
            if (isLocalPlayback) {
                lyricOffsetMs = newOffset
                repo.prefManager.setLyricOffsetMs(activeTitle, activeArtist, newOffset)
            } else {
                music.lyricOffsetMs = newOffset
                repo.prefManager.setLyricOffsetMs(music.trackTitle, music.trackArtist, newOffset)
            }
        },
        fontFamily = lyricsFontFamily,
        lyricWeight = pagesLyricWeight,
        accentColor = accentColor,
        subColor = effectiveSub,
        thirdColor = effectiveThird,
        accentGlow = accentGlow && !karaokeUnderlay,
        topPaddingDp = topPaddingDp,
        source = activeLyricsSource,
        localLrcPath = localLrcPath,
        localLrcIgnored = localLrcIgnored,
        onToggleLocalLrcIgnore = {
            val p = localLrcPath
            if (p != null) {
                val v = !localLrcIgnored
                localLrcIgnored = v
                repo.prefManager.setLocalLrcIgnored(p, v)
                lyricsRefreshTick++
            }
        },
        translationEnabled = translationEnabled,
        translations = activeTranslations,
        onToggleTranslation = {
            translationEnabled = !translationEnabled
            repo.prefManager.setLyricTranslationEnabled(translationEnabled)
        },
        reverseScroll = repo.prefManager.isReverseScroll(),
        onSeek = { pos -> if (isLocalPlayback) musicPlayerManager.seekTo(pos) else music.seekTo(pos) },
        onRefresh = {
            LyricsManager.invalidateCache(context, activeTitle, activeArtist, activeAlbum)
            if (isLocalPlayback) {
                lyricsSongUri = null
                lyricsLines = null
                lyricsRefreshTick++
            } else {
                music.lyricLines = emptyList()
                music.currentLineText = ""
                music.refreshLyrics()
            }
            isLyricsBrowsing = false
        },
        onOpenSearch = { showLyricSearch = true },
        // M366: 「歌詞を再検索」ボタンは即リロードではなく、タグ検索ポップアップを開く
        onResearch = if (!activeLyricsLoading && activeLyricsLines == null) {
            { showLyricSearch = true }
        } else null,
        enFontFamily = lyricsEnFontFamily,
        uiFontFamily = currentFontFamily,
        onSaveEditedLyrics = { editedText, chorusSub ->
            LyricsManager.saveEditedLyrics(context, activeTitle, activeArtist, activeAlbum, editedText, chorusSub)
            if (isLocalPlayback) {
                // 取得済みフラグを戻さないと、Main 側の取得が「同じ曲」と判断して再取得しない
                lyricsSongUri = null
                lyricsLines = null
                lyricsRefreshTick++
            } else music.refreshLyrics()
        },
        onPublishLyrics = { lrcText, report ->
            coroutineScope.launch {
                val err = LyricsManager.publishToLrclib(
                    activeTitle, activeArtist, activeAlbum,
                    (activeDurationMs / 1000).toInt(), lrcText
                )
                report(if (err == null) "OK" else err)
            }
        },
        isPlaying = if (isLocalPlayback) musicPlayerManager.isPlaying else music.isPlaying,
        onPlayPause = { if (isLocalPlayback) musicPlayerManager.togglePlayPause() else music.togglePlayback() },
        durationMs = activeDurationMs,
        isLocal = isLocalPlayback,
        playbackSpeed = repo.prefManager.getPlaybackSpeed(),
        onSetSpeed = { repo.prefManager.setPlaybackSpeed(it) },
        onSaveLocalLrc = timingSaveLocal,
        artwork = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art,
        trackTitle = activeTitle,
        trackArtist = activeArtist,
        trackAlbum = activeAlbum,
        isFavorite = isFavorite,
        onFavoriteClick = onFavoriteClick,
        sampleRateHz = if (isLocalPlayback) musicPlayerManager.currentSampleRate else 0,
        bitsPerSample = if (isLocalPlayback) musicPlayerManager.currentBitsPerSample else 0,
        bitrateKbps = if (isLocalPlayback) musicPlayerManager.currentBitrateKbps else 0,
        sourceApp = if (!isLocalPlayback) music.sourceAppName.ifBlank { null } else null,
        isFullscreen = browseFullscreen,
        onToggleFullscreen = { browseFullscreen = !browseFullscreen },
        crt43Mode = browseCrt43State.value,
        pvEnabled = pvEnabled,
        onTogglePv = {
            pvEnabled = !pvEnabled
            repo.prefManager.setPvEnabled(pvEnabled)
        },
        homeLyricsEnabled = lyricsMasterEnabled,
        onToggleHomeLyrics = {
            lyricsMasterEnabled = !lyricsMasterEnabled
            repo.prefManager.setLyricsEnabled(lyricsMasterEnabled)
        },
        launcherOverlayEnabled = launcherOverlayMode != "off",
        onToggleLauncherOverlay = {
            if (launcherOverlayMode == "off") {
                val restoreMode = repo.prefManager.getPvOverlayLastMode()
                launcherOverlayMode = restoreMode
                repo.prefManager.setPvOverlayMode(restoreMode)
                // 設定を入れただけではサービスが起動せず表示されないことがあるため、ここでも起動する
                if (android.provider.Settings.canDrawOverlays(context)) {
                    com.example.nissingeppomusic.service.LyricsOverlayService.start(context)
                }
            } else {
                repo.prefManager.setPvOverlayLastMode(launcherOverlayMode)
                launcherOverlayMode = "off"
                repo.prefManager.setPvOverlayMode("off")
            }
        },
        karaokeUnderlay = karaokeUnderlay,
        onToggleKaraokeUnderlay = {
            karaokeUnderlay = !karaokeUnderlay
            repo.prefManager.setKaraokeUnderlayEnabled(karaokeUnderlay)
        },
        boldEnabled = lyricsBoldUi,
        onToggleBold = {
            lyricsBoldUi = !lyricsBoldUi
            repo.prefManager.setLyricsBold(lyricsBoldUi)
        },
        boldScope = boldScopeUi,
        onBoldScopeChange = { s ->
            boldScopeUi = s
            repo.prefManager.setLyricsBoldScope(s)
        },
        underlayHaloDp = karaokeHalo,
        onClose = { isLyricsBrowsing = false },
        menuOpenSignal = browseMenuSignalState.intValue,
        onMenuOpenSignalConsumed = { browseMenuSignalState.intValue = 0 }
    )
}


// 歌詞ブラウズの本体（オーバーレイ）とクロームをまとめて描く層。
// MainLauncherScreen から切り出し（Method too large 対策）。
@androidx.compose.runtime.Composable
fun LyricsBrowseLayer(
    isLyricsBrowsing: Boolean,
    isLyricsBrowsingState: androidx.compose.runtime.MutableState<Boolean>,
    browseFullscreenState: androidx.compose.runtime.MutableState<Boolean>,
    pvEnabledState: androidx.compose.runtime.MutableState<Boolean>,
    lyricsMasterEnabledState: androidx.compose.runtime.MutableState<Boolean>,
    karaokeUnderlayState: androidx.compose.runtime.MutableState<Boolean>,
    lyricsBoldUiState: androidx.compose.runtime.MutableState<Boolean>,
    boldScopeUiState: androidx.compose.runtime.MutableState<String>,
    lyricOffsetMsState: androidx.compose.runtime.MutableState<Long>,
    translationEnabledState: androidx.compose.runtime.MutableState<Boolean>,
    lyricsSongUriState: androidx.compose.runtime.MutableState<String?>,
    lyricsLinesState: androidx.compose.runtime.MutableState<List<com.example.nissingeppomusic.data.LyricLine>?>,
    showLyricSearchState: androidx.compose.runtime.MutableState<Boolean>,
    lyricsRefreshTickState: androidx.compose.runtime.MutableState<Int>,
    isLocalPlayback: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    accentGlow: Boolean,
    activeAlbum: String,
    activeArtist: String,
    activeDurationMs: Long,
    activeLyricsLines: List<com.example.nissingeppomusic.data.LyricLine>?,
    activeLyricsLoading: Boolean,
    activeLyricsSource: String,
    activeOffsetMs: Long,
    activePositionMs: Long,
    activeTitle: String,
    activeTitleEn: String = "",
    activeTranslations: List<String>?,
    context: android.content.Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    currentFontFamily: androidx.compose.ui.text.font.FontFamily?,
    effectiveSub: androidx.compose.ui.graphics.Color,
    effectiveThird: androidx.compose.ui.graphics.Color,
    karaokeHalo: Float,
    lyricsBrowseStartIndex: Int,
    lyricsEnFontFamily: androidx.compose.ui.text.font.FontFamily?,
    lyricsFontFamily: androidx.compose.ui.text.font.FontFamily?,
    music: MusicController,
    musicPlayerManager: com.example.nissingeppomusic.data.MusicPlayerManager,
    pagesLyricWeight: androidx.compose.ui.text.font.FontWeight,
    repo: com.example.nissingeppomusic.data.AppRepository,
    subColor: androidx.compose.ui.graphics.Color,
    thirdColor: androidx.compose.ui.graphics.Color,
    topPaddingDp: androidx.compose.ui.unit.Dp,
    browseMenuSignalState: androidx.compose.runtime.MutableIntState,
    timingEditorOpenState: androidx.compose.runtime.MutableState<Boolean>,
    positionProvider: () -> Long,
    browsePvModeState: androidx.compose.runtime.MutableState<Boolean>,
    browseLandscapeState: androidx.compose.runtime.MutableState<Boolean>,
    browseCrt43State: androidx.compose.runtime.MutableState<Boolean>,
    karaokeVcLevelState: androidx.compose.runtime.MutableState<Float>,
    tiltX: androidx.compose.runtime.State<Float>? = null,
    tiltY: androidx.compose.runtime.State<Float>? = null,
    karaokeVcWidthState: androidx.compose.runtime.MutableState<Float>,
    karaokeVcHighCutState: androidx.compose.runtime.MutableState<Float>,
    karaokeInterludeBypassState: androidx.compose.runtime.MutableState<Boolean>,
    karaokeVcEnabledState: androidx.compose.runtime.MutableState<Boolean>,
    karaokeVcMidBoostState: androidx.compose.runtime.MutableState<Float>,
    karaokeBandLowState: androidx.compose.runtime.MutableState<Float>,
    karaokeBandHighState: androidx.compose.runtime.MutableState<Float>,
    onOpenKaraokeSettings: () -> Unit,
    karaokeKeyState: androidx.compose.runtime.MutableState<Int>,
    karaokeSpeedState: androidx.compose.runtime.MutableState<Float>,
    karaokeMode: Boolean,
    karaokeUnderlay: Boolean,
    bottomPaddingDp: androidx.compose.ui.unit.Dp,
    exitKaraokeMode: () -> Unit,
    toggleKaraokeMode: () -> Unit,
    onPvMenuOpen: () -> Unit,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit
) {
    // ブラウン管最適化（4:3）: 横画面中だけ歌詞領域を中央の4:3へ絞り、左右を黒帯にする（M688）
    val crtConfig = androidx.compose.ui.platform.LocalConfiguration.current
    val crtActive = browseCrt43State.value && crtConfig.screenWidthDp > crtConfig.screenHeightDp
    // 4:3の外側は背景画像をそのまま見せる（暗転させない、M691）
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
    Box(
        modifier = if (crtActive) Modifier.fillMaxHeight().aspectRatio(4f / 3f) else Modifier.fillMaxSize()
    ) {
    if (isLyricsBrowsing) {
        if (browsePvModeState.value && !karaokeMode) {
            // PVモード: 標準リスト（オーバーレイ本体）は出さず、PVレイヤーだけを描く。
            // メニューやエディタの実体は標準側にあるため、クロームの☰で標準へ戻して開く設計
            val browsePvLines = activeLyricsLines
            // 横画面＋没入のときだけ PV を画面いっぱいに広げる（文字の上限サイズを引き上げる）
            val browsePvBigText = browseFullscreenState.value && androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
            // PVの歌詞は画面の縦中央に置く（従来は上から195dp固定で、上寄りになっていた）
            val browsePvTopDp = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.5f - 75f).dp.coerceAtLeast(0.dp)
            if (browsePvLines != null) {
                // M683: 横画面2カラムではPVは右64%。没入では全画面
                val pvConfig = androidx.compose.ui.platform.LocalConfiguration.current
                val pvTwoColumn = pvConfig.screenWidthDp > pvConfig.screenHeightDp && !browseFullscreenState.value
                Box(
                    modifier = Modifier.fillMaxSize()
                        .padding(start = if (pvTwoColumn) (pvConfig.screenWidthDp * 0.36f).dp else 0.dp)
                ) {
                LyricsPvLayer(
                    lines = browsePvLines,
                    positionMs = activePositionMs,
                    lyricOffsetMs = activeOffsetMs,
                    bold = lyricsBoldUiState.value && boldScopeUiState.value != "pages",
                    fontFamily = lyricsFontFamily,
                    accentColor = accentColor,
                    subColor = effectiveSub,
                    // M696: 4:3時は枠の実幅（高さ×4/3）で文字を組む。画面幅のままだと右にはみ出す
                    screenWidthDp = (if (crtActive) crtConfig.screenHeightDp * 4f / 3f else pvConfig.screenWidthDp.toFloat()) * if (pvTwoColumn) 0.64f else 1f,
                    translationEnabled = translationEnabledState.value,
                    translations = activeTranslations,
                    pvTopDp = browsePvTopDp,
                    bigText = browsePvBigText,
                    interludeTopDp = (browsePvTopDp - 20.dp).coerceAtLeast(0.dp),
                    translationTopDp = browsePvTopDp + 155.dp,
                    partsEntry = repo.prefManager.isPvPartsEntryEnabled(),
                    enFontFamily = lyricsEnFontFamily,
                    onSeek = { pos -> if (isLocalPlayback) musicPlayerManager.seekTo(pos) else music.seekTo(pos) },
                    onNextTrack = {
                        if (isLocalPlayback) {
                            val qi = musicPlayerManager.currentQueueIndex
                            if (qi >= 0) musicPlayerManager.playAtQueuePosition(qi + 1)
                        }
                    },
                    pvFontScale = repo.prefManager.getPvFontScale(),
                    pvBaseColor = when (repo.prefManager.getPvTextColor()) {
                        "accent" -> accentColor
                        "black" -> Color.Black
                        else -> Color.White
                    },
                    pvInterludeArt = repo.prefManager.isPvInterludeArtEnabled(),
                    songTitle = activeTitle,
                    songArtist = activeArtist,
                    songSubTitle = activeTitleEn
                )
                }
            }
        } else if (!karaokeMode) {
        LyricsBrowseOverlayHost(
            isLyricsBrowsingState = isLyricsBrowsingState,
            browseFullscreenState = browseFullscreenState,
            browseCrt43State = browseCrt43State,
            pvEnabledState = pvEnabledState,
            lyricsMasterEnabledState = lyricsMasterEnabledState,
            karaokeUnderlayState = karaokeUnderlayState,
            lyricsBoldUiState = lyricsBoldUiState,
            boldScopeUiState = boldScopeUiState,
            lyricOffsetMsState = lyricOffsetMsState,
            translationEnabledState = translationEnabledState,
            lyricsSongUriState = lyricsSongUriState,
            lyricsLinesState = lyricsLinesState,
            showLyricSearchState = showLyricSearchState,
            lyricsRefreshTickState = lyricsRefreshTickState,
            isLocalPlayback = isLocalPlayback,
            accentColor = accentColor,
            accentGlow = accentGlow,
            activeAlbum = activeAlbum,
            activeArtist = activeArtist,
            activeDurationMs = activeDurationMs,
            activeLyricsLines = activeLyricsLines,
            activeLyricsLoading = activeLyricsLoading,
            activeLyricsSource = activeLyricsSource,
            activeOffsetMs = activeOffsetMs,
            activePositionMs = activePositionMs,
            activeTitle = activeTitle,
            activeTranslations = activeTranslations,
            context = context,
            coroutineScope = coroutineScope,
            currentFontFamily = currentFontFamily,
            effectiveSub = effectiveSub,
            effectiveThird = effectiveThird,
            karaokeHalo = karaokeHalo,
            lyricsBrowseStartIndex = lyricsBrowseStartIndex,
            lyricsEnFontFamily = lyricsEnFontFamily,
            lyricsFontFamily = lyricsFontFamily,
            music = music,
            musicPlayerManager = musicPlayerManager,
            pagesLyricWeight = pagesLyricWeight,
            repo = repo,
            subColor = subColor,
            thirdColor = thirdColor,
            topPaddingDp = topPaddingDp,
            browseMenuSignalState = browseMenuSignalState,
            timingEditorOpenState = timingEditorOpenState,
            positionProvider = positionProvider,
            isFavorite = isFavorite,
            onFavoriteClick = onFavoriteClick,
            tiltX = tiltX, tiltY = tiltY
        )
        }
    }
    // タイミング作成エディタ表示中はクローム（✕列・マイク・ピル）を全部隠す
    if (!timingEditorOpenState.value) {
        Box(modifier = Modifier.fillMaxSize().zIndex(300f)) {
            LyricsBrowseChrome(
            activeTitleEn = activeTitleEn,
            isLyricsBrowsingState = isLyricsBrowsingState,
            browsePvModeState = browsePvModeState,
            browseFullscreenState = browseFullscreenState,
            browseLandscapeState = browseLandscapeState,
            browseCrt43State = browseCrt43State,
            karaokeVcLevelState = karaokeVcLevelState,
            karaokeVcWidthState = karaokeVcWidthState,
            karaokeVcHighCutState = karaokeVcHighCutState,
            karaokeInterludeBypassState = karaokeInterludeBypassState,
            karaokeVcEnabledState = karaokeVcEnabledState,
            karaokeVcMidBoostState = karaokeVcMidBoostState,
            karaokeBandLowState = karaokeBandLowState,
            karaokeBandHighState = karaokeBandHighState,
            onOpenKaraokeSettings = onOpenKaraokeSettings,
            karaokeKeyState = karaokeKeyState,
            karaokeSpeedState = karaokeSpeedState,
            karaokeMode = karaokeMode,
            accentColor = accentColor,
            accentGlow = accentGlow,
            activeLyricsLines = activeLyricsLines,
            activePositionMs = activePositionMs,
            activeOffsetMs = activeOffsetMs,
            activeTitle = activeTitle,
            activeArtist = activeArtist,
            bottomPaddingDp = bottomPaddingDp,
            topPaddingDp = topPaddingDp,
            effectiveSub = effectiveSub,
            effectiveThird = effectiveThird,
            isLocalPlayback = isLocalPlayback,
            karaokeHalo = karaokeHalo,
            karaokeUnderlay = karaokeUnderlay,
            lyricsEnFontFamily = lyricsEnFontFamily,
            lyricsFontFamily = lyricsFontFamily,
            music = music,
            musicPlayerManager = musicPlayerManager,
            pagesLyricWeight = pagesLyricWeight,
            repo = repo,
            subColor = subColor,
            thirdColor = thirdColor,
            exitKaraokeMode = exitKaraokeMode,
            toggleKaraokeMode = toggleKaraokeMode,
            onPvMenuOpen = onPvMenuOpen,
            activeAlbum = activeAlbum,
            isFavorite = isFavorite,
            onFavoriteClick = onFavoriteClick
            )
        }
    }
}
    }
    }
