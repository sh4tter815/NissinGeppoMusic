package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.data.isNoteOnlyLyricLine
import com.example.nissingeppomusic.data.LyricWord
import com.example.nissingeppomusic.data.LyricsManager
import com.example.nissingeppomusic.data.YomiEstimator
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.nissingeppomusic.ui.components.LocalLauncherFontFamily
import com.example.nissingeppomusic.ui.components.parseFontFamily
import kotlin.math.roundToInt
import androidx.core.graphics.toColorInt
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.key
import com.example.nissingeppomusic.ui.components.LiquidGradientBackground
import kotlin.math.floor
import kotlin.math.ceil
import androidx.compose.animation.core.exponentialDecay

// 歌詞PVの描画まわり一式（文字PV・間奏アート・自動フィット・設定のプレビューカード）。
// 正本は音楽アプリ（NissinGeppoMusic）側。変更は音楽側でしてから、こちらへコピーすること。


/** 4方向に尖ったキラキラ（スパークル）を塗りで描く */
fun DrawScope.drawSparkle(cx: Float, cy: Float, r: Float, color: Color, alpha: Float) {
    val path = Path().apply {
        moveTo(cx, cy - r)
        quadraticBezierTo(cx, cy, cx + r, cy)
        quadraticBezierTo(cx, cy, cx, cy + r)
        quadraticBezierTo(cx, cy, cx - r, cy)
        quadraticBezierTo(cx, cy, cx, cy - r)
        close()
    }
    drawPath(path, color.copy(alpha = alpha))
}

/** 歌詞の単語に反応する全画面エフェクト（0=雨、1=雪、2=桜）。PVレイヤーの上に重ねる */
@Composable
fun PvAmbientEffect(kind: Int, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pvambient")
    val duration = when (kind) { 0 -> 1100; 1 -> 9000; else -> 12000 }
    val t by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(duration, easing = LinearEasing), RepeatMode.Restart),
        label = "pvambientT"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        fun frac(v: Float) = v - floor(v)
        when (kind) {
            0 -> {
                // 雨: 細い線がたくさん斜めに落ちてくる
                val col = Color.White.copy(alpha = 0.30f)
                for (i in 0 until 28) {
                    val speed = 0.85f + frac(i * 0.371f) * 0.8f
                    val x = frac(i * 0.618034f) * w + frac(i * 0.113f) * 30f
                    val y = frac(frac(i * 0.529f) + t * speed) * (h + 160f) - 80f
                    val len = 46f + frac(i * 0.77f) * 54f
                    drawLine(col, Offset(x, y), Offset(x - len * 0.16f, y + len), strokeWidth = 2.4f, cap = StrokeCap.Round)
                }
            }
            1 -> {
                // 雪: 白い点がゆっくり舞い落ちる
                val col = Color.White.copy(alpha = 0.55f)
                for (i in 0 until 18) {
                    val speed = 0.55f + frac(i * 0.371f) * 0.6f
                    val x = frac(i * 0.618034f) * w + sin(t * 6.2832f + i * 1.7f) * 16f
                    val y = frac(frac(i * 0.529f) + t * speed) * (h + 80f) - 40f
                    drawCircle(col, radius = 2.2f + frac(i * 0.77f) * 3.4f, center = Offset(x, y))
                }
            }
            else -> {
                // 桜: 花びらがひらひら回りながら落ちてくる
                val col = Color(0xFFF7B7C8)
                for (i in 0 until 10) {
                    val speed = 0.5f + frac(i * 0.371f) * 0.55f
                    val x = frac(i * 0.618034f) * w + sin(t * 6.2832f + i * 2.3f) * 34f
                    val y = frac(frac(i * 0.529f) + t * speed) * (h + 120f) - 60f
                    val petal = 9f + frac(i * 0.77f) * 7f
                    val rot = t * 360f * (if (i % 2 == 0) 1f else -1f) + i * 47f
                    val rad = Math.toRadians(rot.toDouble())
                    val cs = kotlin.math.cos(rad).toFloat()
                    val sn = kotlin.math.sin(rad).toFloat()
                    fun rp(lx: Float, ly: Float) = Offset(x + lx * cs - ly * sn, y + lx * sn + ly * cs)
                    val p0 = rp(0f, -petal)
                    val p1 = rp(petal * 0.95f, -petal * 0.15f)
                    val p2 = rp(0f, petal)
                    val p3 = rp(-petal * 0.95f, -petal * 0.15f)
                    val path = Path().apply {
                        moveTo(p0.x, p0.y)
                        quadraticBezierTo(p1.x, p1.y, p2.x, p2.y)
                        quadraticBezierTo(p3.x, p3.y, p0.x, p0.y)
                        close()
                    }
                    drawPath(path, col.copy(alpha = 0.8f))
                }
            }
        }
    }
}

/** アイコン対象から外す複合語（「心配」の「心」でハートが出ないように） */
/** 折り返さずに1行で収まる最大の文字サイズを返す（なるべく大きく、収まらなければ下げる） */
fun fitFontSizeSp(text: String, baseSp: Float, availWidthDp: Float): Float {
    if (text.isEmpty() || availWidthDp <= 0f) return baseSp
    var em = 0f
    for (ch in text) {
        em += when {
            ch == ' ' || ch == '　' -> 0.30f
            ch.code < 0x300 -> 0.55f
            else -> 1.02f
        }
    }
    if (em <= 0f) return baseSp
    return minOf(baseSp, availWidthDp * 0.95f / em).coerceAtLeast(8f)
}

// 横画面ボタンのアイコン（LyricsHost と同じ図形）
private val LucideSmartphoneLandscape = LucideDraw(
    listOf(
        "M2 7a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2z",
        "M18 12h.01"
    )
)

private val PV_CREDIT_WORDS get() = (LyricEffectsData.creditKeywords + com.example.nissingeppomusic.data.AppConfigData.creditWordsExtra).distinct()

/** クレジット行（作詞・作曲などの表記行）かどうか */
fun isPvCreditLine(text: String): Boolean {
    val t = text.trim()
    return t.isNotEmpty() && PV_CREDIT_WORDS.any { t.contains(it) }
}

/**
 * 冒頭の連続クレジット行の数（曲名だけの行もクレジット扱い）。PV ではこの区間を
 * スキップして間奏アート＋タイトルコールを出す（M411）。全行が該当する場合は0を返す。
 */
fun pvLeadingCreditCount(lines: List<LyricLine>, songTitle: String): Int {
    var n = 0
    // 曲名が複数行に分かれて書かれている場合（例: 1行目「…(feat.」＋2行目「初音ミク) - 作者」）に
    // 対応するため、冒頭行を連結しながら曲名と照合する（M428。空白の有無は無視する）
    var joinedTitle = ""
    val titleNorm = songTitle.replace(" ", "").replace("　", "")
    for (line in lines) {
        val t = line.text.trim()
        // 曲名だけの行: 完全一致のほか、ファイル側の曲名に「(Remix)」等の接尾辞が付いて
        // 歌詞側が短い場合（歌詞側が曲名の前方一致）もタイトル行とみなす（M418fix）。
        // 連結した冒頭が曲名の前方一致、またはこの行で曲名が完結して後ろにアーティスト表記が
        // 続く形（連結側が曲名を前方に含む）もタイトル行とみなす（M428）
        val joinedNorm = (joinedTitle + t).replace(" ", "").replace("　", "")
        val joinedTitleLine = titleNorm.isNotEmpty() && joinedNorm.length >= 2 &&
            (titleNorm.startsWith(joinedNorm) || joinedNorm.startsWith(titleNorm))
        val titleLine = joinedTitleLine || (songTitle.isNotBlank() && (t == songTitle || t.startsWith("$songTitle -") || t.startsWith("$songTitle／") || t.startsWith("$songTitle /") || (t.length >= 2 && songTitle.startsWith(t))))
        // クレジットらしい形: 「- 名前」のダッシュ行と、括弧で囲まれたローマ字だけの行も
        // 冒頭に限ってクレジット扱いにする（M418fix。例: 「- 稲葉曇」「( inaba comori )」）
        val dashCredit = t.startsWith("- ") || t.startsWith("− ") || t.startsWith("– ")
        val parenLatinCredit = ((t.startsWith("(") && t.endsWith(")")) || (t.startsWith("（") && t.endsWith("）"))) &&
            t.any { it in 'a'..'z' || it in 'A'..'Z' } && t.none { it in 'ぁ'..'ゖ' || it in 'ァ'..'ヶ' || it in '一'..'鿿' }
        if (isPvCreditLine(t) || titleLine || dashCredit || parenLatinCredit) {
            if (titleLine) joinedTitle += t
            n++
        } else break
    }
    return if (n >= lines.size) 0 else n
}

/** コーラスの掛け声（yeah / ah / ラララ等）かどうか */
/**
 * 間奏とみなす行間のしきい値（ミリ秒）。曲全体の行間隔の平均 + 10秒。
 * 曲のペースに合わせて変わるので、速い曲では短い空白でも間奏になり、遅い曲では相当長くないとならない。
 */
/** 同期なし歌詞か（M491: VocaDB由来など、時刻が無い行だけの歌詞） */
fun isUntimedLines(lines: List<LyricLine>): Boolean {
    if (lines.isEmpty()) return false
    if (lines.all { it.timeMs < 0L }) return true // M630
    // M661: 均等割り付けの偽タイムスタンプ（同期なし歌詞に機械的に時刻を振ったもの）は同期なし扱い
    if (lines.size >= 8 && lines.none { it.words.isNotEmpty() }) {
        val gaps = lines.zipWithNext { a, b -> b.timeMs - a.timeMs }.filter { it > 0 }
        if (gaps.size >= 7) {
            val avg = gaps.average()
            val uniform = gaps.count { kotlin.math.abs(it - avg) < avg * 0.15 } 
            if (uniform >= gaps.size * 0.85) return true
        }
    }
    return false
}

/** 行の開始（最初の単語の時刻を基本にし、単語データが無い行だけ行時刻） */
fun lyricLineStartMs(line: LyricLine): Long = line.words.firstOrNull()?.startMs ?: line.timeMs

/**
 * M669: 行の終了。単語の最後の終了があればそれ、無ければ同トラック（メイン／
 * バックコーラス）の次の行の開始。重なっている相手トラックの開始では切らない。
 */
fun lyricLineEndMs(lines: List<LyricLine>, idx: Int): Long {
    val line = lines.getOrNull(idx) ?: return 0L
    val wordEnd = line.words.lastOrNull()?.endMs ?: 0L
    if (wordEnd > lyricLineStartMs(line)) return wordEnd
    for (j in idx + 1 until lines.size) {
        if (lines[j].chorus == line.chorus) return lyricLineStartMs(lines[j])
    }
    return lyricLineStartMs(line) + 10000L
}

/** M669: その行が今歌われている最中か（メインとコーラスが同時に true になり得る） */
fun isLyricLineActive(lines: List<LyricLine>, idx: Int, posMs: Long): Boolean {
    val line = lines.getOrNull(idx) ?: return false
    val start = lyricLineStartMs(line)
    return posMs >= start && posMs < lyricLineEndMs(lines, idx)
}

/** M669: メイン／コーラスの塗り色（メイン=アクセント、コーラス=第2色。薄くはしない） */
fun lyricSungColor(line: LyricLine, accent: Color, sub: Color, third: Color): Color =
    if (line.chorus) sungColorWithFallback(sub, accent, third)
    else sungColorWithFallback(accent, sub, third)

fun lyricInterludeThresholdMs(lines: List<LyricLine>): Long {
    if (lines.size < 2) return Long.MAX_VALUE / 4
    var sum = 0L
    for (i in 0 until lines.size - 1) sum += (lines[i + 1].timeMs - lines[i].timeMs).coerceAtLeast(0L)
    return sum / (lines.size - 1) + 10000L
}

/** 間奏中に出す、曲線がいろんな方向に交差するビジュアルアート */
@Composable
fun PvInterludeArt(accentColor: Color, modifier: Modifier = Modifier, isPlaying: Boolean = true) {
    // 位相は再生中だけ進める（一時停止で波打ちが止まり、再開すると続きから動き出す。M440）
    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            var lastMs = -1L
            while (true) {
                withFrameMillis { ms ->
                    if (lastMs >= 0L) phase += (ms - lastMs) / 16000f
                    lastMs = ms
                }
            }
        }
    }
    val t = phase % 1f
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val ph = t * 6.2832f
        // 縦長の表示では元の広がりのまま中央の帯に寄せる（横長では元の配置そのまま）
        val squeeze = if (h > w) 0.45f else 1f
        fun centerY(frac: Float): Float = h * (0.5f + (frac - 0.5f) * squeeze)
        val ampScale = if (h > w) 0.6f else 1f
        for (i in 0 until 7) {
            val seed = i * 1.618f
            val yBase = centerY(0.16f + 0.12f * i)
            val amp = h * (0.16f + 0.05f * (i % 3)) * ampScale
            val colr = if (i % 3 == 0) Color.White.copy(alpha = 0.30f) else accentColor.copy(alpha = 0.38f)
            val path = Path().apply {
                moveTo(-w * 0.05f, yBase + sin(ph + seed) * h * 0.05f)
                cubicTo(
                    w * 0.30f, yBase - amp * sin(ph * 0.9f + seed * 2f),
                    w * 0.65f, yBase + amp * kotlin.math.cos(ph * 0.8f + seed),
                    w * 1.05f, yBase - sin(ph + seed * 3f) * h * 0.06f
                )
            }
            drawPath(path, colr, style = Stroke(width = 2.2f + (i % 3) * 0.9f, cap = StrokeCap.Round))
        }
        // 漂う粒子: ゆっくり上昇しながら漂い、明滅する小さな点
        for (i in 0 until 14) {
            val s1 = ((i * 37) % 100) / 100f
            val s2 = ((i * 53 + 17) % 100) / 100f
            val driftX = sin(ph * 0.35f + i * 1.7f) * w * 0.03f
            val rise = (s2 + t * (0.02f + 0.015f * (i % 4))) % 1f
            val px = (s1 * w + driftX).coerceIn(0f, w)
            val py = centerY(1f - rise)
            val tw = 0.5f + 0.5f * sin(ph * (0.8f + (i % 5) * 0.23f) + i * 2.1f)
            val r = (1.3f + (i % 3) * 0.8f) * (0.7f + 0.5f * tw)
            drawCircle(
                color = (if (i % 4 == 0) Color.White else accentColor).copy(alpha = 0.10f + 0.30f * tw),
                radius = r,
                center = Offset(px, py)
            )
        }
        // たまにキラッと光る星: 3点が順番に明滅する
        for (i in 0 until 3) {
            val sx = w * (0.22f + 0.27f * i)
            val sy = centerY(0.30f + 0.18f * ((i * 2) % 3))
            val pulse = sin(ph * 0.9f + i * 2.1f) * 0.5f + 0.5f
            val sa = pulse * pulse * pulse * 0.85f
            if (sa > 0.03f) drawSparkle(sx, sy, 9f + 5f * pulse, Color(0xFFFFF2B0), sa)
        }
        // 円は出さない（波の線だけにする）
    }
}

/** PV入場の8方向（上・右上・右・右下・下・左下・左・左上） */
/**
 * カラオケ式テロップ表示: 文字同期（words）がある行は、歌い終わった文字から sungColor に変わっていく。
 * words が無い行は baseColor の通常テキストとして描く
 */
// 英字（半角ASCII）の範囲だけ別フォントで描くための混合フォント文字列を作る。
// enFontFamily が null のときは通常の文字列として返す。
// 半角記号（？！括弧など）だけの並びは英語扱いにせず、直前の文のフォントに合わせる
// （日本語の文中に出てくる半角記号は日本語フォント、英語の文中の記号は英語フォントになる）
fun lyricMixedFontText(text: String, enFontFamily: FontFamily?): androidx.compose.ui.text.AnnotatedString {
    if (enFontFamily == null) return androidx.compose.ui.text.AnnotatedString(text)
    // 半角／全角のランに分ける
    val runs = mutableListOf<Triple<Int, Int, Boolean>>()
    var i = 0
    while (i < text.length) {
        val ascii = text[i] in ' '..'~'
        var j = i
        while (j < text.length && (text[j] in ' '..'~') == ascii) j++
        runs.add(Triple(i, j, ascii))
        i = j
    }
    // 英字・数字を含むランだけを「英語」として英語フォントにする
    val useEn = BooleanArray(runs.size)
    for (k in runs.indices) {
        val (s, e, ascii) = runs[k]
        if (!ascii) continue
        if (text.substring(s, e).any { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }) useEn[k] = true
    }
    // 記号だけのランは直前のランの扱いに合わせる（先頭にある場合は直後を見る）
    for (k in runs.indices) {
        if (!runs[k].third || useEn[k]) continue
        useEn[k] = if (k > 0) useEn[k - 1] else (if (runs.size > 1) useEn[k + 1] else false)
    }
    // 1文字だけのランは、日本語を含む行では日本語の流れの一部として日本語フォントにする（「電ポルP」の P など）。
    // 行全体が半角だけ（英詞のみ）の場合は英字フォントのままにする
    val hasNonAscii = text.any { it !in ' '..'~' }
    for (k in runs.indices) {
        val (s, e, _) = runs[k]
        if (e - s == 1 && hasNonAscii) useEn[k] = false
    }
    return buildAnnotatedString {
        for (k in runs.indices) {
            val (s, e, _) = runs[k]
            if (useEn[k]) {
                withStyle(SpanStyle(fontFamily = enFontFamily)) { append(text.substring(s, e)) }
            } else {
                append(text.substring(s, e))
            }
        }
    }
}

/**
 * 標準歌詞用の色付け: PV と同じ単語リスト（色名→連想ワード）で色スパンを付ける。
 * 長い単語を優先し、重なった範囲は付け直さない。英字の単語は単語境界でのみ一致させる。
 */
fun coloredLyricText(text: String, enFontFamily: FontFamily?): androidx.compose.ui.text.AnnotatedString {
    val base = lyricMixedFontText(text, enFontFamily)
    if (text.isEmpty()) return base
    val words = (COLOR_WORDS + ASSOC_COLOR_WORDS).sortedByDescending { it.first.length }
    val taken = BooleanArray(text.length)
    val spans = mutableListOf<Triple<Int, Int, Color>>()
    for ((w, color) in words) {
        if (w.isEmpty()) continue
        val asciiWord = w.all { it.code < 128 }
        var from = 0
        while (true) {
            val idx = text.indexOf(w, from)
            if (idx < 0) break
            val end = idx + w.length
            val boundaryOk = !asciiWord ||
                ((idx == 0 || !(text[idx - 1] in 'a'..'z' || text[idx - 1] in 'A'..'Z')) &&
                    (end >= text.length || !(text[end] in 'a'..'z' || text[end] in 'A'..'Z')))
            if (boundaryOk && (idx until end).all { !taken[it] }) {
                for (i in idx until end) taken[i] = true
                spans.add(Triple(idx, end, color))
            }
            from = idx + 1
        }
    }
    if (spans.isEmpty()) return base
    return androidx.compose.ui.text.buildAnnotatedString {
        append(base)
        for ((s, e, c) in spans) addStyle(androidx.compose.ui.text.SpanStyle(color = c), s, e)
    }
}

// 歌唱色が白に近いときは、第2/第3カラーのうち白とのコントラストが強い方に差し替える
fun sungColorWithFallback(accent: Color, sub: Color, third: Color): Color {
    fun lum(c: Color): Float = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    if (lum(accent) < 0.82f) return accent
    return if (contrastRatio(sub, Color.White) >= contrastRatio(third, Color.White)) sub else third
}

// M560: 歌詞ページ（標準・カラオケ）の自動ふりがな。表示設定でON/OFFし、設定は保存する
object FuriganaState {
    var enabled by mutableStateOf(false)
    var loaded = false
    // M563: 編集中の行テキスト。行が切り替わってもポップアップが閉じないよう全体で持つ
    var editText by mutableStateOf<String?>(null)
    // M567/M568: ルビ編集後は、同期ボタンを押すまで自動で同期（追従）を再開しない
    var suppressFollow = false
}

@Composable
fun FuriganaEditHost() {
    val target = FuriganaState.editText
    if (target != null) {
        FuriganaEditDialog(target) { FuriganaState.editText = null; FuriganaState.suppressFollow = true }
    }
}

@Composable
fun rememberFuriganaEnabled(): Boolean {
    val context = LocalContext.current
    if (!FuriganaState.loaded) {
        val prefs = AppPreferenceManager(context)
        FuriganaState.enabled = prefs.isFuriganaEnabled()
        YomiEstimator.applyRubyOverrides(prefs.getFuriganaOverrides())
        FuriganaState.loaded = true
    }
    return FuriganaState.enabled
}

/** ふりがなを文字の上に描く（M560）。layoutResultは本文Textのレイアウト、topPadPxは本文の上余白 */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFurigana(
    text: String,
    layoutResult: androidx.compose.ui.text.TextLayoutResult,
    fontSizePx: Float,
    color: Color,
    topPadPx: Float,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    fontFamily: FontFamily?,
    accentColor: Color = color,
    sungColor: Color? = null,
    sungBoundary: Float = -1f,
    outline: Boolean = false
) {
    val segs = YomiEstimator.rubySegments(text)
    if (segs.isEmpty()) return
    // M562: ルビも歌詞フォントで描く。M564: 本文に寄せてアクセント色のグローで縁取る
    val rubySizePx = fontSizePx * 0.42f
    val rubyStyle = androidx.compose.ui.text.TextStyle(
        color = color,
        fontSize = with(androidx.compose.ui.unit.Density(density)) { rubySizePx.toSp() },
        fontFamily = fontFamily,
        shadow = if (outline) null else Shadow(color = accentColor.copy(alpha = accentColor.alpha * color.alpha * 0.85f), blurRadius = rubySizePx * 0.45f)
    )
    for ((s, e, reading) in segs) {
        if (s >= text.length || e <= s) continue
        val first = layoutResult.getBoundingBox(s.coerceIn(0, text.length - 1))
        var last = layoutResult.getBoundingBox((e - 1).coerceIn(0, text.length - 1))
        // M564: 折り返しで2行にまたがる語は、1行目にある部分の上に読みを出す
        if (kotlin.math.abs(first.top - last.top) > 1f) {
            var li = e - 2
            while (li > s && kotlin.math.abs(layoutResult.getBoundingBox(li).top - first.top) > 1f) li--
            last = layoutResult.getBoundingBox(li.coerceIn(s, text.length - 1))
        }
        val measured = textMeasurer.measure(reading, rubyStyle)
        val cx = (first.left + last.right) / 2f
        // M562/M564: 文字との隙間を狭く（さらに本文へ寄せる）
        val top = first.top + topPadPx - measured.size.height * 0.38f
        val origin = androidx.compose.ui.geometry.Offset(cx - measured.size.width / 2f, top)
        // M568: カラオケでは本文に合わせて黒の縁取りを付ける
        if (outline) {
            val outlineMeasured = textMeasurer.measure(reading, rubyStyle.copy(color = Color.Black.copy(alpha = color.alpha), shadow = null))
            val o = rubySizePx * 0.09f
            for ((dx, dy) in listOf(-o to 0f, o to 0f, 0f to -o, 0f to o, -o to -o, o to -o, -o to o, o to o)) {
                drawText(outlineMeasured, topLeft = androidx.compose.ui.geometry.Offset(origin.x + dx, origin.y + dy))
            }
        }
        // M564: ワイプで塗られた部分のルビも歌唱色にする
        // M571: カラオケではテロップ本文と同じく、未歌唱=白＋黒縁取り、歌唱済み=歌唱色＋白縁取り
        if (sungColor != null && sungBoundary > s) {
            val frac = ((sungBoundary - s) / (e - s).toFloat()).coerceIn(0f, 1f)
            val sungMeasured = textMeasurer.measure(reading, rubyStyle.copy(color = sungColor.copy(alpha = sungColor.alpha * color.alpha)))
            fun drawSung() {
                if (outline) {
                    val whiteMeasured = textMeasurer.measure(reading, rubyStyle.copy(color = Color.White.copy(alpha = color.alpha), shadow = null))
                    val o = rubySizePx * 0.09f
                    for ((dx, dy) in listOf(-o to 0f, o to 0f, 0f to -o, 0f to o, -o to -o, o to -o, -o to o, o to o)) {
                        drawText(whiteMeasured, topLeft = androidx.compose.ui.geometry.Offset(origin.x + dx, origin.y + dy))
                    }
                }
                drawText(sungMeasured, topLeft = origin)
            }
            if (frac >= 1f) {
                drawSung()
            } else {
                drawText(measured, topLeft = origin)
                clipRect(
                    left = origin.x,
                    top = origin.y - measured.size.height,
                    right = origin.x + measured.size.width * frac,
                    bottom = origin.y + measured.size.height * 2f
                ) {
                    drawSung()
                }
            }
        } else {
            drawText(measured, topLeft = origin)
        }
    }
}

