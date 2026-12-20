package com.example.nissingeppomusic.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.media.MediaScannerConnection
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import com.example.nissingeppomusic.ui.baseArtistName
import com.example.nissingeppomusic.ui.featArtistNames
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

typealias AppRepository = MusicRepository

/**
 * ライブラリ構築の進み具合（M436）: 構築側（MusicRepository）が書き、構築中オーバーレイが読む。
 * ログは直近4件だけを残す
 */
object LibraryBuildProgress {
    var done by mutableStateOf(0)
        private set
    var total by mutableStateOf(0)
        private set
    val logLines = mutableStateListOf<String>()

    fun start(totalCount: Int) {
        done = 0
        total = totalCount
        logLines.clear()
    }

    fun note(text: String) {
        pushLog(text)
    }

    fun step(name: String) {
        done++
        if (name.isNotBlank()) pushLog(name)
    }

    private fun pushLog(text: String) {
        logLines.add(text)
        while (logLines.size > 4) logLines.removeAt(0)
    }
}

class MusicRepository(private val context: Context) {
    val prefManager = AppPreferenceManager(context)

    // リレーショナルDB（M398: ライブラリの永続化先。旧JSONと併記する移行期間を経て本命になる）
    private val libraryDb by lazy { LibraryDatabase(context.applicationContext) }

    // 起動時のアート補完（ヒール）をリスト表示の裏で回すためのスコープ
    private val healScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // ライブラリから削除した曲のID（MediaStore側を消せなかった場合の復活防止。M423）
    private val removedIdsKey = "removed_track_ids_v1"
    private var healTargetRecords: List<TrackRecord>? = null
    private var healForceRetry: Boolean = false
    private var healVersionToApply: Int = -1

    companion object {
        private var cachedTracks: List<AppInfo>? = null
        private var cachedRecords: List<TrackRecord>? = null
        private val albumArtCache = LruCache<Long, Bitmap>(24)

        // 一覧表示用サムネイル（最大256px）のキャッシュ（M538）。
        // 一覧のAppInfo自体が全曲分のビットマップを保持するので、ここは参照を持つだけ。
        // 起動時の即時表示→差分更新の2回目の構築で再デコードしないためのもの
        private val thumbArtCache = LruCache<Long, Bitmap>(8192)

        // 選択中（再生中）の曲専用の原画キャッシュ（M429で共有化: 別インスタンスからの差し替え・
        // 削除でも evict が効くように、通常表示用の保存キャッシュとは別にメモリ保持する）
        private val hiResArtCache = LruCache<String, Bitmap>(6)

        /** 診断表示用: アイコン（アートワーク）キャッシュの件数 */
        fun iconCacheEntryCount(): Int = albumArtCache.size()

        fun invalidateCache() {
            cachedTracks = null
        }
    }

    // 曲メタデータの型は data/TrackRecord.kt（M398で独立ファイル化）

    suspend fun getInstalledApps(): List<AppInfo> = getMusicTracks()

    /**
     * 保存済みライブラリがあるか（M529）。構築中ダイアログを初回インストール時だけに
     * 限定するための軽い確認で、全レコードは読まない
     */
    fun hasSavedLibrary(): Boolean = try {
        libraryDb.getMetaValue("library_built_v1") == "1" || cacheFile().exists()
    } catch (_: Exception) {
        false
    }

    /**
     * 保存済みレコードだけを即座に返す（差分スキャンなし、キャッシュには触らない）。
     * 起動直後の即時表示用（M173）。保存が無ければ null。
     */
    fun loadSavedTracksFast(): List<AppInfo>? {
        val disk = loadRecordsFromDisk() ?: return null
        return buildAppInfoList(disk)
    }

    suspend fun getMusicTracks(forceRefresh: Boolean = false): List<AppInfo> = withContext(Dispatchers.IO) {
        if (!forceRefresh && cachedTracks != null) {
            return@withContext cachedTracks!!
        }

        var records = cachedRecords
        if (records == null) {
            val diskRecords = loadRecordsFromDisk()
            if (diskRecords != null) {
                // 保存済みライブラリを読み、差分だけ最新化する
                records = applyDiff(diskRecords) ?: diskRecords
                // アート未保存の曲の補完は、リストを返した後に裏で回す（起動表示を待たせない）。
                // ここでは対象の記録だけを覚えておく
                val healVersion = 1
                healTargetRecords = records
                healForceRetry = prefManager.getArtHealVersion() < healVersion
                healVersionToApply = if (healForceRetry) healVersion else -1
            } else {
                // 初回（保存データなし）はフルスキャン
                records = fullScan()
            }
            cachedRecords = records
        } else if (forceRefresh) {
            // 設定画面の「ライブラリを更新」など: 差分更新のみ行う
            val updated = applyDiff(records, forcePrescan = true)
            if (updated != null) {
                records = updated
                cachedRecords = updated
            }
            // 除外を解除した曲など、アートが未保存の曲があれば補完する（保存済みの曲は触らない）
            records.forEach {
                if (!isExcluded(it.filePath) && !artFile(it.artKey()).exists()) {
                    loadArtBitmap(it, allowSourceDecode = true)
                }
            }
        }

        val result = buildAppInfoList(records)
        cachedTracks = result
        // アート補完（ヒール）はリスト表示の裏で回す。対象は「アートファイルが無い曲」と、
        // ヒール版数が上がったときの「アートなしマーカー済みの曲」だけ（全曲デコードはしない）
        val healTargets = healTargetRecords
        healTargetRecords = null
        if (healTargets != null) {
            val forceRetry = healForceRetry
            val versionToApply = healVersionToApply
            healScope.launch {
                healTargets.forEach { rec ->
                    if (isExcluded(rec.filePath)) return@forEach
                    val missingArt = !artFile(rec.artKey()).exists()
                    val retryMarked = forceRetry && File(artDir(), "${rec.artKey()}.none").exists()
                    if (missingArt || retryMarked) {
                        loadArtBitmap(rec, allowSourceDecode = true, forceRetry = forceRetry)
                    }
                }
                if (versionToApply >= 0) prefManager.setArtHealVersion(versionToApply)
            }
        }
        result
    }

