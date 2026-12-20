package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.nissingeppomusic.data.AppInfo

/**
 * 動的フォルダ（M169b/M170 を M198 で集約）: ランキングとおすすめ（スマートフォルダ）の
 * 右円の中身を、選択中のナビ項目に応じて組み立てる。
 * 集計そのもの（rankingTopTracks 等）は FolderNav.kt の関数を使う。
 */
data class AutoFolderContent(
    val rankingTracks: List<AppInfo>,
    val rankingRanks: Map<String, Int>,
    val rankingArtists: List<Pair<String, Int>>,
    val discApps: List<AppInfo>
)

@Composable
fun rememberAutoFolderContent(
    selectedNavId: String?,
    isEditingFolder: Boolean,
    allApps: List<AppInfo>,
    trackPlayStats: Map<String, Pair<Int, Long>>,
    lyricsPresence: Map<String, Triple<Boolean, Boolean, Boolean>>,
    favoritePaths: Set<String>,
    foldersMap: Map<String, Pair<String, List<String>>>,
    folderPackages: List<String>,
    rankingArtist: String?,
    favoriteOrder: List<String> = emptyList(),
    yomiMap: Map<String, String> = emptyMap(),
    estimatedYomiKeys: Set<String> = emptySet()
): AutoFolderContent {
val rankingTracks = remember(selectedNavId, trackPlayStats, allApps) {
    if (selectedNavId == "rank::title") rankingTopTracks(allApps, trackPlayStats) else emptyList()
}
val rankingRanks = remember(rankingTracks) {
    rankingTracks.mapIndexed { i, t -> t.packageName to (i + 1) }.toMap()
}
val rankingArtists = remember(selectedNavId, trackPlayStats, allApps) {
    if (selectedNavId == "rank::artist") rankingTopArtists(allApps, trackPlayStats) else emptyList()
}
// 外部お気に入りのアートワークキャッシュ（M253）: 登録時に保存された画像をキーごとに読み込む
val extArtContext = LocalContext.current
val extArtworks = remember(favoritePaths, extArtContext) {
    favoritePaths.filter { it.startsWith("ext|") }
        .mapNotNull { key -> loadExtFavoriteArtwork(extArtContext, key)?.let { key to it } }
        .toMap()
}
// 外部お気に入りの出典アプリアイコン（M253）: パッケージ名から端末のアプリアイコンを取得する
val extSourceIcons = remember(favoritePaths, extArtContext) {
    favoritePaths.filter { it.startsWith("ext|") }
        .mapNotNull { key ->
            val pkg = parseExtFavoriteKey(key)?.first?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val bmp = try {
                val d = extArtContext.packageManager.getApplicationIcon(pkg)
                val b = Bitmap.createBitmap(
                    d.intrinsicWidth.coerceAtLeast(1),
                    d.intrinsicHeight.coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )
                val canvas = Canvas(b)
                d.setBounds(0, 0, canvas.width, canvas.height)
                d.draw(canvas)
                b
            } catch (e: Exception) { null }
            bmp?.let { key to it }
        }
        .toMap()
}
val discApps = when {
    isEditingFolder -> allApps
    selectedNavId == "rank::title" -> rankingTracks
    selectedNavId == "rank::artist" -> {
        val ra = rankingArtist
        if (ra != null) {
            allApps.filter { it.artist == ra }
                .sortedByDescending { trackPlayStats[it.packageName]?.first ?: 0 }
        } else {
            rankingArtists.map { (artistName, _) ->
                val rep = allApps.firstOrNull { it.artist == artistName }
                AppInfo(label = artistName, packageName = "artist::$artistName", artist = artistName, albumArt = rep?.albumArt, iconBitmap = rep?.iconBitmap, icon = rep?.icon)
            }
        }
    }
    (selectedNavId?.startsWith("smart::") == true || selectedNavId?.startsWith("tag::") == true) -> smartFolderTracks(selectedNavId.orEmpty(), allApps, trackPlayStats, lyricsPresence, favoritePaths, favoriteOrder, yomiMap, estimatedYomiKeys, extArtworks, extSourceIcons)
    selectedNavId?.startsWith("cat::") == true -> folderCategoryChildren(selectedNavId.orEmpty(), allApps, foldersMap)
    else -> {
        // 手動フォルダの中身: 曲に混ざっている "folder::<id>" は子フォルダ項目として出す（入れ子、M274）
        val contents = folderPackages.mapNotNull { pkg ->
            if (pkg.startsWith("folder::")) {
                val cid = pkg.removePrefix("folder::")
                foldersMap[cid]?.let { pseudoApp("folder::$cid", it.first, "", null) }
            } else {
                allApps.firstOrNull { it.packageName == pkg }
            }
        }
        // フォルダの中でも右円から新規フォルダを作れるよう、末尾に常に「新規作成」を置く（M274）
        if (selectedNavId?.startsWith("folder::") == true) {
            contents + pseudoApp("NEW_FOLDER", "新規作成", "", null)
        } else {
            contents
        }
    }
}
    return AutoFolderContent(rankingTracks, rankingRanks, rankingArtists, discApps)
}
