package com.example.nissingeppomusic.data

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import java.nio.ByteBuffer

/**
 * ピッチ／スピード変換プロセッサ（M323 実験: media3 の Sonic へ委譲）。
 *
 * 旧経緯: キー変更とスピード変更は PlaybackParameters 経由でプレイヤー標準の
 * 変換（Sonic）に任せていたが、倍率を下げる側で再生位置が 0:01 で凍る不具合が
 * 実機で確認されたため（M311/M319）、PlaybackParameters は (1, 1) 固定にして
 * 自前 WSOLA（PitchShiftProcessor）で処理してきた。ただし自前 WSOLA は音が
 * シュワシュワする（位相の乱れ＋線形補間リサンプルの荒さ）という弱点が残った。
 *
 * 本実験: PlaybackParameters 経由ではなく、このプロセッサの内側で
 * media3 の SonicAudioProcessor を直接駆動する。パラメータ変更は
 * PlaybackTuningConfig を毎回読んで、変わっていたら Sonic 側だけを
 * flush して作り直す（シンク全体の flush はしない）。凍結が再発したり
 * 音が悪化したら、自前 WSOLA 版（M319）に戻す。
 *
 * 注意: SonicAudioProcessor はパラメータがデフォルト（倍率1）の間は内部の
 * Sonic インスタンスを持たず queueInput を呼ぶと例外になるため、倍率1の
 * ときはこのプロセッサが自前で無加工パススルーする。
 * 遅延補償は概算として 1536 サンプル相当を PlaybackTuningConfig.frameLatencyMs
 * に公開する（Sonic の実遅延は音程によって多少前後する）。
 * 対応はモノラル／ステレオ、それ以外はそのまま通す。
 */
class PitchShiftProcessor : BaseAudioProcessor() {

    /** 出力バイトのリングキュー（Sonic の可変長出力をそのまま次段へ渡す）。 */
    private class ByteQueue {
        private var buf = ByteArray(16384)
        private var head = 0
        var size = 0
            private set

        fun clear() {
            head = 0
            size = 0
        }

        private fun grow(need: Int) {
            if (need <= buf.size) return
            var cap = buf.size
            while (cap < need) cap *= 2
            val nb = ByteArray(cap)
            val first = minOf(size, buf.size - head)
            System.arraycopy(buf, head, nb, 0, first)
            if (size > first) System.arraycopy(buf, 0, nb, first, size - first)
            buf = nb
            head = 0
        }

        fun offer(src: ByteBuffer) {
            val n = src.remaining()
            if (n == 0) return
            grow(size + n)
            val tmp = ByteArray(n)
            src.get(tmp)
            val tail = head + size
            val first = minOf(n, buf.size - (tail % buf.size))
            System.arraycopy(tmp, 0, buf, tail % buf.size, first)
            if (n > first) System.arraycopy(tmp, first, buf, 0, n - first)
            size += n
        }

        fun drainTo(dst: ByteBuffer, n: Int) {
            val m = minOf(n, size)
            if (m <= 0) return
            val first = minOf(m, buf.size - head)
            dst.put(buf, head, first)
            if (m > first) dst.put(buf, 0, m - first)
            head = (head + m) % buf.size
            size -= m
        }
    }

    private var sonic: SonicAudioProcessor? = null
    private var format: AudioProcessor.AudioFormat = AudioProcessor.AudioFormat.NOT_SET
    private var appliedPitch = 1f
    private var appliedSpeed = 1f
    private var sonicActive = false
    private val outBytes = ByteQueue()

    override fun onConfigure(format: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (format.encoding != C.ENCODING_PCM_16BIT && format.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        this.format = format
        PlaybackTuningConfig.frameLatencyMs = 1536 * 1000 / format.sampleRate.coerceAtLeast(1)
        resetSonic()
        return format
    }

    override fun onFlush() {
        resetSonic()
    }

    override fun onReset() {
        sonic = null
        format = AudioProcessor.AudioFormat.NOT_SET
        outBytes.clear()
        sonicActive = false
    }

    private fun resetSonic() {
        outBytes.clear()
        sonicActive = false
        appliedPitch = 1f
        appliedSpeed = 1f
        val f = format
        sonic = if (f.sampleRate > 0 && f.channelCount > 0) {
            SonicAudioProcessor().also { it.configure(f) }
        } else {
            null
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val pitch = PlaybackTuningConfig.pitchFactor()
        val speed = PlaybackTuningConfig.speedFactor()
        val wantActive = (pitch != 1f || speed != 1f) &&
            (format.channelCount == 1 || format.channelCount == 2)
        val s = sonic
        if (!wantActive || s == null) {
            // 倍率1（または Sonic が使えない形式）: 無加工で通す。
            // 変換中から戻ってきたときは Sonic 側の残りを捨てて即座に素通しへ切り替える。
            if (sonicActive) resetSonic()
            val out = replaceOutputBuffer(size)
            out.put(inputBuffer)
            out.flip()
            return
        }
        if (!sonicActive || pitch != appliedPitch || speed != appliedSpeed) {
            s.setSpeed(speed)
            s.setPitch(pitch)
            s.flush(AudioProcessor.StreamMetadata.DEFAULT)
            appliedPitch = pitch
            appliedSpeed = speed
            sonicActive = true
        }
        s.queueInput(inputBuffer)
        while (true) {
            val o = s.getOutput()
            if (!o.hasRemaining()) break
            outBytes.offer(o)
        }
        val n = outBytes.size
        val out = replaceOutputBuffer(n)
        if (n > 0) outBytes.drainTo(out, n)
        out.flip()
    }

    override fun onQueueEndOfStream() {
        val s = sonic
        if (sonicActive && s != null) {
            s.queueEndOfStream()
            while (true) {
                val o = s.getOutput()
                if (!o.hasRemaining()) break
                outBytes.offer(o)
            }
        }
        val n = outBytes.size
        val out = replaceOutputBuffer(n)
        if (n > 0) outBytes.drainTo(out, n)
        out.flip()
    }
}
