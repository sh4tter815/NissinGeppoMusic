package com.example.nissingeppomusic.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * アーティスト／アルバム情報の取得とキャッシュ（M289）。
 * 説明文は Wikipedia（日→英）の導入部テキスト → 初音ミクWiki。画像は VocaDB → Wikipedia
 * → Deezer → 無ければ null（M430）
 * （呼び出し側が従来のアートワークにフォールバックする）。
 * 画像と説明は filesDir/artist_info/ にディスクキャッシュする。
 * ハイライトが落ち着いた時の取得では Wikipedia を取り直し、画像も取り直して
 * キャッシュと異なれば差し替える。先行取得（prefetch）では画像が無い時だけ取る。
 */
object ArtistInfoManager {

    data class Info(val image: Bitmap?, val description: String?, val fetchedAt: Long? = null, val fromCache: Boolean = false, val descSource: String? = null)

    private const val MAX_IMAGE_PX = 1000

    private fun cacheDir(context: Context): File = File(context.filesDir, "artist_info").apply { mkdirs() }

    private fun keyOf(raw: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun metaFile(context: Context, key: String) = File(cacheDir(context), "$key.json")
    private fun imageFile(context: Context, key: String) = File(cacheDir(context), "$key.jpg")

    // --- HTTP（LyricsManager と同じ流儀） ---

    private fun httpGetJson(urlString: String): JSONObject? {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", "NissinGeppoMusic (personal launcher)")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                JSONObject(body)
            }
        } catch (e: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun httpGetBytes(urlString: String): ByteArray? {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", "NissinGeppoMusic (personal launcher)")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                connection.inputStream.use { it.readBytes() }
            }
        } catch (e: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /** Wikipedia の記事サマリ（画像URLと導入部）。記事が無い・両方空なら null */
    /** Wikipedia の要約（画像URL・説明文・リダイレクト解決後の正式タイトル） */
    private data class WikiSummary(val imageUrl: String?, val text: String?, val title: String?)

    private fun wikiSummary(lang: String, title: String): WikiSummary? {
        val enc = URLEncoder.encode(title, "UTF-8")
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&format=json&redirects=1" +
            "&prop=pageimages%7Cextracts&exintro=1&explaintext=1&pithumbsize=1000&titles=$enc"
        val json = httpGetJson(url) ?: return null
        val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return null
        val keys = pages.keys()
        if (!keys.hasNext()) return null
        val page = pages.optJSONObject(keys.next()) ?: return null
        if (page.has("missing")) return null
        val img = page.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.isNotBlank() }
        val ext = page.optString("extract")?.takeIf { it.isNotBlank() }
        if (img == null && ext == null) return null
        // redirects=1 で引いているので、title は別名から飛んだ先の正式な記事名になる（M352）
        val canonical = page.optString("title")?.takeIf { it.isNotBlank() }
        return WikiSummary(img, ext, canonical)
    }