// M561: ふりがな長押しで開く読み修正ポップアップ。修正は表層ごとに保存され、他の曲でも使われる
@Composable
fun FuriganaEditDialog(text: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val segs = remember(text) { YomiEstimator.rubySegments(text) }
    val readings = remember(text) {
        androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(segs.map { it.third }) }
    }
    var selIdx by remember(text) { mutableStateOf(if (segs.isEmpty()) -1 else 0) }
    BlurDialog(onDismissRequest = onClose) {
        BlurDialogTitle(text = "ふりがなを修正", onClose = onClose)
        Spacer(modifier = Modifier.height(10.dp))
        if (segs.isEmpty()) {
            Text(text, color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text("この行にふりがなはありません", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        } else {
            // M658: 現在のルビをプレビュー表示（入力で更新）
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                val lyricFont = com.example.nissingeppomusic.ui.components.AppFontHolder.lyricsFamily
                var pos2 = 0
                segs.forEachIndexed { i, seg ->
                    if (seg.first > pos2) Text(text.substring(pos2, seg.first), color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp, fontFamily = lyricFont)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(readings.getOrElse(i) { "" }.ifEmpty { " " }, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, maxLines = 1, fontFamily = lyricFont)
                        Text(text.substring(seg.first, seg.second), color = if (i == selIdx) Color.White else Color.White.copy(alpha = 0.85f), fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = lyricFont,
                            modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(if (i == selIdx) Color.White.copy(alpha = 0.25f) else Color.Transparent).clickable { selIdx = i }.padding(horizontal = 2.dp))
                    }
                    pos2 = seg.second
                }
                if (pos2 < text.length) Text(text.substring(pos2), color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp, fontFamily = lyricFont)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Spacer(modifier = Modifier.height(14.dp))
            if (selIdx in segs.indices) {
                val seg = segs[selIdx]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text.substring(seg.first, seg.second),
                        color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(90.dp), maxLines = 1
                    )
                    OutlinedTextField(
                        value = readings.getOrElse(selIdx) { "" },
                        onValueChange = { v ->
                            if (selIdx < readings.size) {
                                readings[selIdx] = v
                                val surface = text.substring(seg.first, seg.second)
                                segs.forEachIndexed { j, s2 ->
                                    if (j != selIdx && j < readings.size && text.substring(s2.first, s2.second) == surface) readings[j] = v
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.Gray,
                            cursorColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) { Text("キャンセル", color = Color.White.copy(alpha = 0.8f)) }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = {
                    val prefs = AppPreferenceManager(context)
                    val map = prefs.getFuriganaOverrides().toMutableMap()
                    segs.forEachIndexed { i, seg ->
                        val key = YomiEstimator.rubyOverrideKey(text, seg.first, seg.second)
                        val v = readings.getOrElse(i) { "" }.trim()
                        if (v.isEmpty()) map.remove(key) else map[key] = v
                    }
                    prefs.setFuriganaOverrides(map)
                    YomiEstimator.applyRubyOverrides(map)
                    onClose()
                }) { Text("保存", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FuriganaPlainText(
    text: String,
    enFontFamily: FontFamily?,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight,
    fontFamily: FontFamily?,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    shadow: Shadow?,
    accentColor: Color = color,
    // M664: 行タップで移動。長押し（ルビ修正）と干渉しないよう combinedClickable で受ける
    onTap: (() -> Unit)? = null
) {
    val furiganaOn = rememberFuriganaEnabled()
    var lr by remember(text) { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    Box(
        modifier = (if (onTap != null) Modifier.fillMaxWidth() else Modifier).then(
            if (furiganaOn || onTap != null) Modifier.combinedClickable(
            onClick = { onTap?.invoke() },
                onLongClick = if (furiganaOn) ({ FuriganaState.editText = text }) else null
            ) else Modifier
        )
    ) {
        Text(
            text = lyricMixedFontText(text, enFontFamily),
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            letterSpacing = 1.0.sp,
            textAlign = TextAlign.Start,
            style = LocalTextStyle.current.copy(fontFamily = fontFamily, lineHeight = lineHeight, shadow = shadow),
            onTextLayout = { lr = it }
        )
        if (furiganaOn) {
            val densityF = androidx.compose.ui.platform.LocalDensity.current
            val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
            Canvas(modifier = Modifier.matchParentSize()) {
                val layout = lr ?: return@Canvas
                drawFurigana(text, layout, with(densityF) { fontSize.toPx() }, color.copy(alpha = color.alpha * 0.95f), 0f, textMeasurer, fontFamily, accentColor)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KaraokeLyricText(
    line: LyricLine,
    positionMs: Long,
    sungColor: Color,
    baseColor: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight = FontWeight.Normal,
    fontFamily: FontFamily? = null,
    enFontFamily: FontFamily? = null,
    letterSpacing: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Start,
    shadow: Shadow? = null,
    sungUnderlay: Boolean = false,
    unsungOutline: Boolean = false,
    wordColors: Boolean = false,
    underlayHaloDp: Float = 0.75f,
    lineHeight: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    lineEndMs: Long = -1L,
    modifier: Modifier = Modifier,
    // M664: 行タップで移動。長押し（ルビ修正）と干渉しないよう combinedClickable で受ける
    onTap: (() -> Unit)? = null
) {
    // 行同期（words なし）でも、次の行の開始（lineEndMs）が分かれば行全体を1セグメントとして
    // 均等割りワイプにする。上限10秒（間奏が長い行で間延びしないように）。終了が不明なときは開始+5秒で代用
    // M629: 行同期のみは補完ワイプせず、行開始で一気に塗る
    val effLine = if (line.words.isEmpty()) {
        val t0 = line.timeMs
        line.copy(words = listOf(LyricWord(line.text, t0, t0 + 1L)))
    } else line
    // 文字ごとの開始・終了時刻（セグメントの中は均等割りで補間する）
    // 単語テキストと行テキストは一致するとは限らない（英字の字間スペースや括弧の有無など）ため、
    // 空白を無視して単語を行テキストへ位置合わせし、インデックスが常に行テキストの文字を指すようにする。
    // 素朴に単語を連結すると、英字行でワイプ境界が実際の字形からずれる
    val timings = remember(effLine) {
        val text = effLine.text
        val n = text.length
        val starts = LongArray(n)
        val ends = LongArray(n)
        val assigned = BooleanArray(n)
        fun isSpace(c: Char) = c == ' ' || c == '　'
        var cursor = 0
        for (w in effLine.words) {
            val wChars = w.text.filter { !isSpace(it) }
            if (wChars.isEmpty()) continue
            val matched = mutableListOf<Int>()
            var ti = cursor
            var wi = 0
            while (ti < n && wi < wChars.length) {
                if (isSpace(text[ti])) { ti++; continue }
                if (text[ti] == wChars[wi]) { matched.add(ti); wi++ }
                ti++
            }
            if (matched.isEmpty() || wi < wChars.length) continue
            val dur = (w.endMs - w.startMs).coerceAtLeast(0L)
            for (k in matched.indices) {
                starts[matched[k]] = w.startMs + dur * k / wChars.length
                ends[matched[k]] = w.startMs + dur * (k + 1) / wChars.length
                assigned[matched[k]] = true
            }
            cursor = matched.last() + 1
        }
        val list = mutableListOf<Pair<Long, Long>>()
        if (n > 0 && !assigned.any { it }) {
            // どの単語も位置合わせできなかった場合は、行全体へ均等割りで逃がす
            val t0 = effLine.words.firstOrNull()?.startMs ?: 0L
            val t1 = effLine.words.lastOrNull()?.endMs ?: t0
            for (i in 0 until n) {
                list.add((t0 + (t1 - t0) * i / n) to (t0 + (t1 - t0) * (i + 1) / n))
            }
        } else {
            // 時刻が付かなかった文字（空白・括弧など）は前後の時刻から補間する
            var prevEnd = effLine.words.firstOrNull()?.startMs ?: 0L
            var i = 0
            while (i < n) {
                if (assigned[i]) {
                    list.add(starts[i] to ends[i])
                    prevEnd = ends[i]
                    i++
                } else {
                    var j = i
                    while (j < n && !assigned[j]) j++
                    val nextStart = if (j < n) starts[j] else prevEnd
                    val span = j - i
                    for (k in 0 until span) {
                        val s = prevEnd + (nextStart - prevEnd) * k / span
                        val e = prevEnd + (nextStart - prevEnd) * (k + 1) / span
                        list.add(s to e)
                    }
                    i = j
                }
            }
        }
        list
    }
    // 位置情報は約0.3秒ごとの更新なので、届いた位置をアンカーにして経過時間で毎フレーム外挿する。
    // 追いかけ方式だと「進む→止まる」の波が出るため、アンカー＋外挿で一定速度に保つ
    var anchorPos by remember(effLine) { mutableStateOf(LyricWipeClock.estimate(System.currentTimeMillis(), positionMs)) }
    var anchorWall by remember(effLine) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(positionMs, line) {
        val nowMs = System.currentTimeMillis()
        // 届いた位置が外挿中の描画位置より少し後ろなら、後退させず外挿位置を新しいアンカーにする
        // （報告値のブレでワイプが前後に揺れるのを防ぐ。800msを超えるズレはシークとみなして受け入れる）
        val curDraw = anchorPos + (nowMs - anchorWall).coerceIn(0L, 500L)
        anchorPos = if (positionMs < curDraw && curDraw - positionMs <= 800L) curDraw else positionMs
        anchorWall = nowMs
        LyricWipeClock.update(anchorPos, anchorWall)
    }
    var frameMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(effLine) {
        var lastWriteMs = 0L
        while (true) {
            withFrameMillis {
                // 外挿した再生位置が前フレームから変わっていない間は状態を書かない（無駄な再描画を止める）
                // 描画更新は24fps（約41ms間隔）に間引く。毎フレーム状態を書くと再描画が重くなるため
                val now = System.currentTimeMillis()
                if (now - lastWriteMs >= 41L) {
                    val prevDraw = anchorPos + (frameMs - anchorWall).coerceIn(0L, 500L)
                    val nextDraw = anchorPos + (now - anchorWall).coerceIn(0L, 500L)
                    if (nextDraw != prevDraw) {
                        frameMs = now
                        lastWriteMs = now
                    }
                }
            }
        }
    }
    // 歌唱済みテキスト: ベースとまったく同じ span 構成にしないと、英字まわりで字形の進み幅が
    // レイヤー間で食い違ってワイプがずれて見えるため、ベースと同じ関数で作る。
    // wordColors のときは色スパンだけを足した版を使う（色スパンは字形の進み幅を変えないのでワイプはズレない）。
    // 単語色は「アクセント色で塗られる場所＝歌唱済みレイヤー」でだけ出すのが仕様（2026-12-04 ユーザー指定）
    val sungAnnotated = if (wordColors) coloredLyricText(effLine.text, enFontFamily) else lyricMixedFontText(effLine.text, enFontFamily)
    // M583: 行が変わったら前の行のレイアウトを使わない（切り替わり直後に縁取りが消えるため）
    var layoutResult by remember(effLine.text) { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    val furiganaOn = rememberFuriganaEnabled()
    val furiganaTopPad = if (furiganaOn && fontSize != androidx.compose.ui.unit.TextUnit.Unspecified) (fontSize.value * 0.5f).dp else 0.dp
    Box(
        modifier = modifier.then(if (onTap != null) Modifier.fillMaxWidth() else Modifier).padding(top = furiganaTopPad).then(
            if (furiganaOn || onTap != null) Modifier.combinedClickable(
                onClick = { onTap?.invoke() },
                onLongClick = if (furiganaOn) ({ FuriganaState.editText = effLine.text }) else null
            ) else Modifier
        )
    ) {
        if (unsungOutline) {
            // 未歌唱部分の黒い枠線: 黒文字を8方向にずらした下敷きを、ワイプされていない側だけにクリップして敷く
            Box(
                modifier = Modifier.drawWithContent {
                    val lr = layoutResult?.takeIf { it.layoutInput.text.text == effLine.text }
                    if (lr == null) {
                        // M588: 行切り替わり直後でレイアウトがまだ無い間も、縁取りは全面に出す
                        this@drawWithContent.drawContent()
                        return@drawWithContent
                    }
                    var boundary = 0f
                    val drawPos = anchorPos + (frameMs - anchorWall).coerceIn(0L, 500L)
                    for (i in timings.indices) {
                        val st = timings[i].first
                        val en = timings[i].second
                        if (drawPos >= en) {
                            boundary = (i + 1).toFloat()
                        } else if (drawPos > st) {
                            boundary = i + (drawPos - st).toFloat() / (en - st).coerceAtLeast(1L).toFloat()
                            break
                        } else {
                            break
                        }
                    }
                    if (boundary >= effLine.text.length.toFloat()) return@drawWithContent
                    val path = androidx.compose.ui.graphics.Path()
                    if (boundary <= 0f) {
                        path.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                    } else {
                        val bi = boundary.toInt().coerceIn(0, effLine.text.length - 1)
                        val frac = (boundary - bi).coerceIn(0f, 1f)
                        val cbox = lr.getBoundingBox(bi)
                        val wipeX = cbox.left + cbox.width * frac
                        for (l in 0 until lr.lineCount) {
                            val top = lr.getLineTop(l)
                            val bottom = lr.getLineBottom(l)
                            if (bottom <= cbox.top + 1f) {
                                // 歌唱済みの行には付けない
                            } else if (top < cbox.bottom - 1f) {
                                path.addRect(androidx.compose.ui.geometry.Rect(wipeX, top, lr.getLineRight(l), bottom))
                            } else {
                                path.addRect(androidx.compose.ui.geometry.Rect(0f, top, lr.getLineRight(l), bottom))
                            }
                        }
                    }
                    clipPath(path) { this@drawWithContent.drawContent() }
                }
            ) {
                val halo = 1.2.dp
                val haloOffsets = listOf(
                    -halo to 0.dp, halo to 0.dp, 0.dp to -halo, 0.dp to halo,
                    -halo to -halo, halo to -halo, -halo to halo, halo to halo
                )
                for ((ox, oy) in haloOffsets) {
                    Text(
                        text = lyricMixedFontText(effLine.text, enFontFamily),
                        color = Color.Black.copy(alpha = 0.9f),
                        fontSize = fontSize,
                        fontWeight = fontWeight,
                        letterSpacing = letterSpacing,
                        textAlign = textAlign,
                        maxLines = maxLines,
                        overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
                        style = LocalTextStyle.current.copy(fontFamily = fontFamily, lineHeight = lineHeight),
                        modifier = Modifier.offset(x = ox, y = oy)
                    )
                }
            }
        }
        // ベース（未歌唱色）: 単語色は付けない（色は歌唱済みレイヤー側でだけ出す）
        Text(
            text = lyricMixedFontText(effLine.text, enFontFamily),
            color = baseColor,
            fontSize = fontSize,
            fontWeight = fontWeight,
            letterSpacing = letterSpacing,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
            style = LocalTextStyle.current.copy(fontFamily = fontFamily, shadow = shadow, lineHeight = lineHeight),
            onTextLayout = { layoutResult = it }
        )
        // 歌唱済み（カラオケ式ワイプ: 境界のx座標で切り取って重ねる）
        Box(
            modifier = Modifier.drawWithContent {
                val lr = layoutResult?.takeIf { it.layoutInput.text.text == effLine.text } ?: return@drawWithContent
                // 歌唱境界（文字単位の小数）: 文字タイミングから補間する
                var boundary = 0f
                val drawPos = anchorPos + (frameMs - anchorWall).coerceIn(0L, 500L)
                for (i in timings.indices) {
                    val st = timings[i].first
                    val en = timings[i].second
                    if (drawPos >= en) {
                        boundary = (i + 1).toFloat()
                    } else if (drawPos > st) {
                        boundary = i + (drawPos - st).toFloat() / (en - st).coerceAtLeast(1L).toFloat()
                        break
                    } else {
                        break
                    }
                }
                if (boundary <= 0f) return@drawWithContent
                val path = androidx.compose.ui.graphics.Path()
                if (boundary >= effLine.text.length.toFloat()) {
                    path.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                } else {
                    val bi = boundary.toInt().coerceIn(0, effLine.text.length - 1)
                    val frac = (boundary - bi).coerceIn(0f, 1f)
                    val cbox = lr.getBoundingBox(bi)
                    val wipeX = cbox.left + cbox.width * frac
                    for (l in 0 until lr.lineCount) {
                        val top = lr.getLineTop(l)
                        val bottom = lr.getLineBottom(l)
                        if (bottom <= cbox.top + 1f) {
                            path.addRect(androidx.compose.ui.geometry.Rect(0f, top, lr.getLineRight(l), bottom))
                        } else if (top < cbox.bottom - 1f) {
                            path.addRect(androidx.compose.ui.geometry.Rect(0f, top, wipeX, bottom))
                            break
                        } else {
                            break
                        }
                    }
                }
                clipPath(path) { this@drawWithContent.drawContent() }
            }
        ) {
            if (sungUnderlay) {
                // 帯ではなく、少し太い白文字を下敷きにする（同じ字形を白で8方向にずらして重ねる）
                val halo = underlayHaloDp.dp
                val haloOffsets = listOf(
                    -halo to 0.dp, halo to 0.dp, 0.dp to -halo, 0.dp to halo,
                    -halo to -halo, halo to -halo, -halo to halo, halo to halo
                )
                for ((ox, oy) in haloOffsets) {
                    Text(
                        text = lyricMixedFontText(effLine.text, enFontFamily),
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = fontSize,
                        fontWeight = fontWeight,
                        letterSpacing = letterSpacing,
                        textAlign = textAlign,
                        maxLines = maxLines,
                        overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
                        style = LocalTextStyle.current.copy(fontFamily = fontFamily, lineHeight = lineHeight),
                        modifier = Modifier.offset(x = ox, y = oy)
                    )
                }
            }
            Text(
                text = sungAnnotated,
                color = sungColor,
                fontSize = fontSize,
                fontWeight = fontWeight,
                letterSpacing = letterSpacing,
                textAlign = textAlign,
                maxLines = maxLines,
                overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
                style = LocalTextStyle.current.copy(fontFamily = fontFamily, shadow = shadow, lineHeight = lineHeight),
                onTextLayout = { layoutResult = it }
            )
        }
        if (furiganaOn) {
            val densityF = androidx.compose.ui.platform.LocalDensity.current
            val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
            Canvas(modifier = Modifier.matchParentSize()) {
                val lr = layoutResult?.takeIf { it.layoutInput.text.text == effLine.text } ?: return@Canvas
                val fontPx = with(densityF) { fontSize.toPx() }
                var boundary = 0f
                val drawPos = anchorPos + (frameMs - anchorWall).coerceIn(0L, 500L)
                for (i in timings.indices) {
                    val st = timings[i].first
                    val en = timings[i].second
                    if (drawPos >= en) {
                        boundary = (i + 1).toFloat()
                    } else if (drawPos > st) {
                        boundary = i + (drawPos - st).toFloat() / (en - st).coerceAtLeast(1L).toFloat()
                        break
                    } else {
                        break
                    }
                }
                drawFurigana(effLine.text, lr, fontPx, baseColor.copy(alpha = baseColor.alpha * 0.95f), -furiganaTopPad.toPx() + fontPx * 0.5f, textMeasurer, fontFamily, sungColor, sungColor, boundary, outline = unsungOutline)
            }
        }
    }
}

/** PVでカタカナ語の下に小さく添える英単語（歌詞でよく出る語だけの内蔵対応表） */
// その行が、前の行から続く括弧の中から始まるかどうか（閉じ括弧だけの行もコーラス扱いにするために使う）
private fun pvStartsInParen(lines: List<LyricLine>, index: Int): Boolean {
    var depth = 0
    for (i in 0 until index.coerceAtMost(lines.size)) {
        for (ch in lines[i].text) {
            if (ch == '（' || ch == '(') depth++
            if (ch == '）' || ch == ')') depth--
        }
    }
    return depth > 0
}

// ワイプの描画時計（M484）: 行が切り替わって描画部品が作り直されても、外挿中の描画位置を
// 引き継げるよう、最後のアンカーを全体で共有する（PvCamClock と同じ発想）。
// 単位は「オフセット込みの再生位置」。報告値との差が 800ms 以内のときだけ種にする
private object LyricWipeClock {
    var anchorPos: Long = -1L
    var anchorWall: Long = 0L
    fun estimate(nowMs: Long, reported: Long): Long {
        if (anchorPos < 0L) return reported
        val est = anchorPos + (nowMs - anchorWall).coerceIn(0L, 500L)
        return if (kotlin.math.abs(est - reported) <= 800L) est else reported
    }
    fun update(pos: Long, wall: Long) {
        anchorPos = pos
        anchorWall = wall
    }
}

// PV全体の「カメラの手ブレ」用の共有時計（行が切り替わってもカメラの位相が飛ばないよう、開始時刻を全体で共有する）
private object PvCamClock {
    val startMs: Long = System.currentTimeMillis()
}

// M533: 行の途中から表示した時に、入場アニメーションを再生位置の位相から始めるための補助。
// 経過時間 elapsedMs の時点で、delayMs 待ち＋durationMs のアニメーションがどこまで進んでいるかを返す
private fun pvElapsedProgress(elapsedMs: Long, delayMs: Long, durationMs: Long, easing: Easing): Float = when {
    elapsedMs <= delayMs -> 0f
    elapsedMs >= delayMs + durationMs -> 1f
    else -> easing.transform((elapsedMs - delayMs).toFloat() / durationMs.toFloat())
}


// M624: タイトルコールの括弧部分を分ける（曲名より小さく、アーティストより大きく2行目に出す）
fun splitTitleParen(title: String): Pair<String, String> {
    val idx = title.indexOfFirst { it == '（' || it == '(' || it == '【' || it == '[' }
    if (idx <= 0) return title to ""
    return title.substring(0, idx).trim() to title.substring(idx).trim()
}

@Composable
fun PvLyricLine(
    text: String,
    baseSeed: Int,
    fontFamily: FontFamily?,
    accentColor: Color,
    effectKind: Int = 0,
    bold: Boolean = true,
    bigText: Boolean = false,
    // タイトルコール用: 行分割をせず、幅に合わせて縮小して1行で出す（M418fix）
    singleLine: Boolean = false,
    // M507: タイトルコール用: 括弧付きで長いタイトルだけ、括弧の手前で2行に割る
    titleCallSplit: Boolean = false,
    // M508: 歌詞の波を枠外レイヤーで描く場合に、行内の波を止める
    suppressWave: Boolean = false,
    lineDurationMs: Long = Long.MAX_VALUE,
    screenWidthDp: Float,
    exiting: Boolean,
    words: List<LyricWord> = emptyList(),
    startsInParen: Boolean = false,
    lineStartMs: Long = 0L,
    // M533/M534: オフセット適用済みの再生位置と再生中かどうか。行時計を再生位置から駆動し、
    // 途中表示・シーク・一時停止でも入場アニメーションの位相が再生時間に合うようにする
    positionMs: Long = -1L,
    isPlaying: Boolean = true,
    partsEntry: Boolean = false,
    enFontFamily: FontFamily? = null,
    camFlow: Int = -1,
    tilt3d: Boolean = false,
    // 追加設定: 文字サイズ倍率 / 素の文字色
    fontScale: Float = 1f,
    baseColor: Color = Color.White,
    // 曲名が歌詞に出てきたら、途中で改行しないよう1つの塊として守る（M299）
    songTitle: String = "",
    modifier: Modifier = Modifier
) {
    val pvEaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
    // 改行位置は塊（文節・英単語）の境界で決める。描画とアニメーションは文字ごと（英単語だけ単語ごと）
    val chunks = remember(text, songTitle) { splitLyricUnits(text, songTitle) }
    val pvFuriganaOn = rememberFuriganaEnabled()
    // M573: ルビは行全体で計算する（標準歌詞で登録した文脈キーの修正をPVにも反映するため）
    val pvRubyAll = remember(text, pvFuriganaOn) { if (pvFuriganaOn) YomiEstimator.rubySegments(text) else emptyList() }
    if (chunks.isEmpty()) return
    // 行頭の1・2文字目が両方ひらがなの行は、先頭文字だけを大きくして行の入りを読みやすくする
    val leadHiraganaBoost = remember(text) {
        val head = text.trimStart(' ', '　', '（', '(', '「')
        head.length >= 2 && head[0] in 'ぁ'..'ゟ' && head[1] in 'ぁ'..'ゟ'
    }
    // 文字同期（KRC）がある行用: 文字位置→その文字の開始時刻（絶対ms）のテーブル
    val charStartArr = remember(text, words) {
        if (words.isEmpty()) null else {
            val arr = LongArray(text.length) { lineStartMs }
            var p = 0
            for (w in words) {
                val end = minOf(p + w.text.length, text.length)
                for (i in p until end) arr[i] = w.startMs
                p = end
            }
            if (p in 1 until text.length) {
                val last = words.last().startMs
                for (i in p until text.length) arr[i] = last
            }
            arr
        }
    }
    var pvCharCursor = 0
    fun isLatinWord(c: String): Boolean = c.isNotEmpty() && c.all { it.code < 0x300 }
    fun charEm(ch: Char): Float = when {
        ch in "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ" -> 0.6f
        ch in '一'..'鿿' || ch == '々' || ch == '〆' || ch == 'ヶ' -> 1.25f
        ch in 'ぁ'..'ゟ' -> 0.82f
        ch in '゠'..'ヿ' -> 1.05f
        ch.code < 0x300 -> 0.6f
        else -> 0.98f
    }
    fun chunkEm(c: String): Float = c.fold(0f) { acc, ch -> acc + charEm(ch) * 1.02f }
    val latinDominant = text.count { it.code in 0x41..0x7A } > text.count { it.code >= 0x300 }
    val gapEm = if (latinDominant) 0.32f else 0f
    // 基本2行構成: 塊の境界の中で、左右のemが一番均等になる位置で割る
    // ただし「」や（）で囲まれた部分は丸ごと1行で表示する（閉じ括弧がこの行に無い場合は通常扱い）
    val totalChars = text.count { it != ' ' && it != '　' }
    fun splitChunks(list: List<String>): List<List<String>> {
        // 塊が1つしかない長い行（助詞で始まらない長いひらがな文など）は、文字単位で2つに割る
        if (list.size == 1) {
            val s = list[0]
            if (s.length >= 6 && chunkEm(s) > 12f) {
                val total = chunkEm(s)
                val particles = "はがをにへとやのもでからまでよりばねよわ"
                var bestI = -1
                var bestD = Float.MAX_VALUE
                var acc = 0f
                for (i in 1 until s.length) {
                    acc += charEm(s[i - 1]) * 1.02f
                    if (i >= 2 && i <= s.length - 2 && (s[i - 1] in particles || s[i - 1] == ' ' || s[i - 1] == '　')) {
                        val d = kotlin.math.abs(total / 2f - acc)
                        if (d < bestD) { bestD = d; bestI = i }
                    }
                }
                if (bestI < 0) {
                    acc = 0f
                    bestD = Float.MAX_VALUE
                    for (i in 1 until s.length) {
                        acc += charEm(s[i - 1]) * 1.02f
                        val d = kotlin.math.abs(total / 2f - acc)
                        if (d < bestD) { bestD = d; bestI = i }
                    }
                }
                val noStart = "ーぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮ・、。，．！!？?）)】」』"
                while (bestI > 1 && bestI < s.length && s[bestI] in noStart) bestI--
                while (bestI < s.length - 1 && bestI > 0 && s[bestI] in noStart) bestI++
                // 数字＋単位の間では割らない（単位の直前が数字なら、数字の並びの前まで分割点を戻す）
                if (bestI in 1 until s.length && s[bestI] in "年月日時分秒枚人個回本冊匹台円万億兆%％度番歳才階号曲週間" &&
                    (s[bestI - 1] in '0'..'9' || s[bestI - 1] in '０'..'９')) {
                    while (bestI > 1 && (s[bestI - 1] in '0'..'9' || s[bestI - 1] in '０'..'９')) bestI--
                }
                if (bestI in 1 until s.length) {
                    return listOf(listOf(s.substring(0, bestI)), listOf(s.substring(bestI)))
                }
            }
            return listOf(list)
        }
        if (list.size >= 2 && list.sumOf { it.count { ch -> ch != ' ' && ch != '　' } } >= 6) {
            val totalEm = list.sumOf { chunkEm(it).toDouble() }.toFloat() + gapEm * (list.size - 1)
            var acc = 0f
            var best = 1
            var bestDiff = Float.MAX_VALUE
            for (idx in 1 until list.size) {
                acc += chunkEm(list[idx - 1]) + gapEm
                val diff = kotlin.math.abs(totalEm / 2f - acc)
                if (diff < bestDiff) { bestDiff = diff; best = idx }
            }
            // スペースで区切られている場合は、その区切りを改行位置として優先する（極端に偏る場合を除く）
            var spaceBest = -1
            var spaceDiff = Float.MAX_VALUE
            var sAcc = 0f
            for (idx in 1 until list.size) {
                sAcc += chunkEm(list[idx - 1]) + gapEm
                val prev = list[idx - 1]
                if (prev.endsWith(" ") || prev.endsWith("　")) {
                    val diff = kotlin.math.abs(totalEm / 2f - sAcc)
                    if (diff < spaceDiff) { spaceDiff = diff; spaceBest = idx }
                }
            }
            if (spaceBest > 0 && spaceDiff <= totalEm * 0.30f) best = spaceBest
            // て形＋補助動詞の境界（取り消して／しまった）も改行位置として優先する
            var auxBest = -1
            var auxDiff = Float.MAX_VALUE
            var aAcc = 0f
            val auxHeads = listOf("しまった", "しまう", "しちゃ", "ちゃった", "いる", "いた", "いく", "くる", "くれる", "もらう", "あげる", "ある", "おく", "みる", "みた", "みたい", "ほしい")
            for (idx in 1 until list.size) {
                aAcc += chunkEm(list[idx - 1]) + gapEm
                val prevEndsTe = list[idx - 1].endsWith("て") || list[idx - 1].endsWith("で")
                if (prevEndsTe && auxHeads.any { list[idx].startsWith(it) }) {
                    val diff = kotlin.math.abs(totalEm / 2f - aAcc)
                    if (diff < auxDiff) { auxDiff = diff; auxBest = idx }
                }
            }
            if (auxBest > 0 && auxDiff <= totalEm * 0.18f) best = auxBest // M655: 極端に偏る文節区切りはしない
            // 行頭禁則: 次の行が「ー・小さいカナ・句読点・閉じ括弧」で始まる場合は、分割点をずらす
            val noLineStart = "ーぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮ・、。，．！!？?）)】」』"
            while (best > 1 && list[best].isNotEmpty() && list[best][0] in noLineStart) best--
            while (best < list.size - 1 && list[best].isNotEmpty() && list[best][0] in noLineStart) best++
            // 丁寧語の「お・ご」は後ろの単語と切り離さない（お別れ、ごはん等）
            if (best in 1 until list.size) {
                val prevChunk = list[best - 1]
                if (prevChunk == "お" || prevChunk == "ご") {
                    // お・ご単体の塊は、後ろの単語と同じ行へ送る
                    if (best > 1) best--
                } else if (prevChunk.length >= 2 && (prevChunk.endsWith("お") || prevChunk.endsWith("ご"))) {
                    // 塊の末尾のお・ごは、後ろの単語の塊を引き上げて同じ行にする（無理なら塊ごと次の行へ）
                    if (best < list.size - 1) best++ else if (best > 1) best--
                }
            }
            // 数字＋単位（助数詞）は切り離さない: 直前の塊が数字で終わり、直後の塊が単位で始まる場合は数字ごと次の行へ送る
            if (best in 1 until list.size) {
                val prevChunk = list[best - 1]
                val nextChunk = list[best]
                val unitHeads = "年月日時分秒枚人個回本冊匹台円万億兆%％度番歳才階号曲週間"
                if (prevChunk.isNotEmpty() && nextChunk.isNotEmpty() &&
                    (prevChunk.last() in '0'..'9' || prevChunk.last() in '０'..'９') &&
                    nextChunk[0] in unitHeads) {
                    if (best > 1) best-- else if (best < list.size - 1) best++
                }
            }
            return listOf(list.subList(0, best), list.subList(best, list.size))
        }
        return listOf(list)
    }
    // 括弧セグメントが長すぎる場合は、丸ごと1行にせず2〜3行に割る（目安: 幅12em超）
    fun splitLongBracket(segChunks: List<String>): List<List<String>> {
        fun emOf(list: List<String>): Float = list.sumOf { chunkEm(it).toDouble() }.toFloat() + gapEm * (list.size - 1).coerceAtLeast(0)
        if (segChunks.size < 2 || emOf(segChunks) <= 12f) return listOf(segChunks)
        var parts = splitChunks(segChunks)
        if (parts.size == 1) return parts
        // まだ長い行があれば、その行だけもう一度割って最大3行にする
        val longestIdx = parts.indices.maxByOrNull { emOf(parts[it]) } ?: -1
        if (longestIdx >= 0 && emOf(parts[longestIdx]) > 12f) {
            val sub = splitChunks(parts[longestIdx])
            if (sub.size == 2) {
                parts = parts.toMutableList().also { it.removeAt(longestIdx); it.addAll(longestIdx, sub) }
            }
        }
        return parts
    }
    // 括弧セグメントの検出（開き括弧から閉じ括弧までを1つの塊にする）
    val segs = mutableListOf<Pair<Boolean, List<String>>>()
    var bracketBuf = mutableListOf<String>()
    var inBracket = false
    for (c in chunks) {
        if (!inBracket && (c.contains("（") || c.contains("(") || c.contains("「"))) {
            inBracket = true
            bracketBuf = mutableListOf(c)
            if (c.contains("）") || c.contains(")") || c.contains("」")) {
                segs.add(true to bracketBuf.toList())
                inBracket = false
            }
        } else if (inBracket) {
            bracketBuf.add(c)
            if (c.contains("）") || c.contains(")") || c.contains("」")) {
                segs.add(true to bracketBuf.toList())
                inBracket = false
            }
        } else {
            segs.add(false to listOf(c))
        }
    }
    if (inBracket) {
        // 閉じ括弧がこの行に無い → 括弧扱いをやめて通常の塊として並べ直す
        for (c in bracketBuf) segs.add(false to listOf(c))
    }
    val rowsBuilt = mutableListOf<List<String>>()
    var runBuf = mutableListOf<String>()
    fun flushRun() {
        if (runBuf.isNotEmpty()) {
            rowsBuilt.addAll(splitChunks(runBuf.toList()))
            runBuf = mutableListOf()
        }
    }
    for ((isBracket, segChunks) in segs) {
        if (isBracket) {
            flushRun()
            rowsBuilt.addAll(splitLongBracket(segChunks))
        } else {
            runBuf.addAll(segChunks)
        }
    }
    flushRun()
    // 改行は最大3行まで。括弧を1行にすると3行を超える場合は、括弧ルールを無視して通常分割にする
    val baseRows: List<List<String>> = when {
        rowsBuilt.isEmpty() -> listOf(chunks)
        rowsBuilt.size > 3 -> splitChunks(chunks)
        else -> rowsBuilt
    }
    // クレジット行（作詞・作曲・編曲など）は「：」の直後を改行位置にする
    val creditWords = PV_CREDIT_WORDS
    val colonChunkIdx = if (creditWords.any { text.contains(it) }) chunks.indexOfFirst { it.contains("：") || it.contains(":") } else -1
    val rowsRaw: List<List<String>> = if (colonChunkIdx in 0 until chunks.size - 1) {
        listOf(chunks.subList(0, colonChunkIdx + 1), chunks.subList(colonChunkIdx + 1, chunks.size))
    } else baseRows
    // 1文字だけの行は作らない: 隣の行と合体させる（「お／膳立て」のように割れるのを防ぐ）
    val rows: List<List<String>> = run {
        val fixed = rowsRaw.toMutableList()
        var ri = 0
        while (fixed.size > 1 && ri < fixed.size) {
            val charCount = fixed[ri].sumOf { it.count { ch -> ch != ' ' && ch != '　' } }
            if (charCount == 1) {
                if (ri < fixed.size - 1) {
                    fixed[ri] = fixed[ri] + fixed[ri + 1]
                    fixed.removeAt(ri + 1)
                } else {
                    fixed[ri - 1] = fixed[ri - 1] + fixed[ri]
                    fixed.removeAt(ri)
                }
            } else {
                ri++
            }
        }
        fixed
    }
    // タイトルコール用（M418fix）: 曲名は極力1行で出すため、分割した行を1行に戻す
    // M507: ただし括弧付きで長いタイトル（全体15em超）は、括弧の手前で割れる通常分割の行を使う
    val totalEmAll = chunks.sumOf { chunkEm(it).toDouble() }.toFloat() + gapEm * (chunks.size - 1).coerceAtLeast(0)
    val rowsDisp = if (titleCallSplit && totalEmAll > 15f && rows.size >= 2) rows else if (singleLine) listOf(chunks) else rows
    fun rowEm(row: List<String>): Float = row.sumOf { chunkEm(it).toDouble() }.toFloat() + gapEm * (row.size - 1).coerceAtLeast(0)
    // ユニットごとの英字フォント適用フラグ。半角でも英字・数字を含むユニットだけを英字フォントにし、
    // 記号だけのユニット（() 等）は直前のユニットの扱いに合わせる（先頭にある場合は直後を見る）。
    // 日本語の文中で半角記号が英字フォントになってしまうのを防ぐ
    val unitEnFlags: List<Boolean> = if (enFontFamily == null) emptyList() else {
        val flat = rowsDisp.flatten().flatMap { renderUnitsOf(it) }
        // -1 = 記号のみ（未定）, 0 = 日本語フォント, 1 = 英字フォント
        val state = IntArray(flat.size) { idx ->
            val u = flat[idx]
            when {
                u.isEmpty() || u.any { it !in ' '..'~' } -> 0
                u.length == 1 -> if (latinDominant) 1 else 0 // 1文字ユニットは英詞中心の行では英字フォント、日本語中心の行では日本語フォント
                u.any { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' } -> 1
                else -> -1
            }
        }
        var prevFlag = -1
        for (idx in state.indices) {
            if (state[idx] == -1) {
                if (prevFlag != -1) state[idx] = prevFlag
            } else {
                prevFlag = state[idx]
            }
        }
        var nextFlag = 0
        for (idx in state.indices.reversed()) {
            if (state[idx] == -1) state[idx] = nextFlag else nextFlag = state[idx]
        }
        state.map { it == 1 }
    }
    val longestRowEm = rowsDisp.maxOf { rowEm(it) }.coerceAtLeast(1f)
    // 行ごとの大きさを均等に: どの行も「枠いっぱいに広がるサイズ」を基本にし、短い行だけ高さ上限で止める
    val heightCapBase = when {
        rowsDisp.size >= 3 -> 40f
        rowsDisp.size == 2 -> 52f
        else -> 64f
    }
    // M696: 没入横は画面高さから逆算して下にはみ出さない上限にする（2行＋ルビ＋行間で約2.6行分）
    val fsHeightCap = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.30f)
    val heightCap = if (bigText) minOf(heightCapBase * 1.8f, fsHeightCap) else heightCapBase
    val fitSize = minOf((screenWidthDp - 8f) / (longestRowEm * 1.06f), heightCap) * fontScale
    val lineOffsetX = ((baseSeed / 7) % 17 - 8).dp
    val lineOffsetY = ((baseSeed / 11) % 13 - 6).dp
    val row2Indent = ((baseSeed / 13) % 4 * 14).dp
    // 退場は1本の時計（exitProgress）で全文字を駆動する（位相だけ文字ごとにずらす）
    val exitProgress = remember { Animatable(0f) }
    // 行共有クロック（M158b）: ユニット側のアニメーションは全てこの1本から閉形式で位相計算する。
    // 退場インスタンスでは表示時間（lineDurationMs）で凍結し、退場開始時点の姿勢を再現する
    // M533/M534: 行時計は再生位置から駆動する。位置報告は約0.3秒間隔なので、
    // 届いた位置をアンカーにして経過時間で外挿し、位相を正確に保つ（ワイプと同じ方式）。
    // 途中表示では過ぎた文字の入場がカットされ、シークでは位相が再同期し、
    // 一時停止中は時計も止まる
    var anchorPos by remember { mutableStateOf(if (positionMs >= 0L) LyricWipeClock.estimate(System.currentTimeMillis(), positionMs) else -1L) }
    var anchorWall by remember { mutableStateOf(System.currentTimeMillis()) }
    var anchorPlaying by remember { mutableStateOf(isPlaying) }
    var prevReportedPos by remember { mutableStateOf(positionMs) }
    LaunchedEffect(positionMs, isPlaying) {
        if (positionMs < 0L) return@LaunchedEffect
        val nowMs = System.currentTimeMillis()
        // 報告値が急に跳んだらシークとみなして即座に合わせる。
        // 通常のブレ（少し後ろの報告）では時計を後退させない
        val seeked = positionMs < prevReportedPos - 250L || positionMs > prevReportedPos + 1500L
        prevReportedPos = positionMs
        val curDraw = when {
            anchorPos < 0L -> positionMs
            anchorPlaying -> anchorPos + (nowMs - anchorWall).coerceIn(0L, 500L)
            else -> anchorPos
        }
        anchorPos = if (!seeked && positionMs < curDraw && curDraw - positionMs <= 800L) curDraw else positionMs
        anchorWall = nowMs
        anchorPlaying = isPlaying
        LyricWipeClock.update(anchorPos, anchorWall)
    }
    val lineClock = remember {
        mutableStateOf(
            when {
                exiting -> lineDurationMs
                anchorPos >= 0L -> (anchorPos - lineStartMs).coerceAtLeast(0L)
                else -> 0L
            }
        )
    }
    // M540: 行同期（文字同期なし）の行は、表示開始時点の経過時間を入場の起点にする。
    // 行時計は再生位置駆動（M534）なので、行の切り替わり検出が遅れると
    // 入場アニメーションが過ぎた分だけスキップされて一瞬で全文字が出てしまっていた。
    // 表示された瞬間から1文字50msずつずらして入場させる
    val entryBaseMs = remember { if (words.isEmpty() && !exiting) lineClock.value else 0L }
    // M590: 装飾エフェクト（白スワイプ・粒子等）は表示開始を起点にする。単語同期の行は
    // 行切り替わり検出が遅れるとエフェクトが途中／終了状態から始まって一瞬しか見えなかった
    val fxBaseMs = remember { if (!exiting) lineClock.value else 0L }
    if (!exiting) {
        LaunchedEffect(Unit) {
            var freeRunStart = -1L
            while (true) {
                withFrameMillis {
                    val nowMs = System.currentTimeMillis()
                    val v = when {
                        anchorPos >= 0L -> {
                            val drawPos = if (anchorPlaying) anchorPos + (nowMs - anchorWall).coerceIn(0L, 500L) else anchorPos
                            (drawPos - lineStartMs).coerceAtLeast(0L)
                        }
                        else -> {
                            // 再生位置が渡されない場合の従来動作（表示開始から数える）
                            if (freeRunStart < 0L) freeRunStart = nowMs
                            nowMs - freeRunStart
                        }
                    }
                    if (v != lineClock.value) lineClock.value = v
                }
            }
        }
    }
    // 「落」を含む行は、退場のときに文字をバラさず行ごと画面下へ落下させる
    val fallLine = FALL_WORDS.any { text.contains(it) }
    // 単語で発火する入場・退場エフェクトの対象判定
    // 否定語（ない等）には打ち消し線ではなく☓アイコンを付ける（対象語の開始位置を塊ごとに探す）
    val sandLine = SAND_WORDS.any { text.contains(it) }
    val dreamLine = DREAM_WORDS.any { text.contains(it) }
    val windLine = WIND_WORDS.any { text.contains(it) }
    val rippleWord = RIPPLE_WORDS.any { text.contains(it) }
    if (exiting) {
        LaunchedEffect(Unit) {
            exitProgress.animateTo(1f, animationSpec = tween(durationMillis = 380, easing = LinearEasing))
        }
    }
    // 行の表示時間が極端に短いときは、装飾エフェクトを出す暇がないので歌詞の表示を優先する
    val effKind = when {
        lineDurationMs < 1400L -> 0
        text.contains("！") || text.contains("!") -> 4
        text.contains("円") -> 1
        text.contains("四角形") -> 10
        text.contains("三角形") -> 9
        text.contains("線") -> 8
        else -> effectKind
    }
    // 装飾エフェクト（親から渡される。前の行と被らないランダム）:
    // 0=下線スイープ / 1=波紋 / 2=白スワイプ / 3=点滅 / 4=グリッチ / 5=枠線 / 6=粒子バースト / 7=波打ち登場
    // 夢フレームの位相は共有時計（camDriftMs、10fps）から導く。以前は行ごとに
    // InfiniteTransition を2つ常時回していて、使われない wavePhase 含め無駄に重かった
    // カメラワーク: 全行に、入場と退場がつながるカメラの流れを付ける。
    // camFlow: 0=右へ流れる（退場は右へ・入場は左から） 1=左へ 2=上へ 3=下へ 4=押し込む（ズームイン系） 5=引く（ズームアウト系） 6=回転（傾いて入ってまっすぐに戻る。退場は同じ向きに回転し続けて抜ける）
    // -1 のときは baseSeed から決める。入場はイーズアウト、退場はイーズインで、退場と次の入場が同じ流れを共有する
    val camFlowEff = if (camFlow >= 0) camFlow else Math.floorMod(baseSeed * 13 + 7, 7)
    // M555: カメラ入場はeaseOut（速く入ってゆっくり止まる）
    val camAnimValue by remember(exiting, camFlowEff) {
        derivedStateOf { if (exiting) 1f else pvElapsedProgress((lineClock.value - entryBaseMs).coerceAtLeast(0L), 0L, if (camFlowEff >= 4) 1100L else 800L, CubicBezierEasing(0f, 0f, 0.58f, 1f)) }
    }
    val camDensity = LocalDensity.current
    val camSlideXPx = with(camDensity) { (screenWidthDp * 0.24f * TUNE_CAM_SLIDE).dp.toPx() }
    val camSlideYPx = with(camDensity) { (fitSize * 1.7f * TUNE_CAM_SLIDE).dp.toPx() }
    val camDriftAmpXPx = with(camDensity) { (5f * TUNE_DRIFT_AMP).dp.toPx() }
    val camDriftAmpYPx = with(camDensity) { (3.5f * TUNE_DRIFT_AMP).dp.toPx() }
    // 規制の白塗りは行全体で1つの時計を共有し、連なった伏せ字を一気に覆う
    val censorValue by remember(exiting) {
        derivedStateOf { if (exiting) 1f else pvElapsedProgress(lineClock.value, 600L, 650L, FastOutSlowInEasing) }
    }
    // カメラの手ブレ: 周期の違うサイン波を重ね、座標がずっとゆるく漂う（位相は共有時計で全行共通）
    // 初期値も現在時刻から入れる（0で始めると、行が切り替わる瞬間にカメラ位置が飛んでガタつくため）
    val camDriftMs = remember { mutableStateOf(System.currentTimeMillis() - PvCamClock.startMs) }
    LaunchedEffect(Unit) {
        while (true) {
            camDriftMs.value = System.currentTimeMillis() - PvCamClock.startMs
            // 手ブレは周期が数秒のゆっくりした動きなので、60fpsで更新し続けると
            // 大きな文字の影ごと毎フレーム再描画されて重くなる。10fpsに間引く
            delay(100)
        }
    }
    // 疑似視差用: この行のカメラ平行移動量（スライド＋手ブレ）を状態として共有する。
    // 文字ごとに「大きさ＝奥行き」ぶんのズレを足すことで、カメラが動いたときに視差が出る。
    // 値は PvLyricUnit の graphicsLayer 内でのみ読むので、再コンポーズは走らない
    val camFlowState = rememberUpdatedState(camFlowEff)
    val camExitingState = rememberUpdatedState(exiting)
    val camTransState = remember {
        derivedStateOf {
            val flow = camFlowState.value
            val ex = camExitingState.value
            val camP = if (ex) 0f else camAnimValue
            var tx = 0f
            var ty = 0f
            when (flow) {
                0 -> tx = (if (ex) camP else camP - 1f) * camSlideXPx
                1 -> tx = (if (ex) -camP else 1f - camP) * camSlideXPx
                2 -> ty = (if (ex) -camP else 1f - camP) * camSlideYPx
                3 -> ty = (if (ex) camP else camP - 1f) * camSlideYPx
            }
            val driftT = camDriftMs.value / 1000f
            val driftX = (Math.sin(driftT * 1.185) * 0.7 + Math.sin(driftT * 0.706 + 1.7) * 0.3).toFloat()
            val driftY = (Math.sin(driftT * 0.938 + 0.6) * 0.7 + Math.sin(driftT * 0.556 + 3.1) * 0.3).toFloat()
            tx += driftX * camDriftAmpXPx
            ty += driftY * camDriftAmpYPx
            Offset(tx, ty)
        }
    }
    // 「深」は縦に下へ、「長」は横に伸びる（時計は行全体で共有し、隣の文字を押す動きと同期させる）
    val hasStretch = STRETCH_VERTICAL_WORDS.any { text.contains(it) } || STRETCH_HORIZONTAL_WORDS.any { text.contains(it) }
    val stretchValue by remember(exiting) {
        derivedStateOf { if (exiting) 1f else pvElapsedProgress(lineClock.value, 450L, 1100L, FastOutSlowInEasing) }
    }
    val barValue by remember(exiting) {
        derivedStateOf {
            val el = (lineClock.value - fxBaseMs).coerceAtLeast(0L)
            when {
                exiting -> 0f
                el < 260L -> pvElapsedProgress(el, 0L, 260L, FastOutSlowInEasing)
                else -> 1f + pvElapsedProgress(el, 330L, 300L, FastOutSlowInEasing)
            }
        }
    }
    // M554: 行同期の行は文字入場（entryBaseMs）と同じ起点で装飾エフェクトも始める。
    // 以前は再生位置駆動のままだったため、行切り替わり検出が遅れると
    // 粒子バースト等の入場エフェクトが途中／終了状態から始まって見えなかった
    val rippleValue by remember(exiting) {
        derivedStateOf { if (exiting) 0f else pvElapsedProgress((lineClock.value - fxBaseMs).coerceAtLeast(0L), 470L, 1150L, LinearEasing) }
    }
    val fxValue by remember(exiting) {
        derivedStateOf { if (exiting) 0f else pvElapsedProgress((lineClock.value - fxBaseMs).coerceAtLeast(0L), 0L, 1300L, LinearEasing) }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .offset(x = lineOffsetX, y = lineOffsetY)
            .graphicsLayer {
                // 退場は行全体のフェードのみ（M207）: 最初から最後まで薄くしていく
                alpha = if (exiting) 1f - exitProgress.value else 1f
                // カメラワーク: 退場も次の行の入場と同じ流れで抜ける（M552。
                // 例: 左へ退場したら次の行は右から入場。退場は加速しながら抜ける）
                val camP = if (exiting) pvEaseIn.transform(exitProgress.value) else camAnimValue // M555: 退場はeaseIn
                when (camFlowEff) {
                    0 -> translationX = (if (exiting) camP else camP - 1f) * camSlideXPx
                    1 -> translationX = (if (exiting) -camP else 1f - camP) * camSlideXPx
                    2 -> translationY = (if (exiting) -camP else 1f - camP) * camSlideYPx
                    3 -> translationY = (if (exiting) camP else camP - 1f) * camSlideYPx
                    4 -> { val s = if (exiting) 1f + 0.5f * camP else 0.72f + 0.28f * camP; scaleX = s; scaleY = s }
                    6 -> {
                        rotationZ = if (exiting) 10f * camP else -14f * (1f - camP)
                        val s = if (exiting) 1f else 0.92f + 0.08f * camP; scaleX = s; scaleY = s
                    }
                    else -> { val s = if (exiting) 1f - 0.3f * camP else 1.45f - 0.45f * camP; scaleX = s; scaleY = s }
                }
                // 手ブレ（サイン波の重ね合わせで、ゆるく漂い続ける）
                val driftT = camDriftMs.value / 1000f
                val driftX = (Math.sin(driftT * 1.185) * 0.7 + Math.sin(driftT * 0.706 + 1.7) * 0.3).toFloat()
                val driftY = (Math.sin(driftT * 0.938 + 0.6) * 0.7 + Math.sin(driftT * 0.556 + 3.1) * 0.3).toFloat()
                translationX += driftX * camDriftAmpXPx
                translationY += driftY * camDriftAmpYPx
                rotationZ += (Math.sin(driftT * 0.647 + 2.0) * 0.35).toFloat()
                // 3Dモード: 行全体を1枚の面として少し奥へ倒す
                if (tilt3d) {
                    rotationX = 15f
                    cameraDistance = 9f * camDensity.density
                }
                // 「落」の行は文字ごとにバラバラに落下する（PvLyricUnit 側で処理）
            }
    ) {
        if (dreamLine) {
            // 「夢・思い出」の行は、行全体をもくもくした雲のフレームで囲う（しっぽなどのアイコンは付けない）
            Canvas(modifier = Modifier.matchParentSize()) {
                val dreamPhase = ((camDriftMs.value % 3400L) / 3400f) * 6.2832f
                val fadeA = if (exiting) 1f - exitProgress.value else 1f
                val col = Color.White.copy(alpha = 0.6f * fadeA)
                val W = size.width
                val H = size.height
                val padX = 16.dp.toPx()
                val padY = 12.dp.toPx()
                val bw = W + padX * 2f
                val bh = H + padY * 2f
                // もくもく感: 輪郭に沿って大きめの膨らみを密に重ね、外向きの弧だけを描く。
                // 各膨らみはサイン波で位相をずらしながら膨らんだりしぼんだりして、雲がうねって見える
                val puffs = 26
                val perimeter = (bw + bh) * 1.57f
                for (i in 0 until puffs) {
                    val t = i.toFloat() / puffs
                    val ang = t * 6.2832f
                    val wobble = kotlin.math.sin(dreamPhase + i * 0.85f)
                    val push = 1f + 0.045f * kotlin.math.sin(dreamPhase * 1.0f + i * 1.7f)
                    val cx = W / 2f + kotlin.math.cos(ang) * (bw / 2f) * push
                    val cy = H / 2f + kotlin.math.sin(ang) * (bh / 2f) * push
                    val baseR = perimeter / puffs * 0.66f * (0.8f + ((i * 37 + baseSeed) % 10) / 20f)
                    val r = baseR * (1f + 0.13f * wobble)
                    drawArc(
                        color = col,
                        startAngle = (ang * 57.2958f) - 62f,
                        sweepAngle = 124f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }
        }
        if (!suppressWave && WAVE_WORDS.any { text.contains(it) }) {
            // 流・波・海は、間奏アートと同じベジェ曲線の波を文字の後ろに敷く
            val waveFade = if (exiting) 1f - exitProgress.value else fxValue
            PvInterludeArt(
                accentColor = accentColor,
                modifier = Modifier.matchParentSize().graphicsLayer { alpha = waveFade.coerceIn(0f, 1f) }
            )
        }
        if (effKind == 1) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val t = rippleValue
                if (t > 0f && t < 1f) {
                    for (k in 0 until 3) {
                        val local = (t * 1.35f - k * 0.16f).coerceIn(0f, 1f)
                        if (local > 0f) {
                            val cx = size.width * (0.24f + 0.26f * k) + ((baseSeed / (k + 3)) % 40 - 20).toFloat()
                            val cy = size.height * (0.32f + 0.18f * ((baseSeed / (k + 5)) % 3))
                            drawCircle(
                                color = accentColor.copy(alpha = (1f - local) * 0.28f),
                                radius = local * size.height * 1.45f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 3.5f)
                            )
                        }
                    }
                }
            }
        }
        if (effKind == 9 || effKind == 10) {
            // 図形の波紋: 三角形・四角形の輪が広がる
            Canvas(modifier = Modifier.matchParentSize()) {
                val t = rippleValue
                if (t > 0f && t < 1f) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    for (k in 0 until 3) {
                        val lt = ((t * 1.25f) - k * 0.18f).coerceIn(0f, 1f)
                        if (lt <= 0f) continue
                        val r = lt * size.width * 0.42f
                        val alpha = (1f - lt) * 0.28f
                        if (effKind == 9) {
                            val path = Path().apply {
                                moveTo(cx, cy - r)
                                lineTo(cx + r * 0.87f, cy + r * 0.5f)
                                lineTo(cx - r * 0.87f, cy + r * 0.5f)
                                close()
                            }
                            drawPath(path, accentColor.copy(alpha = alpha), style = Stroke(width = 3.5f))
                        } else {
                            drawRect(accentColor.copy(alpha = alpha), topLeft = Offset(cx - r, cy - r), size = Size(r * 2f, r * 2f), style = Stroke(width = 3.5f))
                        }
                    }
                }
            }
        }
        if (effKind == 8) {
            // 線エフェクト: アクセント色の横線が3本、左から右へ伸びて消える
            Canvas(modifier = Modifier.matchParentSize()) {
                val t = fxValue
                if (t > 0f && t < 1f) {
                    for (k in 0 until 3) {
                        val lt = ((t * 1.4f) - k * 0.16f).coerceIn(0f, 1f)
                        if (lt <= 0f) continue
                        val y = size.height * (0.22f + 0.28f * k)
                        drawLine(
                            color = accentColor.copy(alpha = sin(lt * 3.14159f) * 0.5f),
                            start = Offset(0f, y),
                            end = Offset(size.width * lt, y),
                            strokeWidth = 2.5f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
        if (effKind == 5 && !exiting) {
            // 枠線: 行を囲む角丸の枠がふわっと現れて消える
            val ft = fxValue
            if (ft > 0f && ft < 1f) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val inset = (1f - ft) * size.width * 0.06f + 6f
                    drawRoundRect(
                        color = accentColor.copy(alpha = sin(ft * 3.14159f) * 0.5f),
                        topLeft = Offset(inset, inset * 0.6f),
                        size = Size(size.width - inset * 2f, size.height - inset * 1.2f),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = Stroke(width = 3f)
                    )
                }
            }
        }
        if (effKind == 6 && !exiting) {
            // 粒子バースト: 行の中心からキラキラと粒が飛び散る
            val ft = fxValue
            if (ft > 0f && ft < 1f) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val pe = 1f - (1f - ft) * (1f - ft) * (1f - ft)
                    val bcx = size.width / 2f
                    val bcy = size.height / 2f
                    for (i in 0 until 12) {
                        val ang = (i * 137.5f + baseSeed * 7f) * 0.0174533f
                        val dist = pe * size.width * (0.16f + (i % 4) * 0.05f)
                        val px = bcx + kotlin.math.cos(ang.toDouble()).toFloat() * dist
                        val py = bcy + kotlin.math.sin(ang.toDouble()).toFloat() * dist * 0.6f
                        val pa = (1f - ft * 0.7f) * 0.85f
                        if (i % 3 == 0) {
                            drawSparkle(px, py, (1f - ft * 0.5f) * 13f, accentColor, pa)
                        } else {
                            drawCircle(color = accentColor.copy(alpha = pa), radius = 3.2f, center = Offset(px, py))
                        }
                    }
                }
            }
        }
        // 単語で発火する入場・退場エフェクト: 響=波紋たくさん / 砂・消・壊=粒子化して吹き飛ぶ（モザイクはユニット側で「隠」の文字だけにかける）
        if (sandLine || rippleWord) {
            Canvas(modifier = Modifier.matchParentSize().zIndex(5f)) {
                val W = size.width
                val H = size.height
                if (rippleWord && !exiting) {
                    val ft = fxValue
                    if (ft > 0f && ft < 1f) {
                        for (i in 0 until 6) {
                            val p = (ft * 1.5f - i * 0.13f).coerceIn(0f, 1f)
                            if (p <= 0f || p >= 1f) continue
                            val cx = W * (0.5f + ((baseSeed + i * 37) % 13 - 6) * 0.03f)
                            drawCircle(color = accentColor.copy(alpha = (1f - p) * 0.5f), radius = p * W * 0.34f, center = Offset(cx, H * 0.5f), style = Stroke(width = 1.6.dp.toPx()))
                        }
                    }
                }

            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
        var globalIndex = 0
        var pvTextPos = 0
        var prevUnitGi = -1
        var prevCharFactor = 1f
        // M553: 小文字・伸ばし棒・中点の位置を前の文字に合わせるための保持
        var prevUnitYOffsetDp = 0f
        var prevUnitRot = 0f
        var inParen = startsInParen
        rowsDisp.forEachIndexed { rowIdx, rowChunks ->
        val unitsInRow = rowChunks.sumOf { renderUnitsOf(it).size }
        var rowUnitIdx = 0
        // 同じ1文字が3つ以上連続する並び（超超超…など）を行単位で先に検出しておく。
        // 対象ユニットは横に詰めて重ね、先頭ほど薄くする
        val rowUnitTexts = rowChunks.flatMap { renderUnitsOf(it) }
        val repeatIdxArr = IntArray(rowUnitTexts.size) { -1 }
        val repeatLenArr = IntArray(rowUnitTexts.size) { 0 }
        val repeatStartArr = IntArray(rowUnitTexts.size) { -1 }
        val repeatSpanArr = IntArray(rowUnitTexts.size) { 0 }
        // 「長」が横に伸びたとき、隣の文字が押される量（近いほど大きく、2つ先まで）
        // 規制表現（伏せ字）の検出: ワード全体ではなく、規制された部分のユニットだけを白塗り対象にする
        val censorStartArr = FloatArray(rowUnitTexts.size) { 0f }
        val censorEndArr = FloatArray(rowUnitTexts.size) { 0f }
        // 連なった伏せ字を一気に覆うため、ユニットの規制区間が「ラン全体の何割〜何割」かも持つ
        val censorRunAArr = FloatArray(rowUnitTexts.size) { 0f }
        val censorRunBArr = FloatArray(rowUnitTexts.size) { 1f }
        run {
            val rowText = rowUnitTexts.joinToString("")
            val ranges = mutableListOf<IntRange>()
            // 「自主規制」は前後の括弧ごと対象にする
            var si = rowText.indexOf("自主規制")
            while (si >= 0) {
                var st = si
                var en = si + 4
                if (st > 0 && rowText[st - 1] in "（(【［") st--
                if (en < rowText.length && rowText[en] in "）)】］") en++
                ranges.add(st until en)
                si = rowText.indexOf("自主規制", en)
            }
            // 伏せ字グリフの連続: 〇○●■□は伏せ字専用に近いので1文字でも対象、*・―・-・×等は2文字以上の連続だけ対象
            val strongMask = setOf('〇', '○', '●', '■', '□')
            val weakMask = setOf('*', '＊', '―', '—', '－', '-', '×', '✕', '✖')
            var mi = 0
            while (mi < rowText.length) {
                if (rowText[mi] in strongMask || rowText[mi] in weakMask) {
                    var mj = mi
                    var hasStrong = false
                    while (mj < rowText.length && (rowText[mj] in strongMask || rowText[mj] in weakMask)) {
                        if (rowText[mj] in strongMask) hasStrong = true
                        mj++
                    }
                    if (hasStrong || mj - mi >= 2) ranges.add(mi until mj)
                    mi = mj
                } else mi++
            }
            if (ranges.isNotEmpty()) {
                var pos = 0
                for (idx in rowUnitTexts.indices) {
                    val uLen = rowUnitTexts[idx].length
                    val uEnd = pos + uLen
                    if (uLen > 0) {
                        for (r in ranges) {
                            val oStart = maxOf(pos, r.first)
                            val oEnd = minOf(uEnd, r.last + 1)
                            if (oEnd > oStart) {
                                val sf = (oStart - pos).toFloat() / uLen
                                val ef = (oEnd - pos).toFloat() / uLen
                                val censorFirst = censorEndArr[idx] == 0f
                                if (censorFirst || sf < censorStartArr[idx]) censorStartArr[idx] = sf
                                if (ef > censorEndArr[idx]) censorEndArr[idx] = ef
                                if (censorFirst) {
                                    val runLenChars = (r.last - r.first + 1).toFloat()
                                    censorRunAArr[idx] = (oStart - r.first).toFloat() / runLenChars
                                    censorRunBArr[idx] = (oEnd - r.first).toFloat() / runLenChars
                                }
                            }
                        }
                    }
                    pos = uEnd
                }
            }
        }
        val stretchPushArr = FloatArray(rowUnitTexts.size) { r ->
            var f = 0f
            for (s in rowUnitTexts.indices) {
                if (s != r && STRETCH_HORIZONTAL_WORDS.any { w -> rowUnitTexts[s].contains(w) }) {
                    val d = kotlin.math.abs(r - s)
                    val fall = when (d) { 1 -> 1.0f; 2 -> 0.45f; else -> 0f }
                    f += (if (r > s) 1f else -1f) * fall
                }
            }
            f
        }
        run {
            var runStart = 0
            while (runStart < rowUnitTexts.size) {
                val t = rowUnitTexts[runStart]
                var runEnd = runStart + 1
                while (runEnd < rowUnitTexts.size && rowUnitTexts[runEnd] == t) runEnd++
                val runLen = runEnd - runStart
                val ch = t.singleOrNull()
                // 四字熟語（堂々・戦々恐々など）や通常語の誤反応を避けるため、文字の種類を問わず3連続から対象にする
                val need = 3
                if (runLen >= need && ch != null && !ch.isWhitespace() && ch !in "。、・…‥！？!?ー") {
                    for (k in runStart until runEnd) {
                        repeatIdxArr[k] = k - runStart
                        repeatLenArr[k] = runLen
                        repeatStartArr[k] = runStart
                        repeatSpanArr[k] = runLen
                    }
                }
                runStart = runEnd
            }
        }
        // 単語・フレーズ単位の繰り返し（誰も誰も誰も、のような型）も重ね表示の対象にする。
        // 1文字の連続は上の処理が担当するので、ここでは2ユニット以上の型だけを見る
        run {
            var s = 0
            while (s < rowUnitTexts.size) {
                if (repeatLenArr[s] > 0) {
                    s++
                    continue
                }
                var placed = false
                for (blockLen in 2..6) {
                    if (s + blockLen * 2 > rowUnitTexts.size) break
                    val block = rowUnitTexts.subList(s, s + blockLen)
                    // 句読点・空白・長音を含む型と、全て同じユニットの型（1文字連続側で処理）は対象外
                    if (block.any { it.isBlank() || it in listOf("。", "、", "・", "…", "‥", "！", "？", "!", "?", "ー") }) continue
                    if (block.all { it == block[0] }) continue
                    // 繰り返しの間にスペースが挟まっていてもよい（ズキリ ズキリ、のような表記ゆれ対応）
                    val starts = mutableListOf(s)
                    var cursor = s + blockLen
                    while (true) {
                        var probe = cursor
                        while (probe < rowUnitTexts.size && rowUnitTexts[probe].isBlank()) probe++
                        if (probe + blockLen > rowUnitTexts.size) break
                        if (rowUnitTexts.subList(probe, probe + blockLen) != block) break
                        starts.add(probe)
                        cursor = probe + blockLen
                    }
                    val occ = starts.size
                    // 2回だけの繰り返しは、四字熟語やオノマトペの定型（ABAB）と区別がつかないため対象外。
                    // 強調の繰り返しとして扱うのは3回以上だけにする
                    if (occ < 3) continue
                    val spanEnd = cursor
                    // 型の途中に、すでに1文字連続で割り当て済みのユニットが混ざっていたらやめる
                    if ((s until spanEnd).any { repeatLenArr[it] > 0 }) continue
                    starts.forEachIndexed { oi, st ->
                        for (k in st until st + blockLen) {
                            repeatIdxArr[k] = oi
                            repeatLenArr[k] = occ
                            repeatStartArr[k] = s
                            repeatSpanArr[k] = spanEnd - s
                        }
                    }
                    s = spanEnd
                    placed = true
                    break
                }
                if (!placed) s++
            }
        }
        // 規制範囲にかかるユニットは、繰り返しの重ねエフェクトを解除して規制の白塗りを優先する
        for (idx in rowUnitTexts.indices) {
            if (censorEndArr[idx] > censorStartArr[idx]) {
                repeatIdxArr[idx] = -1
                repeatLenArr[idx] = 0
            }
        }
        Box {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (rowIdx > 0) Modifier.padding(start = row2Indent, top = (if ((0 until rowIdx).any { rd -> rowsDisp[rd].any { c -> STRETCH_VERTICAL_WORDS.any { w -> c.contains(w) } } }) (stretchValue * fitSize * 0.45f).dp else 0.dp)) else Modifier
        ) {
            rowChunks.forEachIndexed { posInRow, chunk ->
                if (posInRow > 0 && latinDominant) {
                    Spacer(Modifier.width((fitSize * 0.32f).dp))
                }
                // コーラス部分（括弧の中・yeah等の掛け声）は薄く表示する
                val chunkDim = inParen || chunk.startsWith("（") || chunk.startsWith("(") || isChorusWord(chunk)
                if (chunk.contains("（") || chunk.contains("(")) inParen = true
                if (chunk.contains("）") || chunk.contains(")")) inParen = false
                val chunkGhost = GHOST_WORDS.any { chunk.contains(it) }
                val chunkPileWord = PILE_WORDS.firstOrNull { chunk.contains(it) }
                val chunkPileStart = chunkPileWord?.let { chunk.indexOf(it) } ?: -1
                // 液体っぽい単語は、文字の下端から液が垂れるエフェクトにする（対象語と色はデータ配信側で管理）
                var dripStartFound = -1
                val chunkDrip: Pair<String, Color>? = DRIP_WORDS.firstOrNull { (w, _) ->
                    val ex = DRIP_EXCLUSIONS[w] ?: emptyList()
                    var from = 0
                    var ok = false
                    while (true) {
                        val i = chunk.indexOf(w, from)
                        if (i < 0) break
                        if (ex.any { chunk.startsWith(it, i) }) {
                            from = i + 1
                            continue
                        }
                        dripStartFound = i
                        ok = true
                        break
                    }
                    ok
                }
                val chunkDripStart = if (chunkDrip != null) dripStartFound else -1
                // バラバラ・壊れる系の単語は、設定に関係なく文字をパーツに分解したまま揺らす
                val chunkPartsWord = PARTS_WORDS.firstOrNull { chunk.contains(it) }
                val chunkPartsStart = chunkPartsWord?.let { chunk.indexOf(it) } ?: -1
                val chunkMosaicWord = MOSAIC_WORDS.firstOrNull { chunk.contains(it) }
                val chunkMosaicStart = chunkMosaicWord?.let { chunk.indexOf(it) } ?: -1
                // 跳ねる系の単語は、対象の文字だけスプリングで弾んで入場する（対象語はデータ配信側で管理）
                val chunkBounceWord = BOUNCE_WORDS.firstOrNull { chunk.contains(it) }
                val chunkBounceStart = chunkBounceWord?.let { chunk.indexOf(it) } ?: -1
                // 震える系の単語は、対象の文字だけ表示中ずっと小刻みに震える（対象語はデータ配信側で管理）
                val chunkQuakeWord = QUAKE_WORDS.firstOrNull { chunk.contains(it) }
                val chunkQuakeStart = chunkQuakeWord?.let { chunk.indexOf(it) } ?: -1
                // 複数文字の色ワード（希望・想い等）は塊単位で判定し、該当する文字だけに色を渡す
                val chunkColorHit = (COLOR_WORDS + ASSOC_COLOR_WORDS).firstOrNull { (w, _) -> w.length > 1 && chunk.contains(w) }
                val chunkColorStart = chunkColorHit?.let { chunk.indexOf(it.first) } ?: -1
                val chunkArrow = Regex("行[くきけこっか]").containsMatchIn(chunk)
                // M559: 品詞で動き分け（名詞・動詞等=大きく派手、助詞だけ=控えめ）
                val chunkStrength = YomiEstimator.chunkStrength(chunk)
                val foundAt = text.indexOf(chunk, pvTextPos)
                val chunkTextStart = if (foundAt >= 0) foundAt else pvTextPos
                pvTextPos = chunkTextStart + chunk.length
                val pvRubySegs = pvRubyAll
                    .filter { it.first in chunkTextStart until chunkTextStart + chunk.length }
                    .map { Triple(it.first - chunkTextStart, it.second - chunkTextStart, it.third) }
                val chunkUnits = renderUnitsOf(chunk)
                var chunkCharPos = 0
                var unitIdxInChunk = 0
                for (ru in chunkUnits) {
                    val gi = globalIndex++
                    unitIdxInChunk++
                    val rIdx = rowUnitIdx++
                    // 文字同士がほんの少し被るくらいに、行の中心へ向けて詰める（画面外へのはみ出しは増やさない）
                    val uXShift = ((unitsInRow - 1) / 2f - rIdx) * fitSize * 0.05f
                    // 同字連続のユニットは並びの中心へさらに寄せて、横に重なるようにする
                    val repeatIdxHere = repeatIdxArr.getOrElse(rIdx) { -1 }
                    val repeatLenHere = repeatLenArr.getOrElse(rIdx) { 0 }
                    val repeatStartHere = repeatStartArr.getOrElse(rIdx) { -1 }
                    val repeatSpanHere = repeatSpanArr.getOrElse(rIdx) { 0 }
                    val repeatShift = if (repeatLenHere >= 2 && repeatIdxHere >= 0) {
                        val spanHere = if (repeatSpanHere > 0) repeatSpanHere else repeatLenHere
                        val runCenter = repeatStartHere + (spanHere - 1) / 2f
                        (runCenter - rIdx) * fitSize * 0.20f
                    } else 0f
                    val uXShiftTotal = uXShift + repeatShift
                    // 長音（ー）は前の文字と1パーツとして扱い、座標・角度・揺れの種を前の文字に統一する（バラけると読みづらいため）
                    // M553: 小文字（ゃゅょ等）と中点（・）も同じく前の文字に統一し、下端を揃える
                    val isSmallKana = ru.length == 1 && ru[0] in "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ"
                    val isMidMark = ru == "ー" || ru == "・"
                    val followsPrev = (isSmallKana || isMidMark) && prevUnitGi >= 0
                    val effGi = if (followsPrev) prevUnitGi else gi
                    prevUnitGi = gi
                    // 次が小文字の文字は、あまり下に下げない（M553）
                    val nextRu = chunkUnits.getOrNull(unitIdxInChunk)
                    val nextIsSmallKana = nextRu != null && nextRu.length == 1 && nextRu[0] in "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ"
                    val uSeed = Math.floorMod(baseSeed * 7 + effGi * 131, 997)
                    val charFactor = when {
                        ru.length > 1 && ru.all { it in '゠'..'ヿ' } -> 1.05f // カタカナ単語
                        ru.length > 1 -> 0.98f // 英単語
                        ru[0] in "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ" -> 1.0f // 小カナの縮小はPvLyricUnit内のスパンで1回だけ行う
                        ru[0] in '一'..'鿿' || ru[0] == '々' || ru[0] == '〆' || ru[0] == 'ヶ' -> 1.25f
                        ru[0] in 'ぁ'..'ゟ' -> 0.82f
                        ru[0] in '゠'..'ヿ' -> 1.05f
                        else -> 0.98f
                    }
                    // 長音は大きさの係数も前の文字に統一する（前の文字と段差が出ると別パーツに見えるため）
                    val effCharFactor = if (followsPrev && effGi != gi) prevCharFactor else charFactor
                    prevCharFactor = effCharFactor
                    // 行頭がひらがな続きの行は、先頭の1文字だけ漢字並みの大きさにする（2文字目より大きく）
                    val sizeFactor = (if (gi == 0 && leadHiraganaBoost) 1.25f else effCharFactor) * when (chunkStrength) { 2 -> 1.08f; 0 -> 0.90f; else -> 1f }
                    val unitStart = chunkCharPos; chunkCharPos += ru.length
                    // 文字同期がある行では、このユニットの実時刻（行頭からの差分）で入場させる
                    var unitDelayMs = -1L
                    if (charStartArr != null) {
                        // M614: 累積カーソルだと空白等でずれて次の単語の1文字目が早まるため、行内絶対位置で引く
                        charStartArr.getOrNull(chunkTextStart + unitStart)?.let { unitDelayMs = (it - lineStartMs).coerceIn(0L, 6000L) }
                    }
                    // モザイク対象語の文字にだけモザイクをかける
                    val mosaicStart = chunkMosaicStart
                    val mosaicLen = chunkMosaicWord?.length ?: 0
                    val unitMosaic = mosaicStart >= 0 && unitStart < mosaicStart + mosaicLen && unitStart + ru.length > mosaicStart
                    // 「積もる・重なる」系の文字は、同じ文字を上に重ねて表現する
                    val unitStretchKind = when {
                        STRETCH_VERTICAL_WORDS.any { w -> ru.contains(w) } -> 1
                        STRETCH_HORIZONTAL_WORDS.any { w -> ru.contains(w) } -> 2
                        else -> 0
                    }
                    val unitPile = chunkPileWord != null && unitStart < chunkPileStart + chunkPileWord.length && unitStart + ru.length > chunkPileStart
                    val unitDrip = if (chunkDrip != null && unitStart < chunkDripStart + chunkDrip.first.length && unitStart + ru.length > chunkDripStart) chunkDrip.second else null
                    val unitParts = chunkPartsWord != null && unitStart < chunkPartsStart + chunkPartsWord.length && unitStart + ru.length > chunkPartsStart
                    val unitBounce = chunkBounceWord != null && unitStart < chunkBounceStart + chunkBounceWord.length && unitStart + ru.length > chunkBounceStart
                    val unitQuake = chunkQuakeWord != null && unitStart < chunkQuakeStart + chunkQuakeWord.length && unitStart + ru.length > chunkQuakeStart
                    val unitChunkColor = if (chunkColorHit != null && unitStart < chunkColorStart + chunkColorHit.first.length && unitStart + ru.length > chunkColorStart) chunkColorHit.second else null
                    val censorStartHere = censorStartArr.getOrElse(rIdx) { 0f }
                    val censorEndHere = censorEndArr.getOrElse(rIdx) { 0f }
                    val unitCensored = censorEndHere > censorStartHere
                    // M541/M543: 入場の種類を文字ごとにランダムに混ぜる。
                    // 通常イージング40%／パーツ分解（合体）20%／バネ（跳ね）20%／回転20%。
                    // 単語由来の跳ね・分解と検閲文字は従来どおり優先する
                    val entryMix = Math.floorMod(baseSeed * 13 + gi * 29, 100)
                    // M559: 内容語の塊は派手な入場を増やし、助詞だけの塊は通常入場だけにする
                    val mixNormalEnd = when (chunkStrength) { 2 -> 20; 0 -> 100; else -> 40 }
                    val mixPartsEnd = mixNormalEnd + (100 - mixNormalEnd) / 3
                    val mixBounceEnd = mixPartsEnd + (100 - mixNormalEnd) / 3
                    val randomParts = !unitParts && !unitBounce && !unitCensored && entryMix in mixNormalEnd until mixPartsEnd
                    val randomBounce = !unitParts && !unitBounce && !unitCensored && entryMix in mixPartsEnd until mixBounceEnd
                    val randomSpin = !unitParts && !unitBounce && !unitCensored && entryMix >= mixBounceEnd && chunkStrength != 0
                    // バネの方向（0=上から/1=下から/2=左から/3=右から）と回転の向き
                    val bounceDirHere = Math.floorMod(baseSeed * 7 + gi * 17, 4)
                    val spinSignHere = if (Math.floorMod(baseSeed * 11 + gi * 23, 2) == 0) 1f else -1f
                    PvLyricUnit(
                        bold = bold,
                        unitText = ru,
                        uSize = ((fitSize * (0.92f + (uSeed % 22) / 100f) * sizeFactor).coerceIn(fitSize * 0.55f, fitSize * 1.35f)).sp,
                        uRot = if (unitCensored) 0f else if (followsPrev) prevUnitRot else {
                            val baseRot = ((uSeed / 3) % 29 - 14).toFloat()
                            // 英単語は横に長いので、傾けると上下の行に被りやすい。傾きを1/4に抑える（M293）
                            if (isLatinWord(ru) && ru.length >= 2) baseRot * 0.25f else baseRot
                        }.also { if (!followsPrev) prevUnitRot = it },
                        // M553: 小文字は前の文字と同じ高さ（下端揃え）、伸ばし棒・中点は前の文字の真ん中の高さに固定。
                        // 次が小文字の文字は下方向のずれを2dpまでに抑える
                        uYOffset = if (unitCensored) 0.dp else if (isMidMark && followsPrev) {
                            (prevUnitYOffsetDp - fitSize * 0.22f).dp
                        } else if (followsPrev) {
                            prevUnitYOffsetDp.dp
                        } else {
                            val rawY = ((uSeed / 5) % 17 - 8).toFloat()
                            val y = if (nextIsSmallKana) rawY.coerceAtMost(2f) else rawY
                            prevUnitYOffsetDp = y
                            y.dp
                        },
                        uXShiftDp = if (unitCensored) 0f else uXShiftTotal,
                        staggerIndex = effGi,
                        lineClock = lineClock,
                        exiting = exiting,
                        // 退場は行全体フェードのみ（M207）: ユニット側の退場エフェクトは進めない
                        exitProgressValue = 0f,
                        exitDelayMs = (uSeed % 5) * 35f + gi * 12f,
                        fontFamily = if (unitEnFlags.getOrElse(gi) { false }) enFontFamily else fontFamily,
                        accentColor = accentColor,
                        effectKind = effKind,
                        dimmed = chunkDim,
                        ghost = chunkGhost,
                        mosaic = unitMosaic,
                        pile = unitPile,
                        dripColor = unitDrip,
                        fallExit = fallLine,
                        windExit = false,
                        crumbleExit = if (fallLine) 0 else if (sandLine) 1 else if (windLine) 2 else 0,
                        chunkColor = unitChunkColor,
                        baseColor = baseColor,
                        arrowUnder = chunkArrow && ru == "行",
                        swayScale = (if (unitCensored) 0f else if (bigText) 2.8f else 1f) * when (chunkStrength) { 2 -> 1.2f; 0 -> 0.5f; else -> 1f },
                        entryDelayMs = unitDelayMs,
                        entryBaseMs = entryBaseMs,
                        partsEntry = partsEntry || randomParts,
                        wordParts = unitParts,
                        bounce = unitBounce || randomBounce,
                        bounceDir = bounceDirHere,
                        spinEntry = randomSpin,
                        spinSign = spinSignHere,
                        quake = unitQuake,
                        repeatIndex = repeatIdxHere,
                        repeatCount = repeatLenHere,
                        stretchKind = unitStretchKind,
                        stretchProgress = stretchValue,
                        pushXFactor = stretchPushArr.getOrElse(rIdx) { 0f },
                        censorStart = censorStartHere,
                        censorEnd = censorEndHere,
                        censorUnit = unitCensored,
                        censorBandSp = fitSize * 1.18f,
                        censorRunA = censorRunAArr.getOrElse(rIdx) { 0f },
                        censorRunB = censorRunBArr.getOrElse(rIdx) { 1f },
                        censorT = censorValue,
                        lineDurationMs = lineDurationMs,
                        rubyKana = false,
                        rubyBaseSizeSp = 0f,
                        pvRuby = pvRubySegs.firstOrNull { it.first + (it.second - it.first) / 2 == unitStart }?.third ?: "",
                        pvRubySpan = pvRubySegs.firstOrNull { it.first + (it.second - it.first) / 2 == unitStart }?.let { it.second - it.first } ?: 1,
                        parallaxState = camTransState,
                        parallaxDepth = effCharFactor - 1f
                    )
                }
            }
        }
            if (effKind == 2) {
                // 白い四角が文字の上を左から右へしゅっと塗り、そのまま右へしゅっと消える
                val bv = barValue
                if (bv > 0f && bv < 2f) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val frac = if (bv <= 1f) bv else 2f - bv
                        val xOff = if (bv <= 1f) 0f else (bv - 1f) * size.width
                        // 文字ギリギリのサイズの、角丸なしの白い四角（点滅しながら塗る）
                        val blink = if (sin(bv * 9.42f) > 0f) 1f else 0.30f
                        drawRect(
                            color = Color.White.copy(alpha = blink),
                            topLeft = Offset(xOff, 0f),
                            size = Size(frac * size.width, size.height)
                        )
                    }
                }
            }
        }
        }
        }
    }
}

/** PVの1描画単位（1文字または英単語）。入場はスタッガード、退場は共通の時計から位相計算する */
@Composable
fun PvLyricUnit(
    unitText: String,
    uSize: androidx.compose.ui.unit.TextUnit,
    uRot: Float,
    uYOffset: androidx.compose.ui.unit.Dp,
    uXShiftDp: Float = 0f,
    staggerIndex: Int,
    exiting: Boolean,
    exitProgressValue: Float,
    exitDelayMs: Float,
    fontFamily: FontFamily?,
    accentColor: Color,
    effectKind: Int = 0,
    dimmed: Boolean = false,
    bold: Boolean = true,
    swayScale: Float = 1f,
    ghost: Boolean = false,
    mosaic: Boolean = false,
    pile: Boolean = false,
    dripColor: Color? = null,
    fallExit: Boolean = false,
    windExit: Boolean = false,
    crumbleExit: Int = 0,
    chunkColor: Color? = null,
    baseColor: Color = Color.White,
    arrowUnder: Boolean = false,
    entryDelayMs: Long = -1L,
    entryBaseMs: Long = 0L,
    partsEntry: Boolean = false,
    wordParts: Boolean = false,
    bounce: Boolean = false,
    bounceDir: Int = 0,
    spinEntry: Boolean = false,
    spinSign: Float = 1f,
    quake: Boolean = false,
    repeatIndex: Int = -1,
    repeatCount: Int = 0,
    stretchKind: Int = 0,
    stretchProgress: Float = 0f,
    pushXFactor: Float = 0f,
    censorStart: Float = 0f,
    censorEnd: Float = 0f,
    censorRunA: Float = 0f,
    censorRunB: Float = 1f,
    censorT: Float = 0f,
    censorUnit: Boolean = false,
    censorBandSp: Float = 0f,
    lineDurationMs: Long = 0L,
    rubyKana: Boolean = false,
    rubyBaseSizeSp: Float = 0f,
    // M571: PVふりがな（漢字の上に小さく読みを出す）
    pvRuby: String = "",
    pvRubySpan: Int = 1,
    parallaxState: State<Offset>? = null,
    parallaxDepth: Float = 0f,
    lineClock: State<Long>
) {
    val pvEaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
    // 文字同期がある行では実時刻ディレイ、無い行（行同期）では表示開始から
    // 1文字50msずつずらして入場する（M540）
    val effDelayMs = if (entryDelayMs >= 0L) entryDelayMs else entryBaseMs + staggerIndex * 50L
    val uSeed = staggerIndex
    // M158b: ユニットごとの時計は廃止し、行共有クロック（lineClock）からの閉形式で各アニメーション値を計算する
    val uAnimVal by remember(lineClock, effDelayMs, exiting) {
        derivedStateOf {
            if (exiting) 0f else FastOutSlowInEasing.transform((lineClock.value - effDelayMs).coerceIn(0L, 380L).toFloat() / 380f)
        }
    }
    // 跳ねる単語の文字は、少し上からスプリングで落ちてきて、着地で小さく跳ね返る
    val bounceLift = remember(staggerIndex) { Animatable(1f) }
    if (!exiting && bounce) {
        LaunchedEffect(staggerIndex) {
            // M533: 行の途中から表示した場合は、過ぎた分の入場をカットする
            val remainDelay = effDelayMs - lineClock.value
            if (remainDelay <= 0L) {
                bounceLift.snapTo(0f)
            } else {
                delay(remainDelay)
                bounceLift.animateTo(0f, animationSpec = spring(dampingRatio = 0.32f, stiffness = 320f))
            }
        }
    }
    // 表示中ずっと、位置がごく小さくぐらぐら揺れる（角度は変えない）: 位相は行共有クロックから計算する。
    // 退場用インスタンスではクロックが表示時間で凍結しているため位相も止まる
    // （位相が0に戻ると液体ドリップなどが退場の瞬間にパッと縮んで「外れた」ように見えるため）
    val swayPeriodMs = 2400L + (uSeed % 5) * 380L
    fun swayPhase(): Float {
        val el = lineClock.value - effDelayMs
        return if (el > 0L) (el % swayPeriodMs).toFloat() / swayPeriodMs.toFloat() else 0f
    }
    val glowColor = accentColor
    val annotatedUnit = remember(unitText, uSize) {
        buildAnnotatedString {
            for (ch in unitText) {
                if (ch in "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ") {
                    withStyle(SpanStyle(fontSize = uSize * 0.6f)) { append(ch) }
                } else {
                    append(ch)
                }
            }
        }
    }
    // ユニットごとの下線: 入場に合わせて左から伸びて、左から消える（行共有クロックの閉形式）
    val ulAnimVal by remember(lineClock, effDelayMs, exiting) {
        derivedStateOf {
            if (exiting) 0f else {
                val t = lineClock.value - effDelayMs
                when {
                    t <= 0L -> 0f
                    t < 260L -> FastOutSlowInEasing.transform(t.toFloat() / 260f)
                    t < 520L -> 1f + pvEaseIn.transform((t - 260L).toFloat() / 260f)
                    else -> 2f
                }
            }
        }
    }
    // 粒子化して消える文字（消・砂・壊・砕=落下、風=右へ）は、描画済みの文字を画像として記録し、
    // その形のまま粒子に分解する。取れなかった場合は通常の退場に任せる
    val crumbleLayer = rememberGraphicsLayer()
    var crumblePoints by remember { mutableStateOf<FloatArray?>(null) }
    // 粒子が動き出すまでは文字本体を出し続ける（粒子側の開始待ちで一瞬消えるのを防ぐ）
    val crumbleFp = if (exiting && crumbleExit != 0) ((exitProgressValue * 720f - exitDelayMs) / 560f).coerceIn(0f, 1f) else 0f
    LaunchedEffect(exiting) {
        if (exiting && crumbleExit != 0 && crumblePoints == null) {
            // 退場用インスタンスのレイヤーは作られた直後だとまだ空で画像化に失敗することがある。取れるまで数フレーム粘る
            var attempt = 0
            while (crumblePoints == null && attempt < 14) {
            try {
                val bmp = crumbleLayer.toImageBitmap().asAndroidBitmap()
                val w = bmp.width
                val h = bmp.height
                if (w > 4 && h > 4) {
                    val px = IntArray(w * h)
                    bmp.getPixels(px, 0, w, 0, 0, w, h)
                    val step = maxOf(1, minOf(w, h) / 26)
                    val pts = mutableListOf<Float>()
                    var yy = step / 2
                    while (yy < h) {
                        var xx = step / 2
                        while (xx < w) {
                            val a = (px[yy * w + xx] ushr 24) and 0xFF
                            if (a > 110) {
                                pts.add(xx / w.toFloat())
                                pts.add(yy / h.toFloat())
                            }
                            xx += step
                        }
                        yy += step
                    }
                    val pairCount = pts.size / 2
                    val out = if (pairCount > 300) {
                        val stride = pairCount / 300 + 1
                        val o = mutableListOf<Float>()
                        var pi = 0
                        while (pi < pairCount) {
                            o.add(pts[pi * 2])
                            o.add(pts[pi * 2 + 1])
                            pi += stride
                        }
                        o.toFloatArray()
                    } else pts.toFloatArray()
                    if (out.isNotEmpty()) crumblePoints = out
                }
            } catch (e: Exception) {
                // 取れなければ次のフレームで取り直す（最後まで取れなければ通常の退場に任せる）
            }
            if (crumblePoints == null) delay(24)
            attempt++
            }
        }
    }
    // 色名の文字を、その色で左上から右下へ斜めに塗っていく
    // 退場中も色が消えないよう、exiting でも色ヒットは維持する
    val colorHit = (if (chunkColor != null) unitText to chunkColor else null) ?: COLOR_WORDS.firstOrNull { (word, _) ->
        if (word.all { it.code < 128 }) {
            // 英語の色名は単語単位で照合する（hundred の中の red などを拾わない）
            Regex("""(?i)(?<![A-Za-z])${Regex.escape(word)}(?![A-Za-z])""").containsMatchIn(unitText)
        } else {
            unitText.contains(word)
        }
    } ?: ASSOC_COLOR_WORDS.firstOrNull { (word, _) ->
        if (word.all { it.code < 128 }) {
            Regex("""(?i)(?<![A-Za-z])${Regex.escape(word)}(?![A-Za-z])""").containsMatchIn(unitText)
        } else {
            unitText.contains(word)
        }
    }
    // 退場用に別インスタンスで作られた場合は、塗りが完了した状態から始める（行共有クロックの閉形式）
    val wipeTVal by remember(lineClock, effDelayMs, exiting) {
        derivedStateOf {
            if (exiting) 1f else (lineClock.value - effDelayMs - 200L).coerceIn(0L, 650L).toFloat() / 650f
        }
    }
    // 規制表現の白塗り: 行全体で共有する進行度（censorT）を使い、連なった伏せ字を一気に覆う。
    // 自分の担当区間（censorRunA〜censorRunB）に進行度が差しかかった分だけ塗る
    val censorLocal = if (censorRunB > censorRunA) ((censorT - censorRunA) / (censorRunB - censorRunA)).coerceIn(0f, 1f) else censorT
    // 点滅(3)とグリッチ(4)用の進行度（行共有クロックの閉形式）
    val fxTVal by remember(lineClock, effDelayMs, exiting) {
        derivedStateOf {
            if (exiting) 0f else (lineClock.value - effDelayMs).coerceIn(0L, 800L).toFloat() / 800f
        }
    }
    // 同じ文字が3つ以上連続する場合、先頭ほど薄くする（横重ねエフェクト用）
    val repeatAlphaF = if (repeatCount >= 2 && repeatIndex >= 0) 0.42f + 0.58f * (repeatIndex.toFloat() / (repeatCount - 1).coerceAtLeast(1)) else 1f
    Box(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .offset(x = uXShiftDp.dp, y = uYOffset)
            .graphicsLayer {
                if (exiting && fallExit) {
                    // 「落」の行: 文字ごとにバラバラな速度・角度で重力落下する
                    val fp2 = ((exitProgressValue * 900f - exitDelayMs * 1.4f) / 640f).coerceIn(0f, 1f)
                    val spd = 0.7f + ((uSeed % 50) / 50f) * 0.7f
                    val pe = (fp2 * spd).coerceAtMost(1f)
                    val dirR = if (uSeed % 2 == 0) 1f else -1f
                    alpha = (if (pe < 0.6f) 1f else 1f - (pe - 0.6f) / 0.4f) * (if (ghost) 0.38f else 1f) * repeatAlphaF
                    rotationZ = uRot + dirR * pe * (22f + (uSeed % 38))
                    translationX = dirR * pe * pe * (14f + (uSeed % 26))
                    translationY = pe * pe * (560f + (uSeed % 30) * 9f)
                } else if (exiting && windExit) {
                    // 「風」の行: 風に吹かれて右へ飛んでいきながら薄れる
                    val wx = ((exitProgressValue * 720f - exitDelayMs) / 520f).coerceIn(0f, 1f)
                    val wd = wx * wx
                    val wDir = if (uSeed % 2 == 0) 1f else -1f
                    alpha = (if (wx < 0.55f) 1f else 1f - (wx - 0.55f) / 0.45f) * (if (ghost) 0.38f else 1f) * repeatAlphaF
                    rotationZ = uRot + wd * (55f + (uSeed % 50)) * wDir
                    translationX = wd * (360f + (uSeed % 40) * 7f)
                    translationY = wd * ((uSeed % 41) - 20) * 2.4f - wd * 26f
                    val ws = 1f - wd * 0.15f
                    scaleX = ws
                    scaleY = ws
                } else if (exiting && crumbleExit != 0) {
                    // 粒子化して消える文字は、崩れる表現は粒子側が担当するので本体は姿勢だけ保つ
                    alpha = (if (ghost) 0.38f else 1f) * repeatAlphaF
                    rotationZ = uRot
                } else if (exiting) {
                    val localX = ((exitProgressValue * 720f - exitDelayMs) / 320f).coerceIn(0f, 1f)
                    val a = 1f - pvEaseIn.transform(localX)
                    alpha = a * (if (ghost) 0.38f else 1f) * repeatAlphaF
                    val es = 0.5f + 0.5f * a
                    scaleX = es
                    scaleY = es
                    rotationZ = uRot * (2f - a)
                    translationY = (1f - a) * 30f
                } else {
                    val a = if ((partsEntry || wordParts)) 1f else uAnimVal
                    val blinkF = if (effectKind == 3 && fxTVal < 1f) {
                        if (sin(fxTVal * 21.99f + uSeed * 1.3f) > -0.2f) 1f else 0.12f
                    } else 1f
                    alpha = a * blinkF * (if (ghost) 0.38f else 1f) * repeatAlphaF
                    val ns = 0.6f + 0.4f * a
                    scaleX = ns
                    scaleY = ns
                    rotationZ = uRot * a
                    // 入場は単位ごとにバラバラの方向（8方向）から飛んでくる
                    val dir = PV_ENTRY_DIRS[Math.floorMod(uSeed * 131 + 7, 8)]
                    // 波に乗るような揺れ: サイン波でなめらかに、位相は文字ごとにずらす
                    val ph = swayPhase() * 6.2832f + (uSeed % 7) * 0.9f
                    // M545: ゆらめきを少しだけ大きく
                    val swx = sin(ph) * 4.6f * swayScale * TUNE_SWAY_AMP
                    val swy = sin(ph + 1.3f) * 3.5f * swayScale * TUNE_SWAY_AMP
                    if (swayScale > 1f) rotationZ += sin(ph + 0.7f) * 2.4f * (swayScale - 1f)
                    translationX = dir.first * 52f * (1f - a) + swx * a + if (effectKind == 4 && fxTVal < 1f) sin(fxTVal * 55f + uSeed * 2.7f) * 5f * (1f - fxTVal) else 0f
                    translationY = dir.second * 52f * (1f - a) + swy * a + if (effectKind == 7) sin(a * 6.2832f + uSeed * 0.8f) * 15f * (1f - a) else 0f
                    if (bounce) {
                        // M543: バネは4方向ランダム（上/下/左/右から飛び込んで跳ね返る）
                        val bl = bounceLift.value * uSize.value * 1.15f
                        when (bounceDir) {
                            1 -> translationY += bl
                            2 -> translationX -= bl
                            3 -> translationX += bl
                            else -> translationY -= bl
                        }
                    }
                    if (spinEntry) {
                        // M543/M544: イーズアウトで約45度回転しながら入り、少し行き過ぎて戻る
                        // （easeOutBack。回転とスケールの両方にオーバーシュートがかかる）
                        val st = ((lineClock.value - effDelayMs).toFloat() / 450f).coerceIn(0f, 1f)
                        val c1 = 1.70158f
                        val c3 = c1 + 1f
                        val u = st - 1f
                        val se = 1f + c3 * u * u * u + c1 * u * u
                        rotationZ += spinSign * 45f * (1f - se)
                        val ss = 0.6f + 0.4f * se
                        scaleX = ss
                        scaleY = ss
                    }
                    if (quake) {
                        val qp = (lineClock.value % 300L).toFloat() / 300f * 6.2832f
                        translationX += sin(qp * 3f + uSeed * 2.2f) * 1.7f
                        translationY += cos(qp * 4f + uSeed * 1.7f) * 1.4f
                    }
                    if (rubyKana) {
                        // ルビは散らさない: 入場の飛来と揺れを消して、定位置にすっと出す
                        translationX = 0f
                        translationY = 0f
                    }
                }
                // 句読点の扱い: ！？は大きく傾け、。、・…は小さくする
                when (unitText) {
                    "！", "？", "!", "?" -> { scaleX *= 1.45f; scaleY *= 1.45f; rotationZ += -12f }
                    "。", "、", "・", "…", "‥" -> { scaleX *= 0.66f; scaleY *= 0.66f }
                }
                // 「深」は上を支点に縦へ下に伸び、「長」は横に伸びる。伸びた分、隣の文字を押す
                if (stretchKind == 1) {
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    scaleY *= 1f + 0.55f * stretchProgress
                }
                if (stretchKind == 2) {
                    scaleX *= 1f + 0.7f * stretchProgress
                }
                if (pushXFactor != 0f && !rubyKana) {
                    translationX += pushXFactor * stretchProgress * uSize.value * 1.05f
                }
                // ルビのかなは漢字の真上に確実に置く。持ち上げ量は密度込みで計算する
                // （sp の数値をそのまま px として使うと、持ち上げが足りず漢字に被ってしまう）
                if (rubyKana) {
                    val baseSp = if (rubyBaseSizeSp > 0f) rubyBaseSizeSp else uSize.value / 0.52f
                    translationY -= (0.40f * (baseSp + uSize.value) + 2f) * density
                }
                // 疑似視差: カメラの平行移動に対し、文字の大きさ（奥行き）ぶんだけズレを足す。
                // 大きい文字（手前）ほど大きく、小さい文字（奥）ほど小さくズレる。
                // 落下・風・粒子化の退場中は専用の動きが付いているので足さない
                val pState = parallaxState
                if (pState != null && !(exiting && (fallExit || windExit || crumbleExit != 0))) {
                    val po = pState.value
                    translationX += po.x * parallaxDepth * 0.55f
                    translationY += po.y * parallaxDepth * 0.55f
                }
                // 伏せ字のユニットは姿勢を揃える: 回転・移動・視差を無効化して、きれいに横並びにする
                // （落下・風・粒子化の退場中は専用の動きを優先する）
                if (censorUnit && !(exiting && (fallExit || windExit || crumbleExit != 0))) {
                    rotationZ = 0f
                    translationX = 0f
                    translationY = 0f
                }
            }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            if (pvRuby.isNotEmpty()) {
                Text(
                    text = pvRuby,
                    // M572: 本文の文字と同じタイミングで出す
                    color = baseColor.copy(alpha = (if (dimmed) 0.28f else 0.55f) * if (exiting) 1f else uAnimVal),
                    fontSize = (uSize.value * 0.20f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    style = LocalTextStyle.current.copy(
                        fontFamily = fontFamily,
                        shadow = Shadow(color = accentColor.copy(alpha = (0.50f * if (exiting) 1f else uAnimVal * 20f).toInt() / 20f), blurRadius = uSize.value * 0.10f)
                    ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        // M581: ルビはレイアウト上ゼロサイズにして、文字間隔に一切影響させない
                        .layout { measurable, _ ->
                            val placeable = measurable.measure(androidx.compose.ui.unit.Constraints())
                            layout(0, 0) { placeable.placeRelative(-placeable.width / 2, -placeable.height) }
                        }
                        .offset(x = (((pvRubySpan - 1) / 2f - pvRubySpan / 2) * uSize.value * 0.85f).dp, y = (uSize.value * 0.12f).dp)
                )
            }
        Box(
            // 軽量化: 文字の形の画像化（GraphicsLayer への記録）は、粒子化する退場ユニットだけに絞る。
            // それ以外のユニットは内容を直接描く（見た目は同じで、オフスクリーン記録の分だけ軽くなる）
            modifier = if (exiting && crumbleExit != 0) {
                Modifier.drawWithContent {
                    crumbleLayer.record { this@drawWithContent.drawContent() }
                    if (crumblePoints == null || crumbleFp <= 0f) drawLayer(crumbleLayer)
                }
            } else Modifier
        ) {
            if (!exiting && effectKind == 4 && fxTVal < 1f) {
                // 色ゴーストは入場（uAnim）と同時にだけ出す。入場前から薄く見えてしまわないように、濃さを入場の進み具合に連動させる
                val flick = ((0.35f + 0.3f * sin(fxTVal * 47f + uSeed * 3.1f)) * uAnimVal).coerceIn(0f, 0.65f)
                Text(
                    text = annotatedUnit,
                    color = accentColor.copy(alpha = flick),
                    fontSize = uSize,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Visible,
                    style = LocalTextStyle.current.copy(fontFamily = fontFamily, lineHeight = uSize * 1.02f),
                    modifier = Modifier.offset(x = 3.5.dp)
                )
                Text(
                    text = annotatedUnit,
                    color = accentColor.copy(alpha = flick * 0.55f),
                    fontSize = uSize,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Visible,
                    style = LocalTextStyle.current.copy(fontFamily = fontFamily, lineHeight = uSize * 1.02f),
                    modifier = Modifier.offset(x = (-3.5).dp)
                )
            }
            if (pile) {
                // 積もる・重なる系の文字: 同じ文字を上に何枚も重ねて、積み重なりを表現する（上ほど薄く）
                for (layer in 2 downTo 1) {
                    Text(
                        text = annotatedUnit,
                        color = baseColor.copy(alpha = (if (dimmed) 0.40f else 0.92f) * (if (layer == 1) 0.38f else 0.20f) * (if (exiting) 1f else uAnimVal)), // M636: 重ねは文字入場に合わせて出す
                        fontSize = uSize,
                        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Visible,
                        style = LocalTextStyle.current.copy(fontFamily = fontFamily, lineHeight = uSize * 1.02f),
                        modifier = Modifier.offset(x = (if (layer % 2 == 0) 1.5f else -1.5f).dp, y = (-(uSize.value * 0.20f * layer)).dp)
                    )
                }
            }
            if (partsEntry || wordParts) {
                // パーツ分解: 文字を縦3スライスに分ける。
                // 単語由来（バラバラ等）は合体させず分解したまま揺らし、設定由来は入場時だけ分解して合体させる
                // M553: 退場中も割れたまま出す（uAnimValは退場で0になるので1に固定）
                val pa = if (exiting) 1f else uAnimVal
                Box {
                    for (slice in 0 until 3) {
                        val sDir = PV_ENTRY_DIRS[Math.floorMod(uSeed * 131 + 7 + slice * 3, 8)]
                        // 単語由来は原型をとどめる程度の小さなズレで揺らし、設定由来（入場）は大きく散らして合体させる
                        val dist = if (wordParts) (9f + slice * 4.5f) * (1f - pa * 0.3f) else (44f + slice * 16f) * (1f - pa)
                        val sliceSwayX = if (wordParts) sin(swayPhase() * 6.2832f + slice * 2.1f + uSeed) * 1.7f else 0f
                        val sliceSwayY = if (wordParts) cos(swayPhase() * 6.2832f + slice * 1.7f + uSeed) * 1.3f else 0f
                        Text(
                            text = annotatedUnit,
                            color = baseColor.copy(alpha = if (dimmed) 0.40f else 0.92f),
                            fontSize = uSize,
                            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Visible,
                            style = LocalTextStyle.current.copy(
                                fontFamily = fontFamily,
                                lineHeight = uSize * 1.02f,
                                shadow = Shadow(color = glowColor.copy(alpha = if (dimmed) 0.35f else 0.9f), blurRadius = 13f)
                            ),
                            modifier = Modifier
                                .graphicsLayer {
                                    translationX = sDir.first * dist + sliceSwayX
                                    translationY = sDir.second * dist + sliceSwayY
                                    alpha = pa
                                }
                                .drawWithContent {
                                    val l = size.width * slice / 3f
                                    val r = size.width * (slice + 1) / 3f
                                    clipRect(left = l, top = 0f, right = r, bottom = size.height) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                        )
                    }
                }
            } else {
            Text(
                text = annotatedUnit,
            color = baseColor.copy(alpha = if (dimmed) 0.40f else 0.92f),
            fontSize = uSize,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Visible,
            style = LocalTextStyle.current.copy(
                fontFamily = fontFamily,
                lineHeight = uSize * 1.02f,
                    shadow = Shadow(color = glowColor.copy(alpha = if (dimmed) 0.35f else 0.9f), blurRadius = 13f)
                )
            )
            }

            if (dripColor != null) {
                // 液体エフェクト: 文字の下端から液が垂れ、周期的に伸びて滴が落ちる（位相は既存の揺れ時計を流用）
                // M591: 文字が出る前から垂れ線だけ見えないよう、入場の進みに合わせて出す
                val dc = dripColor
                Canvas(modifier = Modifier.matchParentSize().graphicsLayer { alpha = if (exiting) 1f else uAnimVal }) {
                    val t = swayPhase()
                    for (k in 0 until 3) {
                        val fx = (0.22f + 0.28f * k + ((uSeed * (k + 3)) % 10) * 0.012f).coerceIn(0.08f, 0.92f)
                        val x = size.width * fx
                        val cyc = (t + (uSeed % 7) * 0.13f + k * 0.37f) % 1f
                        val grow = if (cyc < 0.7f) cyc / 0.7f else 1f
                        val len = (3f + 13f * grow * grow).dp.toPx()
                        val wdt = 2.6.dp.toPx()
                        val top = size.height * 0.86f
                        drawRoundRect(
                            color = dc.copy(alpha = 0.75f),
                            topLeft = Offset(x - wdt / 2f, top),
                            size = Size(wdt, len),
                            cornerRadius = CornerRadius(wdt / 2f, wdt / 2f)
                        )
                        if (cyc < 0.7f) {
                            drawCircle(color = dc.copy(alpha = 0.85f), radius = 2.3.dp.toPx(), center = Offset(x, top + len + 1.dp.toPx()))
                        } else {
                            val fall = (cyc - 0.7f) / 0.3f
                            drawCircle(
                                color = dc.copy(alpha = 0.85f * (1f - fall)),
                                radius = 2.3.dp.toPx(),
                                center = Offset(x, top + len + 1.dp.toPx() + fall * fall * 26.dp.toPx())
                            )
                        }
                    }
                }
            }
            if (ghost) {
                // 「透明」は中身を透けさせ、点線の輪郭だけで描く
                Canvas(modifier = Modifier.matchParentSize().graphicsLayer { alpha = if (exiting) 1f else uAnimVal }) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.6f),
                        topLeft = Offset(1f, 1f),
                        size = Size(size.width - 2f, size.height - 2f),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f))
                    )
                }
            }
            if (mosaic && !exiting) {
                // 「隠」の文字は入場時もモザイクから現れる（入場が進むにつれてセルが解けていく）
                Canvas(modifier = Modifier.matchParentSize()) {
                    val fp = 1f - uAnimVal
                    if (fp > 0f) {
                        val cell = 6.dp.toPx()
                        val cols = (size.width / cell).toInt() + 1
                        val rowsN = (size.height / cell).toInt() + 1
                        for (gx in 0 until cols) for (gy in 0 until rowsN) {
                            val h = (((gx * 73856093) xor (gy * 19349663) xor (uSeed * 83492791)) and 0x7fffffff) % 100
                            if (h < fp * 135f) {
                                val c = when (h % 4) { 0 -> Color(0xFF9E9E9E); 1 -> accentColor; 2 -> Color(0xFF616161); else -> Color(0xFFBDBDBD) }
                                drawRect(color = c.copy(alpha = 0.9f), topLeft = Offset(gx * cell, gy * cell), size = Size(cell, cell))
                            }
                        }
                    }
                }
            }
            if (mosaic && exiting) {
                // 「隠」の文字だけをモザイク化する（退場に合わせてセルが増えていく）
                Canvas(modifier = Modifier.matchParentSize()) {
                    val fp = ((exitProgressValue * 720f - exitDelayMs) / 320f).coerceIn(0f, 1f)
                    if (fp > 0f) {
                        val cell = 6.dp.toPx()
                        val cols = (size.width / cell).toInt() + 1
                        val rowsN = (size.height / cell).toInt() + 1
                        for (gx in 0 until cols) for (gy in 0 until rowsN) {
                            val h = (((gx * 73856093) xor (gy * 19349663) xor (uSeed * 83492791)) and 0x7fffffff) % 100
                            if (h < fp * 135f) {
                                val c = when (h % 4) { 0 -> Color(0xFF9E9E9E); 1 -> accentColor; 2 -> Color(0xFF616161); else -> Color(0xFFBDBDBD) }
                                drawRect(color = c.copy(alpha = 0.9f), topLeft = Offset(gx * cell, gy * cell), size = Size(cell, cell))
                            }
                        }
                    }
                }
            }
            if (censorEnd > censorStart && censorLocal > 0f) {
                // 伏せ字の部分だけを白い帯で左から右へ塗りつぶす（英単語の途中にある ** 等にも対応するため、ユニット内の割合で範囲を指定）
                // 帯の高さは行全体で統一し中央にそろえることで、隣のユニットとつながって一続きのブロックに見える
                Canvas(modifier = Modifier.matchParentSize()) {
                    val x0 = size.width * censorStart
                    val bandH = if (censorBandSp > 0f) (censorBandSp.sp.toPx()).coerceAtMost(size.height) else size.height * 0.86f
                    val bandTop = if (censorBandSp > 0f) (size.height - bandH) / 2f else size.height * 0.07f
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(x0, bandTop),
                        size = Size(size.width * (censorEnd - censorStart) * censorLocal, bandH)
                    )
                }
            }
            if (arrowUnder) {
                // 「行く」の下に、右へ伸びる矢印
                Canvas(modifier = Modifier.matchParentSize()) {
                    val grow = ulAnimVal.coerceIn(0f, 1f)
                    if (grow > 0f) {
                        val y = size.height * 0.97f
                        val x0 = size.width * 0.02f
                        val xEnd = size.width * (0.1f + 1.3f * grow)
                        val colA = accentColor.copy(alpha = 0.75f * grow)
                        drawLine(colA, Offset(x0, y), Offset(xEnd, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(colA, Offset(xEnd, y), Offset(xEnd - 7.dp.toPx(), y - 4.5.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(colA, Offset(xEnd, y), Offset(xEnd - 7.dp.toPx(), y + 4.5.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
            if (colorHit != null) {
                val cWord = colorHit.first
                // 原色そのままではなく、アクセントカラーに色相を寄せて白で薄めた淡い色にする
                val base = colorHit.second
                val cColor = Color(
                    red = (base.red * 0.55f + accentColor.red * 0.45f) * 0.55f + 0.45f,
                    green = (base.green * 0.55f + accentColor.green * 0.45f) * 0.55f + 0.45f,
                    blue = (base.blue * 0.55f + accentColor.blue * 0.45f) * 0.55f + 0.45f
                )
                val cStart = unitText.indexOf(cWord, ignoreCase = true)
                val wp = wipeTVal.coerceIn(0f, 1f)
                val wipeBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0f to cColor,
                        wp to cColor,
                        (wp + 0.03f).coerceIn(0f, 1f) to Color.Transparent,
                        1f to Color.Transparent
                    ),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
                val overlayText = buildAnnotatedString {
                    unitText.forEachIndexed { ci, ch ->
                        val inWord = ci >= cStart && ci < cStart + cWord.length
                        val span = if (inWord) SpanStyle(brush = wipeBrush) else SpanStyle(color = Color.Transparent)
                        if (ch in "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ") {
                            withStyle(SpanStyle(fontSize = uSize * 0.6f)) {
                                withStyle(span) { append(ch) }
                            }
                        } else {
                            withStyle(span) { append(ch) }
                        }
                    }
                }
                Text(
                    text = overlayText,
                    fontSize = uSize,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Visible,
                    style = LocalTextStyle.current.copy(
                        fontFamily = fontFamily,
                        lineHeight = uSize * 1.02f
                    )
                )
            }
            if (!exiting && SPARKLE_WORDS.any { unitText.contains(it) }) {
                // 「光」「輝」はコーティングが反射するみたいにキラキラさせる
                Canvas(modifier = Modifier.matchParentSize().graphicsLayer { alpha = uAnimVal }) {
                    val phBase = swayPhase() * 6.2832f
                    val sparkleCol = Color(0xFFFFF2B0)
                    val positions = listOf(0.10f to 0.02f, 0.90f to 0.22f, 0.58f to -0.06f)
                    positions.forEachIndexed { i, (fx, fy) ->
                        val tw = 0.5f + 0.5f * sin(phBase * 2f + i * 2.1f + uSeed)
                        val r = size.height * (0.15f + 0.14f * tw)
                        drawSparkle(size.width * fx, size.height * fy, r, sparkleCol, 0.30f + 0.65f * tw)
                    }
                }
            }
        }
        if (exiting && crumbleExit != 0 && crumblePoints != null) {
            // 文字の形のまま粉々になる粒子（1=その場で崩れて自然落下、2=右へ飛んでいく）
            val pts = crumblePoints!!
            Canvas(modifier = Modifier.matchParentSize()) {
                val fp2 = ((exitProgressValue * 720f - exitDelayMs) / 560f).coerceIn(0f, 1f)
                if (fp2 > 0f) {
                    val n = pts.size / 2
                    for (pi2 in 0 until n) {
                        val h1 = ((pi2 * 2654435761L) xor (staggerIndex * 131L)) and 0x7fffffffL
                        val ox = pts[pi2 * 2] * size.width
                        val oy = pts[pi2 * 2 + 1] * size.height
                        val dx: Float
                        val dy: Float
                        if (crumbleExit == 2) {
                            dx = fp2 * fp2 * (2.0f + (h1 % 50) / 28f) * size.width
                            dy = -sin(fp2 * 3.14159f) * (6f + (h1 % 30) / 3f) + fp2 * fp2 * 22f
                        } else {
                            dx = sin(fp2 * 5f + (h1 % 628) / 100f) * 3.5f * fp2
                            dy = fp2 * fp2 * (0.5f + (h1 % 45) / 100f) * size.height * 2.0f
                        }
                        val a = (1f - fp2) * (0.45f + (h1 % 55) / 100f)
                        val c = when ((h1 % 5).toInt()) { 0 -> accentColor; 1 -> Color(0xFFE8D8A8); else -> Color.White }
                        drawCircle(color = c.copy(alpha = a.coerceIn(0f, 1f)), radius = (1.1f + (h1 % 20) / 10f).dp.toPx() * 0.55f, center = Offset(ox + dx, oy + dy))
                    }
                }
            }
        }
        }
        val enCaption = if (!exiting && unitText.length > 1 && unitText.all { it in 'ァ'..'ヶ' || it == 'ー' || it == '・' }) KATAKANA_EN[unitText] else null
        if (!exiting && effectKind == 0 && !rubyKana) {
            Spacer(modifier = Modifier.height(3.dp))
            val ulv = ulAnimVal
            Canvas(modifier = Modifier.fillMaxWidth().height(3.5.dp)) {
                val startFrac = if (ulv <= 1f) 0f else ulv - 1f
                val endFrac = if (ulv <= 1f) ulv else 1f
                if (endFrac > startFrac) {
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.6f),
                        topLeft = Offset(size.width * startFrac, 0f),
                        size = Size(size.width * (endFrac - startFrac), size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
        }
        if (enCaption != null) {
            Text(
                text = enCaption,
                color = accentColor.copy(alpha = 0.85f),
                fontSize = (uSize.value * 0.30f).sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                letterSpacing = (uSize.value * 0.12f).sp,
                maxLines = 1,
                style = LocalTextStyle.current.copy(fontFamily = fontFamily),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        }
    }
}

/** 塊を描画単位に分ける。カタカナの連続とラテン文字の連続はひとまとめ、それ以外は1文字ずつ。
 *  三点リーダー（・・・／…）はバラバラにならないよう、連続をひとまとめにする（M299） */
fun renderUnitsOf(chunk: String): List<String> {
    val out = mutableListOf<String>()
    val sb = StringBuilder()
    fun flush() {
        if (sb.isNotEmpty()) {
            out.add(sb.toString())
            sb.clear()
        }
    }
    for (ch in chunk) {
        if (ch.code < 0x300 || ch == '・' || ch == '…' || ch == '‥') {
            sb.append(ch)
        } else {
            flush()
            out.add(ch.toString())
        }
    }
    flush()
    return out
}

/** 歌詞を行の表示ユニットに割る。ラテン文字の連続は単語としてまとめ、日本語は文節っぽい塊に切る */
fun splitLyricUnits(text: String, protectTitle: String = ""): List<String> {
    val title = protectTitle.trim()
    if (title.length < 2) return splitLyricUnitsRaw(text)
    val out = mutableListOf<String>()
    var idx = 0
    while (true) {
        val hit = text.indexOf(title, idx)
        if (hit < 0) break
        if (hit > idx) out.addAll(splitLyricUnitsRaw(text.substring(idx, hit)))
        out.add(title)
        idx = hit + title.length
    }
    if (idx < text.length) out.addAll(splitLyricUnitsRaw(text.substring(idx)))
    return out
}

fun splitLyricUnitsRaw(text: String): List<String> {
    val units = mutableListOf<String>()
    val latin = StringBuilder()
    val jp = StringBuilder()
    fun flushLatin() {
        if (latin.isNotEmpty()) {
            units.add(latin.toString())
            latin.clear()
        }
    }
    fun flushJp() {
        if (jp.isNotEmpty()) {
            units.addAll(chunkJapanese(jp.toString()))
            jp.clear()
        }
    }
    for (ch in text) {
        when {
            ch == ' ' || ch == '　' -> {
                flushLatin(); flushJp()
            }
            ch.code < 0x300 && (ch.isLetterOrDigit() || ch == '\'' || ch == '’' || ch == '-') -> {
                flushJp(); latin.append(ch)
            }
            else -> {
                flushLatin(); jp.append(ch)
            }
        }
    }
    flushLatin(); flushJp()
    return units
}

/**
 * 日本語の文字列を文節っぽい塊に切る軽量ヒューリスティクス。
 * 内容語（漢字・カタカナ・ひらがな語）に後ろのひらがな（送り仮名・助詞・活用語尾）をくっつけ、
 * ひらがな部分が助詞で始まって後ろに内容が続く場合は、助詞の後ろで次の塊に分ける。
 */
fun chunkJapanese(span: String): List<String> {
    // M558: 形態素解析（Kuromoji）の文節分割を優先し、失敗したら従来のヒューリスティクスへ
    YomiEstimator.bunsetsuSegments(span)?.let { return it }
    fun typeOf(ch: Char): Int = when (ch) {
        in '一'..'鿿', '々', '〆', 'ヶ' -> 1 // 漢字
        in 'ぁ'..'ゟ' -> 2 // ひらがな
        in '゠'..'ヿ' -> 3 // カタカナ（ー含む）
        else -> 0
    }
    // 同種の連続に分ける
    val runs = mutableListOf<String>()
    val sb = StringBuilder()
    var prevType = -1
    for (ch in span) {
        val t = typeOf(ch)
        if (t != prevType && sb.isNotEmpty()) {
            runs.add(sb.toString())
            sb.clear()
        }
        sb.append(ch)
        prevType = t
    }
    if (sb.isNotEmpty()) runs.add(sb.toString())

    val particles = "はがをにへとやのもでからまでよりばねよわ"
    // て形＋補助動詞の境界（取り消して／しまった、聞いて／いた 等）を探す。
    // ひらがな部分の中で「て／で」の後ろに補助動詞が続く位置を返す（無ければ -1）
    val auxList = listOf(
        "しまった", "しまう", "しまい", "しちゃ", "ちゃった", "ちゃう",
        "いる", "いた", "いない", "いく", "いった", "くる", "きた",
        "くれる", "くれた", "もらう", "もらった", "あげる", "ある", "あった",
        "おく", "おいた", "みる", "みた", "みたい", "ほしい", "ください"
    )
    fun auxSplitAt(run: String): Int {
        for (i in 1 until run.length - 1) {
            if (run[i] == 'て' || run[i] == 'で') {
                val tail = run.substring(i + 1)
                if (auxList.any { tail.startsWith(it) }) return i + 1
            }
        }
        return -1
    }
    val chunks = mutableListOf<String>()
    val cur = StringBuilder()
    fun closeChunk() {
        if (cur.isNotEmpty()) {
            chunks.add(cur.toString())
            cur.clear()
        }
    }
    for (run in runs) {
        // ーや小さいカナで始まる部分は、前の塊にくっつける（分割したときに ーが行頭に来ないように）
        var rest = run
        if (cur.isNotEmpty()) {
            var cut = 0
            while (cut < rest.length && (rest[cut] == 'ー' || rest[cut] in "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ")) cut++
            if (cut > 0) {
                cur.append(rest.substring(0, cut))
                rest = rest.substring(cut)
                if (rest.isEmpty()) continue
            }
        }
        val t = typeOf(rest[0])
        when {
            t == 2 && cur.isNotEmpty() -> {
                val auxAt = auxSplitAt(rest)
                if (auxAt > 0) {
                    // て形までを今の塊に付けて閉じ、補助動詞からは新しい塊にする
                    cur.append(rest.substring(0, auxAt))
                    closeChunk()
                    cur.append(rest.substring(auxAt))
                } else {
                    // ひらがな部分: 先頭の助詞（最大2文字）の後ろに2文字以上残るなら、助詞までを今の塊に付けて次へ
                    var pLen = 0
                    while (pLen < rest.length && pLen < 2 && rest[pLen] in particles) pLen++
                    if (pLen >= 1 && rest.length - pLen >= 2) {
                        cur.append(rest.substring(0, pLen))
                        closeChunk()
                        cur.append(rest.substring(pLen))
                    } else {
                        cur.append(rest)
                    }
                }
            }
            t == 2 -> {
                // 行頭のひらがな: 補助動詞の境界があれば、そこまでは1つの塊にする
                val auxAt = auxSplitAt(rest)
                if (auxAt > 0) {
                    chunks.add(rest.substring(0, auxAt))
                    cur.append(rest.substring(auxAt))
                } else {
                    cur.append(rest)
                }
            }
            t == 0 -> cur.append(rest) // 句読点などは前の塊に付ける
            else -> {
                if (t == 3 && rest.length >= 12) {
                    // 1行に収まらないほど長いカタカナ語だけ「前の文字＋ー・小さいカナ」を1セットとして塊に分ける
                    // （「ハッピーヘヴンリーバースデー」のような語を行で割れるようにし、ーが行頭に来ないようにするため）
                    closeChunk()
                    val unit = StringBuilder()
                    fun flushUnit() {
                        if (unit.isNotEmpty()) {
                            chunks.add(unit.toString())
                            unit.clear()
                        }
                    }
                    for (ch in rest) {
                        if (ch == 'ー' || ch in "ァィゥェォッャュョヮ") {
                            unit.append(ch)
                        } else {
                            flushUnit()
                            unit.append(ch)
                        }
                    }
                    flushUnit()
                } else if (t == 3 && rest.length >= 6) {
                    // 通常のカタカナ語はまるごと1塊にして、行の途中で単語が割れないようにする
                    closeChunk()
                    chunks.add(rest)
                } else {
                    // 漢字・カタカナは新しい塊の始まり
                    closeChunk()
                    cur.append(rest)
                }
            }
        }
    }
    closeChunk()
    return chunks
}

@Composable
fun LyricsModePreviewCard(
    mode: String,
    label: String,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0B101D))
                .border(
                    if (selected) 2.dp else 1.dp,
                    if (selected) accentColor else Color.White.copy(alpha = 0.25f),
                    RoundedCornerShape(10.dp)
                )
        ) {
            when (mode) {
                "line" -> {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Box(Modifier.width(26.dp).height(4.dp).background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(2.dp)))
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.width(18.dp).height(3.dp).background(Color.White.copy(alpha = 0.5f), RoundedCornerShape(2.dp)))
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.width(34.dp).height(3.dp).background(accentColor.copy(alpha = 0.9f), RoundedCornerShape(2.dp)))
                    }
                }
                "video" -> {
                    Text(
                        "歌", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center).graphicsLayer { rotationZ = -10f }
                    )
                    Text(
                        "詞", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).graphicsLayer { rotationZ = 12f }
                    )
                    Text(
                        "♪", color = accentColor, fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                    )
                }
                else -> {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Box(Modifier.width(28.dp).height(3.dp).background(Color.White.copy(alpha = 0.4f), RoundedCornerShape(2.dp)))
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.width(38.dp).height(5.dp).background(Color.White, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.width(28.dp).height(3.dp).background(Color.White.copy(alpha = 0.4f), RoundedCornerShape(2.dp)))
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 6.dp, bottom = 6.dp)
                            .size(20.dp)
                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 6.dp)
                            .size(20.dp)
                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = if (selected) accentColor else Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
        Text(if (selected) "●" else "○", color = if (selected) accentColor else Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
    }
}

/** タグ（曲名・アーティスト名）を指定して歌詞候補を検索し、選んで適用するダイアログ */
@Composable
fun LyricTagSearchDialog(
    accentColor: Color = Color(0xFFE53935),
    currentTitle: String,
    currentArtist: String,
    currentAlbum: String,
    currentLines: List<LyricLine>,
    onApply: (List<LyricLine>, String) -> Unit,
    onDismiss: () -> Unit,
    onCleared: () -> Unit = {},
    onReload: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember {
        mutableStateOf(currentTitle.replace(Regex("""^\s*\d{1,3}\s*[.．、:：_\-]\s*"""), ""))
    }
    var artist by remember { mutableStateOf(currentArtist) }
    var searching by remember { mutableStateOf(false) }
    var candidates by remember { mutableStateOf<List<LyricsManager.LyricCandidate>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var applyingIndex by remember { mutableIntStateOf(-1) }
    var message by remember { mutableStateOf<String?>(null) }
    // この曲に付いている歌詞の指定（手動で適用した歌詞／歌詞なし）の状態。解除ボタンの表示に使う
    var hasOverride by remember { mutableStateOf(LyricsManager.hasLyricsOverride(context, currentTitle, currentArtist, currentAlbum)) }
    var instApplied by remember { mutableStateOf(LyricsManager.isInstrumentalOverride(context, currentTitle, currentArtist, currentAlbum)) }
        BlurDialog(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            LucideIcon(LucideTag, size = 18.dp, color = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("タグを指定して検索", color = Color.White, modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier.size(32.dp).pressScale().clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(LucideX, size = 20.dp, color = Color.White)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("曲名") },
                    leadingIcon = { LucideIcon(LucideMusic, size = 18.dp, color = Color.White.copy(alpha = 0.7f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.Gray,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.LightGray,
                        cursorColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("アーティスト名") },
                    leadingIcon = { LucideIcon(LucideUser, size = 18.dp, color = Color.White.copy(alpha = 0.7f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.Gray,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.LightGray,
                        cursorColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    enabled = !searching && title.isNotBlank(),
                    onClick = {
                        searching = true
                        message = null
                        scope.launch {
                            candidates = LyricsManager.searchCandidates(title.trim(), artist.trim(), context)
                            searching = false
                            searched = true
                        }
                    },
                    // M550: 検索中も無効色で薄くならず、白文字＋ぐるぐるで表示する
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor, contentColor = Color.White,
                        disabledContainerColor = accentColor, disabledContentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (searching) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        LucideIcon(LucideSearch, size = 16.dp, color = Color.White)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (searching) "検索中…" else "検索", color = Color.White, fontFamily = LocalLauncherFontFamily.current)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onReload(); onDismiss() },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LucideIcon(LucideRefreshCcw, size = 16.dp, color = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("歌詞を再読み込み", fontFamily = LocalLauncherFontFamily.current)
                }
                if (hasOverride) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            // 設定された歌詞を外すだけ（指定を解除して未設定に戻す。
                            // 自動取得に戻っても、M412で別アーティストの歌詞は自動では付かなくなった）
                            LyricsManager.clearLyricsOverride(context, currentTitle, currentArtist, currentAlbum)
                            hasOverride = false
                            instApplied = false
                            onCleared()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LucideIcon(LucideX, size = 16.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("設定された歌詞を外す", fontFamily = LocalLauncherFontFamily.current)
                    }
                }
                if (!instApplied) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            // インスト曲として設定する（この曲は歌詞不要。以後は自動取得も走らない）
                            LyricsManager.removeLyricsToNone(context, currentTitle, currentArtist, currentAlbum)
                            hasOverride = true
                            instApplied = true
                            onCleared()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LucideIcon(LucideMusic, size = 16.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("インスト曲として設定（歌詞不要）", fontFamily = LocalLauncherFontFamily.current)
                    }
                }
                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                if (searched && !searching && candidates.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("候補が見つかりませんでした", color = Color.White)
                }
                if (candidates.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(candidates.size) { idx ->
                            val cand = candidates[idx]
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = applyingIndex < 0) {
                                        if (cand.instrumental) {
                                            // インスト候補を選んだら「この曲は歌詞なし」という指定として適用する
                                            LyricsManager.saveInstrumentalOverride(context, currentTitle, currentArtist, currentAlbum)
                                            onApply(emptyList(), "インスト（歌詞なし）")
                                            onDismiss()
                                        } else {
                                            applyingIndex = idx
                                            scope.launch {
                                                val lrc = LyricsManager.fetchCandidateLrc(cand, context)
                                                applyingIndex = -1
                                                if (lrc != null) {
                                                    LyricsManager.saveLyricsOverride(
                                                        context, currentTitle, currentArtist, currentAlbum, lrc
                                                    )
                                                    // Kugou候補は文字同期（KRC）も試し、取れたら文字タイミング付きで適用する
                                                    val krc = if (cand.source == "Kugou") LyricsManager.fetchCandidateKrc(cand, context) else null
                                                    val appliedLines = if (krc != null) {
                                                        LyricsManager.saveKrcCache(context, currentTitle, currentArtist, currentAlbum, krc)
                                                        LyricsManager.parseKrc(krc).ifEmpty { LyricsManager.parseLrc(lrc) }
                                                    } else {
                                                        LyricsManager.parseLrc(lrc)
                                                    }
                                                    onApply(appliedLines, cand.source)
                                                    onDismiss()
                                                } else {
                                                    message = "その候補の歌詞を取得できませんでした"
                                                }
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (applyingIndex == idx) "取得中…" else cand.title.ifBlank { "(タイトルなし)" },
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    // 同期の種類チップ（文字同期＝カラオケ可能／行同期＝行単位）
                                    if (!cand.instrumental) {
                                        Box(
                                            modifier = Modifier
                                                .padding(start = 8.dp)
                                                .background(
                                                    if (cand.wordSync) Color(0xFF7FD4F2) else Color(0xFF444B54),
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (cand.wordSync) "文字同期" else "行同期",
                                                color = if (cand.wordSync) Color(0xFF0B2536) else Color(0xFFD6DCE3),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                val dur = if (cand.durationSec > 0) {
                                    " ・ ${cand.durationSec / 60}:${(cand.durationSec % 60).toString().padStart(2, '0')}"
                                } else ""
                                Text(
                                    text = "${cand.artist}$dur ・ ${cand.source}" + if (cand.instrumental) " ・ インスト（歌詞なし）" else "",
                                    color = Color.Gray,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                // 今適用されている歌詞と内容が一致する候補には印を付ける
                                val currentFp = remember(currentLines) {
                                    if (currentLines.isEmpty()) null
                                    else currentLines.joinToString("\n") { it.text }.hashCode()
                                }
                                var isCurrent by remember(cand) { mutableStateOf(false) }
                                LaunchedEffect(cand, currentFp, instApplied) {
                                    isCurrent = false
                                    if (cand.instrumental) {
                                        isCurrent = instApplied
                                    } else if (currentFp != null) {
                                        val lrcText = cand.syncedLyrics
                                            ?: if (cand.source == "Kugou") LyricsManager.fetchCandidateLrc(cand, context) else null
                                        if (lrcText != null) {
                                            val fp = LyricsManager.parseLrc(lrcText)
                                                .joinToString("\n") { it.text }.hashCode()
                                            isCurrent = fp == currentFp
                                        }
                                    }
                                }
                                if (isCurrent) {
                                    Text(
                                        text = "現在適用されています",
                                        color = Color(0xFF7FD4F2),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color.White.copy(alpha = 0.08f))
                            )
                        }
                    }
                }
            }
    }
}

// ============================================================
// 歌詞まわりの大きい塊（PVレイヤー／全文ブラウズ／フルスクリーン）
// MainLauncherScreenが巨大化してVerifyErrorで落ちるのを防ぐため、
// 画面本体から切り出してここに置く。音楽アプリ側が正本。
// ============================================================


@Composable
private fun PvSkipInterludeButton(label: String, fontFamily: FontFamily?, accentColor: Color, big: Boolean = false, onClick: () -> Unit) {
    val skipCtx = LocalContext.current
    // 間奏スキップ（大きめ表示用）: 半透明の黒ピルに白太文字の、普通のボタン
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xD90A0A14))
            .border(2.dp, accentColor, RoundedCornerShape(999.dp))
            .clickable {
                Toast.makeText(skipCtx, if (label.contains("次の曲")) "次の曲へ" else if (label.contains("前奏")) "前奏をスキップ" else "間奏をスキップ", Toast.LENGTH_SHORT).show()
                onClick()
            }
            .padding(horizontal = if (big) 38.dp else 24.dp, vertical = if (big) 21.dp else 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = if (big) 27.sp else 19.sp,
            fontWeight = FontWeight.Bold,
            style = LocalTextStyle.current.copy(fontFamily = fontFamily)
        )
    }
}

// 通常モード用: 小さな文字だけの控えめなスキップ表示
@Composable
private fun PvSkipInterludeText(label: String, fontFamily: FontFamily?, big: Boolean = false, accentColor: Color = Color.Transparent, onClick: () -> Unit) {
    val skipCtx = LocalContext.current
    Text(
        text = label,
        color = Color.White.copy(alpha = if (big) 0.97f else 0.85f),
        fontSize = if (big) 30.sp else 13.sp,
        fontWeight = if (big) FontWeight.Bold else FontWeight.Normal,
        style = if (big) LocalTextStyle.current.copy(fontFamily = fontFamily, shadow = Shadow(color = accentColor.copy(alpha = 0.9f), blurRadius = 26f)) else LocalTextStyle.current.copy(fontFamily = fontFamily),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable {
                Toast.makeText(skipCtx, if (label.contains("次の曲")) "次の曲へ" else if (label.contains("前奏")) "前奏をスキップ" else "間奏をスキップ", Toast.LENGTH_SHORT).show()
                onClick()
            }
            .padding(horizontal = if (big) 28.dp else 12.dp, vertical = if (big) 18.dp else 10.dp)
    )
}

/** 「暗」を含む行の暗転を、PV枠内ではなく画面全体のベールとして描くための受け渡し状態（M292） */
class PvDarkVeilState {
    var alpha by mutableStateOf(0f)
}

@Composable
fun LyricsPvLayer(
    lines: List<LyricLine>,
    positionMs: Long,
    lyricOffsetMs: Long,
    isPlaying: Boolean = true,
    bold: Boolean,
    fontFamily: FontFamily?,
    accentColor: Color,
    // M669: バックコーラスの色（第2色）
    subColor: Color = accentColor,
    screenWidthDp: Float,
    translationEnabled: Boolean,
    translations: List<String>?,
    pvTopDp: Dp,
    interludeTopDp: Dp,
    translationTopDp: Dp,
    partsEntry: Boolean = false,
    enFontFamily: FontFamily? = null,
    onAccentFlash: (Color?) -> Unit = {},
    pvTilt3d: Boolean = false,
    tiltX: State<Float>? = null,
    tiltY: State<Float>? = null,
    onSeek: (Long) -> Unit = {},
    onNextTrack: () -> Unit = {},
    onLineChange: (Int) -> Unit = {},
    // 追加設定: PVの文字サイズ倍率 / 素の文字色 / ルビ / 間奏アート
    pvFontScale: Float = 1f,
    pvBaseColor: Color = Color.White,
    pvInterludeArt: Boolean = true,
    // M508: 行内の波を止めて枠外レイヤーで描く（ホームPV用）
    suppressLineWave: Boolean = false,
    bigText: Boolean = false,
    // ホームの枠フィット用: エフェクト帯や間奏アートの固定寸法を枠の高さに比例させる倍率（歌詞ページでは1）
    stageScale: Float = 1f,
    // 指定時は「暗」の暗転を枠内に描かず、この状態へ流して画面全体のベールに委ねる（M292）
    darkVeil: PvDarkVeilState? = null,
    // 曲名が歌詞に出てきたら途中で改行しないよう守る（M299）
    songTitle: String = "",
    // タイトルコール用（M411。M418で前奏全般に一般化し、英題サブタイトルを追加）
    songArtist: String = "",
    songSubTitle: String = ""
) {
    val pvPos = positionMs + lyricOffsetMs
    // M669: PVの主役はメイン行。バックコーラスは重なってもメインを追い出さず、
    // 自分の出現タイミングで下に同時に出る
    val pvIndex = if (isUntimedLines(lines)) -1 else {
        val mainIdx = lines.indexOfLast { !it.chorus && lyricLineStartMs(it) <= pvPos }
        if (mainIdx >= 0) mainIdx else lines.indexOfLast { lyricLineStartMs(it) <= pvPos }
    }
    val pvChorusIndex = if (isUntimedLines(lines)) -1 else lines.indices.lastOrNull {
        lines[it].chorus && isLyricLineActive(lines, it, pvPos)
    } ?: -1
    // PVは間奏では何も表示しない（音符マークも出さない）
    val pvCurLine = lines.getOrNull(pvIndex)
    val pvNextLine = lines.getOrNull(pvIndex + 1)
    val pvInterludeThreshold = remember(lines) { lyricInterludeThresholdMs(lines) }
    // 冒頭クレジット行の区間は歌詞として出さず、間奏アート＋タイトルコールにする（M411）
    val pvCreditCount = remember(lines, songTitle) { pvLeadingCreditCount(lines, songTitle) }
    val pvInCreditZone = pvCreditCount > 0 && pvIndex < pvCreditCount
    // 前奏区間（M418）: 開始から最初のクレジットでない行まで。その長さが2秒以上あれば、
    // クレジット行の有無に関わらずタイトルコールを出す
    val pvIntroEndMs = remember(lines, pvCreditCount) { lines.getOrNull(pvCreditCount)?.timeMs ?: 0L }
    val pvIntroZone = pvIntroEndMs >= 2000L && pvPos < pvIntroEndMs
    // タイトルコール自体は約5秒で消し、残りの前奏は間奏アートだけにする（M418fix）
    val pvTitleZone = pvIntroZone && pvPos < 5000L
    var pvTitleCall by remember { mutableStateOf(false) }
    var pvTitleExiting by remember { mutableStateOf(false) }
    val pvCallSubAlpha = remember { Animatable(0f) }
    LaunchedEffect(lines) {
        pvTitleCall = false
        pvTitleExiting = false
    }
    LaunchedEffect(pvTitleZone) {
        if (pvTitleZone) {
            pvTitleExiting = false
            pvTitleCall = true
        } else if (pvTitleCall) {
            pvTitleExiting = true
            delay(410)
            pvTitleCall = false
            pvTitleExiting = false
        }
    }
    LaunchedEffect(pvTitleCall, pvTitleExiting) {
        pvCallSubAlpha.animateTo(if (pvTitleCall && !pvTitleExiting) 1f else 0f, animationSpec = tween(durationMillis = 600))
    }
    // タイトルコールの本体（M418）: 曲名は通常のPV行と同じ文字バラバラアニメで出し、
    // アーティスト名と英題は下に小さくフェードで出す。前奏中は pvIndex>=0 のブロック内と、
    // 最初の行が来る前（pvIndex<0）ではブロック外の両方から呼ばれる
    val pvTitleCallContent: @Composable () -> Unit = {
        if (pvTitleCall && songTitle.isNotBlank() && !isUntimedLines(lines)) { // M629: 同期なしはPV出さない
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = interludeTopDp + (64f * stageScale).dp, start = 32.dp, end = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PvLyricLine(
                    bold = bold,
                    text = splitTitleParen(songTitle).first,
                    baseSeed = Math.floorMod(songTitle.hashCode(), 997),
                    fontFamily = fontFamily,
                    accentColor = accentColor,
                    screenWidthDp = screenWidthDp,
                    bigText = bigText,
                    singleLine = true,
                    titleCallSplit = true,
                    exiting = pvTitleExiting,
                    effectKind = Math.floorMod(Math.floorMod(songTitle.hashCode(), 997), 8),
                    lineDurationMs = pvIntroEndMs,
                    lineStartMs = 0L,
                    positionMs = pvPos,
                    isPlaying = isPlaying,
                    enFontFamily = enFontFamily,
                    camFlow = Math.floorMod(Math.floorMod(songTitle.hashCode(), 997), 7),
                    tilt3d = pvTilt3d, fontScale = pvFontScale, baseColor = pvBaseColor, songTitle = "",
                    modifier = Modifier
                )
                if (splitTitleParen(songTitle).second.isNotBlank()) {
                    Text(text = splitTitleParen(songTitle).second, color = Color.White.copy(alpha = 0.9f), fontSize = (24f * stageScale).sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (songArtist.isNotBlank() || songSubTitle.isNotBlank()) {
                    Column(
                        modifier = Modifier.graphicsLayer { alpha = pvCallSubAlpha.value },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (songArtist.isNotBlank()) {
                            Spacer(modifier = Modifier.height((8f * stageScale).dp))
                            Text(text = songArtist, color = Color.White.copy(alpha = 0.75f), fontSize = (16f * stageScale).sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (songSubTitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height((4f * stageScale).dp))
                            Text(text = songSubTitle, color = Color.White.copy(alpha = 0.6f), fontSize = (13f * stageScale).sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
    val pvInterlude = pvIntroZone || pvInCreditZone || when {
        pvCurLine == null -> pvIndex < 0 && (lines.firstOrNull()?.let { it.timeMs > 5000L } ?: false) // 前奏（最初の行まで5秒を超える場合）も間奏アートを出す
        pvCurLine?.let { isNoteOnlyLyricLine(it.text) } == true -> true // 〈♪〉マーカー行は間奏（M411）
        pvNextLine == null -> (pvPos - pvCurLine.timeMs) > 15000
        else -> (pvNextLine.timeMs - pvCurLine.timeMs) > pvInterludeThreshold && (pvPos - pvCurLine.timeMs) > 10000 // 行間が平均+10秒を超える間奏だけ。次の行が近づいたら前の行に戻る、をしない
    }
    val pvDisplayIndex = if (pvInterlude) -2 else pvIndex
    // M551: 退場と入場を重ねない。次の行の450ms前に今の行の退場を始め、
    // 退場（400ms）が終わってから次の行が入ってくる。短い行では早退場しない
    // M555: 入場と退場を重ねることにしたので早退場はしない
    val pvEarlyExit = false
    // 色名・連想色に当たった行では、その色（文字と同じ淡色）を親に知らせてアクセントを一瞬変える
    val flashHit = remember(pvCurLine?.text, accentColor) {
        val t = pvCurLine?.text
        if (t == null) null else {
            val hit = COLOR_WORDS.firstOrNull { (w, _) ->
                if (w.all { it.code < 128 }) Regex("""(?i)(?<![A-Za-z])${Regex.escape(w)}(?![A-Za-z])""").containsMatchIn(t) else t.contains(w)
            } ?: ASSOC_COLOR_WORDS.firstOrNull { (w, _) ->
                if (w.all { it.code < 128 }) Regex("""(?i)(?<![A-Za-z])${Regex.escape(w)}(?![A-Za-z])""").containsMatchIn(t) else t.contains(w)
            }
            hit?.let { (_, base) ->
                Color(
                    red = (base.red * 0.55f + accentColor.red * 0.45f) * 0.55f + 0.45f,
                    green = (base.green * 0.55f + accentColor.green * 0.45f) * 0.55f + 0.45f,
                    blue = (base.blue * 0.55f + accentColor.blue * 0.45f) * 0.55f + 0.45f
                )
            }
        }
    }
    LaunchedEffect(flashHit, pvIndex) {
        if (flashHit != null) onAccentFlash(flashHit)
    }
    if (pvIndex >= 0) {
                // 前の行は残像にせず、文字ごとにバラバラの遅延で退場アニメーションをかけて消す
        // エフェクトは行ごとにランダム。ただし前の行と同じ種類は避ける
        val pvKindMap = remember { mutableStateMapOf<Int, Int>() }
        fun pvKindFor(idx: Int, text: String): Int {
            pvKindMap[idx]?.let { return it }
            val raw = Math.floorMod(Math.floorMod(idx * 31 + text.hashCode(), 997), 8)
            val prev = pvKindMap[idx - 1]
            val kind = if (prev != null && raw == prev) (raw + 1) % 8 else raw
            pvKindMap[idx] = kind
            return kind
        }
        // カメラの流れも行ごとにランダム（前の行と同じ流れは避ける）。
        // 退場する行は「次の行の流れ」を共有するので、退場と入場がつながって見える
        val pvCamMap = remember { mutableStateMapOf<Int, Int>() }
        fun pvCamFlowFor(idx: Int, text: String): Int {
            pvCamMap[idx]?.let { return it }
            val raw = Math.floorMod(Math.floorMod(idx * 41 + text.hashCode(), 997), 7)
            val prev = pvCamMap[idx - 1]
            val flow = if (prev != null && raw == prev) (raw + 1) % 7 else raw
            pvCamMap[idx] = flow
            return flow
        }
        var pvCurrent by remember { mutableStateOf<Pair<Int, String>?>(null) }
        var pvExiting by remember { mutableStateOf<Pair<Int, String>?>(null) }
        // 対訳を「PVの2行目の真下」に置くため、現在のPV行の実高さを測る
        var pvLineHeightDp by remember { mutableStateOf(0.dp) }
        val pvDensity = LocalDensity.current
        LaunchedEffect(lines) {
            pvCurrent = null
            pvExiting = null
        }
        LaunchedEffect(pvDisplayIndex, pvEarlyExit) {
            if (pvEarlyExit && pvCurrent?.first == pvDisplayIndex) {
                // M551: 次の行が来る前に退場だけ先に始める
                pvExiting = pvCurrent
                pvCurrent = null
            } else if (pvDisplayIndex >= 0) {
                if (pvCurrent?.first != pvDisplayIndex) {
                    pvCurrent?.let { pvExiting = it }
                    if (pvExiting?.first == pvDisplayIndex) pvExiting = null
                    pvCurrent = pvDisplayIndex to lines[pvDisplayIndex].text
                }
            } else if (pvDisplayIndex == -2) {
                // 間奏: 今の行は退場アニメーションで消して、新しい行は出さない
                pvCurrent?.let { pvExiting = it }
                pvCurrent = null
            }
            if (pvExiting != null) {
                delay(410)
                pvExiting = null
            }
        }
        // 「暗」を含む行では背景を少し暗くし、次の行で戻す（M476: 0.32→0.25に弱め、ベールは背景の直上だけに描く）
        val darkTarget = if (pvDisplayIndex >= 0 && lines.getOrNull(pvDisplayIndex)?.text?.let { t -> DARK_WORDS.any { t.contains(it) } } == true) 0.25f else 0f
        val darkAlpha = remember { Animatable(0f) }
        LaunchedEffect(darkTarget) {
            darkAlpha.animateTo(darkTarget, animationSpec = tween(durationMillis = 700))
        }
        // 画面全体ベールへの受け渡し（M292）: アニメーション中の値もそのまま流し、消えるときはベールも戻す
        LaunchedEffect(darkVeil) {
            if (darkVeil != null) {
                snapshotFlow { darkAlpha.value }.collect { darkVeil.alpha = it }
            }
        }
        DisposableEffect(darkVeil) {
            onDispose { darkVeil?.alpha = 0f }
        }
        // サビ判定: 同じ歌詞行が2回以上出てくる行はサビとみなし、背景をほんのり明るくする
        val chorusTexts = remember(lines) {
            lines.map { it.text.trim() }.filter { it.isNotEmpty() }
                .groupingBy { it }.eachCount().filterValues { it >= 2 }.keys
        }
        val chorusTarget = if (pvDisplayIndex >= 0 && chorusTexts.contains(lines.getOrNull(pvDisplayIndex)?.text?.trim())) 1f else 0f
        val chorusGlow = remember { Animatable(0f) }
        LaunchedEffect(chorusTarget) {
            chorusGlow.animateTo(chorusTarget, animationSpec = tween(durationMillis = 900))
        }
        LaunchedEffect(pvDisplayIndex) {
            onLineChange(pvDisplayIndex)
        }
        Box(modifier = Modifier.fillMaxSize().graphicsLayer {
                        val tx = tiltX?.value ?: 0f
                        val ty = tiltY?.value ?: 0f
                        rotationX = tx * 0.38f
                        rotationY = ty * 0.38f
                        cameraDistance = 9f * density
                        translationX = ty * 1.15f
                        translationY = -tx * 1.15f
                    }, contentAlignment = Alignment.TopCenter) {
            if (darkVeil == null && darkAlpha.value > 0.001f) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = darkAlpha.value)))
            }
            if (chorusGlow.value > 0.001f) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = (pvTopDp - (70f * stageScale).dp).coerceAtLeast(0.dp)).height((320f * stageScale).dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(accentColor.copy(alpha = 0.20f * chorusGlow.value), Color.Transparent)
                            )
                        )
                )
            }
            pvExiting?.let { (exIdx, exText) ->
                key("pvexit$exIdx") {
                    PvLyricLine(
                        bold = bold,
                        text = exText,
                        baseSeed = Math.floorMod(exIdx * 31 + exText.hashCode(), 997),
                        fontFamily = fontFamily,
                        accentColor = accentColor,
                        screenWidthDp = screenWidthDp,
                        bigText = bigText,
                        exiting = true,
                        suppressWave = suppressLineWave,
                        effectKind = pvKindFor(exIdx, exText),
                        lineDurationMs = lines.getOrNull(exIdx + 1)?.let { it.timeMs - lines[exIdx].timeMs } ?: Long.MAX_VALUE,
                        startsInParen = pvStartsInParen(lines, exIdx),
                        partsEntry = partsEntry,
                        enFontFamily = enFontFamily,
                        camFlow = pvCurrent?.let { pvCamFlowFor(it.first, it.second) } ?: pvCamFlowFor(exIdx + 1, lines.getOrNull(exIdx + 1)?.text ?: ""),
                        tilt3d = pvTilt3d, fontScale = pvFontScale, baseColor = pvBaseColor, songTitle = songTitle,
                        modifier = Modifier.padding(top = pvTopDp)
                    )
                }
            }
            pvCurrent?.let { (curIdx, curText) ->
                key("pvcur$curIdx") {
                    Box(modifier = Modifier.padding(top = pvTopDp)) {
                        Box(modifier = Modifier.onSizeChanged { sz -> pvLineHeightDp = with(pvDensity) { sz.height.toDp() } }) {
                            PvLyricLine(
                                bold = bold,
                                text = curText,
                                baseSeed = Math.floorMod(curIdx * 31 + curText.hashCode(), 997),
                                fontFamily = fontFamily,
                                accentColor = accentColor,
                                screenWidthDp = screenWidthDp,
                                bigText = bigText,
                                exiting = false,
                                suppressWave = suppressLineWave,
                                words = lines[curIdx].words,
                                lineStartMs = lines[curIdx].words.firstOrNull()?.startMs ?: lines[curIdx].timeMs, // M613: 最初の単語基準（行時刻より前だと1文字目だけ先に出た）
                                positionMs = pvPos,
                                isPlaying = isPlaying,
                                partsEntry = partsEntry,
                        enFontFamily = enFontFamily,
                                camFlow = pvCamFlowFor(curIdx, curText),
                                tilt3d = pvTilt3d, fontScale = pvFontScale, baseColor = pvBaseColor, songTitle = songTitle,
                                effectKind = pvKindFor(curIdx, curText),
                                lineDurationMs = lines.getOrNull(curIdx + 1)?.let { it.timeMs - lines[curIdx].timeMs } ?: Long.MAX_VALUE,
                                startsInParen = pvStartsInParen(lines, curIdx),
                                modifier = Modifier
                            )
                        }
                    }
                }
            }
        }
        // M669: バックコーラスはメインの下に同時表示（出現タイミングはコーラス側の時刻、色は第2色）
        if (pvChorusIndex >= 0 && pvChorusIndex != pvIndex && pvDisplayIndex != -2) {
            val chLine = lines[pvChorusIndex]
            key("pvchorus$pvChorusIndex") {
                Box(modifier = Modifier.padding(top = pvTopDp + (if (pvLineHeightDp > 0.dp) pvLineHeightDp + 10.dp else (110f * stageScale).dp))) {
                    PvLyricLine(
                        bold = bold,
                        text = chLine.text,
                        baseSeed = Math.floorMod(pvChorusIndex * 31 + chLine.text.hashCode(), 997),
                        fontFamily = fontFamily,
                        accentColor = subColor,
                        screenWidthDp = screenWidthDp,
                        bigText = bigText,
                        exiting = false,
                        suppressWave = suppressLineWave,
                        words = chLine.words,
                        lineStartMs = lyricLineStartMs(chLine),
                        positionMs = pvPos,
                        isPlaying = isPlaying,
                        partsEntry = partsEntry,
                        enFontFamily = enFontFamily,
                        camFlow = pvCamFlowFor(pvChorusIndex, chLine.text),
                        tilt3d = pvTilt3d, fontScale = pvFontScale, baseColor = pvBaseColor, songTitle = songTitle,
                        effectKind = pvKindFor(pvChorusIndex, chLine.text),
                        lineDurationMs = (lyricLineEndMs(lines, pvChorusIndex) - lyricLineStartMs(chLine)).coerceAtLeast(1L),
                        startsInParen = pvStartsInParen(lines, pvChorusIndex),
                        modifier = Modifier
                    )
                }
            }
        }
        if (pvDisplayIndex == -2) {
            if (pvInterludeArt) PvInterludeArt(accentColor = accentColor, modifier = Modifier.fillMaxWidth().padding(top = interludeTopDp).height((230f * stageScale).dp), isPlaying = isPlaying)
            // 前奏区間はタイトルコールを重ねる（M418。本体は pvTitleCallContent）
            pvTitleCallContent()
            // スキップ表示は Main 側の最前面オーバーレイに移設した（円盤レイヤーにタップを奪われないため）
        }
        // 対訳: PVの3行目として、現在の行の日本語訳を小さく出す
        if (translationEnabled && pvDisplayIndex >= 0) {
            val translation = translations?.getOrNull(pvDisplayIndex)
            if (!translation.isNullOrBlank()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(
                        // M669: コーラス表示中は対訳をその下へ逃がす
                        top = (if (pvLineHeightDp > 0.dp) pvTopDp + pvLineHeightDp + (12f * stageScale).dp else translationTopDp) +
                            if (pvChorusIndex >= 0 && pvChorusIndex != pvIndex) (90f * stageScale).dp else 0.dp,
                        start = 32.dp, end = 32.dp
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = translation,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = LocalTextStyle.current.copy(
                            shadow = Shadow(color = accentColor.copy(alpha = 0.6f), blurRadius = 10f)
                        )
                    )
                }
            }
        }
        pvCurrent?.let { (_, curText) ->
            val ambKind = AMBIENT_WORDS.firstOrNull { (w, _) -> curText.contains(w) }?.second ?: -1
            if (ambKind >= 0) {
                PvAmbientEffect(kind = ambKind, modifier = Modifier.fillMaxSize())
            }
        }
    }
    // 最初の行がまだ来ていない前奏（pvIndex<0）では上のブロック自体が組まれないため、
    // タイトルコールはここでも出す（M418）
    if (pvIndex < 0) {
        pvTitleCallContent()
    }
}

/** 歌詞ページメニュー（円盤ダイアログ）の項目（M286） */
private class LyricsMenuAction(
    val label: String,
    val glyph: String,
    val desc: String,
    val valueText: String? = null,
    val keepOpen: Boolean = false,
    // オン／オフの選択肢は線アイコンではなく色付きスイッチで出す（M344）。null は通常のグリフ
    val switchState: Boolean? = null,
    val run: () -> Unit
)

private class LyricsMenuEntry(
    val id: String,
    val label: String,
    val glyph: String,
    val desc: String,
    val actions: List<LyricsMenuAction>
)

/** 歌詞の全文ブラウズ: ドラッグで前後の行へ移動し、下部ボタンでシークやタイミング調整ができる */
/** メニュー／ポップアップ共通の小型スイッチ（ON/OFF 表示をスイッチの見た目に統一する） */
@Composable
private fun MenuSwitch(checked: Boolean, accentColor: Color, onToggle: () -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = { onToggle() },
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = accentColor,
            uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
            uncheckedTrackColor = Color.White.copy(alpha = 0.25f),
            checkedBorderColor = accentColor,
            uncheckedBorderColor = Color.White.copy(alpha = 0.35f)
        )
    )
}

@Composable
fun LyricsBrowseOverlay(
    lines: List<LyricLine>,
    startIndex: Int,
    positionMs: Long,
    lyricOffsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    fontFamily: FontFamily?,
    lyricWeight: FontWeight,
    accentColor: Color,
    subColor: Color = accentColor,
    thirdColor: Color = accentColor,
    accentGlow: Boolean,
    topPaddingDp: Dp,
    source: String,
    translationEnabled: Boolean,
    translations: List<String>? = null,
    onToggleTranslation: () -> Unit,
    reverseScroll: Boolean,
    onSeek: (Long) -> Unit,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    localLrcPath: String? = null,
    localLrcIgnored: Boolean = false,
    onToggleLocalLrcIgnore: () -> Unit = {},
    // M669: (本家テキスト, コーラス用サブテキスト?)。サブが null ならコーラスなし
    onSaveEditedLyrics: ((String, String?) -> Unit)? = null,
    onPublishLyrics: ((String, (String) -> Unit) -> Unit)? = null,
    isPlaying: Boolean = false,
    onPlayPause: () -> Unit = {},
    durationMs: Long = 0L,
    isLocal: Boolean = false,
    playbackSpeed: Float = 1.0f,
    onSetSpeed: (Float) -> Unit = {},
    onSaveLocalLrc: ((String, String?, (String) -> Unit) -> Unit)? = null,
    onClose: () -> Unit,
    menuOpenSignal: Int = 0,
    onMenuOpenSignalConsumed: () -> Unit = {},
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    crt43Mode: Boolean = false,
    artwork: Bitmap? = null,
    trackTitle: String = "",
    trackArtist: String = "",
    trackAlbum: String = "",
    isFavorite: Boolean = false,
    onFavoriteClick: () -> Unit = {},
    sampleRateHz: Int = 0,
    bitsPerSample: Int = 0,
    bitrateKbps: Int = 0,
    sourceApp: String? = null,
    enFontFamily: FontFamily? = null,
    uiFontFamily: FontFamily? = null,
    pvEnabled: Boolean = true,
    onTogglePv: () -> Unit = {},
    homeLyricsEnabled: Boolean = true,
    onToggleHomeLyrics: () -> Unit = {},
    launcherOverlayEnabled: Boolean = false,
    onToggleLauncherOverlay: () -> Unit = {},
    karaokeUnderlay: Boolean = true,
    onToggleKaraokeUnderlay: () -> Unit = {},
    boldEnabled: Boolean = false,
    onToggleBold: () -> Unit = {},
    boldScope: String = "both",
    onBoldScopeChange: (String) -> Unit = {},
    underlayHaloDp: Float = 0.75f,
    emptyMessage: String = "",
    onResearch: (() -> Unit)? = null,
    timingEditorOpenState: androidx.compose.runtime.MutableState<Boolean>? = null,
    positionProvider: (() -> Long)? = null,
    tiltX: State<Float>? = null,
    tiltY: State<Float>? = null
) {
    val scope = rememberCoroutineScope()
    val toastCtx = LocalContext.current
    // 横画面（標準モード）では、左ペイン＋中央リスト＋右端ボタン列の専用レイアウトにする
    val browseConfig = LocalConfiguration.current
    val isLandscape = browseConfig.screenWidthDp > browseConfig.screenHeightDp
    val haptic = LocalHapticFeedback.current
    var follow by remember { mutableStateOf(true) }
    // M261: 手動スクロール後に自動で同期を再開するための最終操作時刻
    var browseLastTouchMs by remember { mutableStateOf(0L) }
    var showOffsetPanel by remember { mutableStateOf(false) }
    var showBrowseMenu by remember { mutableStateOf(false) }
    var menuFocusIdx by remember { mutableIntStateOf(0) }
    val menuDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 30f)
    // 右円（アクション側）の状態（M300: 楽曲ポップアップと同じ2円盤形式）
    var menuActionFocusIdx by remember { mutableIntStateOf(0) }
    val menuActionDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 30f)
    var menuDescFromAction by remember { mutableStateOf(false) }
    var menuLeftHeld by remember { mutableStateOf(false) }
    // Lyricsfile の書き出し/読み込み（M168）
    val lyricsfileExportName = remember(trackTitle, trackArtist) {
        val base = listOf(trackTitle, trackArtist).filter { it.isNotBlank() }.joinToString(" - ")
        base.ifBlank { "lyrics" }.replace(Regex("[\\\\/:*?\"<>|]"), "_") + ".lyrics.yaml"
    }
    val lyricsfileExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument()) { uri ->
        if (uri != null) {
            val yaml = LyricsManager.buildLyricsfileExport(trackTitle, trackArtist, trackAlbum, (durationMs / 1000L).toInt(), LyricsManager.buildEnhancedLrc(lines))
            if (yaml == null) {
                Toast.makeText(toastCtx, "書き出せる歌詞がありません", Toast.LENGTH_SHORT).show()
            } else {
                val ok = try {
                    toastCtx.contentResolver.openOutputStream(uri)?.use { it.write(yaml.toByteArray(Charsets.UTF_8)) }
                    true
                } catch (e: Exception) {
                    false
                }
                Toast.makeText(toastCtx, if (ok) "Lyricsfileに書き出しました" else "書き出しに失敗しました", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val lyricsfileImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = try {
                toastCtx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            } catch (e: Exception) {
                null
            }
            val lrc = text?.let { LyricsManager.parseLyricsfileToLrc(it) }
            if (lrc == null) {
                Toast.makeText(toastCtx, "Lyricsfileを読み込めませんでした", Toast.LENGTH_SHORT).show()
            } else {
                onSaveEditedLyrics?.invoke(lrc, null)
                Toast.makeText(toastCtx, "歌詞を適用しました", Toast.LENGTH_SHORT).show()
            }
        }
    }
    var showTextSettings by remember { mutableStateOf(false) }
    var showDisplaySettings by remember { mutableStateOf(false) }
    FuriganaEditHost()
    // PV側の☰から「標準へ切り替えてメニューを開く」ための外部信号
    LaunchedEffect(menuOpenSignal) {
        // 信号は使い切る: 残すと標準タブへ戻るたびに再マウントでメニューが勝手に開く（M470）
        if (menuOpenSignal > 0) { showBrowseMenu = true; onMenuOpenSignalConsumed() }
    }
    val localTimingEditorState = remember { mutableStateOf(false) }
    var showTimingEditor by (timingEditorOpenState ?: localTimingEditorState)
    // 自由スクロール: 位置は「行」単位の小数で持ち、指に追従させて離すと慣性で流れる
    val scrollAnim = remember { Animatable(startIndex.toFloat()) }
    // M669: 大きくハイライトするのはスクロール中心ではなく同期中の行。
    // 現在行の位置を滑らかに追うアニメーション値で大きさを補間する
    val playFocusAnim = remember { Animatable(startIndex.toFloat()) }
    val maxPos = (lines.size - 1).coerceAtLeast(0).toFloat()
    LaunchedEffect(lines.size) { scrollAnim.updateBounds(0f, maxPos) }
    Box(modifier = Modifier.fillMaxSize().zIndex(96f)) {
        if (lines.isEmpty() && emptyMessage.isNotBlank() && !showBrowseMenu && !showTimingEditor) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center).zIndex(97f).padding(horizontal = 32.dp)
            ) {
                Text(
                    text = emptyMessage,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 14.sp,
                    fontFamily = LocalLauncherFontFamily.current
                )
                if (onResearch != null) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accentColor)
                            .pressScale()
                            .clickable { onResearch() }
                            .padding(horizontal = 22.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LucideIcon(LucideSearch, size = 16.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(7.dp))
                            Text("歌詞を再検索", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = LocalLauncherFontFamily.current)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                        .pressScale()
                        .clickable { showTimingEditor = true }
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LucideIcon(LucidePencil, size = 16.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(7.dp))
                        Text("歌詞を作成", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = LocalLauncherFontFamily.current)
                    }
                }
            }
        }
    // M234: 取得した歌詞の同期種別（単語同期／行同期）とソースをチップで表示（旧: 「歌詞ソース: ○○」の地の文）
    // M663: タイミング作成中は歌詞ウィンドウの要素を描かない（軽量化＋余計なボタン防止）
    if (lines.isNotEmpty() && !isFullscreen && !showTimingEditor) {
        val syncLabel = when {
            lines.any { it.words.isNotEmpty() } -> "単語同期"
            isUntimedLines(lines) -> "同期なし"
            else -> "行同期"
        }
        val chipText = if (source.isNotBlank()) "$syncLabel ・ $source" else syncLabel
        // M693: 横画面は左カラム幅の外箱でチップを中央に置く
        Box(
            modifier = Modifier
                .align(if (isLandscape && !isFullscreen) Alignment.CenterStart else Alignment.BottomCenter)
                .then(if (isLandscape && !isFullscreen) Modifier.fillMaxWidth(0.36f) else Modifier)
                .padding(top = if (isLandscape && !isFullscreen) 244.dp else 0.dp, bottom = if (isLandscape && !isFullscreen) 0.dp else 64.dp)
                .zIndex(91f),
            contentAlignment = Alignment.Center
        ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = chipText,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontFamily = LocalLauncherFontFamily.current
            )
        }
        }
    }
        val virtualPos = scrollAnim.value
    // 同期モード中は再生中の行へ自動で追従する
    // M669: 追従・ハイライトの基準はメイン行。バックコーラスは重なっても基準を奪わない
    val browsePosMs = positionMs + lyricOffsetMs
    val browsePlayingIdx = if (isUntimedLines(lines)) -1 else {
        val mainIdx = lines.indexOfLast { !it.chorus && lyricLineStartMs(it) <= browsePosMs }
        if (mainIdx >= 0) mainIdx else lines.indexOfLast { lyricLineStartMs(it) <= browsePosMs }
    }
    val browseChorusIdx = if (isUntimedLines(lines)) -1 else lines.indices.lastOrNull {
        lines[it].chorus && isLyricLineActive(lines, it, browsePosMs)
    } ?: -1
    // M683: 行切り替わりのスクロールは緩急をはっきり付ける（easeOutQuint寄り、少し長め）
    LaunchedEffect(browsePlayingIdx) {
        if (browsePlayingIdx >= 0 && browsePlayingIdx.toFloat() != playFocusAnim.value) {
            playFocusAnim.animateTo(browsePlayingIdx.toFloat(), tween(durationMillis = 550, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
        }
    }
    LaunchedEffect(browsePlayingIdx, follow) {
        if (!showTimingEditor && follow && browsePlayingIdx >= 0 && browsePlayingIdx.toFloat() != scrollAnim.value) {
            val dist = kotlin.math.abs(browsePlayingIdx.toFloat() - scrollAnim.value)
            scrollAnim.animateTo(
                browsePlayingIdx.toFloat(),
                tween(durationMillis = if (dist > 1.5f) 700 else 550, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
            )
        }
    }
    // M584: 数秒後の自動同期再開は廃止。同期ボタンでだけ再開する
    if (!showTimingEditor) BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // M678: 画面端はフェードマスクではなく行ごとのぼかしで消す（下の blurRadius 参照）
            .zIndex(90f)
            .pointerInput(lines.size) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        browseLastTouchMs = System.currentTimeMillis()
                        val dirSign = if (reverseScroll) -1f else 1f
                        var lastY = down.position.y
                        var lastT = down.uptimeMillis
                        var velocityPx = 0f
                        var moved = false
                        var done = false
                        scope.launch { scrollAnim.stop() }
                        while (!done) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUp()) {
                                browseLastTouchMs = System.currentTimeMillis()
                                done = true
                                if (moved && abs(velocityPx) > 60f) {
                                    val linePx = 56f * density
                                    val vLines = (-velocityPx / linePx) * dirSign
                                    scope.launch { scrollAnim.animateDecay(vLines, exponentialDecay()) }
                                }
                            } else {
                                browseLastTouchMs = System.currentTimeMillis()
                                val dy = change.position.y - lastY
                                val dt = (change.uptimeMillis - lastT).coerceAtLeast(1L)
                                velocityPx = velocityPx * 0.7f + (dy / dt * 1000f) * 0.3f
                                lastY = change.position.y
                                lastT = change.uptimeMillis
                                if (dy != 0f) {
                                    if (!moved && abs(change.position.y - down.position.y) > 6f) {
                                        moved = true
                                        follow = false
                                    }
                                    if (moved) {
                                        val linePx = 56f * density
                                        val delta = (-dy / linePx) * dirSign
                                        val target = (scrollAnim.value + delta).coerceIn(0f, maxPos)
                                        scope.launch { scrollAnim.snapTo(target) }
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
                }
            }
    ) {
        // 暗幕は敷かない（M404: PV側の明るさに揃えるため撤去）
        val centerYDp = maxHeight.value / 2f
        val densityNow = LocalDensity.current
        // 折り返した行は高さが変わるので、実測した行高で累積配置する
        val lineHeightsPx = remember { mutableStateMapOf<Int, Int>() }
        fun stepDp(i: Int): Float {
            val hPx = lineHeightsPx[i]
            return if (hPx != null) hPx / densityNow.density else 42f
        }
        val baseIdx = floor(virtualPos).toInt().coerceIn(0, (lines.size - 1).coerceAtLeast(0))
        val fracPart = virtualPos - floor(virtualPos)
        fun offsetDpFor(idx: Int): Float {
            // 中心間隔は「隣り合う行の高さの平均」で取る（片方の実測高さをそのまま使うと、
            // 折り返して背が高くなった行の上が詰まり下が空く）
            var acc = 0f
            if (idx > baseIdx) {
                for (i in baseIdx until idx) acc += (stepDp(i) + stepDp(i + 1)) / 2f
            } else if (idx < baseIdx) {
                for (i in idx until baseIdx) acc -= (stepDp(i) + stepDp(i + 1)) / 2f
            }
            // 選択中の行の前後は間隔を広げて、選択位置を分かりやすくする（スクロールに滑らかに追従）
            val focusSpread = 13f * (idx - playFocusAnim.value).coerceIn(-1f, 1f)
            return acc - fracPart * ((stepDp(baseIdx) + stepDp(baseIdx + 1)) / 2f) + focusSpread
        }
        val browseWidthDp = maxWidth.value
        // M683: 横画面は2カラム。左36%にヘッダー・再生・タブ、右64%が歌詞領域。
        // 没入（isFullscreen）では2カラムを解除して歌詞を全画面に出す
        val isLandscapeList = browseWidthDp > maxHeight.value
        val twoColumn = isLandscapeList && !isFullscreen
        val listLeftDp = if (twoColumn) browseWidthDp * 0.36f + 24f else if (isLandscapeList && isFullscreen) browseWidthDp * 0.12f else 40f
        val listRightDp = if (twoColumn) browseWidthDp - 96f else browseWidthDp
        val progressMeasurer = rememberTextMeasurer()
        val firstIdx = maxOf(0, floor(virtualPos - 7f).toInt())
        val lastIdx = minOf(lines.size - 1, ceil(virtualPos + 7f).toInt())
        for (idx in firstIdx..lastIdx) {
            val relPos = idx - virtualPos
            // M669: ハイライトはスクロール中心ではなく同期中の行（メイン＋重なるコーラス）
            val lineActive = idx == browsePlayingIdx || isLyricLineActive(lines, idx, browsePosMs)
            val isFocusedLine = idx == browsePlayingIdx || idx == browseChorusIdx
            // M678: 端は薄くするのではなくぼかす。中心から離れるほど強くぼかし、
            // 描画範囲の外へ出る直前だけ僅かに薄くして出現・消滅の段差を消す
            val edgeT = ((abs(relPos) - 3.5f) / 3.5f).coerceIn(0f, 1f)
            val blurRadiusDp = edgeT * edgeT * 7f
            val fade = (1f - (abs(relPos) - 6.2f) / 1.3f).coerceIn(0f, 1f)
            val myHeightDp = (lineHeightsPx[idx]?.let { it / densityNow.density } ?: 42f)
            // M664: スナップをなくし、中心に近づくにつれて滑らかに大きくなるだけにする
            // M664/M669: スナップなし。大きさは同期中の行からの距離で滑らかに補間する
            val mainFocusT = if (browsePlayingIdx >= 0) (1f - abs(idx - playFocusAnim.value)).coerceIn(0f, 1f) else 0f
            val chorusFocusT = if (browseChorusIdx >= 0) (1f - abs(idx - browseChorusIdx.toFloat())).coerceIn(0f, 1f) else 0f
            val focusT = maxOf(mainFocusT, chorusFocusT)
            val lineFontSp = 15f + 11f * focusT
            val lineHeightSp = 42f + 14f * focusT
            val lineAlpha = (0.92f + 0.08f * focusT) * fade
            // M678: 進行バーは行の下の細線ではなく、文字の後ろを超薄く左から塗る背景にする
            val lineStartP = lyricLineStartMs(lines[idx])
            val lineEndP = lyricLineEndMs(lines, idx)
            var barAnchorPos by remember(idx) { mutableStateOf(LyricWipeClock.estimate(System.currentTimeMillis(), positionMs + lyricOffsetMs)) }
            var barAnchorWall by remember(idx) { mutableStateOf(System.currentTimeMillis()) }
            var barFrameMs by remember(idx) { mutableStateOf(System.currentTimeMillis()) }
            if (lineActive) {
                LaunchedEffect(positionMs, lyricOffsetMs) {
                    val nowMs = System.currentTimeMillis()
                    val reported = positionMs + lyricOffsetMs
                    val curEst = barAnchorPos + (nowMs - barAnchorWall).coerceIn(0L, 500L)
                    barAnchorPos = if (reported < curEst && curEst - reported <= 800L) curEst else reported
                    barAnchorWall = nowMs
                    LyricWipeClock.update(barAnchorPos, barAnchorWall)
                }
                LaunchedEffect(idx) {
                    var barLastWriteMs = 0L
                    while (true) {
                        withFrameMillis {
                            val now = System.currentTimeMillis()
                            if (now - barLastWriteMs >= 41L) {
                                val prevEst = barAnchorPos + (barFrameMs - barAnchorWall).coerceIn(0L, 500L)
                                val nextEst = barAnchorPos + (now - barAnchorWall).coerceIn(0L, 500L)
                                if (nextEst != prevEst) {
                                    barFrameMs = now
                                    barLastWriteMs = now
                                }
                            }
                        }
                    }
                }
            }
            // M683: 進行の塗りは列幅ではなく実際のテキスト幅で終える。
            // 列幅いっぱいに塗ると右端が文字の先（画面外寄り）まで伸びて速く見える
            val progressTextWidthPx = if (lineActive) {
                val colWidthDp = if (isLandscapeList) (listRightDp - listLeftDp) else browseWidthDp * 0.85f
                val maxPx = with(densityNow) { colWidthDp.dp.roundToPx() }.coerceAtLeast(1)
                try {
                    val measured = progressMeasurer.measure(
                        lyricMixedFontText(lines[idx].text, enFontFamily),
                        TextStyle(
                            fontSize = lineFontSp.sp,
                            fontWeight = if (focusT > 0.5f) lyricWeight else FontWeight.Normal,
                            fontFamily = fontFamily,
                            letterSpacing = 1.0.sp,
                            lineHeight = lineHeightSp.sp
                        ),
                        constraints = Constraints(maxWidth = maxPx)
                    )
                    (0 until measured.lineCount).maxOfOrNull { measured.getLineRight(it) } ?: measured.size.width.toFloat()
                } catch (e: Exception) {
                    maxPx.toFloat()
                }
            } else 0f
            Column(
                modifier = Modifier
                    .offset(
                        x = (listLeftDp + relPos * 5f).dp,
                        y = (centerYDp + offsetDpFor(idx) - myHeightDp / 2f).dp
                    )
                    .fillMaxWidth(
                        if (isLandscapeList) ((listRightDp - listLeftDp) / browseWidthDp).coerceIn(0.3f, 0.9f)
                        else 0.85f
                    )
                    .then(if (blurRadiusDp > 0.05f) Modifier.blur(blurRadiusDp.dp) else Modifier)
                    .then(
                        if (lineActive) Modifier.drawWithContent {
                            val estP = barAnchorPos + (barFrameMs - barAnchorWall).coerceIn(0L, 500L)
                            val frac = ((estP - lineStartP).toFloat() / (lineEndP - lineStartP).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                            // 本当に超薄く（alpha 0.06）
                            drawRect(
                                color = (if (lines[idx].chorus) subColor else accentColor).copy(alpha = 0.06f),
                                size = Size(minOf(size.width, progressTextWidthPx) * frac, size.height)
                            )
                            drawContent()
                        } else Modifier
                    )
                    .onGloballyPositioned { lineHeightsPx[idx] = it.size.height }
            ) {
                if (lineActive) {
                    // 再生中の行は、フォーカスが外れていてもカラオケ色付けで表示する。
                    // M669: メインとバックコーラスが重なったら同時に複数色で塗る（コーラスは第2色）
                    KaraokeLyricText(
                        line = lines[idx],
                        lineEndMs = lyricLineEndMs(lines, idx),
                        positionMs = positionMs + lyricOffsetMs,
                        sungColor = lyricSungColor(lines[idx], accentColor, subColor, thirdColor).let { sc -> sc.copy(alpha = sc.alpha * lineAlpha) },
                        baseColor = Color.White.copy(alpha = lineAlpha),
                        fontSize = lineFontSp.sp,
                        fontWeight = if (focusT > 0.5f) lyricWeight else FontWeight.Normal,
                        fontFamily = fontFamily,
                        enFontFamily = enFontFamily,
                        letterSpacing = 1.0.sp,
                        textAlign = TextAlign.Start,
                        shadow = if (accentGlow && isFocusedLine) Shadow(color = accentColor, blurRadius = 14f) else null,
                        sungUnderlay = karaokeUnderlay,
                        underlayHaloDp = underlayHaloDp,
                        // M566: 標準歌詞ではキーワード色付けをしない
                        lineHeight = lineHeightSp.sp,
                        maxLines = Int.MAX_VALUE,
                        // M664: 行タップでその行へ移動（止まっていたら再生も始める）
                        onTap = {
                            onSeek((lines[idx].timeMs - lyricOffsetMs).coerceAtLeast(0L))
                            if (!isPlaying) onPlayPause()
                        }
                    )
                } else {
                    FuriganaPlainText(
                        text = lines[idx].text,
                        enFontFamily = enFontFamily,
                        color = Color.White.copy(alpha = lineAlpha),
                        fontSize = lineFontSp.sp,
                        fontWeight = if (focusT > 0.5f) lyricWeight else FontWeight.Normal,
                        fontFamily = fontFamily,
                        lineHeight = lineHeightSp.sp,
                        shadow = if (accentGlow && isFocusedLine) Shadow(color = accentColor, blurRadius = 14f) else null,
                        accentColor = accentColor,
                        // M664: 行タップでその行へ移動（止まっていたら再生も始める）
                        onTap = {
                            onSeek((lines[idx].timeMs - lyricOffsetMs).coerceAtLeast(0L))
                            if (!isPlaying) onPlayPause()
                        }
                    )
                }
                // 翻訳ONのときは、各行の下に小さく対訳を添える
                if (translationEnabled) {
                    val tr = translations?.getOrNull(idx)
                    // M260: 文単位の訳はまとまりの全行に同じ訳が入っているため、表示は末尾の行だけにする
                    val trNext = translations?.getOrNull(idx + 1)
                    if (!tr.isNullOrBlank() && tr != trNext) {
                        Text(
                            text = tr,
                            color = Color.White.copy(alpha = if (isFocusedLine) 0.75f else 0.30f + 0.35f * fade),
                            fontSize = if (isFocusedLine) 12.sp else 10.sp,
                            style = LocalTextStyle.current.copy(fontFamily = fontFamily),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
    // ヘッダー（アートワーク＋曲名／再検索／編集／閉じる）: フェードマスクの外（ルートBox直下）に置く
    // 没入中（isFullscreen）はヘッダーを隠す
    // M251: 曲情報はホームと同じ共通ヘッダー（SongInfoHeader）に統一
    if (!isFullscreen && trackTitle.isNotBlank()) {
        SongInfoHeader(
            info = SongHeaderInfo(
                key = "lyrics:" + trackTitle + "|" + trackArtist,
                artwork = artwork,
                title = trackTitle,
                artist = trackArtist,
                album = trackAlbum
            ),
            isFavorite = isFavorite,
            accentGlow = accentGlow,
            onFavoriteClick = onFavoriteClick,
            // M663: タイミング作成中は✕を♡の横に出す
            onCloseClick = if (showTimingEditor) ({ showTimingEditor = false }) else null,
            sampleRateHz = sampleRateHz,
            bitsPerSample = bitsPerSample,
            bitrateKbps = bitrateKbps,
            status = SongHeaderStatus.NOW_PLAYING,
            accentColor = accentColor,
            sourceApp = sourceApp,
            stacked = crt43Mode && isLandscape,
            modifier = if (isLandscape && !showTimingEditor) {
                // M683: 横画面2カラムの左カラムに収める（タイミング作成中は従来どおり全幅）
                Modifier.align(Alignment.CenterStart).fillMaxWidth(0.36f).zIndex(96f).padding(start = 20.dp, bottom = 116.dp, end = 8.dp)
            } else if (isLandscape) {
                Modifier.align(Alignment.TopStart).fillMaxWidth().zIndex(401f).padding(start = 28.dp, top = topPaddingDp + 16.dp, end = 20.dp)
            } else {
                Modifier.align(Alignment.TopStart).fillMaxWidth().zIndex(if (showTimingEditor) 401f else 96f).padding(start = 28.dp, top = topPaddingDp + 48.dp, end = if (showTimingEditor) 20.dp else 56.dp)
            }
        )
    }
    // ✕／没入／横画面ボタンは LyricsBrowseChrome 側（標準・PV共通の位置）に移した
    // 横画面: ☰は左下（カラオケのマイクボタンの隣）に置く
    if (!isFullscreen && isLandscape && !showTimingEditor) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.36f)
                .padding(end = 64.dp, top = 176.dp)
                .zIndex(95f)
                .height(52.dp)
                .pressScale()
                .clickable { showBrowseMenu = !showBrowseMenu },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(LucideMenu, size = 26.dp, color = if (showBrowseMenu) accentColor else Color.White.copy(alpha = 0.85f))
        }
        // M691: 横画面の同期ボタン（磁石）は左下、☰の右隣に収める
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.36f)
                .padding(start = 64.dp, top = 176.dp)
                .zIndex(95f)
                .height(52.dp)
                .pressScale()
                .clickable { FuriganaState.suppressFollow = false; follow = true },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(LucideMagnet, size = 26.dp, color = if (follow) accentColor else Color.White.copy(alpha = 0.85f))
        }
    }
    if (!showTimingEditor) Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 88.dp)
            .zIndex(95f)
    ) {
        // M664: 同期ボタンは左下の磁石（下のRow、ハンバーガーと対称）に移した
        if (showOffsetPanel) {
            // タイミング調整ポップアップ
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1B2430).copy(alpha = 0.92f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "タイミング調整: " + when {
                            lyricOffsetMs > 0 -> "+${lyricOffsetMs / 1000.0}秒（歌詞を早める）"
                            lyricOffsetMs < 0 -> "${lyricOffsetMs / 1000.0}秒（歌詞を遅らせる）"
                            else -> "±0秒"
                        },
                        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(-1000L to "-1.0", -500L to "-0.5", -100L to "-0.1").forEach { (delta, label) ->
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF37474F))
                                    .pressScale().clickable {
                                        val newOffset = (lyricOffsetMs + delta).coerceIn(-30000L, 30000L)
                                        onOffsetChange(newOffset)
                                    }.padding(horizontal = 8.dp, vertical = 8.dp)
                            ) { Text(label, color = Color.White, fontSize = 13.sp, softWrap = false) }
                        }
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF37474F))
                                .pressScale().clickable { onOffsetChange(0L) }.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) { LucideIcon(LucideRotateCcw, size = 16.dp, color = Color.White) }
                        listOf(100L to "+0.1", 500L to "+0.5", 1000L to "+1.0").forEach { (delta, label) ->
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF37474F))
                                    .pressScale().clickable {
                                        val newOffset = (lyricOffsetMs + delta).coerceIn(-30000L, 30000L)
                                        onOffsetChange(newOffset)
                                    }.padding(horizontal = 8.dp, vertical = 8.dp)
                            ) { Text(label, color = Color.White, fontSize = 13.sp, softWrap = false) }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "閉じる", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp,
                        modifier = Modifier.pressScale().clickable { showOffsetPanel = false }.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
        if (showBrowseMenu && !isFullscreen) {
            // ハンバーガーメニュー（M286で円盤ダイアログ化、M300で楽曲ポップアップと同じ2円盤形式に:
            // 左円=カテゴリ選択、右円=アクション実行。Lyricsfileは1カテゴリにまとめ、右円に書き出し/読み込みを出す）
            val baseMenuEntries = listOf(
                LyricsMenuEntry(
                    id = "translation",
                    label = if (translationEnabled) "翻訳（ON）" else "翻訳（OFF）",
                    glyph = "languages",
                    desc = "歌詞を日本語に翻訳します",
                    actions = listOf(
                        LyricsMenuAction(
                            label = "オン",
                            glyph = "toggle",
                            desc = "翻訳をオンにします",
                            valueText = if (translationEnabled) "適用中" else null,
                            keepOpen = true,
                            switchState = true
                        ) { if (!translationEnabled) onToggleTranslation() },
                        LyricsMenuAction(
                            label = "オフ",
                            glyph = "toggle",
                            desc = "翻訳をオフにします",
                            valueText = if (!translationEnabled) "適用中" else null,
                            keepOpen = true,
                            switchState = false
                        ) { if (translationEnabled) onToggleTranslation() }
                    )
                ),
                LyricsMenuEntry(
                    id = "search",
                    label = "再検索",
                    glyph = "tag",
                    desc = "タグを指定して歌詞を探し直します",
                    actions = listOf(
                        LyricsMenuAction(
                            label = "開く",
                            glyph = "tag",
                            desc = "タグを指定して歌詞を探し直します"
                        ) { onOpenSearch() }
                    )
                ),
                LyricsMenuEntry(
                    id = "offset",
                    label = "タイミング調整",
                    glyph = "timer",
                    desc = "歌詞の表示タイミングを前後させます",
                    actions = listOf(
                        LyricsMenuAction(
                            label = "開く",
                            glyph = "timer",
                            desc = "歌詞の表示タイミングを前後させます"
                        ) { showOffsetPanel = !showOffsetPanel }
                    )
                ),
                LyricsMenuEntry(
                    id = "editor",
                    label = "歌詞データ作成/投稿",
                    glyph = "music",
                    desc = "行・単語のタイミングを作って投稿できます",
                    actions = listOf(
                        LyricsMenuAction(
                            label = "開く",
                            glyph = "music",
                            desc = "行・単語のタイミングを作って投稿できます"
                        ) { showTimingEditor = true }
                    )
                ),
                LyricsMenuEntry(
                    id = "lyricsfile",
                    label = "Lyricsfile",
                    glyph = "file",
                    desc = "歌詞データをファイルに書き出したり読み込んだりします",
                    actions = listOf(
                        LyricsMenuAction(
                            label = "書き出し",
                            glyph = "upload",
                            desc = "歌詞データをファイルに保存します"
                        ) { lyricsfileExportLauncher.launch(lyricsfileExportName) },
                        LyricsMenuAction(
                            label = "読み込み",
                            glyph = "download",
                            desc = "保存した歌詞データを読み込みます"
                        ) { lyricsfileImportLauncher.launch(arrayOf("*/*")) }
                    )
                ),
                LyricsMenuEntry(
                    id = "display",
                    label = "表示設定",
                    glyph = "eye",
                    desc = "オーバーレイや再生中ページの表示を切り替えます",
                    actions = listOf(
                        LyricsMenuAction(
                            label = "開く",
                            glyph = "eye",
                            desc = "オーバーレイや再生中ページの表示を切り替えます"
                        ) { showDisplaySettings = true }
                    )
                ),
                LyricsMenuEntry(
                    id = "text",
                    label = "文字設定",
                    glyph = "bold",
                    desc = "白枠線や太字などの見た目を変えます",
                    actions = listOf(
                        LyricsMenuAction(
                            label = "開く",
                            glyph = "bold",
                            desc = "白枠線や太字などの見た目を変えます"
                        ) { showTextSettings = true }
                    )
                )
            )
            // ローカル歌詞ファイルがある曲だけ、割り当て解除の項目を差し込む（M327）
            val menuEntries = if (localLrcPath != null) {
                baseMenuEntries.toMutableList().apply {
                    add(
                        2,
                        LyricsMenuEntry(
                            id = "localfile",
                            label = "ローカルファイル",
                            glyph = "eye-off",
                            desc = localLrcPath,
                            actions = listOf(
                                LyricsMenuAction(
                                    label = if (localLrcIgnored) "ローカルファイルを使う" else "ローカルファイルを無視",
                                    glyph = "eye-off",
                                    desc = localLrcPath,
                                    valueText = if (localLrcIgnored) "無視中" else "使用中",
                                    keepOpen = true
                                ) { onToggleLocalLrcIgnore() }
                            )
                        )
                    )
                }
            } else {
                baseMenuEntries
            }
            Dialog(
                onDismissRequest = { showBrowseMenu = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                DialogBlurBehind()
                // M678: ダイアログ窓を画面いっぱいに広げ、円盤の下の余白でも回せるようにする。
                // 見た目（430dpの箱が中央）は変えず、下の帯だけタッチを受け付ける
                val menuListStyle = remember { AppPreferenceManager(toastCtx).getUiStylePopup() == "list" }
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val menuTopPadDp = ((maxHeight.value - 430f) / 2f).coerceAtLeast(0f)
                val menuScreenWidthDp = maxWidth.value
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = menuTopPadDp.dp)
                        .fillMaxWidth(0.94f)
                        .height(430.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 18.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "メニュー",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = LocalLauncherFontFamily.current
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier.size(36.dp).pressScale().clickable { showBrowseMenu = false },
                            contentAlignment = Alignment.Center
                        ) {
                            LucideIcon(LucideX, size = 20.dp, color = Color.White)
                        }
                    }
                    // M496fix: 歌詞メニューの円盤にも円盤3Dの傾き（27度）を付ける。
                    // この関数には傾き値（State）が渡されていないため、設定の有効/無効だけを見て静的な傾きにする
                    val menuDisc3d = remember { AppPreferenceManager(toastCtx).isDisc3dEnabled() }
                    if (menuListStyle) {
                        // リスト式（M514。UIの形=ポップアップのリスト式に追随）: カテゴリを見出しに、
                        // その配下のアクションを行として並べる。タップで円盤と同じ run() を実行する
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(top = 76.dp, start = 20.dp, end = 20.dp, bottom = 24.dp)
                        ) {
                            for (entry in menuEntries) {
                                item(key = "lmh-" + entry.id) {
                                    Column(modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            DiscGlyph(entry.glyph, accentColor)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = entry.label,
                                                color = accentColor,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = LocalLauncherFontFamily.current
                                            )
                                        }
                                        if (entry.desc.isNotBlank()) {
                                            Text(
                                                text = entry.desc,
                                                color = Color.White.copy(alpha = 0.55f),
                                                fontSize = 11.sp,
                                                fontFamily = LocalLauncherFontFamily.current,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                    }
                                }
                                items(entry.actions, key = { "lma-" + entry.id + "-" + it.label }) { a ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                a.run()
                                                if (!a.keepOpen) showBrowseMenu = false
                                            }
                                            .padding(horizontal = 8.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                                            if (a.switchState != null) DiscMiniSwitch(on = a.switchState, accentColor = accentColor)
                                            else DiscGlyph(a.glyph, accentColor)
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = a.label,
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontFamily = LocalLauncherFontFamily.current,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (a.desc.isNotBlank()) {
                                                Text(
                                                    text = a.desc,
                                                    color = Color.White.copy(alpha = 0.5f),
                                                    fontSize = 11.sp,
                                                    fontFamily = LocalLauncherFontFamily.current,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        a.valueText?.let {
                                            Text(
                                                text = it,
                                                color = Color.White.copy(alpha = 0.55f),
                                                fontSize = 11.5.sp,
                                                fontFamily = LocalLauncherFontFamily.current
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(top = 76.dp)
                            .then(
                                if (menuDisc3d) Modifier.graphicsLayer {
                                    // M632: 端末の角度で傾きが変わる
                                    rotationX = 40f + (tiltX?.value ?: 0f)
                                    rotationY = tiltY?.value ?: 0f
                                    cameraDistance = 6.5f * density
                                } else Modifier
                            )
                    ) {
                        DiscWheel(
                            entries = menuEntries.map { e ->
                                DiscEntry(
                                    id = e.id,
                                    label = e.label,
                                    icon = { DiscGlyph(e.glyph, accentColor) }
                                )
                            },
                            side = DiscSide.LEFT,
                            accentColor = accentColor,
                            modifier = Modifier.fillMaxSize(),
                            state = menuDiscState,
                            tiltBaseX = if (menuDisc3d) 40f else 0f, tiltX = tiltX, tiltY = tiltY,
                            gesturesEnabled = false,
                            stepAngle = 30f,
                            discCenterXDp = -80f,
                            focusedLabelOnly = true,
                            verticalRestLabel = true,
                            fadeLabelsOnScroll = false,
                            holdExpand = true,
                            holdActive = menuLeftHeld,
                            onFocusChange = { menuFocusIdx = it; menuActionFocusIdx = 0; menuDescFromAction = false }
                        )
                        val focusedActions = menuEntries.getOrNull(menuFocusIdx)?.actions ?: emptyList()
                        DiscWheel(
                            entries = focusedActions.map { a ->
                                DiscEntry(
                                    id = a.label,
                                    label = a.label,
                                    valueText = a.valueText,
                                    icon = { if (a.switchState != null) DiscMiniSwitch(on = a.switchState, accentColor = accentColor) else DiscGlyph(a.glyph, accentColor) }
                                )
                            },
                            side = DiscSide.RIGHT,
                            accentColor = accentColor,
                            // M631: 左カテゴリ操作中は右を少し引っ込める
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                val s = if (menuLeftHeld) 0.94f else 1f
                                scaleX = s; scaleY = s
                            },
                            state = menuActionDiscState,
                            tiltBaseX = if (menuDisc3d) 40f else 0f, tiltX = tiltX, tiltY = tiltY,
                            stepAngle = 30f,
                            contentKey = menuFocusIdx,
                            tapToApply = true,
                            accentSelectedLabel = true,
                            fadeLabelsOnScroll = false,
                            onFocusChange = { menuActionFocusIdx = it; menuDescFromAction = true },
                            onEntryClick = { idx ->
                                focusedActions.getOrNull(idx)?.let { a ->
                                    a.run()
                                    if (!a.keepOpen) showBrowseMenu = false
                                }
                            }
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val focusedEntry = menuEntries.getOrNull(menuFocusIdx)
                            val focusedAction = focusedEntry?.actions?.getOrNull(menuActionFocusIdx)
                            val showActionDesc = menuDescFromAction && focusedAction != null
                            DiscInfoChip(
                                label = if (showActionDesc) focusedAction!!.label else (focusedEntry?.label ?: ""),
                                accentColor = accentColor
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (showActionDesc) focusedAction!!.desc else (focusedEntry?.desc ?: ""),
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                                fontFamily = LocalLauncherFontFamily.current,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 90.dp)
                            )
                        }
                        // 左円のタッチ操作（楽曲ポップアップと同じ DiscTouchHalf 方式: 回転方向は設定の反転スイッチに従う）
                        val menuDensity = LocalDensity.current.density
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                DiscTouchHalf(
                                    state = menuDiscState,
                                    isRight = false,
                                    radiusPx = 165f * menuDensity,
                                    // 左円のドラッグ方向（M344: M300で入れた反転が逆だったため、設定どおりの向きに戻す）
                                    isReverseScroll = { AppPreferenceManager(toastCtx).isReverseScroll() },
                                    modifier = Modifier.fillMaxSize(),
                                    onHoldingChanged = { menuLeftHeld = it },
                                    discCenterXPx = -80f * menuDensity,
                                    discCenterYPx = 177f * menuDensity,
                                    onItemTap = { idx -> menuDiscState.animateToIndex(idx); menuFocusIdx = idx; menuActionFocusIdx = 0; menuDescFromAction = false }
                                )
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                    }
                }
                // M678: 円盤の下の帯（従来はダイアログ外でタッチが届かなかった場所）でも
                // 左右の円を回せるようにする。中心は帯の上177dpにあるので中心Yは負値で渡す
                if (!menuListStyle && menuTopPadDp > 0f) {
                    val stripDensity = LocalDensity.current.density
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(menuTopPadDp.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            DiscTouchHalf(
                                state = menuDiscState,
                                isRight = false,
                                radiusPx = 165f * stripDensity,
                                isReverseScroll = { AppPreferenceManager(toastCtx).isReverseScroll() },
                                modifier = Modifier.fillMaxSize(),
                                onHoldingChanged = { menuLeftHeld = it },
                                discCenterXPx = (menuScreenWidthDp * 0.03f - 80f) * stripDensity,
                                discCenterYPx = -177f * stripDensity,
                                onItemTap = { idx -> menuDiscState.animateToIndex(idx); menuFocusIdx = idx; menuActionFocusIdx = 0; menuDescFromAction = false }
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            DiscTouchHalf(
                                state = menuActionDiscState,
                                isRight = true,
                                radiusPx = 165f * stripDensity,
                                isReverseScroll = { AppPreferenceManager(toastCtx).isReverseScroll() },
                                modifier = Modifier.fillMaxSize(),
                                discCenterXPx = (menuScreenWidthDp * 0.47f + 80f) * stripDensity,
                                discCenterYPx = -177f * stripDensity,
                                onItemTap = { idx ->
                                    menuEntries.getOrNull(menuFocusIdx)?.actions?.getOrNull(idx)?.let { a ->
                                        menuActionDiscState.animateToIndex(idx)
                                        a.run()
                                        if (!a.keepOpen) showBrowseMenu = false
                                    }
                                }
                            )
                        }
                    }
                }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.Top
        ) {
            // M664: 同期ボタン（磁石・背景なし）。左下でハンバーガーと対称。
            // ずれている（追従していない）ときは白、同期追従中はアクセントカラー
            if (!isFullscreen && !isLandscape) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .pressScale()
                    .clickable { FuriganaState.suppressFollow = false; follow = true },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(LucideMagnet, size = 26.dp, color = if (follow) accentColor else Color.White.copy(alpha = 0.85f))
            }
            }
            Spacer(modifier = Modifier.weight(1f))
            // ハンバーガーメニュー（ラベルなし）: 没入中は隠す。横画面では左下（マイクの隣）に別に出す
            if (!isFullscreen && !isLandscape) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .pressScale()
                    .clickable { showBrowseMenu = !showBrowseMenu },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(LucideMenu, size = 26.dp, color = if (showBrowseMenu) accentColor else Color.White.copy(alpha = 0.85f))
            }
            }
        }
        // 文字設定ポップアップ（白枠線／太字／太字の範囲をまとめたもの）
        if (showTextSettings && !showTimingEditor) {
            BlurDialog(onDismissRequest = { showTextSettings = false }) {
                BlurDialogTitle(text = "文字設定", onClose = { showTextSettings = false })
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().pressScale().clickable { onToggleKaraokeUnderlay() }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("白枠線", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    MenuSwitch(checked = karaokeUnderlay, accentColor = accentColor, onToggle = onToggleKaraokeUnderlay)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().pressScale().clickable { onToggleBold() }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("太字", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    MenuSwitch(checked = boldEnabled, accentColor = accentColor, onToggle = onToggleBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().pressScale().clickable { onBoldScopeChange(when (boldScope) { "both" -> "pages"; "pages" -> "home"; else -> "both" }) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("太字の範囲", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(when (boldScope) { "pages" -> "ページのみ"; "home" -> "ホームのみ"; else -> "両方" }, color = accentColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showTextSettings = false }) {
                        LucideIcon(LucideX, size = 16.dp, color = accentColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("閉じる", color = accentColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        // 表示設定ポップアップ（ランチャー表示／再生中ページ表示をまとめたもの）
        if (showDisplaySettings && !showTimingEditor) {
            BlurDialog(onDismissRequest = { showDisplaySettings = false }) {
                BlurDialogTitle(text = "表示設定", onClose = { showDisplaySettings = false })
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().pressScale().clickable { onToggleLauncherOverlay() }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ランチャーに歌詞表示（オーバーレイ）", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    MenuSwitch(checked = launcherOverlayEnabled, accentColor = accentColor, onToggle = onToggleLauncherOverlay)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().pressScale().clickable { onToggleHomeLyrics() }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("再生中ページに歌詞表示", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    MenuSwitch(checked = homeLyricsEnabled, accentColor = accentColor, onToggle = onToggleHomeLyrics)
                }
                val furiganaContext = LocalContext.current
                val furiganaOn = rememberFuriganaEnabled()
                Row(
                    modifier = Modifier.fillMaxWidth().pressScale().clickable {
                        FuriganaState.enabled = !FuriganaState.enabled
                        AppPreferenceManager(furiganaContext).setFuriganaEnabled(FuriganaState.enabled)
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ふりがな（標準・カラオケ）", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    MenuSwitch(checked = furiganaOn, accentColor = accentColor, onToggle = {
                        FuriganaState.enabled = !FuriganaState.enabled
                        AppPreferenceManager(furiganaContext).setFuriganaEnabled(FuriganaState.enabled)
                    })
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showDisplaySettings = false }) {
                        LucideIcon(LucideX, size = 16.dp, color = accentColor)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("閉じる", color = accentColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    // タイミング作成エディタ（最前面に出す）
    // M674: 下部Column（!showTimingEditorで非表示）の外に置く。中に入れると作成中に本体が描かれない
    if (showTimingEditor) {
        Box(modifier = Modifier.fillMaxSize().zIndex(400f)) {
            LyricsTimingEditor(
                sourceLines = lines.map { it.text },
                initialData = lines,
                positionMs = positionMs,
                positionProvider = positionProvider,
                durationMs = durationMs,
                isPlaying = isPlaying,
                isLocal = isLocal,
                playbackSpeed = playbackSpeed,
                accentColor = accentColor,
                subColor = subColor,
                fontFamily = fontFamily,
                enFontFamily = enFontFamily,
                uiFontFamily = uiFontFamily,
                lyricWeight = lyricWeight,
                topPaddingDp = topPaddingDp,
                onPlayPause = onPlayPause,
                onSeek = onSeek,
                onSetSpeed = onSetSpeed,
                canSaveLocal = onSaveLocalLrc != null,
                onSaveInApp = { text, sub -> onSaveEditedLyrics?.invoke(text, sub) },
                onSaveLocal = onSaveLocalLrc,
                onPublish = { text, report -> onPublishLyrics?.invoke(text, report) },
                showOwnClose = isFullscreen || trackTitle.isBlank(),
                onClose = { showTimingEditor = false }
            )
        }
    }
    }
}


/** 歌詞フルスクリーン（横画面）: PVだけ、または曲情報と歌詞を大きく表示する */
@Composable
fun LyricsFullscreenOverlay(
    lines: List<LyricLine>?,
    positionMs: Long,
    lyricOffsetMs: Long,
    displayMode: String,
    bold: Boolean,
    fontFamily: FontFamily?,
    lyricWeight: FontWeight,
    accentColor: Color,
    subColor: Color = accentColor,
    thirdColor: Color = accentColor,
    karaokeUnderlay: Boolean = true,
    underlayHaloDp: Float = 0.75f,
    artwork: Bitmap?,
    artworkBackground: Color?,
    liquidEnabled: Boolean,
    title: String,
    artist: String,
    album: String,
    onClose: () -> Unit,
    partsEntry: Boolean = false,
    enFontFamily: FontFamily? = null,
    pvTilt3d: Boolean = false,
    tiltX: State<Float>? = null,
    tiltY: State<Float>? = null,
    onSeek: (Long) -> Unit = {},
    onNextTrack: () -> Unit = {},
    // 追加設定: PVと共通（文字サイズ・色・ルビ・間奏アート・液体）
    pvFontScale: Float = 1f,
    pvBaseColor: Color = Color.White,
    pvInterludeArt: Boolean = true,
    showExitButton: Boolean = true,
    liquidSpeed: Float = 1f,
    liquidAlphaMul: Float = 1f,
    // 歌詞ページの横画面レイアウト用: 歌詞の表示領域を画面の左右の割合で絞る（0〜1は全画面＝従来どおり）
    contentLeftFraction: Float = 0f,
    contentRightFraction: Float = 1f,
    // タイトルコールの英題サブタイトル（M418。データはVocaDB展開便で供給する）
    subTitle: String = "",
    isPlaying: Boolean = true
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().zIndex(96f)) {
        val fsWidth = maxWidth.value
        val fsConfined = contentLeftFraction > 0f
        val fsContentWidth = fsWidth * (contentRightFraction - contentLeftFraction).coerceIn(0.1f, 1f)
        val fsPadStart = (fsWidth * contentLeftFraction).dp
        val fsPadEnd = (fsWidth * (1f - contentRightFraction)).dp
        val fsLines = lines ?: emptyList()
        if (artwork != null) {
            Image(
                bitmap = artwork!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(64.dp)
            )
            Box(Modifier.fillMaxSize().background((artworkBackground ?: Color(0xFF0B101D)).copy(alpha = 0.55f)))
        } else {
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
        // 横画面でも液体グラデーションを流す（設定ONのとき）
        if (liquidEnabled) {
            val fsLiquidBase = accentColor
            LiquidGradientBackground(baseColor = fsLiquidBase, onBlack = false, layerAlpha = 1f, alphaBoost = 1.9f, speedFactor = liquidSpeed, alphaMul = liquidAlphaMul)
        }
        if (fsLines.isEmpty() && !fsConfined) {
            // 歌詞が無い曲: 左にアートワーク、右に曲名などの情報だけを出す
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (artwork != null) {
                    Image(
                        bitmap = artwork!!.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(240.dp).clip(RoundedCornerShape(16.dp))
                    )
                } else {
                    Box(Modifier.size(240.dp).clip(RoundedCornerShape(16.dp)).background(accentColor.copy(alpha = 0.25f)))
                }
                Spacer(Modifier.width(40.dp))
                Column {
                    Text(title, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (artist.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(artist, color = Color.White.copy(alpha = 0.75f), fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (album.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(album, color = Color.White.copy(alpha = 0.55f), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else if (fsLines.isEmpty()) {
            // 横画面レイアウト時: 曲情報は左ペインに出ているので、ここでは何も出さない
        } else {
        val fsPos = positionMs + lyricOffsetMs
        // M669: 主役はメイン行。コーラスは重なっても追い出さず下に同時に出す
        val fsIndex = if (isUntimedLines(fsLines)) -1 else {
            val mainIdx = fsLines.indexOfLast { !it.chorus && lyricLineStartMs(it) <= fsPos }
            if (mainIdx >= 0) mainIdx else fsLines.indexOfLast { lyricLineStartMs(it) <= fsPos }
        }
        val fsChorusIndex = if (isUntimedLines(fsLines)) -1 else fsLines.indices.lastOrNull {
            fsLines[it].chorus && isLyricLineActive(fsLines, it, fsPos)
        } ?: -1
        val fsCurLine = fsLines.getOrNull(fsIndex)
        val fsNextLine = fsLines.getOrNull(fsIndex + 1)
        val fsInterludeThreshold = remember(fsLines) { lyricInterludeThresholdMs(fsLines) }
        // 冒頭クレジット行の区間は PV（video）側でスキップしてタイトルコールを出す（M411）
        val fsCreditCount = remember(fsLines, title) { pvLeadingCreditCount(fsLines, title) }
        val fsInCreditZone = fsCreditCount > 0 && fsIndex < fsCreditCount
        // 前奏区間（M418）: 開始から最初のクレジットでない行まで。2秒以上あれば
        // クレジット行の有無に関わらずタイトルコールを出す
        val fsIntroEndMs = remember(fsLines, fsCreditCount) { fsLines.getOrNull(fsCreditCount)?.timeMs ?: 0L }
        val fsIntroZone = fsIntroEndMs >= 2000L && fsPos < fsIntroEndMs
        // タイトルコール自体は約5秒で消し、残りの前奏は間奏アートだけにする（M418fix）
        val fsTitleZone = fsIntroZone && fsPos < 5000L
        var fsTitleCall by remember { mutableStateOf(false) }
        var fsTitleExiting by remember { mutableStateOf(false) }
        val fsCallSubAlpha = remember { Animatable(0f) }
        LaunchedEffect(fsLines) {
            fsTitleCall = false
            fsTitleExiting = false
        }
        LaunchedEffect(fsTitleZone) {
            if (fsTitleZone) {
                fsTitleExiting = false
                fsTitleCall = true
            } else if (fsTitleCall) {
                fsTitleExiting = true
                delay(410)
                fsTitleCall = false
                fsTitleExiting = false
            }
        }
        LaunchedEffect(fsTitleCall, fsTitleExiting) {
            fsCallSubAlpha.animateTo(if (fsTitleCall && !fsTitleExiting) 1f else 0f, animationSpec = tween(durationMillis = 600))
        }
        val fsInterlude = when {
            fsCurLine == null -> fsIndex < 0 && (fsLines.firstOrNull()?.let { it.timeMs > 5000L } ?: false) // 前奏（最初の行まで5秒を超える場合）も間奏アートを出す
            fsCurLine?.let { isNoteOnlyLyricLine(it.text) } == true -> true // 〈♪〉マーカー行は間奏（M411）
            fsNextLine == null -> (fsPos - fsCurLine.timeMs) > 15000
            else -> (fsNextLine.timeMs - fsCurLine.timeMs) > fsInterludeThreshold && (fsPos - fsCurLine.timeMs) > 10000
        }
        if (displayMode == "video") {
            // PVだけを中央に
            val fsDisplayIndex = if (fsInterlude || fsInCreditZone || fsIntroZone) -2 else fsIndex
            // M551: 退場と入場を重ねない（次の行の450ms前に退場開始）
            val fsEarlyExit = false
            if (fsIndex >= 0) {
                var fsCurrent by remember { mutableStateOf<Pair<Int, String>?>(null) }
                var fsExiting by remember { mutableStateOf<Pair<Int, String>?>(null) }
                LaunchedEffect(lines) { fsCurrent = null; fsExiting = null }
                // カメラの流れ（退場と入場で共有してつなげる）
                val fsCamMap = remember { mutableStateMapOf<Int, Int>() }
                fun fsCamFlowFor(idx: Int, text: String): Int {
                    fsCamMap[idx]?.let { return it }
                    val raw = Math.floorMod(Math.floorMod(idx * 41 + text.hashCode(), 997), 7)
                    val prev = fsCamMap[idx - 1]
                    val flow = if (prev != null && raw == prev) (raw + 1) % 7 else raw
                    fsCamMap[idx] = flow
                    return flow
                }
                LaunchedEffect(fsDisplayIndex, fsEarlyExit) {
                    if (fsEarlyExit && fsCurrent?.first == fsDisplayIndex) {
                        fsExiting = fsCurrent
                        fsCurrent = null
                    } else if (fsDisplayIndex >= 0) {
                        if (fsCurrent?.first != fsDisplayIndex) {
                            fsCurrent?.let { fsExiting = it }
                            if (fsExiting?.first == fsDisplayIndex) fsExiting = null
                            fsCurrent = fsDisplayIndex to fsLines[fsDisplayIndex].text
                        }
                    } else if (fsDisplayIndex == -2) {
                        fsCurrent?.let { fsExiting = it }
                        fsCurrent = null
                    }
                    if (fsExiting != null) { delay(410); fsExiting = null }
                }
                // 「暗」を含む行では背景を少し暗くし、次の行で戻す
                val fsDarkTarget = if (fsDisplayIndex >= 0 && fsLines.getOrNull(fsDisplayIndex)?.text?.let { t -> DARK_WORDS.any { t.contains(it) } } == true) 0.32f else 0f
                val fsDarkAlpha = remember { Animatable(0f) }
                LaunchedEffect(fsDarkTarget) {
                    fsDarkAlpha.animateTo(fsDarkTarget, animationSpec = tween(durationMillis = 700))
                }
                Box(modifier = Modifier.fillMaxSize()
                        .padding(start = fsPadStart, end = fsPadEnd)
                        .graphicsLayer {
                        val tx = tiltX?.value ?: 0f
                        val ty = tiltY?.value ?: 0f
                        rotationX = tx * 0.38f
                        rotationY = ty * 0.38f
                        cameraDistance = 9f * density
                        translationX = ty * 1.15f
                        translationY = -tx * 1.15f
                    }, contentAlignment = Alignment.Center) {
                    if (fsDarkAlpha.value > 0.001f) {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = fsDarkAlpha.value)))
                    }
                    fsExiting?.let { (exIdx, exText) ->
                        key("fsexit$exIdx") {
                            PvLyricLine(
                                bold = bold,
                                text = exText,
                                baseSeed = Math.floorMod(exIdx * 31 + exText.hashCode(), 997),
                                fontFamily = fontFamily,
                                accentColor = accentColor,
                                screenWidthDp = fsContentWidth,
                                bigText = true,
                                lineDurationMs = fsLines.getOrNull(exIdx + 1)?.let { it.timeMs - fsLines[exIdx].timeMs } ?: Long.MAX_VALUE,
                                startsInParen = pvStartsInParen(fsLines, exIdx),
                                partsEntry = partsEntry,
                                enFontFamily = enFontFamily,
                                camFlow = fsCurrent?.let { fsCamFlowFor(it.first, it.second) } ?: fsCamFlowFor(exIdx + 1, fsLines.getOrNull(exIdx + 1)?.text ?: ""),
                                tilt3d = pvTilt3d, fontScale = pvFontScale, baseColor = pvBaseColor, songTitle = title,
                                exiting = true,
                                effectKind = Math.floorMod(Math.floorMod(exIdx * 31 + exText.hashCode(), 997), 8),
                                modifier = Modifier
                            )
                        }
                    }
                    if (fsChorusIndex >= 0 && fsChorusIndex != fsIndex && fsDisplayIndex != -2) {
                        val chLine = fsLines[fsChorusIndex]
                        key("fschorus$fsChorusIndex") {
                            PvLyricLine(
                                bold = bold,
                                text = chLine.text,
                                baseSeed = Math.floorMod(fsChorusIndex * 31 + chLine.text.hashCode(), 997),
                                fontFamily = fontFamily,
                                accentColor = subColor,
                                screenWidthDp = fsContentWidth,
                                bigText = true,
                                lineDurationMs = (lyricLineEndMs(fsLines, fsChorusIndex) - lyricLineStartMs(chLine)).coerceAtLeast(1L),
                                startsInParen = pvStartsInParen(fsLines, fsChorusIndex),
                                partsEntry = partsEntry,
                                enFontFamily = enFontFamily,
                                camFlow = fsCamFlowFor(fsChorusIndex, chLine.text),
                                tilt3d = pvTilt3d, fontScale = pvFontScale, baseColor = pvBaseColor, songTitle = title,
                                exiting = false,
                                words = chLine.words,
                                lineStartMs = lyricLineStartMs(chLine),
                                positionMs = fsPos,
                                isPlaying = isPlaying,
                                effectKind = Math.floorMod(Math.floorMod(fsChorusIndex * 31 + chLine.text.hashCode(), 997), 8),
                                modifier = Modifier.offset(y = 120.dp)
                            )
                        }
                    }
                    fsCurrent?.let { (curIdx, curText) ->
                        key("fscur$curIdx") {
                            PvLyricLine(
                                bold = bold,
                                text = curText,
                                baseSeed = Math.floorMod(curIdx * 31 + curText.hashCode(), 997),
                                fontFamily = fontFamily,
                                accentColor = accentColor,
                                screenWidthDp = fsContentWidth,
                                bigText = true,
                                lineDurationMs = fsLines.getOrNull(curIdx + 1)?.let { it.timeMs - fsLines[curIdx].timeMs } ?: Long.MAX_VALUE,
                                startsInParen = pvStartsInParen(fsLines, curIdx),
                                partsEntry = partsEntry,
                                enFontFamily = enFontFamily,
                                camFlow = fsCamFlowFor(curIdx, curText),
                                tilt3d = pvTilt3d, fontScale = pvFontScale, baseColor = pvBaseColor, songTitle = title,
                                exiting = false,
                                words = fsLines[curIdx].words,
                                lineStartMs = fsLines[curIdx].words.firstOrNull()?.startMs ?: fsLines[curIdx].timeMs, // M613
                                positionMs = fsPos,
                                isPlaying = isPlaying,
                                effectKind = Math.floorMod(Math.floorMod(curIdx * 31 + curText.hashCode(), 997), 8),
                                modifier = Modifier
                            )
                        }
                    }
                }
                if (fsDisplayIndex == -2) {
                    // 間奏アートの線は画面の両端まで伸ばす（M418。左右の余白で止めない）
                    if (pvInterludeArt) PvInterludeArt(accentColor = accentColor, modifier = Modifier.fillMaxSize().padding(top = 60.dp, bottom = 60.dp), isPlaying = isPlaying)
                    // 前奏区間はタイトルコールを重ねる（M418）: 曲名は通常のPV行と同じ
                    // 文字バラバラアニメで出し、アーティスト名と英題は下に小さくフェードで出す
                    if (fsTitleCall && title.isNotBlank()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(start = fsPadStart + 60.dp, end = fsPadEnd + 60.dp, top = 60.dp, bottom = 60.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            PvLyricLine(
                                bold = bold,
                                text = splitTitleParen(title).first,
                                baseSeed = Math.floorMod(title.hashCode(), 997),
                                fontFamily = fontFamily,
                                accentColor = accentColor,
                                screenWidthDp = fsContentWidth,
                                bigText = true,
                                singleLine = true,
                                titleCallSplit = true,
                                exiting = fsTitleExiting,
                                effectKind = Math.floorMod(Math.floorMod(title.hashCode(), 997), 8),
                                lineDurationMs = fsIntroEndMs,
                                lineStartMs = 0L,
                                positionMs = fsPos,
                                isPlaying = isPlaying,
                                enFontFamily = enFontFamily,
                                camFlow = Math.floorMod(Math.floorMod(title.hashCode(), 997), 7),
                                tilt3d = pvTilt3d, fontScale = pvFontScale, baseColor = pvBaseColor, songTitle = "",
                                modifier = Modifier
                            )
                            if (splitTitleParen(title).second.isNotBlank()) {
                                Text(text = splitTitleParen(title).second, color = Color.White.copy(alpha = 0.9f), fontSize = 28.sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (artist.isNotBlank() || subTitle.isNotBlank()) {
                                Column(
                                    modifier = Modifier.graphicsLayer { alpha = fsCallSubAlpha.value },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (artist.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(text = artist, color = Color.White.copy(alpha = 0.75f), fontSize = 20.sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (subTitle.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(text = subTitle, color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                    val fsSkipTarget = (if (fsInCreditZone || fsIntroZone) fsLines.getOrNull(fsCreditCount) else fsNextLine)?.let { (it.timeMs - lyricOffsetMs - 300L).coerceAtLeast(0L) }
                    val fsSkipLabel = if ((fsInCreditZone || fsIntroZone) && fsCreditCount > 0) "クレジットをスキップ▷" else if (fsCurLine == null || fsIntroZone) "前奏をスキップ▷" else "間奏をスキップ▷"
                    if (fsSkipTarget != null) {
                        Box(Modifier.fillMaxSize().padding(start = fsPadStart, end = fsPadEnd + 20.dp, bottom = 24.dp).zIndex(999f), contentAlignment = Alignment.BottomEnd) {
                            PvSkipInterludeText(fsSkipLabel, fontFamily) { onSeek(fsSkipTarget) }
                        }
                    } else if (fsCurLine != null) {
                        Box(Modifier.fillMaxSize().padding(start = fsPadStart, end = fsPadEnd + 20.dp, bottom = 24.dp).zIndex(999f), contentAlignment = Alignment.BottomEnd) {
                            PvSkipInterludeText("次の曲へ▷", fontFamily) { onNextTrack() }
                        }
                    }
                }
                fsCurrent?.let { (_, curText) ->
                    val ambKind = when {
                        AMBIENT_WORDS.any { (w, _) -> curText.contains(w) } -> AMBIENT_WORDS.first { (w, _) -> curText.contains(w) }.second
                        else -> -1
                    }
                    if (ambKind >= 0) PvAmbientEffect(kind = ambKind, modifier = Modifier.fillMaxSize())
                }
            }
        } else {
            // 曲名・アーティスト・アルバムと一緒に歌詞（1行 or 複数行）を横画面レイアウトで
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = LocalTextStyle.current.copy(shadow = Shadow(color = accentColor.copy(alpha = 0.7f), blurRadius = 16f))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" ・ "),
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(30.dp))
                    if (displayMode == "multi") {
                        val prevText = if (fsIndex > 0) fsLines.getOrNull(fsIndex - 1)?.text ?: "" else ""
                        val curText = if (fsInterlude) "♪" else (fsCurLine?.text ?: "")
                        val nextText = fsNextLine?.text ?: ""
                        if (prevText.isNotEmpty()) {
                            Text(lyricMixedFontText(prevText, enFontFamily), color = Color.White.copy(alpha = 0.45f), fontSize = fitFontSizeSp(prevText, 18f, fsWidth - 80f).sp, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily))
                            Spacer(Modifier.height(14.dp))
                        }
                        if (curText.isNotEmpty()) {
                            val fsCurK = fsCurLine
                            if (!fsInterlude && fsCurK != null) {
                                KaraokeLyricText(
                                    line = fsCurK,
                                    lineEndMs = lyricLineEndMs(fsLines, fsIndex),
                                    positionMs = fsPos,
                                    sungColor = lyricSungColor(fsCurK, accentColor, subColor, thirdColor),
                                    baseColor = Color.White,
                                    fontSize = fitFontSizeSp(curText, 30f, fsWidth - 108f).sp,
                                    fontWeight = lyricWeight,
                                    fontFamily = fontFamily,
                                    enFontFamily = enFontFamily,
                                    letterSpacing = 3.sp,
                                    shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 18f),
                                    sungUnderlay = karaokeUnderlay,
                                    underlayHaloDp = underlayHaloDp,
                                    modifier = Modifier.padding(start = 28.dp)
                                )
                            } else {
                                Text(
                                    lyricMixedFontText(curText, enFontFamily),
                                    color = Color.White,
                                    fontSize = fitFontSizeSp(curText, 30f, fsWidth - 108f).sp,
                                    fontWeight = lyricWeight,
                                    letterSpacing = 3.sp,
                                    maxLines = 1,
                                    style = LocalTextStyle.current.copy(
                                        fontFamily = fontFamily,
                                        shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 18f)
                                    ),
                                    modifier = Modifier.padding(start = 28.dp)
                                )
                            }
                        }
                        // M669: 重なっているバックコーラスは現在行の下に第2色で同時表示
                        if (!fsInterlude && fsChorusIndex >= 0 && fsChorusIndex != fsIndex) {
                            val chLine = fsLines[fsChorusIndex]
                            Spacer(Modifier.height(10.dp))
                            KaraokeLyricText(
                                line = chLine,
                                lineEndMs = lyricLineEndMs(fsLines, fsChorusIndex),
                                positionMs = fsPos,
                                sungColor = lyricSungColor(chLine, accentColor, subColor, thirdColor),
                                baseColor = Color.White,
                                fontSize = fitFontSizeSp(chLine.text, 30f, fsWidth - 108f).sp,
                                fontWeight = lyricWeight,
                                fontFamily = fontFamily,
                                enFontFamily = enFontFamily,
                                letterSpacing = 3.sp,
                                shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 18f),
                                sungUnderlay = karaokeUnderlay,
                                underlayHaloDp = underlayHaloDp,
                                modifier = Modifier.padding(start = 28.dp)
                            )
                        }
                        if (nextText.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Text(lyricMixedFontText(nextText, enFontFamily), color = Color.White.copy(alpha = 0.45f), fontSize = fitFontSizeSp(nextText, 18f, fsWidth - 136f).sp, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 56.dp))
                        }
                    } else {
                        val lineText = if (fsIndex < 0) "" else if (fsInterlude) "♪" else (fsCurLine?.text ?: "")
                        if (lineText.isNotEmpty()) {
                            val fsCurK2 = fsCurLine
                            if (!fsInterlude && fsCurK2 != null) {
                                KaraokeLyricText(
                                    line = fsCurK2,
                                    lineEndMs = lyricLineEndMs(fsLines, fsIndex),
                                    positionMs = fsPos,
                                    sungColor = lyricSungColor(fsCurK2, accentColor, subColor, thirdColor),
                                    baseColor = Color.White,
                                    fontSize = fitFontSizeSp(lineText, 26f, fsWidth - 80f).sp,
                                    fontWeight = lyricWeight,
                                    fontFamily = fontFamily,
                                    enFontFamily = enFontFamily,
                                    letterSpacing = 2.sp,
                                    shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 18f),
                                    sungUnderlay = karaokeUnderlay,
                                    underlayHaloDp = underlayHaloDp
                                )
                            } else {
                                Text(
                                    lyricMixedFontText(lineText, enFontFamily),
                                    color = Color.White,
                                    fontSize = fitFontSizeSp(lineText, 26f, fsWidth - 80f).sp,
                                    fontWeight = lyricWeight,
                                    letterSpacing = 2.sp,
                                    maxLines = 1,
                                    style = LocalTextStyle.current.copy(
                                        fontFamily = fontFamily,
                                        shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 18f)
                                    )
                                )
                            }
                        }
                        // M669: 重なっているバックコーラスは下に第2色で同時表示
                        if (!fsInterlude && fsChorusIndex >= 0 && fsChorusIndex != fsIndex) {
                            val chLine = fsLines[fsChorusIndex]
                            Spacer(Modifier.height(10.dp))
                            KaraokeLyricText(
                                line = chLine,
                                lineEndMs = lyricLineEndMs(fsLines, fsChorusIndex),
                                positionMs = fsPos,
                                sungColor = lyricSungColor(chLine, accentColor, subColor, thirdColor),
                                baseColor = Color.White,
                                fontSize = fitFontSizeSp(chLine.text, 26f, fsWidth - 80f).sp,
                                fontWeight = lyricWeight,
                                fontFamily = fontFamily,
                                enFontFamily = enFontFamily,
                                letterSpacing = 2.sp,
                                shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 18f),
                                sungUnderlay = karaokeUnderlay,
                                underlayHaloDp = underlayHaloDp
                            )
                        }
                    }
                }
            }
        }
        }
        // 終了ボタン: もう一度押すと縦画面に戻る。
        // 横画面では右端にナビゲーションバーが出るため、その幅の分だけ左へ逃がす
        if (showExitButton) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(top = 18.dp, end = 22.dp)
                .size(44.dp)
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(
                icon = LucideMinimize,
                size = 26.dp,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
        }
    }
}

/** カラオケテロップの1スロット分: 歌う行はワイプ表示、待機行は予告表示、空なら何も出さない（両スロット空のときだけ♪） */
@Composable
private fun KaraokeTelopSlot(
    line: LyricLine?,
    isCurrent: Boolean,
    alignEnd: Boolean,
    showPlaceholder: Boolean,
    positionMs: Long,
    fontFamily: FontFamily?,
    enFontFamily: FontFamily?,
    accentColor: Color,
    subColor: Color,
    thirdColor: Color,
    accentGlow: Boolean,
    underlayHaloDp: Float,
    widthDp: Float,
    lineEndMs: Long = -1L,
    maxLines: Int = 1
) {
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
        contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        when {
            line == null -> {
                if (showPlaceholder) {
                    Text(
                        text = "♪",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        style = LocalTextStyle.current.copy(fontFamily = fontFamily)
                    )
                }
            }
            else -> {
                // 現在行と待機行で呼び出しを分けない（M484）: 分けると役割が替わるたびに
                // 部品が作り直され、ワイプの時計がリセットされて点滅・逆行して見える。
                // 待機行にも歌唱行と同じ輪郭の下敷きを付ける（M414）
                KaraokeLyricText(
                    line = line,
                    lineEndMs = if (isCurrent) lineEndMs else -1L,
                    positionMs = positionMs,
                    // M669: コーラス行は第2色で塗る（薄くはしない）
                    sungColor = lyricSungColor(line, accentColor, subColor, thirdColor),
                    baseColor = if (isCurrent) Color.White else Color.White.copy(alpha = 0.85f),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    enFontFamily = enFontFamily,
                    letterSpacing = 1.0.sp,
                    maxLines = maxLines,
                    textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
                    shadow = null,
                    sungUnderlay = isCurrent,
                    unsungOutline = true,
                    underlayHaloDp = underlayHaloDp
                )
            }
        }
    }
}

/** カラオケモードのテロップ表示: 画面中央に2行を大きく出す。上=左揃え・下=右揃えの固定スロットへ行番号の偶奇で交互に入れ、歌う行はワイプで歌唱色、待機行は予告表示にする */


@Composable
fun KaraokeTelopOverlay(
    lines: List<LyricLine>,
    positionMs: Long,
    lyricOffsetMs: Long,
    fontFamily: FontFamily?,
    enFontFamily: FontFamily? = null,
    lyricWeight: FontWeight,
    accentColor: Color,
    subColor: Color = accentColor,
    thirdColor: Color = accentColor,
    accentGlow: Boolean = false,
    karaokeUnderlay: Boolean = true,
    underlayHaloDp: Float = 0.75f,
    artwork: Bitmap? = null,
    title: String = "",
    artist: String = "",
    // タイトルコール用の英題（M438。PVのタイトルコールと共通化したため、PVと同じく下に小さく出す）
    subTitle: String = "",
    // 自前の共通ヘッダー用（M415。土台ページのヘッダーが歌詞表示中は隠れるため、テロップ側で描く）
    album: String = "",
    isFavorite: Boolean = false,
    onFavoriteClick: () -> Unit = {},
    topPaddingDp: Dp = 0.dp,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    landscapeMode: Boolean = false,
    onToggleLandscape: () -> Unit = {},
    crt43Mode: Boolean = false,
    onToggleCrt43: () -> Unit = {},
    onClose: () -> Unit,
    showControls: Boolean = false,
    vocalCancelLevel: Float = 0.7f,
    onVocalCancelLevelChange: (Float) -> Unit = {},
    vocalCancelWidth: Float = 0f,
    onVocalCancelWidthChange: (Float) -> Unit = {},
    vocalCancelHighCut: Float = 0.25f,
    onVocalCancelHighCutChange: (Float) -> Unit = {},
    interludeBypass: Boolean = false,
    interludeArtEnabled: Boolean = true,
    isPlaying: Boolean = true,
    onToggleInterludeBypass: () -> Unit = {},
    vocalCancelEnabled: Boolean = true,
    onToggleVocalCancel: () -> Unit = {},
    vocalCancelMidBoost: Float = 0.5f,
    onVocalCancelMidBoostChange: (Float) -> Unit = {},
    vocalBandLowHz: Float = 300f,
    vocalBandHighHz: Float = 3400f,
    onVocalBandChange: (Float, Float) -> Unit = { _, _ -> },
    onOpenKaraokeSettings: () -> Unit = {},
    keySemitones: Int = 0,
    onKeySemitonesChange: (Int) -> Unit = {},
    controlsEnabled: Boolean = true,
    speed: Float = 1.0f,
    onSpeedChange: (Float) -> Unit = {}
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        FuriganaEditHost()
        // 横画面も標準と同じレイアウトに統一する（M415）: 上部に共通ヘッダー、下に歌詞、右端にボタン列
        val isLandscape = maxWidth > maxHeight
        // 暗幕は敷かない（M407: テロップも歌詞ページの明るさに揃える）
        // 横画面の操作ポップアップの開閉（M415。回転で状態がずれないよう無条件に持つ）
        var telopOptionsOpen by remember { mutableStateOf(false) }
        // ヘッダーはテロップ側が共通ヘッダーで描く（M415。土台ページのヘッダーは歌詞表示中は隠れる。
        // M255 で消したテロップ独自表示とは別物で、共通部品そのものを使う）
        if (showControls && title.isNotBlank()) {
            SongInfoHeader(
                info = SongHeaderInfo(
                    key = "karaoke:" + title + "|" + artist,
                    artwork = artwork,
                    title = title,
                    artist = artist,
                    album = album
                ),
                isFavorite = isFavorite,
                accentGlow = accentGlow,
                onFavoriteClick = onFavoriteClick,
                status = SongHeaderStatus.NOW_PLAYING,
                accentColor = accentColor,
                modifier = Modifier.align(Alignment.TopStart)
                    .then(if (isLandscape && !isFullscreen) Modifier.fillMaxWidth(0.36f) else Modifier.fillMaxWidth())
                    .zIndex(96f)
                    .padding(start = if (isLandscape && !isFullscreen) 20.dp else 28.dp, top = topPaddingDp + if (isLandscape) 16.dp else 48.dp, end = if (isLandscape && !isFullscreen) 8.dp else 56.dp)
            )
        }
        // 操作系（キー／スピード／ボーカルキャンセル）の本体（M415）。
        // 縦画面は画面下部に常駐させ、横画面は左下ボタンからのポップアップと共用する。
        // 外部アプリ再生中はグレーアウトして操作不可にし、注意書きを上に被せる（トーストは使わない）
        val telopControlsContent: @Composable ColumnScope.() -> Unit = {
                if (!controlsEnabled) {
                    Text(
                        text = "外部アプリの再生中は使用できません",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                        style = LocalTextStyle.current.copy(fontFamily = fontFamily),
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp)
                    )
                }
                Column(modifier = if (controlsEnabled) Modifier else Modifier.graphicsLayer { alpha = 0.45f }) {
                    // M325: 音質ページのカラオケカテゴリと共通部品（追加・変更は両方に反映される）
                    KaraokeCategoryControls(
                        vocalCancelEnabled = vocalCancelEnabled && controlsEnabled,
                        onToggleVocalCancel = onToggleVocalCancel,
                        vocalCancelLevel = vocalCancelLevel,
                        onVocalCancelLevelChange = onVocalCancelLevelChange,
                        vocalCancelWidth = vocalCancelWidth,
                        onVocalCancelWidthChange = onVocalCancelWidthChange,
                        vocalCancelHighCut = vocalCancelHighCut,
                        onVocalCancelHighCutChange = onVocalCancelHighCutChange,
                        interludeBypass = interludeBypass,
                        onToggleInterludeBypass = onToggleInterludeBypass,
                        vocalCancelMidBoost = vocalCancelMidBoost,
                        compact = true,
                        onOpenDetailSettings = onOpenKaraokeSettings,
                        onVocalCancelMidBoostChange = onVocalCancelMidBoostChange,
                        vocalBandLowHz = vocalBandLowHz,
                        vocalBandHighHz = vocalBandHighHz,
                        onVocalBandChange = onVocalBandChange,
                        keySemitones = keySemitones,
                        playbackSpeed = speed,
                        bitPerfectEnabled = !controlsEnabled,
                        accentColor = accentColor,
                        onKeyMinus = { onKeySemitonesChange((keySemitones - 1).coerceIn(-6, 6)) },
                        onKeyPlus = { onKeySemitonesChange((keySemitones + 1).coerceIn(-6, 6)) },
                        onSpeedMinus = { onSpeedChange((Math.round((speed - 0.05f) * 100) / 100f).coerceIn(0.5f, 1.5f)) },
                        onSpeedPlus = { onSpeedChange((Math.round((speed + 0.05f) * 100) / 100f).coerceIn(0.5f, 1.5f)) }
                    )
                }
        }
        if (showControls) {
            if (isLandscape) {
                // 横画面（M415）: 操作系は常駐させず、左下のボタンからポップアップで開く
                Box(
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 42.dp)
                        .zIndex(96f).size(52.dp).pressScale()
                        .clickable { telopOptionsOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    LucideIcon(LucideSlidersHorizontal, size = 26.dp, color = Color.White.copy(alpha = 0.85f))
                }
                if (telopOptionsOpen) {
                    BlurDialog(onDismissRequest = { telopOptionsOpen = false }) {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            telopControlsContent()
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, bottom = 196.dp)
                ) {
                    telopControlsContent()
                }
            }
        }
        if (isLandscape) {
            // 横画面: 標準と同じ右端のボタン列（縦中央）に置き、ナビゲーションバーの分だけ左へ逃がす
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 22.dp)
                    .zIndex(95f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier.size(44.dp).pressScale().clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    LucideIcon(LucideX, size = 26.dp, color = Color.White.copy(alpha = 0.8f))
                }
                Box(
                    modifier = Modifier.size(44.dp).pressScale().clickable { onToggleFullscreen() },
                    contentAlignment = Alignment.Center
                ) {
                    LucideIcon(if (isFullscreen) LucideMinimize else LucideMaximize, size = 24.dp, color = Color.White.copy(alpha = 0.8f))
                }
                Box(
                    modifier = Modifier.size(44.dp).pressScale().clickable { onToggleLandscape() },
                    contentAlignment = Alignment.Center
                ) {
                    LucideIcon(LucideSmartphoneLandscape, size = 24.dp, color = if (landscapeMode) accentColor else Color.White.copy(alpha = 0.8f))
                }
                // ブラウン管最適化（4:3）: 横画面のときだけ出す（M688）
                Box(
                    modifier = Modifier.size(44.dp).pressScale().clickable { onToggleCrt43() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "4:3", color = if (crt43Mode) accentColor else Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
        // フルスクリーン（横画面）切り替え: ✕の下
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = topPaddingDp + 100.dp, end = 22.dp)
                .size(44.dp)
                .zIndex(95f)
                .pressScale()
                .clickable { onToggleFullscreen() },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(if (isFullscreen) LucideMinimize else LucideMaximize, size = 24.dp, color = Color.White.copy(alpha = 0.8f))
        }
        // 横画面切り替え: フルスクリーンの下（M411。カラオケ中はクロームのボタン列が出ないため、テロップ側にも置く）
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = topPaddingDp + 152.dp, end = 22.dp)
                .size(44.dp)
                .zIndex(95f)
                .pressScale()
                .clickable { onToggleLandscape() },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(LucideSmartphoneLandscape, size = 24.dp, color = if (landscapeMode) accentColor else Color.White.copy(alpha = 0.8f))
        }
        // 閉じる
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = topPaddingDp + 48.dp, end = 22.dp)
                .size(44.dp)
                .zIndex(95f)
                .pressScale()
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(LucideX, size = 26.dp, color = Color.White.copy(alpha = 0.8f))
        }
        }
        // テロップ2行（画面中央）: 上スロット=左揃え、下スロット=右揃えの固定配置で、
        // 歌詞を行番号の偶奇で交互に入れる（下が歌い始めたら上には次の行が出る、カラオケ機式）
        val pos = positionMs + lyricOffsetMs
        // M588: 行の開始は最初の単語の時刻を基本にし、単語データが無い行だけ行時刻を使う
        fun karaokeLineStartMs(line: LyricLine): Long = line.words.firstOrNull()?.startMs ?: line.timeMs
        val curIdx = if (isUntimedLines(lines)) -1 else lines.indexOfLast {
            karaokeLineStartMs(it) <= pos
        }
        val curLine = lines.getOrNull(curIdx)
        val nextLine = lines.getOrNull(curIdx + 1)
        // M683: 横画面2カラムではテロップは右64%の中。没入では全画面
        val karaokeTwoColumn = isLandscape && !isFullscreen
        val widthDp = if (karaokeTwoColumn) maxWidth.value * 0.64f - 128f else if (isLandscape) maxWidth.value - 128f else maxWidth.value
        // M669: メインとバックコーラスが重なったら、上下スロットに両方を入れて同時に塗る
        val telopMainIdx = if (isUntimedLines(lines)) -1 else lines.indexOfLast { !it.chorus && lyricLineStartMs(it) <= pos }
        val telopChorusIdx = if (isUntimedLines(lines)) -1 else lines.indices.lastOrNull {
            lines[it].chorus && isLyricLineActive(lines, it, pos)
        } ?: -1
        val telopDual = telopMainIdx >= 0 && telopChorusIdx >= 0 &&
            isLyricLineActive(lines, telopMainIdx, pos)
        val topLine: LyricLine?
        val bottomLine: LyricLine?
        val topIdx: Int
        val bottomIdx: Int
        when {
            telopDual && telopMainIdx % 2 == 0 -> {
                topLine = lines[telopMainIdx]; topIdx = telopMainIdx
                bottomLine = lines[telopChorusIdx]; bottomIdx = telopChorusIdx
            }
            telopDual -> {
                topLine = lines[telopChorusIdx]; topIdx = telopChorusIdx
                bottomLine = lines[telopMainIdx]; bottomIdx = telopMainIdx
            }
            curLine == null -> { topLine = nextLine; topIdx = curIdx + 1; bottomLine = null; bottomIdx = -1 }
            curIdx % 2 == 0 -> { topLine = curLine; topIdx = curIdx; bottomLine = nextLine; bottomIdx = curIdx + 1 }
            else -> { topLine = nextLine; topIdx = curIdx + 1; bottomLine = curLine; bottomIdx = curIdx }
        }
        fun telopSlotCurrent(idx: Int): Boolean =
            idx >= 0 && (idx == curIdx || (telopDual && (idx == telopMainIdx || idx == telopChorusIdx)))
        // 間奏アート（M469）: 間奏の判定はPVと同じ（行間が平均+10秒を超え、前の行から10秒経過）。
        // ただしカラオケは、次の行の5秒前で間奏を抜けてテロップに戻る（歌い出しに備えるため）
        val karaokeInterludeThreshold = remember(lines) { lyricInterludeThresholdMs(lines) }
        val inKaraokeInterlude = interludeArtEnabled && when {
            curLine == null -> nextLine != null && nextLine.timeMs > 5000L && pos >= 5000L
            isNoteOnlyLyricLine(curLine.text) -> true
            nextLine != null -> (karaokeLineStartMs(nextLine) - karaokeLineStartMs(curLine)) > karaokeInterludeThreshold && (pos - karaokeLineStartMs(curLine)) > 10000L
            else -> false
        } && !(nextLine != null && karaokeLineStartMs(nextLine) - pos <= 5000L)
        // タイトルコール（M421）: 前奏区間（最初のクレジットでない行まで・2秒以上ある場合）だけ、
        // 約5秒を上限に表示する。表示中はスロットを隠す
        val telopCreditCount = remember(lines, title) { pvLeadingCreditCount(lines, title) }
        val telopIntroEndMs = remember(lines, telopCreditCount) { lines.getOrNull(telopCreditCount)?.timeMs ?: 0L }
        val telopTitleActive = telopIntroEndMs >= 2000L && pos < telopIntroEndMs && pos < 5000L
        var telopCallShown by remember { mutableStateOf(false) }
        var telopCallExiting by remember { mutableStateOf(false) }
        LaunchedEffect(telopTitleActive) {
            if (telopTitleActive) {
                telopCallExiting = false
                telopCallShown = true
            } else if (telopCallShown) {
                telopCallExiting = true
                delay(550)
                telopCallShown = false
                telopCallExiting = false
            }
        }
        val telopCallAlpha = remember { Animatable(0f) }
        LaunchedEffect(telopCallShown, telopCallExiting) {
            telopCallAlpha.animateTo(if (telopCallShown && !telopCallExiting) 1f else 0f, animationSpec = tween(500))
        }
        val telopStageWidthDp = maxWidth.value
        if (telopCallShown && title.isNotBlank()) {
            // タイトルコールは PV と同じものを使う（M438）: 曲名は通常のPV行と同じ文字バラバラアニメで出し、
            // アーティスト名と英題は下に小さくフェードで出す。旧カラオケ専用の中央タイトル＋右下クレジットは廃止
            Column(
                modifier = Modifier.align(Alignment.Center).fillMaxWidth()
                    .padding(start = if (karaokeTwoColumn) (maxWidth.value * 0.36f + 24f).dp else 32.dp, end = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PvLyricLine(
                    bold = true,
                    text = splitTitleParen(title).first,
                    baseSeed = Math.floorMod(title.hashCode(), 997),
                    fontFamily = fontFamily,
                    accentColor = accentColor,
                    screenWidthDp = if (karaokeTwoColumn) telopStageWidthDp * 0.64f else telopStageWidthDp,
                    bigText = true,
                    singleLine = true,
                    titleCallSplit = true,
                    exiting = telopCallExiting,
                    effectKind = Math.floorMod(Math.floorMod(title.hashCode(), 997), 8),
                    lineDurationMs = telopIntroEndMs,
                    lineStartMs = 0L,
                    positionMs = pos,
                    isPlaying = isPlaying,
                    enFontFamily = enFontFamily,
                    camFlow = Math.floorMod(Math.floorMod(title.hashCode(), 997), 7),
                    tilt3d = false, fontScale = 1f, baseColor = Color.White, songTitle = "",
                    modifier = Modifier
                )
                if (splitTitleParen(title).second.isNotBlank()) {
                    Text(text = splitTitleParen(title).second, color = Color.White.copy(alpha = 0.9f), fontSize = 24.sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (artist.isNotBlank() || subTitle.isNotBlank()) {
                    Column(
                        modifier = Modifier.graphicsLayer { alpha = telopCallAlpha.value },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (artist.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = artist, color = Color.White.copy(alpha = 0.75f), fontSize = 16.sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (subTitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = subTitle, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontFamily = fontFamily, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (inKaraokeInterlude) {
            PvInterludeArt(
                accentColor = accentColor,
                modifier = Modifier.align(Alignment.Center).fillMaxWidth()
                    .padding(start = if (karaokeTwoColumn) (maxWidth.value * 0.36f + 24f).dp else 32.dp, end = 32.dp).height(230.dp),
                isPlaying = isPlaying
            )
        }
        // テロップの行数配分（M483）: 文字サイズは30sp固定にし、長い行は縮小せず折り返す。
        // 上下2スロット合計で最大4行に収め、今歌っているスロットを優先して行数を配る
        val telopMeasurer = rememberTextMeasurer()
        val telopDensity = LocalDensity.current
        val telopStyle = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily, letterSpacing = 1.0.sp)
        fun telopNeedLines(line: LyricLine?): Int {
            if (line == null) return 0
            val maxPx = with(telopDensity) { ((widthDp - 48f).coerceAtLeast(40f)).dp.roundToPx() }
            val counted = try {
                telopMeasurer.measure(lyricMixedFontText(line.text, enFontFamily), telopStyle, constraints = Constraints(maxWidth = maxPx)).lineCount
            } catch (e: Exception) {
                1
            }
            return counted.coerceIn(1, 3)
        }
        val topNeed = telopNeedLines(topLine)
        val bottomNeed = telopNeedLines(bottomLine)
        val topIsCurrentTelop = telopSlotCurrent(topIdx)
        val curNeedTelop = if (topIsCurrentTelop) topNeed else bottomNeed
        val otherNeedTelop = if (topIsCurrentTelop) bottomNeed else topNeed
        val curAllocTelop = if (curNeedTelop == 0) 0 else minOf(curNeedTelop, 4 - if (otherNeedTelop > 0) 1 else 0).coerceAtLeast(1)
        val otherAllocTelop = minOf(otherNeedTelop, 4 - curAllocTelop)
        val topMaxLines = (if (topIsCurrentTelop) curAllocTelop else otherAllocTelop).coerceAtLeast(1)
        val bottomMaxLines = (if (topIsCurrentTelop) otherAllocTelop else curAllocTelop).coerceAtLeast(1)
        Column(
            modifier = (if (isLandscape) {
                // M683: 横画面2カラムでは右カラムにテロップ。没入では全幅（右ボタン列分だけ空ける）
                Modifier
                    .align(if (isFullscreen) Alignment.BottomStart else Alignment.CenterStart)
                    .fillMaxWidth()
                    .padding(start = if (karaokeTwoColumn) (maxWidth.value * 0.36f + 24f).dp else (maxWidth.value * 0.10f).dp, end = if (karaokeTwoColumn) 96.dp else (maxWidth.value * 0.10f + 64f).dp, bottom = if (karaokeTwoColumn) 0.dp else if (isFullscreen) 40.dp else 96.dp)
            } else {
                // 縦画面（M483）: 操作パネル表示時は下に余白を取り、テロップの中心を上へ逃がす
                // （折り返して背が伸びても下のパネルに被らないように）
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = if (showControls) 96.dp else 0.dp)
            }).graphicsLayer { alpha = if ((telopCallShown && !telopCallExiting) || inKaraokeInterlude) 0f else 1f }
        ) {
            KaraokeTelopSlot(
                line = topLine,
                lineEndMs = if (telopSlotCurrent(topIdx)) lyricLineEndMs(lines, topIdx) else -1L,
                isCurrent = telopSlotCurrent(topIdx),
                alignEnd = false,
                showPlaceholder = topLine == null && bottomLine == null,
                positionMs = pos,
                fontFamily = fontFamily,
                enFontFamily = enFontFamily,
                accentColor = accentColor,
                subColor = subColor,
                thirdColor = thirdColor,
                accentGlow = accentGlow,
                underlayHaloDp = underlayHaloDp,
                widthDp = widthDp,
                maxLines = topMaxLines
            )
            Spacer(modifier = Modifier.height(14.dp))
            KaraokeTelopSlot(
                line = bottomLine,
                lineEndMs = if (telopSlotCurrent(bottomIdx)) lyricLineEndMs(lines, bottomIdx) else -1L,
                isCurrent = telopSlotCurrent(bottomIdx),
                alignEnd = true,
                showPlaceholder = false,
                positionMs = pos,
                fontFamily = fontFamily,
                enFontFamily = enFontFamily,
                accentColor = accentColor,
                subColor = subColor,
                thirdColor = thirdColor,
                accentGlow = accentGlow,
                underlayHaloDp = underlayHaloDp,
                widthDp = widthDp,
                maxLines = bottomMaxLines
            )
        }
    }
}
