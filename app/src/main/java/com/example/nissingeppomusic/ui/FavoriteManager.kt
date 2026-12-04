package com.example.nissingeppomusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nissingeppomusic.data.AppPreferenceManager

/**
 * お気に入り（M171 を M198 で集約）: 登録キー集合の保持とトグル。
 * キーはローカル曲=ファイルパス、外部再生="ext|タイトル|アーティスト"。
 */
class FavoriteManager(private val prefs: AppPreferenceManager) {
    var paths by mutableStateOf(prefs.getFavoritePaths())
        private set

    /** 現在の曲のお気に入りキーを組み立てる（対象が無ければ null） */
    fun keyFor(
        isLocalPlayback: Boolean,
        localFilePath: String?,
        extTitle: String,
        extArtist: String
    ): String? = if (isLocalPlayback) {
        localFilePath?.takeIf { it.isNotBlank() }
    } else if (extTitle.isNotBlank()) {
        "ext|" + extTitle + "|" + extArtist
    } else null

    fun isFavorite(key: String?): Boolean = key != null && paths.contains(key)

    /** トグルして登録後の状態を返す */
    fun toggle(key: String): Boolean {
        val now = !paths.contains(key)
        prefs.setFavoritePath(key, now)
        paths = prefs.getFavoritePaths()
        return now
    }

    /** ダブルタップ用: 未登録なら登録だけする */
    fun addOnly(key: String) {
        if (!paths.contains(key)) {
            prefs.setFavoritePath(key, true)
            paths = prefs.getFavoritePaths()
        }
    }
}
