package com.example.nissingeppomusic.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.nissingeppomusic.ui.splitArtists

/**
 * ライブラリのリレーショナルDB（M398）。Android 標準の SQLite を使う（追加依存なし）。
 * DBファイルは1つ（library.db。アプリをアップデートしても filesDir ごと受け継がれる）で、
 * 中をテーブルに分ける:
 * - tracks: 曲そのもの。楽曲パス（filePath）も1列として持つ（パスは曲と1対1なので別テーブルにしない）
 * - artists: アーティスト。複数の曲から共有されるので独立テーブル。
 *   読み仮名・画像パス・説明・取得日時もここに持つ（M399で本格利用）
 * - albums: アルバム（名前＋アーティスト名で一意）。読み仮名も持つ
 * - track_artists: 曲とアーティストの結び（複数アーティスト対応、並び順つき）
 * - meta: 保存済みフラグなどの管理情報
 * 取得済みかどうかの判定は「列が空欄かどうか」で行う（未登録の分だけ取得する仕組みの土台）。
 */
class LibraryDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value TEXT)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS artists (" +
                "id INTEGER PRIMARY KEY, name TEXT UNIQUE NOT NULL, yomi TEXT NOT NULL DEFAULT '', " +
                "imagePath TEXT NOT NULL DEFAULT '', description TEXT NOT NULL DEFAULT '', " +
                "imageUrl TEXT NOT NULL DEFAULT '', imageManual INTEGER NOT NULL DEFAULT 0, " +
                "imageFetchedAt INTEGER NOT NULL DEFAULT 0, descFetchedAt INTEGER NOT NULL DEFAULT 0, " +
                "descSource TEXT NOT NULL DEFAULT '')"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS albums (" +
                "id INTEGER PRIMARY KEY, name TEXT NOT NULL, artistName TEXT NOT NULL DEFAULT '', " +
                "yomi TEXT NOT NULL DEFAULT '', description TEXT NOT NULL DEFAULT '', " +
                "imagePath TEXT NOT NULL DEFAULT '', imageUrl TEXT NOT NULL DEFAULT '', " +
                "imageManual INTEGER NOT NULL DEFAULT 0, " +
                "imageFetchedAt INTEGER NOT NULL DEFAULT 0, descFetchedAt INTEGER NOT NULL DEFAULT 0, " +
                "descSource TEXT NOT NULL DEFAULT '', " +
                "UNIQUE(name, artistName))"
        )
        db.exec_sql_tracks()
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS track_artists (" +
                "trackId INTEGER NOT NULL, artistId INTEGER NOT NULL, position INTEGER NOT NULL DEFAULT 0, " +
                "PRIMARY KEY (trackId, artistId))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS track_credits (" +
                "trackId INTEGER NOT NULL, role TEXT NOT NULL DEFAULT '', name TEXT NOT NULL DEFAULT '', " +
                "PRIMARY KEY (trackId, role, name))"
        )
        db.exec_sql_playlists()
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 9) {
            // M454: 関係者クレジット
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS track_credits (" +
                    "trackId INTEGER NOT NULL, role TEXT NOT NULL DEFAULT '', name TEXT NOT NULL DEFAULT '', " +
                    "PRIMARY KEY (trackId, role, name))"
            )
        }
        if (oldVersion < 8) {
            // M435: 苦手フラグ（自動でキューに入れない曲）
            db.execSQL("ALTER TABLE tracks ADD COLUMN isNigate INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 7) {
            // M431: 説明の引用元（VocaDB／初音ミクWiki／Wikipedia）
            db.execSQL("ALTER TABLE artists ADD COLUMN descSource TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE albums ADD COLUMN descSource TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 6) {
            // M424: VocaDBメタデータ（曲ID・英題・タグ・取得状態）
            db.execSQL("ALTER TABLE tracks ADD COLUMN vocadbId INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN titleEn TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE tracks ADD COLUMN vocadbTags TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE tracks ADD COLUMN vocadbState INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN vocadbMissAt INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 5) {
            // M402: プレイリスト（従来のフォルダ）をテーブル化する
            db.exec_sql_playlists()
        }
        if (oldVersion < 4) {
            // M401: ユーザーデータ（再生数・最終再生・歌詞補正・お気に入り・非表示・検索エイリアス）
            db.execSQL("ALTER TABLE tracks ADD COLUMN playCount INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN lastPlayedAt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN lyricOffsetMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN searchAliases TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 3) {
            // M400: 取得状態の時刻とニコニコ動画ID（サムネ・歌詞の未発見は30日後に再検索する）
            db.execSQL("ALTER TABLE tracks ADD COLUMN thumbMissAt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN lyricsMissAt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN nicoId TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 2) {
            // M399: アーティスト／アルバム情報の受け皿（imageUrl・手動画像フラグ・説明・画像パス・取得日時）
            db.execSQL("ALTER TABLE artists ADD COLUMN imageUrl TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE artists ADD COLUMN imageManual INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE albums ADD COLUMN description TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE albums ADD COLUMN imagePath TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE albums ADD COLUMN imageUrl TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE albums ADD COLUMN imageManual INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE albums ADD COLUMN imageFetchedAt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE albums ADD COLUMN descFetchedAt INTEGER NOT NULL DEFAULT 0")
        }
    }

    /**
     * ライブラリ全体をDBへ保存する（tracks と track_artists は総入れ替え、
     * artists と albums は名前で upsert し、読み仮名は新しい値があれば更新する）。
     * yomiMap は設定側の読み仮名マップ（キー: 曲は uri、アーティストは "artist::<名前>"、アルバムは "album::<名前>"）。
     */
    fun saveTracks(records: List<TrackRecord>, yomiMap: Map<String, String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // 再スキャン等で新規レコード（拡張列が初期値）を受けても、DBに残っている
            // 取得状態・ユーザーデータを消さないよう、既存行を控えておく（M401）
            val existing = HashMap<Long, TrackRecord>()
            try {
                db.query("tracks", null, null, null, null, null, null).use { c ->
                    while (c.moveToNext()) {
                        val r = trackRecordFromCursor(c)
                        existing[r.id] = r
                    }
                }
            } catch (e: Exception) {
                // 旧版のDBなど列が揃わない場合は控えなしで進める
                existing.clear()
            }
            db.delete("tracks", null, null)
            db.delete("track_artists", null, null)
            val artistIds = HashMap<String, Long>()
            fun artistIdFor(name: String): Long {
                artistIds[name]?.let { return it }
                val yomi = yomiMap["artist::$name"] ?: ""
                val cv = ContentValues().apply {
                    put("name", name)
                    put("yomi", yomi)
                }
                var id = db.insertWithOnConflict("artists", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                if (id < 0) {
                    db.query("artists", arrayOf("id"), "name = ?", arrayOf(name), null, null, null).use { c ->
                        if (c.moveToFirst()) id = c.getLong(0)
                    }
                    // 既存行の読み仮名は、新しい値がある時だけ更新する（説明・画像などは触らない）
                    if (id >= 0 && yomi.isNotEmpty()) {
                        val upd = ContentValues().apply { put("yomi", yomi) }
                        db.update("artists", upd, "id = ?", arrayOf(id.toString()))
                    }
                }
                if (id >= 0) artistIds[name] = id
                return id
            }
            for (r in records) {
                val albumYomi = yomiMap["album::${r.album}"] ?: r.albumYomi
                val albumCv = ContentValues().apply {
                    put("name", r.album)
                    put("artistName", r.artist)
                    put("yomi", albumYomi)
                }
                val albumId = db.insertWithOnConflict("albums", null, albumCv, SQLiteDatabase.CONFLICT_IGNORE)
                if (albumId < 0 && albumYomi.isNotEmpty()) {
                    val upd = ContentValues().apply { put("yomi", albumYomi) }
                    db.update("albums", upd, "name = ? AND artistName = ?", arrayOf(r.album, r.artist))
                }
                val ex = existing[r.id]
                fun <T> keep(newVal: T, oldVal: T?, defVal: T): T =
                    if (newVal == defVal && oldVal != null && oldVal != defVal) oldVal else newVal
                val trackCv = ContentValues().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("titleYomi", yomiMap[r.uriString] ?: r.titleYomi)
                    put("artist", r.artist)
                    put("album", r.album)
                    put("albumId", r.albumId)
                    put("filePath", r.filePath)
                    put("uri", r.uriString)
                    put("dateModified", r.dateModified)
                    put("trackNo", r.track)
                    put("dateAdded", r.dateAdded)
                    put("bitrateKbps", keep(r.bitrateKbps, ex?.bitrateKbps, 0))
                    put("sampleRate", keep(r.sampleRate, ex?.sampleRate, 0))
                    put("bitDepth", keep(r.bitDepth, ex?.bitDepth, 0))
                    put("hiRes", if (keep(r.hiRes, ex?.hiRes, false)) 1 else 0)
                    put("thumbState", keep(r.thumbState, ex?.thumbState, 0))
                    put("lyricsState", keep(r.lyricsState, ex?.lyricsState, 0))
                    put("thumbMissAt", keep(r.thumbMissAt, ex?.thumbMissAt, 0L))
                    put("lyricsMissAt", keep(r.lyricsMissAt, ex?.lyricsMissAt, 0L))
                    put("nicoId", keep(r.nicoId, ex?.nicoId, ""))
                    put("vocadbId", keep(r.vocadbId, ex?.vocadbId, 0))
                    put("titleEn", keep(r.titleEn, ex?.titleEn, ""))
                    put("vocadbTags", keep(r.vocadbTags, ex?.vocadbTags, ""))
                    put("vocadbState", keep(r.vocadbState, ex?.vocadbState, 0))
                    put("vocadbMissAt", keep(r.vocadbMissAt, ex?.vocadbMissAt, 0L))
                    put("playCount", keep(r.playCount, ex?.playCount, 0))
                    put("lastPlayedAt", keep(r.lastPlayedAt, ex?.lastPlayedAt, 0L))
                    put("lyricOffsetMs", keep(r.lyricOffsetMs, ex?.lyricOffsetMs, 0L))
                    put("isFavorite", if (keep(r.isFavorite, ex?.isFavorite, false)) 1 else 0)
                    put("isHidden", if (keep(r.isHidden, ex?.isHidden, false)) 1 else 0)
                    put("isNigate", if (keep(r.isNigate, ex?.isNigate, false)) 1 else 0)
                    put("searchAliases", aliasesToJson(keep(r.searchAliases, ex?.searchAliases, emptyList())))
                }
                db.insert("tracks", null, trackCv)
                splitArtists(r.artist).forEachIndexed { idx, name ->
                    val aid = artistIdFor(name)
                    if (aid >= 0) {
                        val ta = ContentValues().apply {
                            put("trackId", r.id)
                            put("artistId", aid)
                            put("position", idx)
                        }
                        db.insertWithOnConflict("track_artists", null, ta, SQLiteDatabase.CONFLICT_IGNORE)
                    }
                }
            }
            val meta = ContentValues().apply {
                put("key", "library_saved")
                put("value", "1")
            }
            db.insertWithOnConflict("meta", null, meta, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * DBから曲一覧を読む。まだ一度も保存されていない（移行前）場合は null を返す
     * （空のライブラリと区別するため meta のフラグで判定する）。
     */
    fun loadTracks(): List<TrackRecord>? {
        val db = readableDatabase
        val saved = db.query("meta", arrayOf("value"), "key = ?", arrayOf("library_saved"), null, null, null)
            .use { c -> c.moveToFirst() }
        if (!saved) return null
        val list = mutableListOf<TrackRecord>()
        db.query("tracks", null, null, null, null, null, "rowid").use { c ->
            while (c.moveToNext()) {
                list.add(trackRecordFromCursor(c))
            }
        }
        return list
    }

    /** tracks のカーソル（全列）から TrackRecord を組み立てる */
    private fun trackRecordFromCursor(c: android.database.Cursor): TrackRecord {
        fun str(name: String): String = c.getString(c.getColumnIndexOrThrow(name)) ?: ""
        fun lng(name: String): Long = c.getLong(c.getColumnIndexOrThrow(name))
        fun int(name: String): Int = c.getInt(c.getColumnIndexOrThrow(name))
        return TrackRecord(
            id = lng("id"),
            title = str("title"),
            artist = str("artist"),
            album = str("album"),
            albumId = lng("albumId"),
            filePath = str("filePath"),
            uriString = str("uri"),
            dateModified = lng("dateModified"),
            track = int("trackNo"),
            dateAdded = lng("dateAdded"),
            titleYomi = str("titleYomi"),
            albumYomi = "",
            bitrateKbps = int("bitrateKbps"),
            sampleRate = int("sampleRate"),
            bitDepth = int("bitDepth"),
            hiRes = int("hiRes") != 0,
            thumbState = int("thumbState"),
            lyricsState = int("lyricsState"),
            thumbMissAt = lng("thumbMissAt"),
            lyricsMissAt = lng("lyricsMissAt"),
            nicoId = str("nicoId"),
            vocadbId = int("vocadbId"),
            titleEn = str("titleEn"),
            vocadbTags = str("vocadbTags"),
            vocadbState = int("vocadbState"),
            vocadbMissAt = lng("vocadbMissAt"),
            playCount = int("playCount"),
            lastPlayedAt = lng("lastPlayedAt"),
            lyricOffsetMs = lng("lyricOffsetMs"),
            isFavorite = int("isFavorite") != 0,
            isHidden = int("isHidden") != 0,
            isNigate = int("isNigate") != 0,
            searchAliases = aliasesFromJson(str("searchAliases"))
        )
    }

    /** 検索エイリアスの保存形式（JSON配列文字列。空は ""） */
    private fun aliasesToJson(list: List<String>): String =
        if (list.isEmpty()) "" else org.json.JSONArray(list).toString()

    private fun aliasesFromJson(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(json)
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) out.add(arr.getString(i))
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ---------------- 取得状態の行単位更新（M400） ----------------

    /** 曲名・アーティスト名・アルバム名から楽曲IDを引く（ファイル名のID化用）。完全一致→曲名+アーティストの順に探す */
    fun findTrackId(title: String, artist: String, album: String): Long? {
        val db = readableDatabase
        db.query("tracks", arrayOf("id"), "title = ? AND artist = ? AND album = ?", arrayOf(title, artist, album), null, null, null).use { c ->
            if (c.moveToFirst()) return c.getLong(0)
        }
        db.query("tracks", arrayOf("id"), "title = ? AND artist = ?", arrayOf(title, artist), null, null, null).use { c ->
            if (c.moveToFirst()) return c.getLong(0)
        }
        return null
    }

    /** サムネイルの取得状態だけを更新する（nicoId が null のときは既存値を保つ） */
    fun updateThumbState(id: Long, state: Int, missAt: Long, nicoId: String?) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("thumbState", state)
            put("thumbMissAt", missAt)
            if (nicoId != null) put("nicoId", nicoId)
        }
        db.update("tracks", cv, "id = ?", arrayOf(id.toString()))
    }

    /** VocaDBメタデータだけを更新する（M424） */
    fun updateVocadbInfo(id: Long, vocadbId: Int, titleEn: String, tags: String, state: Int, missAt: Long) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("vocadbId", vocadbId)
            put("titleEn", titleEn)
            put("vocadbTags", tags)
            put("vocadbState", state)
            put("vocadbMissAt", missAt)
        }
        db.update("tracks", cv, "id = ?", arrayOf(id.toString()))
    }

    /** プレイリストから指定URIの曲を外す（M423: ライブラリ削除に伴う掃除） */
    fun deletePlaylistTrack(uri: String) {
        val db = writableDatabase
        db.delete("playlist_tracks", "trackUri = ?", arrayOf(uri))
    }

    /** 歌詞の取得状態だけを更新する */
    fun updateLyricsState(id: Long, state: Int, missAt: Long) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("lyricsState", state)
            put("lyricsMissAt", missAt)
        }
        db.update("tracks", cv, "id = ?", arrayOf(id.toString()))
    }

    /** 取得状態（サムネ・歌詞）を読む。行が無ければ null */
    fun readFetchState(id: Long): Pair<Pair<Int, Long>, Pair<Int, Long>>? {
        val db = readableDatabase
        return db.query("tracks", arrayOf("thumbState", "thumbMissAt", "lyricsState", "lyricsMissAt"), "id = ?", arrayOf(id.toString()), null, null, null).use { c ->
            if (!c.moveToFirst()) null
            else (c.getInt(0) to c.getLong(1)) to (c.getInt(2) to c.getLong(3))
        }
    }

    /** 音声スペック（ビットレート・サンプルレート・ビット深度・ハイレゾ）だけを更新する */
    fun updateAudioSpecs(id: Long, bitrateKbps: Int, sampleRate: Int, bitDepth: Int, hiRes: Boolean) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("bitrateKbps", bitrateKbps)
            put("sampleRate", sampleRate)
            put("bitDepth", bitDepth)
            put("hiRes", if (hiRes) 1 else 0)
        }
        db.update("tracks", cv, "id = ?", arrayOf(id.toString()))
    }

    // ---------------- プレイリスト（M402） ----------------

    /** プレイリスト1件分（メンバーは並び順つき） */
    data class PlaylistRow(
        val id: String,
        val name: String,
        val parentId: String,
        val icon: String,
        val trackUris: List<String>
    )

    /** プレイリストを全件読む（並び順つき） */
    fun loadPlaylists(): List<PlaylistRow> {
        val db = readableDatabase
        val members = HashMap<String, MutableList<String>>()
        db.query("playlist_tracks", null, null, null, null, null, "playlistId, position").use { c ->
            val pidC = c.getColumnIndexOrThrow("playlistId")
            val uriC = c.getColumnIndexOrThrow("trackUri")
            while (c.moveToNext()) {
                val pid = c.getString(pidC) ?: ""
                members.getOrPut(pid) { mutableListOf() }.add(c.getString(uriC) ?: "")
            }
        }
        val list = mutableListOf<PlaylistRow>()
        db.query("playlists", null, null, null, null, null, "position").use { c ->
            val idC = c.getColumnIndexOrThrow("id")
            val nameC = c.getColumnIndexOrThrow("name")
            val parentC = c.getColumnIndexOrThrow("parentId")
            val iconC = c.getColumnIndexOrThrow("icon")
            while (c.moveToNext()) {
                val id = c.getString(idC) ?: ""
                list.add(
                    PlaylistRow(
                        id = id,
                        name = c.getString(nameC) ?: "",
                        parentId = c.getString(parentC) ?: "",
                        icon = c.getString(iconC) ?: "",
                        trackUris = members[id] ?: emptyList()
                    )
                )
            }
        }
        return list
    }

    /** プレイリストを全件保存する（総入れ替え） */
    fun savePlaylists(rows: List<PlaylistRow>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("playlists", null, null)
            db.delete("playlist_tracks", null, null)
            rows.forEachIndexed { idx, row ->
                val cv = ContentValues().apply {
                    put("id", row.id)
                    put("name", row.name)
                    put("parentId", row.parentId)
                    put("icon", row.icon)
                    put("position", idx)
                }
                db.insert("playlists", null, cv)
                row.trackUris.forEachIndexed { pos, uri ->
                    val tc = ContentValues().apply {
                        put("playlistId", row.id)
                        put("trackUri", uri)
                        put("position", pos)
                    }
                    db.insertWithOnConflict("playlist_tracks", null, tc, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** プレイリストの親だけを更新する */
    fun updatePlaylistParent(id: String, parentId: String) {
        val cv = ContentValues().apply { put("parentId", parentId) }
        writableDatabase.update("playlists", cv, "id = ?", arrayOf(id))
    }

    /** プレイリストのアイコンだけを更新する */
    fun updatePlaylistIcon(id: String, icon: String) {
        val cv = ContentValues().apply { put("icon", icon) }
        writableDatabase.update("playlists", cv, "id = ?", arrayOf(id))
    }

    // ---------------- ユーザーデータ（M401） ----------------

    /** ユーザーデータ一式（再生数・最終再生・歌詞補正・お気に入り・非表示・苦手・エイリアス） */
    data class UserData(
        val playCount: Int,
        val lastPlayedAt: Long,
        val lyricOffsetMs: Long,
        val isFavorite: Boolean,
        val isHidden: Boolean,
        val searchAliases: List<String>,
        val isNigate: Boolean = false
    )

    fun readUserData(id: Long): UserData? {
        val db = readableDatabase
        return db.query(
            "tracks",
            arrayOf("playCount", "lastPlayedAt", "lyricOffsetMs", "isFavorite", "isHidden", "searchAliases", "isNigate"),
            "id = ?", arrayOf(id.toString()), null, null, null
        ).use { c ->
            if (!c.moveToFirst()) null
            else UserData(
                playCount = c.getInt(0),
                lastPlayedAt = c.getLong(1),
                lyricOffsetMs = c.getLong(2),
                isFavorite = c.getInt(3) != 0,
                isHidden = c.getInt(4) != 0,
                searchAliases = aliasesFromJson(c.getString(5) ?: ""),
                isNigate = c.getInt(6) != 0
            )
        }
    }

    /** ユーザーデータのうち、null でない項目だけを更新する */
    fun updateUserData(
        id: Long,
        playCount: Int? = null,
        lastPlayedAt: Long? = null,
        lyricOffsetMs: Long? = null,
        isFavorite: Boolean? = null,
        isHidden: Boolean? = null,
        searchAliases: List<String>? = null,
        isNigate: Boolean? = null
    ) {
        val cv = ContentValues()
        if (playCount != null) cv.put("playCount", playCount)
        if (lastPlayedAt != null) cv.put("lastPlayedAt", lastPlayedAt)
        if (lyricOffsetMs != null) cv.put("lyricOffsetMs", lyricOffsetMs)
        if (isFavorite != null) cv.put("isFavorite", if (isFavorite) 1 else 0)
        if (isHidden != null) cv.put("isHidden", if (isHidden) 1 else 0)
        if (isNigate != null) cv.put("isNigate", if (isNigate) 1 else 0)
        if (searchAliases != null) cv.put("searchAliases", aliasesToJson(searchAliases))
        if (cv.size() == 0) return
        writableDatabase.update("tracks", cv, "id = ?", arrayOf(id.toString()))
    }

    // ---------------- 関係者クレジット（M454） ----------------

    /** 全曲分のクレジットを trackId → クレジット一覧 で返す */
    fun loadAllCredits(): Map<Long, List<TrackCredit>> {
        val out = mutableMapOf<Long, MutableList<TrackCredit>>()
        try {
            readableDatabase.query("track_credits", arrayOf("trackId", "role", "name"), null, null, null, null, "trackId, rowid").use { c ->
                while (c.moveToNext()) {
                    out.getOrPut(c.getLong(0)) { mutableListOf() }
                        .add(TrackCredit(c.getString(1) ?: "", c.getString(2) ?: ""))
                }
            }
        } catch (e: Exception) {
            // テーブルが無い旧DBなどでは空扱い
        }
        return out
    }

    /** 1曲分のクレジットを丸ごと差し替える */
    fun replaceCredits(trackId: Long, credits: List<TrackCredit>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("track_credits", "trackId = ?", arrayOf(trackId.toString()))
            for (cr in credits) {
                val cv = ContentValues()
                cv.put("trackId", trackId)
                cv.put("role", cr.role)
                cv.put("name", cr.name)
                db.insert("track_credits", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** クレジットを既存と重ならない分だけ追加する（自動登録用。M462） */
    fun addCreditsIgnore(trackId: Long, credits: List<TrackCredit>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (cr in credits) {
                val cv = ContentValues()
                cv.put("trackId", trackId)
                cv.put("role", cr.role)
                cv.put("name", cr.name)
                db.insertWithOnConflict("track_credits", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** 再生回数を1つ増やし、最終再生日時を更新する */
    fun incrementPlay(id: Long, now: Long) {
        writableDatabase.execSQL(
            "UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = ? WHERE id = ?",
            arrayOf(now, id)
        )
    }

    /** URI（content://…）から楽曲IDを引く */
    fun findTrackIdByUri(uri: String): Long? {
        val db = readableDatabase
        return db.query("tracks", arrayOf("id"), "uri = ?", arrayOf(uri), null, null, null).use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    /** ファイルパスから楽曲IDを引く */
    fun findTrackIdByPath(path: String): Long? {
        val db = readableDatabase
        return db.query("tracks", arrayOf("id"), "filePath = ?", arrayOf(path), null, null, null).use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    /** お気に入り曲のURI一覧（DB分） */
    fun favoriteUris(): List<String> = queryStringColumn("uri", "isFavorite = 1")

    /** お気に入り曲のファイルパス一覧（DB分） */
    fun favoritePaths(): List<String> = queryStringColumn("filePath", "isFavorite = 1")

    /** 非表示曲のURI一覧（DB分） */
    fun hiddenUris(): List<String> = queryStringColumn("uri", "isHidden = 1")

    /** 苦手曲のURI一覧（DB分、M435） */
    fun nigateUris(): List<String> = queryStringColumn("uri", "isNigate = 1")

    private fun queryStringColumn(column: String, where: String): List<String> {
        val db = readableDatabase
        val list = mutableListOf<String>()
        db.query("tracks", arrayOf(column), where, null, null, null, null).use { c ->
            while (c.moveToNext()) list.add(c.getString(0) ?: "")
        }
        return list
    }

    /** 再生統計（ファイルパス → 再生回数・最終再生日時。再生実績がある曲だけ） */
    fun playStatsByPath(): Map<String, Pair<Int, Long>> {
        val db = readableDatabase
        val map = HashMap<String, Pair<Int, Long>>()
        db.query("tracks", arrayOf("filePath", "playCount", "lastPlayedAt"), "playCount > 0 OR lastPlayedAt > 0", null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val path = c.getString(0) ?: ""
                if (path.isNotEmpty()) map[path] = c.getInt(1) to c.getLong(2)
            }
        }
        return map
    }

    /** 検索エイリアス（URI → エイリアス一覧。登録がある曲だけ） */
    fun aliasesByUri(): Map<String, List<String>> {
        val db = readableDatabase
        val map = HashMap<String, List<String>>()
        db.query("tracks", arrayOf("uri", "searchAliases"), "searchAliases != ''", null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val uri = c.getString(0) ?: ""
                val list = aliasesFromJson(c.getString(1) ?: "")
                if (uri.isNotEmpty() && list.isNotEmpty()) map[uri] = list
            }
        }
        return map
    }

    // ---------------- アーティスト／アルバム情報（M399） ----------------

    /** アーティスト／アルバム情報1件分（説明・画像URL・手動画像フラグ・取得日時） */
    data class InfoMeta(
        val desc: String,
        val imageUrl: String,
        val imageManual: Boolean,
        val descFetchedAt: Long,
        val imageFetchedAt: Long,
        // 説明の引用元（M431: "VocaDB" / "初音ミクWiki" / "Wikipedia"。不明なら空）
        val descSource: String = ""
    )

    private fun infoMetaFrom(cursor: android.database.Cursor): InfoMeta = InfoMeta(
        desc = cursor.getString(0) ?: "",
        imageUrl = cursor.getString(1) ?: "",
        imageManual = cursor.getInt(2) != 0,
        descFetchedAt = cursor.getLong(3),
        imageFetchedAt = cursor.getLong(4),
        descSource = cursor.getString(5) ?: ""
    )

    private fun InfoMeta.isEmptyInfo(): Boolean =
        desc.isEmpty() && imageUrl.isEmpty() && !imageManual && descFetchedAt == 0L && imageFetchedAt == 0L && descSource.isEmpty()

    private val infoColumns = arrayOf("description", "imageUrl", "imageManual", "descFetchedAt", "imageFetchedAt", "descSource")

    /** アーティスト情報を読む。行が無い／情報が空なら null（旧メタファイルが無い状態に相当） */
    fun readArtistInfo(name: String): InfoMeta? {
        val db = readableDatabase
        return db.query("artists", infoColumns, "name = ?", arrayOf(name), null, null, null).use { c ->
            if (!c.moveToFirst()) null else infoMetaFrom(c).takeUnless { it.isEmptyInfo() }
        }
    }

    /** アーティスト情報を書く（行が無ければ作る。読み仮名などの他の列は触らない） */
    fun writeArtistInfo(name: String, meta: InfoMeta, imagePath: String? = null) {
        val db = writableDatabase
        val stub = ContentValues().apply { put("name", name) }
        db.insertWithOnConflict("artists", null, stub, SQLiteDatabase.CONFLICT_IGNORE)
        val cv = ContentValues().apply {
            put("description", meta.desc)
            put("imageUrl", meta.imageUrl)
            put("imageManual", if (meta.imageManual) 1 else 0)
            put("descFetchedAt", meta.descFetchedAt)
            put("imageFetchedAt", meta.imageFetchedAt)
            put("descSource", meta.descSource)
            if (imagePath != null) put("imagePath", imagePath)
        }
        db.update("artists", cv, "name = ?", arrayOf(name))
    }

    /** アルバム情報を読む。行が無い／情報が空なら null */
    fun readAlbumInfo(album: String, artist: String): InfoMeta? {
        val db = readableDatabase
        return db.query("albums", infoColumns, "name = ? AND artistName = ?", arrayOf(album, artist), null, null, null).use { c ->
            if (!c.moveToFirst()) null else infoMetaFrom(c).takeUnless { it.isEmptyInfo() }
        }
    }

    /** アルバム情報を書く（行が無ければ作る） */
    fun writeAlbumInfo(album: String, artist: String, meta: InfoMeta, imagePath: String? = null) {
        val db = writableDatabase
        val stub = ContentValues().apply {
            put("name", album)
            put("artistName", artist)
        }
        db.insertWithOnConflict("albums", null, stub, SQLiteDatabase.CONFLICT_IGNORE)
        val cv = ContentValues().apply {
            put("description", meta.desc)
            put("imageUrl", meta.imageUrl)
            put("imageManual", if (meta.imageManual) 1 else 0)
            put("descFetchedAt", meta.descFetchedAt)
            put("imageFetchedAt", meta.imageFetchedAt)
            put("descSource", meta.descSource)
            if (imagePath != null) put("imagePath", imagePath)
        }
        db.update("albums", cv, "name = ? AND artistName = ?", arrayOf(album, artist))
    }

    /** 登録済みアーティスト名の一覧（旧メタファイルからの移行用） */
    fun artistNames(): List<String> {
        val db = readableDatabase
        val list = mutableListOf<String>()
        db.query("artists", arrayOf("name"), null, null, null, null, null).use { c ->
            while (c.moveToNext()) list.add(c.getString(0) ?: "")
        }
        return list
    }

    /** 登録済みアルバム（名前, アーティスト名）の一覧（旧メタファイルからの移行用） */
    fun albumPairs(): List<Pair<String, String>> {
        val db = readableDatabase
        val list = mutableListOf<Pair<String, String>>()
        db.query("albums", arrayOf("name", "artistName"), null, null, null, null, null).use { c ->
            while (c.moveToNext()) list.add((c.getString(0) ?: "") to (c.getString(1) ?: ""))
        }
        return list
    }

    /** 管理情報（meta テーブル）の読み書き */
    fun getMetaValue(key: String): String? {
        val db = readableDatabase
        return db.query("meta", arrayOf("value"), "key = ?", arrayOf(key), null, null, null).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun setMetaValue(key: String, value: String) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    companion object {
        private const val DB_NAME = "library.db"
        private const val DB_VERSION = 9
    }
}

/** playlists／playlist_tracks テーブルの作成（M402） */
private fun SQLiteDatabase.exec_sql_playlists() {
    execSQL(
        "CREATE TABLE IF NOT EXISTS playlists (" +
            "id TEXT PRIMARY KEY, name TEXT NOT NULL DEFAULT '', parentId TEXT NOT NULL DEFAULT '', " +
            "icon TEXT NOT NULL DEFAULT '', position INTEGER NOT NULL DEFAULT 0)"
    )
    execSQL(
        "CREATE TABLE IF NOT EXISTS playlist_tracks (" +
            "playlistId TEXT NOT NULL, trackUri TEXT NOT NULL, position INTEGER NOT NULL DEFAULT 0, " +
            "PRIMARY KEY (playlistId, trackUri))"
    )
}

/** tracks テーブルの作成（onCreate 専用の小分け。列の定義は TrackRecord と対応） */
private fun SQLiteDatabase.exec_sql_tracks() {
    execSQL(
        "CREATE TABLE IF NOT EXISTS tracks (" +
            "id INTEGER PRIMARY KEY, title TEXT NOT NULL DEFAULT '', titleYomi TEXT NOT NULL DEFAULT '', " +
            "artist TEXT NOT NULL DEFAULT '', album TEXT NOT NULL DEFAULT '', albumId INTEGER NOT NULL DEFAULT 0, " +
            "filePath TEXT NOT NULL DEFAULT '', uri TEXT NOT NULL DEFAULT '', " +
            "dateModified INTEGER NOT NULL DEFAULT 0, trackNo INTEGER NOT NULL DEFAULT 0, dateAdded INTEGER NOT NULL DEFAULT 0, " +
            "bitrateKbps INTEGER NOT NULL DEFAULT 0, sampleRate INTEGER NOT NULL DEFAULT 0, bitDepth INTEGER NOT NULL DEFAULT 0, " +
            "hiRes INTEGER NOT NULL DEFAULT 0, thumbState INTEGER NOT NULL DEFAULT 0, lyricsState INTEGER NOT NULL DEFAULT 0, " +
            "thumbMissAt INTEGER NOT NULL DEFAULT 0, lyricsMissAt INTEGER NOT NULL DEFAULT 0, nicoId TEXT NOT NULL DEFAULT '', " +
            "playCount INTEGER NOT NULL DEFAULT 0, lastPlayedAt INTEGER NOT NULL DEFAULT 0, lyricOffsetMs INTEGER NOT NULL DEFAULT 0, " +
            "isFavorite INTEGER NOT NULL DEFAULT 0, isHidden INTEGER NOT NULL DEFAULT 0, isNigate INTEGER NOT NULL DEFAULT 0, searchAliases TEXT NOT NULL DEFAULT '', " +
            "vocadbId INTEGER NOT NULL DEFAULT 0, titleEn TEXT NOT NULL DEFAULT '', vocadbTags TEXT NOT NULL DEFAULT '', " +
            "vocadbState INTEGER NOT NULL DEFAULT 0, vocadbMissAt INTEGER NOT NULL DEFAULT 0)"
    )
}