    /** 設定の「ライブラリを再スキャン」用: 保存済みレコードを使わず、最初からスキャンし直す */
    suspend fun rescanLibrary(): List<AppInfo> = withContext(Dispatchers.IO) {
        // 再スキャンは最初からやり直す操作なので、削除IDリストも解除する（M423）
        try { libraryDb.setMetaValue(removedIdsKey, "") } catch (_: Exception) {}
        val records = fullScan(forcePrescan = true)
        cachedRecords = records
        healTargetRecords = null
        val result = buildAppInfoList(records)
        cachedTracks = result
        result
    }

    /** ライブラリから削除した曲のID一覧（M423） */
    private fun loadRemovedTrackIds(): Set<Long> = try {
        libraryDb.getMetaValue(removedIdsKey)?.split(",")?.mapNotNull { it.trim().toLongOrNull() }?.toSet() ?: emptySet()
    } catch (_: Exception) {
        emptySet()
    }

    /**
     * 曲をライブラリから削除する（M423）: レコードとキャッシュ類を消し、MediaStore側の登録も消す。
     * 音声ファイル自体には触らない。MediaStore側を消せなかった場合はIDを除外リストに残し、
     * 次回以降の差分更新で復活しないようにする（設定の再スキャンで解除される）
     */
    suspend fun removeFromLibrary(app: AppInfo) = withContext(Dispatchers.IO) {
        val all = cachedRecords ?: loadRecordsFromDisk() ?: return@withContext
        val rec = all.firstOrNull { it.uriString == app.packageName }
            ?: all.firstOrNull { app.filePath.isNotBlank() && it.filePath == app.filePath }
            ?: return@withContext
        val remaining = all.filter { it.id != rec.id }
        cachedRecords = remaining
        saveRecordsToDisk(remaining)
        try { libraryDb.deletePlaylistTrack(rec.uriString) } catch (_: Exception) {}
        // キャッシュ類の掃除（アートワーク／サムネイル／歌詞）。音声ファイルは消さない
        try { artFile(rec.artKey()).delete() } catch (_: Exception) {}
        try { legacyArtFile(rec.artKey()).delete() } catch (_: Exception) {}
        try { File(artDir(), "${rec.artKey()}.none").delete() } catch (_: Exception) {}
        try { File(context.filesDir, "thumbnails/${rec.id}.jpg").delete() } catch (_: Exception) {}
        try { LyricsManager.deleteLyricsCacheFiles(context, rec.title, rec.artist, rec.album) } catch (_: Exception) {}
        // MediaStore側の登録も消す（ファイルが既に無い前提の後始末）
        var storeDeleted = false
        try {
            storeDeleted = context.contentResolver.delete(Uri.parse(rec.uriString), null, null) > 0
        } catch (_: Exception) {
            storeDeleted = false
        }
        if (!storeDeleted) {
            try {
                libraryDb.setMetaValue(removedIdsKey, (loadRemovedTrackIds() + rec.id).joinToString(","))
            } catch (_: Exception) {}
        }
        invalidateCache()
    }

    // M529: 一度スキャンを依頼したパスは30日間再依頼しない（登録されなかったファイルや
    // 消えたパスの後始末を毎起動繰り返して、起動時の待ち時間が長くなっていたため）。
    // 手動のライブラリ更新／再スキャン（force）では間引きを無効化する
    private val prescanSkipKey = "prescan_skip_v1"
    private val prescanSkipMs = 30L * 24 * 60 * 60 * 1000

    private fun loadPrescanSkip(nowMs: Long): MutableMap<String, Long> {
        val map = mutableMapOf<String, Long>()
        try {
            libraryDb.getMetaValue(prescanSkipKey)?.lineSequence()?.forEach { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEach
                val at = line.substring(0, tab).toLongOrNull() ?: return@forEach
                if (nowMs - at < prescanSkipMs) map[line.substring(tab + 1)] = at
            }
        } catch (_: Exception) {}
        return map
    }

