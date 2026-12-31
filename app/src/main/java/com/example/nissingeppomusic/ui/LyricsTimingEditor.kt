package com.example.nissingeppomusic.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.data.LyricWord
import com.example.nissingeppomusic.data.LyricsManager
import com.example.nissingeppomusic.data.YomiEstimator
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.BlurDialogTitle
import com.example.nissingeppomusic.ui.components.LucideAudioWaveform
import com.example.nissingeppomusic.ui.components.LucideCheck
import com.example.nissingeppomusic.ui.components.LucideFileText
import com.example.nissingeppomusic.ui.components.LucideListOrdered
import com.example.nissingeppomusic.ui.components.LucideTimer
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucidePlay
import com.example.nissingeppomusic.ui.components.LucideDraw
import com.example.nissingeppomusic.ui.components.LucideRepeat
import com.example.nissingeppomusic.ui.components.LucideSkipBack
import com.example.nissingeppomusic.ui.components.LucideBan
import com.example.nissingeppomusic.ui.components.LucideCaptions
import com.example.nissingeppomusic.ui.components.LucideChevronDown
import com.example.nissingeppomusic.ui.components.LucideChevronLeft
import com.example.nissingeppomusic.ui.components.LucideChevronRight
import com.example.nissingeppomusic.ui.components.LucideChevronUp
import com.example.nissingeppomusic.ui.components.LucideMinus
import com.example.nissingeppomusic.ui.components.LucideMusic
import com.example.nissingeppomusic.ui.components.LucidePlus
import com.example.nissingeppomusic.ui.components.LucideScissors
import com.example.nissingeppomusic.ui.components.LucideSlidersHorizontal
import com.example.nissingeppomusic.ui.components.LucideTrash
import com.example.nissingeppomusic.ui.components.LucideUndo2
import com.example.nissingeppomusic.ui.components.LucideRedo2
import com.example.nissingeppomusic.ui.components.LucideX
import com.example.nissingeppomusic.ui.components.pressScale

/** 自動の区切り: 空白・句読点・助詞の後と、英字と日本語の境目で分ける */
private fun splitSegmentsAuto(text: String): List<String> {
    if (text.isEmpty()) return emptyList()
    // M558: 形態素解析（Kuromoji）の文節分割を優先する
    YomiEstimator.bunsetsuSegments(text)?.let { segs ->
        val cleaned = segs.filter { it.isNotBlank() }
        if (cleaned.isNotEmpty()) return cleaned
    }
    val particles = "はがをにへとやのもでからまで"
    val punct = "、。，．・！？!?：:；;）)】」』"
    val segs = mutableListOf<String>()
    val cur = StringBuilder()
    for (i in text.indices) {
        val c = text[i]
        cur.append(c)
        val next = text.getOrNull(i + 1)
        val boundary = when {
            next == null -> true
            c == ' ' || c == '　' -> true
            c in punct -> true
            c in particles && next !in particles -> true
            (c.code < 0x300) != (next.code < 0x300) && next != ' ' && next != '　' -> true
            else -> false
        }
        if (boundary) {
            segs.add(cur.toString())
            cur.clear()
        }
    }
    if (cur.isNotEmpty()) segs.add(cur.toString())
    return segs.filter { it.isNotBlank() }.ifEmpty { listOf(text) }
}

/**
 * 文字ごとの区切り（空白は直前の文字に付ける）。
 * M664: 拗音・促音・小書き仮名（ゃゅょっぁぃぅぇぉ等）は前の文字とひとまとまりにする。
 * 例: しっかり → しっ／か／り、ちょ → ちょ
 */
private fun splitSegmentsChar(text: String): List<String> {
    val smallKana = "ゃゅょャュョっッぁぃぅぇぉァィゥェォゎヮ"
    val segs = mutableListOf<String>()
    for (c in text) {
        if (segs.isNotEmpty() && (c == ' ' || c == '　' || c in smallKana)) {
            segs[segs.lastIndex] = segs.last() + c
        } else {
            segs.add(c.toString())
        }
    }
    return segs.filter { it.isNotBlank() }.ifEmpty { listOf(text) }
}

private fun formatClock(ms: Long): String {
    val s = (ms.coerceAtLeast(0L) / 1000L)
    return "%d:%02d".format(s / 60L, s % 60L)
}

@Composable
private fun EditorChip(label: String, selected: Boolean, accentColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accentColor else Color.White.copy(alpha = 0.10f))
            .pressScale()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun EditorIconButton(icon: LucideDraw, selected: Boolean, accentColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accentColor else Color.White.copy(alpha = 0.10f))
            .pressScale()
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        LucideIcon(icon, size = 18.dp, color = Color.White)
    }
}

/** M663: 1行に収まる文字サイズ（sp）。下限まで小さくしても収まらなければ折り返しに任せる */
private fun fitFontSp(text: String, maxSp: Float, minSp: Float, availDp: Float): Float {
    if (text.isEmpty()) return maxSp
    var em = 0f
    for (c in text) em += if (c.code < 0x300) 0.55f else 1f
    if (em <= 0f) return maxSp
    return (availDp / em).coerceIn(minSp, maxSp)
}

/** M663: アイコン＋小さいラベルのボタン */
@Composable
private fun EditorIconBtn(icon: LucideDraw, label: String, selected: Boolean = false, accentColor: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accentColor.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.10f))
            .pressScale()
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        LucideIcon(icon, size = 19.dp, color = Color.White.copy(alpha = if (enabled) 1f else 0.3f))
        Text(label, color = Color.White.copy(alpha = if (enabled) 0.85f else 0.3f), fontSize = 9.sp, maxLines = 1, softWrap = false)
    }
}

/** M663/M677: タップボタンの下に置く大きめボタン（歌い切った）。戻るは上部へ移した */
@Composable
private fun BigSplitButton(icon: LucideDraw, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier.height(52.dp).clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f)).pressScale().clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        LucideIcon(icon, size = 20.dp, color = Color.White)
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** M663: 歌詞表示領域の上下に置く前／次の行ボタン（▼的アイコン） */
@Composable
private fun LineNavChevron(up: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().pressScale().clickable(enabled = enabled) { onClick() }.padding(vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        LucideIcon(
            if (up) LucideChevronUp else LucideChevronDown,
            size = 26.dp,
            color = Color.White.copy(alpha = if (enabled) 0.85f else 0.2f)
        )
    }
}

/** M682: 行の両端に置く左右カーソル（◀ ▶）。上下の∧∨と合わせて十字カーソルのイメージ */
@Composable
private fun RowCursorBtn(left: Boolean, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = if (enabled) 0.22f else 0.06f))
            .pressScale().clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        LucideIcon(
            if (left) LucideChevronLeft else LucideChevronRight,
            size = 24.dp,
            color = if (enabled) color else Color.White.copy(alpha = 0.25f)
        )
    }
}

