package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.tanh

/** エンハンサーのライブ設定（APM の setter 経由で即反映）。 */
object EnhancerConfig {
    @Volatile var enabled: Boolean = false
    @Volatile var level: Float = 0.5f
}

/**
 * エンハンサープロセッサ（今ある高域に倍音を足して抜けと輪郭を際立たせる）。
 * 約6.5kHz 以上を取り出し、ソフトクリップで倍音を作って原音へ混ぜる。
 * 帯域拡張が「失われた高域を作る」のに対し、こちらは「今ある音に輝きを足す」役割。
 */
class EnhancerProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100
    private var channelCount = 0
    private var hpCoef = 0f
    private var hpState = FloatArray(0)
    private var prevX = FloatArray(0)
    private var scratch = FloatArray(0)

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = format.sampleRate
        channelCount = format.channelCount
        hpCoef = exp(-2.0 * Math.PI * 6500.0 / sampleRate).toFloat()
        hpState = FloatArray(channelCount)
        prevX = FloatArray(channelCount)
        scratch = FloatArray(channelCount)
        return format
    }

    override fun onFlush() {
        hpState.fill(0f)
        prevX.fill(0f)
    }

    override fun onReset() {
        hpState = FloatArray(0)
        prevX = FloatArray(0)
        channelCount = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val format = inputAudioFormat
        val active = EnhancerConfig.enabled && !BitPerfectConfig.enabled && channelCount > 0
        if (!active) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        val isFloat = format.encoding == C.ENCODING_PCM_FLOAT
        val frameSize = format.channelCount * if (isFloat) 4 else 2
        if (frameSize <= 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        val src = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
        val frames = size / frameSize
        val s = EnhancerConfig.level.coerceIn(0f, 1f)
        val drive = 1.5f + 2.5f * s
        val mix = 0.55f * s
        for (f in 0 until frames) {
            for (c in 0 until channelCount) {
                val x = if (isFloat) src.getFloat() else src.getShort() / 32768f
                scratch[c] = x
            }
            for (c in 0 until channelCount) {
                val x = scratch[c]
                val hp = hpCoef * (hpState[c] + x - prevX[c])
                hpState[c] = hp
                prevX[c] = x
                val y = (x + tanh(hp * drive) * mix).coerceIn(-1f, 1f)
                if (isFloat) out.putFloat(y) else out.putShort((y * 32767f).toInt().toShort())
            }
        }
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}

/** アナログアンプのライブ設定。 */
object AnalogAmpConfig {
    @Volatile var enabled: Boolean = false
    @Volatile var level: Float = 0.5f
}

/**
 * アナログアンププロセッサ（真空管アンプ風の飽和で太く温かくする）。
 * 非対称バイアスつきのソフトクリップで偶数倍音も含む飽和を作る。
 * フルスケールがほぼフルスケールのままになるよう正規化し、音量だけが大きくならないようにする。
 * 揺れ・帯域制限・ノイズは足さない（それはカセット側の役割）。
 */
class AnalogAmpProcessor : BaseAudioProcessor() {

    private var channelCount = 0
    private var sampleRate = 44100
    private var lpState = FloatArray(0)

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channelCount = format.channelCount
        sampleRate = format.sampleRate
        lpState = FloatArray(format.channelCount)
        return format
    }

    override fun onFlush() {
        lpState.fill(0f)
    }

    override fun onReset() {
        channelCount = 0
        lpState = FloatArray(0)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val format = inputAudioFormat
        val active = AnalogAmpConfig.enabled && !BitPerfectConfig.enabled && channelCount > 0
        if (!active) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        val isFloat = format.encoding == C.ENCODING_PCM_FLOAT
        val frameSize = format.channelCount * if (isFloat) 4 else 2
        if (frameSize <= 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        val src = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
        val frames = size / frameSize
        val s = AnalogAmpConfig.level.coerceIn(0f, 1f)
        // 低音を丸める: 約240Hz以下だけを穏やかに丸め（ソフトサチュレーション）、高音はほぼ素通し。
        // 全体にかける歪みはごく軽くする（以前の全面サチュレーションが「歪みすぎ」だったための作り替え）
        val alpha = (1.0 - kotlin.math.exp(-2.0 * Math.PI * 240.0 / sampleRate.coerceAtLeast(1))).toFloat()
        val lowDrive = 0.15f + 1.5f * s
        val lowNorm = tanh(lowDrive)
        val lowTrim = 1f - 0.18f * s
        val gAll = 0.1f + 0.5f * s
        val allNorm = tanh(gAll)
        if (lpState.size < channelCount) lpState = FloatArray(channelCount)
        for (f in 0 until frames) {
            for (c in 0 until channelCount) {
                val x = if (isFloat) src.getFloat() else src.getShort() / 32768f
                val lp = lpState[c] + alpha * (x - lpState[c])
                lpState[c] = lp
                val high = x - lp
                val lowSoft = tanh(lowDrive * lp) / lowNorm * lowTrim
                var y = tanh(gAll * (lowSoft + high)) / allNorm
                y = y.coerceIn(-1f, 1f)
                if (isFloat) out.putFloat(y) else out.putShort((y * 32767f).toInt().toShort())
            }
        }
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}
