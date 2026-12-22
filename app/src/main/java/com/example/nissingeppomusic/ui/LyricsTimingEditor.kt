package com.example.nissingeppomusic.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.example.nissingeppomusic.ui.components.LucideRotateCcw
import com.example.nissingeppomusic.ui.components.LucideDraw
import com.example.nissingeppomusic.ui.components.LucideRepeat
import com.example.nissingeppomusic.ui.components.LucideSkipBack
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

/** 文字ごとの区切り（空白は直前の文字に付ける） */
private fun splitSegmentsChar(text: String): List<String> {
    val segs = mutableListOf<String>()
    for (c in text) {
        if ((c == ' ' || c == '　') && segs.isNotEmpty()) {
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

@Composable
private fun SmallButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .pressScale()
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false)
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
    fontFamily: FontFamily?,
    enFontFamily: FontFamily? = null,
    uiFontFamily: FontFamily? = null,
    lyricWeight: FontWeight,
    topPaddingDp: Dp = 0.dp,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    canSaveLocal: Boolean,
    onSaveInApp: (String) -> Unit,
    onSaveLocal: ((String, (String) -> Unit) -> Unit)?,
    onPublish: (String, (String) -> Unit) -> Unit,
    onClose: () -> Unit
) {
    var phase by remember { mutableStateOf(0) }
    // タイミングのモード（M383: 0=行同期、1=単語同期）と、モード選択ダイアログの表示状態
    var timingMode by remember { mutableStateOf(0) }
    var showModeDialog by remember { mutableStateOf(false) }
    // M556: 単語同期を選んだら続けて区切り（単語ごと/文字ごと）を曲全体で選ぶポップアップ
    var showSegDialog by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf(sourceLines.joinToString("\n")) }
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
        val parsed = textDraft.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (parsed == texts) return
        if (parsed.size == texts.size) {
            // 行数が同じなら行の時刻はそのまま使える。文面が変わった行だけ、単語同期をリセットする
            val changed = texts.indices.filter { texts[it] != parsed[it] }
            texts = parsed
            if (changed.isNotEmpty()) {
                wordStamps = wordStamps.filterKeys { it !in changed }
                customSegs = customSegs.filterKeys { it !in changed }
            }
            segEditMode = false
            return
        }
        // 行数が変わったときは従来どおり全リセット
        texts = parsed
        stamps = List(parsed.size) { null }
        wordStamps = emptyMap()
        charModeAll = false
        customSegs = emptyMap()
        segEditMode = false
        curLine = 0
        wordLinePos = 0
        curSeg = 0
    }

    fun closeEditor() {
        if (speed != initialSpeed) onSetSpeed(initialSpeed)
        onClose()
    }

    // ページ遷移（M383）: テキストを離れる時は下書きを反映し、タイミングに入る時はモード選択ダイアログを出す
    fun goToPhase(idx: Int) {
        if (idx == phase) return
        if (phase == 0 && idx != 0) applyTextDraft()
        if (idx == 1) showModeDialog = true
        phase = idx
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
                for (si in segs.indices) {
                    val sStart = ws.getOrNull(si)
                    if (sStart != null) {
                        words.add(LyricWord(prefix + segs[si], sStart, sStart))
                        prefix = ""
                    } else if (words.isNotEmpty()) {
                        val last = words.last()
                        words[words.lastIndex] = last.copy(text = last.text + segs[si])
                    } else {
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
                val nextLineStart = targetIdx.filter { it > li }.minOrNull()?.let { startOf(it) }
                for (wi in words.indices) {
                    val e = words.getOrNull(wi + 1)?.startMs ?: nextLineStart ?: (words[wi].startMs + 3000L)
                    words[wi] = words[wi].copy(endMs = if (e > words[wi].startMs) e else words[wi].startMs + 1L)
                }
            }
            out.add(LyricLine(lineStart, texts[li], words))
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

    // 縦画面では上流の共通ヘッダー（SongInfoHeader）と重ならないよう、タイトルをヘッダーの下から始める（M255）
    val editorConfig = LocalConfiguration.current
    val editorTopPad = if (editorConfig.screenWidthDp > editorConfig.screenHeightDp) topPaddingDp + 42.dp else topPaddingDp + 52.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F14))
            .padding(start = 20.dp, end = 20.dp, top = editorTopPad, bottom = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("歌詞データ作成/投稿", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier.size(40.dp).pressScale().clickable { closeEditor() },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(LucideX, size = 24.dp, color = Color.White.copy(alpha = 0.85f))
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
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = if (phase == idx) accentColor else Color.White.copy(alpha = 0.55f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // 再生コントロール
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorIconButton(LucideSkipBack, false, accentColor) { onSeek(0L) }
            Spacer(Modifier.width(8.dp))
            SmallButton("-5") { onSeek((currentPositionMs - 5000L).coerceAtLeast(0L)) }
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
            SmallButton("+5") { onSeek(currentPositionMs + 5000L) }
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
        Spacer(Modifier.height(14.dp))

        when (phase) {
            0 -> {
                Text("1行が歌詞の1行になるよう、テキストを整えてください。行数を変えなければ行の時刻は残ります（文面を直した行だけ単語同期がリセット）", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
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
            }
            1 -> {
                // タイミング（M383: 行／単語を1ページに統合。モードは入る時のダイアログで選ぶ）
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (timingMode == 0) "行同期" else "単語同期",
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(10.dp))
                    SmallButton("モード変更") { showModeDialog = true }
                    if (timingMode == 1) {
                        Spacer(Modifier.weight(1f))
                        EditorChip("区切り編集", segEditMode, accentColor) {
                            segEditMode = !segEditMode
                            editSegSel = curSeg
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (timingMode == 0) {
                // 打刻で現在の行が進んだら、一覧も追随してスクロールする
                LaunchedEffect(curLine) {
                    if (texts.isNotEmpty()) {
                        lineListState.animateScrollToItem((curLine - 1).coerceIn(0, texts.size - 1))
                    }
                }
                val prevText = texts.getOrNull(curLine - 1)
                val curText = texts.getOrNull(curLine)
                val nextText = texts.getOrNull(curLine + 1)
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp)
                ) {
                    TimingPreviewLine(
                        text = prevText,
                        isSetting = false,
                        isPlaying = prevText != null && playingIdx == curLine - 1,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        big = false,
                        lyricWeight = lyricWeight
                    )
                    Spacer(Modifier.height(6.dp))
                    TimingPreviewLine(
                        text = curText ?: "（おわり）",
                        isSetting = true,
                        isPlaying = playingIdx == curLine,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        big = true,
                        lyricWeight = lyricWeight
                    )
                    Spacer(Modifier.height(6.dp))
                    TimingPreviewLine(
                        text = nextText,
                        isSetting = false,
                        isPlaying = nextText != null && playingIdx == curLine + 1,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        big = false,
                        lyricWeight = lyricWeight
                    )
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(16.dp)).background(accentColor)
                        .pressScale()
                        .clickable(enabled = curText != null) {
                            val m = stamps.toMutableList()
                            m[curLine] = currentPositionMs
                            stamps = m
                            if (curLine < texts.size - 1) curLine++
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("タップ（行の開始）", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f))
                            .pressScale()
                            .clickable {
                                val target = (curLine downTo 0).firstOrNull { stamps.getOrNull(it) != null }
                                if (target != null) {
                                    val m = stamps.toMutableList()
                                    m[target] = null
                                    stamps = m
                                    curLine = target
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LucideIcon(LucideRotateCcw, size = 15.dp, color = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("戻る", color = Color.White, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    SmallButton("全体 −0.1秒") { stamps = stamps.map { s -> s?.let { (it - 100L).coerceAtLeast(0L) } } }
                    Spacer(Modifier.width(8.dp))
                    SmallButton("全体 ＋0.1秒") { stamps = stamps.map { s -> s?.plus(100L) } }
                    Spacer(Modifier.width(8.dp))
                    SmallButton("間奏ここから") { interludeStamps = (interludeStamps + currentPositionMs).distinct().sorted() }
                    Spacer(Modifier.width(8.dp))
                    SmallButton("リセット") {
                        stamps = List(texts.size) { null }
                        curLine = 0
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(state = lineListState, modifier = Modifier.weight(1f)) {
                    itemsIndexed(texts) { idx, lineText ->
                        val st = stamps.getOrNull(idx)
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (idx == curLine) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable { curLine = idx }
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
                            if (idx == curLine) {
                                TimingLineTag("設定中", accentColor)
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
                } else {
                // 単語同期は全行が対象（M383: 行の時刻が無くても、最初の単語が行頭になる）
                val targets = texts.indices.toList()
                if (targets.isEmpty()) {
                    Text("歌詞のテキストがありません", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                } else {
                    val lineIdx = targets.getOrElse(wordLinePos.coerceIn(0, targets.size - 1)) { targets.last() }
                    val segs = segmentsOf(lineIdx)
                    val ws = wordStamps[lineIdx] ?: List(segs.size) { null }
                    Text("単語同期 ${wordLinePos + 1}/${targets.size}行", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    if (!segEditMode) {
                    // M557: 現在再生中の区切りに▼現在、設定中の区切りに四角い背景＋▼設定中
                    val playingSeg = if (playingIdx == lineIdx) {
                        ws.indices.lastOrNull { (ws[it] ?: Long.MAX_VALUE) <= currentPositionMs } ?: -1
                    } else -1
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp)
                    ) {
                        FlowRow {
                            segs.forEachIndexed { si, seg ->
                                val done = ws.getOrNull(si) != null
                                val isCur = si == curSeg
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        if (si == playingSeg) "▼現在" else " ",
                                        color = Color(0xFF43A047), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, softWrap = false
                                    )
                                    Text(
                                        if (isCur) "▼設定中" else " ",
                                        color = accentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, softWrap = false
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
                                            fontSize = 26.sp,
                                            fontFamily = fontFamily,
                                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1, softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Spacer(Modifier.weight(1f)) // M628: ボタンを下寄せ固定
                    Box(
                        modifier = Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(16.dp)).background(accentColor)
                            .pressScale()
                            .clickable(enabled = curSeg < segs.size) {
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
                        Text("タップ（単語の開始）", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row {
                        SmallButton("戻る") {
                            // M627: 行の先頭で戻るを押したら前の行の最後の単語を選択
                            if (curSeg == 0 && wordLinePos > 0) {
                                wordLinePos--
                                curSeg = (segmentsOf(targets[wordLinePos]).size - 1).coerceAtLeast(0)
                                editSegSel = curSeg
                            } else {
                            val m = wordStamps.toMutableMap()
                            val list = (m[lineIdx] ?: List(segs.size) { null }).toMutableList()
                            val target = (curSeg downTo 0).firstOrNull { list.getOrNull(it) != null }
                                ?: (segs.size - 1 downTo 0).firstOrNull { list.getOrNull(it) != null }
                            if (target != null) {
                                list[target] = null
                                m[lineIdx] = list
                                wordStamps = m
                                curSeg = target
                            }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        SmallButton("この行は単語なし") {
                            val m = wordStamps.toMutableMap()
                            m.remove(lineIdx)
                            wordStamps = m
                            curSeg = 0
                            if (wordLinePos < targets.size - 1) wordLinePos++
                        }
                        Spacer(Modifier.width(8.dp))
                        // M647: 単語同期側にも間奏ボタン
                        SmallButton("間奏ここから") { interludeStamps = (interludeStamps + currentPositionMs).distinct().sorted() }
                        Spacer(Modifier.weight(1f))
                        SmallButton("前の行") {
                            if (wordLinePos > 0) {
                                wordLinePos--
                                curSeg = 0
                                editSegSel = 0
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        SmallButton("次の行") {
                            if (wordLinePos < targets.size - 1) {
                                wordLinePos++
                                curSeg = 0
                                editSegSel = 0
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("区切りは全行共通で「自動」（空白・句読点・助詞）か「文字ごと」。打たなかった区切りは前後の単語に吸収されます", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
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
                            SmallButton("前と結合") { mergeSeg(lineIdx, editSegSel, withNext = false) }
                            Spacer(Modifier.width(8.dp))
                            SmallButton("次と結合") { mergeSeg(lineIdx, editSegSel, withNext = true) }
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
                    val curIdx = built.indexOfLast { it.timeMs <= pos }.let { if (it < 0) 0 else it }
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
                        modifier = Modifier.fillMaxWidth().height(460.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        itemsIndexed(built) { idx, line ->
                            val isCur = idx == curIdx
                            Column(modifier = Modifier.fillMaxWidth().clickable { onSeek(line.timeMs) }.padding(vertical = 6.dp)) {
                                if (isCur) {
                                    KaraokeLyricText(
                                        line = line,
                                        positionMs = pos,
                                        sungColor = accentColor,
                                        baseColor = Color.White.copy(alpha = 0.92f),
                                        fontSize = 26.sp,
                                        fontWeight = lyricWeight,
                                        fontFamily = fontFamily,
                                        lineHeight = 34.sp,
                                        lineEndMs = built.getOrNull(idx + 1)?.timeMs ?: -1L
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.15f))) {
                                        val nx = built.getOrNull(idx + 1)
                                        val frac = if (nx != null && nx.timeMs > line.timeMs) ((pos - line.timeMs).toFloat() / (nx.timeMs - line.timeMs)).coerceIn(0f, 1f) else 0f
                                        Box(modifier = Modifier.fillMaxWidth(frac).height(3.dp).background(accentColor))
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
                Text("タイミング ${built.size}行 ／ 単語同期 ${wordLineCount}行", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
                            val enhanced = LyricsManager.buildEnhancedLrc(built)
                            val lineLrc = LyricsManager.buildLineLrc(built)
                            val results = mutableListOf<String>()
                            if (destApp) {
                                onSaveInApp(enhanced)
                                results.add("アプリ内に保存しました")
                            }
                            if (destLocal && onSaveLocal != null) {
                                onSaveLocal(enhanced) { msg ->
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
                SmallButton("閉じる") { closeEditor() }
            }
        }

        // ページ送り（M383）: 画面下の戻る／次へ
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (phase > 0) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White.copy(alpha = 0.10f))
                        .pressScale().clickable { goToPhase(phase - 1) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("戻る", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.weight(1f))
            if (phase < 3) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(accentColor)
                        .pressScale().clickable { goToPhase(phase + 1) }
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LucideIcon(LucidePlay, size = 15.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("次へ", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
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
                Triple(1, "単語同期", "単語ごとにタップ。行の開始は最初の単語で決まる")
            ).forEach { (mode, label, note) ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (timingMode == mode) accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f))
                        .pressScale().clickable {
                            timingMode = mode
                            showModeDialog = false
                            // M556: 単語同期のときは続けて区切りを曲全体で選ぶ
                            if (mode == 1) showSegDialog = true
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LucideIcon(if (mode == 0) LucideListOrdered else LucideAudioWaveform, size = 20.dp, color = Color.White)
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

    // 区切りの選択（M556）: 単語同期を選んだ直後に、曲全体で単語ごと/文字ごとを選ぶ
    if (showSegDialog) {
        BlurDialog(onDismissRequest = { showSegDialog = false }) {
            BlurDialogTitle(
                text = "区切りの単位",
                fontFamily = uiFontFamily,
                icon = LucideAudioWaveform,
                onClose = { showSegDialog = false }
            )
            Spacer(Modifier.height(8.dp))
            listOf(
                Triple(false, "単語ごと", "形態素解析で文節ごとに自動で区切る"),
                Triple(true, "文字ごと", "1文字ずつタップで打っていく")
            ).forEach { (charMode, label, note) ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (charModeAll == charMode) accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f))
                        .pressScale().clickable {
                            // M586: 前回の文字同期の区切り（1文字ずつ）が残っていると
                            // 単語ごとを選んでも文字ごとのままになるため、単位が変わる時は切り直す
                            val preloadCharSegs = customSegs.values.any { segs -> segs.isNotEmpty() && segs.all { it.length == 1 } }
                            if (!charMode && customSegs.isNotEmpty()) {
                                // M599: 既存の単語区切り（取得元由来など）が残っていると
                                // 形態素解析が効かないため、単語ごと選択時は文節で切り直す。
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
                                wordStamps = remapped
                                curSeg = 0
                            } else if (charModeAll != charMode || preloadCharSegs != charMode) {
                                charModeAll = charMode
                                segEditMode = false
                                customSegs = emptyMap()
                                wordStamps = emptyMap()
                                curSeg = 0
                            }
                            showSegDialog = false
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LucideIcon(if (charMode) LucideListOrdered else LucideAudioWaveform, size = 20.dp, color = Color.White)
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

/** 行フェーズ上部の3行表示の1行分: タグ（設定中／現在）＋歌詞フォントのテキスト */
@Composable
private fun TimingPreviewLine(
    text: String?,
    isSetting: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    fontFamily: FontFamily?,
    big: Boolean,
    lyricWeight: FontWeight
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
            fontSize = if (big) 20.sp else 13.sp,
            fontWeight = if (big) lyricWeight else FontWeight.Normal,
            fontFamily = fontFamily,
            // M640: プレビュー行は省略せず折り返す
            modifier = Modifier.weight(1f)
        )
    }
}
