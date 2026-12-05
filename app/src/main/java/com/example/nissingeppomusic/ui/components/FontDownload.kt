package com.example.nissingeppomusic.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import com.example.nissingeppomusic.data.AppPreferenceManager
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
        "lubrifont" to "lubrifont.ttf"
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
            val tmp = File(dir, "$name.tmp")
            val conn = URL(BASE_URL + name).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.instanceFollowRedirects = true
            conn.inputStream.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            conn.disconnect()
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

/** 解決済みのフォント一式（UI／歌詞／歌詞英字） */
class AppFontFamilies(
    val ui: FontFamily,
    val lyrics: FontFamily,
    val lyricsEn: FontFamily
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
        val keys = listOf(fontChoice, lyricsPvFont, prefs.getLyricsEnFont(), prefs.getUiEnFont()).distinct()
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
    // UIフォントは日本語と英語・数字で分ける（M259）: 英語・数字用フォントを先に置いた
    // 合成 FontFamily にし、文字のカバー範囲で自動的に切り替わるようにする
    val uiEnChoice = prefs.getUiEnFont()
    val ui = remember(uiJp, uiEnChoice, dlTick) {
        combinedFontFamily(
            jpChoice = fontChoice,
            jpCustomPath = if (useCustomFont) customFontPath else null,
            enChoice = uiEnChoice,
            enCustomPath = prefs.getUiEnCustomFontPath(),
            jpFallback = uiJp
        )
    }
    val lyrics = parseFontFamily(lyricsPvFont, if (lyricsPvFont == "custom") customFontPath else null)
    val enChoice = prefs.getLyricsEnFont()
    val en = if (enChoice == "same") lyrics else parseFontFamily(enChoice, if (enChoice == "custom") prefs.getLyricsEnCustomFontPath() else null)
    return AppFontFamilies(ui, lyrics, en)
}
