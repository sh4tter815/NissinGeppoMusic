package com.example.nissingeppomusic.data

/**
 * 永続化できる曲メタデータ（Bitmapは含まない）。
 * M398 で MusicRepository の private クラスから独立ファイルへ移し、
 * リレーショナルDB（LibraryDatabase）の tracks テーブルの列と対応させた。
 */
data class TrackRecord(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val filePath: String,
    val uriString: String,
    val dateModified: Long,
    val track: Int = 0,
    val dateAdded: Long = 0L, // 端末に取り込んだ日時（秒。MediaStore DATE_ADDED。M381）
    // M398: ライブラリDBの拡張列（空欄＝未登録。取得パスは空欄の分だけを対象にする）
    val titleYomi: String = "", // 曲名の読み仮名
    val albumYomi: String = "", // アルバム名の読み仮名
    val bitrateKbps: Int = 0, // ビットレート（kbps。0は未取得）
    val sampleRate: Int = 0, // サンプルレート（Hz。0は未取得）
    val bitDepth: Int = 0, // ビット深度（0は未取得）
    val hiRes: Boolean = false, // ハイレゾかどうか
    val thumbState: Int = 0, // MVサムネイル: 0=未取得 1=取得済み 2=未発見
    val lyricsState: Int = 0, // 歌詞: 0=未取得 1=キャッシュあり 2=未発見
    val thumbMissAt: Long = 0L, // サムネイルを探して見つからなかった時刻（30日後に再検索。M400）
    val lyricsMissAt: Long = 0L, // 歌詞を探して見つからなかった時刻（30日後に再検索。M400）
    val nicoId: String = "" // ニコニコで照合できた動画ID（sm番号。弾幕などの土台。M400）
) {
    /** アートの保存キー。アルバム単位を基本にし、無い曲は曲単位 */
    fun artKey(): String = "track_$id"
    fun memKey(): Long = id
}
