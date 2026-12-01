package com.example.nissingeppomusic.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.ui.components.dopaRainbowColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.withFrameMillis

// 歌詞まわりの表示部品を集めるファイル。
// 歌詞の取得・解析は LyricsManager、PV表示とブラウズは PvLyricUi、ステータスバー歌詞は LyricsOverlayService が担当。

// 複数行モードの歌詞表示
@Composable
fun LauncherMultiLineLyrics(
    lines: List<LyricLine>,
    positionMs: Long,
    lyricOffsetMs: Long,
    translationEnabled: Boolean,
    translations: List<String>?,
    fontFamily: FontFamily?,
    enFontFamily: FontFamily? = null,
    lyricWeight: FontWeight,
    accentColor: Color,
    subColor: Color = accentColor,
    thirdColor: Color = accentColor,
    accentGlow: Boolean = false,
    karaokeUnderlay: Boolean = true,
    underlayHaloDp: Float = 0.75f,
    screenWidthDp: Float,
    topPaddingDp: Dp,
    dopagaki: Boolean = false,
    inLayoutPart: Boolean = false
) {
    val multiLines = lines
    // ドパガキ中もサイズは通常のまま。今の行にだけ虹色グローをかける
    val curBase = 30f
    val sideBase = 18f
    // 色・影・字間は歌詞ページ（標準）表示に合わせる: 影は黒の柔らかい影が基本で、グロー設定時のみアクセント色
    val curShadow = when {
        dopagaki -> Shadow(color = dopaRainbowColor(seed = 17).copy(alpha = 0.9f), blurRadius = 26f)
        accentGlow -> Shadow(color = accentColor, blurRadius = 14f)
        else -> Shadow(color = Color.Black.copy(alpha = 0.75f), blurRadius = 10f)
    }
    val sideShadow = Shadow(color = Color.Black.copy(alpha = 0.75f), blurRadius = 10f)
    val mPos = positionMs + lyricOffsetMs
    val mRaw = multiLines.indexOfLast { it.timeMs <= mPos }
    val mCur = multiLines.getOrNull(mRaw)
    val mNext = multiLines.getOrNull(mRaw + 1)
    val mInterlude = when {
        mCur == null -> true
        mNext == null -> (mPos - mCur.timeMs) > 8000
        else -> (mNext.timeMs - mCur.timeMs) > 15000 && (mPos - mCur.timeMs) > 5000
    }
    Crossfade(targetState = mRaw, animationSpec = tween(250), label = "multiLyrics") { rawIdx ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (inLayoutPart) 0.dp else 28.dp, end = 24.dp, top = if (inLayoutPart) 0.dp else topPaddingDp + 165.dp)
        ) {
            val prevText = multiLines.getOrNull(rawIdx - 1)?.text
            val curText = multiLines.getOrNull(rawIdx)?.text
            val nextText = multiLines.getOrNull(rawIdx + 1)?.text
            if (prevText != null) {
                Text(lyricMixedFontText(prevText, enFontFamily), color = Color.White.copy(alpha = 0.92f), fontSize = sideBase.sp, letterSpacing = 1.0.sp, style = LocalTextStyle.current.copy(fontFamily = fontFamily, shadow = sideShadow), modifier = Modifier.padding(start = 0.dp))
                if (translationEnabled) {
                    val trP = translations?.getOrNull(rawIdx - 1)
                    if (!trP.isNullOrBlank()) {
                        Text(trP, color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp, style = LocalTextStyle.current.copy(fontFamily = fontFamily))
                    }
                }
            } else {
                Spacer(Modifier.height(24.dp))
            }
            Spacer(Modifier.height(16.dp))
            val curLineObj = multiLines.getOrNull(rawIdx)
            if (!mInterlude && curLineObj != null) {
                KaraokeLyricText(
                    line = curLineObj,
                    positionMs = positionMs + lyricOffsetMs,
                    sungColor = sungColorWithFallback(accentColor, subColor, thirdColor),
                    baseColor = Color.White,
                    fontSize = curBase.sp,
                    fontWeight = lyricWeight,
                    fontFamily = fontFamily,
                    enFontFamily = enFontFamily,
                    letterSpacing = 1.0.sp,
                    maxLines = Int.MAX_VALUE,
                    shadow = curShadow,
                    sungUnderlay = karaokeUnderlay,
                    underlayHaloDp = underlayHaloDp,
                    modifier = Modifier.padding(start = 5.dp)
                )
            } else {
                Text(
                    text = lyricMixedFontText(if (mInterlude) "♪" else (curText ?: ""), enFontFamily),
                    color = Color.White,
                    fontSize = curBase.sp,
                    fontWeight = lyricWeight,
                    style = LocalTextStyle.current.copy(fontFamily = fontFamily, shadow = curShadow),
                    modifier = Modifier.padding(start = 5.dp)
                )
            }
            if (!mInterlude && curLineObj != null) {
                // 再生中の行の下に進行バー（歌詞ページ標準と同じ: 白18%の下地にアクセント色、24fps間引き＋外挿）
                val lineStartP = curLineObj.timeMs
                val lineEndP = multiLines.getOrNull(rawIdx + 1)?.timeMs ?: (lineStartP + 10000L)
                var barAnchorPos by remember(rawIdx) { mutableStateOf(positionMs + lyricOffsetMs) }
                var barAnchorWall by remember(rawIdx) { mutableStateOf(System.currentTimeMillis()) }
                LaunchedEffect(positionMs, lyricOffsetMs) {
                    barAnchorPos = positionMs + lyricOffsetMs
                    barAnchorWall = System.currentTimeMillis()
                }
                var barFrameMs by remember { mutableStateOf(System.currentTimeMillis()) }
                LaunchedEffect(rawIdx) {
                    var barLastWriteMs = 0L
                    while (true) {
                        withFrameMillis {
                            val now = System.currentTimeMillis()
                            if (now - barLastWriteMs >= 41L) {
                                val prevEst = barAnchorPos + (barFrameMs - barAnchorWall).coerceIn(0L, 350L)
                                val nextEst = barAnchorPos + (now - barAnchorWall).coerceIn(0L, 350L)
                                if (nextEst != prevEst) {
                                    barFrameMs = now
                                    barLastWriteMs = now
                                }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier.padding(start = 5.dp, top = 6.dp).fillMaxWidth(0.72f).height(3.dp)
                        .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(2.dp))
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(3.dp)
                            .graphicsLayer {
                                scaleX = run {
                                    val estP = barAnchorPos + (barFrameMs - barAnchorWall).coerceIn(0L, 350L)
                                    ((estP - lineStartP).toFloat() / (lineEndP - lineStartP).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                }
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                            }
                            .background(accentColor, RoundedCornerShape(2.dp))
                    )
                }
            }
            if (translationEnabled && !mInterlude) {
                val trC = translations?.getOrNull(rawIdx)
                if (!trC.isNullOrBlank()) {
                    Text(trC, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 5.dp, top = 4.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            if (nextText != null) {
                Text(lyricMixedFontText(nextText, enFontFamily), color = Color.White.copy(alpha = 0.92f), fontSize = sideBase.sp, letterSpacing = 1.0.sp, style = LocalTextStyle.current.copy(fontFamily = fontFamily, shadow = sideShadow), modifier = Modifier.padding(start = 10.dp))
                if (translationEnabled) {
                    val trN = translations?.getOrNull(rawIdx + 1)
                    if (!trN.isNullOrBlank()) {
                        Text(trN, color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
    }
}
