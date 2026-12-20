package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/** 出力レベルの共有値（VUメーター用、M595）。音声スレッドが書き、UIが読む */
object LevelMeterState {
    @Volatile var rms: Float = 0f
    @Volatile var peak: Float = 0f
    @Volatile var rmsL: Float = 0f
    @Volatile var rmsR: Float = 0f
    @Volatile var peakL: Float = 0f
    @Volatile var peakR: Float = 0f
    @Volatile var updatedAtMs: Long = 0L
}

/**
 * 出力レベル計測プロセッサ（M595）: チェーンの最後に置き、音は素通しで
 * RMSとピークだけを測る。ビットパーフェクト中も測る（音自体は変えない）。
 */
class LevelMeterProcessor : BaseAudioProcessor() {
    private var channelCount = 0

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channelCount = format.channelCount
        return format
    }

    override fun onReset() {
        channelCount = 0
        LevelMeterState.rms = 0f
        LevelMeterState.peak = 0f
        LevelMeterState.rmsL = 0f
        LevelMeterState.rmsR = 0f
        LevelMeterState.peakL = 0f
        LevelMeterState.peakR = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val format = inputAudioFormat
        val isFloat = format.encoding == C.ENCODING_PCM_FLOAT
        val frameSize = format.channelCount * if (isFloat) 4 else 2
        if (frameSize > 0 && (format.channelCount == 1 || format.channelCount == 2)) { try { // M618: 形式切り替え時の例外で再生が止まらないよう守る
            val src = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
            val frames = size / frameSize
            var sumSq = 0.0
            var peak = 0f
            var count = 0
            val sumSqCh = DoubleArray(2)
            val peakCh = FloatArray(2)
            val countCh = IntArray(2)
            // 全サンプルは重いので4フレームに1回だけ測る
            var f = 0
            while (f < frames) {
                for (c in 0 until format.channelCount) {
                    val v = if (isFloat) src.getFloat() else src.getShort() / 32768f
                    sumSq += (v * v).toDouble()
                    val a = if (v < 0f) -v else v
                    if (a > peak) peak = a
                    count++
                    sumSqCh[c] += (v * v).toDouble()
                    if (a > peakCh[c]) peakCh[c] = a
                    countCh[c]++
                }
                f++
                if (f < frames) {
                    val skip = minOf(3, frames - f)
                    src.position(src.position() + skip * frameSize)
                    f += skip
                }
            }
            if (count > 0) {
                LevelMeterState.rms = sqrt(sumSq / count).toFloat()
                LevelMeterState.peak = peak
                LevelMeterState.rmsL = if (countCh[0] > 0) sqrt(sumSqCh[0] / countCh[0]).toFloat() else 0f
                LevelMeterState.rmsR = if (countCh[1] > 0) sqrt(sumSqCh[1] / countCh[1]).toFloat() else LevelMeterState.rmsL
                LevelMeterState.peakL = peakCh[0]
                LevelMeterState.peakR = if (format.channelCount > 1) peakCh[1] else peakCh[0]
                LevelMeterState.updatedAtMs = System.currentTimeMillis()
            }
            } catch (_: Exception) {}
        }
        val out = replaceOutputBuffer(size)
        out.put(inputBuffer)
        out.flip()
    }
}
