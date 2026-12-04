package com.example.nissingeppomusic.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 一括バックアップ（M187）。
 * 設定（SharedPreferences 全体）と歌詞データ（filesDir/lyrics の全ファイル）を
 * 1つの ZIP にまとめて書き出し/復元する。再生統計・フォルダ・お気に入りは設定側に含まれる。
 */
object BackupManager {
    private const val MANIFEST = "backup.json"
    private const val SETTINGS = "settings.json"
    private const val LYRICS_PREFIX = "lyrics/"

    fun exportBackup(context: Context, prefManager: AppPreferenceManager, out: OutputStream): Boolean {
        return try {
            ZipOutputStream(out.buffered()).use { zip ->
                val manifest = JSONObject()
                    .put("app", "NissinGeppoMusic")
                    .put("kind", "full-backup")
                    .put("version", 1)
                    .put("exportedAt", System.currentTimeMillis())
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(SETTINGS))
                zip.write(prefManager.exportAllJson().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                val lyricsDir = File(context.filesDir, "lyrics")
                lyricsDir.listFiles()?.filter { it.isFile }?.sortedBy { it.name }?.forEach { f ->
                    zip.putNextEntry(ZipEntry(LYRICS_PREFIX + f.name))
                    f.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun importBackup(context: Context, prefManager: AppPreferenceManager, input: InputStream): Boolean {
        return try {
            var settingsText: String? = null
            val lyricFiles = mutableListOf<Pair<String, ByteArray>>()
            ZipInputStream(input.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    when {
                        entry.name == SETTINGS -> settingsText = zip.readBytes().toString(Charsets.UTF_8)
                        entry.name.startsWith(LYRICS_PREFIX) && !entry.isDirectory -> {
                            val name = entry.name.removePrefix(LYRICS_PREFIX)
                            // パストラバーサル防止: ファイル名だけを使う
                            val safe = name.substringAfterLast('/').substringAfterLast('\\')
                            if (safe.isNotEmpty()) lyricFiles.add(safe to zip.readBytes())
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            val st = settingsText ?: return false
            if (!prefManager.importAllJson(st)) return false
            val lyricsDir = File(context.filesDir, "lyrics")
            lyricsDir.mkdirs()
            for ((name, bytes) in lyricFiles) {
                File(lyricsDir, name).writeBytes(bytes)
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
