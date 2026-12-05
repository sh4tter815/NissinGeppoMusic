package com.example.nissingeppomusic.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** ガイドメロディ表示のライブ設定（M330）。 */
object GuideMelodyConfig {
    @Volatile
    var enabled: Boolean = false
}

/**
 * ガイドメロディ解析（M330）。
 *
 * ボーカルキャンセルで「消した音」（センター声の推定 = mid − outMid）を
 * VocalCancelProcessor から受け取り、声の音程を推定する。解析は
 * 4分の1にダウンサンプルした自己相関ベース。センターにはキック・スネア・
 * ベースも混ざるため誤検出は出る前提で、中央値フィルタでならして
 * 「ガイドとして使える精度」を狙う。
 *
 * 結果は [history]（直近フレームの音程履歴、null=無音/不明）と
 * [currentNote]（現在の音名、MIDI番号）で公開し、UI が購読する。
 */
object GuideMelodyManager {
    val history = MutableStateFlow<List<Int?>>(emptyList())
    val currentNote = MutableStateFlow<Int?>(null)

    private const val HISTORY_FRAMES = 56
    private const val WIN = 2048
    private const val HOP = 1024
    private const val DS = 4

    private val buf = FloatArray(WIN)
    private var filled = 0
    private val dsBuf = FloatArray(WIN / DS)
    private val recentRaw = mutableListOf<Int?>()

    @Synchronized
    fun reset() {
        filled = 0
        recentRaw.clear()
        history.value = emptyList()
        currentNote.value = null
    }

    /** 消した音をフレーム単位で受け取る（オーディオスレッドから呼ばれる）。 */
    @Synchronized
    fun onRemovedSamples(samples: FloatArray, count: Int, sampleRate: Int) {
        if (!GuideMelodyConfig.enabled || sampleRate <= 0) return
        var idx = 0
        while (idx < count) {
            val take = minOf(WIN - filled, count - idx)
            System.arraycopy(samples, idx, buf, filled, take)
            filled += take
            idx += take
            if (filled == WIN) {
                analyze(sampleRate)
                System.arraycopy(buf, HOP, buf, 0, WIN - HOP)
                filled = WIN - HOP
            }
        }
    }

    private fun analyze(sampleRate: Int) {
        val n = WIN / DS
        var energy = 0f
        for (i in 0 until n) {
            val v = buf[i * DS]
            dsBuf[i] = v
            energy += v * v
        }
        val rms = sqrt(energy / n)
        val raw: Int? = if (rms < 0.02f) null else detectPitch(sampleRate.toFloat() / DS, n)
        recentRaw.add(raw)
        while (recentRaw.size > 5) recentRaw.removeAt(0)
        val note = smoothNote()
        val h = history.value + note
        history.value = if (h.size > HISTORY_FRAMES) h.drop(h.size - HISTORY_FRAMES) else h
        currentNote.value = note
    }

    /** 直近5フレームの中央値でならす。材料が少ない間は直前の表示を保持する。 */
    private fun smoothNote(): Int? {
        val vals = recentRaw.filterNotNull()
        if (vals.isEmpty()) return null
        if (vals.size < 3) return currentNote.value ?: vals.last()
        val sorted = vals.sorted()
        return sorted[sorted.size / 2]
    }

    private fun detectPitch(fs: Float, n: Int): Int? {
        val minLag = maxOf(2, (fs / 1200f).toInt())
        val maxLag = minOf(n / 2, (fs / 70f).toInt())
        if (maxLag <= minLag) return null
        var e0 = 0f
        for (i in 0 until n - maxLag) e0 += dsBuf[i] * dsBuf[i]
        if (e0 <= 1e-9f) return null
        var bestLag = -1
        var bestVal = 0f
        for (lag in minLag..maxLag) {
            var s = 0f
            for (i in 0 until n - lag) s += dsBuf[i] * dsBuf[i + lag]
            val v = s / e0
            if (v > bestVal) {
                bestVal = v
                bestLag = lag
            }
        }
        if (bestLag < 0 || bestVal < 0.5f) return null
        fun ac(l: Int): Float {
            if (l < 1 || l > maxLag) return 0f
            var s = 0f
            for (i in 0 until n - l) s += dsBuf[i] * dsBuf[i + l]
            return s / e0
        }
        val a = ac(bestLag - 1)
        val b = ac(bestLag)
        val c = ac(bestLag + 1)
        val denom = a - 2f * b + c
        val shift = if (denom != 0f) 0.5f * (a - c) / denom else 0f
        val f = fs / (bestLag + shift)
        if (f <= 0f) return null
        val midi = 69.0 + 12.0 * (ln(f / 440.0) / ln(2.0))
        return midi.roundToInt()
    }
}
