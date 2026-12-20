package com.example.nissingeppomusic.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * アプリ設定JSON（app_config.json、M607）。
 * フォルダ名・並び替えメニュー・音質ペダル名・クレジット判定の追加語を
 * リポジトリ直下JSONで編集できる。端末キャッシュ→同梱アセット→組み込み既定の順。
 * 壊れたJSONでは既定のまま（丸ごと置き換えで壊れないよう項目ごとに検証する）。
 */
object AppConfigData {
    private const val DATA_URL =
        "https://raw.githubusercontent.com/sh4tter815/NissinGeppoMusic/master/app_config.json"
    private const val CACHE_FILE = "app_config_cache.json"
    private const val ASSET_FILE = "app_config.json"

    val DEFAULT_SORT_MODES = listOf(
        "title" to "曲名", "artist" to "アーティスト", "album" to "アルバム",
        "added" to "追加日", "usage" to "再生数順", "recent" to "最近再生順"
    )
    val DEFAULT_PEDALS = listOf(
        "Dynamics" to "音量調整", "Hi-Fi" to "高音質化",
        "Lo-Fi" to "アナログ", "Karaoke" to "カラオケ"
    )
    val DEFAULT_CREDIT_EXTRA = listOf("詞：", "曲：", "词：", "词:", "詞:", "曲:")

    @Volatile var folderLabels: Map<String, String> = emptyMap(); private set
    @Volatile var sortModes: List<Pair<String, String>> = DEFAULT_SORT_MODES; private set
    @Volatile var pedals: List<Pair<String, String>> = DEFAULT_PEDALS; private set
    @Volatile var creditWordsExtra: List<String> = DEFAULT_CREDIT_EXTRA; private set
    @Volatile private var loaded = false
    @Volatile private var appliedVersion = 0


    fun folderLabel(id: String, fallback: String): String = folderLabels[id] ?: fallback

    /** 起動時に1回だけ読む（キャッシュ→アセット）。リモート更新は別途 refresh */
    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val cache = File(context.filesDir, CACHE_FILE)
        if (cache.exists() && apply(cache.readText())) return
        try {
            val text = context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
            apply(text)
        } catch (_: Exception) {
        }
    }

    /** リモートの最新を取りに行き、新しければキャッシュして適用する */
    fun refresh(context: Context) {
        try {
            val conn = URL(DATA_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("User-Agent", "NissinGeppoMusic")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val version = JSONObject(text).optInt("version", 0)
            if (version > appliedVersion && apply(text)) {
                File(context.filesDir, CACHE_FILE).writeText(text)
            }
        } catch (_: Exception) {
        }
    }

    /** 項目ごとに検証して適用する。1項目でも形式が崩れていたらその項目は既定のまま */
    private fun apply(text: String): Boolean {
        return try {
            val root = JSONObject(text)
            appliedVersion = root.optInt("version", 0)
            root.optJSONObject("folderLabels")?.let { obj ->
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (v.isNotBlank()) map[k] = v
                }
                if (map.isNotEmpty()) folderLabels = map
            }
            root.optJSONArray("sortModes")?.let { arr ->
                val list = mutableListOf<Pair<String, String>>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mode = o.optString("mode")
                    val label = o.optString("label")
                    if (mode in DEFAULT_SORT_MODES.map { it.first } && label.isNotBlank()) {
                        list.add(mode to label)
                    }
                }
                if (list.isNotEmpty()) sortModes = list
            }
            root.optJSONArray("pedals")?.let { arr ->
                if (arr.length() == DEFAULT_PEDALS.size) {
                    val list = mutableListOf<Pair<String, String>>()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: return@let
                        val en = o.optString("english")
                        val jp = o.optString("japanese")
                        if (en.isBlank() || jp.isBlank()) return@let
                        list.add(en to jp)
                    }
                    pedals = list
                }
            }
            root.optJSONArray("creditWordsExtra")?.let { arr ->
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val w = arr.optString(i)
                    if (w.isNotBlank()) list.add(w)
                }
                if (list.isNotEmpty()) creditWordsExtra = (DEFAULT_CREDIT_EXTRA + list).distinct()
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
