package com.example.nissingeppomusic.ui

import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.nissingeppomusic.ui.components.DiscCarouselState
import com.example.nissingeppomusic.ui.components.snapDiscTo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.ui.components.DiscEntry
import com.example.nissingeppomusic.ui.components.DiscGlyph
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.WhiteFolderIcon
import com.example.nissingeppomusic.ui.components.WhitePlusIcon
import com.example.nissingeppomusic.ui.components.folderPseudoIcon

/**
 * フォルダ画面の階層ナビゲーションと、動的フォルダ（ランキング／おすすめ）の計算（M169b/M170）。
 * 左円の項目リストは階層ごとに組み立て、右円の中身は選択中の項目から動的に計算する（メンバーは保存しない）。
 */

data class FolderNavEntry(val id: String, val label: String)

/** 階層ごとの左円項目。ルート以外では末尾に「戻る」が付く */
fun buildFolderNavEntries(path: List<String>, foldersMap: Map<String, Pair<String, List<String>>>, tracks: List<AppInfo> = emptyList()): List<FolderNavEntry> {
    // どこかのフォルダの中身に "folder::<id>" として入っているフォルダは子フォルダ（入れ子）で、
    // Myプレイリストのトップレベルには出さない（M274）
    val childIds = foldersMap.values.flatMap { it.second }
        .filter { it.startsWith("folder::") }
        .map { it.removePrefix("folder::") }
        .toSet()
    val last = path.lastOrNull()
    val base = when {
        path.isEmpty() -> listOf(
            FolderNavEntry("smart::favorites", com.example.nissingeppomusic.data.AppConfigData.folderLabel("smart::favorites", "お気に入り")),
            FolderNavEntry("cat::ranking", com.example.nissingeppomusic.data.AppConfigData.folderLabel("cat::ranking", "ランキング")),
            FolderNavEntry("cat::recommend", com.example.nissingeppomusic.data.AppConfigData.folderLabel("cat::recommend", "おすすめ")),
            FolderNavEntry("cat::tags", com.example.nissingeppomusic.data.AppConfigData.folderLabel("cat::tags", "タグ")),
            FolderNavEntry("cat::meaning", com.example.nissingeppomusic.data.AppConfigData.folderLabel("cat::meaning", "意味マップ")),
            FolderNavEntry("cat::color", com.example.nissingeppomusic.data.AppConfigData.folderLabel("cat::color", "ジャケット色")),
            FolderNavEntry("cat::quiz", com.example.nissingeppomusic.data.AppConfigData.folderLabel("cat::quiz", "イントロクイズ")),
            FolderNavEntry("cat::myplaylists", com.example.nissingeppomusic.data.AppConfigData.folderLabel("cat::myplaylists", "Myプレイリスト"))
        )
        path == listOf("ranking") -> listOf(
            FolderNavEntry("rank::title", "曲名"),
            FolderNavEntry("rank::artist", "アーティスト")
        )
        path == listOf("recommend") -> listOf(
            FolderNavEntry("smart::unplayed", "未再生"),
            FolderNavEntry("smart::frequent", "よく聴く"),
            FolderNavEntry("smart::stale", "最近聴いてない"),
            FolderNavEntry("smart::nolyrics", "歌詞なし"),
            FolderNavEntry("smart::noruby", "読み仮名なし")
        )
        path == listOf("quiz") -> listOf(FolderNavEntry("quiz::map", "イントロクイズ"))
        path == listOf("color") -> listOf(FolderNavEntry("color::map", "ジャケット色"))
        path == listOf("meaning") -> listOf(FolderNavEntry("meaning::map", "意味マップ"))
        path == listOf("tags") -> tagCounts(tracks).map { (tag, count) ->
            FolderNavEntry("tag::$tag", "$tag（$count）")
        }
        path == listOf("myplaylists") -> foldersMap.entries
            .filter { it.key !in childIds }
            .map { FolderNavEntry("folder::" + it.key, it.value.first) } +
            FolderNavEntry("NEW_FOLDER", "新規作成")
        last != null && last.startsWith("folder::") -> {
            val parentId = last.removePrefix("folder::")
            (foldersMap[parentId]?.second ?: emptyList())
                .filter { it.startsWith("folder::") }
                .mapNotNull { ref ->
                    val cid = ref.removePrefix("folder::")
                    foldersMap[cid]?.let { FolderNavEntry("folder::$cid", it.first) }
                } + FolderNavEntry("NEW_FOLDER", "新規作成")
        }
        else -> emptyList()
    }
    return if (path.isEmpty()) base else base + FolderNavEntry("__back", "戻る")
}

