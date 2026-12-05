package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random

/** レコードノイズのライブ設定（APM の setter 経由で即反映）。 */
object VinylNoiseConfig {
    @Volatile var enabled: Boolean = false
    @Volatile var level: Float = 0.5f
}

/**
 * レコードノイズプロセッサ（M277）。
 * 再生音に、薄いサーフェスノイズ（白色ノイズをローパスしたヒス）と、
 * ランダムに立つ針のパチパチ（短い指数減衰インパルス）を足し込む。
 * 静かな部分でもノイズだけが聞こえるのがレコードらしさなので、
 * 入力を加工するのではなくノイズを加算する方式にする。
 * チャンネルごとに独立したノイズを出す（1〜2chのみ、他は素通し）。
 */
class VinylNoiseProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100
    private var channelCount = 0
    private val rng = Random(20261205)
    private val hissLp = FloatArray(2)
    private val popEnv = FloatArray(2)
    private val popDecay = FloatArray(2) { 0.9f }

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = format.sampleRate
        channelCount = format.channelCount
        hissLp.fill(0f)
        popEnv.fill(0f)
        return format
    }

    override fun onFlush() {
        hissLp.fill(0f)
        popEnv.fill(0f)
    }

    override fun onReset() {
        channelCount = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val format = inputAudioFormat
        val active = VinylNoiseConfig.enabled && !BitPerfectConfig.enabled &&
            (channelCount == 1 || channelCount == 2)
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
        val s = VinylNoiseConfig.level.coerceIn(0f, 1f)
        // ヒスの量（ローパスで約1/3に減る分を見込んで少し大きめに持つ）
        val hissAmp = (0.0015f + 0.010f * s) * 3f
        // パチパチの発生確率（1サンプルあたり）。level 0.5 で片ch約10回/秒
        val popProb = (1.0f + 18f * s) / sampleRate
        val popAmp = 0.10f + 0.45f * s
        for (f in 0 until frames) {
            for (c in 0 until channelCount) {
                var v = if (isFloat) src.getFloat() else src.getShort() / 32768f
                // サーフェスノイズ: 白色ノイズをゆるくローパスして耳障りを抑える
                val white = rng.nextFloat() * 2f - 1f
                hissLp[c] += 0.18f * (white - hissLp[c])
                v += hissLp[c] * hissAmp
                // 針のパチパチ: たまにインパルスを立てて指数減衰させる
                if (rng.nextFloat() < popProb) {
                    popEnv[c] = (rng.nextFloat() * 2f - 1f) * popAmp * (0.4f + 0.6f * rng.nextFloat())
                    popDecay[c] = 0.86f + rng.nextFloat() * 0.10f
                }
                v += popEnv[c]
                popEnv[c] *= popDecay[c]
                if (isFloat) {
                    out.putFloat(v.coerceIn(-1f, 1f))
                } else {
                    out.putShort((v.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                }
            }
        }
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}
