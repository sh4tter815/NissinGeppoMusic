package com.example.nissingeppomusic.ui

import com.example.nissingeppomusic.data.isNoteOnlyLyricLine
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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
    isPlaying: Boolean = true,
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
    pvInterludeArt: Boolean,
    disc3d: Boolean,
    discTiltX: State<Float>,
    discTiltY: State<Float>,
    karaokeUnderlay: Boolean,
    karaokeHalo: Float,
    screenWidthDp: Float,
    topPaddingDp: Dp,
    onSeek: (Long) -> Unit,
    onNextTrack: () -> Unit,
    // 「暗」の暗転を画面全体ベールへ回すための受け渡し状態（M292）
    darkVeil: PvDarkVeilState? = null,
    // 曲名が歌詞に出てきたら途中で改行しないよう守る（M299）
    songTitle: String = "",
    songSubTitle: String = "",
    // タイトルコールのアーティスト名表示用（M418fix。ホームPV経路で渡し忘れていた）
    songArtist: String = ""
) {
    // ラック表示でPVを隠すときは、ぱっと消さずフェードで消す（M295）
    val rackFade by animateFloatAsState(
        targetValue = if (isRackShown) 0f else 1f,
        animationSpec = tween(durationMillis = 250),
        label = "pvRackFade"
    )
    // 文字PV風レイヤー: 背景のすぐ上（他の要素の奥）に、行ごとに大きさ・傾き・位置を変えて大きく表示
    if (lyricsPvMode && showLyrics && lyricsMasterEnabled && currentPage == 1 && !isLyricsBrowsing && rackFade > 0.001f) {
        val pvLines = lines
        if (pvLines != null) {
            // M266: PVはレイアウト編集の枠をステージとして、その内側に収まるよう配置・縮尺する。
            // 行・対訳・間奏アート・エフェクトの縦位置は枠の高さに対する割合で決め、
            // 文字の倍率も枠の高さ（設計300dp）に比例させる。横は枠の幅いっぱいに合わせる
            val stageScale = pvEffHeight / 300f
            // 間奏アートは枠に収めず画面幅いっぱいに広げて出す（M278）。判定は LyricsPvLayer と同じ式。
            // 間奏中は枠内側のアートを止め、外側の広いアートに切り替える
            val pvPos278 = positionMs + lyricOffsetMs
            val pvIndex278 = pvLines.indexOfLast { it.timeMs <= pvPos278 }
            val pvCur278 = pvLines.getOrNull(pvIndex278)
            val pvNext278 = pvLines.getOrNull(pvIndex278 + 1)
            val pvThreshold278 = remember(pvLines) { lyricInterludeThresholdMs(pvLines) }
            // 前奏・クレジット区間も間奏扱いにして、枠外の広いアートに切り替える（M418fix。
            // LyricsPvLayer 側の判定と揃え、間奏アートが枠内に出たり枠外に出たりしないようにする）
            val pvCredit278 = remember(pvLines, songTitle) { pvLeadingCreditCount(pvLines, songTitle) }
            val pvIntroEnd278 = pvLines.getOrNull(pvCredit278)?.timeMs ?: 0L
            val pvIntroZone278 = pvIntroEnd278 >= 2000L && pvPos278 < pvIntroEnd278
            val pvInCredit278 = pvCredit278 > 0 && pvIndex278 < pvCredit278
            val pvInterludeNow = pvIntroZone278 || pvInCredit278 || when {
                pvCur278?.let { isNoteOnlyLyricLine(it.text) } == true -> true // 〈♪〉マーカー行は間奏（M411）
                pvCur278 == null -> pvIndex278 < 0 && (pvLines.firstOrNull()?.let { it.timeMs > 5000L } ?: false)
                pvNext278 == null -> (pvPos278 - pvCur278.timeMs) > 15000
                else -> (pvNext278.timeMs - pvCur278.timeMs) > pvThreshold278 && (pvPos278 - pvCur278.timeMs) > 10000
            }
            // M508: 歌詞の波（流・波・海）も枠に収めず画面幅いっぱいに広げて出す（間奏アートのM278と同じ方式）。
            // 枠内の波は suppressLineWave で止め、こちらを枠より下の層に敷いて文字の後ろへ回す。
            // 退場中の行の波も残すため、行が切り替わって800msの間は前の行の波も対象にする
            val pvWaveWordNow = pvCur278?.text?.let { t -> WAVE_WORDS.any { t.contains(it) } } == true ||
                (pvCur278 != null && pvPos278 - pvCur278.timeMs < 800L && pvLines.getOrNull(pvIndex278 - 1)?.text?.let { t -> WAVE_WORDS.any { t.contains(it) } } == true)
            if (pvWaveWordNow) {
                PvInterludeArt(
                    isPlaying = isPlaying,
                    accentColor = effectiveAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = (topPaddingDp + 150.dp + pvTopOffset.dp + (pvEffHeight * 0.28f).dp - 40.dp).coerceAtLeast(0.dp))
                        .height((230f * stageScale).dp)
                        .graphicsLayer { alpha = rackFade }
                )
            }
            Box(
                modifier = Modifier
                    .padding(start = (28f + pvOffsetX).coerceAtLeast(0f).dp, top = (topPaddingDp + 150.dp + pvTopOffset.dp).coerceAtLeast(0.dp))
                    .width(pvEffWidth.dp)
                    .height(pvEffHeight.dp)
                    .clipToBounds()
                    .graphicsLayer { alpha = rackFade }
            ) {
                LyricsPvLayer(
                    lines = pvLines,
                    positionMs = positionMs,
                    lyricOffsetMs = lyricOffsetMs,
                    bold = lyricsBold && boldScope != "pages",
                    fontFamily = fontFamily,
                    accentColor = effectiveAccent,
                    subColor = effectiveSub,
                    screenWidthDp = pvEffWidth,
                    translationEnabled = translationEnabled,
                    translations = translations,
                    pvTopDp = (pvEffHeight * 0.28f).dp,
                    interludeTopDp = (pvEffHeight * 0.20f).dp,
                    translationTopDp = (pvEffHeight * 0.62f).dp,
                    partsEntry = partsEntry,
                    enFontFamily = enFontFamily,
                    pvTilt3d = disc3d,
                    tiltX = discTiltX,
                    tiltY = discTiltY,
                    onSeek = onSeek,
                    onNextTrack = onNextTrack,
                    pvFontScale = pvFontScale * stageScale,
                    stageScale = stageScale,
                    pvBaseColor = when (pvTextColorMode) {
                        "accent" -> effectiveAccent
                        "black" -> Color.Black
                        else -> Color.White
                    },
                    pvInterludeArt = pvInterludeArt && !pvInterludeNow,
                    suppressLineWave = true,
                    darkVeil = darkVeil,
                    songTitle = songTitle,
                    songArtist = songArtist,
                    songSubTitle = songSubTitle,
                    isPlaying = isPlaying
                )
            }
            // 間奏アート（枠外・画面幅いっぱい）。縦位置は枠内アートと同じ（枠の上端＋枠高さの20%）
            if (pvInterludeArt && pvInterludeNow) {
                PvInterludeArt(
                    isPlaying = isPlaying,
                    accentColor = effectiveAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = (topPaddingDp + 150.dp + pvTopOffset.dp + (pvEffHeight * 0.20f).dp).coerceAtLeast(0.dp))
                        .height((230f * stageScale).dp)
                        .graphicsLayer { alpha = rackFade }
                )
            }
        }
    }

    // 取得中・見つからない表示の縦位置（M275）: PV枠の上端から枠高さの約38%下。
    // 固定値215dpでは枠の上端に張り付いて見えたため、枠に追従させる
    val statusTopDp = (topPaddingDp + 150.dp + pvTopOffset.dp + (pvEffHeight * 0.38f).dp).coerceAtLeast(0.dp)
    // 歌詞の取得中は、PV／複数行モードでも前の曲の歌詞を残さず読み込み表示を出す
    if (showLyrics && lyricsMasterEnabled && currentPage == 1 && !isLyricsBrowsing && lyricsLoading && lines == null && lyricsDisplayMode != "line") {
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = statusTopDp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(color = accentColor, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                Text(
                    text = "取得中…",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 15.sp
                )
            }
        }
    }

    if (showLyrics && lyricsMasterEnabled && currentPage == 1 && !isLyricsBrowsing && notFoundMsgVisible && lyricsDisplayMode != "line") {
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = statusTopDp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "歌詞が見つかりませんでした",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 15.sp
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
