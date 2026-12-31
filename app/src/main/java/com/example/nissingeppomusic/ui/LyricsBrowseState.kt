package com.example.nissingeppomusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.data.AppInfo
import androidx.compose.runtime.mutableIntStateOf

/**
 * 歌詞ブラウズまわりの状態の集約ホルダー（M394）。
 * MergeScreen が個別に保持していた歌詞表示・ブラウズ関連の状態を1クラスにまとめる。
 */
class LyricsBrowseState {
    val isLyricsBrowsingState = mutableStateOf(false)
    val timingEditorOpenState = mutableStateOf(false)
    var pvFullscreen by mutableStateOf(false)
    val browsePvModeState = mutableStateOf(false)
    val browseFullscreenState = mutableStateOf(false)
    val browseLandscapeState = mutableStateOf(false)
    // ブラウン管最適化（4:3）: 横画面中に歌詞領域を4:3へ絞る（M688）
    val browseCrt43State = mutableStateOf(false)
    val browseMenuSignalState = mutableIntStateOf(0)
    val showLyricSearchState = mutableStateOf(false)
    val artworkViewerOpenState = mutableStateOf(false)
    // ヘッダーの画像ビューア（M429: ジャケット／背景画像の切り替え）の対象曲
    var browseViewerTrack by mutableStateOf<AppInfo?>(null)
    var lyricsSource by mutableStateOf("")
    val lyricOffsetMsState = mutableStateOf(0L)
    var lyricsBrowseStartIndex by mutableIntStateOf(0)
    var showLyrics by mutableStateOf(true)
    val lyricsLinesState = mutableStateOf<List<LyricLine>?>(null)
    val lyricsSongUriState = mutableStateOf<String?>(null)
    var lyricsLoading by mutableStateOf(false)
    var lyricsNotFound by mutableStateOf(false)
    var lyricsDisabledUri by mutableStateOf<String?>(null)
    var notFoundMsgVisible by mutableStateOf(false)
    var lyricTranslations by mutableStateOf<List<String>?>(null)
    val translationEnabledState = mutableStateOf(false)
}
