package com.example.nissingeppomusic.data

import android.content.Context
import com.example.nissingeppomusic.ui.splitArtists
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Wi-Fi 先行キャッシュ（M349）。
 *
 * 起動時・アプリ復帰時に Wi-Fi（非従量回線）へ接続していたら、裏で少しずつ:
 * - アーティスト情報（画像＋説明文）: 未取得・不足分だけ取得する（差分更新）
 * - 全曲の歌詞: キャッシュが無い曲だけ取得する（差分更新）
 * を進める。中断してもキャッシュの有無がそのまま進捗になるので、次回は続きからになる。
 * 14日に1回は全体を取り直して最新化する（手動で選んだアーティスト画像は上書きされない。
 * 歌詞は新しい取得が成功した時だけ差し替える）。
 *
 * 状態（アーティストの最終試行時刻・全体更新の実施時刻）は filesDir/cache_warmup.json に持つ。
 */
object CacheWarmupManager {

    private const val FULL_REFRESH_INTERVAL_MS = 14L * 24 * 60 * 60 * 1000
    private const val ARTIST_RETRY_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var running = false

    private fun stateFile(context: Context) = File(context.filesDir, "cache_warmup.json")

    private fun readState(context: Context): JSONObject = try {
        val f = stateFile(context)
        if (f.exists()) JSONObject(f.readText()) else JSONObject()
    } catch (e: Exception) {
        JSONObject()
    }

    private fun writeState(context: Context, state: JSONObject) {
        try {
            stateFile(context).writeText(state.toString())
        } catch (e: Exception) {
            // 保存失敗時は次回また差分からやり直すだけなので無視する
        }
    }

    /** 起動時・アプリ復帰時に MainActivity から呼ばれる */
    fun onAppForeground(context: Context) {
        val appContext = context.applicationContext
        if (!AppPreferenceManager(appContext).isWifiPrecacheEnabled()) return
        if (NetworkGate.isMetered(appContext)) return
        if (running) return
        running = true
        scope.launch {
            try {
                runPass(appContext)
            } catch (e: Exception) {
                // 先行キャッシュの失敗は表に出さない
            } finally {
                running = false
            }
        }
    }

    private suspend fun runPass(context: Context) {
        val state = readState(context)
        val now = System.currentTimeMillis()
        val full = now - state.optLong("lastFullRefreshAt", 0L) >= FULL_REFRESH_INTERVAL_MS
        val tracks = try {
            MusicRepository(context).getMusicTracks()
        } catch (e: Exception) {
            return
        }
        if (tracks.isEmpty()) return

        // アーティスト情報（分割名で集める）
        val artistAttempts = state.optJSONObject("artistAttempts") ?: JSONObject()
        val artists = tracks.flatMap { splitArtists(it.artist) }.distinct()
        for (name in artists) {
            if (NetworkGate.isMetered(context)) return
            if (full) {
                ArtistInfoManager.fetchArtistInfo(context, name)
                artistAttempts.put(name, System.currentTimeMillis())
                delay(120)
            } else if (ArtistInfoManager.artistInfoCompleteness(context, name) < 2) {
                val lastTry = artistAttempts.optLong(name, 0L)
                if (now - lastTry >= ARTIST_RETRY_INTERVAL_MS) {
                    ArtistInfoManager.fetchArtistInfo(context, name)
                    artistAttempts.put(name, System.currentTimeMillis())
                    delay(120)
                }
            }
        }
        state.put("artistAttempts", artistAttempts)
        writeState(context, state)

        // 全曲の歌詞
        for (t in tracks) {
            if (NetworkGate.isMetered(context)) return
            LyricsManager.prefetchLyrics(context, t.label, t.artist, t.album, 0L, t.filePath, force = full)
            delay(150)
        }

        if (full) {
            state.put("lastFullRefreshAt", System.currentTimeMillis())
            writeState(context, state)
        }
    }
}
