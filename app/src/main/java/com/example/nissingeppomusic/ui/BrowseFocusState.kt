package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.content.Context
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.ArtistInfoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    // 情報を取得中かどうか（M354。説明欄の「取得中」表示用）
    var infoLoading by mutableStateOf(false)
    // 表示中の情報がキャッシュ由来かどうかと、その取得日時（M355。拡大ポップアップの注記用）
    var infoFromCache by mutableStateOf(false)
    var infoFetchedAt by mutableStateOf<Long?>(null)
    var infoPopupOpen by mutableStateOf(false)
    // 複数アーティストの候補（M363。null でない間は選択ダイアログを出す）
    var artistChooser by mutableStateOf<List<Pair<String, List<String>>>?>(null)
    // ライブラリ検索から「設定を検索」で渡されるクエリ（M304。MergeScreen 経由で設定画面へ渡す）
    var pendingSettingsSearch by mutableStateOf<String?>(null)
    // アーティスト画像の取得が進んだ合図（M334。表示リストの再計算キーにして円盤アイコンへ反映する）
    var artistInfoVersion by mutableStateOf(0)

    /** 円盤アイコンへ反映済みの情報画像の印（M373）: 同じ画像で版数を上げ続けないための記録 */
    val appliedInfoImageStamps = mutableSetOf<String>()
}

/**
 * スクロールを止めずに即反映する分（M353）。
 * アーティスト／アルバムはキャッシュ済みの情報だけを使い（ネットワークに出ない）、
 * 無ければ何もしない。通常の曲は端末内のアートワークなのでそのまま反映する。
 * 取得が要る分は、従来どおりフォーカスが落ち着いてからの処理（MergeScreen 側）に任せる。
 */
suspend fun applyImmediateBrowseFocus(focus: BrowseFocusState, context: Context, fallbackArt: Bitmap?) {
    val subj = focus.infoSubject
    if (subj != null) {
        val info = withContext(Dispatchers.IO) {
            when (subj) {
                is InfoSubject.Artist -> ArtistInfoManager.cachedArtistInfo(context, subj.name)
                is InfoSubject.Album -> ArtistInfoManager.cachedAlbumInfo(context, subj.name, subj.artist)
            }
        } ?: return
        focus.infoDesc = info.description
        focus.infoImage = info.image
        focus.infoFromCache = info.fromCache
        focus.infoFetchedAt = info.fetchedAt
        val art = info.image ?: fallbackArt
        focus.artwork = art
        focus.palette = art?.let { withContext(Dispatchers.Default) { extractArtworkColors(it) } }
    } else {
        focus.infoDesc = null
        focus.infoImage = null
        focus.infoFromCache = false
        focus.infoFetchedAt = null
        focus.artwork = fallbackArt
        focus.palette = fallbackArt?.let { withContext(Dispatchers.Default) { extractArtworkColors(it) } }
    }
}

/**
 * 曲のアーティスト情報を見せる入口（M363）。
 * 分割して1人なら今までどおり即ポップアップ、複数なら候補の選択ダイアログを出す。
 * ホーム／ライブラリ／フォルダの各ヘッダーから共通で使う。
 */
fun requestArtistInfo(focus: BrowseFocusState, rawArtist: String) {
    if (rawArtist.isBlank()) return
    val groups = splitArtistGroups(rawArtist)
    when {
        groups.isEmpty() -> {
            focus.infoSubject = InfoSubject.Artist(rawArtist.trim())
            focus.infoPopupOpen = true
        }
        groups.size == 1 -> {
            focus.infoSubject = InfoSubject.Artist(groups[0].first)
            focus.infoPopupOpen = true
        }
        else -> focus.artistChooser = groups
    }
}