/**
 * 並び替えダイアログの保存用（M274）: フォルダ参照（"folder::"）は元の位置に残し、
 * 曲だけを新しい順序に入れ替える。参照を落とすと子フォルダが消えてしまうため
 */
fun mergeFolderReorder(original: List<String>, reorderedTracks: List<String>): List<String> {
    val queue = ArrayDeque(reorderedTracks)
    val out = original.map { entry ->
        if (entry.startsWith("folder::")) entry
        else if (queue.isNotEmpty()) queue.removeFirst()
        else entry
    }
    return out + queue
}

private fun normalizeSongKey(title: String, artist: String): String =
    title.trim().lowercase() + "|" + artist.trim().lowercase()

/**
 * 曲ごとの統合再生統計（キー=ファイルパス、値=Pair(再生回数, 最終再生ms)）。
 * 外部再生（"ext|パッケージ|タイトル|アーティスト"）はタイトル＋アーティストで名寄せして合算する。
 */
fun aggregatedTrackStats(
    tracks: List<AppInfo>,
    playCounts: Map<String, Int>,
    lastPlayed: Map<String, Long>
): Map<String, Pair<Int, Long>> {
    val extByKey = mutableMapOf<String, Pair<Int, Long>>()
    for ((k, c) in playCounts) {
        if (!k.startsWith("ext|")) continue
        val parts = k.split("|")
        if (parts.size < 4) continue
        val key = normalizeSongKey(parts[2], parts.drop(3).joinToString("|"))
        val prev = extByKey[key]
        extByKey[key] = Pair((prev?.first ?: 0) + c, maxOf(prev?.second ?: 0L, lastPlayed[k] ?: 0L))
    }
    val out = mutableMapOf<String, Pair<Int, Long>>()
    for (t in tracks) {
        val localCount = playCounts[t.filePath] ?: 0
        val localLast = lastPlayed[t.filePath] ?: 0L
        val ext = extByKey[normalizeSongKey(t.label, t.artist)]
        out[t.packageName] = if (ext == null) Pair(localCount, localLast)
            else Pair(localCount + ext.first, maxOf(localLast, ext.second))
    }
    return out
}

/** ランキング（曲名）: 統合再生回数の多い順にトップ5 */
fun rankingTopTracks(tracks: List<AppInfo>, stats: Map<String, Pair<Int, Long>>, limit: Int = 5): List<AppInfo> =
    tracks.filter { (stats[it.packageName]?.first ?: 0) > 0 }
        .sortedWith(
            compareByDescending<AppInfo> { stats[it.packageName]?.first ?: 0 }
                .thenByDescending { stats[it.packageName]?.second ?: 0L }
        )
        .take(limit)

/** ランキング（アーティスト）: 統合再生回数の合算が多い順にトップ5（アーティスト名と合算回数） */
fun rankingTopArtists(tracks: List<AppInfo>, stats: Map<String, Pair<Int, Long>>, limit: Int = 5): List<Pair<String, Int>> {
    val byArtist = mutableMapOf<String, Int>()
    for (t in tracks) {
        val c = stats[t.packageName]?.first ?: 0
        if (c > 0 && t.artist.isNotBlank()) byArtist[t.artist] = (byArtist[t.artist] ?: 0) + c
    }
    return byArtist.entries.sortedByDescending { it.value }.take(limit).map { it.key to it.value }
}

/** VocaDBタグと曲数（多い順、M601） */
fun tagCounts(tracks: List<AppInfo>): List<Pair<String, Int>> {
    val counts = mutableMapOf<String, Int>()
    for (t in tracks) for (tag in t.vocadbTags) counts[tag] = (counts[tag] ?: 0) + 1
    return counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key to it.value }
}

