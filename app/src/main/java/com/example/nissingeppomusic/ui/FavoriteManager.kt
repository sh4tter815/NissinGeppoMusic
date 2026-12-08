package com.example.nissingeppomusic.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppPreferenceManager
import java.io.File
import java.security.MessageDigest

/**
 * お気に入り（M171 を M198 で集約）: 登録キー集合の保持とトグル。
 * キーはローカル曲=ファイルパス、外部再生="ext|パッケージ名|タイトル|アーティスト"（M210 でパッケージ名を追加）。
 * 旧形式 "ext|タイトル|アーティスト" の登録も、照合時に読み替えて移行する。
 */

/** 外部お気に入りキーを (パッケージ名, タイトル, アーティスト) に分解する。新旧両形式に対応 */
fun parseExtFavoriteKey(key: String): Triple<String, String, String>? {
    if (!key.startsWith("ext|")) return null
    val parts = key.removePrefix("ext|").split("|")
    return when {
        parts.size >= 3 -> Triple(parts[0], parts[1], parts.drop(2).joinToString("|"))
        parts.size == 2 -> Triple("", parts[0], parts[1])
        else -> null
    }
}
class FavoriteManager(private val prefs: AppPreferenceManager) {
    var paths by mutableStateOf(prefs.getFavoritePaths())
        private set

    /** 現在の曲のお気に入りキーを組み立てる（対象が無ければ null） */
    fun keyFor(
        isLocalPlayback: Boolean,
        localFilePath: String?,
        extTitle: String,
        extArtist: String,
        extPackage: String = ""
    ): String? = if (isLocalPlayback) {
        localFilePath?.takeIf { it.isNotBlank() }
    } else if (extTitle.isNotBlank()) {
        if (extPackage.isNotBlank()) "ext|" + extPackage + "|" + extTitle + "|" + extArtist
        else "ext|" + extTitle + "|" + extArtist
    } else null

    /** 旧形式キー（パッケージ名なし）を返す。新形式でない場合は null */
    private fun legacyKeyOf(key: String): String? {
        val parsed = parseExtFavoriteKey(key) ?: return null
        if (parsed.first.isBlank()) return null
        return "ext|" + parsed.second + "|" + parsed.third
    }

    fun isFavorite(key: String?): Boolean {
        if (key == null) return false
        if (paths.contains(key)) return true
        val legacy = legacyKeyOf(key) ?: return false
        return paths.contains(legacy)
    }

    /** トグルして登録後の状態を返す。旧形式で登録されていた場合は新形式へ移行して扱う。
     *  外部お気に入りはアートワークのキャッシュ保存/削除も連動する（M253、context と artwork を渡した時だけ） */
    fun toggle(key: String, context: Context? = null, artwork: Bitmap? = null): Boolean {
        val legacy = legacyKeyOf(key)
        val now = when {
            paths.contains(key) -> { prefs.setFavoritePath(key, false); false }
            legacy != null && paths.contains(legacy) -> { prefs.setFavoritePath(legacy, false); false }
            else -> { prefs.setFavoritePath(key, true); true }
        }
        paths = prefs.getFavoritePaths()
        if (context != null && key.startsWith("ext|")) {
            if (now) cacheExtFavoriteArtwork(context, key, artwork)
            else deleteExtFavoriteArtwork(context, key)
        }
        return now
    }

    /** ダブルタップ用: 未登録なら登録だけする（旧形式があれば新形式へ移行）。
     *  外部お気に入りはアートワークも保存する（M253、context を渡した時だけ） */
    fun addOnly(key: String, context: Context? = null, artwork: Bitmap? = null) {
        val legacy = legacyKeyOf(key)
        when {
            paths.contains(key) -> {}
            legacy != null && paths.contains(legacy) -> {
                prefs.setFavoritePath(legacy, false)
                prefs.setFavoritePath(key, true)
                paths = prefs.getFavoritePaths()
            }
            else -> {
                prefs.setFavoritePath(key, true)
                paths = prefs.getFavoritePaths()
            }
        }
        if (context != null && key.startsWith("ext|")) cacheExtFavoriteArtwork(context, key, artwork)
    }
}

