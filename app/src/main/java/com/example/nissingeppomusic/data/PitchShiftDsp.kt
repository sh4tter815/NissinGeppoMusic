package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.cos

/**
 * ピッチシフトプロセッサ（M311）。
 * キー変更と432Hzの音程変換を、プレイヤー標準の音程変換（PlaybackParameters）には
 * 任せず自前で処理する。標準変換は音程を下げる倍率で再生が詰まる不具合が実機で
 * 確認されたため（-1〜-3でフリーズし、キー復帰や曲変更でも直らず、+側は無事）、
 * その経路自体を使わない。
 * 方式: OLAタイムストレッチ（Hann窓 2048／ホップ512）で長さを倍率ぶん伸縮し、
 * 線形補間リサンプルで元の長さに戻して音程だけを変える。位相合わせ（WSOLA）は
 * 行わない簡易OLAのため、マイナス側では音に揺れが出る場合がある（実機で評価し、
 * 気になるようなら次便で位相合わせを足す）。
 * 遅延は (FRAME-HOP) サンプルで PlaybackTuningConfig.frameLatencyMs に公開し、
 * 歌詞側は MusicPlayerManager が再生位置から差し引いて補償する。
 * 倍率1（キー±0・432Hzオフ・ビットパーフェクト時）は無加工で通す（遅延ゼロ）。
 * 対応はモノラル／ステレオ、それ以外はそのまま通す。
 */
class PitchShiftProcessor : BaseAudioProcessor() {

    companion object {
        private const val FRAME = 2048
        private const val HOP = 512
    }

    /** チャンネル別サンプルの簡易リングキュー。 */
    private class FloatQueue {
        private var buf = FloatArray(8192)
        private var head = 0
        var size = 0
            private set

        fun clear() {
            head = 0
            size = 0
        }

        private fun grow(need: Int) {
            if (size + need <= buf.size) return
            var cap = buf.size
            while (cap < size + need) cap *= 2
            val nb = FloatArray(cap)
            for (i in 0 until size) nb[i] = buf[(head + i) % buf.size]
            buf = nb
            head = 0
        }

        fun offer(v: Float) {
            grow(1)
            buf[(head + size) % buf.size] = v
            size++
        }

        fun offer(src: FloatArray, off: Int, len: Int) {
            grow(len)
            for (i in 0 until len) buf[(head + size + i) % buf.size] = src[off + i]
            size += len
        }

        fun peek(i: Int): Float = buf[(head + i) % buf.size]

        fun poll(n: Int) {
            val d = minOf(n, size)
            head = (head + d) % buf.size
            size -= d
        }
    }

    private var sampleRate = 44100
    private var channelCount = 0
    private var window = FloatArray(0)

