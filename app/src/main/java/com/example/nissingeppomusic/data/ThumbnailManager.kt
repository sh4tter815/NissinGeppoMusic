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
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/**
* MVサムネイルの取得とキャッシュ（M359。M400で取得元と保存方式を再編。M414で順番を画質優先へ）。
*
* 背景モード「MVサムネ」（内部値 youtube）の画像を用意する。取得元の順番（M417）:
* 1. VocaDB（ボカロ専門DB。公式公開API・キー不要）で照合できた曲の登録PVから、
* YouTube（最大1280x720）またはニコニコを取る。
* 2. iTunes Search API（キー不要）で公式MVを検索し、照合できた候補のアートワーク（1200px）を取る（M509）。
* 3. MusicBrainz で曲名から recording を検索し、アーティスト名が一致する候補について
* url-rels（YouTube リンク）を見て動画 ID を得て、i.ytimg.com のサムネイルを保存する（最大1280x720）。
* 4. ニコニコ動画スナップショット検索API v2（キー不要・公式公開API）で曲名を検索し、
* まず説明文の YouTube リンクを横取りし、ダメならサムネイルを保存する。
* thumbnailUrl そのままだと 130x100 しかないため、.M 版（320x180）を取る（M416）。
* 照合できた動画ID（sm番号）はDBの nicoId 列にも残す。
* MusicBrainz は API キー不要だが 1リクエスト/秒の制限があるため、呼び出し間隔を空ける。
* 保存先は filesDir/thumbnails/<楽曲ID>.jpg（M400でID化。旧MD5キー分は移行して付け替える）。
* 見つからなかった曲はDBの thumbState=2＋thumbMissAt に記録し、30日後に再検索する。
* 音声ファイルには一切書き込まない。
*/
object ThumbnailManager {

private const val USER_AGENT = "NissinGeppoMusic (personal launcher)"
private const val MB_BASE = "https://musicbrainz.org/ws/2"
private const val NICO_SEARCH = "https://snapshot.search.nicovideo.jp/api/v2/snapshot/video/contents/search"
private const val VOCADB_BASE = "https://vocadb.net/api"

/** 取得結果（M400）: 見つけた／検索できたが無い／通信失敗で判断できない */
sealed class ThumbOutcome {
data class Found(val nicoId: String): ThumbOutcome()
object NotFound: ThumbOutcome()
object Error: ThumbOutcome()
}

// (曲名, アーティスト名) → 楽曲ID の解決メモ（DB引きは1回だけにする）
private val idCache = java.util.concurrent.ConcurrentHashMap<String, Long>()

private fun resolveId(context: Context, title: String, artist: String): Long? {
val key = title + "|" + artist
idCache[key]?.let { return it}
val id = try {
LibraryDatabase(context).findTrackId(title, artist, "")
} catch (e: Exception) {
null
}
if (id!= null) {
if (idCache.size > 4096) idCache.clear()
idCache[key] = id
}
return id
}

/** 手動でサムネイルを選び直した回数（M414。背景の再読み込みトリガーに使う） */
var thumbRevision by mutableStateOf(0)
private set

private fun keyOf(title: String, artist: String): String {
val raw = "v1|" + title.trim().lowercase() + "|" + artist.trim().lowercase()
val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
return digest.joinToString("") { "%02x".format(it)}
}

private fun dir(context: Context): File = File(context.filesDir, "thumbnails").apply { mkdirs()}

private fun idFile(context: Context, id: Long): File = File(dir(context), "$id.jpg")

private fun legacyCacheFile(context: Context, title: String, artist: String): File =
File(dir(context), keyOf(title, artist) + ".jpg")

private fun legacyMissFile(context: Context, title: String, artist: String): File =
File(dir(context), keyOf(title, artist) + ".miss")

/** ID化した保存先のファイル（存在確認用。CacheWarmupManager から使う） */
fun thumbFileForId(context: Context, id: Long): File = idFile(context, id)

/**
* 旧MD5キーのファイルを楽曲IDのファイルへ付け替える（M400の移行）。
* 未発見マーカーがあった場合はその記録時刻を返し、マーカーは消す（状態はDBへ移る）。
*/
fun migrateLegacyFile(context: Context, id: Long, title: String, artist: String): Long? {
val legacy = legacyCacheFile(context, title, artist)
val target = idFile(context, id)
if (legacy.exists() &&!target.exists()) {
try {
legacy.renameTo(target)
} catch (e: Exception) {
// 付け替え失敗時は旧ファイルが残るだけ（loadCached のフォールバックで読める）
}
}
val miss = legacyMissFile(context, title, artist)
if (miss.exists()) {
val ts = try {
miss.readText().trim().toLongOrNull()?: miss.lastModified()
} catch (e: Exception) {
miss.lastModified()
}
try {
miss.delete()
} catch (e: Exception) {
// 消せなくても移行自体は進める
}
return ts
}
return null
}

/** キャッシュ済みのサムネイルを読む（無ければ null）。IDのファイル優先、旧キーにもフォールバックする */
fun loadCached(context: Context, title: String, artist: String): Bitmap? {
resolveId(context, title, artist)?.let { id ->
decodeOrNull(idFile(context, id))?.let { return it}
}
return decodeOrNull(legacyCacheFile(context, title, artist))
}

private fun decodeOrNull(f: File): Bitmap? = try {
if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
} catch (e: Exception) {
null
}

/**
* サムネイルを取得する（背景表示からの呼び出し用）。成功したら true。
* 楽曲IDが引ける曲はDBの取得状態も更新する。
*/
suspend fun fetchThumbnail(context: Context, title: String, artist: String): Boolean {
if (title.isBlank()) return false
val id = resolveId(context, title, artist)
return if (id!= null) {
fetchThumbnailById(context, id, title, artist) is ThumbOutcome.Found
} else {
fetchThumbnailLegacy(context, title, artist)
}
}

/**
* 楽曲ID指定の取得（M400。M414で MusicBrainz→ニコニコ の画質優先へ変更）。結果をDBへ記録する。
* 検索が正常に終わって見つからなかった場合だけ未発見として記録する（通信失敗時は次回また試す）。
*/
suspend fun fetchThumbnailById(context: Context, id: Long, title: String, artist: String): ThumbOutcome {
if (title.isBlank()) return ThumbOutcome.Error
// アートワーク代用（thumbState=3）の曲は二度と拾い直さない（M416）
val currentState = try {
LibraryDatabase(context).readFetchState(id)?.first?.first
} catch (e: Exception) {
null
}
if (currentState == 3) return ThumbOutcome.NotFound
var searchCompleted = false
var nicoHint: Pair<String, String>? = null
// 1) VocaDB（M417）: ボカロ専門DBの登録PVから YouTube／ニコニコを引く
try {
val voca = findVocaDbPvs(title, artist)
searchCompleted = true
if (voca!= null) {
if (voca.nicoId.isNotEmpty() && voca.nicoThumbUrl.isNotEmpty()) {
nicoHint = voca.nicoId to voca.nicoThumbUrl
}
if (voca.youtubeId.isNotEmpty()) {
val bmp = downloadThumbnail(voca.youtubeId)
if (bmp!= null) {
saveFetchedThumb(context, id, bmp, voca.nicoId.ifEmpty { null })?.let { return it }
}
}
}
} catch (e: Exception) {
// 通信失敗時は未発見にせず、次へ進む
}
// 2) iTunes（M509）: 公式MVのアートワーク（1200px）
try {
val itunesUrl = findItunesMvArtwork(title, artist)
searchCompleted = true
if (itunesUrl != null) {
val bmp = downloadUrlImage(itunesUrl)
if (bmp != null) {
saveFetchedThumb(context, id, bmp, null)?.let { return it }
}
}
} catch (e: Exception) {
// 通信失敗時は未発見にせず、次へ進む
}
// 3) MusicBrainz → YouTube（高画質を優先。M414）
try {
val videoId = findVideoId(title, artist)
searchCompleted = true
if (videoId!= null) {
val bmp = downloadThumbnail(videoId)
if (bmp!= null) {
saveFetchedThumb(context, id, bmp, null)?.let { return it }
}
}
} catch (e: Exception) {
// 通信失敗時は未発見にせず、ニコニコへ進む
}
// 4) ニコニコ: 説明文の YouTube リンク横取り（M417）→ ダメなら .M 画像（M416）
try {
val hit = nicoHint?: findNicoVideo(title, artist)
searchCompleted = true
if (hit!= null) {
try {
val ytFromDesc = findYouTubeIdInNicoDescription(hit.first)
if (ytFromDesc!= null) {
val bmpYt = downloadThumbnail(ytFromDesc)
if (bmpYt!= null) {
saveFetchedThumb(context, id, bmpYt, hit.first)?.let { return it }
}
}
} catch (e: Exception) {
// 横取りに失敗してもニコニコ画像へ進む
}
val bmp = downloadNicoImage(hit.second)
if (bmp!= null) {
saveFetchedThumb(context, id, bmp, hit.first)?.let { return it }
}
// 画像が取れなかった場合は取得失敗として扱う
}
} catch (e: Exception) {
// 通信失敗時は未発見にしない
}
if (searchCompleted) {
updateDb(context, id, 2, System.currentTimeMillis(), null)
return ThumbOutcome.NotFound
}
return ThumbOutcome.Error
}

/** 背景画像の候補（M414）: source は表示ラベル（YouTube／ニコニコ） */
data class ThumbCandidate(val source: String, val videoId: String, val thumbUrl: String, val videoTitle: String)

/**
* 背景画像の候補を探す（M414。M417で VocaDB の登録PVと MusicBrainz 掘り下げを追加）。
* YouTube 候補を先に並べ、ニコニコ候補を続ける。重複する動画は除く。
* thumbUrl は候補表示用（YouTube は hqdefault）。保存時は applyThumbCandidate が実画像を取り直す。
* M432: 段階ごとに onUpdate へ途中結果を渡し、各段階に制限時間を付けて「取得中」のまま固まらないようにした。
*/
suspend fun findThumbCandidates(title: String, artist: String, onUpdate: ((List<ThumbCandidate>) -> Unit)? = null): List<ThumbCandidate> {
val ytOut = mutableListOf<ThumbCandidate>()
val nicoOut = mutableListOf<ThumbCandidate>()
val itunesOut = mutableListOf<ThumbCandidate>()
val seenYt = mutableSetOf<String>()
val seenNico = mutableSetOf<String>()
val seenItunes = mutableSetOf<String>()
collectThumbCandidates(title, artist, ytOut, nicoOut, seenYt, seenNico, onUpdate, itunesOut, seenItunes)
// 括弧書きや feat. を省いた素のタイトルでも検索し、ヒットした候補を足す（M478）
// 例: 「コピイキャット（Irreversible mix）」→「コピイキャット」だけの候補も出す
val stripped = strippedSearchTitle(title)
if (stripped.isNotBlank() && stripped != title.trim()) {
collectThumbCandidates(stripped, artist, ytOut, nicoOut, seenYt, seenNico, onUpdate, itunesOut, seenItunes)
}
return ytOut + itunesOut + nicoOut
}

/** 検索用にタイトルから括弧書きと feat. 以降を省いた素のタイトルを返す（M478） */
private fun strippedSearchTitle(title: String): String {
var t = title
t = t.replace(Regex("""（[^）]*）|\([^)]*\)|【[^】]*】|［[^］]*］|\[[^\]]*\]"""), " ")
t = t.replace(Regex("""(?i)\b(feat\.|feat|ft\.|featuring)\b.*"""), " ")
return t.replace(Regex("""\s+"""), " ").trim()
}

private suspend fun collectThumbCandidates(
title: String,
artist: String,
ytOut: MutableList<ThumbCandidate>,
nicoOut: MutableList<ThumbCandidate>,
seenYt: MutableSet<String>,
seenNico: MutableSet<String>,
onUpdate: ((List<ThumbCandidate>) -> Unit)?,
itunesOut: MutableList<ThumbCandidate>? = null,
seenItunes: MutableSet<String>? = null
) {
// VocaDB の登録PV（M417）
try {
for (c in withTimeoutOrNull(20_000L) { findVocaDbCandidates(title, artist) } ?: emptyList()) {
if (c.source == "YouTube") {
if (seenYt.add(c.videoId)) ytOut.add(c)
} else {
if (seenNico.add(c.videoId)) nicoOut.add(c)
}
}
} catch (e: Exception) {
// 通信失敗時は候補なしとして扱う
}
onUpdate?.invoke(ytOut + nicoOut)
// iTunes の公式MV（M509。ピッカー候補）
if (itunesOut != null && seenItunes != null) {
try {
for (c in withTimeoutOrNull(20_000L) { findItunesMvCandidates(title, artist) } ?: emptyList()) {
if (seenItunes.add(c.videoId)) itunesOut.add(c)
}
} catch (e: Exception) {
// 通信失敗時は候補なしとして扱う
}
onUpdate?.invoke(ytOut + itunesOut + nicoOut)
}
// MusicBrainz の掘り下げ（M417。ピッカー候補専用）
try {
for ((vid, label) in withTimeoutOrNull(35_000L) { findVideoIdsDeep(title, artist) } ?: emptyList()) {
if (seenYt.add(vid)) {
ytOut.add(ThumbCandidate("YouTube", vid, "https://i.ytimg.com/vi/$vid/hqdefault.jpg", label))
}
}
} catch (e: Exception) {
// 通信失敗時は候補なしとして扱う
}
onUpdate?.invoke(ytOut + nicoOut)
// ニコニコ検索
try {
for ((cid, turl, vtitle) in withTimeoutOrNull(20_000L) { findNicoVideos(title, artist) } ?: emptyList()) {
if (seenNico.add(cid)) {
nicoOut.add(ThumbCandidate("ニコニコ", cid, nicoHiResUrl(turl), vtitle))
}
}
} catch (e: Exception) {
// 通信失敗時は候補なしとして扱う
}
onUpdate?.invoke(ytOut + nicoOut)
}

/**
* 選んだ候補をこの曲のサムネイルとして保存する（M414）。成功したら true。
* 手動で選んだ分は thumbState=1 になるため、先行キャッシュの自動取得では上書きされない。
*/
suspend fun applyThumbCandidate(context: Context, title: String, artist: String, candidate: ThumbCandidate): Boolean {
val bmp = if (candidate.source == "YouTube") downloadThumbnail(candidate.videoId) else downloadNicoImage(candidate.thumbUrl)
if (bmp == null) return false
val id = resolveId(context, title, artist)
val file = if (id!= null) idFile(context, id) else legacyCacheFile(context, title, artist)
if (!saveBitmap(file, bmp)) return false
if (id!= null) {
updateDb(context, id, 1, 0L, if (candidate.source == "ニコニコ") candidate.videoId else null)
} else {
try {
legacyMissFile(context, title, artist).delete()
} catch (e: Exception) {
// マーカーが消せなくても保存自体は有効
}
}
thumbRevision++
return true
}

/** ジャケット（アートワーク）の候補（M510） */
data class ArtworkCandidate(val source: String, val imageUrl: String, val label: String)

/**
* ジャケットの候補を探す（M510）: iTunes（曲検索→アルバム画像）→ MusicBrainz（Cover Art Archive）。
* 段階ごとに onUpdate へ途中結果を渡す。
*/
suspend fun findArtworkCandidates(title: String, artist: String, onUpdate: ((List<ArtworkCandidate>) -> Unit)? = null): List<ArtworkCandidate> {
val out = mutableListOf<ArtworkCandidate>()
try {
for (c in withTimeoutOrNull(20_000L) { findItunesArtworkCandidates(title, artist) } ?: emptyList()) {
if (out.none { it.imageUrl == c.imageUrl }) out.add(c)
}
} catch (e: Exception) {
// 通信失敗時は候補なしとして扱う
}
onUpdate?.invoke(out.toList())
try {
for (c in withTimeoutOrNull(35_000L) { findMbArtworkCandidates(title, artist) } ?: emptyList()) {
if (out.none { it.imageUrl == c.imageUrl }) out.add(c)
}
} catch (e: Exception) {
// 通信失敗時は候補なしとして扱う
}
onUpdate?.invoke(out.toList())
return out
}

/** iTunes で曲を検索し、照合できた曲のアルバム画像（1200px）を候補にする（M510） */
private fun findItunesArtworkCandidates(title: String, artist: String): List<ArtworkCandidate> {
val term = URLEncoder.encode("$title $artist", "UTF-8")
val url = "https://itunes.apple.com/search?term=$term&media=music&entity=song&limit=15&country=JP"
val json = httpGetText(url)?: throw IllegalStateException("itunes search failed")
val results = JSONObject(json).optJSONArray("results")?: return emptyList()
val nts = listOf(normalize(title), normalize(strippedSearchTitle(title))).filter { it.isNotEmpty() }.distinct()
val na = normalize(artist)
val artistParts = splitArtists(artist).map { normalize(it) }.filter { it.isNotEmpty() }
val out = mutableListOf<ArtworkCandidate>()
for (i in 0 until results.length()) {
val item = results.optJSONObject(i)?: continue
val track = normalize(item.optString("trackName"))
val trackStripped = normalize(strippedSearchTitle(item.optString("trackName")))
val art = normalize(item.optString("artistName"))
if (track.isEmpty() || art.isEmpty()) continue
val titleOk = nts.any { nt -> track == nt || track.contains(nt) || nt.contains(track) || (trackStripped.isNotEmpty() && (trackStripped == nt || trackStripped.contains(nt) || nt.contains(trackStripped))) }
val artistOk = art == na || art.contains(na) || na.contains(art) || artistParts.any { part -> art.contains(part) || part.contains(art) }
if (!titleOk || !artistOk) continue
val aw = item.optString("artworkUrl100")
if (aw.isEmpty()) continue
val hi = aw.replace("100x100bb.jpg", "1200x1200bb.jpg")
if (out.any { it.imageUrl == hi }) continue
out.add(ArtworkCandidate("iTunes", hi, item.optString("collectionName")))
}
return out
}

/**
* MusicBrainz で曲を検索し、照合できた recording の release について
* Cover Art Archive のジャケット（front）を候補にする（M510）。
* カバーが無い release は画像が取れず、候補のサムネイルが空になる。
*/
private fun findMbArtworkCandidates(title: String, artist: String): List<ArtworkCandidate> {
val escaped = title.replace("\\", "\\\\").replace("\"", "\\\"")
val query = URLEncoder.encode("recording:\"$escaped\"", "UTF-8")
val searchJson = httpGetText("$MB_BASE/recording/?query=$query&fmt=json&limit=25")
?: throw IllegalStateException("musicbrainz search failed")
val recordings = JSONObject(searchJson).optJSONArray("recordings")?: return emptyList()
val artistParts = splitArtists(artist).map { normalize(it) }.filter { it.isNotEmpty() }
val nt = normalize(title)
val out = mutableListOf<ArtworkCandidate>()
val seenRel = mutableSetOf<String>()
for (i in 0 until recordings.length()) {
val rec = recordings.optJSONObject(i)?: continue
val rt = normalize(rec.optString("title"))
if (rt.isEmpty() || !(rt == nt || rt.contains(nt) || nt.contains(rt))) continue
val credit = rec.optJSONArray("artist-credit")
val names = StringBuilder()
if (credit != null) {
for (j in 0 until credit.length()) {
names.append(credit.optJSONObject(j)?.optString("name")?: "")
}
}
val creditNorm = normalize(names.toString())
val isMatch = creditNorm.isNotEmpty() && artistParts.any { part -> creditNorm.contains(part) || part.contains(creditNorm) }
if (!isMatch) continue
val releases = rec.optJSONArray("releases")?: continue
for (j in 0 until releases.length()) {
val rel = releases.optJSONObject(j)?: continue
val relId = rel.optString("id")
if (relId.isEmpty() || !seenRel.add(relId)) continue
out.add(ArtworkCandidate("MusicBrainz", "https://coverartarchive.org/release/$relId/front-1200", rel.optString("title")))
if (out.size >= 4) return out
}
}
return out
}

/** 埋め込み絵が無い曲にジャケットを自動取得して保存する（M603。iTunes→MusicBrainzの先頭候補） */
suspend fun autoFetchArtwork(context: Context, id: Long, title: String, artist: String): Boolean {
val dir = File(context.filesDir, "album_art").apply { mkdirs() }
if (File(dir, "track_${id}_hq.jpg").exists() || File(dir, "track_${id}_custom.jpg").exists()) return false
val candidate = findArtworkCandidates(title, artist).firstOrNull() ?: return false
val bmp = downloadUrlImage(candidate.imageUrl) ?: return false
if (!saveBitmap(File(dir, "track_${id}_hq.jpg"), bmp)) return false
try { File(dir, "track_$id.none").delete() } catch (e: Exception) { }
thumbRevision++
return true
}

/** 選んだジャケット候補をダウンロードして、この曲の手動ジャケットとして保存する（M510） */
suspend fun applyArtworkCandidate(context: Context, filePath: String, uriString: String, candidate: ArtworkCandidate): Boolean {
val bmp = downloadUrlImage(candidate.imageUrl)?: return false
return MusicRepository(context).saveCustomArtworkBitmap(filePath, uriString, bmp)
}

/**
* 取得した画像をサムネイルとして保存し、結果を返す（M417）。
* アートワークと同一画像なら保存せず代用（状態3）にする。保存に失敗したら null（呼び出し側で次へ進む）。
*/
private fun saveFetchedThumb(context: Context, id: Long, bmp: Bitmap, nicoId: String?): ThumbOutcome? {
if (isSameAsArtwork(context, id, bmp)) {
updateDb(context, id, 3, 0L, nicoId)
return ThumbOutcome.NotFound
}
if (saveBitmap(idFile(context, id), bmp)) {
updateDb(context, id, 1, 0L, nicoId)
return ThumbOutcome.Found(nicoId?: "")
}
return null
}

/**
* 発見経路（VocaDB → MusicBrainz → ニコニコ説明文）で YouTube 画像だけを探し、
* 今のサムネイルより大きいものが取れたら差し替える（M417。先行キャッシュの初回アップグレード用）。
* 見つからなければ既存のサムネイルと状態はそのまま。アートワークと同一だった場合は代用（状態3）へ切り替える。
*/
/** ニコニコ由来の背景を iTunes 公式MV画像で取り直す（M594）。取れたら差し替えて nicoId を消す。見つからなければ既存のまま */
suspend fun upgradeThumbViaItunes(context: Context, id: Long, title: String, artist: String): Boolean {
val url = try {
findItunesMvArtwork(title, artist)
} catch (e: Exception) {
null
} ?: return false
val bmp = downloadUrlImage(url) ?: return false
if (isSameAsArtwork(context, id, bmp)) return false
if (!saveBitmap(idFile(context, id), bmp)) return false
updateDb(context, id, 1, 0L, "")
thumbRevision++
return true
}

suspend fun upgradeThumbViaDiscovery(context: Context, id: Long, title: String, artist: String): Boolean {
var ytId: String? = null
try {
ytId = findVocaDbPvs(title, artist)?.youtubeId?.ifEmpty { null }
} catch (e: Exception) {
// 次の経路へ
}
if (ytId == null) {
try {
ytId = findVideoId(title, artist)
} catch (e: Exception) {
// 次の経路へ
}
}
if (ytId == null) {
try {
val hit = findNicoVideo(title, artist)
if (hit!= null) ytId = findYouTubeIdInNicoDescription(hit.first)
} catch (e: Exception) {
// 横取りできなければ諦める
}
}
val videoId = ytId?: return false
val bmp = downloadThumbnail(videoId)?: return false
if (isSameAsArtwork(context, id, bmp)) {
try {
idFile(context, id).delete()
} catch (e: Exception) {
// 消せなくても状態だけは切り替える
}
updateDb(context, id, 3, 0L, null)
thumbRevision++
return true
}
if (bmp.width <= thumbWidthForId(context, id)) return false
if (!saveBitmap(idFile(context, id), bmp)) return false
updateDb(context, id, 1, 0L, null)
thumbRevision++
return true
}

/** 選曲時の格上げを試した楽曲ID（同一セッションで同じ曲を繰り返し探さない。M420） */
private val focusUpgradeTried = mutableSetOf<Long>()

/**
* 選曲時のサムネイル格上げ（M420）: 低画質（幅400以下）のキャッシュがある曲だけ、
* セッション中に1回だけ発見経路（VocaDB等）で高画質化を試す。差し替えたら true。
* 一括の高画質化パス（CacheWarmupManager）を待たず、今選んだ曲から先に上げるための経路。
*/
suspend fun upgradeThumbOnFocus(context: Context, title: String, artist: String): Boolean {
val id = resolveId(context, title, artist)?: return false
synchronized(focusUpgradeTried) {
if (!focusUpgradeTried.add(id)) return false
}
if (thumbWidthForId(context, id) !in 1..400) return false
return upgradeThumbViaDiscovery(context, id, title, artist)
}

/**
* アートワークで代用する指定（M416）: サムネイルファイルを消し、DBに thumbState=3 を記録する。
* 以後は自動取得の対象から外れる。候補ピッカーで候補を選べばいつでもサムネイルへ戻せる。
*/
fun useArtworkInstead(context: Context, title: String, artist: String): Boolean {
val id = resolveId(context, title, artist)
try {
if (id!= null) {
idFile(context, id).delete()
val legacy = legacyCacheFile(context, title, artist)
if (legacy.absolutePath!= idFile(context, id).absolutePath) legacy.delete()
updateDb(context, id, 3, 0L, null)
} else {
legacyCacheFile(context, title, artist).delete()
writeMiss(context, title, artist)
}
} catch (e: Exception) {
return false
}
thumbRevision++
return true
}

/** DB上のサムネイル取得状態（0=未取得／1=あり／2=未発見／3=アートワーク代用。DBに無い曲は -1）（M416） */
fun thumbStateOf(context: Context, title: String, artist: String): Int {
val id = resolveId(context, title, artist) ?: return -1
return try {
LibraryDatabase(context).readFetchState(id)?.first?.first ?: -1
} catch (e: Exception) {
-1
}
}

/** 保存済みサムネイルの横幅（無ければ 0）（M416） */
fun thumbWidthForId(context: Context, id: Long): Int {
val file = idFile(context, id)
if (!file.exists()) return 0
return try {
val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
BitmapFactory.decodeFile(file.absolutePath, opts)
opts.outWidth
} catch (e: Exception) {
0
}
}

/**
* ニコニコ由来の小さいサムネイルを .M 版で取り直す（M416。先行キャッシュの初回高画質化用）。
* 今より大きい画像が取れた時だけ差し替える。アートワークと同一だった場合は代用（状態3）へ切り替える。
*/
suspend fun refetchNicoThumbHiRes(context: Context, id: Long, title: String, artist: String): Boolean {
val hit = try {
findNicoVideo(title, artist)
} catch (e: Exception) {
null
} ?: return false
val bmp = downloadNicoImage(hit.second) ?: return false
if (isSameAsArtwork(context, id, bmp)) {
try {
idFile(context, id).delete()
} catch (e: Exception) {
// 消せなくても状態だけは切り替える
}
updateDb(context, id, 3, 0L, hit.first)
thumbRevision++
return true
}
if (bmp.width <= thumbWidthForId(context, id)) return false
if (!saveBitmap(idFile(context, id), bmp)) return false
updateDb(context, id, 1, 0L, hit.first)
thumbRevision++
return true
}

private fun updateDb(context: Context, id: Long, state: Int, missAt: Long, nicoId: String?) {
try {
LibraryDatabase(context).updateThumbState(id, state, missAt, nicoId)
} catch (e: Exception) {
// 状態が書けなくても取得結果自体は有効
}
}

private fun saveBitmap(file: File, bmp: Bitmap): Boolean = try {
FileOutputStream(file).use { out ->
bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
}
true
} catch (e: Exception) {
false
}

/** DBに無い曲向けの従来方式（MD5キー＋.miss マーカー） */
private suspend fun fetchThumbnailLegacy(context: Context, title: String, artist: String): Boolean {
val videoId = try {
findVideoId(title, artist)
} catch (e: Exception) {
// 通信失敗時は.miss を置かず、次回の先行キャッシュでまた試す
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
FileOutputStream(legacyCacheFile(context, title, artist)).use { out ->
bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
}
legacyMissFile(context, title, artist).delete()
true
} catch (e: Exception) {
false
}
}

private fun writeMiss(context: Context, title: String, artist: String) {
try {
legacyMissFile(context, title, artist).writeText(System.currentTimeMillis().toString())
} catch (e: Exception) {
// マーカーが書けなくても致命的ではない
}
}

private fun normalize(s: String): String =
s.lowercase().filter {!it.isWhitespace() && it!in "・･/／+＋&＆×,、.。'’\"\"()（）"}

/** VocaDB で照合できた曲の代表PV（M417） */
private data class VocaPvs(val youtubeId: String, val nicoId: String, val nicoThumbUrl: String)

/**
* VocaDB（ボカロ専門データベース。公式公開API・キー不要）で曲を検索し、
* タイトルとアーティストが照合できたエントリを1件返す（M417）。
* 複数候補がある場合は YouTube の原曲PVを持つものを優先する。通信に失敗したら例外。
* 有名曲はカバーが検索上位を埋めて原曲が5件に入らないため、まず原曲（Original）だけで
* 検索し、照合できなければ種別なしで探し直す（M417fix2。東京テディベアで実発生）。
*/
/**
* iTunes Search API（キー不要）で公式MVを検索し、タイトルとアーティストが照合できた候補の
* 高解像度アートワークURL（1200px）を返す（M509）。照合は素のタイトル（括弧・feat.除去）でも試す。
* 通信に失敗したら例外。
*/
private fun findItunesMvArtwork(title: String, artist: String): String? {
for (c in findItunesMvCandidates(title, artist)) {
return c.thumbUrl
}
return null
}

/** iTunes の公式MV候補を照合できた順に返す（M509。候補ピッカー共用） */
private fun findItunesMvCandidates(title: String, artist: String): List<ThumbCandidate> {
val term = URLEncoder.encode("$title $artist", "UTF-8")
val url = "https://itunes.apple.com/search?term=$term&media=musicVideo&entity=musicVideo&limit=15&country=JP"
val json = httpGetText(url)?: throw IllegalStateException("itunes search failed")
val results = JSONObject(json).optJSONArray("results")?: return emptyList()
val nts = listOf(normalize(title), normalize(strippedSearchTitle(title))).filter { it.isNotEmpty() }.distinct()
val na = normalize(artist)
val artistParts = splitArtists(artist).map { normalize(it) }.filter { it.isNotEmpty() }
val out = mutableListOf<ThumbCandidate>()
for (i in 0 until results.length()) {
val item = results.optJSONObject(i)?: continue
val trackName = item.optString("trackName")
val artistName = item.optString("artistName")
val track = normalize(trackName)
val trackStripped = normalize(strippedSearchTitle(trackName))
val art = normalize(artistName)
if (track.isEmpty() || art.isEmpty()) continue
val titleOk = nts.any { nt -> track == nt || track.contains(nt) || nt.contains(track) || (trackStripped.isNotEmpty() && (trackStripped == nt || trackStripped.contains(nt) || nt.contains(trackStripped))) }
val artistOk = art == na || art.contains(na) || na.contains(art) || artistParts.any { part -> art.contains(part) || part.contains(art) }
if (!titleOk || !artistOk) continue
val aw = item.optString("artworkUrl100")
if (aw.isEmpty()) continue
val hi = aw.replace("100x100bb.jpg", "1200x1200bb.jpg")
out.add(ThumbCandidate("iTunes", "itunes:" + item.optLong("trackId", i.toLong()), hi, "$trackName / $artistName"))
}
return out
}

private fun findVocaDbEntry(title: String, artist: String): JSONObject? {
findVocaDbEntryFiltered(title, artist, "Original", 5)?.let { return it }
return findVocaDbEntryFiltered(title, artist, null, 10)
}

private fun findVocaDbEntryFiltered(title: String, artist: String, songTypes: String?, maxResults: Int): JSONObject? {
val q = URLEncoder.encode(title, "UTF-8")
val typePart = if (songTypes!= null) "&songTypes=$songTypes" else ""
val url = "$VOCADB_BASE/songs?query=$q&fields=PVs,Artists&maxResults=$maxResults&nameMatchMode=Auto$typePart"
val json = httpGetText(url)?: throw IllegalStateException("vocadb search failed")
val items = JSONObject(json).optJSONArray("items")?: return null
val titleNorm = normalize(title)
if (titleNorm.isEmpty()) return null
val artistParts = splitArtists(artist).map { normalize(it)}.filter { it.isNotEmpty()}
var best: JSONObject? = null
var bestScore = -1
for (i in 0 until items.length()) {
val item = items.optJSONObject(i)?: continue
val nameNorm = normalize(item.optString("defaultName"))
val nameOk = nameNorm.isNotEmpty() && (nameNorm.contains(titleNorm) || titleNorm.contains(nameNorm))
if (!nameOk) continue
val artistStringNorm = normalize(item.optString("artistString"))
val names = mutableListOf<String>()
val artistsArr = item.optJSONArray("artists")
if (artistsArr!= null) {
for (j in 0 until artistsArr.length()) {
artistsArr.optJSONObject(j)?.optString("name")?.let { names.add(normalize(it)) }
}
}
val artistOk = artistParts.isEmpty() || artistParts.any { part ->
artistStringNorm.contains(part) || names.any { n -> n.isNotEmpty() && (n.contains(part) || part.contains(n)) }
}
if (!artistOk) continue
val pvs = item.optJSONArray("pvs")?: continue
var hasYt = false
var hasYtOriginal = false
var hasNico = false
var hasNicoOriginal = false
for (j in 0 until pvs.length()) {
val pv = pvs.optJSONObject(j)?: continue
if (pv.optBoolean("disabled")) continue
val pvId = pv.optString("pvId")
if (pvId.isEmpty()) continue
val isOriginal = pv.optString("pvType") == "Original"
when (pv.optString("service")) {
"Youtube" -> { hasYt = true; if (isOriginal) hasYtOriginal = true }
"NicoNicoDouga" -> { hasNico = true; if (isOriginal) hasNicoOriginal = true }
}
}
if (!hasYt && !hasNico) continue
val score = (if (hasYtOriginal) 4 else 0) + (if (hasYt) 2 else 0) + (if (hasNicoOriginal) 1 else 0)
if (score > bestScore) {
bestScore = score
best = item
}
}
return best
}

/** VocaDB エントリから代表PV（YouTube優先・原曲PV優先）を抜く（M417） */
private fun vocaPvsOf(item: JSONObject): VocaPvs {
val pvs = item.optJSONArray("pvs")
var yt = ""
var ytOriginal = false
var nico = ""
var nicoUrl = ""
var nicoOriginal = false
if (pvs!= null) {
for (j in 0 until pvs.length()) {
val pv = pvs.optJSONObject(j)?: continue
if (pv.optBoolean("disabled")) continue
val pvId = pv.optString("pvId")
if (pvId.isEmpty()) continue
val isOriginal = pv.optString("pvType") == "Original"
when (pv.optString("service")) {
"Youtube" -> if (yt.isEmpty() || (isOriginal && !ytOriginal)) { yt = pvId; ytOriginal = isOriginal }
"NicoNicoDouga" -> if (nico.isEmpty() || (isOriginal && !nicoOriginal)) { nico = pvId; nicoUrl = pv.optString("thumbUrl"); nicoOriginal = isOriginal }
}
}
}
return VocaPvs(yt, nico, nicoUrl)
}

/** VocaDB で照合できた曲の代表PVを返す。無ければ null（M417） */
private fun findVocaDbPvs(title: String, artist: String): VocaPvs? {
val item = findVocaDbEntry(title, artist)?: return null
val pvs = vocaPvsOf(item)
return if (pvs.youtubeId.isEmpty() && pvs.nicoId.isEmpty()) null else pvs
}

/** VocaDB エントリの全PVをピッカー候補にする（M417） */
private fun findVocaDbCandidates(title: String, artist: String): List<ThumbCandidate> {
val item = findVocaDbEntry(title, artist)?: return emptyList()
val songName = item.optString("defaultName")
val pvs = item.optJSONArray("pvs")?: return emptyList()
val out = mutableListOf<ThumbCandidate>()
for (j in 0 until pvs.length()) {
val pv = pvs.optJSONObject(j)?: continue
if (pv.optBoolean("disabled")) continue
val pvId = pv.optString("pvId")
if (pvId.isEmpty()) continue
val pvName = pv.optString("name").ifEmpty { songName }
when (pv.optString("service")) {
"Youtube" -> out.add(ThumbCandidate("YouTube", pvId, "https://i.ytimg.com/vi/$pvId/hqdefault.jpg", "VocaDB: $pvName"))
"NicoNicoDouga" -> out.add(ThumbCandidate("ニコニコ", pvId, nicoHiResUrl(pv.optString("thumbUrl")), pvName))
}
}
return out
}

/**
* ニコニコの動画説明文（getthumbinfo。公式公開API）から YouTube 動画IDを抜く（M417）。
* クロスポストされた曲は説明文に YouTube 版へのリンクが貼られていることが多い。
*/
private fun findYouTubeIdInNicoDescription(contentId: String): String? {
val xml = httpGetText("https://ext.nicovideo.jp/api/getthumbinfo/$contentId")?: return null
val start = xml.indexOf("<description>")
if (start < 0) return null
val end = xml.indexOf("</description>", start)
if (end < 0) return null
var desc = xml.substring(start + "<description>".length, end)
if (desc.startsWith("<![CDATA[") && desc.endsWith("]]>")) {
desc = desc.substring(9, desc.length - 3)
}
desc = desc.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
return extractVideoId(desc)
}

/**
* MusicBrainz の掘り下げ検索（M417。ピッカー候補専用）。
* アーティスト一致を優先しつつ最大6件の recording の url-rels を見て、YouTube 動画IDを最大3件返す。
* 戻り値は (動画ID, 表示ラベル)。
*/
private suspend fun findVideoIdsDeep(title: String, artist: String): List<Pair<String, String>> {
val escaped = title.replace("\\", "\\\\").replace("\"", "\\\"")
val query = URLEncoder.encode("recording:\"$escaped\"", "UTF-8")
val searchJson = httpGetText("$MB_BASE/recording/?query=$query&fmt=json&limit=25")
?: throw IllegalStateException("musicbrainz search failed")
val recordings = JSONObject(searchJson).optJSONArray("recordings")?: return emptyList()
val artistParts = splitArtists(artist).map { normalize(it)}.filter { it.isNotEmpty()}
val matched = mutableListOf<Pair<String, String>>()
val others = mutableListOf<Pair<String, String>>()
for (i in 0 until recordings.length()) {
val rec = recordings.optJSONObject(i)?: continue
val mbid = rec.optString("id")
if (mbid.isEmpty()) continue
val credit = rec.optJSONArray("artist-credit")
val names = StringBuilder()
if (credit!= null) {
for (j in 0 until credit.length()) {
names.append(credit.optJSONObject(j)?.optString("name")?: "")
}
}
val creditNorm = normalize(names.toString())
val isMatch = creditNorm.isNotEmpty() && artistParts.any { part -> creditNorm.contains(part) || part.contains(creditNorm) }
val label = (names.toString() + " - " + rec.optString("title")).trim()
if (isMatch) matched.add(mbid to label) else others.add(mbid to label)
}
val out = mutableListOf<Pair<String, String>>()
val seen = mutableSetOf<String>()
for ((mbid, label) in (matched + others).take(6)) {
delay(1100)
val detailJson = httpGetText("$MB_BASE/recording/$mbid?inc=url-rels&fmt=json")?: continue
val relations = JSONObject(detailJson).optJSONArray("relations")?: continue
for (i in 0 until relations.length()) {
val url = relations.optJSONObject(i)?.optJSONObject("url")?.optString("resource")?: continue
val vid = extractVideoId(url)?: continue
if (seen.add(vid)) {
out.add(vid to label)
break
}
}
if (out.size >= 3) break
}
return out
}

/**
* ニコニコ動画スナップショット検索API v2 で動画を探す（M400）。
* 曲名で検索し、タイトルが一致してアーティスト名がタイトル／タグに含まれる候補を採る。
* 通信に失敗したら例外（呼び出し側で未発見にしない判断に使う）。
* 戻り値は (動画ID, サムネイルURL)。
*/
private fun findNicoVideo(title: String, artist: String): Pair<String, String>? {
val first = findNicoVideos(title, artist).firstOrNull()?: return null
return first.first to first.second
}

/**
* 条件に合うニコニコ動画を最大3件返す（M414。候補ピッカー用）。
* 戻り値は (動画ID, サムネイルURL, 動画タイトル)。
*/
private fun findNicoVideos(title: String, artist: String): List<Triple<String, String, String>> {
val q = URLEncoder.encode(title, "UTF-8")
val url = "$NICO_SEARCH?q=$q&targets=title,tags&fields=contentId,title,thumbnailUrl,tags" +
"&_sort=-viewCounter&_limit=20&_context=nissingeppomusic"
val json = httpGetText(url)?: throw IllegalStateException("nicovideo search failed")
val data = JSONObject(json).optJSONArray("data")?: return emptyList()
val targetNorm = normalize(title)
if (targetNorm.isEmpty()) return emptyList()
val artistParts = splitArtists(artist).map { normalize(it)}.filter { it.isNotEmpty()}
val out = mutableListOf<Triple<String, String, String>>()
for (i in 0 until data.length()) {
val item = data.optJSONObject(i)?: continue
val candTitle = item.optString("title")
val candNorm = normalize(candTitle)
val titleOk = candNorm.contains(targetNorm) || targetNorm.contains(candNorm)
if (!titleOk) continue
val tagsNorm = normalize(item.optString("tags"))
val artistOk = artistParts.isEmpty() || artistParts.any { part ->
tagsNorm.contains(part) || candNorm.contains(part)
}
if (!artistOk) continue
val contentId = item.optString("contentId")
val thumbUrl = item.optString("thumbnailUrl")
if (contentId.isNotEmpty() && thumbUrl.isNotEmpty()) {
out.add(Triple(contentId, thumbUrl, candTitle))
if (out.size >= 3) break
}
}
return out
}

/** URLの画像をそのままダウンロードする（ニコニコのサムネイル用） */
/** ニコニコのサムネイルURLを .M 版（320x180）にする。素のURLは 130x100 しかない（M416） */
private fun nicoHiResUrl(url: String): String {
return if (url.contains("nicovideo.cdn.nimg.jp/thumbnails/") && !url.endsWith(".M") && !url.endsWith(".L")) "$url.M" else url
}

/** ニコニコのサムネイル画像を .M 版優先でダウンロードする（M416） */
private fun downloadNicoImage(url: String): Bitmap? {
val hi = nicoHiResUrl(url)
if (hi!= url) {
val bmp = downloadUrlImage(hi)
if (bmp!= null) return bmp
}
return downloadUrlImage(url)
}

/** 楽曲のアートワーク（アプリ内の高画質キャッシュ）を読む（M416） */
private fun loadArtworkBitmap(context: Context, id: Long): Bitmap? {
val dir = File(context.filesDir, "album_art")
val file = File(dir, "track_${id}_hq.jpg").takeIf { it.exists() }
?: File(dir, "track_$id.jpg").takeIf { it.exists() }
?: return null
return try {
BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = 2 })
} catch (e: Exception) {
null
}
}