/** おすすめ配下の動的フォルダの中身を計算する */
fun smartFolderTracks(
    kind: String,
    tracks: List<AppInfo>,
    stats: Map<String, Pair<Int, Long>>,
    lyricsPresence: Map<String, Triple<Boolean, Boolean, Boolean>>,
    favorites: Set<String>,
    favoriteOrder: List<String> = emptyList(),
    yomiMap: Map<String, String> = emptyMap(),
    estimatedYomiKeys: Set<String> = emptySet(),
    extArtworks: Map<String, Bitmap> = emptyMap(),
    extSourceIcons: Map<String, Bitmap> = emptyMap()
): List<AppInfo> = when (kind) {
    "smart::unplayed" -> tracks.filter { (stats[it.packageName]?.first ?: 0) == 0 }
    "smart::frequent" -> tracks.filter { (stats[it.packageName]?.first ?: 0) > 0 }
        .sortedByDescending { stats[it.packageName]?.first ?: 0 }.take(50)
    // 最近聴いてない: 再生済みの中で最終再生が古い順（未再生は含めない）
    "smart::stale" -> tracks.filter { (stats[it.packageName]?.second ?: 0L) > 0L }
        .sortedBy { stats[it.packageName]?.second ?: 0L }.take(50)
    "smart::nolyrics" -> tracks.filter { lyricsPresence[it.packageName]?.first == false }
    // 読み仮名なし（M231で定義変更）: 読み仮名が未登録で、冒頭が漢字・記号など
    // 「そのままでは索引に振り分けられない」文字で始まる曲だけ。かな・英字始まりは登録なしでも振り分けられるので除く。
    // あわせて未登録のアーティスト・アルバムの項目も混ぜる（タップで読み仮名登録ダイアログが開く）
    // 推定で登録された分（M405）も、ユーザーの確認が済むまでは「読み仮名なし」に残す
    "smart::noruby" -> tracks.filter {
        needsYomiRegistration(it.label, if (estimatedYomiKeys.contains(it.packageName)) "" else it.customYomi)
    } + norubyNameEntries(tracks, yomiMap, estimatedYomiKeys)
    "smart::favorites" -> {
        val combined = tracks.filter { it.filePath in favorites } +
            favorites.filter { it.startsWith("ext|") }.sorted().mapNotNull { key ->
                val parsed = parseExtFavoriteKey(key) ?: return@mapNotNull null
                pseudoApp(key, parsed.second, parsed.third, null).copy(
                    albumArt = extArtworks[key],
                    iconBitmap = extArtworks[key]?.asImageBitmap(),
                    sourceAppIcon = extSourceIcons[key]
                )
            } +
            // アーティスト／アルバムのお気に入り（M290）: 先頭曲のアートワークで疑似項目化する
            favorites.filter { it.startsWith("artist::") }.sorted().mapNotNull { key ->
                val name = key.removePrefix("artist::")
                pseudoApp(key, name, "アーティスト", tracks.firstOrNull { it.artist == name || it.credits.any { c -> c.name == name } })
            } +
            favorites.filter { it.startsWith("album::") }.sorted().mapNotNull { key ->
                val name = key.removePrefix("album::")
                pseudoApp(key, name, "アルバム", tracks.firstOrNull { it.album == name })
            }
        // 新しい順（M479）: 登録順リストにあるものをその順で前に、無いもの（導入前から登録済み）は
        // ライブラリへの追加が新しい順で後ろに置く
        if (favoriteOrder.isEmpty()) {
            combined
        } else {
            val rank = favoriteOrder.withIndex().associate { (i, k) -> k to i }
            combined.sortedWith(
                compareBy<AppInfo> { rank[it.packageName] ?: Int.MAX_VALUE }
                    .thenByDescending { it.dateAdded }
            )
        }
    }
    else -> if (kind.startsWith("tag::")) {
        val tag = kind.removePrefix("tag::")
        tracks.filter { tag in it.vocadbTags }
    } else emptyList()
}

/** 読み仮名の登録が必要か（M231、M395で改訂）: 未登録で、冒頭（括弧・引用符を飛ばした先）が「かな・英字・数字」以外（漢字・括弧以外の記号など）の名前だけ対象 */
fun needsYomiRegistration(name: String, registeredYomi: String): Boolean {
    if (registeredYomi.isNotBlank()) return false
    val c = firstIndexChar(name) ?: return false
    return !(c in '\u3041'..'\u3096' || c in '\u30A1'..'\u30F6' || c == '\u30FC' ||
        c in 'a'..'z' || c in 'A'..'Z' || c in '\uFF41'..'\uFF5A' || c in '\uFF21'..'\uFF3A' ||
        c in '0'..'9' || c in '\uFF10'..'\uFF19')
}

