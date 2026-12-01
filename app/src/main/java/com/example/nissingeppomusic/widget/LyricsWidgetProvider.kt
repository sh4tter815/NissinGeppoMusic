package com.example.nissingeppomusic.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import com.example.nissingeppomusic.MainActivity
import com.example.nissingeppomusic.R
import java.io.File
import java.io.FileOutputStream

/**
 * ホーム画面ウィジェット（左: アートワーク、右: 歌詞1行）。
 * オーバーレイを使いたくない人向けの表示先。
 * 内容は MusicController のセッション追跡から LyricsWidgetUpdater 経由で流れてくる。
 * アプリのプロセスが生きていない間は、最後に保存した内容を表示し続ける。
 */
class LyricsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, LyricsWidgetUpdater.buildViews(context))
        }
    }
}

object LyricsWidgetUpdater {

    private const val PREFS = "widget_state"
    private const val ART_FILE = "widget_art.png"

    /** 現在の曲・行・アートワークを保存し、配置済みウィジェットへ反映する */
    fun update(context: Context, title: String, artist: String, line: String, artwork: Bitmap?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val trackKey = "$title|$artist"
        val prevKey = prefs.getString("track_key", "") ?: ""
        prefs.edit()
            .putString("track_key", trackKey)
            .putString("title", title)
            .putString("artist", artist)
            .putString("line", line)
            .apply()
        if (artwork != null && trackKey != prevKey) {
            try {
                val scaled = Bitmap.createScaledBitmap(artwork, 256, 256, true)
                FileOutputStream(File(context.filesDir, ART_FILE)).use { out ->
                    scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
            } catch (e: Exception) {
                // 保存に失敗しても表示更新は続ける
            }
        }
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, LyricsWidgetProvider::class.java))
        if (ids.isNotEmpty()) {
            val views = buildViews(context, artwork)
            for (id in ids) manager.updateAppWidget(id, views)
        }
    }

    fun buildViews(context: Context, liveArtwork: Bitmap? = null): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val title = prefs.getString("title", "") ?: ""
        val artist = prefs.getString("artist", "") ?: ""
        val line = prefs.getString("line", "") ?: ""
        val views = RemoteViews(context.packageName, R.layout.widget_lyrics)
        val art = liveArtwork ?: try {
            val f = File(context.filesDir, ART_FILE)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        } catch (e: Exception) {
            null
        }
        if (art != null) {
            views.setImageViewBitmap(R.id.widget_art, art)
        } else {
            views.setImageViewResource(R.id.widget_art, R.mipmap.ic_launcher)
        }
        views.setTextViewText(
            R.id.widget_line,
            when {
                line.isNotBlank() -> line
                title.isNotBlank() -> title
                else -> "再生していません"
            }
        )
        views.setTextViewText(
            R.id.widget_title,
            when {
                line.isNotBlank() && title.isNotBlank() -> if (artist.isNotBlank()) "$title / $artist" else title
                title.isNotBlank() -> artist
                else -> "NissinGeppoMusic"
            }
        )
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        val pending = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        views.setOnClickPendingIntent(R.id.widget_root, pending)
        return views
    }
}
