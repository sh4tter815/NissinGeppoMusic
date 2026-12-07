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
                "imageFetchedAt INTEGER NOT NULL DEFAULT 0, descFetchedAt INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS albums (" +
                "id INTEGER PRIMARY KEY, name TEXT NOT NULL, artistName TEXT NOT NULL DEFAULT '', " +
                "yomi TEXT NOT NULL DEFAULT '', UNIQUE(name, artistName))"
        )
        db.exec_sql_tracks()
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS track_artists (" +
                "trackId INTEGER NOT NULL, artistId INTEGER NOT NULL, position INTEGER NOT NULL DEFAULT 0, " +
                "PRIMARY KEY (trackId, artistId))"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 のみ。将来の版上げ時はここに移行処理を足す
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
                    put("bitrateKbps", r.bitrateKbps)
                    put("sampleRate", r.sampleRate)
                    put("bitDepth", r.bitDepth)
                    put("hiRes", if (r.hiRes) 1 else 0)
                    put("thumbState", r.thumbState)
                    put("lyricsState", r.lyricsState)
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
            val idC = c.getColumnIndexOrThrow("id")
            val titleC = c.getColumnIndexOrThrow("title")
            val titleYomiC = c.getColumnIndexOrThrow("titleYomi")
            val artistC = c.getColumnIndexOrThrow("artist")
            val albumC = c.getColumnIndexOrThrow("album")
            val albumIdC = c.getColumnIndexOrThrow("albumId")
            val pathC = c.getColumnIndexOrThrow("filePath")
            val uriC = c.getColumnIndexOrThrow("uri")
            val modC = c.getColumnIndexOrThrow("dateModified")
            val trackC = c.getColumnIndexOrThrow("trackNo")
            val addedC = c.getColumnIndexOrThrow("dateAdded")
            val bitrateC = c.getColumnIndexOrThrow("bitrateKbps")
            val sampleRateC = c.getColumnIndexOrThrow("sampleRate")
            val bitDepthC = c.getColumnIndexOrThrow("bitDepth")
            val hiResC = c.getColumnIndexOrThrow("hiRes")
            val thumbC = c.getColumnIndexOrThrow("thumbState")
            val lyricsC = c.getColumnIndexOrThrow("lyricsState")
            while (c.moveToNext()) {
                list.add(
                    TrackRecord(
                        id = c.getLong(idC),
                        title = c.getString(titleC) ?: "",
                        artist = c.getString(artistC) ?: "",
                        album = c.getString(albumC) ?: "",
                        albumId = c.getLong(albumIdC),
                        filePath = c.getString(pathC) ?: "",
                        uriString = c.getString(uriC) ?: "",
                        dateModified = c.getLong(modC),
                        track = c.getInt(trackC),
                        dateAdded = c.getLong(addedC),
                        titleYomi = c.getString(titleYomiC) ?: "",
                        albumYomi = "",
                        bitrateKbps = c.getInt(bitrateC),
                        sampleRate = c.getInt(sampleRateC),
                        bitDepth = c.getInt(bitDepthC),
                        hiRes = c.getInt(hiResC) != 0,
                        thumbState = c.getInt(thumbC),
                        lyricsState = c.getInt(lyricsC)
                    )
                )
            }
        }
        return list
    }

    companion object {
        private const val DB_NAME = "library.db"
        private const val DB_VERSION = 1
    }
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
            "hiRes INTEGER NOT NULL DEFAULT 0, thumbState INTEGER NOT NULL DEFAULT 0, lyricsState INTEGER NOT NULL DEFAULT 0)"
    )
}