/** 読み仮名なしフォルダに混ぜるアーティスト・アルバム項目（M231）: 未登録で登録が必要な名前だけを項目化する */
fun norubyNameEntries(tracks: List<AppInfo>, yomiMap: Map<String, String>, estimatedYomiKeys: Set<String> = emptySet()): List<AppInfo> {
    // 推定で登録された分（M405）も確認待ちとして残し、推定の読みは項目に載せてダイアログで見せる
    val artists = (tracks.map { it.artist } + tracks.flatMap { t -> t.credits.map { it.name } }).filter { it.isNotBlank() }.distinct()
        .filter { name ->
            val key = "artist::" + name
            needsYomiRegistration(name, if (estimatedYomiKeys.contains(key)) "" else yomiMap[key] ?: "")
        }
        .sorted()
        .map { name -> pseudoApp("artist::" + name, name, "アーティスト", tracks.firstOrNull { it.artist == name || it.credits.any { c -> c.name == name } }).copy(customYomi = yomiMap["artist::" + name] ?: "") }
    val albums = tracks.map { it.album }.filter { it.isNotBlank() }.distinct()
        .filter { name ->
            val key = "album::" + name
            needsYomiRegistration(name, if (estimatedYomiKeys.contains(key)) "" else yomiMap[key] ?: "")
        }
        .sorted()
        .map { name -> pseudoApp("album::" + name, name, "アルバム", tracks.firstOrNull { it.album == name }).copy(customYomi = yomiMap["album::" + name] ?: "") }
    return artists + albums
}

fun pseudoApp(packageName: String, label: String, artist: String, artFrom: AppInfo?): AppInfo =
    AppInfo(
        label = label,
        packageName = packageName,
        artist = artist,
        albumArt = artFrom?.albumArt,
        iconBitmap = artFrom?.iconBitmap,
        icon = artFrom?.icon
    )

/** ルート階層でカテゴリにフォーカス中、右円に出す子項目（疑似エントリ） */
fun folderCategoryChildren(
    catId: String,
    tracks: List<AppInfo>,
    manualFolders: Map<String, Pair<String, List<String>>>
): List<AppInfo> = when (catId) {
    "cat::ranking" -> listOf(
        pseudoApp("rank::title", "曲名", "", null),
        pseudoApp("rank::artist", "アーティスト", "", null)
    )
    "cat::recommend" -> listOf(
        "smart::unplayed" to "未再生",
        "smart::frequent" to "よく聴く",
        "smart::stale" to "最近聴いてない",
        "smart::nolyrics" to "歌詞なし",
        "smart::noruby" to "読み仮名なし"
    ).map { (id, label) -> pseudoApp(id, label, "", null) }
    "cat::tags" -> tagCounts(tracks).map { (tag, count) ->
        pseudoApp("tag::$tag", tag, "${count}曲", tracks.firstOrNull { tag in it.vocadbTags })
    }
    "cat::myplaylists" -> manualFolders.map { (id, pair) ->
        pseudoApp("folder::$id", pair.first, "", null)
    } + pseudoApp("NEW_FOLDER", "新規作成", "", null)
    else -> emptyList()
}

/** フォルダ項目の決定で階層をどう変えるか（M200/M201）: 対象外のIDでは現在位置のまま */
fun folderNavTransition(current: List<String>, id: String): List<String> = when (id) {
    "__back" -> current.dropLast(1)
    "cat::ranking" -> listOf("ranking")
    "cat::recommend" -> listOf("recommend")
    "cat::myplaylists" -> listOf("myplaylists")
    "cat::tags" -> listOf("tags")
    "cat::meaning" -> listOf("meaning")
    "cat::color" -> listOf("color")
    "cat::quiz" -> listOf("quiz")
    else -> current
}