/** 2枚の画像を 24x24 に縮小して平均色差を返す（知覚比較の下処理。M416） */
private fun meanPixelDiff(a: Bitmap, b: Bitmap): Double {
val sa = Bitmap.createScaledBitmap(a, 24, 24, true)
val sb = Bitmap.createScaledBitmap(b, 24, 24, true)
var total = 0L
for (y in 0 until 24) {
for (x in 0 until 24) {
val pa = sa.getPixel(x, y)
val pb = sb.getPixel(x, y)
total += kotlin.math.abs(android.graphics.Color.red(pa) - android.graphics.Color.red(pb))
total += kotlin.math.abs(android.graphics.Color.green(pa) - android.graphics.Color.green(pb))
total += kotlin.math.abs(android.graphics.Color.blue(pa) - android.graphics.Color.blue(pb))
}
}
if (sa!== a) sa.recycle()
if (sb!== b) sb.recycle()
return total.toDouble() / (24 * 24 * 3)
}

/**
* サムネイルがアートワークと実質同じ画像かどうか（M416）。
* そのままの縮小比較と、サムネイル中央をアートワークのアスペクト比に切り抜いた比較のうち、
* 差が小さい方で判定する。閾値は厳しめ（平均色差 10 未満）にして、確実に同じ時だけ true にする。
*/
private fun isSameAsArtwork(context: Context, id: Long, thumb: Bitmap): Boolean {
val art = loadArtworkBitmap(context, id) ?: return false
val result = try {
if (meanPixelDiff(thumb, art) < 10.0) {
true
} else {
val targetAspect = art.width.toFloat() / art.height.toFloat()
val thumbAspect = thumb.width.toFloat() / thumb.height.toFloat()
val cropped = if (thumbAspect > targetAspect) {
val w = (thumb.height * targetAspect).toInt().coerceAtLeast(1)
Bitmap.createBitmap(thumb, (thumb.width - w) / 2, 0, w, thumb.height)
} else if (thumbAspect < targetAspect) {
val h = (thumb.width / targetAspect).toInt().coerceAtLeast(1)
Bitmap.createBitmap(thumb, 0, (thumb.height - h) / 2, thumb.width, h)
} else {
thumb
}
val d = meanPixelDiff(cropped, art)
if (cropped!== thumb) cropped.recycle()
d < 10.0
}
} catch (e: Exception) {
false
}
art.recycle()
return result
}

