package com.example.nissingeppomusic.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.nissingeppomusic.ui.splitArtists
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlinx.coroutines.delay
import org.json.JSONObject

/**
 * YouTube サムネイルの取得とキャッシュ（M359）。
 *
 * 背景モード「YouTubeサムネ」の画像を用意する。取得の流れ:
 * MusicBrainz で曲名から recording を検索し、アーティスト名が一致する候補について
 * url-rels（YouTube リンク）を見て動画 ID を得て、i.ytimg.com のサムネイルを保存する。
 * MusicBrainz は API キー不要だが 1リクエスト/秒の制限があるため、呼び出し間隔を空ける。
 * 見つからなかった曲は .miss マーカーを置いて再検索を抑える（全体更新のときだけ再挑戦する）。
 * キャッシュの置き場は filesDir/thumbnails/。音声ファイルには一切書き込まない。
 */
object ThumbnailManager {

    private const val USER_AGENT = "NissinGeppoMusic (personal launcher)"
    private const val MB_BASE = "https://musicbrainz.org/ws/2"

    private fun keyOf(title: String, artist: String): String {
        val raw = "v1|" + title.trim().lowercase() + "|" + artist.trim().lowercase()
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun dir(context: Context): File = File(context.filesDir, "thumbnails").apply { mkdirs() }

    private fun cacheFile(context: Context, title: String, artist: String): File =
        File(dir(context), keyOf(title, artist) + ".jpg")

    private fun missFile(context: Context, title: String, artist: String): File =
        File(dir(context), keyOf(title, artist) + ".miss")

    /** 取得が要るかどうか（キャッシュが無く、未発見マーカーも無い。全体更新時はマーカーを無視する） */
    fun thumbnailNeedsFetch(context: Context, title: String, artist: String, force: Boolean = false): Boolean {
        if (title.isBlank()) return false
        if (cacheFile(context, title, artist).exists()) return false
        return force || !missFile(context, title, artist).exists()
    }

    /** キャッシュ済みのサムネイルを読む（無ければ null） */
    fun loadCached(context: Context, title: String, artist: String): Bitmap? = try {
        val f = cacheFile(context, title, artist)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    } catch (e: Exception) {
        null
    }

    /**
     * サムネイルを取得してキャッシュする。成功したら true。
     * 検索が正常に終わって見つからなかった場合だけ .miss を置く（通信失敗時は次回また試す）。
     */
    suspend fun fetchThumbnail(context: Context, title: String, artist: String): Boolean {
        if (title.isBlank()) return false
        val videoId = try {
            findVideoId(title, artist)
        } catch (e: Exception) {
            // 通信失敗時は .miss を置かず、次回の先行キャッシュでまた試す
            return false
        }
        if (videoId == null) {
            // findVideoId は「検索できたが見つからない」ときだけ null を返し、通信失敗時は例外にする
            writeMiss(context, title, artist)
            return false
        }
        val bmp = downloadThumbnail(videoId)
        if (bmp == null) {
            writeMiss(context, title, artist)
            return false
        }
        return try {
            FileOutputStream(cacheFile(context, title, artist)).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            missFile(context, title, artist).delete()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun writeMiss(context: Context, title: String, artist: String) {
        try {
            missFile(context, title, artist).writeText(System.currentTimeMillis().toString())
        } catch (e: Exception) {
            // マーカーが書けなくても致命的ではない
        }
    }

    private fun normalize(s: String): String =
        s.lowercase().filter { !it.isWhitespace() && it !in "・･/／+＋&＆×,、.。'’\"\"()（）【】" }

    /** MusicBrainz で動画 ID を探す。通信に失敗したら例外（呼び出し側で .miss を置かない判断に使う） */
    private suspend fun findVideoId(title: String, artist: String): String? {
        val escaped = title.replace("\\", "\\\\").replace("\"", "\\\"")
        val query = URLEncoder.encode("recording:\"$escaped\"", "UTF-8")
        val searchJson = httpGetText("$MB_BASE/recording/?query=$query&fmt=json&limit=10")
            ?: throw IllegalStateException("musicbrainz search failed")
        val recordings = JSONObject(searchJson).optJSONArray("recordings") ?: return null
        val artistParts = splitArtists(artist).map { normalize(it) }.filter { it.isNotEmpty() }
        val candidates = mutableListOf<String>()
        for (i in 0 until recordings.length()) {
            val rec = recordings.optJSONObject(i) ?: continue
            val credit = rec.optJSONArray("artist-credit") ?: continue
            val names = StringBuilder()
            for (j in 0 until credit.length()) {
                names.append(credit.optJSONObject(j)?.optString("name") ?: "")
            }
            val creditNorm = normalize(names.toString())
            val matched = creditNorm.isNotEmpty() && artistParts.any { part -> creditNorm.contains(part) || part.contains(creditNorm) }
            if (matched) {
                rec.optString("id").takeIf { it.isNotEmpty() }?.let { candidates.add(it) }
            }
        }
        var anyLookupOk = false
        for (mbid in candidates.take(2)) {
            delay(1100)
            val detailJson = httpGetText("$MB_BASE/recording/$mbid?inc=url-rels&fmt=json") ?: continue
            anyLookupOk = true
            val relations = JSONObject(detailJson).optJSONArray("relations") ?: continue
            for (i in 0 until relations.length()) {
                val url = relations.optJSONObject(i)?.optJSONObject("url")?.optString("resource") ?: continue
                extractVideoId(url)?.let { return it }
            }
        }
        if (candidates.isNotEmpty() && !anyLookupOk) throw IllegalStateException("musicbrainz lookup failed")
        return null
    }

    private fun extractVideoId(url: String): String? {
        val watchIdx = url.indexOf("watch?v=")
        if ((url.contains("youtube.com") || url.contains("youtube-nocookie.com")) && watchIdx >= 0) {
            val rest = url.substring(watchIdx + "watch?v=".length)
            return rest.takeWhile { it != '&' && it != '#' && it != '?' }.takeIf { it.isNotEmpty() }
        }
        val shortIdx = url.indexOf("youtu.be/")
        if (shortIdx >= 0) {
            val rest = url.substring(shortIdx + "youtu.be/".length)
            return rest.takeWhile { it != '&' && it != '#' && it != '?' && it != '/' }.takeIf { it.isNotEmpty() }
        }
        val embedIdx = url.indexOf("youtube.com/embed/")
        if (embedIdx >= 0) {
            val rest = url.substring(embedIdx + "youtube.com/embed/".length)
            return rest.takeWhile { it != '&' && it != '#' && it != '?' && it != '/' }.takeIf { it.isNotEmpty() }
        }
        return null
    }

    /** maxresdefault を取り、実画像でなければ（小さいプレースホルダ）hqdefault に切り替える */
    private fun downloadThumbnail(videoId: String): Bitmap? {
        val maxBytes = httpGetBytes("https://i.ytimg.com/vi/$videoId/maxresdefault.jpg")
        val maxBmp = maxBytes?.let { try { BitmapFactory.decodeByteArray(it, 0, it.size) } catch (e: Exception) { null } }
        if (maxBmp != null && maxBmp.width >= 320) return maxBmp
        val hqBytes = httpGetBytes("https://i.ytimg.com/vi/$videoId/hqdefault.jpg") ?: return maxBmp
        return try { BitmapFactory.decodeByteArray(hqBytes, 0, hqBytes.size) } catch (e: Exception) { null } ?: maxBmp
    }

    private fun httpGetText(urlString: String): String? {
        val bytes = httpGetBytes(urlString) ?: return null
        return try { String(bytes, Charsets.UTF_8) } catch (e: Exception) { null }
    }

    private fun httpGetBytes(urlString: String): ByteArray? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(urlString).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.use { it.readBytes() }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
