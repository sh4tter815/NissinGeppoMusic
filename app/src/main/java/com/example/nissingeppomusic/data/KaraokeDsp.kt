package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

/**
 * ビットパーフェクトモードのライブ設定。
 * ON の間は全 DSP プロセッサが無条件で素通しになり、速度・キーも 1.0 / ±0 に固定される。
 * Android のミキサー自体はアプリから完全には素通りできないため、これは
 * 「アプリ側では一切手を触れない」ことを保証するモード。
 */
object BitPerfectConfig {
    @Volatile var enabled: Boolean = false
}

/** 再生速度とキーのライブ設定。速度はプレイヤーへ、キーは PitchShiftProcessor が読む（M311）。 */
object PlaybackTuningConfig {
    @Volatile var speed: Float = 1.0f
    @Volatile var keySemitones: Int = 0

    /** PitchShiftProcessor が onConfigure で書くフレーム遅延（ms）。歌詞同期の補償用（M311）。 */
    @Volatile var frameLatencyMs: Int = 0

    /** 実効ピッチ倍率（キー＋432Hz。ビットパーフェクト時は等倍）。 */
    fun pitchFactor(): Float {
        if (BitPerfectConfig.enabled) return 1f
        val ratio = if (Pitch432Config.enabled) 432f / 440f else 1f
        return Math.pow(2.0, keySemitones / 12.0).toFloat() * ratio
    }

    /** 実効スピード（ビットパーフェクト時は等倍）。M319: スピードも PitchShiftProcessor が処理する。 */
    fun speedFactor(): Float = if (BitPerfectConfig.enabled) 1f else speed

    /** ピッチ変換・スピード変換が有効なときに歌詞側で差し引く遅延（ms）。 */
    fun latencyMs(): Int = if (pitchFactor() != 1f || speedFactor() != 1f) frameLatencyMs else 0
}

/** ボーカルキャンセルのライブ設定（帯域拡張と同じ流儀: setter 経由で即反映）。 */
object VocalCancelConfig {
    @Volatile var enabled: Boolean = false
    @Volatile var level: Float = 0.7f
    /** 中域ブースト（M321）: 声を消した中域のサイド成分を持ち上げる量（0..1）。 */
    @Volatile var midBoost: Float = 0.5f
    /** サイド抑制（M328）: サイドの声帯域を削る量（0..1）。フレーズ中の残響対策。 */
    @Volatile var sideSuppress: Float = 0f
    /** カット帯域の下端・上端 Hz（M322、既定 300Hz〜3.4kHz）。センター幅の段と共用する。 */
    @Volatile var bandLowHz: Float = 300f
    @Volatile var bandHighHz: Float = 3400f
}

/**
 * ボーカルキャンセルプロセッサ（センター除去方式）。
 * ボーカルは中央定位で左右同一という前提で、サイド成分 (L−R) を取り出す。
 * センター成分は帯域ごとに除去の強さを変える: 低域（180Hz以下）はそのまま残して
 * ベースやキックを守り、180〜300Hz は弱め、ボーカルの芯である 300Hz〜3.4kHz は
 * フルに除去し、3.4kHz 超は半分ほど残して抜け感（スカスカ感）を抑える。
 * ドラム補強（M308）: キャンセルで痩せるドラムを補うため、低域は残すだけでなく
 * 少し持ち上げて重ね、高域も残す割合を増やしてスネアの抜けとキックのアタックを戻す。
 * 中域（スネアの胴やボーカルの芯と重なる帯域）は漏れと引き換えになるため触らない。
 * レベルの上限側（M308）: 100% 付近では warm／高域の残量を急激に絞り（t^8 のカーブ）、
 * 「今の100%は50%くらい」を解消する。通常域（〜0.7）の効きはほぼ変えない。
 * ステレオ専用（モノラルや多チャンネルはそのまま通す）。
 */
class VocalCancelProcessor : BaseAudioProcessor() {

    private var lpBandL = 0f
    private var lpBandH = 0f
    private var lpSideBandL = 0f
    private var lpSideBandH = 0f
    private var tailEnv = 0f
    private var tailPeak = 0f
    private var tailGain = 1f
    private var envReleaseCoef = 0f
    private var peakDecayCoef = 0f
    private var gainDownCoef = 0f
    private var gainUpCoef = 0f
    private var aBandL = 0f
    private var aBandH = 0f
    // 音量自動補正（M346）: キャンセルで落ちた音量を、元の音量感に寄せるための平滑化パワーと適用ゲイン
    private var inPowSm = 0f
    private var outPowSm = 0f
    private var makeupGain = 1f
    private var powCoef = 0f
    private var makeupDownCoef = 0f
    private var makeupUpCoef = 0f
    private var sampleRate = 48000f
    private var appliedBandL = -1f
    private var appliedBandH = -1f