    /** Deezer のアーティスト画像URL（キー不要・画像のみ） */
    private fun deezerImageUrl(name: String): String? {
        val enc = URLEncoder.encode(name, "UTF-8")
        val json = httpGetJson("https://api.deezer.com/search/artist?q=$enc") ?: return null
        val arr = json.optJSONArray("data") ?: return null
        // 名前が完全一致する候補だけを採用する（同名別人や別アーティストの画像を掴まないため、M340）
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (!item.optString("name").trim().equals(name.trim(), ignoreCase = true)) continue
            val url = item.optString("picture_xl").takeIf { it.isNotBlank() }
                ?: item.optString("picture_big").takeIf { it.isNotBlank() }
            if (url != null) return url
        }
        return null
    }

    // --- キャッシュ読み書き ---

    // ---------------- メタ情報（M399: リレーショナルDBの artists / albums テーブルが正本） ----------------

    @Volatile
    private var metaMigrated = false

    private fun libraryDb(context: Context): LibraryDatabase = LibraryDatabase(context.applicationContext)

    /** DBの1件分を、従来のメタJSONと同じ形に組み立てる（呼び出し側の読み方を変えないため） */
    private fun metaJson(meta: LibraryDatabase.InfoMeta?): JSONObject? {
        if (meta == null) return null
        val json = JSONObject()
        json.put("desc", meta.desc)
        if (meta.descSource.isNotBlank()) json.put("descSource", meta.descSource)
        json.put("imageUrl", meta.imageUrl)
        if (meta.imageManual) json.put("imageManual", true)
        val at = maxOf(meta.descFetchedAt, meta.imageFetchedAt)
        if (at > 0) json.put("fetchedAt", at)
        return json
    }

    private fun readArtistMeta(context: Context, name: String): JSONObject? {
        ensureMetaMigrated(context)
        return try { metaJson(libraryDb(context).readArtistInfo(name)) } catch (e: Exception) { null }
    }

    private fun readAlbumMeta(context: Context, album: String, artist: String): JSONObject? {
        ensureMetaMigrated(context)
        return try { metaJson(libraryDb(context).readAlbumInfo(album, artist)) } catch (e: Exception) { null }
    }

    private fun writeArtistMeta(context: Context, name: String, desc: String?, imageUrl: String?, preserveFetchedAt: Boolean = false, descSource: String? = null) {
        try {
            ensureMetaMigrated(context)
            val db = libraryDb(context)
            val prev = db.readArtistInfo(name)
            val now = System.currentTimeMillis()
            // 取得日時（M355）。新しい取得でない書き直しでは、元の日時を引き継ぐ
            val prevAt = maxOf(prev?.descFetchedAt ?: 0L, prev?.imageFetchedAt ?: 0L).takeIf { it > 0 }
            val at = if (preserveFetchedAt && prevAt != null) prevAt else now
            // 説明が未指定なら既存の説明を消さない（M431）。引用元は、明示があればそれを、
            // 説明が変わっていなければ既存を、変わったのに不明なら付けない
            val finalDesc = desc ?: prev?.desc?.takeIf { it.isNotBlank() }
            val finalSource = when {
                descSource != null -> descSource
                desc == null || desc == prev?.desc -> prev?.descSource ?: ""
                else -> ""
            }
            db.writeArtistInfo(
                name,
                LibraryDatabase.InfoMeta(
                    desc = finalDesc ?: "",
                    imageUrl = imageUrl ?: "",
                    // 手動で選んだ画像の印は引き継ぐ（M340）
                    imageManual = prev?.imageManual == true,
                    descFetchedAt = at,
                    imageFetchedAt = at,
                    descSource = finalSource
                ),
                imagePath = imageFile(context, keyOf("artist|$name")).takeIf { it.exists() }?.absolutePath
            )
        } catch (e: Exception) {
            // キャッシュ保存の失敗は無視する
        }
    }

    private fun writeAlbumMeta(context: Context, album: String, artist: String, desc: String?, imageUrl: String?, preserveFetchedAt: Boolean = false) {
        try {
            ensureMetaMigrated(context)
            val db = libraryDb(context)
            val prev = db.readAlbumInfo(album, artist)
            val now = System.currentTimeMillis()
            val prevAt = maxOf(prev?.descFetchedAt ?: 0L, prev?.imageFetchedAt ?: 0L).takeIf { it > 0 }
            val at = if (preserveFetchedAt && prevAt != null) prevAt else now
            db.writeAlbumInfo(
                album, artist,
                LibraryDatabase.InfoMeta(
                    desc = desc ?: "",
                    imageUrl = imageUrl ?: "",
                    imageManual = prev?.imageManual == true,
                    descFetchedAt = at,
                    imageFetchedAt = at,
                    descSource = prev?.descSource ?: ""
                ),
                imagePath = imageFile(context, keyOf("album|$album|$artist")).takeIf { it.exists() }?.absolutePath
            )
        } catch (e: Exception) {
            // キャッシュ保存の失敗は無視する
        }
    }

    /**
     * 旧メタファイル（artist_info/<キー>.json）からDBへの移行（M399、初回だけ）。
     * キー（MD5）から名前は逆算できないので、DBに登録済みの名前からキーを計算して照合する。
     * 移行後も旧ファイルは安全網として残し、画像ファイルは今まで通り使う。
     */
    private fun ensureMetaMigrated(context: Context) {
        if (metaMigrated) return
        synchronized(this) {
            if (metaMigrated) return
            try {
                val db = libraryDb(context)
                if (db.getMetaValue("artist_meta_migrated") == "1") {
                    metaMigrated = true
                    return
                }
                for (name in db.artistNames()) {
                    val key = keyOf("artist|$name")
                    val f = metaFile(context, key)
                    if (!f.exists()) continue
                    val json = try { JSONObject(f.readText(Charsets.UTF_8)) } catch (e: Exception) { null } ?: continue
                    val at = json.optLong("fetchedAt").takeIf { it > 0 } ?: f.lastModified()
                    db.writeArtistInfo(
                        name,
                        LibraryDatabase.InfoMeta(
                            desc = json.optString("desc") ?: "",
                            imageUrl = json.optString("imageUrl") ?: "",
                            imageManual = json.optBoolean("imageManual"),
                            descFetchedAt = at,
                            imageFetchedAt = at
                        ),
                        imagePath = imageFile(context, key).takeIf { it.exists() }?.absolutePath
                    )
                }
                for ((album, artist) in db.albumPairs()) {
                    val key = keyOf("album|$album|$artist")
                    val f = metaFile(context, key)
                    if (!f.exists()) continue
                    val json = try { JSONObject(f.readText(Charsets.UTF_8)) } catch (e: Exception) { null } ?: continue
                    val at = json.optLong("fetchedAt").takeIf { it > 0 } ?: f.lastModified()
                    db.writeAlbumInfo(
                        album, artist,
                        LibraryDatabase.InfoMeta(
                            desc = json.optString("desc") ?: "",
                            imageUrl = json.optString("imageUrl") ?: "",
                            imageManual = json.optBoolean("imageManual"),
                            descFetchedAt = at,
                            imageFetchedAt = at
                        ),
                        imagePath = imageFile(context, key).takeIf { it.exists() }?.absolutePath
                    )
                }
                db.setMetaValue("artist_meta_migrated", "1")
            } catch (e: Exception) {
                // 移行に失敗したら次回また試す
            }
            metaMigrated = true
        }
    }

    /** メタに記録された取得日時。記録が無い古いキャッシュはファイルの更新日時で代用する（M355） */
    private fun metaFetchedAt(context: Context, key: String, meta: JSONObject?): Long? {
        val recorded = meta?.optLong("fetchedAt")?.takeIf { it > 0 }
        if (recorded != null) return recorded
        val f = metaFile(context, key)
        return try { if (f.exists()) f.lastModified().takeIf { it > 0 } else null } catch (e: Exception) { null }
    }

    private fun decodeDownsampled(bytes: ByteArray): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > MAX_IMAGE_PX || bounds.outHeight / sample > MAX_IMAGE_PX) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } catch (e: Exception) {
        null
    }

    // 情報画像のデコード済みキャッシュ（M377）: 同じファイル（同じ更新時刻）は同じ Bitmap を返す。
    // 毎回デコードし直すと、状態へ代入するたびに「変化」になって再描画・再実行のループになる
    private val infoImageCache = object : LinkedHashMap<String, Pair<Long, Bitmap>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, Bitmap>>?): Boolean = size > 32
    }

    private fun readCachedImage(context: Context, key: String): Bitmap? = try {
        val f = imageFile(context, key)
        if (!f.exists()) {
            null
        } else {
            val mtime = f.lastModified()
            val hit = synchronized(infoImageCache) { infoImageCache[key] }
            if (hit != null && hit.first == mtime) {
                hit.second
            } else {
                val bmp = decodeDownsampled(f.readBytes())
                if (bmp != null) synchronized(infoImageCache) { infoImageCache[key] = mtime to bmp }
                bmp
            }
        }
    } catch (e: Exception) {
        null
    }

    private fun bytesHash(bytes: ByteArray): String =
        MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }

    // アーティスト画像の版数（M487）: キャッシュ画像が差し替わったら増やす。
    // クレジット欄などのアイコンが、読み込み済みの古い画像を掴んだままにならないようにするため
    var artistImageVersion by androidx.compose.runtime.mutableStateOf(0)
        private set

    // 円盤アイコン用の小さな画像キャッシュ（M334。最大64件、LRU）
    private val discImageCache = object : LinkedHashMap<String, Bitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 64
    }

    /** 取得済みのアーティスト画像（円盤アイコン用に縮小して返す、M334）。未取得なら null */
    fun cachedArtistImage(context: Context, name: String): Bitmap? {
        if (name.isBlank()) return null
        synchronized(discImageCache) { discImageCache[name]?.let { return it } }
        val f = imageFile(context, keyOf("artist|$name"))
        if (!f.exists()) return null
        val bmp = try {
            val bytes = f.readBytes()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            var w = bounds.outWidth
            var h = bounds.outHeight
            while (w / 2 >= 288 && h / 2 >= 288) {
                w /= 2
                h /= 2
                sample *= 2
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (e: Exception) {
            null
        }
        if (bmp != null) synchronized(discImageCache) { discImageCache[name] = bmp }
        return bmp
    }

    /**
     * アーティスト情報。Wikipedia を取り直し、画像も取り直してキャッシュと異なれば差し替える。
     * ネットワークが使えない時はキャッシュを返す。
     */
    /**
     * 先行キャッシュ用（M349）: 0=未取得 / 1=一部のみ（説明か画像のどちらかが欠けている） / 2=揃っている。
     * 「画像を使わない」と手動で外したアーティストは、画像なしでも揃っている扱いにする。
     */
    fun artistInfoCompleteness(context: Context, name: String): Int {
        if (name.isBlank()) return 0
        val key = keyOf("artist|$name")
        val meta = readArtistMeta(context, name) ?: return 0
        val hasDesc = !meta.optString("desc").isNullOrBlank()
        val imageSatisfied = imageFile(context, key).exists() ||
            (meta.optBoolean("imageManual") && meta.optString("imageUrl").isNullOrBlank())
        return if (hasDesc && imageSatisfied) 2 else if (hasDesc || imageSatisfied) 1 else 0
    }

    /** キャッシュ済みのアーティスト情報（ネットワークに出ない。スクロール中の即反映用、M353） */
    fun cachedArtistInfo(context: Context, name: String): Info? {
        if (name.isBlank()) return null
        val key = keyOf("artist|$name")
        val meta = readArtistMeta(context, name) ?: return null
        val desc = meta.optString("desc")?.takeIf { it.isNotBlank() }
        val image = readCachedImage(context, key)
        return if (desc == null && image == null) null else Info(image, desc, metaFetchedAt(context, key, meta), fromCache = true, descSource = meta.optString("descSource")?.takeIf { it.isNotBlank() })
    }

    /** アーティスト画像ファイルの更新時刻（M379: 一覧キャッシュの鮮度判定用。無ければ0） */
    fun artistImageStamp(context: Context, name: String): Long {
        val f = imageFile(context, keyOf("artist|$name"))
        return if (f.exists()) f.lastModified() else 0L
    }

    /** キャッシュ済みのアルバム情報（ネットワークに出ない。M353） */
    fun cachedAlbumInfo(context: Context, album: String, artist: String): Info? {
        if (album.isBlank()) return null
        val albumKey = keyOf("album|$album|$artist")
        val albumMeta = readAlbumMeta(context, album, artist)
        var desc = albumMeta?.optString("desc")?.takeIf { it.isNotBlank() }
        var at = metaFetchedAt(context, albumKey, albumMeta)
        if (desc == null && artist.isNotBlank()) {
            val artistKey = keyOf("artist|$artist")
            val artistMeta = readArtistMeta(context, artist)
            desc = artistMeta?.optString("desc")?.takeIf { it.isNotBlank() }
            if (desc != null) at = metaFetchedAt(context, artistKey, artistMeta)
        }
        return if (desc == null) null else Info(null, desc, at, fromCache = true)
    }

    /**
     * Wikipedia の説明文の書き出し「名前（よみ、…）」から読み仮名を取り出し、
     * 手動の読み仮名が未登録の場合だけ自動登録する（M371）。
     * 記事の主語が本人でない場合（別記事を引いた場合）は登録しない。
     */
    /** 説明文の翻訳（M486）: 段落ごとに分けて翻訳し、つなぎ直す。1つでも失敗したら全体を諦めて null */
    private fun translateDescription(text: String): String? {
        val chunks = mutableListOf<String>()
        for (para in text.split("\n")) {
            var rest = para
            while (rest.length > 1500) {
                chunks.add(rest.substring(0, 1500))
                rest = rest.substring(1500)
            }
            chunks.add(rest)
        }
        val out = StringBuilder()
        for ((i, c) in chunks.withIndex()) {
            if (i > 0) out.append("\n")
            if (c.isBlank()) continue
            val t = LyricsManager.translatePlainText(c) ?: return null
            out.append(t)
        }
        return out.toString()
    }

    private fun autoRegisterYomi(context: Context, name: String, wikiText: String) {
        try {
            val head = wikiText.take(80)
            val open = head.indexOf('（')
            if (open < 0) return
            val close = head.indexOf('）', open)
            if (close < 0) return
            val before = head.substring(0, open).replace(" ", "").replace("　", "")
            if (!before.contains(name.replace(" ", "").replace("　", ""))) return
            val token = head.substring(open + 1, close).split('、', ',').firstOrNull()?.replace(" ", "")?.replace("　", "") ?: return
            if (token.isEmpty() || !token.all { it in 'ぁ'..'ヶ' || it == 'ー' || it == '・' }) return
            val yomi = token.map { ch -> if (ch in 'ァ'..'ヶ') (ch.code - 0x60).toChar() else ch }.joinToString("")
            val apm = AppPreferenceManager(context)
            val key = "artist::$name"
            if (apm.getYomiMap()[key].isNullOrBlank()) apm.setYomi(key, yomi)
        } catch (e: Exception) {
            // 読み仮名の自動登録の失敗は、本体の取得に影響させない
        }
    }

    /**
     * Wikipedia の書き出し「名前（よみ、…）」から読み仮名を取り出す（M405）。
     * 曲名・アルバム名の推定にも使う。取れなければ null
     */
    fun wikipediaYomi(name: String): String? {
        val text = wikiSummary("ja", name)?.text ?: return null
        return try {
            val head = text.take(80)
            val open = head.indexOf('（')
            if (open < 0) return null
            val close = head.indexOf('）', open)
            if (close < 0) return null
            val before = head.substring(0, open).replace(" ", "").replace("　", "")
            if (!before.contains(name.replace(" ", "").replace("　", ""))) return null
            val token = head.substring(open + 1, close).split('、', ',').firstOrNull()?.replace(" ", "")?.replace("　", "") ?: return null
            if (token.isEmpty() || !token.all { it in 'ぁ'..'ヶ' || it == 'ー' || it == '・' }) return null
            token.map { ch -> if (ch in 'ァ'..'ヶ') (ch.code - 0x60).toChar() else ch }.joinToString("")
        } catch (e: Exception) {
            null
        }
    }

    /** 説明文の候補（M488）: 出典ラベルと本文 */
    data class DescCandidate(val source: String, val text: String)

    /** 説明文の候補を全ソースから集める（M488）: VocaDB → 初音ミクWiki → Wikipedia（日→英） */
    suspend fun fetchArtistDescriptionCandidates(context: Context, name: String): List<DescCandidate> = withContext(Dispatchers.IO) {
        val out = mutableListOf<DescCandidate>()
        fun add(source: String, text: String?) {
            val t = text?.trim()?.takeIf { it.isNotBlank() } ?: return
            if (out.any { it.text == t }) return
            out += DescCandidate(source, t)
        }
        val vocaText = try { VocaDbManager.fetchArtistDescription(name) } catch (e: Exception) { null }
        add("VocaDB", vocaText)
        // VocaDBの説明が日本語でなければ、翻訳した文も候補として出す（M495）
        val vt = vocaText?.trim()?.takeIf { it.isNotBlank() }
        if (vt != null && vt.none { it in '\u3040'..'\u30FF' }) {
            val translated = try { translateDescription(vt) } catch (e: Exception) { null }
            if (!translated.isNullOrBlank()) add("VocaDB（日本語訳）", translated)
        }
        try { add("初音ミクWiki", mikuWikiDescription(name)) } catch (e: Exception) { }
        val ja = try { wikiSummary("ja", name) } catch (e: Exception) { null }
        add("Wikipedia", ja?.text)
        val en = try { wikiSummary("en", name) } catch (e: Exception) { null }
        if (en?.text != null && en.text != ja?.text) add("Wikipedia（英語）", en.text)
        out
    }

    /**
     * 説明文を手動で選んで保存する（M488）。日本語でない文は翻訳してから保存する（M486と同じ方針）。
     * 保存した最終テキストを返す（失敗したら null）。手動の印を付けるので、以後の自動取得では上書きされない
     */
    suspend fun setArtistDescriptionManually(context: Context, name: String, text: String, source: String): String? = withContext(Dispatchers.IO) {
        var finalText = text
        if (finalText.none { it in '\u3040'..'\u30FF' }) {
            val translated = try { translateDescription(finalText) } catch (e: Exception) { null }
            if (!translated.isNullOrBlank()) finalText = translated
        }
        val prevImageUrl = try {
            libraryDb(context).readArtistInfo(name)?.imageUrl?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
        writeArtistMeta(context, name, finalText, prevImageUrl, preserveFetchedAt = false, descSource = source)
        try { AppPreferenceManager(context).setManualDescArtist(name, true) } catch (e: Exception) { }
        finalText
    }

    /** 説明文の手動選択をやめて自動選択に戻す（M488） */
    fun clearArtistDescriptionManual(context: Context, name: String) {
        try { AppPreferenceManager(context).setManualDescArtist(name, false) } catch (e: Exception) { }
    }

    suspend fun fetchArtistInfo(context: Context, name: String): Info? = withContext(Dispatchers.IO) {
        if (name.isBlank()) return@withContext null
        val key = keyOf("artist|$name")
        val meta = readArtistMeta(context, name)
        var desc = meta?.optString("desc")?.takeIf { it.isNotBlank() }
        var descSource = meta?.optString("descSource")?.takeIf { it.isNotBlank() }
        var imageUrl = meta?.optString("imageUrl")?.takeIf { it.isNotBlank() }
        var image = readCachedImage(context, key)

        // モバイルデータ制限（M348）: 制限中は取り直さず、キャッシュだけを返す
        if (!NetworkGate.allowAuto(context)) {
            return@withContext if (desc == null && image == null) null else Info(image, desc, metaFetchedAt(context, key, meta), fromCache = true, descSource = descSource)
        }

        var fresh = false
        // 説明の取得順（M431）: VocaDB → 初音ミクWiki（atwiki、M336）→ Wikipedia。
        // 取れた順に採用し、引用元も一緒に記録する。どれも取れなければキャッシュの説明を使う
        // 説明文を手動で選んだアーティストは、自動取得で上書きしない（M488）
        val descManual = try { AppPreferenceManager(context).isManualDescArtist(name) } catch (e: Exception) { false }
        val vocaDesc = if (descManual) null else try {
            VocaDbManager.fetchArtistDescription(name)
        } catch (e: Exception) {
            null
        }
        val wikiJa = wikiSummary("ja", name)
        val wiki = wikiJa ?: wikiSummary("en", name)
        // 説明の自動適用の順（M495）: VocaDB日本語 → VocaDB英語（日本語訳） → 初音ミクWiki／
        // Wikipedia日本語 → Wikipedia英語（日本語訳）。手動で選んだ説明は上書きしない（M488）
        fun hasKana(t: String) = t.any { it in '\u3040'..'\u30FF' }
        if (!descManual && vocaDesc != null && hasKana(vocaDesc)) {
            desc = vocaDesc
            descSource = "VocaDB"
            fresh = true
        }
        if (!descManual && !fresh && vocaDesc != null) {
            val translated = try { translateDescription(vocaDesc) } catch (e: Exception) { null }
            if (!translated.isNullOrBlank()) {
                desc = translated
                descSource = "VocaDB（日本語訳）"
                fresh = true
            }
        }
        if (!descManual && !fresh) {
            val mikuDesc = try { mikuWikiDescription(name) } catch (e: Exception) { null }
            when {
                mikuDesc != null -> {
                    desc = mikuDesc
                    descSource = "初音ミクWiki"
                    fresh = true
                }
                wiki?.text != null && wikiJa != null -> {
                    desc = wiki.text
                    descSource = "Wikipedia"
                    fresh = true
                }
                wiki?.text != null -> {
                    val translated = if (hasKana(wiki.text)) null else try { translateDescription(wiki.text) } catch (e: Exception) { null }
                    if (!translated.isNullOrBlank()) {
                        desc = translated
                        descSource = "Wikipedia（日本語訳）"
                    } else {
                        desc = wiki.text
                        descSource = "Wikipedia"
                    }
                    fresh = true
                }
                vocaDesc != null -> {
                    // 最後の手段: VocaDBの原文（翻訳できなかった場合）
                    desc = vocaDesc
                    descSource = "VocaDB"
                    fresh = true
                }
            }
        }
        // Wikipedia の書き出しに読み仮名があれば、未登録の場合だけ自動で登録する（M371）
        wikiJa?.text?.let { autoRegisterYomi(context, name, it) }
        // 手動で画像を選んだ／外したアーティストは、自動の画像選びで上書きしない（M340）
        if (meta?.optBoolean("imageManual") == true) {
            imageUrl = meta.optString("imageUrl").takeIf { it.isNotBlank() }
            if (imageUrl == null) image = null
        } else {
            // ボカロPは VocaDB のアーティスト画像を優先する（M426）
            imageUrl = try {
                VocaDbManager.fetchArtistImageUrl(name)
            } catch (e: Exception) {
                null
            }
            if (imageUrl == null && wiki?.imageUrl != null) imageUrl = wiki.imageUrl
            if (imageUrl == null) imageUrl = deezerImageUrl(name)
            if (imageUrl == null) {
                // 別名義の受け皿: Wikipedia の正式タイトル（日→英の順）でも Deezer を引き直す（M352）
                var aliasHit = deezerImageUrlTryingAliases(name, listOf(wiki?.title))
                if (aliasHit == null && wikiJa != null) {
                    aliasHit = deezerImageUrlTryingAliases(name, listOf(wikiSummary("en", name)?.title))
                }
                imageUrl = aliasHit
            }
        }

        if (imageUrl != null) {
            // 画像を取り直し、キャッシュと異なれば差し替える
            val bytes = httpGetBytes(imageUrl)
            if (bytes != null) {
                val bmp = decodeDownsampled(bytes)
                if (bmp != null) {
                    fresh = true
                    val cacheFile = imageFile(context, key)
                    val cachedHash = try {
                        if (cacheFile.exists()) bytesHash(cacheFile.readBytes()) else null
                    } catch (e: Exception) {
                        null
                    }
                    if (cachedHash != bytesHash(bytes)) {
                        try {
                            cacheFile.writeBytes(bytes)
                        } catch (e: Exception) {
                            // 保存失敗時はメモリ上の画像だけ使う
                        }
                        synchronized(discImageCache) { discImageCache.remove(name) }
                        artistImageVersion++
                    }
                    image = bmp
                }
            }
        }
        if (desc != null || imageUrl != null) writeArtistMeta(context, name, desc, imageUrl, preserveFetchedAt = !fresh, descSource = descSource)
        if (desc == null && image == null) null
        else if (fresh) Info(image, desc, descSource = descSource)
        else Info(image, desc, metaFetchedAt(context, key, meta), fromCache = true, descSource = descSource)
    }

    /**
     * Deezer 画像を別名で引き直す（M352）。Wikipedia の正式タイトルなどを順に試す。
     * 例: ぽわぽわP では取れなくても、椎名もた／Shiina Mota なら取れる場合の受け皿。
     * 完全一致の採用条件は deezerImageUrl と同じ。
     */
    private fun deezerImageUrlTryingAliases(name: String, aliases: List<String?>): String? {
        for (alias in aliases) {
            val a = alias?.takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) } ?: continue
            deezerImageUrl(a)?.let { return it }
        }
        return null
    }

    /** 画像の候補（Deezer の検索結果。アーティスト名と画像URL、M340） */
    data class ImageCandidate(val name: String, val imageUrl: String)

    /**
     * アーティスト画像の候補を検索する（M340。ポップアップの手動選択用）。
     * 並びは自動取得と同じ VocaDB → Wikipedia → Deezer（M431）。
     * M432: 取れた段階ごとに onUpdate へ途中結果を渡し、「取得中」のまま固まらないようにする
     */
    suspend fun fetchImageCandidates(name: String, context: Context, onUpdate: ((List<ImageCandidate>) -> Unit)? = null): List<ImageCandidate> = withContext(Dispatchers.IO) {
        if (name.isBlank()) return@withContext emptyList()
        // 手動の候補取得はモバイルデータ制限の確認対象（M348）
        if (!NetworkGate.confirmIfNeeded(context)) return@withContext emptyList()
        val out = mutableListOf<ImageCandidate>()
        val seenUrls = mutableSetOf<String>()
        // ボカロPは VocaDB の画像も候補の先頭に出す（M426）
        try {
            VocaDbManager.fetchArtistImageUrl(name)?.let { url ->
                if (seenUrls.add(url)) out.add(ImageCandidate("VocaDB", url))
            }
        } catch (e: Exception) {
            // 候補が1つ減るだけなので続行する
        }
        onUpdate?.invoke(out.toList())
        // Wikipedia の画像も候補に出す（M431）
        try {
            val wiki = wikiSummary("ja", name) ?: wikiSummary("en", name)
            wiki?.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
                if (seenUrls.add(url)) out.add(ImageCandidate("Wikipedia", url))
            }
        } catch (e: Exception) {
            // 候補が1つ減るだけなので続行する
        }
        onUpdate?.invoke(out.toList())
        val enc = URLEncoder.encode(name, "UTF-8")
        val json = httpGetJson("https://api.deezer.com/search/artist?q=$enc&limit=25") ?: return@withContext out
        val arr = json.optJSONArray("data") ?: return@withContext out
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val url = item.optString("picture_xl").takeIf { it.isNotBlank() }
                ?: item.optString("picture_big").takeIf { it.isNotBlank() }
                ?: continue
            if (!seenUrls.add(url)) continue
            out.add(ImageCandidate(item.optString("name"), url))
            if (out.size >= 25) break
        }
        onUpdate?.invoke(out.toList())
        out
    }

    /**
     * アーティスト画像を手動で固定する（M340）。imageUrl = null は「画像を使わない」。
     * 以後の自動取得では上書きされない。成功したら true。
     */
    suspend fun setArtistImage(context: Context, name: String, imageUrl: String?): Boolean = withContext(Dispatchers.IO) {
        if (name.isBlank()) return@withContext false
        val bytes = if (imageUrl != null) {
            if (!NetworkGate.confirmIfNeeded(context)) return@withContext false
            httpGetBytes(imageUrl) ?: return@withContext false
        } else null
        applyManualImage(context, name, imageUrl, bytes)
    }

    /** 端末の画像ファイルからアーティスト画像を固定する（M340） */
    suspend fun setArtistImageBytes(context: Context, name: String, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
        if (name.isBlank()) return@withContext false
        applyManualImage(context, name, null, bytes)
    }

    private fun applyManualImage(context: Context, name: String, imageUrl: String?, bytes: ByteArray?): Boolean {
        val key = keyOf("artist|$name")
        val cacheFile = imageFile(context, key)
        if (bytes != null) {
            if (decodeDownsampled(bytes) == null) return false
            try {
                cacheFile.writeBytes(bytes)
            } catch (e: Exception) {
                return false
            }
        } else {
            try {
                if (cacheFile.exists()) cacheFile.delete()
            } catch (e: Exception) {
                // 削除失敗時はメタ側の「画像なし」だけでも効かせる
            }
        }
        val oldMeta = readArtistMeta(context, name)
        try {
            val now = System.currentTimeMillis()
            libraryDb(context).writeArtistInfo(
                name,
                LibraryDatabase.InfoMeta(
                    desc = oldMeta?.optString("desc") ?: "",
                    imageUrl = imageUrl ?: "",
                    imageManual = true,
                    descFetchedAt = now,
                    imageFetchedAt = now,
                    descSource = oldMeta?.optString("descSource") ?: ""
                ),
                imagePath = cacheFile.takeIf { it.exists() }?.absolutePath ?: ""
            )
        } catch (e: Exception) {
            return false
        }
        synchronized(discImageCache) { discImageCache.remove(name) }
                        artistImageVersion++
        return true
    }

    /**
     * アルバム情報。画像はジャケット（呼び出し側のアートワーク）を使うため、説明だけを返す。
     * アルバム記事が無ければアーティストの説明で代用する。
     */
    suspend fun fetchAlbumInfo(context: Context, album: String, artist: String): Info? = withContext(Dispatchers.IO) {
        if (album.isBlank()) return@withContext null
        val key = keyOf("album|$album|$artist")
        val meta = readAlbumMeta(context, album, artist)
        var desc = meta?.optString("desc")?.takeIf { it.isNotBlank() }
        val netOk = NetworkGate.allowAuto(context)
        var fresh = false
        var cacheAt = metaFetchedAt(context, key, meta)
        val wiki = if (netOk) { wikiSummary("ja", album) ?: wikiSummary("en", album) } else null
        if (wiki?.text != null) {
            desc = wiki.text
            fresh = true
        }
        if (desc == null && artist.isNotBlank()) {
            val artistKey = keyOf("artist|$artist")
            val artistMeta = readArtistMeta(context, artist)
            desc = artistMeta?.optString("desc")?.takeIf { it.isNotBlank() }
            if (desc != null) cacheAt = metaFetchedAt(context, artistKey, artistMeta)
            if (desc == null) {
                val aw = if (netOk) { wikiSummary("ja", artist) ?: wikiSummary("en", artist) } else null
                if (aw?.text != null) {
                    desc = aw.text
                    fresh = true
                }
            }
        }
        if (desc != null) writeAlbumMeta(context, album, artist, desc, null, preserveFetchedAt = !fresh)
        if (desc == null) null
        else if (fresh) Info(null, desc)
        else Info(null, desc, cacheAt, fromCache = true)
    }

    // --- 先行取得（ライブラリ読み込み後、全アーティスト分を裏で貯める） ---

    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var prefetchStarted = false

    // ---- 初音ミクWiki（atwiki）フォールバック（M336） ----

    private fun httpGetText(urlString: String): String? {
        return try {
            val conn = URL(urlString).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("User-Agent", "NissinGeppoMusic")
            if (conn.responseCode != 200) {
                conn.disconnect()
                return null
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            text
        } catch (e: Exception) {
            null
        }
    }

    /** HTML をプレーンテキスト化する（ブロック要素の終わりで改行し、タグ除去＋実体参照を戻す） */
    private fun htmlToText(html: String): String {
        var t = html
        t = Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE).replace(t, "")
        t = Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE).replace(t, "")
        t = Regex("<br[^>]*>|</p>|</div>|</li>|</tr>|</h[1-6]>|</section>", RegexOption.IGNORE_CASE).replace(t, "\n")
        t = Regex("<[^>]+>").replace(t, "")
        t = t.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
        t = Regex("&#(\\d+);").replace(t) { m -> (m.groupValues[1].toIntOrNull() ?: 0).toChar().toString() }
        t = Regex("&#x([0-9a-fA-F]+);").replace(t) { m -> (m.groupValues[1].toIntOrNull(16) ?: 0).toChar().toString() }
        return t.lines().joinToString("\n") { it.trim() }
    }

    /**
     * 初音ミクWiki（w.atwiki.jp/hmiku）で作り手ページを探し、「特徴」欄を説明文として返す。
     * 検索結果からタイトルが名前と完全一致するページだけを採用し、同名の曲ページ等は拾わない。
     * 構造が変わって読めない場合は null（従来動作に戻る）。
     */
    private fun mikuWikiDescription(name: String): String? {
        if (name.isBlank()) return null
        val searchUrl = "https://w.atwiki.jp/hmiku/search?andor=and&keyword=" + URLEncoder.encode(name, "UTF-8")
        val searchHtml = httpGetText(searchUrl) ?: return null
        val anchorRegex = Regex(
            "<a[^>]+href=\"(https://w\\.atwiki\\.jp/hmiku/pages/\\d+\\.html|/hmiku/pages/\\d+\\.html)\"[^>]*>(.*?)</a>",
            RegexOption.DOT_MATCHES_ALL
        )
        var pageUrl: String? = null
        for (m in anchorRegex.findAll(searchHtml)) {
            val title = htmlToText(m.groupValues[2]).trim()
            if (title == name) {
                val href = m.groupValues[1]
                pageUrl = if (href.startsWith("http")) href else "https://w.atwiki.jp" + href
                break
            }
        }
        val url = pageUrl ?: return null
        val pageHtml = httpGetText(url) ?: return null
        val lines = htmlToText(pageHtml).split("\n").map { it.trim() }
        // 目次にも見出しが出るため、最後の出現（＝本文の見出し）を取る。
        // 「特徴」が基本だが、キャラページ等では「公式設定」「製品概要」しか無い場合がある（M495）
        var startIdx = -1
        for (h in listOf("特徴", "公式設定", "製品概要")) {
            val idx = lines.lastIndexOf(h)
            if (idx >= 0) {
                startIdx = idx
                break
            }
        }
        if (startIdx < 0) return null
        val stopHeads = setOf(
            "リンク", "曲", "CD", "動画", "コメント", "目次", "関連タグ内の更新履歴",
            "ミリオン達成状況", "ディスコグラフィ", "人物", "来歴", "関連項目", "外部リンク", "収録曲",
            "製品", "製品概要", "製品紹介", "公式設定", "公式デモ曲", "特徴"
        )
        val sb = StringBuilder()
        for (i in startIdx + 1 until lines.size) {
            val ln = lines[i]
            if (ln in stopHeads) break
            if (ln.isBlank()) continue
            if (sb.isNotEmpty()) sb.append("\n")
            sb.append(ln)
            if (sb.length > 500) break
        }
        val desc = sb.toString().trim().take(500)
        return desc.ifBlank { null }
    }

    fun prefetchArtistImages(context: Context, names: List<String>, onBatchDone: (() -> Unit)? = null) {
        synchronized(this) {
            if (prefetchStarted) return
            prefetchStarted = true
        }
        val appCtx = context.applicationContext
        prefetchScope.launch {
            var savedAny = false
            for (name in names.distinct()) {
                if (name.isBlank()) continue
                val key = keyOf("artist|$name")
                if (imageFile(appCtx, key).exists()) continue
                try {
                    val wiki = wikiSummary("ja", name) ?: wikiSummary("en", name)
                    // 画像は VocaDB → Wikipedia → Deezer の順（M430。先行キャッシュ経路にも優先順位を適用する）
                    var imageUrl = try {
                        VocaDbManager.fetchArtistImageUrl(name)
                    } catch (e: Exception) {
                        null
                    }
                    if (imageUrl == null) imageUrl = wiki?.imageUrl
                    if (imageUrl == null) imageUrl = deezerImageUrl(name)
                    if (imageUrl == null) imageUrl = deezerImageUrlTryingAliases(name, listOf(wiki?.title))
                    if (imageUrl != null) {
                        val bytes = httpGetBytes(imageUrl)
                        if (bytes != null && decodeDownsampled(bytes) != null) {
                            try {
                                imageFile(appCtx, key).writeBytes(bytes)
                                savedAny = true
                            } catch (e: Exception) {
                                // 保存失敗は無視する
                            }
                        }
                    }
                    if (wiki?.text != null || imageUrl != null) {
                        writeArtistMeta(appCtx, name, wiki?.text, imageUrl, descSource = if (wiki?.text != null) "Wikipedia" else null)
                    }
                } catch (e: Exception) {
                    // 1件の失敗で全体を止めない
                }
                delay(200)
            }
            // 新しく保存できた画像があれば、円盤アイコンへの反映を促す（M334）
            if (savedAny) onBatchDone?.invoke()
        }
    }
}
