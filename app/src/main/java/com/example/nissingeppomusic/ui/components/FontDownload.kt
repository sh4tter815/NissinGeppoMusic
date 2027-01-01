package com.example.nissingeppomusic.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.data.NetworkGate
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * フォントのダウンロード式化（M178）で使う、ダウンロード済みフォントの置き場と取得処理。
 * 同梱はデフォルト（UI=電気チップ、歌詞=築豊明朝）だけにし、それ以外は選択時に初回だけ
 * リポジトリの downloadable-fonts/ から取得して filesDir/downloaded_fonts に保持する。
 */
object DownloadedFontStore {
    @Volatile
    var fontsDir: File? = null
        private set

    fun init(context: Context) {
        if (fontsDir == null) {
            fontsDir = File(context.filesDir, "downloaded_fonts")
        }
    }

    fun pathFor(key: String): String? {
        val dir = fontsDir ?: return null
        val name = FontDownloadSpec.fileNameFor(key) ?: return null
        val f = File(dir, name)
        return if (f.exists()) f.absolutePath else null
    }
}

object FontDownloadSpec {
    private val FILES = mapOf(
        "receipt" to "receipt_font.ttf",
        "freelicense" to "free_license.ttf",
        "montserratbi" to "montserrat_bold_italic.ttf",
        "f56" to "f56.otf",
        "f18" to "f18.otf",
        "lubrifont" to "lubrifont.ttf",
        // 源ノ明朝 Black（Noto Serif JP Black、OFL）。カラオケテロップ専用（M698）
        "notoserifblack" to "noto_serif_jp_black.otf"
    )

    fun fileNameFor(key: String): String? = FILES[key]
    fun isDownloadable(key: String): Boolean = FILES.containsKey(key)
}

object FontDownloader {
    private const val BASE_URL = "https://raw.githubusercontent.com/sh4tter815/NissinGeppoMusic/master/downloadable-fonts/"

    fun isDownloaded(context: Context, key: String): Boolean {
        val name = FontDownloadSpec.fileNameFor(key) ?: return false
        return File(context.filesDir, "downloaded_fonts/$name").exists()
    }

    suspend fun download(context: Context, key: String): Boolean = withContext(Dispatchers.IO) {
        val name = FontDownloadSpec.fileNameFor(key) ?: return@withContext false
        try {
            val dir = File(context.filesDir, "downloaded_fonts")
            dir.mkdirs()
            val dest = File(dir, name)
            if (dest.exists()) return@withContext true
            // フォントのダウンロードはモバイルデータ制限の確認対象（M348）
            if (!NetworkGate.confirmIfNeeded(context)) return@withContext false
            val tmp = File(dir, "$name.tmp")
            if (key == "notoserifblack") {
                // 源ノ明朝Blackはバイナリを直接pushできないため、base64分割テキスト8個で置いてある（M698）
                val sb = StringBuilder()
                for (i in 0 until 8) {
                    val partUrl = BASE_URL + "noto_serif_jp_black.b64." + i.toString().padStart(2, '0')
                    val c = URL(partUrl).openConnection() as HttpURLConnection
                    c.connectTimeout = 15000
                    c.readTimeout = 60000
                    c.instanceFollowRedirects = true
                    c.inputStream.use { input -> sb.append(input.readBytes().decodeToString()) }
                    c.disconnect()
                }
                tmp.writeBytes(android.util.Base64.decode(sb.toString(), android.util.Base64.DEFAULT))
            } else {
                val conn = URL(BASE_URL + name).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                conn.instanceFollowRedirects = true
                conn.inputStream.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                conn.disconnect()
            }
            if (tmp.length() <= 0L) {
                tmp.delete()
                return@withContext false
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}

/** 解決済み UI フォントの共有ホルダー（M389）。MergeScreen の外（MainActivity 側の上部ピルなど）からも選択フォントを参照するための置き場で、rememberAppFontFamilies が解決のたびに最新化する */
object AppFontHolder {
    var uiFamily: FontFamily by mutableStateOf(FontFamily.Default)
    var lyricsFamily: FontFamily by mutableStateOf(FontFamily.Default)
}

/** 解決済みのフォント一式（UI／歌詞／歌詞英字） */
class AppFontFamilies(
    val ui: FontFamily,
    val lyrics: FontFamily,
    val lyricsEn: FontFamily,
    // カラオケテロップ専用（源ノ明朝Black、M698）。未取得の間は歌詞フォントで代用する
    val karaoke: FontFamily = lyrics
)

/**
 * フォントの自動ダウンロードと解決（M178 の Main 側処理を M198 で集約）。
 * 選択中のフォントがダウンロード式で未取得なら裏で取得し、取得できたら再解決する。
 */
@Composable
fun rememberAppFontFamilies(
    context: Context,
    prefs: AppPreferenceManager,
    fontChoice: String,
    customFontPath: String?,
    useCustomFont: Boolean,
    lyricsPvFont: String
): AppFontFamilies {
    var dlTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val keys = listOf(fontChoice, lyricsPvFont, prefs.getLyricsEnFont(), "notoserifblack").distinct()
        var changed = false
        for (k in keys) {
            if (FontDownloadSpec.isDownloadable(k) && !FontDownloader.isDownloaded(context, k)) {
                if (FontDownloader.download(context, k)) changed = true
            }
        }
        if (changed) dlTick++
    }
    val uiJp = remember(fontChoice, customFontPath, useCustomFont, dlTick) {
        parseFontFamily(fontChoice, if (useCustomFont) customFontPath else null)
    }
    // UIフォントは単一フォント（M268: UIの英語・数字フォント分離は廃止し、選択中のフォントを全体に使う）
    val ui = uiJp
    val lyrics = parseFontFamily(lyricsPvFont, if (lyricsPvFont == "custom") customFontPath else null)
    val enChoice = prefs.getLyricsEnFont()
    val en = if (enChoice == "same") lyrics else parseFontFamily(enChoice, if (enChoice == "custom") prefs.getLyricsEnCustomFontPath() else null)
    // MergeScreen の外の表示でも選択フォントが効くよう、解決結果を共有ホルダーへ出す（M389）
    SideEffect { AppFontHolder.uiFamily = ui; AppFontHolder.lyricsFamily = lyrics }
    val karaoke = parseFontFamily("notoserifblack", null).let { if (it == FontFamily.Default) lyrics else it }
    return AppFontFamilies(ui, lyrics, en, karaoke)
}
