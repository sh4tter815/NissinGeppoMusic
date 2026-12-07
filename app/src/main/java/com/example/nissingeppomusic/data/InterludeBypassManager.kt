package com.example.nissingeppomusic.data

/**
 * 間奏バイパス（M409）: 歌詞のタイミングから「間奏」区間を判定し、
 * VocalCancelConfig.inInterlude へ公開する。DSP 側（ボーカルキャンセルと
 * センター幅）はこのフラグを見て、間奏中だけカット系を外す。
 * 判定条件は PV の間奏判定と同じ。ただし次の行が始まる 250ms 前に解除し、
 * DSP 側のフェード（約150ms）が歌い出しに間に合うようにする。
 */
object InterludeBypassManager {

    fun update(positionMs: Long, lines: List<LyricLine>) {
        VocalCancelConfig.inInterlude = isInterlude(positionMs, lines)
    }

    fun isInterlude(positionMs: Long, lines: List<LyricLine>): Boolean {
        if (lines.isEmpty()) return false
        val idx = lines.indexOfLast { it.timeMs <= positionMs }
        val cur = lines.getOrNull(idx)
        val next = lines.getOrNull(idx + 1)
        return when {
            cur == null -> {
                val first = lines.first().timeMs
                first > 5000L && positionMs < first - 250L
            }
            next == null -> (positionMs - cur.timeMs) > 15000L
            else -> (next.timeMs - cur.timeMs) > interludeThresholdMs(lines) &&
                (positionMs - cur.timeMs) > 10000L &&
                positionMs < next.timeMs - 250L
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
