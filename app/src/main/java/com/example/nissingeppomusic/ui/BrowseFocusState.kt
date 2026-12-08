package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.ArtistInfoManager
import com.example.nissingeppomusic.data.ThumbnailManager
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
    // YouTube サムネ背景（M359）: フォーカス中の曲のサムネイル（キャッシュのみ）とそのパレット
    var thumbnail by mutableStateOf<Bitmap?>(null)
    var thumbnailPalette by mutableStateOf<ArtworkPalette?>(null)
    // 背景ディゾルブ用（M224。再生中の曲の背景にも使う）
    val dissolve = BackgroundDissolveState()
    // アーティスト／アルバム情報（M289）: フォーカス中の対象と、取得できた画像・説明、ポップアップ開閉
    var infoSubject by mutableStateOf<InfoSubject?>(null)
    var infoImage by mutableStateOf<Bitmap?>(null)
    var infoDesc by mutableStateOf<String?>(null)
    // 説明の引用元（M431: "VocaDB" / "初音ミクWiki" / "Wikipedia"。不明なら null）
    var infoDescSource by mutableStateOf<String?>(null)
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

    /** 落ち着き反映を済ませたフォーカスの印（M377）: 同じフォーカスへは再反映しない */
    var lastSettledFocusKey: String? = null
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
        // M374: 背景（artwork／palette）はここでは触らない。背景はスクロールが落ち着いてから
        // だけ更新する（即時反映するとチカチカするため）。ヘッダー用の情報だけ即時反映する
        focus.infoDesc = info.description
        focus.infoDescSource = info.descSource
        focus.infoImage = info.image
        focus.infoFromCache = info.fromCache
        focus.infoFetchedAt = info.fetchedAt
    } else {
        focus.infoDesc = null
        focus.infoDescSource = null
        focus.infoImage = null
        focus.infoFromCache = false
        focus.infoFetchedAt = null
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

/**
 * フォーカスの即時反映・落ち着き反映・情報ポップアップの効果（M386: MergeScreen から切り出し）。
 * 取得はキャッシュだけ（M369）。取得自体は起動時・復帰時の差分更新（CacheWarmupManager）のみ。
 */
@Composable
fun BrowseFocusEffects(
    browseFocus: BrowseFocusState,
    currentPage: Int,
    context: Context,
    bgMode: String
) {
    LaunchedEffect(browseFocus.track, currentPage) {
        if (currentPage == 2 || currentPage == 3) {
            val t = browseFocus.track
            if (t != null) {
                // キャッシュ済みの情報は、落ち着くのを待たずスクロール中でも即反映する（M353）
                // M374: 曲（情報対象でないもの）は即時反映しない。背景がスクロール中ずっと入れ替わって
                // チカチカするため、曲の背景は落ち着いてから（下の delay の後）だけ更新する
                if (browseFocus.infoSubject != null) {
                    applyImmediateBrowseFocus(browseFocus, context, t.albumArt)
                }
                delay(350)
                // M377: 同じフォーカスへの落ち着き反映は1回だけ（再反映の繰り返しが取得ループになっていた）
                val settleKey = browseFocus.infoSubject?.let { s ->
                    when (s) {
                        is InfoSubject.Artist -> "artist::" + s.name
                        is InfoSubject.Album -> "album::" + s.name + "|" + s.artist
                    }
                } ?: ("track::" + t.packageName + "|" + t.filePath)
                if (browseFocus.lastSettledFocusKey == settleKey) {
                    browseFocus.infoLoading = false
                    return@LaunchedEffect
                }
                browseFocus.lastSettledFocusKey = settleKey
                val subj = browseFocus.infoSubject
                if (subj != null) {
                    // アーティスト／アルバムにフォーカス中は、情報（画像・説明）をキャッシュから差し替える（M289）
                    browseFocus.infoLoading = true
                    val info = when (subj) {
                        is InfoSubject.Artist -> ArtistInfoManager.cachedArtistInfo(context, subj.name)
                        is InfoSubject.Album -> ArtistInfoManager.cachedAlbumInfo(context, subj.name, subj.artist)
                    }
                    browseFocus.infoDesc = info?.description
                    browseFocus.infoDescSource = info?.descSource
                    browseFocus.infoImage = info?.image
                    browseFocus.infoFromCache = info?.fromCache == true
                    browseFocus.infoFetchedAt = info?.fetchedAt
                    // アーティスト画像が取れたら、円盤アイコンへも反映させる（M334）
                    // M373: 同じ画像では版数を上げない（上げ続けるとリスト再計算→フォーカス再実行の無限ループになる）
                    if (subj is InfoSubject.Artist && info?.image != null) {
                        val stamp = subj.name + "@" + (info.fetchedAt ?: 0L)
                        if (browseFocus.appliedInfoImageStamps.add(stamp)) browseFocus.artistInfoVersion++
                    }
                    val art = info?.image ?: t.albumArt
                    browseFocus.artwork = art
                    browseFocus.palette = art?.let { withContext(Dispatchers.Default) { extractArtworkColors(it) } }
                    browseFocus.infoLoading = false
                } else {
                    browseFocus.infoLoading = false
                    browseFocus.infoDesc = null
                    browseFocus.infoDescSource = null
                    browseFocus.infoImage = null
                    browseFocus.infoFromCache = false
                    browseFocus.infoFetchedAt = null
                    browseFocus.artwork = t.albumArt
                    browseFocus.palette = t.albumArt?.let { withContext(Dispatchers.Default) { extractArtworkColors(it) } }
                }
                // YouTube サムネ背景（M359）: フォーカス中の曲のサムネをキャッシュから用意する（取得はしない）
                if (bgMode == "youtube") {
                    val thumb = withContext(Dispatchers.IO) { ThumbnailManager.loadCached(context, t.label, t.artist) }
                    browseFocus.thumbnail = thumb
                    browseFocus.thumbnailPalette = thumb?.let { withContext(Dispatchers.Default) { extractArtworkColors(it) } }
                } else {
                    browseFocus.thumbnail = null
                    browseFocus.thumbnailPalette = null
                }
            } else {
                // ハイライトが曲でなくなったら、背景も再生中の曲へ戻す（M225）
                browseFocus.lastSettledFocusKey = null
                browseFocus.infoLoading = false
                browseFocus.artwork = null
                browseFocus.palette = null
                browseFocus.thumbnail = null
                browseFocus.thumbnailPalette = null
                browseFocus.infoDesc = null
                browseFocus.infoDescSource = null
                browseFocus.infoImage = null
                browseFocus.infoFromCache = false
                browseFocus.infoFetchedAt = null
            }
        }
    }
    // 情報ポップアップを開いたときは、ページに関係なく説明・画像を表示する（M294）
    // M369: ネットワーク取得はせず、キャッシュだけを使う（取得は起動時の差分更新のみ）
    LaunchedEffect(browseFocus.infoPopupOpen, browseFocus.infoSubject) {
        val subj = browseFocus.infoSubject
        if (browseFocus.infoPopupOpen && subj != null) {
            browseFocus.infoLoading = true
            try {
                val info = when (subj) {
                    is InfoSubject.Artist -> ArtistInfoManager.cachedArtistInfo(context, subj.name)
                    is InfoSubject.Album -> ArtistInfoManager.cachedAlbumInfo(context, subj.name, subj.artist)
                }
                browseFocus.infoDesc = info?.description
                browseFocus.infoDescSource = info?.descSource
                browseFocus.infoImage = info?.image
                browseFocus.infoFromCache = info?.fromCache == true
                browseFocus.infoFetchedAt = info?.fetchedAt
            } finally {
                browseFocus.infoLoading = false
            }
        }
    }
}
