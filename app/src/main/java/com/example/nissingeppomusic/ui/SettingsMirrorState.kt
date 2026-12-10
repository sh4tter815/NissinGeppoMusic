package com.example.nissingeppomusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import com.example.nissingeppomusic.data.AppPreferenceManager

/**
 * 設定ミラー状態の集約ホルダー（M394）。
 * MergeScreen が個別に保持していた設定値のミラー（約40個）を1クラスにまとめ、
 * MergeScreen の最大ラムダの捕捉を減らす。初期値は設定（prefs）から読む。
 */
class SettingsMirrorState(prefs: AppPreferenceManager) {
    var accentHex by mutableStateOf(prefs.getAccentColorHex())
    var subHex by mutableStateOf(prefs.getSubColorHex())
    var thirdHex by mutableStateOf(prefs.getThirdColorHex())
    var matchWallpaper by mutableStateOf(prefs.isMatchWallpaperColor())
    var matchArtwork by mutableStateOf(prefs.isMatchArtworkColor())
    var bgMode by mutableStateOf(prefs.getBackgroundMode())
    var bgOverlay by mutableStateOf(prefs.getBackgroundOverlay())
    var homeDiscLayout by mutableStateOf(prefs.getHomeDiscLayout())
    var uiStyleLibrary by mutableStateOf(prefs.getUiStyleLibrary())
    var uiStyleFolder by mutableStateOf(prefs.getUiStyleFolder())
    var styleOnboardingDone by mutableStateOf(prefs.isStyleOnboardingDone())
    var disc3d by mutableStateOf(prefs.isDisc3dEnabled())
    var disc3dTilt by mutableStateOf(prefs.isDisc3dTiltEnabled())
    var liquidBackground by mutableStateOf(prefs.isLiquidBackgroundEnabled())
    var liquidSpeed by mutableFloatStateOf(prefs.getLiquidSpeed())
    var liquidAlpha by mutableFloatStateOf(prefs.getLiquidAlpha())
    var wallpaperBlur by mutableFloatStateOf(prefs.getWallpaperBlurDp())
    var pvFontScale by mutableFloatStateOf(prefs.getPvFontScale())
    val pvTopOffsetState = mutableFloatStateOf(prefs.getPvTopOffsetDp())
    var headerOffsetY by mutableFloatStateOf(prefs.getHeaderOffsetY())
    var pvTextColorMode by mutableStateOf(prefs.getPvTextColor())
    var pvInterludeArt by mutableStateOf(prefs.isPvInterludeArtEnabled())
    val lyricsMasterEnabledState = mutableStateOf(prefs.isLyricsEnabled())
    var keepScreenOnPref by mutableStateOf(prefs.isKeepScreenOn())
    var pageTransitionSpeed by mutableFloatStateOf(prefs.getPageTransitionSpeed())
    var dateDisplayMode by mutableStateOf(prefs.getDateDisplayMode())
    var clockSeconds by mutableStateOf(prefs.isClockShowSeconds())
    var clock12h by mutableStateOf(prefs.isClock12h())
    var clockBattery by mutableStateOf(prefs.isClockShowBattery())
    var dateWareki by mutableStateOf(prefs.isDateWareki())
    var clockOffsetX by mutableFloatStateOf(prefs.getClockOffsetXDp())
    var clockOffsetY by mutableFloatStateOf(prefs.getClockOffsetYDp())
    val pvOffsetXState = mutableFloatStateOf(prefs.getPvOffsetXDp())
    val discOffsetYState = mutableFloatStateOf(prefs.getDiscOffsetY())
    var pvWidthDp by mutableFloatStateOf(prefs.getPvWidth())
    var pvHeightDp by mutableFloatStateOf(prefs.getPvHeight())
    var tonearmScale by mutableFloatStateOf(prefs.getTonearmScale())
    var lyricsDisplayMode by mutableStateOf(prefs.getLyricsDisplayMode())
    var lyricsPvFont by mutableStateOf(prefs.getLyricsPvFont())
    var fontChoice by mutableStateOf(prefs.getFontChoice())
    var customFontPath by mutableStateOf(prefs.getCustomFontPath())
    var useCustomFont by mutableStateOf(prefs.isUseCustomFont())
    var customBackgroundPath by mutableStateOf(prefs.getCustomBackgroundPath())
    var searchDestSel by mutableStateOf(prefs.getSearchDestinations())
}