    /**
     * MediaStore未登録の新規ファイルと、消えたファイルの後始末をメディアスキャナへ依頼する（M423）。
     * 新規は Music／Downloads と既知曲のフォルダを歩いて集め、消えた分は既知パスの存在確認で拾う。
     * 対象が無ければ即座に戻る。スキャン完了（または20秒のタイムアウト）まで待つ
     */
    private suspend fun prescanMediaStore(known: List<TrackRecord>, force: Boolean = false) {
        LibraryBuildProgress.note("端末の曲を探しています…")
        val nowMs = System.currentTimeMillis()
        val skipMap = if (force) mutableMapOf() else loadPrescanSkip(nowMs)
        val knownPaths = known.map { it.filePath }.filter { it.isNotBlank() }
        val targets = LinkedHashSet<String>()
        for (p in knownPaths) {
            try {
                if (!File(p).exists() && p !in skipMap) targets.add(p)
            } catch (_: Exception) {}
        }
        val roots = LinkedHashSet<File>()
        try { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)?.let { roots.add(it) } } catch (_: Exception) {}
        try { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)?.let { roots.add(it) } } catch (_: Exception) {}
        for (p in knownPaths) {
            try { File(p).parentFile?.let { roots.add(it) } } catch (_: Exception) {}
        }
        val audioExt = setOf("mp3", "flac", "m4a", "aac", "wav", "ogg", "oga", "opus", "aif", "aiff", "wma", "dsf", "dff")
        val knownSet = knownPaths.toSet()
        var examined = 0
        for (root in roots) {
            try {
                if (!root.isDirectory) continue
                for (f in root.walkTopDown().maxDepth(6)) {
                    if (examined > 6000 || targets.size > 2000) break
                    if (!f.isFile) continue
                    examined++
                    if (f.extension.lowercase() in audioExt && f.absolutePath !in knownSet && f.absolutePath !in skipMap) targets.add(f.absolutePath)
                }
            } catch (_: Exception) {}
        }
        if (targets.isEmpty()) return
        // 依頼したパスを記録し、次回以降30日間は再依頼しない（M529）。
        // 登録に成功した分は既知パスになるので、記録が残っていても実害はない
        try {
            targets.forEach { if ('\n' !in it) skipMap[it] = nowMs }
            val kept = skipMap.entries.sortedByDescending { it.value }.take(3000)
            libraryDb.setMetaValue(prescanSkipKey, kept.joinToString("\n") { "${it.value}\t${it.key}" })
        } catch (_: Exception) {}
        try {
            withTimeoutOrNull(20000) {
                suspendCancellableCoroutine<Unit> { cont ->
                    val list = targets.toList()
                    val remaining = AtomicInteger(list.size)
                    MediaScannerConnection.scanFile(context, list.toTypedArray(), null) { _, _ ->
                        if (remaining.decrementAndGet() <= 0 && cont.isActive) cont.resume(Unit)
                    }
                }
            }
        } catch (_: Exception) {}
    }

    // ---------------- スキャン / 差分更新 ----------------

    private suspend fun fullScan(forcePrescan: Boolean = false): List<TrackRecord> {
        prescanMediaStore(loadRecordsFromDisk() ?: emptyList(), force = forcePrescan)
        val records = queryTrackRecords(null, null)
        // 初回だけアートを全曲分デコードしてアプリ内に保存する（除外フォルダ配下は除く）
        LibraryBuildProgress.start(records.size)
        records.forEach {
            if (!isExcluded(it.filePath)) loadArtBitmap(it, allowSourceDecode = true, forceRetry = true)
            LibraryBuildProgress.step(it.title.ifBlank { it.filePath.substringAfterLast('/') })
        }
        saveRecordsToDisk(records)
        return records
    }

    /** 指定フォルダ配下の曲かどうか（除外フォルダ判定） */
    private fun isExcluded(filePath: String): Boolean {
        if (filePath.isEmpty()) return false
        val normalized = filePath.replace('\\', '/')
        return prefManager.getExcludedFolders().any { folder ->
            val prefix = folder.trimEnd('/')
            prefix.isNotEmpty() && (normalized == prefix || normalized.startsWith("$prefix/"))
        }
    }

    /**
     * MediaStoreの (ID, DATE_MODIFIED) だけを軽く問い合わせて差分を検出し、
     * 追加・変更された曲だけを取り直す。変化がなければ null を返す。
     */
    private suspend fun applyDiff(old: List<TrackRecord>, forcePrescan: Boolean = false): List<TrackRecord>? {
        prescanMediaStore(old, force = forcePrescan)
        val removedTrackIds = loadRemovedTrackIds()
        val current = (queryIdAndDateModified() ?: return null).filterKeys { it !in removedTrackIds }
        val oldById = old.associateBy { it.id }

        val removedIds = oldById.keys - current.keys
        val changedIds = current.entries
            .filter { (id, dateModified) -> oldById[id]?.dateModified != dateModified }
            .map { it.key }

        if (removedIds.isEmpty() && changedIds.isEmpty()) return null

        val fetched = if (changedIds.isEmpty()) {
            emptyList()
        } else {
            changedIds.chunked(400).flatMap { chunk ->
                val placeholders = chunk.joinToString(",") { "?" }
                val args = chunk.map { it.toString() }.toTypedArray()
                queryTrackRecords("${MediaStore.Audio.Media._ID} IN ($placeholders)", args)
            }
        }
        // 追加・変更された曲のアートだけデコードして保存する（除外フォルダ配下は除く）
        if (fetched.isNotEmpty()) LibraryBuildProgress.start(fetched.size)
        fetched.forEach {
            if (!isExcluded(it.filePath)) loadArtBitmap(it, allowSourceDecode = true, forceRetry = true)
            LibraryBuildProgress.step(it.title.ifBlank { it.filePath.substringAfterLast('/') })
        }

        val changedSet = changedIds.toSet()
        val merged = old.filter { it.id !in removedIds && it.id !in changedSet } + fetched

        // 使われなくなったアートファイルを掃除する（高画質版の _hq サフィックスは同一キー扱い）
        val validKeys = merged.map { it.artKey() }.toSet()
        try {
            artDir().listFiles()?.forEach { file ->
                if (file.nameWithoutExtension.removeSuffix("_hq") !in validKeys) file.delete()
            }
        } catch (_: Exception) {}

        saveRecordsToDisk(merged)
        return merged
    }

    private fun queryIdAndDateModified(): Map<Long, Long>? {
        val collection = audioCollection()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DATE_MODIFIED
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        return try {
            val map = mutableMapOf<Long, Long>()
            context.contentResolver.query(collection, projection, selection, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    map[cursor.getLong(idCol)] = cursor.getLong(dateCol)
                }
            }
            map
        } catch (_: Exception) {
            null
        }
    }

    private fun queryTrackRecords(extraSelection: String?, selectionArgs: Array<String>?): List<TrackRecord> {
        val collection = audioCollection()
        // COMPOSER 列は API 30 以降のみ（古い端末では列ごと無いので投影に入れない）
        val hasComposer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA,
        MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.DATE_ADDED
        ) + if (hasComposer) arrayOf(MediaStore.Audio.Media.COMPOSER) else emptyArray()
        val selection = if (extraSelection == null) {
            "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        } else {
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ($extraSelection)"
        }

        val records = mutableListOf<TrackRecord>()
        try {
            context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val composerCol = if (hasComposer) cursor.getColumnIndex(MediaStore.Audio.Media.COMPOSER) else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = (cursor.getString(titleCol) ?: "Unknown Title").trim()
                    if (title.isBlank()) continue
                    records.add(
                        TrackRecord(
                            id = id,
                            title = title,
                            artist = cursor.getString(artistCol) ?: "Unknown Artist",
                            album = cursor.getString(albumCol) ?: "Unknown Album",
                            albumId = cursor.getLong(albumIdCol),
                            filePath = cursor.getString(dataCol) ?: "",
                            uriString = ContentUris.withAppendedId(collection, id).toString(),
                            dateModified = cursor.getLong(dateCol),
                            track = cursor.getInt(trackCol),
                            dateAdded = cursor.getLong(addedCol),
                            composer = if (composerCol >= 0) cursor.getString(composerCol) ?: "" else ""
                        )
                    )
                }
            }
        } catch (_: Exception) {}
        val removedTrackIds = loadRemovedTrackIds()
        return if (removedTrackIds.isEmpty()) records else records.filter { it.id !in removedTrackIds }
    }

    private fun audioCollection(): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
    }

    // ---------------- AppInfo 構築 ----------------

    private fun buildAppInfoList(records: List<TrackRecord>): List<AppInfo> {
        val favoritesSet = prefManager.getFavoritePackages()
        val hiddenSet = prefManager.getHiddenPackages()
        val nigateSet = prefManager.getNigatePackages()
        val yomiMap = prefManager.getYomiMap()
        val aliasesMap = prefManager.getAliasesMap()
        val sortMode = prefManager.getLibrarySortMode()
        val creditsMap = try { libraryDb.loadAllCredits() } catch (e: Exception) { emptyMap() }

        // 除外フォルダ配下の曲はライブラリに表示しない
        val visibleRecords = records.filter { !isExcluded(it.filePath) }

        // M538: アートのサムネイルデコードが起動時の支配的なコストなので並列化する
        val tracks = runBlocking(Dispatchers.Default) {
            visibleRecords.chunked(64).map { chunk ->
                async(Dispatchers.IO) { chunk.map { rec ->
            val isHidden = hiddenSet.contains(rec.uriString)
            val isNigate = nigateSet.contains(rec.uriString)
            val isFavorite = favoritesSet.contains(rec.uriString)
            val customYomi = yomiMap[rec.uriString] ?: ""
            val searchAliases = aliasesMap[rec.uriString] ?: emptyList()
            val targetForInitials = when (sortMode) {
                "artist" -> rec.artist
                "album" -> rec.album
                else -> if (customYomi.isNotBlank()) customYomi else rec.title
            }

            // 起動時はアプリ内保存済みアートだけを使う（MediaStoreから再デコードしない）
            val albumArtBitmap = loadArtBitmap(rec, allowSourceDecode = false)
            val (japaneseInitial, englishInitial) = extractInitials(targetForInitials)

            AppInfo(
                label = rec.title,
                packageName = rec.uriString,
                icon = null,
                iconBitmap = albumArtBitmap?.asImageBitmap(),
                albumArt = albumArtBitmap,
                artist = rec.artist,
                album = rec.album,
                titleEn = rec.titleEn,
                vocadbTags = rec.vocadbTags.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                filePath = rec.filePath,
                trackNumber = rec.track,
                dateAdded = rec.dateAdded * 1000L,
                initialJapanese = japaneseInitial,
                initialEnglish = englishInitial,
                customYomi = customYomi,
                searchAliases = searchAliases,
                isFavorite = isFavorite,
                isHidden = isHidden,
                isNigate = isNigate,
                credits = run {
                    val dbCredits = creditsMap[rec.id] ?: emptyList()
                    val featNames = featArtistNames(rec.artist)
                    if (featNames.isEmpty()) {
                        dbCredits
                    } else {
                        // feat. の自動登録（M462）: VocaDB でヒットした曲は歌唱、それ以外はその他。
                        // 既に登録済みの名前（基底名が同じ場合も）は自動分を出さない
                        val role = if (rec.vocadbState == 1) TrackCreditRoles.VOCAL else TrackCreditRoles.OTHER
                        val existingBase = dbCredits.map { baseArtistName(it.name) }.toSet()
                        dbCredits + featNames.filter { baseArtistName(it) !in existingBase }.map { TrackCredit(role, it) }
                    }
                }
            )
                } }
            }.awaitAll().flatten()
        }

        // M538: ソートキーは比較のたびに作り直さず、先に全曲分を計算しておく
        fun sortKeyOf(song: AppInfo): String = when (sortMode) {
            "artist" -> song.artist
            "album" -> song.album
            else -> if (song.customYomi.isNotBlank()) song.customYomi else song.label
        }
        return tracks
            .map { song ->
                Triple(
                    // 並び順も頭文字と同じく冒頭の括弧・引用符を飛ばして決める（M411。飛ばさないと『』始まりの曲が頭文字の行と違う位置に並ぶ）
                    toHiragana(stripIndexPrefix(sortKeyOf(song)).lowercase()),
                    toHiragana(stripIndexPrefix(if (song.customYomi.isNotBlank()) song.customYomi else song.label).lowercase()),
                    song
                )
            }
            .sortedWith(compareBy({ it.first }, { it.second }))
            .map { it.third }
    }

    /** 関係者クレジットを保存する（M454） */
    fun setTrackCredits(app: AppInfo, credits: List<TrackCredit>) {
        val id = try { libraryDb.findTrackIdByUri(app.packageName) } catch (e: Exception) { null } ?: return
        try { libraryDb.replaceCredits(id, credits) } catch (e: Exception) { }
    }

    // ---------------- 永続化（メタデータ） ----------------

    private fun cacheFile(): File = File(context.filesDir, "music_library_cache.json")

    private fun saveRecordsToDisk(records: List<TrackRecord>) {
        try {
            val arr = JSONArray()
            records.forEach { r ->
                arr.put(JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("artist", r.artist)
                    put("album", r.album)
                    put("albumId", r.albumId)
                    put("path", r.filePath)
                    put("uri", r.uriString)
                    put("dateModified", r.dateModified)
                    put("track", r.track)
                    put("dateAdded", r.dateAdded)
                })
            }
            val root = JSONObject().apply {
                put("version", 2)
                put("tracks", arr)
            }
            cacheFile().writeText(root.toString())
        } catch (_: Exception) {}
        try { libraryDb.setMetaValue("library_built_v1", "1") } catch (_: Exception) {}
        // リレーショナルDBへも保存する（M398: 移行期の併記。読み込みはDB優先）
        try {
            libraryDb.saveTracks(records, prefManager.getYomiMap())
        } catch (_: Exception) {}
        registerTagComposerCredits(records)
    }

    /** ファイルタグに作曲者が入っている曲は、関係者の「作曲」へ自動登録する（M473）。
     *  1曲につき初回だけ（実施済みを meta に記録）。手動で消した分が
     *  ライブラリ更新のたびに復活しないようにするため */
    private fun registerTagComposerCredits(records: List<TrackRecord>) {
        try {
            val done = (libraryDb.getMetaValue("tag_composer_done_v1") ?: "")
                .split(",").mapNotNull { it.trim().toLongOrNull() }.toMutableSet()
            var changed = false
            for (rec in records) {
                if (rec.composer.isBlank() || rec.id in done) continue
                val names = rec.composer.split('/', '／', ';', '；')
                    .map { baseArtistName(it) }
                    .filter { it.isNotBlank() }
                    .distinct()
                if (names.isNotEmpty()) {
                    libraryDb.addCreditsIgnore(rec.id, names.map { TrackCredit(TrackCreditRoles.COMPOSE, it) })
                }
                done.add(rec.id)
                changed = true
            }
            if (changed) libraryDb.setMetaValue("tag_composer_done_v1", done.joinToString(","))
        } catch (_: Exception) {}
    }

    private fun loadRecordsFromDisk(): List<TrackRecord>? {
        // まずリレーショナルDBから読む（M398）
        try {
            val fromDb = libraryDb.loadTracks()
            if (fromDb != null) {
                // ユーザーデータのDB移行（初回だけ。M401）
                try {
                    prefManager.importUserDataToDb()
                } catch (_: Exception) {}
                // プレイリストのDB移行（初回だけ。M402）
                try {
                    prefManager.importPlaylistsToDb()
                } catch (_: Exception) {}
                return fromDb
            }
        } catch (_: Exception) {}
        // DBがまだ無い場合は旧JSONから読み、DBへ移行する
        val fromJson = loadRecordsFromJson()
        if (fromJson != null) {
            try {
                libraryDb.saveTracks(fromJson, prefManager.getYomiMap())
            } catch (_: Exception) {}
            try {
                prefManager.importUserDataToDb()
            } catch (_: Exception) {}
            try {
                prefManager.importPlaylistsToDb()
            } catch (_: Exception) {}
        }
        return fromJson
    }

    /** 旧形式（music_library_cache.json）からの読み込み。移行と安全網用に残す */
    private fun loadRecordsFromJson(): List<TrackRecord>? {
        return try {
            val file = cacheFile()
            if (!file.exists()) return null
            val root = JSONObject(file.readText())
            if (root.optInt("version") != 2) return null
            val arr = root.getJSONArray("tracks")
            val list = mutableListOf<TrackRecord>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    TrackRecord(
                        id = o.getLong("id"),
                        title = o.optString("title"),
                        artist = o.optString("artist"),
                        album = o.optString("album"),
                        albumId = o.optLong("albumId"),
                        filePath = o.optString("path"),
                        uriString = o.optString("uri"),
                        dateModified = o.optLong("dateModified"),
                        track = o.optInt("track"),
                        dateAdded = o.optLong("dateAdded")
                    )
                )
            }
            list
        } catch (_: Exception) {
            null
        }
    }

    // ---------------- アルバムアート（アプリ内保存） ----------------

    private fun artDir(): File = File(context.filesDir, "album_art").apply { mkdirs() }

    // 高画質キャッシュ用ファイル名（旧画質キャッシュ "$artKey.jpg" と区別する）
    private fun artFile(artKey: String): File = File(artDir(), "${artKey}_hq.jpg")

    // 手動で差し替えたジャケット用ファイル名（M429。自動取得より優先する）
    private fun customArtFile(artKey: String): File = File(artDir(), "${artKey}_custom.jpg")

    private fun legacyArtFile(artKey: String): File = File(artDir(), "$artKey.jpg")

    /**
     * アート取得の順序: メモリ → アプリ内保存ファイル → （許可時のみ）MediaStore等からデコードして保存。
     * allowSourceDecode=false のときは保存済みファイルのみを使い、起動を高速に保つ。
     * デコードに失敗した曲には「アートなし」マーカー (.none) を置き、毎回の再試行を防ぐ。
     * forceRetry=true のときはマーカーを無視して再デコードする（スキャン・差分更新で取り直した曲用）。
     */
    /** 一覧表示用に最大256pxまで落としてデコードする（M538）。
     *  保存済みアートは最大900pxあり、全曲分を原寸で読むのが起動時の支配的なコストだった。
     *  大きく出す場所（ホームの大円盤・ビューア）は原画を別途読み込むので、ここは小さいままでよい */
    private fun decodeArtThumb(file: File): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) sample *= 2
        BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    } catch (_: Exception) {
        null
    }

    private fun loadArtBitmap(rec: TrackRecord, allowSourceDecode: Boolean, forceRetry: Boolean = false): Bitmap? {
        val memKey = rec.memKey()
        if (!allowSourceDecode) {
            // 一覧構築用（M538）: サムネイルだけを読み、原寸キャッシュとは分ける
            // （ビューア等が原寸を要求したときにサムネイルを返さないため）
            thumbArtCache.get(memKey)?.let { return it }
            val thumbFile = when {
                customArtFile(rec.artKey()).exists() -> customArtFile(rec.artKey())
                artFile(rec.artKey()).exists() -> artFile(rec.artKey())
                File(artDir(), "${rec.artKey()}.none").exists() && !forceRetry -> return null
                legacyArtFile(rec.artKey()).exists() -> legacyArtFile(rec.artKey())
                else -> return null
            }
            val thumb = decodeArtThumb(thumbFile) ?: return null
            thumbArtCache.put(memKey, thumb)
            return thumb
        }
        albumArtCache.get(memKey)?.let { return it }

        // 手動で差し替えたジャケット（M429）があれば最優先で使う
        val customFile = customArtFile(rec.artKey())
        if (customFile.exists()) {
            val fromCustom = try { BitmapFactory.decodeFile(customFile.absolutePath) } catch (_: Exception) { null }
            if (fromCustom != null) {
                albumArtCache.put(memKey, fromCustom)
                return fromCustom
            }
        }

        val file = artFile(rec.artKey())
        if (file.exists()) {
            val fromDisk = try { BitmapFactory.decodeFile(file.absolutePath) } catch (_: Exception) { null }
            if (fromDisk != null) {
                albumArtCache.put(memKey, fromDisk)
                return fromDisk
            }
        }

        val noArtMarker = File(artDir(), "${rec.artKey()}.none")
        if (noArtMarker.exists() && !forceRetry) return null
        if (!allowSourceDecode) {
            // 起動高速化パス: 高画質版がまだ無ければ、旧画質キャッシュを当面の表示に使う
            val legacy = legacyArtFile(rec.artKey())
            if (legacy.exists()) {
                val fromLegacy = try { BitmapFactory.decodeFile(legacy.absolutePath) } catch (_: Exception) { null }
                if (fromLegacy != null) {
                    albumArtCache.put(memKey, fromLegacy)
                    return fromLegacy
                }
            }
            return null
        }

        val decoded = decodeArtFromSource(rec.albumId, rec.filePath)
        if (decoded == null) {
            // ソースから取り直せない場合は旧画質キャッシュで妥協する（マーカーは置かない）
            val legacy = legacyArtFile(rec.artKey())
            if (legacy.exists()) {
                val fromLegacy = try { BitmapFactory.decodeFile(legacy.absolutePath) } catch (_: Exception) { null }
                if (fromLegacy != null) {
                    albumArtCache.put(memKey, fromLegacy)
                    return fromLegacy
                }
            }
            try { noArtMarker.createNewFile() } catch (_: Exception) {}
            return null
        }
        // 高画質化: 最大900px・アスペクト比維持・JPEG品質95で保存する
        val maxDim = maxOf(decoded.width, decoded.height)
        val scaled = if (maxDim > 900) {
            val ratio = 900f / maxDim
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else decoded

        try {
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            if (noArtMarker.exists()) noArtMarker.delete()
            // 高画質版が保存できたら旧画質ファイルは不要なので消す
            val legacy = legacyArtFile(rec.artKey())
            if (legacy.exists()) legacy.delete()
        } catch (_: Exception) {}

        albumArtCache.put(memKey, scaled)
        return scaled
    }

    /** 手動で差し替えたジャケット（M429）があるか */
    fun hasCustomArtwork(filePath: String, uriString: String): Boolean {
        val rec = cachedRecords?.firstOrNull { it.filePath == filePath || it.uriString == uriString } ?: return false
        return customArtFile(rec.artKey()).exists()
    }

    /** 端末の画像をこの曲のジャケットとして保存する（M429）。自動取得より優先される */
    fun saveCustomArtwork(filePath: String, uriString: String, imageUri: Uri): Boolean {
        val rec = cachedRecords?.firstOrNull { it.filePath == filePath || it.uriString == uriString } ?: return false
        if (isExcluded(rec.filePath)) return false
        val raw = try {
            context.contentResolver.openInputStream(imageUri)?.use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        } ?: return false
        val decoded = if (raw.config == Bitmap.Config.HARDWARE) raw.copy(Bitmap.Config.ARGB_8888, false) ?: raw else raw
        val maxDim = maxOf(decoded.width, decoded.height)
        val scaled = if (maxDim > 1000) {
            val ratio = 1000f / maxDim
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else decoded
        return try {
            FileOutputStream(customArtFile(rec.artKey())).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            albumArtCache.remove(rec.memKey()); thumbArtCache.remove(rec.memKey())
            hiResArtCache.remove(rec.artKey())
            true
        } catch (_: Exception) {
            false
        }
    }

    /** 候補ピッカー等から受け取った画像をこの曲のジャケットとして保存する（M510）。自動取得より優先される */
    fun saveCustomArtworkBitmap(filePath: String, uriString: String, source: Bitmap): Boolean {
        val rec = cachedRecords?.firstOrNull { it.filePath == filePath || it.uriString == uriString } ?: return false
        if (isExcluded(rec.filePath)) return false
        val decoded = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) ?: source else source
        val maxDim = maxOf(decoded.width, decoded.height)
        val scaled = if (maxDim > 1000) {
            val ratio = 1000f / maxDim
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else decoded
        return try {
            FileOutputStream(customArtFile(rec.artKey())).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            albumArtCache.remove(rec.memKey()); thumbArtCache.remove(rec.memKey())
            hiResArtCache.remove(rec.artKey())
            true
        } catch (_: Exception) {
            false
        }
    }

    /** 手動ジャケットを外して自動取得に戻す（M429） */
    fun deleteCustomArtwork(filePath: String, uriString: String) {
        val rec = cachedRecords?.firstOrNull { it.filePath == filePath || it.uriString == uriString } ?: return
        try { customArtFile(rec.artKey()).delete() } catch (_: Exception) { }
        albumArtCache.remove(rec.memKey()); thumbArtCache.remove(rec.memKey())
        hiResArtCache.remove(rec.artKey())
    }

    /**
     * キュー表示用: 1曲分のアートをその場で読み込む。
     * 一覧の構築では高速化のため保存済みキャッシュしか使わないので、キューの他曲で
     * アートが欠けている場合にこちらで補完する（未保存ならソースからデコードして保存）。
     * 過去に「アートなし」と判定された曲も取り直す（forceRetry）。
     */
    fun loadArtworkForTrack(filePath: String, uriString: String): Bitmap? {
        val rec = cachedRecords?.firstOrNull { it.filePath == filePath || it.uriString == uriString } ?: return null
        if (isExcluded(rec.filePath)) return null
        return loadArtBitmap(rec, allowSourceDecode = true, forceRetry = true)
    }

    /**
     * 選択中の曲用: 原画を最大1000pxで読み込む（ホームの大円盤表示専用）。
     * ファイルパス／URIから該当レコードを探し、ソースから直接デコードする。
     */
    fun loadOriginalArtwork(filePath: String, uriString: String): Bitmap? {
        val rec = cachedRecords?.firstOrNull { it.filePath == filePath || it.uriString == uriString } ?: return null
        val key = rec.artKey()
        hiResArtCache.get(key)?.let { return it }
        // 手動で差し替えたジャケット（M429）があれば、原画の代わりにそちらを使う
        val customFile = customArtFile(key)
        if (customFile.exists()) {
            val fromCustom = try { BitmapFactory.decodeFile(customFile.absolutePath) } catch (_: Exception) { null }
            if (fromCustom != null) {
                hiResArtCache.put(key, fromCustom)
                return fromCustom
            }
        }
        // M539: 曲自身の絵を最優先する。アルバム名が「ダウンロード」等のまとめ名だと、
        // アルバム共通アート（同じアルバム名の別曲の絵）が充てられてしまうため、
        // アルバムアートへのフォールバックは最後にする。保存済みの曲別アート
        // （ライブラリで表示されている絵）もアルバム共通より優先する
        val raw = decodeEmbeddedArt(rec.filePath)
            ?: artFile(key).takeIf { it.exists() }?.let { try { BitmapFactory.decodeFile(it.absolutePath) } catch (_: Exception) { null } }
            ?: legacyArtFile(key).takeIf { it.exists() }?.let { try { BitmapFactory.decodeFile(it.absolutePath) } catch (_: Exception) { null } }
            ?: decodeAlbumArt(rec.albumId)
            ?: return null
        // getPixel等の画素アクセスに備え、HARDWAREビットマップはソフトウェアへ変換する
        val decoded = if (raw.config == Bitmap.Config.HARDWARE) {
            raw.copy(Bitmap.Config.ARGB_8888, false) ?: raw
        } else raw
        val maxDim = maxOf(decoded.width, decoded.height)
        val scaled = if (maxDim > 1000) {
            val ratio = 1000f / maxDim
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else decoded
        hiResArtCache.put(key, scaled)
        return scaled
    }

    private fun decodeArtFromSource(albumId: Long, filePath: String): Bitmap? {
        // まず曲ファイル自体に埋め込まれた絵を読む（アルバム単位の絵だと、同じアルバムタグの
        // ダウンロード音源が全部同じ絵になってしまうため）。無い場合だけアルバムアートへ寄せる
        return decodeEmbeddedArt(filePath) ?: decodeAlbumArt(albumId)
    }

    /** 曲ファイル自体に埋め込まれた絵だけを読む（M539）。
     *  MediaMetadataRetriever が読めない形式（opus等で埋め込みサムネイルが取れない）では
     *  jaudiotagger でタグ内の絵を読む */
    private fun decodeEmbeddedArt(filePath: String): Bitmap? {
        try {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(filePath)
                val artBytes = retriever.embeddedPicture
                if (artBytes != null) {
                    BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size)?.let { return it }
                }
            } finally {
                retriever.release()
            }
        } catch (_: Exception) {
        }
        return try {
            val bytes = org.jaudiotagger.audio.AudioFileIO.read(File(filePath)).tag?.firstArtwork?.binaryData
            if (bytes != null && bytes.isNotEmpty()) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** アルバム共通アート（MediaStoreのアルバム単位の絵）。曲自身の絵が無い場合の最後の手段 */
    private fun decodeAlbumArt(albumId: Long): Bitmap? {
        val albumArtUri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // ALLOCATOR_SOFTWARE必須: 既定のHARDWAREビットマップはgetPixel()できず、
                // 配色抽出（extractArtworkColors）でクラッシュする
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, albumArtUri)) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, albumArtUri)
            }
        } catch (_: Exception) {
            null
        }
    }

    // ---------------- お気に入り・非表示・読み仮名など ----------------

    fun setFavorite(songUri: String, isFavorite: Boolean) {
        prefManager.setFavoritePackage(songUri, isFavorite)
        invalidateCache()
    }

    fun setHidden(songUri: String, isHidden: Boolean) {
        prefManager.setHiddenPackage(songUri, isHidden)
        invalidateCache()
    }

    fun setNigate(songUri: String, isNigate: Boolean) {
        prefManager.setNigatePackage(songUri, isNigate)
        invalidateCache()
    }

    fun setYomi(songUri: String, yomi: String) {
        prefManager.setYomi(songUri, yomi)
        invalidateCache()
    }

    fun addSearchAlias(songUri: String, alias: String) {
        prefManager.addAlias(songUri, alias)
        invalidateCache()
    }

    fun removeSearchAlias(songUri: String, alias: String) {
        prefManager.removeAlias(songUri, alias)
        invalidateCache()
    }