    private fun lpAlpha(fc: Float, fs: Float): Float {
        val rc = 1f / (2f * Math.PI.toFloat() * fc)
        val dt = 1f / fs
        return dt / (rc + dt)
    }

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = format.sampleRate.toFloat()
        appliedBandL = -1f
        appliedBandH = -1f
        refreshBandAlphas()
        // テール抑制（M328）の時定数: エンベロープ解放 80ms／ピーク保持 3s／ゲイン下降 40ms／復帰 150ms
        envReleaseCoef = Math.exp(-1.0 / (0.080 * sampleRate)).toFloat()
        peakDecayCoef = Math.exp(-1.0 / (3.0 * sampleRate)).toFloat()
        gainDownCoef = (1.0 - Math.exp(-1.0 / (0.040 * sampleRate))).toFloat()
        gainUpCoef = (1.0 - Math.exp(-1.0 / (0.150 * sampleRate))).toFloat()
        // 音量自動補正（M346）: パワー平滑 400ms／ゲイン下降 60ms（割れ防止に速く）／上昇 400ms（ポンピング防止に遅く）
        powCoef = Math.exp(-1.0 / (0.400 * sampleRate)).toFloat()
        makeupDownCoef = (1.0 - Math.exp(-1.0 / (0.060 * sampleRate))).toFloat()
        makeupUpCoef = (1.0 - Math.exp(-1.0 / (0.400 * sampleRate))).toFloat()
        return format
    }

    /** カット帯域の設定が変わっていたらローパス係数を作り直す（M322）。 */
    private fun refreshBandAlphas() {
        val lo = VocalCancelConfig.bandLowHz.coerceIn(80f, 4000f)
        val hi = VocalCancelConfig.bandHighHz.coerceIn(lo * 1.3f, 12000f)
        if (lo == appliedBandL && hi == appliedBandH) return
        appliedBandL = lo
        appliedBandH = hi
        aBandL = lpAlpha(lo, sampleRate)
        aBandH = lpAlpha(hi, sampleRate)
    }

    override fun onFlush() {
        lpBandL = 0f
        lpBandH = 0f
        lpSideBandL = 0f
        lpSideBandH = 0f
        tailEnv = 0f
        tailPeak = 0f
        tailGain = 1f
        inPowSm = 0f
        outPowSm = 0f
        makeupGain = 1f
        GuideMelodyManager.reset()
    }

    override fun onReset() {
        lpBandL = 0f
        lpBandH = 0f
        lpSideBandL = 0f
        lpSideBandH = 0f
        tailEnv = 0f
        tailPeak = 0f
        tailGain = 1f
        inPowSm = 0f
        outPowSm = 0f
        makeupGain = 1f
        GuideMelodyManager.reset()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val format = inputAudioFormat
        val active = VocalCancelConfig.enabled && !BitPerfectConfig.enabled && format.channelCount == 2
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
        val t = VocalCancelConfig.level.coerceIn(0f, 1f)
        // レベル上限側の詰め（M308）: t^8 は 0.7 付近ではほぼ 0、1.0 で急に効く
        val t2 = t * t
        val t4 = t2 * t2
        val t8 = t4 * t4
        val coreKeep = 1f - t
        // 高域は残す割合を増やして、スネアの抜けとキックのアタックを戻す（M308。M312で上限側をさらに緩和）
        val highKeep = (1f - 0.3f * t) * (1f - 0.6f * t8)
        // 300Hz 以下（ベースとキックの帯域）はキャンセルを掛けず、そのまま出す（M316）。
        // 以前は 180〜300Hz 帯（warm）を上限側でほぼ 0 まで絞っていたため、ベースや
        // キックの胴の部分がごっそり消えて聞こえた。180Hz 以下も持ち上げをやめて等倍で通す
        // 声を消した中域（300Hz〜3.4kHz）の穴埋め（M321）: その帯域のサイド成分
        // （左右に広がったバッキングギター等）を少し持ち上げて、中域の痩せを補う。
        // センター成分には触らないので、声の消え具合は変わらない
        val midFill = VocalCancelConfig.midBoost * t
        val sideSuppress = VocalCancelConfig.sideSuppress.coerceIn(0f, 1f)
        refreshBandAlphas()
        // ガイドメロディ（M330）: 消した音（mid − outMid）を解析側へ渡す
        val guideBuf = if (GuideMelodyConfig.enabled) FloatArray(frames) else null
        for (f in 0 until frames) {
            val l = if (isFloat) src.getFloat() else src.getShort() / 32768f
            val r = if (isFloat) src.getFloat() else src.getShort() / 32768f
            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f
            // 音量自動補正（M346）: 元の音のパワーを平滑化して覚える
            val inPow = (l * l + r * r) * 0.5f
            inPowSm = if (inPow > inPowSm) inPow else inPowSm * powCoef + inPow * (1f - powCoef)
            lpBandL += aBandL * (mid - lpBandL)
            lpBandH += aBandH * (mid - lpBandH)
            val below = lpBandL
            val core = lpBandH - lpBandL
            val high = mid - lpBandH
            // テール抑制（M328）: センターの声（core）のエンベロープと直近ピークの比を見て、
            // 声が止んだ後の余韻の区間だけ tailGain を下げる（最大で半分まで）。
            // 声が鳴っている間は 1 のまま触らない
            val aCore = if (core >= 0f) core else -core
            tailEnv = if (aCore > tailEnv) aCore else tailEnv * envReleaseCoef
            val decayedPeak = tailPeak * peakDecayCoef
            tailPeak = if (tailEnv > decayedPeak) tailEnv else decayedPeak
            val tailTarget = when {
                t <= 0.01f || tailPeak < 0.004f -> 1f
                else -> {
                    val r = tailEnv / tailPeak
                    when {
                        r >= 0.45f -> 1f
                        r <= 0.15f -> 0.5f
                        else -> 1f - 0.5f * (0.45f - r) / 0.30f
                    }
                }
            }
            tailGain += (tailTarget - tailGain) * (if (tailTarget < tailGain) gainDownCoef else gainUpCoef)
            val outMid = below + core * coreKeep * tailGain + high * highKeep
            guideBuf?.set(f, mid - outMid)
            lpSideBandL += aBandL * (side - lpSideBandL)
            lpSideBandH += aBandH * (side - lpSideBandH)
            val sideCore = lpSideBandH - lpSideBandL
            // サイド抑制（M328）: サイドの声帯域を (1 - sideSuppress) 倍にし、テール抑制も共用する
            val sideGainTotal = (1f + midFill) * (1f - sideSuppress) * tailGain
            val outSide = side + sideCore * (sideGainTotal - 1f)
            // 音量自動補正（M346）: 処理後のパワーと元の比から目標ゲインを作り（最大 +8dB、音量が
            // 上がる方向にだけ働く）、ゆっくり追随させてから掛ける。0.9 超はソフトに潰して割れを防ぐ
            val rawL = outMid + outSide
            val rawR = outMid - outSide
            val outPow = (rawL * rawL + rawR * rawR) * 0.5f
            outPowSm = if (outPow > outPowSm) outPow else outPowSm * powCoef + outPow * (1f - powCoef)
            if (inPowSm > 1e-5f && outPowSm > 1e-8f) {
                val target = (Math.sqrt((inPowSm / outPowSm).toDouble()).toFloat()).coerceIn(1f, 2.5f)
                makeupGain += (target - makeupGain) * (if (target < makeupGain) makeupDownCoef else makeupUpCoef)
            }
            val ol = softClipKaraoke(rawL * makeupGain)
            val orr = softClipKaraoke(rawR * makeupGain)
            if (isFloat) {
                out.putFloat(ol); out.putFloat(orr)
            } else {
                out.putShort((ol * 32767f).toInt().toShort())
                out.putShort((orr * 32767f).toInt().toShort())
            }
        }
        if (guideBuf != null) GuideMelodyManager.onRemovedSamples(guideBuf, frames, format.sampleRate)
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}

