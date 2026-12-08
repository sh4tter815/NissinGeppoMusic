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
    val nicoId: String = "", // ニコニコで照合できた動画ID（sm番号。弾幕などの土台。M400）
    // M424: VocaDBメタデータ（英題はタイトルコールのサブタイトル、タグは将来の分類用）
    val vocadbId: Int = 0, // VocaDBの曲ID（0は未照合）
    val titleEn: String = "", // 英語タイトル
    val vocadbTags: String = "", // タグ（カンマ区切り）
    val vocadbState: Int = 0, // VocaDBメタ: 0=未取得 1=取得済み 2=未発見
    val vocadbMissAt: Long = 0L, // VocaDBで見つからなかった時刻（30日後に再検索）
    // M401: ユーザーデータ（従来は設定側に散らばっていたものを tracks の列へ集約）
    val playCount: Int = 0, // 再生回数
    val lastPlayedAt: Long = 0L, // 最終再生日時（epoch ms）
    val lyricOffsetMs: Long = 0L, // 歌詞タイミングの補正（ms）
    val isFavorite: Boolean = false, // お気に入り（ローカル曲のみ。外部は従来の設定側に残る）
    val isHidden: Boolean = false, // 非表示
    val isNigate: Boolean = false, // 苦手（自動でキューに入れない。M435）
    val searchAliases: List<String> = emptyList(), // 検索エイリアス
    // M473: ファイルタグの作曲者（MediaStore COMPOSER 由来。DBには保存せず、
    // ライブラリ保存時に「作曲」クレジットへ自動登録するためだけに運ぶ）
    val composer: String = ""
) {
    /** アートの保存キー。アルバム単位を基本にし、無い曲は曲単位 */
    fun artKey(): String = "track_$id"
    fun memKey(): Long = id
}

/** 関係者クレジット1件（M454。曲に紐づく役割つきの名前） */
data class TrackCredit(val role: String, val name: String)

/** 関係者クレジットの役割定義（M454） */
object TrackCreditRoles {
    const val VOCAL = "vocal"
    const val LYRICS = "lyrics"
    const val COMPOSE = "compose"
    const val MASTERING = "mastering"
    const val OTHER = "other"
    val ALL = listOf(VOCAL, LYRICS, COMPOSE, MASTERING, OTHER)
    fun labelOf(role: String): String = when (role) {
        VOCAL -> "歌唱"
        LYRICS -> "作詞"
        COMPOSE -> "作曲"
        MASTERING -> "マスタリング"
        else -> "その他"
    }
    fun orderOf(role: String): Int = ALL.indexOf(role).let { if (it < 0) ALL.size else it }
}
