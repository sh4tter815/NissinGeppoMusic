package com.example.nissingeppomusic.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.LyricsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 起動高速化まわり（M173 を M198 で集約）。
 * 初回ロード（保存済みレコードを即表示→差分スキャンを裏で実行）と、
 * バックグラウンド処理中サインのカウンタ、歌詞プリキャッシュを持つ。
 */
class LaunchBooster {
    var busyCount by mutableIntStateOf(0)
        private set

    fun busyStart() { busyCount++ }
    fun busyEnd() { busyCount-- }

    /** 初回ロード: 保存済みレコードを即表示し、差分スキャンは裏で回して後から差し替える */
    fun initialLoad(
        scope: CoroutineScope,
        repo: AppRepository,
        isEmpty: () -> Boolean,
        onFast: (List<AppInfo>) -> Unit,
        onFull: (List<AppInfo>) -> Unit
    ) {
        scope.launch {
            val fast = withContext(Dispatchers.IO) { repo.loadSavedTracksFast() }
            if (fast != null && isEmpty()) {
                onFast(fast)
            }
            busyStart()
            try {
                onFull(repo.getInstalledApps())
            } finally {
                busyEnd()
            }
        }
    }
}

/** 歌詞キャッシュの事前取得: 未取得の曲を裏で順に取得する（初回は全曲、以降は差分のみ） */
@Composable
fun LyricsPrecacheEffect(
    allApps: List<AppInfo>,
    context: Context,
    booster: LaunchBooster
) {
var done by remember { mutableStateOf(false) }
LaunchedEffect(allApps) {
    if (allApps.isEmpty() || done) return@LaunchedEffect
    done = true
    val targets = allApps.distinctBy { it.label + "\u0001" + it.artist + "\u0001" + it.album }
    booster.busyStart()
    try {
        for (t in targets) {
            val fp = t.filePath.ifEmpty { t.packageName }
            val hasLocal = fp.startsWith("/") && java.io.File(fp.substringBeforeLast('.') + ".lrc").exists()
            if (hasLocal) continue
            if (LyricsManager.hasLyricsCache(context, t.label, t.artist, t.album)) continue
            LyricsManager.getSyncedLyrics(context, t.label, t.artist, t.album, 0L, fp)
            delay(300)
        }
    } finally {
        booster.busyEnd()
    }
}
}
