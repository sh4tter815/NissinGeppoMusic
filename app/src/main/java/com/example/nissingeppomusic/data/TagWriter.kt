package com.example.nissingeppomusic.data

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag
import java.io.File

/** 編集するタグの値（M437） */
data class TagValues(val title: String, val artist: String, val album: String)

/**
 * 音声ファイルへのタグ書き込み（M437）: 曲名・アーティスト名・アルバム名をファイル自体へ保存する。
 * 対応形式は jaudiotagger 依存（MP3／M4A／FLAC／OGG 等）。空欄にした項目はタグを削除する
 */
object TagWriter {

    /** そのままファイルへ書き込めるか（自アプリ所有など、書き込み権限がある場合） */
    fun canWriteDirectly(filePath: String): Boolean = try {
        filePath.isNotBlank() && File(filePath).canWrite()
    } catch (e: Exception) {
        false
    }

    /** ファイルへ直接書き込む */
    suspend fun writeTagsToFile(file: File, values: TagValues): Boolean = withContext(Dispatchers.IO) {
        applyTags(file, values)
    }

    /**
     * MediaStore 経由で書き込む（他アプリが所有するファイル用。書き込み許可の取得は呼び出し側）。
     * 一時ファイルへコピーしてタグを書き、内容を元のURIへ書き戻す。
     * 一時ファイルは形式判定のため元の拡張子を付ける
     */
    suspend fun writeTagsViaStore(context: Context, uri: Uri, filePath: String, values: TagValues): Boolean = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val ext = filePath.substringAfterLast('.', "").lowercase()
        val temp = try {
            File.createTempFile("tagedit", if (ext.isNotBlank()) ".$ext" else ".tmp", context.cacheDir)
        } catch (e: Exception) {
            return@withContext false
        }
        try {
            val copied = runCatching {
                resolver.openInputStream(uri)?.use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext false
            }.isSuccess
            if (!copied) return@withContext false
            if (!applyTags(temp, values)) return@withContext false
            runCatching {
                resolver.openOutputStream(uri, "wt")?.use { output ->
                    temp.inputStream().use { input -> input.copyTo(output) }
                } ?: return@withContext false
            }.isSuccess
        } catch (e: Exception) {
            false
        } finally {
            try { temp.delete() } catch (_: Exception) {}
        }
    }

    private fun applyTags(file: File, values: TagValues): Boolean = runCatching {
        val audioFile = AudioFileIO.read(file)
        val tag = audioFile.tagOrCreateAndSetDefault
        setOrDelete(tag, FieldKey.TITLE, values.title)
        setOrDelete(tag, FieldKey.ARTIST, values.artist)
        setOrDelete(tag, FieldKey.ALBUM, values.album)
        audioFile.commit()
        true
    }.getOrDefault(false)

    private fun setOrDelete(tag: Tag, key: FieldKey, value: String) {
        if (value.isBlank()) {
            tag.deleteField(key)
        } else {
            tag.setField(key, value)
        }
    }

    /** タグを書き換えたファイルをメディアスキャンし直して MediaStore へ反映する */
    fun rescan(context: Context, filePath: String, onDone: () -> Unit) {
        try {
            MediaScannerConnection.scanFile(context, arrayOf(filePath), null) { _, _ -> onDone() }
        } catch (e: Exception) {
            onDone()
        }
    }
}
