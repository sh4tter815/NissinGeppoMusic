package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.min

/**
 * 帯域拡張（DSP）のライブ設定。
 * プレイヤーは起動時に AppPreferenceManager から読み込んでここへ反映し、
 * 設定画面で変更すると setter 経由で即座にここも更新される。
 * プロセッサはバッファごとに参照するので、再生中の切り替えもそのまま効く。
 */
object BandwidthExtensionConfig {
    @Volatile var enabled: Boolean = false
    @Volatile var level: Float = 0.5f
}

/**
 * 帯域拡張プロセッサ（倍音合成方式）。
 * 高域（約6.5kHz以上）を全波整流して倍音を作り、約10.5kHz以上の帯域だけを
 * 元の信号に混ぜる。圧縮音源で削られた高域を「それらしく」補うためのもので、
 * 失われた情報そのものを復元するわけではない。
 * PCM 16bit / float のみ対応し、それ以外はプロセッサ自体が無効になる。
 */
class BandwidthExtensionProcessor : BaseAudioProcessor() {

    private var channelCount = 0
    private var hpPrevIn = FloatArray(0)
    private var hpPrevOut = FloatArray(0)
    private var genLpState = FloatArray(0)
    private var genPrevIn = FloatArray(0)
    private var genPrevOut = FloatArray(0)
    private var envState = FloatArray(0)
    private var aHp = 0f
    private var aGenLp = 0f
    private var aGenHp = 0f
    private var aEnv = 0f

    private fun lpAlpha(fc: Float, fs: Float): Float {
        val rc = 1f / (2f * Math.PI.toFloat() * fc)
        val dt = 1f / fs
        return dt / (rc + dt)
    }

    private fun hpAlpha(fc: Float, fs: Float): Float {
        val rc = 1f / (2f * Math.PI.toFloat() * fc)
        val dt = 1f / fs
        return rc / (rc + dt)
    }

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channelCount = format.channelCount
        hpPrevIn = FloatArray(channelCount)
        hpPrevOut = FloatArray(channelCount)
        genLpState = FloatArray(channelCount)
        genPrevIn = FloatArray(channelCount)
        genPrevOut = FloatArray(channelCount)
        envState = FloatArray(channelCount)
        val fs = format.sampleRate.toFloat()
        aHp = hpAlpha(6500f, fs)
        aGenLp = lpAlpha(min(19000f, fs * 0.46f), fs)
        aGenHp = hpAlpha(10500f, fs)
        aEnv = lpAlpha(800f, fs)
        return format
    }

    override fun onFlush() {
        hpPrevIn.fill(0f); hpPrevOut.fill(0f)
        genLpState.fill(0f); genPrevIn.fill(0f); genPrevOut.fill(0f)
        envState.fill(0f)
    }

    override fun onReset() {
        channelCount = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val enabled = BandwidthExtensionConfig.enabled
        if (!enabled || channelCount == 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        val format = inputAudioFormat
        val isFloat = format.encoding == C.ENCODING_PCM_FLOAT
        val frameSize = format.channelCount * if (isFloat) 4 else 2
        if (frameSize <= 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        val src = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
        val frames = size / frameSize
        val level = BandwidthExtensionConfig.level
        for (f in 0 until frames) {
            for (c in 0 until channelCount) {
                val x = if (isFloat) src.getFloat() else src.getShort() / 32768f
                // 高域を取り出す
                val high = aHp * (hpPrevOut[c] + x - hpPrevIn[c])
                hpPrevIn[c] = x
                hpPrevOut[c] = high
                // 全波整流で倍音を作り、帯域を絞る
                val rect = abs(high)
                genLpState[c] += aGenLp * (rect - genLpState[c])
                val gen = genLpState[c]
                val genHp = aGenHp * (genPrevOut[c] + gen - genPrevIn[c])
                genPrevIn[c] = gen
                genPrevOut[c] = genHp
                // 高域のエネルギーでゲートする（静かな場面でノイズを持ち上げない）
                envState[c] += aEnv * (abs(high) - envState[c])
                val gate = min(1f, envState[c] * 8f)
                val y = (x + genHp * (level * 3.0f * gate)).coerceIn(-1f, 1f)
                if (isFloat) out.putFloat(y) else out.putShort((y * 32767f).toInt().toShort())
            }
        }
        // フレームに満たない端数はそのまま通す
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}
