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
 * 方式: WSOLAタイムストレッチ（Hann窓 2048／ホップ512）で長さを倍率ぶん伸縮し、
 * 線形補間リサンプルで元の長さに戻して音程だけを変える。各フレームの接続位置は
 * 波形の似ている位置（相互相関が最大）を探して選ぶため、簡易OLAで発生する
 * 位相干渉（フェーザーのような音）は大幅に抑えられる（M314で簡易OLAから変更。
 * 簡易OLAは実機でフェーザー音が強く、基本周波数が相殺される場合もあった）。
 * 遅延は (FRAME-HOP) サンプルで PlaybackTuningConfig.frameLatencyMs に公開し、
 * 歌詞側は MusicPlayerManager が再生位置から差し引いて補償する。
 * 倍率1（キー±0・432Hzオフ・ビットパーフェクト時）は無加工で通す（遅延ゼロ）。
 * 対応はモノラル／ステレオ、それ以外はそのまま通す。
 */
class PitchShiftProcessor : BaseAudioProcessor() {

    companion object {
        private const val FRAME = 2048
        private const val HOP = 512

        /** WSOLA の接続位置の探索範囲（±サンプル）。 */
        private const val SEARCH = 256

        /** 相関を取る重なりサンプル数の上限（負荷対策）。 */
        private const val CORR_LEN = 512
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
    private var tail = arrayOf<FloatArray>()
    private var tailEnv = FloatArray(0)
    /** 探索の参照波形と候補入力のコピー先（M318の負荷対策用スクラッチ）。 */
    private var refBuf = arrayOf<FloatArray>()
    private var flatIn = arrayOf<FloatArray>()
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
        tail = Array(ch) { FloatArray(FRAME) }
        tailEnv = FloatArray(FRAME)
        refBuf = Array(ch) { FloatArray(FRAME) }
        flatIn = Array(ch) { FloatArray(FRAME + 2 * SEARCH) }
        fedBase = 0L
        anaNext = 0L
        synQBase = 0L
        phase = 0.0
        flushing = false
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val format = inputAudioFormat
        val pitchF = PlaybackTuningConfig.pitchFactor()
        val speedF = PlaybackTuningConfig.speedFactor()
        val active = (pitchF != 1f || speedF != 1f) && (channelCount == 1 || channelCount == 2)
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
        // M319: ストレッチ倍率 = ピッチ倍率 / スピード。リサンプル倍率はピッチ倍率のみ。
        // スピードだけのときはリサンプルが等倍になり、再生時間だけが 1/speed 倍になる
        processStretch(pitchF / speedF)
        resample(pitchF, endOfStream = false)
        drainOutput(frames, isFloat)
    }

    override fun onQueueEndOfStream() {
        if (!wasActive) return
        flushing = true
        val pitchF = PlaybackTuningConfig.pitchFactor()
        val speedF = PlaybackTuningConfig.speedFactor()
        // ストレッチャの尾を吐き出させるため、ゼロを FRAME + SEARCH 分流し込む
        val zeros = FloatArray(FRAME + SEARCH)
        for (ch in 0 until channelCount) inQ[ch].offer(zeros, 0, FRAME)
        processStretch(pitchF / speedF)
        resample(pitchF, endOfStream = true)
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val frames = if (channelCount > 0) outQ[0].size else 0
        if (frames > 0) drainOutput(frames, isFloat)
    }