/** フォルダ画面上部の説明文（M206、設定の説明エリアと同じ体裁で出す） */
fun folderEntryDescription(id: String?, foldersMap: Map<String, Pair<String, List<String>>>): String = when {
    id == null -> ""
    id == "cat::ranking" -> "再生回数の多い曲とアーティスト"
    id == "cat::recommend" -> "再生履歴から自動で集めたフォルダ"
    id == "cat::myplaylists" -> "手動で作ったプレイリスト"
    id == "cat::tags" -> "VocaDBのタグで分類"
    id == "cat::meaning" || id == "meaning::map" -> "歌詞によく出る言葉の地図"
    id == "cat::color" || id == "color::map" -> "ジャケットの色で曲を探す"
    id == "cat::quiz" || id == "quiz::map" -> "曲の頭だけ聴いて当てる"
    id.startsWith("tag::") -> "「${id.removePrefix("tag::")}」タグの曲"
    id == "rank::title" -> "再生回数順のトップ5"
    id == "rank::artist" -> "アーティスト別の再生回数トップ5"
    id == "smart::unplayed" -> "まだ再生していない曲"
    id == "smart::frequent" -> "再生回数の多い順"
    id == "smart::stale" -> "最後に聴いてから時間が経った順"
    id == "smart::nolyrics" -> "歌詞が見つからなかった曲"
    id == "smart::noruby" -> "読み仮名が未登録の曲・アーティスト・アルバム"
    id == "smart::favorites" -> "お気に入りに登録した曲・アーティスト・アルバム"
    id == "NEW_FOLDER" -> "新しいフォルダを作成"
    id == "__back" -> "前の階層に戻る"
    id.startsWith("folder::") -> {
        val contents = foldersMap[id.removePrefix("folder::")]?.second ?: emptyList()
        val trackCount = contents.count { !it.startsWith("folder::") }
        val folderCount = contents.size - trackCount
        if (folderCount > 0) "${trackCount}曲・フォルダ${folderCount}" else "${trackCount}曲"
    }
    else -> ""
}

/** 左円のフォルダ項目（DiscEntry）の組み立て（M386: MergeScreen から切り出し） */
fun buildFolderEntries(entries: List<FolderNavEntry>, accentColor: Color): List<DiscEntry> {
    return entries.map { e ->
        val pseudoIcon = folderPseudoIcon(e.id)
        when {
            e.id == "NEW_FOLDER" -> DiscEntry(id = e.id, label = e.label, icon = { WhitePlusIcon(size = 36.dp, color = Color.White) })
            e.id == "__back" -> DiscEntry(id = e.id, label = e.label, icon = { DiscGlyph("back", accentColor) })
            pseudoIcon != null -> DiscEntry(id = e.id, label = e.label, icon = { LucideIcon(icon = pseudoIcon, size = 36.dp, color = Color.White) })
            else -> DiscEntry(id = e.id, label = e.label, icon = { WhiteFolderIcon(size = 36.dp, color = Color.White) })
        }
    }
}

/**
 * フォルダ/並び替えまわりの効果（M387: MergeScreen から切り出し）。
 * 絞り込み解除時の円盤位置の復帰・リセット、絞り込みクリアの実行、
 * 階層移動時の選択リセット、保留中のフォーカス復帰、アルバム切替時の並び戻し。
 */
@Composable
fun FolderNavEffects(
    sortState: LibrarySortState,
    selectedAlbumFilter: String?,
    selectedArtistFilter: String?,
    albumFilterState: MutableState<String?>,
    artistFilterState: MutableState<String?>,
    trackDiscState: DiscCarouselState,
    scope: CoroutineScope,
    navPath: List<String>,
    navEntries: List<FolderNavEntry>,
    pendingFocusState: MutableState<String?>,
    selectedIndexState: MutableIntState,
    folderDiscState: DiscCarouselState,
    stepAngle: Float,
    rankingArtistState: MutableState<String?>
) {
    LaunchedEffect(sortState.mode, selectedAlbumFilter, selectedArtistFilter) {
        val clearedPkg = when {
            sortState.prevArtistFilter != null && selectedArtistFilter == null -> "artist::" + sortState.prevArtistFilter
            sortState.prevAlbumFilter != null && selectedAlbumFilter == null -> "album::" + sortState.prevAlbumFilter
            else -> null
        }
        sortState.prevArtistFilter = selectedArtistFilter
        sortState.prevAlbumFilter = selectedAlbumFilter
        if (clearedPkg != null) {
            sortState.pendingDiscRestore = clearedPkg
        } else {
            trackDiscState.rawRotation = 0f
            scope.launch { trackDiscState.rotationAnim.snapTo(0f) }
        }
    }
    // M365: 絞り込みを閉じる処理は重いので、先に読み込み表示を出してから実行する
    LaunchedEffect(sortState.filterClearCount) {
        if (sortState.filterClearCount == 0) return@LaunchedEffect
        val kind = sortState.filterClearKind ?: return@LaunchedEffect
        sortState.busyVisible = true
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        when (kind) {
            "artist" -> artistFilterState.value = null
            "album" -> albumFilterState.value = null
            "both" -> {
                artistFilterState.value = null
                albumFilterState.value = null
            }
        }
        sortState.filterClearKind = null
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        delay(60)
        sortState.busyVisible = false
    }
    // M242: アルバムを切り替えたら並びは既定のトラック順に戻す
    LaunchedEffect(selectedAlbumFilter) { sortState.albumByTitle = false }
    LaunchedEffect(navPath) {
        selectedIndexState.intValue = 0
        snapDiscTo(scope, folderDiscState, 0f)
        rankingArtistState.value = null
    }
    LaunchedEffect(navEntries, pendingFocusState.value) {
        val pid = pendingFocusState.value ?: return@LaunchedEffect
        val idx = navEntries.indexOfFirst { it.id == pid }
        if (idx >= 0) {
            selectedIndexState.intValue = idx
            snapDiscTo(scope, folderDiscState, (-idx * stepAngle).coerceIn(-((navEntries.size - 1) * stepAngle).coerceAtLeast(0f), 0f))
            pendingFocusState.value = null
        }
    }
}

