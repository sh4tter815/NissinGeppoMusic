package com.example.nissingeppomusic.data

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap

data class AppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable? = null,
    val iconBitmap: ImageBitmap? = null,
    val albumArt: Bitmap? = null,
    val artist: String = "",
    val album: String = "",
    val titleEn: String = "", // 英語タイトル（VocaDB。タイトルコールのサブタイトル用。M424）
    val filePath: String = "",
    val trackNumber: Int = 0,
    val dateAdded: Long = 0L, // 端末に取り込んだ日時（ミリ秒。M381）
    val initialJapanese: String = "＃", // 「あ」「か」「さ」など
    val initialEnglish: String = "＃",   // "A", "B", "C" など
    val customYomi: String = "",
    val discGroup: String = "＃", // 円盤の索引グループ
    val searchAliases: List<String> = emptyList(), // 検索可能な別名（複数保存可能）
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isNigate: Boolean = false, // 苦手（曲一覧には出すが、自動でキューに入れない。M435）
    val credits: List<TrackCredit> = emptyList(), // 関係者クレジット（歌唱・作詞・作曲・編曲・関係者。M454）
    val sourceAppIcon: Bitmap? = null, // 外部お気に入りの出典アプリアイコン（円盤の右上バッジ用、M253）
    val vocadbTags: List<String> = emptyList() // VocaDBタグ（M601）
)
