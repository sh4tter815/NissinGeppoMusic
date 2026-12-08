package com.example.nissingeppomusic.data

import com.example.nissingeppomusic.ui.baseArtistName
import com.example.nissingeppomusic.ui.splitArtists
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * VocaDB（ボカロ専門データベース。公式公開API・キー不要）から曲のメタデータを取得する（M424）。
 * 検索と照合の考え方は ThumbnailManager のサムネ取得と同じ（原曲優先→種別なしで探し直し、
 * タイトルとアーティストの正規化照合）。ただしこちらはPVの有無を条件にしない。
 */
object VocaDbManager {

    private const val VOCADB_BASE = "https://vocadb.net/api"
    private const val USER_AGENT = "NissinGeppoMusic/1.2 (https://github.com/sh4tter815/NissinGeppoMusic)"

    /** VocaDBで照合できた曲のメタデータ。英題はタイトルコールのサブタイトル用、タグは将来の分類用 */
    data class SongMeta(
        val vocadbId: Int,
        val titleEn: String,
        val tags: List<String>,
        val credits: List<TrackCredit> = emptyList()
    )

    /**
     * 曲名とアーティストで VocaDB を検索し、照合できたエントリのメタデータを返す。
     * 見つからなければ null。通信に失敗したら例外（呼び出し側で「未発見」と区別するため）
     */
    fun fetchSongMeta(title: String, artist: String): SongMeta? {
        val item = findEntry(title, artist, "Original", 5) ?: findEntry(title, artist, null, 10) ?: return null
        val names = item.optJSONArray("names")
        var titleEn = ""
        if (names != null) {
            for (i in 0 until names.length()) {
                val n = names.optJSONObject(i) ?: continue
                if (n.optString("language") == "English") {
                    titleEn = n.optString("value")
                    break
                }
            }
        }
        val tags = mutableListOf<Pair<String, Int>>()
        val tagsArr = item.optJSONArray("tags")
        if (tagsArr != null) {
            for (i in 0 until tagsArr.length()) {
                val t = tagsArr.optJSONObject(i) ?: continue
                val name = t.optJSONObject("tag")?.optString("name") ?: continue
                if (name.isNotBlank()) tags.add(name to t.optInt("count"))
            }
        }
        val tagNames = tags.sortedByDescending { it.second }.take(12).map { it.first }
        // クレジット（M462）: Vocalist→歌唱、roles 明示分→作曲／作詞／マスタリング、編曲→その他。
        // Producer の Default は作詞・作曲の両方をその人が担っていることがほとんどなので両方に登録する
        val credits = mutableListOf<TrackCredit>()
        val artistsArr = item.optJSONArray("artists")
        if (artistsArr != null) {
            for (i in 0 until artistsArr.length()) {
                val link = artistsArr.optJSONObject(i) ?: continue
                val rawName = link.optJSONObject("artist")?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: link.optString("name")
                if (rawName.isBlank()) continue
                val name = baseArtistName(rawName)
                val categories = link.optString("categories")
                val roles = link.optString("roles")
                if (categories.contains("Vocalist")) credits += TrackCredit(TrackCreditRoles.VOCAL, name)
                if (roles.contains("Composer")) credits += TrackCredit(TrackCreditRoles.COMPOSE, name)
                if (roles.contains("Lyricist")) credits += TrackCredit(TrackCreditRoles.LYRICS, name)
                if (roles.contains("Arranger")) credits += TrackCredit(TrackCreditRoles.OTHER, name)
                if (roles.contains("Mastering")) credits += TrackCredit(TrackCreditRoles.MASTERING, name)
                if (categories.contains("Producer") && (roles == "Default" || roles.isBlank())) {
                    credits += TrackCredit(TrackCreditRoles.COMPOSE, name)
                    credits += TrackCredit(TrackCreditRoles.LYRICS, name)
                }
            }
        }
        return SongMeta(item.optInt("id"), titleEn, tagNames, credits.distinct())
    }

    /**
     * 曲の原文歌詞（プレーンテキスト、同期情報なし）を返す（M425）。無ければ null。
     * 通信に失敗したら例外。日本語の原文を優先し、無ければ原文種別の最初の一件を使う
     */
    fun fetchOriginalLyrics(title: String, artist: String): String? {
        val item = findEntry(title, artist, "Original", 5) ?: findEntry(title, artist, null, 10) ?: return null
        val id = item.optInt("id")
        if (id <= 0) return null
        return fetchLyricsById(id)
    }

    private fun fetchLyricsById(songId: Int): String? {
        val json = httpGetText("$VOCADB_BASE/songs/$songId?fields=Lyrics") ?: throw IllegalStateException("vocadb song failed")
        val lyrics = JSONObject(json).optJSONArray("lyrics") ?: return null
        var fallback: String? = null
        for (i in 0 until lyrics.length()) {
            val ly = lyrics.optJSONObject(i) ?: continue
            if (ly.optString("translationType") != "Original") continue
            val value = ly.optString("value")
            if (value.isBlank()) continue
            if (fallback == null) fallback = value
            val codes = ly.optJSONArray("cultureCodes")
            var isJa = false
            if (codes != null) {
                for (j in 0 until codes.length()) {
                    if (codes.optString(j) == "ja") {
                        isJa = true
                        break
                    }
                }
            }
            if (isJa) return value
        }
        return fallback
    }

