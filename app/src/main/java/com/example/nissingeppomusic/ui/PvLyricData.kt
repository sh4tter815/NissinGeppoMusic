package com.example.nissingeppomusic.ui

import androidx.compose.ui.graphics.Color
import com.example.nissingeppomusic.data.LyricLine

// 歌詞PVのデータ定義（色名・カタカナ英訳・コーラス判定・入場方向）。
// 対応表の中身は LyricEffectsData が持つ。配信データ（このリポジトリ直下の lyric_effects.json）が
// 取得できればそちらが優先され、無ければ内蔵デフォルトが使われる。



val CHORUS_REGEX = Regex("^(yeah|yea|ah|oh|ooh|wow|la|na|hey|uh|yay|hoo|ha|mm|hmm)+$")

fun isChorusWord(text: String): Boolean {
    val t = text.trim().lowercase().trim('!', '?', ',', '.', '~', '〜', '・')
    if (t.isEmpty() || !t.all { it in 'a'..'z' }) return false
    return CHORUS_REGEX.matches(t)
}

/** 色名が出てきたら、その文字をその色で塗るための対応表（長い語を先に判定） */
val COLOR_WORDS: List<Pair<String, Color>>
    get() = LyricEffectsData.colorWords
// 色名ではないけれど色を連想させる言葉 → 連想色で塗る（愛→ピンク、血→赤、夜→藍、月→金）
val ASSOC_COLOR_WORDS: List<Pair<String, Color>>
    get() = LyricEffectsData.assocColorWords
val KATAKANA_EN: Map<String, String>
    get() = LyricEffectsData.katakanaEn

// エフェクト系の対象単語（データ配信側。対象語の追加は lyric_effects.json の更新だけで済む）
val DRIP_WORDS: List<Pair<String, Color>>
    get() = LyricEffectsData.dripWords
val DRIP_EXCLUSIONS: Map<String, List<String>>
    get() = LyricEffectsData.dripExclusions
val DREAM_WORDS: List<String>
    get() = LyricEffectsData.dreamWords
val WAVE_WORDS: List<String>
    get() = LyricEffectsData.waveWords
val SAND_WORDS: List<String>
    get() = LyricEffectsData.sandWords
val WIND_WORDS: List<String>
    get() = LyricEffectsData.windWords
val FALL_WORDS: List<String>
    get() = LyricEffectsData.fallWords
val RIPPLE_WORDS: List<String>
    get() = LyricEffectsData.rippleWords
val MOSAIC_WORDS: List<String>
    get() = LyricEffectsData.mosaicWords
val PILE_WORDS: List<String>
    get() = LyricEffectsData.pileWords
val PARTS_WORDS: List<String>
    get() = LyricEffectsData.partsWords
val BOUNCE_WORDS: List<String>
    get() = LyricEffectsData.bounceWords
val QUAKE_WORDS: List<String>
    get() = LyricEffectsData.quakeWords
val TUNE_SWAY_AMP: Float
    get() = LyricEffectsData.tuningSwayAmp
val TUNE_CAM_SLIDE: Float
    get() = LyricEffectsData.tuningCamSlide
val TUNE_DRIFT_AMP: Float
    get() = LyricEffectsData.tuningDriftAmp
val GHOST_WORDS: List<String>
    get() = LyricEffectsData.ghostWords
val SPARKLE_WORDS: List<String>
    get() = LyricEffectsData.sparkleWords
val DARK_WORDS: List<String>
    get() = LyricEffectsData.darkWords
val STRETCH_VERTICAL_WORDS: List<String>
    get() = LyricEffectsData.stretchVerticalWords
val STRETCH_HORIZONTAL_WORDS: List<String>
    get() = LyricEffectsData.stretchHorizontalWords
val AMBIENT_WORDS: List<Pair<String, Int>>
    get() = LyricEffectsData.ambientWords

val PV_ENTRY_DIRS = listOf(
    0f to -1f, 0.72f to -0.72f, 1f to 0f, 0.72f to 0.72f,
    0f to 1f, -0.72f to 0.72f, -1f to 0f, -0.72f to -0.72f
)

