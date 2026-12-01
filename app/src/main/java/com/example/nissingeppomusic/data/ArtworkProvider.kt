package com.example.nissingeppomusic.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/** ランチャーへ渡す「いま再生中の曲のアートワーク」の置き場（Mainが更新し、ArtworkProviderが読む） */
object CurrentArtworkHolder {
    @Volatile
    var bitmap: Bitmap? = null
}

/**
 * ランチャーが content://com.example.nissingeppomusic.artwork/current を読むと、
 * 再生中の曲のアートワークを JPEG で返す。音楽情報は音楽アプリに一元化する方針（段階②: 画像の共有）。
 */
class ArtworkProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun getType(uri: Uri): String = "image/jpeg"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val bmp = CurrentArtworkHolder.bitmap ?: return null
        val pipe = ParcelFileDescriptor.createPipe()
        Executors.newSingleThreadExecutor().execute {
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { out ->
                    val bytes = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, bytes)
                    out.write(bytes.toByteArray())
                    out.flush()
                }
            } catch (e: Exception) {
                // 書き込みに失敗したら読み側が無いものとして扱う
            }
        }
        return pipe[0]
    }
}