/** 外部お気に入りのアートワーク保存先（M253）。キー文字列のMD5をファイル名にする */
private fun extFavoriteArtFile(context: Context, key: String): File {
    val md = MessageDigest.getInstance("MD5").digest(key.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    return File(File(context.filesDir, "fav_ext_art").apply { mkdirs() }, md + ".jpg")
}

/** 外部お気に入り登録時に、再生中セッションのアートワークを端末へ保存する（M253） */
fun cacheExtFavoriteArtwork(context: Context, key: String, bitmap: Bitmap?) {
    if (!key.startsWith("ext|") || bitmap == null) return
    try {
        extFavoriteArtFile(context, key).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
    } catch (e: Exception) { }
}

/** 保存済みの外部お気に入りアートワークを読む（無ければ null、M253） */
fun loadExtFavoriteArtwork(context: Context, key: String): Bitmap? {
    if (!key.startsWith("ext|")) return null
    val f = extFavoriteArtFile(context, key)
    if (!f.exists()) return null
    return try { BitmapFactory.decodeFile(f.absolutePath) } catch (e: Exception) { null }
}

/** 外部お気に入りの解除時にキャッシュを消す（M253） */
fun deleteExtFavoriteArtwork(context: Context, key: String) {
    if (!key.startsWith("ext|")) return
    try { extFavoriteArtFile(context, key).delete() } catch (e: Exception) { }
}

/**
 * 外部お気に入りのタップ再生（M253）: Spotify は playFromSearch を受け付けたふりをして
 * 再生しない（M240）ので最初から検索リンクで開く。それ以外はセッション検索再生を試し、
 * ダメなら検索を開く／アプリを起動する。
 */
fun handleExtFavoriteTap(
    key: String,
    music: MusicController,
    context: Context,
    openSearch: (String, String) -> Unit
) {
    val parsed = parseExtFavoriteKey(key) ?: return
    val query = (parsed.second + " " + parsed.third).trim()
    if (parsed.first == "com.spotify.music") {
        openSearch("spotify", query)
        return
    }
    if (!music.playFromSearch(parsed.first, query)) {
        val kind = when (parsed.first) {
            "com.google.android.apps.youtube.music" -> "ytmusic"
            "com.google.android.youtube" -> "youtube"
            "com.apple.android.music" -> "apple"
            "com.soundcloud.android" -> "soundcloud"
            else -> null
        }
        if (kind != null) {
            openSearch(kind, query)
        } else if (parsed.first.isNotBlank()) {
            try {
                val launch = context.packageManager.getLaunchIntentForPackage(parsed.first)
                if (launch != null) context.startActivity(launch)
            } catch (e: Exception) { }
        }
    }
}

/** お気に入りから再生する時のキューの範囲（M435） */
enum class FavoritePlayScope { FAVORITES, ALL, ARTIST, ALBUM }

/**
 * お気に入り再生ポップアップの状態ホルダー（M435）。
 * MergeScreen の最大ラムダの捕捉を増やさないため、対象曲とお気に入り一覧の控えをここに集約する
 */
class FavoritePlayState {
    var target by mutableStateOf<AppInfo?>(null)
    var favorites: List<AppInfo> = emptyList()
    fun open(song: AppInfo, favoritesList: List<AppInfo>) {
        target = song
        favorites = favoritesList
    }
    fun clear() {
        target = null
        favorites = emptyList()
    }
}

/**
 * 選んだ範囲で再生キューの元になる曲リストを作る（M435）。タップした曲は必ず含む。
 * 苦手の曲は自動でキューに入れない（M435。タップした曲自身は自分で選んだので例外）
 */
fun buildFavoritePlayQueue(scope: FavoritePlayScope, song: AppInfo, favorites: List<AppInfo>, all: List<AppInfo>): List<AppInfo> {
    fun isTrack(a: AppInfo): Boolean =
        !a.packageName.startsWith("artist::") && !a.packageName.startsWith("album::") && !a.packageName.startsWith("ext|")
    val tracks = all.filter { isTrack(it) && !it.isHidden }
    val base = when (scope) {
        FavoritePlayScope.FAVORITES -> favorites.filter { isTrack(it) }
        FavoritePlayScope.ALL -> tracks
        FavoritePlayScope.ARTIST -> {
            val names = splitArtists(song.artist)
            tracks.filter { t -> splitArtists(t.artist).any { it in names } }
                .sortedWith(compareBy({ it.album }, { it.trackNumber }, { it.label }))
        }
        FavoritePlayScope.ALBUM -> tracks.filter { song.album.isNotBlank() && it.album == song.album }
            .sortedWith(compareBy({ if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }, { it.label }))
    }
    return base.filter { !it.isNigate || it.packageName == song.packageName }
}
