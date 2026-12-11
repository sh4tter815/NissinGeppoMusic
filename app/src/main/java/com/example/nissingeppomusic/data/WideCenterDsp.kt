package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** センター幅のライブ設定（M309）。幅は AppPreferenceManager の setter が書く。 */
object WideCenterConfig {
    @Volatile var width: Float = 0.48f // M537: 既定値は実測の自然な設定

    /** WideCenterProcessor が onConfigure で書くフレーム遅延（ms）。歌詞同期の補償用。 */
    @Volatile var frameLatencyMs: Int = 0

    /** 処理が有効なときに歌詞側で差し引く遅延（ms）。 */
    fun latencyMs(): Int =
        if (width > 0f && VocalCancelConfig.enabled && !BitPerfectConfig.enabled) frameLatencyMs else 0
}

/**
 * センター幅プロセッサ（M309、実験）。
 * 従来のボーカルキャンセル（時間領域の完全センター除去）では消しきれない
 * 「ほぼセンター」の成分（左右に少し広がったボーカル等）を、STFT 領域で
 * 周波数ごとに左右の似てる度合い（c = |M|^2 / (|M|^2 + |S|^2)）を見て削る。
 * 幅 w に対して scale = (1 - c) / w を 0..1 に丸め、c が 1（完全センター）に
 * 近い成分ほど強く、c が 1 - w 以下の成分はそのまま残す。
 * 効かせる帯域は声のコア帯域（300Hz〜3.4kHz）のみ（M313）。低域と高域は
 * ドラム保護のためこの段では触らない（センター成分の除去は従来方式が担う）。
 * 方式: Hann 窓 2048／ホップ 1024 の重ね合わせ（包絡線で割って正規化）。
 * 遅延は (FRAME - HOP) サンプルで WideCenterConfig.frameLatencyMs に公開し、
 * 歌詞側は MusicPlayerManager が再生位置から差し引いて補償する。
 * 幅 0・ボーカルキャンセル OFF・ビットパーフェクト時・ステレオ以外は無加工で通す（遅延ゼロ）。
 */
class WideCenterProcessor : BaseAudioProcessor() {

    companion object {
        private const val FRAME = 2048
        private const val HOP = 1024
        private const val OLA_CAP = FRAME * 4
    }

    /** チャンネル別サンプルの簡易リングキュー（PitchShiftDsp と同じ実装）。 */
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
    private var totalFed = 0L
    private var anaNext = 0L
    private var olaBuf = arrayOf<FloatArray>()
    private var envBuf = FloatArray(0)
    private var olaBase = 0L
    private var lastStart = Long.MIN_VALUE / 2
    private var emitNext = 0L
    private var outQ = arrayOf<FloatQueue>()
    private var wasActive = false
    // 間奏バイパス（M409）のフェード量（0=カット中、1=バイパス中）
    private var bypassAmt = 0f
    private var flushing = false

