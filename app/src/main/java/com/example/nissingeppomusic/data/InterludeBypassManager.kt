package com.example.nissingeppomusic.data

/**
 * 歌詞行が音符記号だけ（〈♪〉・♪ など）かどうか。こういう行は歌唱行ではなく
 * 間奏マーカーとして扱う（M411）。
 */
fun isNoteOnlyLyricLine(text: String): Boolean {
    val t = text.filter { !it.isWhitespace() && it !in "〈〉()（）[]［］【】{}｛｝「」『』\"'" }
    return t.isNotEmpty() && t.all { it == '♪' || it == '♫' || it == '♩' || it == '♬' }
}

/**
 * 間奏バイパス（M409）: 歌詞のタイミングから「間奏」区間を判定し、
 * VocalCancelConfig.inInterlude へ公開する。DSP 側（ボーカルキャンセルと
 * センター幅）はこのフラグを見て、間奏中だけカット系を外す。
 * 判定条件は PV の間奏判定と同じ。ただし次の行が始まる 1 秒前に解除し、
 * DSP 側のフェード（時定数 300ms、M411）が歌い出しまでに完了するようにする。
 * 〈♪〉だけの行は間奏マーカーとして扱い、その区間は無条件で間奏にする（M411）。
 */
object InterludeBypassManager {

    fun update(positionMs: Long, lines: List<LyricLine>) {
        VocalCancelConfig.inInterlude = isInterlude(positionMs, lines)
    }

    fun isInterlude(positionMs: Long, lines: List<LyricLine>): Boolean {
        if (lines.isEmpty()) return false
        val rawIdx = lines.indexOfLast { it.timeMs <= positionMs }
        val rawCur = lines.getOrNull(rawIdx)
        if (rawCur != null && isNoteOnlyLyricLine(rawCur.text)) {
            // 〈♪〉マーカーの区間は間奏。次の歌唱行の 1 秒前まで
            val nextSung = lines.drop(rawIdx + 1).firstOrNull { !isNoteOnlyLyricLine(it.text) }
            return nextSung == null || positionMs < nextSung.timeMs - 1000L
        }
        val sung = if (lines.any { isNoteOnlyLyricLine(it.text) }) lines.filter { !isNoteOnlyLyricLine(it.text) } else lines
        if (sung.isEmpty()) return true
        val idx = sung.indexOfLast { it.timeMs <= positionMs }
        val cur = sung.getOrNull(idx)
        val next = sung.getOrNull(idx + 1)
        return when {
            cur == null -> {
                val first = sung.first().timeMs
                first > 5000L && positionMs < first - 1000L
            }
            next == null -> (positionMs - cur.timeMs) > 15000L
            else -> (next.timeMs - cur.timeMs) > interludeThresholdMs(sung) &&
                (positionMs - cur.timeMs) > 10000L &&
                positionMs < next.timeMs - 1000L
        }
    }

    /** PV の lyricInterludeThresholdMs と同じ式（平均行間 + 10秒）。 */
    private fun interludeThresholdMs(lines: List<LyricLine>): Long {
        if (lines.size < 2) return Long.MAX_VALUE / 4
        var sum = 0L
        for (i in 0 until lines.size - 1) sum += (lines[i + 1].timeMs - lines[i].timeMs).coerceAtLeast(0L)
        return sum / (lines.size - 1) + 10000L
    }
}
