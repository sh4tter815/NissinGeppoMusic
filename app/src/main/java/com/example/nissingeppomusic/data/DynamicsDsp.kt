package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/** ノーマライズのライブ設定（APM の setter 経由で即反映）。 */
object NormalizeConfig {
    @Volatile var enabled: Boolean = false
}

/**
 * ノーマライズプロセッサ（曲ごとの音量差をそろえる）。
 * 短期 RMS をゆっくり（約300ms）測り、目標 RMS へ寄せる自動ゲインを約2秒で追従させる。
 * 無音付近（RMS が床以下）ではゲインを動かさず、静かな曲頭でノイズを持ち上げない。
 * ピークが天井（0.99）を超えそうなフレームだけ、その場でゲインを抑える。
 */
class NormalizeProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100
    private var channelCount = 0
    private var rmsEnv = 0f
    private var gainSmooth = 1f
    private var aRms = 0f
    private var aGain = 0f
    private var scratch = FloatArray(0)

    private fun alpha(tauSec: Double, fs: Int): Float =
        (1.0 - exp(-1.0 / (tauSec * fs))).toFloat()

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = format.sampleRate
        channelCount = format.channelCount
        aRms = alpha(0.3, sampleRate)
        aGain = alpha(2.0, sampleRate)
        scratch = FloatArray(channelCount)
        return format
    }

    override fun onFlush() {
        rmsEnv = 0f
        gainSmooth = 1f
    }

    override fun onReset() {
        rmsEnv = 0f
        gainSmooth = 1f
        channelCount = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val format = inputAudioFormat
        val active = NormalizeConfig.enabled && !BitPerfectConfig.enabled && channelCount > 0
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
        for (f in 0 until frames) {
            var sumSq = 0f
            var peak = 0f
            for (c in 0 until channelCount) {
                val x = if (isFloat) src.getFloat() else src.getShort() / 32768f
                scratch[c] = x
                sumSq += x * x
                val ax = abs(x)
                if (ax > peak) peak = ax
            }
            val instRms = sqrt(sumSq / channelCount)
            rmsEnv += aRms * (instRms - rmsEnv)
            if (rmsEnv > 0.004f) {
                val target = (0.14f / rmsEnv).coerceIn(0.25f, 4.0f)
                gainSmooth += aGain * (target - gainSmooth)
            }
            var g = gainSmooth
            if (peak > 0f && peak * g > 0.99f) g = 0.99f / peak
            for (c in 0 until channelCount) {
                val y = (scratch[c] * g).coerceIn(-1f, 1f)
                if (isFloat) out.putFloat(y) else out.putShort((y * 32767f).toInt().toShort())
            }
        }
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}

/** コンプレッサーのライブ設定。 */
object CompressorConfig {
    @Volatile var enabled: Boolean = false
    @Volatile var level: Float = 0.5f
}

/**
 * コンプレッサープロセッサ（音量の大小差を圧縮する）。
 * ピークエンベロープで検出し、強さ (level) で しきい値・圧縮比を連動させる。
 * ゲインリダクション自体も平滑化し、効き始めは速く・戻りは遅くする。
 * メイクアップは自動: 実際のゲインリダクションの平均をゆっくり測ってその分だけ持ち上げ、
 * 全体の音量が圧縮前とほぼ同じに戻るようにする（ピークが天井を超えるフレームだけ抑える）。
 */
class CompressorProcessor : BaseAudioProcessor() {

    private var sampleRate = 44100
    private var channelCount = 0
    private var env = 0f
    private var grSmooth = 0f
    private var aAttack = 0f
    private var aRelease = 0f
    private var aGrAttack = 0f
    private var aGrRelease = 0f
    private var grAvg = 0f
    private var aGrAvg = 0f
    private var scratch = FloatArray(0)

    private fun alpha(tauSec: Double, fs: Int): Float =
        (1.0 - exp(-1.0 / (tauSec * fs))).toFloat()

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = format.sampleRate
        channelCount = format.channelCount
        aAttack = alpha(0.005, sampleRate)
        aRelease = alpha(0.150, sampleRate)
        aGrAttack = alpha(0.003, sampleRate)
        aGrRelease = alpha(0.120, sampleRate)
        aGrAvg = alpha(1.5, sampleRate)
        scratch = FloatArray(channelCount)
        return format
    }

    override fun onFlush() {
        env = 0f
        grSmooth = 0f
        grAvg = 0f
    }

    override fun onReset() {
        env = 0f
        grSmooth = 0f
        grAvg = 0f
        channelCount = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val format = inputAudioFormat
        val active = CompressorConfig.enabled && !BitPerfectConfig.enabled && channelCount > 0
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
        val s = CompressorConfig.level.coerceIn(0f, 1f)
        val thrDb = -(8f + 16f * s)
        val ratio = 1f + 7f * s
        for (f in 0 until frames) {
            var peak = 0f
            for (c in 0 until channelCount) {
                val x = if (isFloat) src.getFloat() else src.getShort() / 32768f
                scratch[c] = x
                val ax = abs(x)
                if (ax > peak) peak = ax
            }
            val aEnv = if (peak > env) aAttack else aRelease
            env += (peak - env) * aEnv
            val envDb = 20f * log10(max(env, 1e-6f))
            var grDb = 0f
            if (envDb > thrDb) grDb = (envDb - thrDb) * (1f - 1f / ratio)
            val aGr = if (grDb > grSmooth) aGrAttack else aGrRelease
            grSmooth += (grDb - grSmooth) * aGr
            // 自動メイクアップ: 音がある間だけ GR の平均をゆっくり追い、その分を持ち上げる
            if (envDb > -50f) grAvg += (grSmooth - grAvg) * aGrAvg
            val makeupDb = grAvg.coerceIn(0f, 12f)
            var g = 10f.pow((makeupDb - grSmooth) / 20f)
            if (peak > 0f && peak * g > 0.99f) g = 0.99f / peak
            for (c in 0 until channelCount) {
                val y = (scratch[c] * g).coerceIn(-1f, 1f)
                if (isFloat) out.putFloat(y) else out.putShort((y * 32767f).toInt().toShort())
            }
        }
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}