    /**
     * 入力キューからフレームを切り出し、WSOLA でストレッチ側へ重ね合わせる。
     * tail は「次にフレームを置く位置を開始点とする FRAME サンプル分の重ね合わせ
     * バッファ」で、先頭 hs サンプルが確定したら synQ へ送り、左へ詰めてから
     * 新しいフレームを足す。接続位置は、重なり部分と波形が最も似る位置を
     * ±SEARCH の範囲で探す（両チャンネル共通のずれ量にする）。
     */
    private fun processStretch(factor: Float) {
        val hs = (HOP * factor).roundToInt().coerceAtLeast(1)
        while (true) {
            // 候補の末尾（anaNext + SEARCH + FRAME）まで入力が揃っていること
            if (fedBase + inQ[0].size < anaNext + SEARCH + FRAME) break
            // 確定した hs サンプルを synQ へ
            for (ch in 0 until channelCount) {
                val t = tail[ch]
                for (i in 0 until hs) {
                    val env = tailEnv[i]
                    synQ[ch].offer(if (env > 1e-4f) t[i] / env else 0f)
                }
            }
            // tail を左へ詰める
            for (ch in 0 until channelCount) {
                tail[ch].copyInto(tail[ch], 0, hs, FRAME)
                tail[ch].fill(0f, FRAME - hs, FRAME)
            }
            tailEnv.copyInto(tailEnv, 0, hs, FRAME)
            tailEnv.fill(0f, FRAME - hs, FRAME)
            // 接続位置の探索: tail 先頭（確定信号の推定値）と入力候補の正規化相互相関。
            // 負荷対策（M318）: 参照波形はフレームごとに1回だけ作り、候補の入力は
            // 連続配列へコピーしてから、粗い探索（4刻み）→細かい探索（±4を1刻み）の
            // 2段で探す。全数探索だった M314 では音声スレッドの処理が間に合わず、
            // 音が途切れ途切れになることがあった
            val corrLen = minOf(FRAME - hs, CORR_LEN)
            var refEnergy = 0.0
            for (ch in 0 until channelCount) {
                val rb = refBuf[ch]
                val t = tail[ch]
                for (i in 0 until corrLen) {
                    val env = tailEnv[i]
                    val ref = if (env > 0.1f) t[i] / env else 0f
                    rb[i] = ref
                    refEnergy += ref * ref
                }
            }
            val copyStart = maxOf(anaNext - SEARCH, fedBase)
            val copyLen = (anaNext + SEARCH + FRAME - copyStart).toInt()
            for (ch in 0 until channelCount) {
                val q = inQ[ch]
                val fb = flatIn[ch]
                val base = (copyStart - fedBase).toInt()
                for (i in 0 until copyLen) fb[i] = q.peek(base + i)
            }
            var bestDelta = 0
            if (refEnergy > 1e-12) {
                fun scoreAt(a: Long): Double {
                    val o = (a - copyStart).toInt()
                    var dot = 0.0
                    var candEnergy = 0.0
                    for (ch in 0 until channelCount) {
                        val fb = flatIn[ch]
                        val rb = refBuf[ch]
                        for (i in 0 until corrLen) {
                            val cand = fb[o + i]
                            dot += cand * rb[i]
                            candEnergy += cand * cand
                        }
                    }
                    return if (candEnergy > 1e-12) dot / kotlin.math.sqrt(candEnergy * refEnergy) else -2.0
                }
                var bestScore = -2.0
                var d = -SEARCH
                while (d <= SEARCH) {
                    val a = anaNext + d
                    if (a >= copyStart) {
                        val sc = scoreAt(a)
                        if (sc > bestScore) { bestScore = sc; bestDelta = d }
                    }
                    d += 4
                }
                val lo = maxOf(-SEARCH, bestDelta - 4)
                val hi = minOf(SEARCH, bestDelta + 4)
                var d2 = lo
                while (d2 <= hi) {
                    val a = anaNext + d2
                    if (a >= copyStart) {
                        val sc = scoreAt(a)
                        if (sc > bestScore) { bestScore = sc; bestDelta = d2 }
                    }
                    d2++
                }
            }
            val chosen = anaNext + bestDelta
            val off = (chosen - copyStart).toInt()
            for (ch in 0 until channelCount) {
                val fb = flatIn[ch]
                val t = tail[ch]
                for (i in 0 until FRAME) {
                    t[i] += fb[off + i] * window[i]
                }
            }
            for (i in 0 until FRAME) tailEnv[i] += window[i]
            anaNext += HOP
            // 次の探索の下限（anaNext - SEARCH）より前はもう読まれないので捨てる
            val drop = (anaNext - SEARCH - fedBase).toInt()
            if (drop > 0) {
                for (ch in 0 until channelCount) inQ[ch].poll(drop)
                fedBase += drop
            }
        }
        if (flushing) {
            // 残っている tail を全て synQ へ吐き出す
            for (ch in 0 until channelCount) {
                val t = tail[ch]
                for (i in 0 until FRAME) {
                    val env = tailEnv[i]
                    synQ[ch].offer(if (env > 1e-4f) t[i] / env else 0f)
                }
            }
            for (ch in 0 until channelCount) tail[ch].fill(0f)
            tailEnv.fill(0f)
        }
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