/** 音量補正後のソフトクリップ（M346）: ±0.9 までは素通し、それ以上は 1.0 に漸近させて硬い割れを防ぐ */
private fun softClipKaraoke(x: Float): Float = when {
    x > 0.9f -> 0.9f + 0.1f * (1f - Math.exp(-((x - 0.9f) / 0.1f).toDouble()).toFloat())
    x < -0.9f -> -0.9f - 0.1f * (1f - Math.exp(-((-x - 0.9f) / 0.1f).toDouble()).toFloat())
    else -> x
}

/** カセットモードのライブ設定。 */
object CassetteConfig {
    @Volatile var enabled: Boolean = false
    @Volatile var level: Float = 0.5f
}

/** 432Hzモードのライブ設定（音程だけを 432/440 倍に落とす。速度は変えない）。 */
object Pitch432Config {
    @Volatile var enabled: Boolean = false
}

/**
 * カセットモードプロセッサ（劣化したテープの再現）。
 * 可変ディレイで再生速度を揺らし（ワウ＆フラッター＋ゆるいドリフト）、
 * tanh のソフトクリップで軽く歪ませ、帯域を絞って、薄くヒスノイズを混ぜる。
 * 強さ (level) で揺れ・歪み・帯域・ノイズがまとめて深くなる。
 */
class CassetteProcessor : BaseAudioProcessor() {

