package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nissingeppomusic.data.AppInfo

/** アーティスト／アルバムへのフォーカス（M289。ArtistInfoManager が情報を取得する対象） */
sealed interface InfoSubject {
    data class Artist(val name: String) : InfoSubject
    data class Album(val name: String, val artist: String) : InfoSubject
}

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
    // アーティスト／アルバム情報（M289）: フォーカス中の対象と、取得できた画像・説明、ポップアップ開閉
    var infoSubject by mutableStateOf<InfoSubject?>(null)
    var infoImage by mutableStateOf<Bitmap?>(null)
    var infoDesc by mutableStateOf<String?>(null)
    var infoPopupOpen by mutableStateOf(false)
    // ライブラリ検索から「設定を検索」で渡されるクエリ（M304。MergeScreen 経由で設定画面へ渡す）
    var pendingSettingsSearch by mutableStateOf<String?>(null)
    // アーティスト画像の取得が進んだ合図（M334。表示リストの再計算キーにして円盤アイコンへ反映する）
    var artistInfoVersion by mutableStateOf(0)
}