private fun downloadUrlImage(urlString: String): Bitmap? {
val bytes = httpGetBytes(urlString)?: return null
return try {
BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
} catch (e: Exception) {
null
}
}

/** MusicBrainz で動画 ID を探す。通信に失敗したら例外（呼び出し側で.miss を置かない判断に使う） */
private suspend fun findVideoId(title: String, artist: String): String? {
val escaped = title.replace("\\", "\\\\").replace("\"", "\\\"")
val query = URLEncoder.encode("recording:\"$escaped\"", "UTF-8")
val searchJson = httpGetText("$MB_BASE/recording/?query=$query&fmt=json&limit=10")
?: throw IllegalStateException("musicbrainz search failed")
val recordings = JSONObject(searchJson).optJSONArray("recordings")?: return null
val artistParts = splitArtists(artist).map { normalize(it)}.filter { it.isNotEmpty()}
val candidates = mutableListOf<String>()
for (i in 0 until recordings.length()) {
val rec = recordings.optJSONObject(i)?: continue
val credit = rec.optJSONArray("artist-credit")?: continue
val names = StringBuilder()
for (j in 0 until credit.length()) {
names.append(credit.optJSONObject(j)?.optString("name")?: "")
}
val creditNorm = normalize(names.toString())
val matched = creditNorm.isNotEmpty() && artistParts.any { part -> creditNorm.contains(part) || part.contains(creditNorm)}
if (matched) {
rec.optString("id").takeIf { it.isNotEmpty()}?.let { candidates.add(it)}
}
}
var anyLookupOk = false
for (mbid in candidates.take(2)) {
delay(1100)
val detailJson = httpGetText("$MB_BASE/recording/$mbid?inc=url-rels&fmt=json")?: continue
anyLookupOk = true
val relations = JSONObject(detailJson).optJSONArray("relations")?: continue
for (i in 0 until relations.length()) {
val url = relations.optJSONObject(i)?.optJSONObject("url")?.optString("resource")?: continue
extractVideoId(url)?.let { return it}
}
}
if (candidates.isNotEmpty() &&!anyLookupOk) throw IllegalStateException("musicbrainz lookup failed")
return null
}