/**
 * 歌詞のタイミング作成エディタ。
 * テキスト確認 → タイミング（入る時に行同期／単語同期を選ぶ。単語だけでも可）→ プレビュー → 保存先を選んで保存。
 * 保存先はアプリ内（上書きキャッシュ）／ローカルファイル（音源と同じ場所の .lrc）／LRCLIB投稿。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LyricsTimingEditor(
    sourceLines: List<String>,
    initialData: List<LyricLine>? = null,
    positionMs: Long,
    positionProvider: (() -> Long)? = null,
    durationMs: Long,
    isPlaying: Boolean,
    isLocal: Boolean,
    playbackSpeed: Float,
    accentColor: Color,
    // M669: バックコーラスの色（第2色）
    subColor: Color = accentColor,
    fontFamily: FontFamily?,
    enFontFamily: FontFamily? = null,
    uiFontFamily: FontFamily? = null,
    lyricWeight: FontWeight,
    topPaddingDp: Dp = 0.dp,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    canSaveLocal: Boolean,
    // M669: (本家テキスト, コーラス用サブテキスト?)
    onSaveInApp: (String, String?) -> Unit,
    onSaveLocal: ((String, String?, (String) -> Unit) -> Unit)?,
    onPublish: (String, (String) -> Unit) -> Unit,
    // M663: ヘッダー（♡の横）に✕を出せない場合だけ、エディタ自身に✕を出す
    showOwnClose: Boolean = false,
    onClose: () -> Unit
) {
    var phase by remember { mutableStateOf(0) }
    // タイミングのモード（M663: 0=行同期、1=単語同期、2=文字同期）と、モード選択ダイアログの表示状態
    var timingMode by remember { mutableStateOf(0) }
    var showModeDialog by remember { mutableStateOf(false) }
    // M675: カーソル行を判定するためTextFieldValueで保持。既存コーラス行は
    // 先頭に <chorus> マーカー文字を入れた状態で始める（保存形式と同じマーカー）
    var textDraft by remember {
        mutableStateOf(
            TextFieldValue(
                sourceLines.mapIndexed { i, line ->
                    if (initialData != null && initialData.size == sourceLines.size && initialData[i].chorus)
                        LyricsManager.CHORUS_MARKER + line else line
                }.joinToString("\n")
            )
        )
    }
    var texts by remember { mutableStateOf(sourceLines) }
    // 既存の同期データが渡されていれば先読みする（行時刻は打刻済みに、単語は保存されていた
    // 区切りをカスタム区切りとして復元する）。テキストが一致し、時刻が付いている場合だけ使う
    val preload: List<LyricLine>? = remember {
        if (initialData != null && initialData.size == sourceLines.size &&
            initialData.map { it.text } == sourceLines &&
            initialData.any { it.timeMs > 0L } && initialData.all { it.timeMs >= 0L }
        ) initialData else null
    }
    val preloadWordStamps: Map<Int, List<Long?>> = remember {
        val m = mutableMapOf<Int, List<Long?>>()
        preload?.forEachIndexed { li, line -> if (line.words.isNotEmpty()) m[li] = line.words.map { w -> w.startMs } }
        m
    }
    val preloadCustomSegs: Map<Int, List<String>> = remember {
        val m = mutableMapOf<Int, List<String>>()
        preload?.forEachIndexed { li, line -> if (line.words.isNotEmpty()) m[li] = line.words.map { w -> w.text } }
        m
    }
    var stamps by remember { mutableStateOf<List<Long?>>(preload?.map { it.timeMs.takeIf { ms -> ms >= 0L } } ?: List(sourceLines.size) { null }) }
    // M669: バックコーラス指定の行index集合。既存データのコーラス行は復元する
    var chorusSet by remember {
        mutableStateOf<Set<Int>>(
            if (initialData != null && initialData.size == sourceLines.size)
                initialData.indices.filter { initialData[it].chorus }.toSet()
            else emptySet()
        )
    }
    // コーラス側カーソル（コーラス行リスト内の位置と区切り位置）と、最後に打ったトラック
    var chLinePos by remember { mutableStateOf(0) }
    var chSeg by remember { mutableStateOf(0) }
    var lastTrack by remember { mutableStateOf(0) } // 0=メイン、1=コーラス（歌い切ったの対象。戻るはM682で分離）
    var curLine by remember { mutableStateOf(0) }
    // 再生中の行（打刻済みの時刻から推定。行リストと3行表示の「現在」タグ用）
    val playingIdx: Int = run {
        var idx = -1
        for (i in stamps.indices) {
            val s = stamps[i]
            if (s != null && s <= positionMs) idx = i
        }
        idx
    }
    var wordStamps by remember { mutableStateOf<Map<Int, List<Long?>>>(preloadWordStamps) }
    // M664: 歌い切り（区切りごとの終了時刻）。行index → 区切りindex → 終了ms。
    // 既存データで単語の終了が次より前で切れていれば復元する
    val preloadEndStamps: Map<Int, Map<Int, Long>> = remember {
        val m = mutableMapOf<Int, Map<Int, Long>>()
        preload?.forEachIndexed { li, line ->
            val ends = mutableMapOf<Int, Long>()
            line.words.forEachIndexed { wi, w ->
                val nextStart = line.words.getOrNull(wi + 1)?.startMs
                    ?: preload.drop(li + 1).firstOrNull { it.chorus == line.chorus }?.timeMs
                if (w.endMs > w.startMs && nextStart != null && w.endMs < nextStart) ends[wi] = w.endMs
            }
            if (ends.isNotEmpty()) m[li] = ends
        }
        m
    }
    var endStamps by remember { mutableStateOf<Map<Int, Map<Int, Long>>>(preloadEndStamps) }
    var interludeStamps by remember { mutableStateOf<List<Long>>(emptyList()) } // M626: 間奏開始（行の終わり）
    // 区切りモード（自動/文字ごと）は全行共通。行を移動してもリセットされない
    var charModeAll by remember { mutableStateOf(false) }
    var wordLinePos by remember { mutableStateOf(0) }
    var curSeg by remember { mutableStateOf(0) }
    var speed by remember { mutableStateOf(playbackSpeed) }
    // M557: 閉じる時に戻す速度は開いた時点の値を保持する（onSetSpeedで保存値自体が変わるため）
    val initialSpeed = remember { playbackSpeed }
    var destApp by remember { mutableStateOf(true) }
    var destLocal by remember { mutableStateOf(false) }
    var destPublish by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf("") }
    // 区切り編集: 行ごとのカスタム区切り（あれば自動/文字ごとより優先）と編集モードの状態
    var customSegs by remember { mutableStateOf<Map<Int, List<String>>>(preloadCustomSegs) }
    var segEditMode by remember { mutableStateOf(false) }
    var editSegSel by remember { mutableStateOf(0) }
    // ループ再生（エディタ内だけの簡易ループ）
    // 作成ページでは既定でループONにし、編集の途中で次の曲へ切り替わるのを防ぐ（M406）
    var loopOn by remember { mutableStateOf(true) }
    val lineListState = rememberLazyListState()
    val segListState = rememberLazyListState()

    fun segmentsOf(lineIdx: Int): List<String> =
        customSegs[lineIdx]
            ?: if (charModeAll) splitSegmentsChar(texts.getOrElse(lineIdx) { "" })
            else splitSegmentsAuto(texts.getOrElse(lineIdx) { "" })

    fun paddedStamps(lineIdx: Int, segs: List<String>): List<Long?> {
        val ws = wordStamps[lineIdx] ?: return List(segs.size) { null }
        return List(segs.size) { ws.getOrNull(it) }
    }

    fun applySegChange(lineIdx: Int, newSegs: List<String>, newStamps: List<Long?>) {
        customSegs = customSegs + (lineIdx to newSegs)
        val m = wordStamps.toMutableMap()
        m[lineIdx] = newStamps
        wordStamps = m
        curSeg = curSeg.coerceIn(0, maxOf(0, newSegs.size - 1))
        editSegSel = editSegSel.coerceIn(0, maxOf(0, newSegs.size - 1))
    }

    // 区切りの結合: 時刻は左の区切りのものを優先して引き継ぐ（無ければ右のもの）
    fun mergeSeg(lineIdx: Int, index: Int, withNext: Boolean) {
        val segs = segmentsOf(lineIdx)
        val i = if (withNext) index else index - 1
        if (i < 0 || i + 1 >= segs.size) return
        val ws = paddedStamps(lineIdx, segs)
        val newSegs = segs.toMutableList()
        newSegs[i] = newSegs[i] + newSegs[i + 1]
        newSegs.removeAt(i + 1)
        val newStamps = ws.toMutableList()
        newStamps[i] = ws.getOrNull(i) ?: ws.getOrNull(i + 1)
        newStamps.removeAt(i + 1)
        applySegChange(lineIdx, newSegs, newStamps)
        editSegSel = i
    }

    // 区切りの分割: afterChar の直後で分ける。時刻は前半が引き継ぎ、後半は未打刻になる
    fun splitSeg(lineIdx: Int, index: Int, afterChar: Int) {
        val segs = segmentsOf(lineIdx)
        val seg = segs.getOrNull(index) ?: return
        if (afterChar < 0 || afterChar >= seg.length - 1) return
        val head = seg.substring(0, afterChar + 1)
        val tail = seg.substring(afterChar + 1)
        if (head.isBlank() || tail.isBlank()) return
        val ws = paddedStamps(lineIdx, segs)
        val newSegs = segs.toMutableList()
        newSegs[index] = head
        newSegs.add(index + 1, tail)
        val newStamps = ws.toMutableList()
        newStamps.add(index + 1, null)
        applySegChange(lineIdx, newSegs, newStamps)
        editSegSel = index
    }

    fun stampedLineIndices(): List<Int> = texts.indices.filter { stamps.getOrNull(it) != null }

    fun applyTextDraft() {
        // M675: 行頭の <chorus> マーカーをコーラス指定として読み取り、本文からは外す
        val parsedPairs = textDraft.text.lines().map { raw ->
            val t = raw.trim()
            if (t.startsWith(LyricsManager.CHORUS_MARKER))
                true to t.removePrefix(LyricsManager.CHORUS_MARKER).trim()
            else false to t
        }.filter { it.second.isNotEmpty() }
        val parsed = parsedPairs.map { it.second }
        val parsedChorus = parsedPairs.indices.filter { parsedPairs[it].first }.toSet()
        if (parsed == texts) {
            if (parsedChorus != chorusSet) {
                chorusSet = parsedChorus
                chLinePos = 0
                chSeg = 0
            }
            return
        }
        if (parsed.size == texts.size) {
            // 行数が同じなら行の時刻はそのまま使える。文面が変わった行だけ、単語同期をリセットする
            val changed = texts.indices.filter { texts[it] != parsed[it] }
            texts = parsed
            chorusSet = parsedChorus
            chLinePos = 0
            chSeg = 0
            if (changed.isNotEmpty()) {
                wordStamps = wordStamps.filterKeys { it !in changed }
                endStamps = endStamps.filterKeys { it !in changed }
                customSegs = customSegs.filterKeys { it !in changed }
            }
            segEditMode = false
            return
        }
        // 行数が変わったときは従来どおり全リセット（コーラス指定はマーカーから読み直す）
        texts = parsed
        chorusSet = parsedChorus
        chLinePos = 0
        chSeg = 0
        stamps = List(parsed.size) { null }
        wordStamps = emptyMap()
        endStamps = emptyMap()
        charModeAll = false
        customSegs = emptyMap()
        segEditMode = false
        curLine = 0
        wordLinePos = 0
        curSeg = 0
    }

    // M663: ✕がヘッダー側（♡の横）にあるため、閉じ方は問わず破棄時に速度を戻す
    val speedNow by rememberUpdatedState(speed)
    DisposableEffect(Unit) {
        onDispose { if (speedNow != initialSpeed) onSetSpeed(initialSpeed) }
    }

    fun closeEditor() {
        onClose()
    }

    // M663: 行／単語／文字の3択。区切り切り替え時の切り直し（M586/M599）はここに集約
    fun selectTimingMode(mode: Int) {
        timingMode = mode
        showModeDialog = false
        if (mode == 0) return
        val charMode = mode == 2
        val preloadCharSegs = customSegs.values.any { segs -> segs.isNotEmpty() && segs.all { it.length == 1 } }
        if (!charMode && customSegs.isNotEmpty()) {
            // M599: 既存の単語区切りが残っていると形態素解析が効かないため、単語同期選択時は文節で切り直す。
            // 打刻済みの時刻は文字位置で新しい区切りへ引き継ぐ
            val remapped = mutableMapOf<Int, List<Long?>>()
            for ((li, oldSegs) in customSegs) {
                val oldStamps = wordStamps[li] ?: continue
                val newSegs = splitSegmentsAuto(texts.getOrElse(li) { "" })
                if (newSegs.isEmpty()) continue
                val oldStarts = mutableListOf<Int>()
                var acc = 0
                for (s in oldSegs) { oldStarts.add(acc); acc += s.length }
                var pos = 0
                remapped[li] = newSegs.map { seg ->
                    val oi = oldStarts.indexOf(pos)
                    pos += seg.length
                    if (oi >= 0) oldStamps.getOrNull(oi) else null
                }
            }
            charModeAll = false
            segEditMode = false
            customSegs = emptyMap()
            endStamps = emptyMap()
            wordStamps = remapped
            curSeg = 0
        } else if (charModeAll != charMode || preloadCharSegs != charMode) {
            charModeAll = charMode
            segEditMode = false
            customSegs = emptyMap()
            endStamps = emptyMap()
            wordStamps = emptyMap()
            curSeg = 0
        }
    }

    // ページ遷移（M383）: テキストを離れる時は下書きを反映し、タイミングに入る時はモード選択ダイアログを出す
    fun goToPhase(idx: Int) {
        if (idx == phase) return
        if (phase == 0 && idx != 0) applyTextDraft()
        if (idx == 1) showModeDialog = true
        phase = idx
    }

    // M682: 行ごとの左右カーソル。左は戻る（直前の打刻を消してそこへ）、
    // 右は打刻せずカーソルだけ次へ進める。track 0=メイン、1=コーラス
    fun moveCursor(track: Int, dir: Int) {
        if (dir < 0) {
            // 左: カーソルを1つ戻し、戻った先の打刻（と歌い切り）を消す。
            // 打刻直後はカーソルが次へ進んでいるので、1回で直前の打刻を取り消せる
            if (timingMode == 0) {
                if (track == 1) {
                    val chorusIndices = texts.indices.filter { it in chorusSet }
                    if (chLinePos > 0) chLinePos--
                    chorusIndices.getOrNull(chLinePos)?.let { idx ->
                        if (stamps.getOrNull(idx) != null) {
                            val m = stamps.toMutableList(); m[idx] = null; stamps = m
                        }
                    }
                } else {
                    val mainIndices = texts.indices.filter { it !in chorusSet }
                    val eff = if (curLine in chorusSet)
                        mainIndices.firstOrNull { it >= curLine } ?: mainIndices.lastOrNull() ?: curLine
                    else curLine
                    val prev = mainIndices.lastOrNull { it < eff }
                    if (prev != null) curLine = prev
                    val target = prev ?: eff
                    if (stamps.getOrNull(target) != null) {
                        val m = stamps.toMutableList(); m[target] = null; stamps = m
                    }
                }
                return
            }
            if (track == 1) {
                val chorusTargets = texts.indices.filter { it in chorusSet }
                if (chSeg > 0) chSeg--
                else if (chLinePos > 0) {
                    chLinePos--
                    chSeg = (segmentsOf(chorusTargets[chLinePos]).size - 1).coerceAtLeast(0)
                }
                val chIdx = chorusTargets.getOrNull(chLinePos) ?: return
                val m = wordStamps.toMutableMap()
                val list = m[chIdx]?.toMutableList() ?: return
                if (list.getOrNull(chSeg) != null) {
                    list[chSeg] = null; m[chIdx] = list; wordStamps = m
                    endStamps[chIdx]?.let { ends -> endStamps = endStamps + (chIdx to (ends - chSeg)) }
                }
            } else {
                val targets = texts.indices.filter { it !in chorusSet }
                if (curSeg > 0) curSeg--
                else if (wordLinePos > 0) {
                    wordLinePos--
                    curSeg = (segmentsOf(targets[wordLinePos]).size - 1).coerceAtLeast(0)
                }
                editSegSel = curSeg
                val lineIdx = targets.getOrNull(wordLinePos) ?: return
                val m = wordStamps.toMutableMap()
                val list = m[lineIdx]?.toMutableList() ?: return
                if (list.getOrNull(curSeg) != null) {
                    list[curSeg] = null; m[lineIdx] = list; wordStamps = m
                    endStamps[lineIdx]?.let { ends -> endStamps = endStamps + (lineIdx to (ends - curSeg)) }
                }
            }
            return
        }
        if (timingMode == 0) {
            if (track == 1) {
                val chorusIndices = texts.indices.filter { it in chorusSet }
                if (chLinePos < chorusIndices.size - 1) chLinePos++
            } else {
                val mainIndices = texts.indices.filter { it !in chorusSet }
                val eff = if (curLine in chorusSet)
                    mainIndices.firstOrNull { it >= curLine } ?: mainIndices.lastOrNull() ?: curLine
                else curLine
                mainIndices.firstOrNull { it > eff }?.let { curLine = it }
            }
            return
        }
        if (track == 1) {
            val chorusTargets = texts.indices.filter { it in chorusSet }
            val chIdx = chorusTargets.getOrNull(chLinePos) ?: return
            val chSegCount = segmentsOf(chIdx).size
            if (chSeg < chSegCount - 1) chSeg++
            else if (chLinePos < chorusTargets.size - 1) { chLinePos++; chSeg = 0 }
        } else {
            val targets = texts.indices.filter { it !in chorusSet }
            val lineIdx = targets.getOrNull(wordLinePos) ?: return
            val segCount = segmentsOf(lineIdx).size
            if (curSeg < segCount - 1) { curSeg++; editSegSel = curSeg }
            else if (wordLinePos < targets.size - 1) { wordLinePos++; curSeg = 0; editSegSel = 0 }
        }
    }

    // M677: この行は単語／文字タイミングなしとして次行へ（従来の下部ボタンと同じ処理）
    fun markNoWords() {
        val targets = texts.indices.filter { it !in chorusSet }
        if (targets.isEmpty()) return
        val lineIdx = targets.getOrElse(wordLinePos.coerceIn(0, targets.size - 1)) { targets.last() }
        val m = wordStamps.toMutableMap()
        m.remove(lineIdx)
        wordStamps = m
        endStamps = endStamps - lineIdx
        curSeg = 0
        if (wordLinePos < targets.size - 1) wordLinePos++
    }

    fun buildLines(): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        // M383: 行の時刻がある行だけでなく、単語の時刻だけがある行も対象にする
        // （単語の先頭の時刻がそのまま行の開始になる）
        val targetIdx = texts.indices.filter { li ->
            stamps.getOrNull(li) != null || (wordStamps[li]?.any { it != null } == true)
        }
        // M586: 単語同期を打った行は、古い行同期の時刻より最初の単語の時刻を優先する
        fun startOf(li: Int): Long? = wordStamps[li]?.firstOrNull { it != null } ?: stamps.getOrNull(li)?.takeIf { it >= 0L }
        for (li in targetIdx) {
            val lineStart = startOf(li) ?: continue
            val segs = segmentsOf(li)
            val ws = wordStamps[li]
            val words = mutableListOf<LyricWord>()
            if (ws != null && ws.any { it != null }) {
                var prefix = ""
                // M664: 各単語がどの区切りで終わるか（歌い切り終了の対応付け用）
                val wordSegIdx = mutableListOf<Int>()
                val cuts = endStamps[li] ?: emptyMap()
                for (si in segs.indices) {
                    val sStart = ws.getOrNull(si)
                    if (sStart != null) {
                        words.add(LyricWord(prefix + segs[si], sStart, sStart))
                        wordSegIdx.add(si)
                        prefix = ""
                    } else if (words.isNotEmpty() && cuts[wordSegIdx.last()] == null) {
                        val last = words.last()
                        words[words.lastIndex] = last.copy(text = last.text + segs[si])
                        wordSegIdx[wordSegIdx.lastIndex] = si
                    } else {
                        // 歌い切り後の未打刻区切りは前の単語に吸収しない（塗りがそこで終わる）
                        prefix += segs[si]
                    }
                }
                if (prefix.isNotEmpty() && words.isEmpty()) words.clear()
                // 時刻が逆転していたら前の単語の直後に丸める
                for (wi in 1 until words.size) {
                    if (words[wi].startMs <= words[wi - 1].startMs) {
                        words[wi] = words[wi].copy(startMs = words[wi - 1].startMs + 10L)
                    }
                }
                // M669: 単語の終了補完は同トラックの次の行まで（重なる相手で切らない）
                val nextLineStart = targetIdx.filter { it > li && (it in chorusSet) == (li in chorusSet) }
                    .minOrNull()?.let { startOf(it) }
                for (wi in words.indices) {
                    val filled = words.getOrNull(wi + 1)?.startMs ?: nextLineStart ?: (words[wi].startMs + 3000L)
                    // M664: 歌い切りがあればそこで終了を切り、次まで補完で伸ばさない
                    val cut = cuts[wordSegIdx.getOrElse(wi) { -1 }]
                    val e = if (cut != null && cut > words[wi].startMs) minOf(cut, filled) else filled
                    words[wi] = words[wi].copy(endMs = if (e > words[wi].startMs) e else words[wi].startMs + 1L)
                }
            }
            out.add(LyricLine(lineStart, texts[li], words, li in chorusSet))
        }
        // M626: 間奏マーカー（♪行）を行の終わりとして差し込む
        interludeStamps.forEach { out.add(LyricLine(it, "♪")) }
        return out.sortedBy { it.timeMs }
    }

    // 再生中は自分で定期的に再描画して再生位置を読み直す。
    // 上流の再構成だけに頼ると、エディタ内の時計が止まってしまうことがあったため
    var positionTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionTick = System.currentTimeMillis()
            delay(100)
        }
    }
    val tickSnapshot = positionTick
    val currentPositionMs = positionProvider?.invoke() ?: positionMs

    // ループ再生: 曲の終わりに近づいたら先頭へ戻す。再生が止まって末尾にいたら再生も再開する
    LaunchedEffect(currentPositionMs, loopOn, isPlaying) {
        if (loopOn && durationMs > 0) {
            val nearEnd = currentPositionMs >= durationMs - 400L
            val atEnd = currentPositionMs >= durationMs - 50L
            if (nearEnd && (isPlaying || atEnd)) {
                onSeek(0L)
                if (!isPlaying && atEnd) onPlayPause()
            }
        }
    }

    // M675: 共通ヘッダー（SongInfoHeader）と被らないよう、エディタはヘッダーの下から始める。
    // ヘッダーは縦画面 topPadding+48dp、横画面 +16dp から始まり高さ約90dp。
    // ヘッダーが出ない場合（showOwnClose）は余白を詰める
    val editorConfig = LocalConfiguration.current
    val editorTopPad = when {
        showOwnClose -> topPaddingDp + 16.dp
        editorConfig.screenWidthDp > editorConfig.screenHeightDp -> topPaddingDp + 116.dp
        else -> topPaddingDp + 148.dp
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F14))
            // M676: ナビゲーションバーに被らないよう、その分の inset を内側に取る。
            // 背景は inset の外まで塗り、中身（下部ボタン等）はバーより上に収める。
            // 高さが足りない分は weight(1f) の入力欄／一覧／プレビューが吸収する
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, top = editorTopPad, bottom = 18.dp)
    ) {
        // M663: タイトルは削除。✕はヘッダーの♡の横（出せない場合だけここに✕）
        if (showOwnClose) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier.size(40.dp).pressScale().clickable { closeEditor() },
                    contentAlignment = Alignment.Center
                ) {
                    LucideIcon(LucideX, size = 24.dp, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
        // 再生コントロール
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorIconButton(LucideSkipBack, false, accentColor) { onSeek(0L) }
            Spacer(Modifier.width(8.dp))
            EditorIconBtn(LucideUndo2, "-5秒", accentColor = accentColor) { onSeek((currentPositionMs - 5000L).coerceAtLeast(0L)) }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(999.dp)).background(Color.White.copy(alpha = 0.30f))
                    .pressScale().clickable { onPlayPause() },
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    Row {
                        Box(Modifier.size(width = 4.dp, height = 16.dp).background(Color.White, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(4.dp))
                        Box(Modifier.size(width = 4.dp, height = 16.dp).background(Color.White, RoundedCornerShape(2.dp)))
                    }
                } else {
                    LucideIcon(LucidePlay, size = 22.dp, color = Color.White)
                }
            }
            Spacer(Modifier.width(8.dp))
            EditorIconBtn(LucideRedo2, "+5秒", accentColor = accentColor) { onSeek(currentPositionMs + 5000L) }
            Spacer(Modifier.width(12.dp))
            Text("${formatClock(currentPositionMs)} / ${formatClock(durationMs)}", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, maxLines = 1)
            Spacer(Modifier.width(10.dp))
            EditorIconButton(LucideRepeat, loopOn, accentColor) { loopOn = !loopOn }
            if (isLocal) {
                Spacer(Modifier.weight(1f))
                // M557: 速度チップ3つは横にはみ出して1.0xが押せなかったので、タップで切り替える1つにする
                EditorChip("${speed}x", speed != 1.0f, accentColor) {
                    val next = when (speed) {
                        0.5f -> 0.75f
                        0.75f -> 1.0f
                        else -> 0.5f
                    }
                    speed = next
                    onSetSpeed(next)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // ページ切替（M383: ピルではなく、他画面と同じバー式＋アイコン付きに）
        Row(verticalAlignment = Alignment.CenterVertically) {
            val steps = listOf(
                Triple("テキスト", LucideFileText, 0),
                Triple("タイミング", LucideTimer, 1),
                Triple("プレビュー", LucidePlay, 2),
                Triple("保存", LucideCheck, 3)
            )
            steps.forEachIndexed { i, (label, icon, idx) ->
                if (i > 0) {
                    Box(modifier = Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.25f)))
                }
                Row(
                    modifier = Modifier.pressScale().clickable { goToPhase(idx) }.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LucideIcon(icon, size = 18.dp, color = if (phase == idx) accentColor else Color.White.copy(alpha = 0.55f))
                    // M695: 選択中のタブだけ文字を出す
                    AnimatedVisibility(
                        visible = phase == idx,
                        enter = expandHorizontally() + fadeIn(),
                        exit = shrinkHorizontally() + fadeOut()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(6.dp))
                            Text(label, color = accentColor, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        when (phase) {
            0 -> {
                Text("1行が歌詞の1行になるよう、テキストを整えてください。行数を変えなければ行の時刻は残ります（文面を直した行だけ単語同期がリセット）。バックコーラスの行は、カーソルを置いて下のボタンを押すと行頭に <chorus> が付きます", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { textDraft = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = Color.Gray,
                        cursorColor = accentColor
                    )
                )
                // M675: バックコーラスはボタン1つ。カーソル行の先頭に <chorus> マーカー文字を付け外しする
                val draftText = textDraft.text
                val cursorPos = textDraft.selection.start.coerceIn(0, draftText.length)
                val cursorLineStart = draftText.lastIndexOf('\n', cursorPos - 1) + 1
                val cursorLineEnd = draftText.indexOf('\n', cursorLineStart).let { if (it < 0) draftText.length else it }
                val cursorLineText = draftText.substring(cursorLineStart, cursorLineEnd)
                val cursorIsChorus = cursorLineText.trimStart().startsWith(LyricsManager.CHORUS_MARKER)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EditorChip(
                        if (cursorIsChorus) "バックコーラス解除" else "この行をバックコーラス",
                        cursorIsChorus,
                        subColor
                    ) {
                        val marker = LyricsManager.CHORUS_MARKER
                        if (cursorIsChorus) {
                            val markerStart = cursorLineStart + (cursorLineText.length - cursorLineText.trimStart().length)
                            val newText = draftText.removeRange(markerStart, markerStart + marker.length)
                            val shift = if (cursorPos > markerStart) marker.length else 0
                            textDraft = TextFieldValue(
                                newText,
                                TextRange(
                                    (textDraft.selection.start - shift).coerceAtLeast(0),
                                    (textDraft.selection.end - shift).coerceAtLeast(0)
                                )
                            )
                        } else {
                            val newText = draftText.substring(0, cursorLineStart) + marker + draftText.substring(cursorLineStart)
                            textDraft = TextFieldValue(
                                newText,
                                TextRange(textDraft.selection.start + marker.length, textDraft.selection.end + marker.length)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        cursorLineText.trimStart().removePrefix(LyricsManager.CHORUS_MARKER).trim(),
                        color = if (cursorIsChorus) subColor else Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            1 -> {
                // タイミング（M383: 行／単語を1ページに統合。モードは入る時のダイアログで選ぶ）
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (timingMode) { 0 -> "行同期"; 2 -> "文字同期"; else -> "単語同期" },
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(10.dp))
                    EditorIconBtn(LucideSlidersHorizontal, "モード", accentColor = accentColor) { showModeDialog = true }
                    Spacer(Modifier.weight(1f))
                    // M677: 文字なし（単語なし）と戻るは上にまとめる（区切りの左）。
                    // 区切り編集中は従来どおり使えないよう無効化する
                    if (timingMode != 0) {
                        EditorIconBtn(LucideBan, if (timingMode == 2) "文字なし" else "単語なし", accentColor = accentColor, enabled = !segEditMode) { markNoWords() }
                        Spacer(Modifier.width(8.dp))
                    }
                    // M682: 戻るは各行両端の左右カーソル（◀）に移したため上部には置かない
                    if (timingMode != 0) {
                        Spacer(Modifier.width(8.dp))
                        EditorIconBtn(LucideScissors, "区切り", selected = segEditMode, accentColor = accentColor) {
                            segEditMode = !segEditMode
                            editSegSel = curSeg
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (timingMode == 0) {
                // M669: メインとコーラスでカーソルを分ける。メインはコーラス行を飛ばして進む
                val mainIndices = texts.indices.filter { it !in chorusSet }
                val chorusIndices = texts.indices.filter { it in chorusSet }
                val effCurLine = if (curLine in chorusSet)
                    mainIndices.firstOrNull { it >= curLine } ?: mainIndices.lastOrNull() ?: curLine
                else curLine
                val chLineIdx = chorusIndices.getOrNull(chLinePos.coerceIn(0, maxOf(0, chorusIndices.size - 1)))
                // 打刻で現在の行が進んだら、一覧も追随してスクロールする
                LaunchedEffect(effCurLine) {
                    if (texts.isNotEmpty()) {
                        lineListState.animateScrollToItem((effCurLine - 1).coerceIn(0, texts.size - 1))
                    }
                }
                // M677: 前後行はメイン行で数える。コーラスは直前のメイン行と一緒に同じ枠へ出す
                val prevMainIdx = mainIndices.lastOrNull { it < effCurLine }
                val nextMainIdx = mainIndices.firstOrNull { it > effCurLine }
                val prevText = prevMainIdx?.let { texts.getOrNull(it) }
                val curText = texts.getOrNull(effCurLine)
                val nextText = nextMainIdx?.let { texts.getOrNull(it) }
                val chorusPrevMainIdx = chLineIdx?.let { ch -> mainIndices.lastOrNull { it < ch } }
                val chorusAttachIdx = if (chorusPrevMainIdx != null &&
                    (chorusPrevMainIdx == prevMainIdx || chorusPrevMainIdx == effCurLine || chorusPrevMainIdx == nextMainIdx)
                ) chorusPrevMainIdx else effCurLine
                // M663: 前／次の行は歌詞表示領域の上下の▼アイコン
                LineNavChevron(up = true, enabled = mainIndices.any { it < effCurLine }) {
                    mainIndices.lastOrNull { it < effCurLine }?.let { curLine = it }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp)
                ) {
                    TimingPreviewLine(
                        text = prevText,
                        isSetting = false,
                        isPlaying = prevMainIdx != null && playingIdx == prevMainIdx,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        big = false,
                        lyricWeight = lyricWeight,
                        availDp = editorConfig.screenWidthDp - 110f
                    )
                    if (chLineIdx != null && chorusAttachIdx == prevMainIdx) {
                        Spacer(Modifier.height(4.dp))
                        ChorusLineInline(
                            texts.getOrElse(chLineIdx) { "" },
                            stamps.getOrNull(chLineIdx)?.let { formatClock(it) } ?: "――",
                            subColor, fontFamily,
                            leftEnabled = chLinePos > 0 || (chLineIdx != null && stamps.getOrNull(chLineIdx) != null),
                            rightEnabled = chLinePos < chorusIndices.size - 1,
                            onLeft = { moveCursor(1, -1) },
                            onRight = { moveCursor(1, 1) }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    // M682: メイン行の両端に左右カーソル
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RowCursorBtn(left = true, color = accentColor, enabled = mainIndices.any { it < effCurLine } || stamps.getOrNull(effCurLine) != null) { moveCursor(0, -1) }
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.weight(1f)) {
                            TimingPreviewLine(
                                text = curText ?: "（おわり）",
                                isSetting = true,
                                isPlaying = playingIdx == effCurLine,
                                accentColor = accentColor,
                                fontFamily = fontFamily,
                                big = true,
                                lyricWeight = lyricWeight,
                                availDp = editorConfig.screenWidthDp - 190f
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        RowCursorBtn(left = false, color = accentColor, enabled = mainIndices.any { it > effCurLine }) { moveCursor(0, 1) }
                    }
                    if (chLineIdx != null && chorusAttachIdx == effCurLine) {
                        Spacer(Modifier.height(4.dp))
                        ChorusLineInline(
                            texts.getOrElse(chLineIdx) { "" },
                            stamps.getOrNull(chLineIdx)?.let { formatClock(it) } ?: "――",
                            subColor, fontFamily,
                            leftEnabled = chLinePos > 0 || (chLineIdx != null && stamps.getOrNull(chLineIdx) != null),
                            rightEnabled = chLinePos < chorusIndices.size - 1,
                            onLeft = { moveCursor(1, -1) },
                            onRight = { moveCursor(1, 1) }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    TimingPreviewLine(
                        text = nextText,
                        isSetting = false,
                        isPlaying = nextMainIdx != null && playingIdx == nextMainIdx,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        big = false,
                        lyricWeight = lyricWeight,
                        availDp = editorConfig.screenWidthDp - 110f
                    )
                    if (chLineIdx != null && chorusAttachIdx == nextMainIdx) {
                        Spacer(Modifier.height(4.dp))
                        ChorusLineInline(
                            texts.getOrElse(chLineIdx) { "" },
                            stamps.getOrNull(chLineIdx)?.let { formatClock(it) } ?: "――",
                            subColor, fontFamily,
                            leftEnabled = chLinePos > 0 || (chLineIdx != null && stamps.getOrNull(chLineIdx) != null),
                            rightEnabled = chLinePos < chorusIndices.size - 1,
                            onLeft = { moveCursor(1, -1) },
                            onRight = { moveCursor(1, 1) }
                        )
                    }
                }
                LineNavChevron(up = false, enabled = mainIndices.any { it > effCurLine }) {
                    mainIndices.firstOrNull { it > effCurLine }?.let { curLine = it }
                }
                Spacer(Modifier.height(8.dp))
                // M663: 一覧が余白を吸収し、下のタップボタン位置を固定する
                LazyColumn(state = lineListState, modifier = Modifier.weight(1f)) {
                    itemsIndexed(texts) { idx, lineText ->
                        val st = stamps.getOrNull(idx)
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(when {
                                    idx == effCurLine -> accentColor.copy(alpha = 0.18f)
                                    idx == chLineIdx -> subColor.copy(alpha = 0.18f)
                                    else -> Color.Transparent
                                })
                                .clickable {
                                    if (idx in chorusSet) {
                                        chLinePos = chorusIndices.indexOf(idx).coerceAtLeast(0)
                                    } else curLine = idx
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (st != null) formatClock(st) else "――",
                                color = if (st != null) accentColor else Color.White.copy(alpha = 0.35f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(44.dp)
                            )
                            if (idx == effCurLine) {
                                TimingLineTag("設定中", accentColor)
                                Spacer(Modifier.width(6.dp))
                            }
                            if (idx in chorusSet) {
                                TimingLineTag("コーラス", subColor)
                                Spacer(Modifier.width(6.dp))
                            }
                            if (idx == playingIdx) {
                                TimingLineTag("現在", Color(0xFF43A047))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(lineText, color = Color.White.copy(alpha = if (st != null) 0.95f else 0.55f), fontSize = 14.sp, fontFamily = fontFamily, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    EditorIconBtn(LucideMinus, "全体0.1", accentColor = accentColor) { stamps = stamps.map { s -> s?.let { (it - 100L).coerceAtLeast(0L) } } }
                    Spacer(Modifier.width(8.dp))
                    EditorIconBtn(LucidePlus, "全体0.1", accentColor = accentColor) { stamps = stamps.map { s -> s?.plus(100L) } }
                    Spacer(Modifier.weight(1f))
                    EditorIconBtn(LucideTrash, "リセット", accentColor = accentColor) {
                        stamps = List(texts.size) { null }
                        curLine = 0
                        chLinePos = 0
                    }
                }
                Spacer(Modifier.height(10.dp))
                // M669: コーラスがあるときはタップボタンをメイン／コーラスに分ける
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier.weight(1f).height(68.dp).clip(RoundedCornerShape(16.dp)).background(accentColor)
                            .pressScale()
                            .clickable(enabled = curText != null) {
                                lastTrack = 0
                                val m = stamps.toMutableList()
                                m[effCurLine] = currentPositionMs
                                stamps = m
                                mainIndices.firstOrNull { it > effCurLine }?.let { curLine = it }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (chorusIndices.isEmpty()) "タップ（行の開始）" else "タップ（メイン）", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                    if (chorusIndices.isNotEmpty()) {
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.weight(1f).height(68.dp).clip(RoundedCornerShape(16.dp)).background(subColor)
                                .pressScale()
                                .clickable(enabled = chLineIdx != null) {
                                    if (chLineIdx != null) {
                                        lastTrack = 1
                                        val m = stamps.toMutableList()
                                        m[chLineIdx] = currentPositionMs
                                        stamps = m
                                        if (chLinePos < chorusIndices.size - 1) chLinePos++
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("タップ（コーラス）", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // M677: 戻るは上部へ。歌い切っただけタップボタンの下に大きく残す
                BigSplitButton(LucideMusic, "歌い切った", Modifier.fillMaxWidth()) {
                    // M663: 歌い終わり（間奏開始）を記録して次の行へ
                    interludeStamps = (interludeStamps + currentPositionMs).distinct().sorted()
                    if (lastTrack == 1 && chorusIndices.isNotEmpty()) {
                        if (chLinePos < chorusIndices.size - 1) chLinePos++
                    } else {
                        mainIndices.firstOrNull { it > effCurLine }?.let { curLine = it }
                    }
                }
                } else {
                // 単語同期は全行が対象（M383: 行の時刻が無くても、最初の単語が行頭になる）
                // M669: メイン側はコーラス行を飛ばし、コーラスは別カーソルで打つ
                val targets = texts.indices.filter { it !in chorusSet }
                val chorusTargets = texts.indices.filter { it in chorusSet }
                val chWordLineIdx = chorusTargets.getOrNull(chLinePos.coerceIn(0, maxOf(0, chorusTargets.size - 1)))
                if (targets.isEmpty()) {
                    Text("歌詞のテキストがありません", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                } else {
                    val lineIdx = targets.getOrElse(wordLinePos.coerceIn(0, targets.size - 1)) { targets.last() }
                    val segs = segmentsOf(lineIdx)
                    val ws = wordStamps[lineIdx] ?: List(segs.size) { null }
                    Text("${if (timingMode == 2) "文字同期" else "単語同期"} ${wordLinePos + 1}/${targets.size}行", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    if (!segEditMode) {
                    // M557: 現在再生中の区切りに▼現在、設定中の区切りに四角い背景＋▼設定中
                    val playingSeg = if (playingIdx == lineIdx) {
                        ws.indices.lastOrNull { (ws[it] ?: Long.MAX_VALUE) <= currentPositionMs } ?: -1
                    } else -1
                    // M677: 前後行はメイン行で数える。コーラスは直前のメイン行と一緒に同じ枠へ出す
                    val prevMainIdx = targets.getOrNull(wordLinePos - 1)
                    val nextMainIdx = targets.getOrNull(wordLinePos + 1)
                    val chorusPrevMainIdx = chWordLineIdx?.let { ch -> targets.lastOrNull { it < ch } }
                    val chorusAttachIdx = if (chorusPrevMainIdx != null &&
                        (chorusPrevMainIdx == prevMainIdx || chorusPrevMainIdx == lineIdx || chorusPrevMainIdx == nextMainIdx)
                    ) chorusPrevMainIdx else lineIdx
                    val chSegsInline = chWordLineIdx?.let { segmentsOf(it) } ?: emptyList()
                    val chWsInline = chWordLineIdx?.let { wordStamps[it] ?: List(chSegsInline.size) { null } } ?: emptyList()
                    val chFontSp = chWordLineIdx?.let { fitFontSp(texts.getOrElse(it) { "" }, 20f, 14f, editorConfig.screenWidthDp - 160f) } ?: 20f
                    // M663: 前／次の行は歌詞表示領域の上下の▼アイコン。単語・文字でも前後行を出す
                    LineNavChevron(up = true, enabled = wordLinePos > 0) {
                        if (wordLinePos > 0) { wordLinePos--; curSeg = 0; editSegSel = 0 }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp)
                    ) {
                        TimingPreviewLine(
                            text = prevMainIdx?.let { texts.getOrNull(it) },
                            isSetting = false,
                            isPlaying = prevMainIdx != null && playingIdx == prevMainIdx,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            big = false,
                            lyricWeight = lyricWeight,
                            availDp = editorConfig.screenWidthDp - 110f
                        )
                        if (chWordLineIdx != null && chorusAttachIdx == prevMainIdx) {
                            Spacer(Modifier.height(4.dp))
                            ChorusSegsInline(
                            chSegsInline, chWsInline, chSeg, "${chLinePos + 1}/${chorusTargets.size}行", subColor, fontFamily, chFontSp,
                            leftEnabled = chLinePos > 0 || chSeg > 0 || chWsInline.getOrNull(chSeg) != null,
                            rightEnabled = chLinePos < chorusTargets.size - 1 || chSeg < chSegsInline.size - 1,
                            onLeft = { moveCursor(1, -1) },
                            onRight = { moveCursor(1, 1) }
                        )
                        }
                        Spacer(Modifier.height(6.dp))
                        val segFontSp = fitFontSp(texts.getOrElse(lineIdx) { "" }, 26f, 16f, editorConfig.screenWidthDp - 160f)
                        // M682: メイン行の両端に左右カーソル
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        RowCursorBtn(left = true, color = accentColor, enabled = wordLinePos > 0 || curSeg > 0 || ws.getOrNull(curSeg) != null) { moveCursor(0, -1) }
                        Spacer(Modifier.width(6.dp))
                        FlowRow(modifier = Modifier.weight(1f)) {
                            segs.forEachIndexed { si, seg ->
                                val done = ws.getOrNull(si) != null
                                val isCur = si == curSeg
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    // M663: ▼現在は緑背景、▼設定中はアクセント背景のチップ
                                    Text(
                                        if (si == playingSeg) "▼現在" else " ",
                                        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, softWrap = false,
                                        modifier = Modifier.clip(RoundedCornerShape(4.dp))
                                            .background(if (si == playingSeg) Color(0xFF43A047) else Color.Transparent)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                    Text(
                                        if (isCur) "▼設定中" else " ",
                                        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, softWrap = false,
                                        modifier = Modifier.clip(RoundedCornerShape(4.dp))
                                            .background(if (isCur) accentColor else Color.Transparent)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (isCur) accentColor.copy(alpha = 0.30f) else Color.Transparent)
                                            .padding(horizontal = 2.dp)
                                    ) {
                                        Text(
                                            seg,
                                            color = if (done) accentColor else Color.White.copy(alpha = 0.92f),
                                            fontSize = segFontSp.sp,
                                            fontFamily = fontFamily,
                                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1, softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        RowCursorBtn(left = false, color = accentColor, enabled = wordLinePos < targets.size - 1 || curSeg < segs.size - 1) { moveCursor(0, 1) }
                        }
                        if (chWordLineIdx != null && chorusAttachIdx == lineIdx) {
                            Spacer(Modifier.height(4.dp))
                            ChorusSegsInline(
                            chSegsInline, chWsInline, chSeg, "${chLinePos + 1}/${chorusTargets.size}行", subColor, fontFamily, chFontSp,
                            leftEnabled = chLinePos > 0 || chSeg > 0 || chWsInline.getOrNull(chSeg) != null,
                            rightEnabled = chLinePos < chorusTargets.size - 1 || chSeg < chSegsInline.size - 1,
                            onLeft = { moveCursor(1, -1) },
                            onRight = { moveCursor(1, 1) }
                        )
                        }
                        Spacer(Modifier.height(6.dp))
                        TimingPreviewLine(
                            text = nextMainIdx?.let { texts.getOrNull(it) },
                            isSetting = false,
                            isPlaying = nextMainIdx != null && playingIdx == nextMainIdx,
                            accentColor = accentColor,
                            fontFamily = fontFamily,
                            big = false,
                            lyricWeight = lyricWeight,
                            availDp = editorConfig.screenWidthDp - 110f
                        )
                        if (chWordLineIdx != null && chorusAttachIdx == nextMainIdx) {
                            Spacer(Modifier.height(4.dp))
                            ChorusSegsInline(
                            chSegsInline, chWsInline, chSeg, "${chLinePos + 1}/${chorusTargets.size}行", subColor, fontFamily, chFontSp,
                            leftEnabled = chLinePos > 0 || chSeg > 0 || chWsInline.getOrNull(chSeg) != null,
                            rightEnabled = chLinePos < chorusTargets.size - 1 || chSeg < chSegsInline.size - 1,
                            onLeft = { moveCursor(1, -1) },
                            onRight = { moveCursor(1, 1) }
                        )
                        }
                    }
                    LineNavChevron(up = false, enabled = wordLinePos < targets.size - 1) {
                        if (wordLinePos < targets.size - 1) { wordLinePos++; curSeg = 0; editSegSel = 0 }
                    }
                    Spacer(Modifier.weight(1f)) // M628/M663: タップボタンを画面下に固定（M677: 文字なしは上部へ）
                    // M669: コーラスがあるときはタップボタンをメイン／コーラスに分ける
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.weight(1f).height(68.dp).clip(RoundedCornerShape(16.dp)).background(accentColor)
                                .pressScale()
                                .clickable(enabled = curSeg < segs.size) {
                                    lastTrack = 0
                                    val m = wordStamps.toMutableMap()
                                    val list = (m[lineIdx] ?: List(segs.size) { null }).toMutableList()
                                    list[curSeg] = currentPositionMs
                                    m[lineIdx] = list
                                    wordStamps = m
                                    if (curSeg < segs.size - 1) {
                                        curSeg++
                                    } else if (wordLinePos < targets.size - 1) {
                                        wordLinePos++
                                        curSeg = 0
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (chorusTargets.isEmpty()) (if (timingMode == 2) "タップ（文字の開始）" else "タップ（単語の開始）") else "タップ（メイン）",
                                color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold
                            )
                        }
                        if (chorusTargets.isNotEmpty()) {
                            Spacer(Modifier.width(10.dp))
                            val chSegCount = chWordLineIdx?.let { segmentsOf(it).size } ?: 0
                            Box(
                                modifier = Modifier.weight(1f).height(68.dp).clip(RoundedCornerShape(16.dp)).background(subColor)
                                    .pressScale()
                                    .clickable(enabled = chWordLineIdx != null && chSeg < chSegCount) {
                                        if (chWordLineIdx != null) {
                                            lastTrack = 1
                                            val chSegsNow = segmentsOf(chWordLineIdx)
                                            val m = wordStamps.toMutableMap()
                                            val list = (m[chWordLineIdx] ?: List(chSegsNow.size) { null }).toMutableList()
                                            if (chSeg < list.size) {
                                                list[chSeg] = currentPositionMs
                                                m[chWordLineIdx] = list
                                                wordStamps = m
                                            }
                                            if (chSeg < chSegsNow.size - 1) {
                                                chSeg++
                                            } else if (chLinePos < chorusTargets.size - 1) {
                                                chLinePos++
                                                chSeg = 0
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("タップ（コーラス）", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    // M677: 戻るは上部へ。歌い切っただけタップボタンの下に大きく残す
                    BigSplitButton(LucideMusic, "歌い切った", Modifier.fillMaxWidth()) {
                        // M669: 最後に打ったのがコーラス側ならコーラス側で歌い切る
                        if (lastTrack == 1 && chWordLineIdx != null) {
                            val chSegsNow = segmentsOf(chWordLineIdx)
                            val chWsNow = wordStamps[chWordLineIdx] ?: List(chSegsNow.size) { null }
                            val lastStampedCh = (chSegsNow.size - 1 downTo 0).firstOrNull { chWsNow.getOrNull(it) != null }
                            val alreadyCutCh = lastStampedCh != null && endStamps[chWordLineIdx]?.get(lastStampedCh) != null
                            if (lastStampedCh != null && !alreadyCutCh) {
                                val ends = (endStamps[chWordLineIdx] ?: emptyMap()) + (lastStampedCh to currentPositionMs)
                                endStamps = endStamps + (chWordLineIdx to ends)
                            }
                            val hasRestCh = lastStampedCh != null && lastStampedCh < chSegsNow.size - 1
                            if (!hasRestCh || alreadyCutCh) {
                                interludeStamps = (interludeStamps + currentPositionMs).distinct().sorted()
                                chSeg = 0
                                if (chLinePos < chorusTargets.size - 1) chLinePos++
                            }
                            return@BigSplitButton
                        }
                        // M664: 直前に打った区切りの終了をここで切り、次まで補完で伸ばさない。
                        // 行の途中ならそのまま同じ行で続きを打てる（例: お腹が空く（歌い切り）眠たくなる）。
                        // 最後の区切りまで打った後、または同じ場所でもう一度押したら、
                        // 間奏開始（♪）を記録して次の行へ進む
                        val lastStamped = (segs.size - 1 downTo 0).firstOrNull { ws.getOrNull(it) != null }
                        val alreadyCut = lastStamped != null && endStamps[lineIdx]?.get(lastStamped) != null
                        if (lastStamped != null && !alreadyCut) {
                            val ends = (endStamps[lineIdx] ?: emptyMap()) + (lastStamped to currentPositionMs)
                            endStamps = endStamps + (lineIdx to ends)
                        }
                        val hasRest = lastStamped != null && lastStamped < segs.size - 1
                        if (!hasRest || alreadyCut) {
                            interludeStamps = (interludeStamps + currentPositionMs).distinct().sorted()
                            curSeg = 0
                            editSegSel = 0
                            if (wordLinePos < targets.size - 1) wordLinePos++
                        }
                    }
                    } else {
                        // 区切り編集: 一覧から区切りを選び、「前と結合/次と結合」か、文字タップで分割する
                        LaunchedEffect(editSegSel) {
                            if (segs.isNotEmpty()) {
                                segListState.animateScrollToItem(editSegSel.coerceIn(0, segs.size - 1))
                            }
                        }
                        val selSeg = segs.getOrNull(editSegSel)
                        LazyColumn(state = segListState, modifier = Modifier.fillMaxWidth().height(170.dp)) {
                            itemsIndexed(segs) { si, seg ->
                                val st = ws.getOrNull(si)
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (si == editSegSel) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                                        .clickable { editSegSel = si }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (st != null) formatClock(st) else "――",
                                        color = if (st != null) accentColor else Color.White.copy(alpha = 0.35f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(44.dp)
                                    )
                                    Text(seg, color = Color.White, fontSize = 15.sp, fontFamily = fontFamily, maxLines = 1)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row {
                            EditorIconBtn(LucideChevronLeft, "前と結合", accentColor = accentColor) { mergeSeg(lineIdx, editSegSel, withNext = false) }
                            Spacer(Modifier.width(8.dp))
                            EditorIconBtn(LucideChevronRight, "次と結合", accentColor = accentColor) { mergeSeg(lineIdx, editSegSel, withNext = true) }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (selSeg != null && selSeg.length >= 2) {
                            Text("分割: 切りたい位置の直前の文字をタップ", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                selSeg.forEachIndexed { ci, ch ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .clickable(enabled = ci < selSeg.length - 1) { splitSeg(lineIdx, editSegSel, ci) }
                                            .padding(horizontal = 9.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            ch.toString(),
                                            color = if (ci < selSeg.length - 1) Color.White else Color.White.copy(alpha = 0.3f),
                                            fontSize = 16.sp,
                                            fontFamily = fontFamily
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                }
                            }
                        } else {
                            Text("この区切りは分割できません（1文字だけ）", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("結合すると時刻は前の区切りのものを引き継ぎます。分割した後半は未打刻になります", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                    }
                }
                }
            }
            2 -> {
                // プレビュー: 保存される内容（buildLines の結果）そのままを、再生位置でワイプ表示して確認する
                val built = buildLines()
                if (built.isEmpty()) {
                    Text("先にタイミングを打ってください", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                } else {
                    val pos = currentPositionMs
                    // M669: プレビューの基準はメイン行。コーラスは重なったら同時に塗る
                    val curIdx = built.indexOfLast { !it.chorus && it.timeMs <= pos }
                        .let { if (it < 0) built.indexOfLast { l -> l.timeMs <= pos }.coerceAtLeast(0) else it }
                    val cur = built[curIdx]
                    val prev = built.getOrNull(curIdx - 1)
                    val next = built.getOrNull(curIdx + 1)
                    // M641: 標準歌詞と全く同じ見た目で、縦に広くスクロール可能
                    val previewListState = rememberLazyListState()
                    LaunchedEffect(curIdx) {
                        previewListState.animateScrollToItem((curIdx - 2).coerceAtLeast(0))
                    }
                    LazyColumn(
                        state = previewListState,
                        modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        itemsIndexed(built) { idx, line ->
                            val isCur = idx == curIdx || isLyricLineActive(built, idx, pos)
                            Column(modifier = Modifier.fillMaxWidth().clickable { onSeek(line.timeMs) }.padding(vertical = 6.dp)) {
                                if (isCur) {
                                    KaraokeLyricText(
                                        line = line,
                                        positionMs = pos,
                                        sungColor = if (line.chorus) subColor else accentColor,
                                        baseColor = Color.White.copy(alpha = 0.92f),
                                        fontSize = 26.sp,
                                        fontWeight = lyricWeight,
                                        fontFamily = fontFamily,
                                        lineHeight = 34.sp,
                                        lineEndMs = lyricLineEndMs(built, idx)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.15f))) {
                                        val endP = lyricLineEndMs(built, idx)
                                        val frac = if (endP > line.timeMs) ((pos - line.timeMs).toFloat() / (endP - line.timeMs)).coerceIn(0f, 1f) else 0f
                                        Box(modifier = Modifier.fillMaxWidth(frac).height(3.dp).background(if (line.chorus) subColor else accentColor))
                                    }
                                } else {
                                    Text(
                                        line.text,
                                        color = Color.White.copy(alpha = 0.40f),
                                        fontSize = 15.sp,
                                        fontFamily = fontFamily
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "プレビュー ${curIdx + 1}/${built.size}行。前後の行をタップするとその行へシークします",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp
                    )
                }
            }
            else -> {
                val built = buildLines()
                val wordLineCount = built.count { it.words.isNotEmpty() }
                val chorusLineCount = built.count { it.chorus }
                Text("タイミング ${built.size}行 ／ 単語同期 ${wordLineCount}行" + if (chorusLineCount > 0) " ／ コーラス ${chorusLineCount}行" else "", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("行・単語どちらも打たなかった行は保存されません。単語だけ打った行は、先頭の単語の時刻が行の開始になります。単語タグはアプリ内とローカル（拡張LRC）で使われ、LRCLIBには行の時刻だけが投稿されます", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                @Composable
                fun destRow(label: String, note: String, checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable(enabled = enabled) { onToggle() }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp))
                                .background(if (checked && enabled) accentColor else Color.Transparent)
                                .border(1.5.dp, if (enabled) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked && enabled) LucideIcon(LucideCheck, size = 16.dp, color = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(label, color = Color.White.copy(alpha = if (enabled) 1f else 0.4f), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(note, color = Color.White.copy(alpha = if (enabled) 0.6f else 0.3f), fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                destRow("アプリ内", "この端末のアプリ内ストレージに保存（最優先で表示）", destApp, true) { destApp = !destApp }
                destRow("ローカルファイル", "音源と同じフォルダに .lrc で保存", destLocal, canSaveLocal) { destLocal = !destLocal }
                if (!canSaveLocal) {
                    Text("ローカルファイルは、端末内の曲を再生しているときだけ選べます", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                }
                destRow("LRCLIBに投稿", "行同期を公開データベースへ投稿（編集ページと同じ仕組み）", destPublish, true) { destPublish = !destPublish }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (built.isNotEmpty() && (destApp || destLocal || destPublish)) accentColor else Color.White.copy(alpha = 0.15f))
                        .pressScale()
                        .clickable(enabled = built.isNotEmpty() && (destApp || destLocal || destPublish)) {
                            // M669: 本家には <chorus> マーカー、コーラスのタイミングはサブファイルへ
                            val enhanced = LyricsManager.buildMainLrc(built)
                            val chorusSub = LyricsManager.buildChorusSubLrc(built)
                            val lineLrc = LyricsManager.buildLineLrc(built)
                            val results = mutableListOf<String>()
                            if (destApp) {
                                onSaveInApp(enhanced, chorusSub)
                                results.add("アプリ内に保存しました")
                            }
                            if (destLocal && onSaveLocal != null) {
                                onSaveLocal(enhanced, chorusSub) { msg ->
                                    saveStatus = (if (saveStatus.isEmpty()) "" else saveStatus + "\n") +
                                        if (msg == "OK") "ローカルファイルに保存しました" else "ローカル保存に失敗: $msg"
                                }
                                results.add("ローカルファイルへ保存中…")
                            }
                            if (destPublish) {
                                onPublish(lineLrc) { msg ->
                                    saveStatus = (if (saveStatus.isEmpty()) "" else saveStatus + "\n") +
                                        if (msg == "OK") "LRCLIBに投稿しました" else "LRCLIB投稿に失敗: $msg"
                                }
                                results.add("LRCLIBへ投稿中…（計算に少し時間がかかります）")
                            }
                            saveStatus = results.joinToString("\n")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("保存する", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (saveStatus.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(saveStatus, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                EditorIconBtn(LucideX, "閉じる", accentColor = accentColor) { closeEditor() }
            }
        }

    }

    // タイミングのモード選択（M383）: タイミングページに入る時に出す
    if (showModeDialog) {
        BlurDialog(onDismissRequest = { showModeDialog = false }) {
            BlurDialogTitle(
                text = "タイミングの種類",
                fontFamily = uiFontFamily,
                icon = LucideTimer,
                onClose = { showModeDialog = false }
            )
            Spacer(Modifier.height(8.dp))
            listOf(
                Triple(0, "行同期", "行の開始をタップで打っていく"),
                Triple(1, "単語同期", "文節ごとにタップ。行の開始は最初の単語で決まる"),
                Triple(2, "文字同期", "1文字ずつタップで打っていく")
            ).forEach { (mode, label, note) ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (timingMode == mode) accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f))
                        .pressScale().clickable { selectTimingMode(mode) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LucideIcon(when (mode) { 0 -> LucideListOrdered; 2 -> LucideCaptions; else -> LucideAudioWaveform }, size = 20.dp, color = Color.White)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(note, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

}

/** 行フェーズの3行表示・行リスト用タグ（設定中／現在） */
@Composable
private fun TimingLineTag(label: String, color: Color) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(color).padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

