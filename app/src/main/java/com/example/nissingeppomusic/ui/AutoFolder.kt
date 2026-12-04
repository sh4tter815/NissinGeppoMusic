package com.example.nissingeppomusic.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
    yomiMap: Map<String, String> = emptyMap()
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
    selectedNavId?.startsWith("smart::") == true -> smartFolderTracks(selectedNavId.orEmpty(), allApps, trackPlayStats, lyricsPresence, favoritePaths, yomiMap)
    selectedNavId?.startsWith("cat::") == true -> folderCategoryChildren(selectedNavId.orEmpty(), allApps, foldersMap)
    else -> folderPackages.mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
}
    return AutoFolderContent(rankingTracks, rankingRanks, rankingArtists, discApps)
}