    private val reL = FloatArray(FRAME)
    private val imL = FloatArray(FRAME)
    private val reR = FloatArray(FRAME)
    private val imR = FloatArray(FRAME)

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = format.sampleRate
        channelCount = format.channelCount
        window = FloatArray(FRAME) { i -> (0.5 - 0.5 * cos(2.0 * PI * i / FRAME)).toFloat() }
        WideCenterConfig.frameLatencyMs = (FRAME - HOP) * 1000 / sampleRate.coerceAtLeast(1)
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
        val ch = if (channelCount == 2) 2 else 0
        inQ = Array(ch) { FloatQueue() }
        outQ = Array(ch) { FloatQueue() }
        olaBuf = Array(ch) { FloatArray(OLA_CAP) }
        envBuf = FloatArray(OLA_CAP)
        // 最初のフレームの包絡線が立つよう、(FRAME - HOP) サンプルぶんゼロで前詰めする
        if (ch == 2) {
            val prime = FRAME - HOP
            val zeros = FloatArray(prime)
            for (c in 0 until 2) inQ[c].offer(zeros, 0, prime)
            fedBase = -prime.toLong()
            anaNext = -prime.toLong()
        } else {
            fedBase = 0L
            anaNext = 0L
        }
        totalFed = 0L
        olaBase = anaNext
        lastStart = Long.MIN_VALUE / 2
        emitNext = 0L
        flushing = false
    }

    private fun isActiveNow(): Boolean =
        WideCenterConfig.width > 0f && VocalCancelConfig.enabled && !BitPerfectConfig.enabled && channelCount == 2

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val format = inputAudioFormat
        if (!isActiveNow()) {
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
        totalFed += frames
        processFrames()
        emitReady()
        drainOutput(frames, isFloat)
    }

    override fun onQueueEndOfStream() {
        if (!wasActive) return
        flushing = true
        // 尾を吐き出させるため、ゼロを FRAME 分流し込む
        val zeros = FloatArray(FRAME)
        for (ch in 0 until channelCount) inQ[ch].offer(zeros, 0, FRAME)
        processFrames()
        emitReady()
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val frames = if (channelCount > 0) outQ[0].size else 0
        if (frames > 0) drainOutput(frames, isFloat)
    }

    /** 入力キューからフレームを切り出し、周波数領域でセンター成分を削って重ね合わせる。 */
    private fun processFrames() {
        val w = WideCenterConfig.width
        // 間奏バイパス（M409）: 間奏中はスケールを 1（無加工）へ寄せる。入り切りはホップ単位でフェードする
        val bypassTarget = if (VocalCancelConfig.interludeBypass && VocalCancelConfig.inInterlude) 1f else 0f
        val hopCoef = (1.0 - Math.exp(-HOP.toDouble() / (0.300 * sampleRate))).toFloat()
        while (anaNext + FRAME <= fedBase + inQ[0].size) {
            bypassAmt += (bypassTarget - bypassAmt) * hopCoef
            val off = (anaNext - fedBase).toInt()
            for (i in 0 until FRAME) {
                reL[i] = inQ[0].peek(off + i) * window[i]
                imL[i] = 0f
                reR[i] = inQ[1].peek(off + i) * window[i]
                imR[i] = 0f
            }
            fft(reL, imL, inverse = false)
            fft(reR, imR, inverse = false)
            for (k in 0 until FRAME) {
                val mr = (reL[k] + reR[k]) * 0.5f
                val mi = (imL[k] + imR[k]) * 0.5f
                val sr = (reL[k] - reR[k]) * 0.5f
                val si = (imL[k] - imR[k]) * 0.5f
                // 効かせるのはボーカル帯域（M322で可変、既定 300Hz〜3.4kHz。従来方式と共用）だけ（M313）。
                // キックやスネアは声よりモノラルに寄せてミックスされることが多く、全帯域に
                // 効かせると幅を広げたときにドラムの方が先に消えてしまうため
                val binHz = (if (k <= FRAME / 2) k else FRAME - k).toFloat() * sampleRate / FRAME
                val scale = if (binHz < VocalCancelConfig.bandLowHz || binHz > VocalCancelConfig.bandHighHz) 1f else {
                    val m2 = mr * mr + mi * mi
                    val s2 = sr * sr + si * si
                    val c = m2 / (m2 + s2 + 1e-12f)
                    val rawScale = ((1f - c) / w).coerceIn(0f, 1f)
                    rawScale + (1f - rawScale) * bypassAmt
                }
                val nmr = mr * scale
                val nmi = mi * scale
                reL[k] = nmr + sr
                imL[k] = nmi + si
                reR[k] = nmr - sr
                imR[k] = nmi - si
            }
            fft(reL, imL, inverse = true)
            fft(reR, imR, inverse = true)
            // 重ね合わせ（必要なら先に圧縮して空きを作る）
            if (anaNext + FRAME - olaBase > OLA_CAP) compactOla()
            val oOff = (anaNext - olaBase).toInt()
            for (i in 0 until FRAME) {
                val wv = window[i]
                olaBuf[0][oOff + i] += reL[i] * wv
                olaBuf[1][oOff + i] += reR[i] * wv
                envBuf[oOff + i] += wv * wv
            }
            lastStart = anaNext
            anaNext += HOP
            val drop = (anaNext - fedBase).toInt()
            if (drop > 0) {
                for (ch in 0 until channelCount) inQ[ch].poll(drop)
                fedBase = anaNext
            }
        }
    }

    /** 確定した位置までを出力キューへ送る。確定 = 最後に処理したフレームの開始 + HOP まで。 */
    private fun emitReady() {
        if (lastStart == Long.MIN_VALUE / 2) return
        var limit = lastStart + HOP
        if (flushing) limit = minOf(limit, totalFed)
        while (emitNext < limit) {
            val oOff = (emitNext - olaBase).toInt()
            if (oOff < 0) {
                emitNext++
                continue
            }
            val env = envBuf[oOff]
            for (ch in 0 until channelCount) {
                val v = if (env > 1e-6f) olaBuf[ch][oOff] / env else 0f
                outQ[ch].offer(v)
            }
            emitNext++
        }
        if (emitNext - olaBase >= FRAME * 2) compactOla()
    }

    /** 送出済みの領域を捨てて OLA バッファを前に詰める。 */
    private fun compactOla() {
        val shift = (emitNext - olaBase).toInt()
        if (shift <= 0) return
        val remain = OLA_CAP - shift
        for (ch in olaBuf.indices) {
            olaBuf[ch].copyInto(olaBuf[ch], 0, shift, OLA_CAP)
            olaBuf[ch].fill(0f, remain)
        }
        envBuf.copyInto(envBuf, 0, shift, OLA_CAP)
        envBuf.fill(0f, remain)
        olaBase = emitNext
    }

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

    /** 基数2の反復 FFT（長さは FRAME 固定の2の冪）。inverse のときは 1/N まで行う。 */
    private fun fft(re: FloatArray, im: FloatArray, inverse: Boolean) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = (if (inverse) 2.0 else -2.0) * PI / len
            val wr = cos(ang).toFloat()
            val wi = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var cwr = 1f
                var cwi = 0f
                for (k in 0 until len / 2) {
                    val a = i + k
                    val b = i + k + len / 2
                    val vr = re[b] * cwr - im[b] * cwi
                    val vi = re[b] * cwi + im[b] * cwr
                    re[b] = re[a] - vr
                    im[b] = im[a] - vi
                    re[a] += vr
                    im[a] += vi
                    val nwr = cwr * wr - cwi * wi
                    cwi = cwr * wi + cwi * wr
                    cwr = nwr
                }
                i += len
            }
            len = len shl 1
        }
        if (inverse) {
            for (i in 0 until n) {
                re[i] /= n
                im[i] /= n
            }
        }
    }
}
