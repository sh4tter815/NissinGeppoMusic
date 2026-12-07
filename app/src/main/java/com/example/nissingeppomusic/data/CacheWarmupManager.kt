package com.example.nissingeppomusic.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

    /** 差分更新の進行表示（M369）: 更新している間だけ、画面上部のインジケーターに出す */
    var statusText: String? by mutableStateOf(null)
        private set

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
        try {
            runPassInternal(context)
        } finally {
            statusText = null
        }
    }

    private suspend fun runPassInternal(context: Context) {
        val state = readState(context)
        val now = System.currentTimeMillis()
        val full = now - state.optLong("lastFullRefreshAt", 0L) >= FULL_REFRESH_INTERVAL_MS
        if (full) {
            // 開始時に記録する（M397: 途中でアプリを閉じても、次回また全体更新からやり直しにならないように）
            state.put("lastFullRefreshAt", now)
            writeState(context, state)
        }
        val tracks = try {
            MusicRepository(context).getMusicTracks()
        } catch (e: Exception) {
            return
        }
        if (tracks.isEmpty()) return

        // アーティスト情報（分割名で集める）: 取得が要る分だけ先に洗い出し、ある時だけ進行表示を出す（M369）
        val artistAttempts = state.optJSONObject("artistAttempts") ?: JSONObject()
        val artists = tracks.flatMap { splitArtists(it.artist) }.distinct()
        val artistWork = artists.filter { name ->
            full || (ArtistInfoManager.artistInfoCompleteness(context, name) < 2 &&
                now - artistAttempts.optLong(name, 0L) >= ARTIST_RETRY_INTERVAL_MS)
        }
        if (artistWork.isNotEmpty()) {
            for ((i, name) in artistWork.withIndex()) {
                statusText = "アーティストデータを更新中…（${i + 1}/${artistWork.size}）"
                if (NetworkGate.isMetered(context)) return
                ArtistInfoManager.fetchArtistInfo(context, name)
                artistAttempts.put(name, System.currentTimeMillis())
                delay(120)
            }
        }
        state.put("artistAttempts", artistAttempts)
        writeState(context, state)

        // 全曲の歌詞: 取得が要る曲だけを対象にする（M369）
        val lyricsWork = tracks.filter { LyricsManager.lyricsNeedsFetch(context, it.label, it.artist, it.album, it.filePath, force = full) }
        if (lyricsWork.isNotEmpty()) {
            for ((i, t) in lyricsWork.withIndex()) {
                statusText = "歌詞データを更新中…（${i + 1}/${lyricsWork.size}）"
                if (NetworkGate.isMetered(context)) return
                LyricsManager.prefetchLyrics(context, t.label, t.artist, t.album, 0L, t.filePath, force = full)
                delay(150)
            }
        }

        // YouTube サムネイル（M359）: 背景モードで使う分を先行取得する。
        // 対象は未登録の分だけ（取得済み・未発見は全体更新でも再検索しない。M397）
        // MusicBrainz の 1リクエスト/秒の制限に合わせて、曲ごとの間隔を空ける
        val thumbWork = tracks.filter { ThumbnailManager.thumbnailNeedsFetch(context, it.label, it.artist) }
        if (thumbWork.isNotEmpty()) {
            for ((i, t) in thumbWork.withIndex()) {
                statusText = "サムネイルを取得中…（${i + 1}/${thumbWork.size}）"
                if (NetworkGate.isMetered(context)) return
                try {
                    ThumbnailManager.fetchThumbnail(context, t.label, t.artist)
                } catch (e: Exception) {
                    // 1曲の失敗で残りを止めない
                }
                delay(1100)
            }
        }

    }
}