    private var inQ = arrayOf<FloatQueue>()
    private var fedBase = 0L
    private var anaNext = 0L
    private var synBuf = arrayOf<FloatArray>()
    private var envBuf = FloatArray(0)
    private var synBase = 0L
    private var synNext = 0L
    private var synEmit = 0L
    private var synQ = arrayOf<FloatQueue>()
    private var synQBase = 0L
    private var phase = 0.0
    private var outQ = arrayOf<FloatQueue>()
    private var wasActive = false
    private var flushing = false

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = format.sampleRate
        channelCount = format.channelCount
        window = FloatArray(FRAME) { i -> (0.5 - 0.5 * cos(2.0 * PI * i / FRAME)).toFloat() }
        PlaybackTuningConfig.frameLatencyMs = (FRAME - HOP) * 1000 / sampleRate.coerceAtLeast(1)
        resetDsp()
        return format
    }

    override fun onFlush() {
        resetDsp()
        wasActive = false
    }

    override fun onReset() {
        channelCount = 0
        resetDsp()
        wasActive = false
    }

    private fun resetDsp() {
        val ch = if (channelCount == 1 || channelCount == 2) channelCount else 0
        inQ = Array(ch) { FloatQueue() }
        synQ = Array(ch) { FloatQueue() }
        outQ = Array(ch) { FloatQueue() }
        synBuf = Array(ch) { FloatArray(FRAME * 4) }
        envBuf = FloatArray(FRAME * 4)
        fedBase = 0L
        anaNext = 0L
        synBase = 0L
        synNext = 0L
        synEmit = 0L
        synQBase = 0L
        phase = 0.0
        flushing = false
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val format = inputAudioFormat
        val factor = PlaybackTuningConfig.pitchFactor()
        val active = factor != 1f && (channelCount == 1 || channelCount == 2)
        if (!active) {
            if (wasActive) {
                resetDsp()
                wasActive = false
            }
            val out = replaceOutputBuffer(size)
            out.put(inputBuffer)
            out.flip()
            return
        }
        if (!wasActive) {
            resetDsp()
            wasActive = true
        }
        val isFloat = format.encoding == C.ENCODING_PCM_FLOAT
        val frameSize = channelCount * if (isFloat) 4 else 2
        if (frameSize <= 0) {
            val out = replaceOutputBuffer(size)
            out.put(inputBuffer)
            out.flip()
            return
        }
        val frames = size / frameSize
        val src = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
        val scratch = Array(channelCount) { FloatArray(frames) }
        for (f in 0 until frames) {
            for (ch in 0 until channelCount) {
                scratch[ch][f] = if (isFloat) src.getFloat() else src.getShort() / 32768f
            }
        }
        if (src.hasRemaining()) src.position(src.limit())
        inputBuffer.position(inputBuffer.limit())
        for (ch in 0 until channelCount) inQ[ch].offer(scratch[ch], 0, frames)
        processStretch(factor)
        resample(factor, endOfStream = false)
        drainOutput(frames, isFloat)
    }

    override fun onQueueEndOfStream() {
        if (!wasActive) return
        flushing = true
        val factor = PlaybackTuningConfig.pitchFactor()
        // ストレッチャの尾を吐き出させるため、ゼロを FRAME 分流し込む
        val zeros = FloatArray(FRAME)
        for (ch in 0 until channelCount) inQ[ch].offer(zeros, 0, FRAME)
        processStretch(factor)
        resample(factor, endOfStream = true)
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val frames = if (channelCount > 0) outQ[0].size else 0
        if (frames > 0) drainOutput(frames, isFloat)
    }

    /** 入力キューからフレームを切り出し、窓をかけてストレッチ側へ重ね合わせる。 */
    private fun processStretch(factor: Float) {
        val hs = (HOP * factor).roundToInt().coerceAtLeast(1)
        while (true) {
            val off = anaNext - fedBase
            if (off < 0L) {
                anaNext = fedBase
                continue
            }
            if (inQ[0].size - off < FRAME) break
            slideSynIfNeeded()
            val dst = (synNext - synBase).toInt()
            for (ch in 0 until channelCount) {
                val q = inQ[ch]
                val buf = synBuf[ch]
                for (i in 0 until FRAME) {
                    buf[dst + i] += q.peek((off + i).toInt()) * window[i]
                }
            }
            for (i in 0 until FRAME) envBuf[dst + i] += window[i]
            anaNext += HOP
            synNext += hs
            // 先頭の入力はもう読まれないので捨てる
            val drop = (anaNext - fedBase).toInt()
            if (drop > 0) {
                for (ch in 0 until channelCount) inQ[ch].poll(drop)
                fedBase = anaNext
            }
            finalizeStretched()
        }
        if (flushing) finalizeStretched()
    }

    /** 完成したストレッチサンプルを確定キューへ移す。 */
    private fun finalizeStretched() {
        val bound = if (flushing) synNext + FRAME else synNext
        while (synEmit < bound) {
            val idx = (synEmit - synBase).toInt()
            if (idx < 0 || idx >= envBuf.size) break
            val env = envBuf[idx]
            for (ch in 0 until channelCount) {
                synQ[ch].offer(if (env > 1e-4f) synBuf[ch][idx] / env else 0f)
            }
            synEmit++
        }
        slideSynIfNeeded()
    }

    /** synBuf の先頭側が空いたら左へ詰める（座標は synBase で管理）。 */
    private fun slideSynIfNeeded() {
        val shift = (synEmit - synBase).toInt()
        if (shift < FRAME) return
        for (ch in 0 until channelCount) {
            synBuf[ch].copyInto(synBuf[ch], 0, shift, synBuf[ch].size)
            synBuf[ch].fill(0f, synBuf[ch].size - shift, synBuf[ch].size)
        }
        envBuf.copyInto(envBuf, 0, shift, envBuf.size)
        envBuf.fill(0f, envBuf.size - shift, envBuf.size)
        synBase = synEmit
    }

    /** 確定済みストレッチ列を線形補間でリサンプルし、出力キューへ積む。 */
    private fun resample(factor: Float, endOfStream: Boolean) {
        if (channelCount == 0 || synQ.isEmpty()) return
        while (true) {
            val availLast = synQBase + synQ[0].size - 1
            val i0 = floor(phase).toLong()
            if (i0 < synQBase) {
                phase = synQBase.toDouble()
                continue
            }
            val hasNext = i0 + 1 <= availLast
            if (!hasNext && !endOfStream) break
            if (i0 > availLast) break
            val frac = (phase - i0).toFloat()
            val o = (i0 - synQBase).toInt()
            for (ch in 0 until channelCount) {
                val a = synQ[ch].peek(o)
                val b = if (hasNext) synQ[ch].peek(o + 1) else a
                outQ[ch].offer(a + (b - a) * frac)
            }
            phase += factor
            if (!hasNext) break
        }
        val drop = (floor(phase).toLong() - synQBase).toInt()
        if (drop > 0) {
            for (ch in 0 until channelCount) synQ[ch].poll(drop)
            synQBase += drop
        }
    }

    /** 出力キューから最大 maxFrames フレームを取り出して出力バッファへ書く。 */
    private fun drainOutput(maxFrames: Int, isFloat: Boolean) {
        if (channelCount == 0) return
        val frames = minOf(maxFrames, outQ[0].size)
        if (frames <= 0) {
            val out = replaceOutputBuffer(0)
            out.flip()
            return
        }
        val frameSize = channelCount * if (isFloat) 4 else 2
        val out = replaceOutputBuffer(frames * frameSize)
        for (f in 0 until frames) {
            for (ch in 0 until channelCount) {
                val v = outQ[ch].peek(f).coerceIn(-1f, 1f)
                if (isFloat) out.putFloat(v) else out.putShort((v * 32767f).toInt().toShort())
            }
        }
        for (ch in 0 until channelCount) outQ[ch].poll(frames)
        out.flip()
    }
}
