package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp

/** サラウンドのライブ設定（APM の setter 経由で即反映）。 */
object SurroundConfig {
    @Volatile var enabled: Boolean = false
    @Volatile var level: Float = 0.5f
    /** カラオケ連動（M357）: ボーカルキャンセル中は、サラウンドのトグルとは別に内部で効かせる */
    @Volatile var karaokeAuto: Boolean = true
}

/**
 * サラウンドプロセッサ（ステレオの広がりを出す、M254）。
 * Mid/Side で左右の差成分（Side）を持ち上げて音場を広げる。Side の低域
 * （約200Hz以下）は持ち上げず、ベースやキックの芯がぶれないようにする。
 * さらに反対チャンネルを約0.3ms遅らせて薄く混ぜ、頭の外に音があるような
 * 空間感を足す。ステレオ専用（モノラルや多チャンネルはそのまま通す）。
 */
class SurroundProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100
    private var channelCount = 0
    private var sideLpAlpha = 0f
    private var sideLow = 0f
    private var delayL = FloatArray(0)
    private var delayR = FloatArray(0)
    private var delayPos = 0

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = format.sampleRate
        channelCount = format.channelCount
        sideLpAlpha = (1.0 - exp(-2.0 * Math.PI * 200.0 / sampleRate)).toFloat()
        val delaySamples = (sampleRate * 0.0003f).toInt().coerceAtLeast(1)
        delayL = FloatArray(delaySamples)
        delayR = FloatArray(delaySamples)
        delayPos = 0
        sideLow = 0f
        return format
    }

    override fun onFlush() {
        sideLow = 0f
        delayL.fill(0f)
        delayR.fill(0f)
        delayPos = 0
    }

    override fun onReset() {
        channelCount = 0
        delayL = FloatArray(0)
        delayR = FloatArray(0)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val format = inputAudioFormat
        val active = (SurroundConfig.enabled || (SurroundConfig.karaokeAuto && VocalCancelConfig.enabled)) && !BitPerfectConfig.enabled && channelCount == 2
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
        val s = SurroundConfig.level.coerceIn(0f, 1f)
        val width = 1f + 1.1f * s
        val cross = 0.10f * s
        val trim = 1f - 0.15f * s
        for (f in 0 until frames) {
            val l = if (isFloat) src.getFloat() else src.getShort() / 32768f
            val r = if (isFloat) src.getFloat() else src.getShort() / 32768f
            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f
            sideLow += sideLpAlpha * (side - sideLow)
            val wideSide = sideLow + (side - sideLow) * width
            var nl = mid + wideSide
            var nr = mid - wideSide
            val delayedL = delayL[delayPos]
            val delayedR = delayR[delayPos]
            delayL[delayPos] = nl
            delayR[delayPos] = nr
            delayPos = (delayPos + 1) % delayL.size
            nl = (nl + cross * delayedR) * trim
            nr = (nr + cross * delayedL) * trim
            if (isFloat) {
                out.putFloat(softClipSurround(nl))
                out.putFloat(softClipSurround(nr))
            } else {
                out.putShort((softClipSurround(nl) * 32767f).toInt().toShort())
                out.putShort((softClipSurround(nr) * 32767f).toInt().toShort())
            }
        }
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}

/**
 * サラウンドの音割れ対策（M358）: Side を持ち上げるとピークがフルスケールを
 * 超えやすく、従来のハードクリップが歪みの原因だった。±0.9 までは素通しし、
 * 超えた分は 1.0 へ漸近させて滑らかに潰す（カラオケの softClipKaraoke と同じ方式）。
 */
private fun softClipSurround(x: Float): Float = when {
    x > 0.9f -> 0.9f + 0.1f * (1f - Math.exp(-((x - 0.9f) / 0.1f).toDouble()).toFloat())
    x < -0.9f -> -0.9f - 0.1f * (1f - Math.exp(-((-x - 0.9f) / 0.1f).toDouble()).toFloat())
    else -> x
}
