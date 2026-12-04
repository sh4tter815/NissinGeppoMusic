package com.example.nissingeppomusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nissingeppomusic.data.AppPreferenceManager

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

    /** トグルして登録後の状態を返す。旧形式で登録されていた場合は新形式へ移行して扱う */
    fun toggle(key: String): Boolean {
        val legacy = legacyKeyOf(key)
        val now = when {
            paths.contains(key) -> { prefs.setFavoritePath(key, false); false }
            legacy != null && paths.contains(legacy) -> { prefs.setFavoritePath(legacy, false); false }
            else -> { prefs.setFavoritePath(key, true); true }
        }
        paths = prefs.getFavoritePaths()
        return now
    }

    /** ダブルタップ用: 未登録なら登録だけする（旧形式があれば新形式へ移行） */
    fun addOnly(key: String) {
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
    }
}