/**
 * 読み仮名の連続登録の状態ホルダー（M403）。MergeScreen の最大ラムダの捕捉を増やさないため、
     * 対象リストのスナップショットと現在位置をここに集約する
     */
class YomiEditState {
    var queue by mutableStateOf<List<AppInfo>>(emptyList())
    var index by mutableStateOf(0)
    val active: Boolean get() = index < queue.size
    val current: AppInfo? get() = queue.getOrNull(index)
    /** 現在の対象を保存した後に残っている件数 */
    val remaining: Int get() = (queue.size - index - 1).coerceAtLeast(0)
    fun start(list: List<AppInfo>, first: AppInfo) {
        queue = list
        index = list.indexOfFirst { it.packageName == first.packageName }.coerceAtLeast(0)
    }
    /** 次へ進む。まだ続きがあれば true */
    fun advance(): Boolean {
        index++
        return index < queue.size
    }
    /**
     * 長押し経由の開始（M433）: 対象が読み仮名なし一覧に含まれていれば、その一覧をキューにして
     * 対象から始める（読み仮名なしフォルダでタップした時と同じ連続登録になる）。
     * 含まれていなければ対象だけの単発にする
     */
    fun startLongPress(tracks: List<AppInfo>, yomiMap: Map<String, String>, estimatedYomiKeys: Set<String>, target: AppInfo) {
        val backlog = smartFolderTracks(
            "smart::noruby", tracks,
            stats = emptyMap(),
            lyricsPresence = emptyMap(),
            favorites = emptySet(),
            yomiMap = yomiMap,
            estimatedYomiKeys = estimatedYomiKeys
        )
        if (backlog.any { it.packageName == target.packageName }) {
            start(backlog, target)
        } else {
            queue = listOf(target)
            index = 0
        }
    }
    fun clear() {
        queue = emptyList()
        index = 0
    }
}

/**
 * タグのチップ表示（M602）: 多いタグほど大きく、色付きチップを流し込む。
 * タップで左円のフォーカスをそのタグへ移し、右円に曲一覧が出る。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagChipsLayer(
    tracks: List<AppInfo>,
    selectedId: String?,
    onTagTap: (String) -> Unit
) {
    val counts = remember(tracks) { tagCounts(tracks) }
    val maxCount = counts.maxOfOrNull { it.second } ?: 1
    val palette = listOf(
        Color(0xFFFF8FA3), Color(0xFF8FB8FF), Color(0xFF6FD3E7), Color(0xFFFFD166),
        Color(0xFF8FE3B0), Color(0xFFFFB27A), Color(0xFFB8A7FF), Color(0xFF7AE0D3)
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 170.dp, end = 16.dp, top = 120.dp, bottom = 120.dp)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            counts.forEachIndexed { i, (tag, count) ->
                val frac = count.toFloat() / maxCount
                val color = palette[i % palette.size]
                val selected = selectedId == "tag::$tag"
                val shape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .background(color.copy(alpha = if (selected) 0.45f else 0.18f), shape)
                        .border(if (selected) 2.dp else 1.dp, color.copy(alpha = 0.85f), shape)
                        .clickable { onTagTap("tag::$tag") }
                        .padding(horizontal = (10 + frac * 8).dp, vertical = (5 + frac * 5).dp)
                ) {
                    Text(
                        text = "$tag $count",
                        color = Color.White,
                        fontSize = (12 + frac * 9).sp,
                        fontWeight = if (frac > 0.5f) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