/** M677: コーラス行を直前のメイン行と同じ枠の中で表示する（行同期用）。別パネルにはしない */
@Composable
private fun ChorusLineInline(
    text: String, stampText: String, subColor: Color, fontFamily: FontFamily?,
    leftEnabled: Boolean = true, rightEnabled: Boolean = true,
    onLeft: () -> Unit = {}, onRight: () -> Unit = {}
) {
    // M682: コーラス行の両端にも左右カーソル（第2色）
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        RowCursorBtn(left = true, color = subColor, enabled = leftEnabled) { onLeft() }
        Spacer(Modifier.width(6.dp))
        TimingLineTag("コーラス", subColor)
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp,
            fontFamily = fontFamily, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Text(stampText, color = subColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(6.dp))
        RowCursorBtn(left = false, color = subColor, enabled = rightEnabled) { onRight() }
    }
}

/** M677: コーラス行を直前のメイン行と同じ枠の中で表示する（単語／文字同期用）。別パネルにはしない */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChorusSegsInline(
    segs: List<String>,
    stampsList: List<Long?>,
    curSegIdx: Int,
    posLabel: String,
    subColor: Color,
    fontFamily: FontFamily?,
    fontSp: Float,
    leftEnabled: Boolean = true,
    rightEnabled: Boolean = true,
    onLeft: () -> Unit = {},
    onRight: () -> Unit = {}
) {
    // M682: コーラス行の両端にも左右カーソル（第2色）
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        RowCursorBtn(left = true, color = subColor, enabled = leftEnabled) { onLeft() }
        Spacer(Modifier.width(6.dp))
    Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TimingLineTag("コーラス", subColor)
            Spacer(Modifier.width(8.dp))
            Text(posLabel, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
        }
        Spacer(Modifier.height(4.dp))
        FlowRow {
            segs.forEachIndexed { si, seg ->
                val done = stampsList.getOrNull(si) != null
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(4.dp))
                        .background(if (si == curSegIdx) subColor.copy(alpha = 0.30f) else Color.Transparent)
                        .padding(horizontal = 2.dp)
                ) {
                    Text(
                        seg,
                        color = if (done) subColor else Color.White.copy(alpha = 0.92f),
                        fontSize = fontSp.sp,
                        fontFamily = fontFamily,
                        fontWeight = if (si == curSegIdx) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1, softWrap = false
                    )
                }
            }
        }
    }
        Spacer(Modifier.width(6.dp))
        RowCursorBtn(left = false, color = subColor, enabled = rightEnabled) { onRight() }
    }
}

/** 行フェーズ上部の3行表示の1行分: タグ（設定中／現在）＋歌詞フォントのテキスト */
@Composable
private fun TimingPreviewLine(
    text: String?,
    isSetting: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    fontFamily: FontFamily?,
    big: Boolean,
    lyricWeight: FontWeight,
    availDp: Float = 300f
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        if (isSetting) {
            TimingLineTag("設定中", accentColor)
            Spacer(Modifier.width(6.dp))
        }
        if (isPlaying) {
            TimingLineTag("現在", Color(0xFF43A047))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text ?: " ",
            color = if (big) Color.White else Color.White.copy(alpha = 0.40f),
            // M663: 収まらない行は小さくし、下限でも収まらなければ折り返す
            fontSize = fitFontSp(text ?: "", if (big) 20f else 13f, if (big) 14f else 11f, availDp).sp,
            fontWeight = if (big) lyricWeight else FontWeight.Normal,
            fontFamily = fontFamily,
            // M640: プレビュー行は省略せず折り返す
            modifier = Modifier.weight(1f)
        )
    }
}
