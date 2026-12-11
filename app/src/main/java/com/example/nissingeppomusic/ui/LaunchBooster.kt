package com.example.nissingeppomusic.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
    // 実行中の裏処理のラベル一覧（M283: 上部の読み込み表示に「何を読み込み中か」を出すため）
    private val busyLabels = mutableStateListOf<String>()

    val busyCount: Int get() = busyLabels.size
    /** 表示用ラベル: 最後に始まった処理のものを出す */
    val busyLabel: String? get() = busyLabels.lastOrNull()

    fun busyStart(label: String) { busyLabels.add(label) }
    fun busyEnd(label: String) { busyLabels.remove(label) }
    /** 進行表示用: 表示中ラベルの文言を差し替える（M396） */
    fun busyUpdate(oldLabel: String, newLabel: String) {
        val i = busyLabels.indexOf(oldLabel)
        if (i >= 0) busyLabels[i] = newLabel
    }

    /** 保存済みライブラリがあるか（M529: 構築中ダイアログを初回インストール時だけに限定する） */
    var hasSavedLibrary by mutableStateOf(false)
        private set

    /** 初回ロード: 保存済みレコードを即表示し、差分スキャンは裏で回して後から差し替える。
     *  M284: 差分スキャンは即時表示の完了を待たず、起動直後に並行して開始する
     *  （従来は即時表示側が全曲分のアートワーク読み込みを終えるまでスキャンが始まらず、
     *  ライブラリの更新が遅れてかかっていた）。スキャンが先に終わった場合は
     *  isEmpty() の判定で即時表示側の上書きを防ぐ */
    fun initialLoad(
        scope: CoroutineScope,
        repo: AppRepository,
        isEmpty: () -> Boolean,
        onFast: (List<AppInfo>) -> Unit,
        onFull: (List<AppInfo>) -> Unit
    ) {
        scope.launch {
            busyStart("ライブラリを更新中…")
            try {
                // M529: 差分更新は裏で静かに行い、完了したら一覧を差し替えるだけにする
                // （「更新中」ダイアログの表示は廃止）
                val full = repo.getInstalledApps()
                onFull(full)
            } finally {
                busyEnd("ライブラリを更新中…")
            }
        }
        scope.launch {
            hasSavedLibrary = withContext(Dispatchers.IO) { repo.hasSavedLibrary() }
            val fast = withContext(Dispatchers.IO) { repo.loadSavedTracksFast() }
            if (fast != null && isEmpty()) {
                onFast(fast)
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
    // M538: 全曲分のファイル存在確認をメインスレッドでやると表示直後に固まるのでIOへ逃がす
    val work = withContext(Dispatchers.IO) {
        val targets = allApps.distinctBy { it.label + "\u0001" + it.artist + "\u0001" + it.album }
        // 取得が要る曲だけを先に数える（進み具合を出すため。M396）
        targets.filter { t ->
            val fp = t.filePath.ifEmpty { t.packageName }
            val hasLocal = fp.startsWith("/") && java.io.File(fp.substringBeforeLast('.') + ".lrc").exists()
            !hasLocal && !LyricsManager.hasLyricsCache(context, t.label, t.artist, t.album)
        }
    }
    if (work.isEmpty()) return@LaunchedEffect
    var label = "歌詞データを読み込み中…（0/${work.size}）"
    booster.busyStart(label)
    try {
        for ((i, t) in work.withIndex()) {
            val next = "歌詞データを読み込み中…（${i + 1}/${work.size}）"
            booster.busyUpdate(label, next)
            label = next
            val fp = t.filePath.ifEmpty { t.packageName }
            LyricsManager.getSyncedLyrics(context, t.label, t.artist, t.album, 0L, fp)
            delay(300)
        }
    } finally {
        booster.busyEnd(label)
    }
}
}