private fun extractVideoId(url: String): String? {
val watchIdx = url.indexOf("watch?v=")
if ((url.contains("youtube.com") || url.contains("youtube-nocookie.com")) && watchIdx >= 0) {
val rest = url.substring(watchIdx + "watch?v=".length)
return rest.takeWhile { it!= '&' && it!= '#' && it!= '?'}.takeIf { it.isNotEmpty()}
}
val shortIdx = url.indexOf("youtu.be/")
if (shortIdx >= 0) {
val rest = url.substring(shortIdx + "youtu.be/".length)
return rest.takeWhile { it!= '&' && it!= '#' && it!= '?' && it!= '/'}.takeIf { it.isNotEmpty()}
}
val embedIdx = url.indexOf("youtube.com/embed/")
if (embedIdx >= 0) {
val rest = url.substring(embedIdx + "youtube.com/embed/".length)
return rest.takeWhile { it!= '&' && it!= '#' && it!= '?' && it!= '/'}.takeIf { it.isNotEmpty()}
}
return null
}

/** maxresdefault を取り、実画像でなければ（小さいプレースホルダ）hqdefault に切り替える */
private fun downloadThumbnail(videoId: String): Bitmap? {
val maxBytes = httpGetBytes("https://i.ytimg.com/vi/$videoId/maxresdefault.jpg")
val maxBmp = maxBytes?.let { try { BitmapFactory.decodeByteArray(it, 0, it.size)} catch (e: Exception) { null}}
if (maxBmp!= null && maxBmp.width >= 320) return maxBmp
val hqBytes = httpGetBytes("https://i.ytimg.com/vi/$videoId/hqdefault.jpg")?: return maxBmp
return try { BitmapFactory.decodeByteArray(hqBytes, 0, hqBytes.size)} catch (e: Exception) { null}?: maxBmp
}

private fun httpGetText(urlString: String): String? {
val bytes = httpGetBytes(urlString)?: return null
return try { String(bytes, Charsets.UTF_8)} catch (e: Exception) { null}
}

private fun httpGetBytes(urlString: String): ByteArray? {
var connection: HttpURLConnection? = null
return try {
connection = URL(urlString).openConnection() as HttpURLConnection
connection.requestMethod = "GET"
connection.connectTimeout = 10000
connection.readTimeout = 15000
connection.setRequestProperty("User-Agent", USER_AGENT)
if (connection.responseCode!= HttpURLConnection.HTTP_OK) return null
connection.inputStream.use { it.readBytes()}
} catch (e: Exception) {
null
} finally {
connection?.disconnect()
}
}
}
