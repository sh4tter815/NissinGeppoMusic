package com.example.nissingeppomusic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.LyricLine

/**
 * ホーム画面（再生中ページ）の歌詞表示レイヤー（M217 で MergeScreen から分離した1区分）。
 * PVモード／歌詞の取得中／見つからなかった表示／複数行モードの4ブロックをまとめた集合体で、
 * 背景のすぐ上・他の要素の奥に描く。レイアウトエディタではこの単位を1パーツとして扱う想定。
 */
@Composable
fun HomeLyricsLayer(
    partsEntry: Boolean,
    lyricsPvMode: Boolean,
    showLyrics: Boolean,
    lyricsMasterEnabled: Boolean,
    currentPage: Int,
    isLyricsBrowsing: Boolean,
    isRackShown: Boolean,
    lyricsDisplayMode: String,
    lines: List<LyricLine>?,
    positionMs: Long,
    lyricOffsetMs: Long,
    lyricsLoading: Boolean,
    translations: List<String>?,
    translationEnabled: Boolean,
    notFoundMsgVisible: Boolean,
    lyricsBold: Boolean,
    boldScope: String,
    fontFamily: FontFamily,
    enFontFamily: FontFamily,
    lyricWeight: FontWeight,
    effectiveAccent: Color,
    accentColor: Color,
    effectiveSub: Color,
    effectiveThird: Color,
    accentGlow: Boolean,
    pvOffsetX: Float,
    pvEffWidth: Float,
    pvEffHeight: Float,
    pvTopOffset: Float,
    pvFontScale: Float,
    pvTextColorMode: String,
    pvRuby: Boolean,
    pvInterludeArt: Boolean,
    disc3d: Boolean,
    discTiltX: State<Float>,
    discTiltY: State<Float>,
    karaokeUnderlay: Boolean,
    karaokeHalo: Float,
    screenWidthDp: Float,
    topPaddingDp: Dp,
    onSeek: (Long) -> Unit,
    onNextTrack: () -> Unit
) {
    // 文字PV風レイヤー: 背景のすぐ上（他の要素の奥）に、行ごとに大きさ・傾き・位置を変えて大きく表示
    if (lyricsPvMode && showLyrics && lyricsMasterEnabled && currentPage == 1 && !isLyricsBrowsing && !isRackShown) {
        val pvLines = lines
        if (pvLines != null) {
            // M257: PVはレイアウト編集の枠（位置・幅・高さ）の中だけに描く。
            // 外側の Box が枠の形でクリップし、内側は画面全体サイズのまま絶対座標を保つことで、
            // LyricsPvLayer 内部の配置計算は従来どおりにしつつ、はみ出しだけを切り落とす
            Box(
                modifier = Modifier
                    .padding(start = (28f + pvOffsetX).coerceAtLeast(0f).dp, top = (topPaddingDp + 150.dp + pvTopOffset.dp).coerceAtLeast(0.dp))
                    .width(pvEffWidth.dp)
                    .height(pvEffHeight.dp)
                    .clipToBounds()
            ) {
                Box(
                    modifier = Modifier
                        .size(width = screenWidthDp.dp, height = 1200.dp)
                        .offset(x = (-(28f + pvOffsetX)).dp, y = (-(topPaddingDp.value + 150f + pvTopOffset)).dp)
                ) {
                LyricsPvLayer(
                    lines = pvLines,
                    positionMs = positionMs,
                    lyricOffsetMs = lyricOffsetMs,
                    bold = lyricsBold && boldScope != "pages",
                    fontFamily = fontFamily,
                    accentColor = effectiveAccent,
                    screenWidthDp = pvEffWidth,
                    translationEnabled = translationEnabled,
                    translations = translations,
                    pvTopDp = (195f + pvTopOffset).dp,
                    interludeTopDp = (175f + pvTopOffset).dp,
                    translationTopDp = 350.dp,
                    partsEntry = partsEntry,
                    enFontFamily = enFontFamily,
                    pvTilt3d = disc3d,
                    tiltX = discTiltX,
                    tiltY = discTiltY,
                    onSeek = onSeek,
                    onNextTrack = onNextTrack,
                    pvFontScale = pvFontScale * (pvEffHeight / 200f),
                    pvBaseColor = when (pvTextColorMode) {
                        "accent" -> effectiveAccent
                        "black" -> Color.Black
                        else -> Color.White
                    },
                    pvRuby = pvRuby,
                    pvInterludeArt = pvInterludeArt
                )
                }
            }
        }
    }

    // 歌詞の取得中は、PV／複数行モードでも前の曲の歌詞を残さず読み込み表示を出す
    if (showLyrics && lyricsMasterEnabled && currentPage == 1 && !isLyricsBrowsing && lyricsLoading && lines == null && lyricsDisplayMode != "line") {
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = 215.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(color = accentColor, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                Text(
                    text = "取得中…",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 15.sp,
                    style = LocalTextStyle.current.copy(fontFamily = fontFamily)
                )
            }
        }
    }

    if (showLyrics && lyricsMasterEnabled && currentPage == 1 && !isLyricsBrowsing && notFoundMsgVisible && lyricsDisplayMode != "line") {
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = 215.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "歌詞が見つかりませんでした",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 15.sp,
                style = LocalTextStyle.current.copy(fontFamily = fontFamily)
            )
        }
    }

    // 複数行モード: 円を下げてできた上の空白に、前・今・次の3行を表示（今の行が大きめ）
    if (lyricsDisplayMode == "multi" && showLyrics && lyricsMasterEnabled && currentPage == 1 && !isLyricsBrowsing) {
        val multiLines = lines
        if (multiLines != null) {
            LauncherMultiLineLyrics(
                lines = multiLines,
                positionMs = positionMs,
                lyricOffsetMs = lyricOffsetMs,
                translationEnabled = translationEnabled,
                translations = translations,
                fontFamily = fontFamily,
                enFontFamily = enFontFamily,
                lyricWeight = lyricWeight,
                accentColor = accentColor,
                subColor = effectiveSub,
                thirdColor = effectiveThird,
                accentGlow = accentGlow,
                karaokeUnderlay = karaokeUnderlay,
                underlayHaloDp = karaokeHalo,
                screenWidthDp = screenWidthDp,
                topPaddingDp = topPaddingDp,
            )
        }
    }
}
