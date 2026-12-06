package com.example.nissingeppomusic.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import com.example.nissingeppomusic.MainActivity

/**
 * プレイヤーとメディアセッションの所有者。
 * 画面側（MusicPlayerManager）と PlaybackService が同じインスタンスを共有する。
 */
object PlaybackCore {
    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    @Synchronized
    fun player(context: Context): ExoPlayer {
        ensure(context)
        return exoPlayer!!
    }

    @Synchronized
    fun session(context: Context): MediaSession {
        ensure(context)
        return mediaSession!!
    }

    fun sessionOrNull(): MediaSession? = mediaSession

    private fun ensure(context: Context) {
        if (exoPlayer != null) return
        val appContext = context.applicationContext
        // オーディオフォーカスはプレイヤーに任せる:
        // 自分が再生を始めるとフォーカスを取り、再生中の他アプリが止まる。
        // 逆に電話や他アプリが割り込むと、自動で一時停止／音量低下する
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        // 帯域拡張（DSP）プロセッサを常時チェーンに入れる（無効時はそのまま通すだけ）
        val apm = AppPreferenceManager(appContext)
        NormalizeConfig.enabled = apm.isNormalizeEnabled()
        CompressorConfig.enabled = apm.isCompressorEnabled()
        CompressorConfig.level = apm.getCompressorLevel()
        BandwidthExtensionConfig.enabled = apm.isBandwidthExtensionEnabled()
        BandwidthExtensionConfig.level = apm.getBandwidthExtensionLevel()
        VocalCancelConfig.enabled = apm.isVocalCancelEnabled()
        VocalCancelConfig.level = apm.getVocalCancelLevel()
        WideCenterConfig.width = apm.getVocalCancelWidth()
        VocalCancelConfig.midBoost = apm.getVocalCancelMidBoost()
        VocalCancelConfig.sideSuppress = apm.getVocalSideSuppress()
        GuideMelodyConfig.enabled = apm.isGuideMelodyEnabled()
        VocalCancelConfig.bandLowHz = apm.getVocalBandLowHz()
        VocalCancelConfig.bandHighHz = apm.getVocalBandHighHz()
        EnhancerConfig.enabled = apm.isEnhancerEnabled()
        EnhancerConfig.level = apm.getEnhancerLevel()
        SurroundConfig.enabled = apm.isSurroundEnabled()
        SurroundConfig.level = apm.getSurroundLevel()
        SurroundConfig.karaokeAuto = apm.isKaraokeSurroundEnabled()
        AnalogAmpConfig.enabled = apm.isAnalogAmpEnabled()
        AnalogAmpConfig.level = apm.getAnalogAmpLevel()
        CassetteConfig.enabled = apm.isCassetteModeEnabled()
        CassetteConfig.level = apm.getCassetteLevel()
        VinylNoiseConfig.enabled = apm.isVinylNoiseEnabled()
        VinylNoiseConfig.level = apm.getVinylNoiseLevel()
        Pitch432Config.enabled = apm.isPitch432Enabled()
        BitPerfectConfig.enabled = apm.isBitPerfectEnabled()
        PlaybackTuningConfig.speed = apm.getPlaybackSpeed()
        PlaybackTuningConfig.keySemitones = apm.getKeySemitones()
        val renderersFactory = object : DefaultRenderersFactory(appContext) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder()
                    .setAudioProcessors(arrayOf(NormalizeProcessor(), CompressorProcessor(), WideCenterProcessor(), VocalCancelProcessor(), EnhancerProcessor(), SurroundProcessor(), BandwidthExtensionProcessor(), AnalogAmpProcessor(), CassetteProcessor(), VinylNoiseProcessor(), PitchShiftProcessor()))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
        val player = ExoPlayer.Builder(appContext, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exoPlayer = player
        run {
            // M311→M319: 音程もスピードも PlaybackParameters に任せない
            // （キー -3 でもスピード低下でも、同じフリーズが再発したため）。
            // キー・432Hz・スピードはすべてチェーン内の PitchShiftProcessor が処理する
            player.playbackParameters = androidx.media3.common.PlaybackParameters(1f, 1f)
        }
        // 通知やランチャーのアートワークタップから開く先として、起動中の画面自身を指定する。
        // singleTask と合わせて、タップしても新規セッションにならず再生中の画面が前面に出る
        val sessionActivityIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        val sessionActivity = PendingIntent.getActivity(
            appContext,
            0,
            sessionActivityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        mediaSession = MediaSession.Builder(appContext, player)
            .setSessionActivity(sessionActivity)
            .build()
    }
}