    private var channelCount = 0
    private var sampleRate = 44100
    private var delayBuf = FloatArray(0)
    private var writePos = 0
    private var phaseWow = 0.0
    private var phaseFlutter = 0.0
    private var drift = 0.0
    private var driftTarget = 0.0
    private var driftCounter = 0
    private var lpState = FloatArray(0)
    private var hpPrevIn = FloatArray(0)
    private var hpPrevOut = FloatArray(0)
    private var aLp = 0f
    private var aHp = 0f
    private var fadeIn = 0
    private var noiseSeed = 0x12345678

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

    private fun nextNoise(): Float {
        // 簡易 LCG のホワイトノイズ
        noiseSeed = noiseSeed * 1103515245 + 12345
        return ((noiseSeed ushr 16) and 0x7FFF) / 16384f - 1f
    }

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channelCount = format.channelCount
        sampleRate = format.sampleRate
        // ディレイは最大 60ms 分を確保する
        val len = (sampleRate * 0.06f).toInt() * channelCount
        delayBuf = FloatArray(len)
        writePos = 0
        lpState = FloatArray(channelCount)
        hpPrevIn = FloatArray(channelCount)
        hpPrevOut = FloatArray(channelCount)
        aLp = lpAlpha(12000f, sampleRate.toFloat())
        aHp = hpAlpha(90f, sampleRate.toFloat())
        fadeIn = 0
        return format
    }

    override fun onFlush() {
        delayBuf.fill(0f)
        lpState.fill(0f); hpPrevIn.fill(0f); hpPrevOut.fill(0f)
        writePos = 0
        fadeIn = 0
    }

    override fun onReset() {
        channelCount = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val format = inputAudioFormat
        val active = CassetteConfig.enabled && !BitPerfectConfig.enabled && channelCount > 0 && delayBuf.isNotEmpty()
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
        val level = CassetteConfig.level.coerceIn(0f, 1f)
        // 帯域の絞りは強さに連動させる（バッファごとに更新して再生中の変更も効かせる）
        aLp = lpAlpha(12000f + (6500f - 12000f) * level, sampleRate.toFloat())
        val fs = sampleRate.toDouble()
        // 揺れの深さ: ワウ（遅い・深い）＋フラッター（速い・浅い）＋ドリフト（たるみ）
        val wowDepthMs = 1.8 * level
        val flutterDepthMs = 0.3 * level
        val baseDelayMs = 25.0
        val drive = 1f + 1.6f * level
        val hissAmp = 0.0045f * level
        val bufFrames = delayBuf.size / channelCount
        for (f in 0 until frames) {
            phaseWow += 2.0 * Math.PI * 0.6 / fs
            phaseFlutter += 2.0 * Math.PI * 5.5 / fs
            driftCounter++
            if (driftCounter >= 2048) {
                driftCounter = 0
                driftTarget = (nextNoise() * 1.2 * level).toDouble()
            }
            drift += (driftTarget - drift) * 0.002
            val delayMs = baseDelayMs + sin(phaseWow) * wowDepthMs + sin(phaseFlutter) * flutterDepthMs + drift
            val delayFrames = (delayMs * fs / 1000.0).coerceIn(1.0, (bufFrames - 2).toDouble())
            val readBase = writePos - delayFrames
            val i0 = Math.floor(readBase).toInt()
            val frac = (readBase - i0).toFloat()
            // 有効化直後はドライから短くクロスフェードして、ディレイの溜まりを目立たせない
            val wet = min(1f, fadeIn / 512f)
            fadeIn++
            for (c in 0 until channelCount) {
                val x = if (isFloat) src.getFloat() else src.getShort() / 32768f
                delayBuf[writePos * channelCount + c] = x
                val idx0 = ((i0 % bufFrames + bufFrames) % bufFrames) * channelCount + c
                val idx1 = (((i0 + 1) % bufFrames + bufFrames) % bufFrames) * channelCount + c
                val delayed = delayBuf[idx0] + (delayBuf[idx1] - delayBuf[idx0]) * frac
                var y = x + (delayed - x) * wet
                // 帯域制限（高域を落としてから低域を切る）
                lpState[c] += aLp * (y - lpState[c])
                y = lpState[c]
                val hp = aHp * (hpPrevOut[c] + y - hpPrevIn[c])
                hpPrevIn[c] = y
                hpPrevOut[c] = hp
                y = hp
                // ソフトクリップで軽く歪ませる
                y = tanh(y * drive) / tanh(drive * 0.8f)
                // ヒスノイズ
                y += nextNoise() * hissAmp
                y = y.coerceIn(-1f, 1f)
                if (isFloat) out.putFloat(y) else out.putShort((y * 32767f).toInt().toShort())
            }
            writePos = (writePos + 1) % bufFrames
        }
        if (src.hasRemaining()) out.put(src)
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}
