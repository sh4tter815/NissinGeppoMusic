package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nissingeppomusic.data.AppInfo

/**
 * 曲一覧・フォルダでハイライト中の曲に連動する、背景とヘッダー用の状態ホルダー（M218）。
 * track は円盤のフォーカスに即追随し、artwork と palette はフォーカスが落ち着いてから差し替える
 * （回転中に背景が暴れないようにするため）。状態をホルダー1個に集約して MergeScreen の捕捉を増やさない。
 */
class BrowseFocusState {
    var track by mutableStateOf<AppInfo?>(null)
    var artwork by mutableStateOf<Bitmap?>(null)
    var palette by mutableStateOf<ArtworkPalette?>(null)
    // 背景ディゾルブ用（M224。再生中の曲の背景にも使う）
    val dissolve = BackgroundDissolveState()
}
