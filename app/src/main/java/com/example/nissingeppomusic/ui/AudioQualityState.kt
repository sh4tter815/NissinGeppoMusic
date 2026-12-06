package com.example.nissingeppomusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.data.MusicPlayerManager

/**
 * 音質（DSP）まわりの状態と切り替え処理（M194 で Main から切り出し）。
 * 切り替え時の処理内容（prefs への保存、ビットパーフェクトとの排他、再生チューニングの再適用）は
 * Main の音質ダイアログにあったラムダをそのまま移したもので、動作は変えていない。
 */
class AudioQualityState(
    private val prefs: AppPreferenceManager,
    private val player: MusicPlayerManager
) {
    var bandwidthExtEnabled by mutableStateOf(prefs.isBandwidthExtensionEnabled())
    var bandwidthExtLevel by mutableFloatStateOf(prefs.getBandwidthExtensionLevel())
    var vocalCancelEnabled by mutableStateOf(prefs.isVocalCancelEnabled())
    var vocalCancelLevel by mutableFloatStateOf(prefs.getVocalCancelLevel())
    var vocalCancelWidth by mutableFloatStateOf(prefs.getVocalCancelWidth())
    var vocalCancelMidBoost by mutableFloatStateOf(prefs.getVocalCancelMidBoost())
    var vocalSideSuppress by mutableFloatStateOf(prefs.getVocalSideSuppress())
    var vocalBandLowHz by mutableFloatStateOf(prefs.getVocalBandLowHz())
    var vocalBandHighHz by mutableFloatStateOf(prefs.getVocalBandHighHz())
    var guideMelodyEnabled by mutableStateOf(prefs.isGuideMelodyEnabled())
    var karaokeSurroundEnabled by mutableStateOf(prefs.isKaraokeSurroundEnabled())
    var cassetteEnabled by mutableStateOf(prefs.isCassetteModeEnabled())
    var cassetteLevel by mutableFloatStateOf(prefs.getCassetteLevel())
    var vinylNoiseEnabled by mutableStateOf(prefs.isVinylNoiseEnabled())
    var vinylNoiseLevel by mutableFloatStateOf(prefs.getVinylNoiseLevel())
    var pitch432Enabled by mutableStateOf(prefs.isPitch432Enabled())
    var normalizeEnabled by mutableStateOf(prefs.isNormalizeEnabled())
    var compressorEnabled by mutableStateOf(prefs.isCompressorEnabled())
    var compressorLevel by mutableFloatStateOf(prefs.getCompressorLevel())
    var enhancerEnabled by mutableStateOf(prefs.isEnhancerEnabled())
    var enhancerLevel by mutableFloatStateOf(prefs.getEnhancerLevel())
    var enhancerAutoCompressed by mutableStateOf(prefs.isEnhancerAutoCompressed())
    var surroundEnabled by mutableStateOf(prefs.isSurroundEnabled())
    var surroundLevel by mutableFloatStateOf(prefs.getSurroundLevel())
    var analogAmpEnabled by mutableStateOf(prefs.isAnalogAmpEnabled())
    var analogAmpLevel by mutableFloatStateOf(prefs.getAnalogAmpLevel())
    var playbackSpeed by mutableFloatStateOf(prefs.getPlaybackSpeed())
    var keySemitones by mutableIntStateOf(prefs.getKeySemitones())
    var bitPerfectEnabled by mutableStateOf(prefs.isBitPerfectEnabled())

    /** ページ切り替え時の再読込（Main の再読込 effect にあった代入をそのまま移したもの） */
    fun reloadFromPrefs() {
        vocalCancelEnabled = prefs.isVocalCancelEnabled()
        vocalCancelLevel = prefs.getVocalCancelLevel()
        vocalCancelWidth = prefs.getVocalCancelWidth()
        vocalCancelMidBoost = prefs.getVocalCancelMidBoost()
        vocalSideSuppress = prefs.getVocalSideSuppress()
        vocalBandLowHz = prefs.getVocalBandLowHz()
        vocalBandHighHz = prefs.getVocalBandHighHz()
        guideMelodyEnabled = prefs.isGuideMelodyEnabled()
        karaokeSurroundEnabled = prefs.isKaraokeSurroundEnabled()
        cassetteEnabled = prefs.isCassetteModeEnabled()
        cassetteLevel = prefs.getCassetteLevel()
        pitch432Enabled = prefs.isPitch432Enabled()
        playbackSpeed = prefs.getPlaybackSpeed()
        keySemitones = prefs.getKeySemitones()
        bitPerfectEnabled = prefs.isBitPerfectEnabled()
    }

    fun toggleNormalize() {
        normalizeEnabled = !normalizeEnabled
        prefs.setNormalizeEnabled(normalizeEnabled)
        if (normalizeEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
    }

    fun toggleCompressor() {
        compressorEnabled = !compressorEnabled
        prefs.setCompressorEnabled(compressorEnabled)
        if (compressorEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
    }

    fun applyCompressorLevel(v: Float) {
        compressorLevel = v
        prefs.setCompressorLevel(v)
    }

    fun toggleBandwidthExt() {
        bandwidthExtEnabled = !bandwidthExtEnabled
        prefs.setBandwidthExtensionEnabled(bandwidthExtEnabled)
        if (bandwidthExtEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
    }

    fun setBandwidthLevel(v: Float) {
        bandwidthExtLevel = v
        prefs.setBandwidthExtensionLevel(v)
    }

    fun toggleEnhancer() {
        enhancerEnabled = !enhancerEnabled
        prefs.setEnhancerEnabled(enhancerEnabled)
        if (enhancerEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
        player.applyEnhancerAuto()
    }

    fun toggleEnhancerAuto() {
        enhancerAutoCompressed = !enhancerAutoCompressed
        prefs.setEnhancerAutoCompressed(enhancerAutoCompressed)
        player.applyEnhancerAuto()
    }

    fun applyEnhancerLevel(v: Float) {
        enhancerLevel = v
        prefs.setEnhancerLevel(v)
    }

    fun toggleSurround() {
        surroundEnabled = !surroundEnabled
        prefs.setSurroundEnabled(surroundEnabled)
        if (surroundEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
    }

    fun applySurroundLevel(v: Float) {
        surroundLevel = v
        prefs.setSurroundLevel(v)
    }

    fun toggleAnalogAmp() {
        analogAmpEnabled = !analogAmpEnabled
        prefs.setAnalogAmpEnabled(analogAmpEnabled)
        if (analogAmpEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
    }

    fun applyAnalogAmpLevel(v: Float) {
        analogAmpLevel = v
        prefs.setAnalogAmpLevel(v)
    }

    fun toggleCassette() {
        cassetteEnabled = !cassetteEnabled
        prefs.setCassetteModeEnabled(cassetteEnabled)
        if (cassetteEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
        player.applyPlaybackTuning()
    }

    fun applyCassetteLevel(v: Float) {
        cassetteLevel = v
        prefs.setCassetteLevel(v)
    }

    fun toggleVinylNoise() {
        vinylNoiseEnabled = !vinylNoiseEnabled
        prefs.setVinylNoiseEnabled(vinylNoiseEnabled)
        if (vinylNoiseEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
    }

    fun applyVinylNoiseLevel(v: Float) {
        vinylNoiseLevel = v
        prefs.setVinylNoiseLevel(v)
    }

    fun togglePitch432() {
        pitch432Enabled = !pitch432Enabled
        prefs.setPitch432Enabled(pitch432Enabled)
        if (pitch432Enabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
        player.applyPlaybackTuning()
    }

    fun toggleVocalCancel() {
        vocalCancelEnabled = !vocalCancelEnabled
        prefs.setVocalCancelEnabled(vocalCancelEnabled)
        if (vocalCancelEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; prefs.setBitPerfectEnabled(false) }
    }

    fun applyVocalCancelLevel(v: Float) {
        vocalCancelLevel = v
        prefs.setVocalCancelLevel(v)
    }

    fun applyVocalCancelWidth(v: Float) {
        vocalCancelWidth = v
        prefs.setVocalCancelWidth(v)
    }

    fun applyVocalCancelMidBoost(v: Float) {
        vocalCancelMidBoost = v
        prefs.setVocalCancelMidBoost(v)
    }

    fun applyVocalSideSuppress(v: Float) {
        vocalSideSuppress = v
        prefs.setVocalSideSuppress(v)
    }

    fun applyGuideMelodyEnabled(v: Boolean) {
        guideMelodyEnabled = v
        prefs.setGuideMelodyEnabled(v)
    }

    fun applyKaraokeSurroundEnabled(v: Boolean) {
        karaokeSurroundEnabled = v
        prefs.setKaraokeSurroundEnabled(v)
    }

    fun applyVocalBand(lowHz: Float, highHz: Float) {
        vocalBandLowHz = lowHz
        vocalBandHighHz = highHz
        prefs.setVocalBandLowHz(lowHz)
        prefs.setVocalBandHighHz(highHz)
    }

    fun keyMinus() {
        keySemitones -= 1
        prefs.setKeySemitones(keySemitones)
        player.applyPlaybackTuning()
    }

    fun keyPlus() {
        keySemitones += 1
        prefs.setKeySemitones(keySemitones)
        player.applyPlaybackTuning()
    }

    fun speedMinus() {
        playbackSpeed = (Math.round((playbackSpeed - 0.05f) * 100) / 100f).coerceIn(0.5f, 1.5f)
        prefs.setPlaybackSpeed(playbackSpeed)
        player.applyPlaybackTuning()
    }

    fun speedPlus() {
        playbackSpeed = (Math.round((playbackSpeed + 0.05f) * 100) / 100f).coerceIn(0.5f, 1.5f)
        prefs.setPlaybackSpeed(playbackSpeed)
        player.applyPlaybackTuning()
    }

    fun toggleBitPerfect() {
        // ビットパーフェクトは「バイパス」専用。他エフェクトの設定は保持したまま、
        // 効かなくするだけ（DAWのソロ機能のように、解除すれば元の設定がそのまま戻る）
        bitPerfectEnabled = !bitPerfectEnabled
        prefs.setBitPerfectEnabled(bitPerfectEnabled)
        player.applyPlaybackTuning()
    }
}