    /**
     * アーティスト名で VocaDB を検索し、照合できたアーティストのメイン画像URL（原寸）を返す（M426）。
     * 無ければ null。通信に失敗したら例外。名前の照合は正規化した完全一致（別名義リストも見る）
     */
    fun fetchArtistImageUrl(artistName: String): String? {
        val q = URLEncoder.encode(artistName, "UTF-8")
        val url = "$VOCADB_BASE/artists?query=$q&fields=MainPicture,Names&maxResults=10&nameMatchMode=Auto"
        val json = httpGetText(url) ?: throw IllegalStateException("vocadb artist search failed")
        val items = JSONObject(json).optJSONArray("items") ?: return null
        val target = normalize(artistName)
        if (target.isEmpty()) return null
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val names = mutableListOf(item.optString("defaultName"))
            val namesArr = item.optJSONArray("names")
            if (namesArr != null) {
                for (j in 0 until namesArr.length()) {
                    namesArr.optJSONObject(j)?.optString("value")?.let { names.add(it) }
                }
            }
            item.optString("additionalNames").split(",").forEach { names.add(it.trim()) }
            if (names.none { normalize(it) == target }) continue
            val pic = item.optJSONObject("mainPicture") ?: continue
            val original = pic.optString("urlOriginal")
            if (original.isNotBlank()) return original
            val thumb = pic.optString("urlThumb")
            if (thumb.isNotBlank()) return thumb
        }
        return null
    }

    /**
     * アーティストの説明文（M431）。名前が完全一致したアーティストの description を返す。
     * 日本語を含む方を優先し、無ければ description → descriptionEng の順で採る。
     * VocaDB の説明欄は空のことが多いので、呼び出し側はフォールバック前提で使うこと
     */
    fun fetchArtistDescription(name: String): String? {
        val q = URLEncoder.encode(name, "UTF-8")
        val url = "$VOCADB_BASE/artists?query=$q&fields=Names&maxResults=10&nameMatchMode=Auto"
        val json = httpGetText(url) ?: throw IllegalStateException("vocadb artist search failed")
        val items = JSONObject(json).optJSONArray("items") ?: return null
        val target = normalize(name)
        if (target.isEmpty()) return null
        var artistId = 0
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val names = mutableListOf(item.optString("defaultName"))
            val namesArr = item.optJSONArray("names")
            if (namesArr != null) {
                for (j in 0 until namesArr.length()) {
                    namesArr.optJSONObject(j)?.optString("value")?.let { names.add(it) }
                }
            }
            item.optString("additionalNames").split(",").forEach { names.add(it.trim()) }
            if (names.none { normalize(it) == target }) continue
            artistId = item.optInt("id")
            break
        }
        if (artistId == 0) return null
        val detail = httpGetText("$VOCADB_BASE/artists/$artistId?fields=Description") ?: return null
        val entry = JSONObject(detail)
        val desc = entry.optString("description").trim()
        val descEng = entry.optString("descriptionEng").trim()
        val jp = Regex("[\u3040-\u30FF\u4E00-\u9FFF]")
        return when {
            desc.isNotEmpty() && jp.containsMatchIn(desc) -> desc
            descEng.isNotEmpty() && jp.containsMatchIn(descEng) -> descEng
            desc.isNotEmpty() -> desc
            descEng.isNotEmpty() -> descEng
            else -> null
        }
    }

    private fun findEntry(title: String, artist: String, songTypes: String?, maxResults: Int): JSONObject? {
        val q = URLEncoder.encode(title, "UTF-8")
        val typePart = if (songTypes != null) "&songTypes=$songTypes" else ""
        val url = "$VOCADB_BASE/songs?query=$q&fields=Names,Tags,Artists&maxResults=$maxResults&nameMatchMode=Auto$typePart"
        val json = httpGetText(url) ?: throw IllegalStateException("vocadb search failed")
        val items = JSONObject(json).optJSONArray("items") ?: return null
        val titleNorm = normalize(title)
        if (titleNorm.isEmpty()) return null
        val artistParts = splitArtists(artist).map { normalize(it) }.filter { it.isNotEmpty() }
        var best: JSONObject? = null
        var bestScore = -1
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            // 曲名の照合: 既定名と全言語の名前のどれかと一致すること（完全一致を優先）
            val candidateNames = mutableListOf(item.optString("defaultName"))
            val namesArr = item.optJSONArray("names")
            if (namesArr != null) {
                for (j in 0 until namesArr.length()) {
                    namesArr.optJSONObject(j)?.optString("value")?.let { candidateNames.add(it) }
                }
            }
            var nameScore = -1
            for (cand in candidateNames) {
                val cn = normalize(cand)
                if (cn.isEmpty()) continue
                when {
                    cn == titleNorm -> {
                        nameScore = 3
                        break
                    }
                    cn.contains(titleNorm) || titleNorm.contains(cn) -> if (nameScore < 1) nameScore = 1
                }
            }
            if (nameScore < 0) continue
            // アーティストの照合（サムネ取得と同じ規則）
            val artistStringNorm = normalize(item.optString("artistString"))
            val entryArtistNames = mutableListOf<String>()
            val artistsArr = item.optJSONArray("artists")
            if (artistsArr != null) {
                for (j in 0 until artistsArr.length()) {
                    artistsArr.optJSONObject(j)?.optString("name")?.let { entryArtistNames.add(normalize(it)) }
                }
            }
            val artistOk = artistParts.isEmpty() || artistParts.any { part ->
                artistStringNorm.contains(part) || entryArtistNames.any { n -> n.isNotEmpty() && (n.contains(part) || part.contains(n)) }
            }
            if (!artistOk) continue
            if (nameScore > bestScore) {
                bestScore = nameScore
                best = item
            }
        }
        return best
    }

    private val normalizeDrop = setOf(
        '・', '･', '/', '／', '+', '＋', '&', '＆', '×', ',', '、', '.', '。',
        '\'', '’', '"', '(', ')', '（', '）'
    )

    private fun normalize(s: String): String =
        s.lowercase().filter { !it.isWhitespace() && it !in normalizeDrop }

    private fun httpGetText(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(urlString).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