private val INITIAL_SKIP_PREFIX = setOf('「','」','『','』','【','】','〈','〉','《','》','(',')','（','）','[',']','［','］','{','}','｛','｝','"','\'','“','”','‘','’','«','»','‹','›')

    /** 冒頭の空白と括弧・引用符を飛ばす（extractInitials と同じ規則で並び順も決める。M411） */
    private fun stripIndexPrefix(text: String): String =
        text.dropWhile { it.isWhitespace() || it in INITIAL_SKIP_PREFIX }

    private fun extractInitials(label: String): Pair<String, String> {
        // 冒頭の空白と括弧・引用符は索引で無視する（M395。IndexManager.firstIndexChar と同じ扱い）
        val firstChar = label.dropWhile { it.isWhitespace() || it in INITIAL_SKIP_PREFIX }.firstOrNull() ?: return Pair("＃", "＃")

        val englishInitial = if (firstChar.isLetter() && firstChar.code < 128) {
            firstChar.uppercaseChar().toString()
        } else {
            "＃"
        }

        val japaneseInitial = getJapaneseGroup(firstChar)

        return Pair(japaneseInitial, englishInitial)
    }

    private fun getJapaneseGroup(ch: Char): String {
        val code = ch.code
        val hiraChar = when (code) {
            in 0x30A1..0x30FA -> (code - 0x60).toChar()
            else -> ch
        }

        return when (hiraChar) {
            'あ', 'い', 'う', 'え', 'お', 'ぁ', 'ぃ', 'ぅ', 'ぇ', 'ぉ' -> "あ"
            'か', 'き', 'く', 'け', 'こ', 'が', 'ぎ', 'ぐ', 'げ', 'ご' -> "か"
            'さ', 'し', 'す', 'せ', 'そ', 'ざ', 'じ', 'ず', 'ぜ', 'ぞ' -> "さ"
            'た', 'ち', 'つ', 'て', 'と', 'だ', 'ぢ', 'づ', 'で', 'ど', 'っ' -> "た"
            'な', 'に', 'ぬ', 'ね', 'の' -> "な"
            'は', 'ひ', 'ふ', 'へ', 'ほ', 'ば', 'び', 'ぶ', 'べ', 'ぼ', 'ぱ', 'ぴ', 'ぷ', 'ぺ', 'ぽ' -> "は"
            'ま', 'み', 'む', 'め', 'も' -> "ま"
            'や', 'ゆ', 'よ', 'ゃ', 'ゅ', 'ょ' -> "や"
            'ら', 'り', 'る', 'れ', 'ろ' -> "ら"
            'わ', 'を', 'ん' -> "わ"
            else -> {
                if (ch.isLetter() && ch.code < 128) ch.uppercaseChar().toString() else "＃"
            }
        }
    }

    private fun toHiragana(text: String): String {
        return text.map { ch ->
            val code = ch.code
            if (code in 0x30A1..0x30FA) (code - 0x60).toChar() else ch
        }.joinToString("")
    }

    // ランチャー版 SettingsScreen との互換スタブ（音楽アプリではアイコンパック／アプリ一覧更新は使わない）
    suspend fun getInstalledApps(forceRefresh: Boolean = false): List<AppInfo> = emptyList()

    fun refreshIconsThen(onDone: () -> Unit) {
        onDone()
    }
}
