package com.example.nissingeppomusic.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nissingeppomusic.ui.splitArtists
import com.example.nissingeppomusic.ui.needsYomiRegistration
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

    /** 関係者クレジットで新規に現れたアーティストの情報を、Wi-Fi（非従量回線）接続時だけ即取得する（M460） */
    fun warmupCreditArtists(context: Context, names: List<String>) {
        val appContext = context.applicationContext
        if (NetworkGate.isMetered(appContext)) return
        val targets = names.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (targets.isEmpty()) return
        scope.launch {
            for (name in targets) {
                try {
                    if (ArtistInfoManager.artistInfoCompleteness(appContext, name) < 2) {
                        ArtistInfoManager.fetchArtistInfo(appContext, name)
                    }
                } catch (e: Exception) {
                    // 1人の失敗で残りを止めない
                }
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

        // DBの曲レコード（M400: 取得状態と音声スペックの管理はこちらが正）
        val libraryDb = try {
            LibraryDatabase(context)
        } catch (e: Exception) {
            null
        }
        val records = libraryDb?.let {
            try {
                it.loadTracks()
            } catch (e: Exception) {
                null
            }
        } ?: emptyList()

        // 音声スペックの空欄埋め（M400）: ビットレート等が未取得の曲だけ端末内で読み取る（通信なし）
        if (libraryDb != null) {
            val specWork = records.filter { it.bitrateKbps == 0 && it.sampleRate == 0 && it.filePath.isNotBlank() }
            for (r in specWork) {
                fillAudioSpecs(libraryDb, r)
            }
        }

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

        // M634: 翻訳もWi-Fiのうちに取得しておく
        for (t in tracks) {
            if (NetworkGate.isMetered(context)) return
            try {
                val lines = LyricsManager.getSyncedLyrics(context, t.label, t.artist, t.album, 0L, t.filePath)
                if (!lines.isNullOrEmpty()) {
                    LyricsManager.translateToJapanese(context, t.label, t.artist, t.album, lines)
                }
            } catch (e: Exception) {}
            delay(150)
        }

        // VocaDBメタデータ（M424）: 英題とタグ。未取得と「未発見から30日経過した分」だけを対象にする
        if (libraryDb != null) {
            val vocaNow = System.currentTimeMillis()
            val vocaWork = records.filter { it.vocadbState == 0 || (it.vocadbState == 2 && vocaNow - it.vocadbMissAt >= 30L * 24 * 60 * 60 * 1000) }
            if (vocaWork.isNotEmpty()) {
                // VocaDBクレジットの自動登録は1曲につき1回だけ（M462）: 手動で消した分を復活させない
                val vocaCreditDone = (libraryDb.getMetaValue("vocadb_credits_done_v1") ?: "")
                    .split(',').mapNotNull { it.trim().toLongOrNull() }.toMutableSet()
                var vocaCreditDoneChanged = false
                for ((i, r) in vocaWork.withIndex()) {
                    statusText = "VocaDBデータを更新中…（${i + 1}/${vocaWork.size}）"
                    if (NetworkGate.isMetered(context)) return
                    try {
                        val meta = VocaDbManager.fetchSongMeta(r.title, r.artist)
                        if (meta != null) {
                            libraryDb.updateVocadbInfo(r.id, meta.vocadbId, meta.titleEn, meta.tags.joinToString(","), 1, 0L)
                            if (meta.credits.isNotEmpty() && r.id !in vocaCreditDone) {
                                libraryDb.addCreditsIgnore(r.id, meta.credits)
                                vocaCreditDone.add(r.id)
                                vocaCreditDoneChanged = true
                            }
                        } else {
                            libraryDb.updateVocadbInfo(r.id, 0, "", "", 2, System.currentTimeMillis())
                        }
                    } catch (e: Exception) {
                        // 通信失敗は未発見にせず、次回また試す
                    }
                    delay(150)
                }
                if (vocaCreditDoneChanged) {
                    libraryDb.setMetaValue("vocadb_credits_done_v1", vocaCreditDone.joinToString(","))
                }
            }
        }

        // VocaDBクレジットの一括自動登録（M485）: メタ取得済み（vocadbState=1）なのに
        // クレジット登録がまだの曲をまとめて対象にする。M462の自動登録はメタ取得と
        // 同じ周回でしか走らなかったため、それより前にメタ取得済みの曲が漏れていた。
        // 1曲につき1回だけ（手動で消した分は復活させない）
        if (libraryDb != null) {
            val creditDone = (libraryDb.getMetaValue("vocadb_credits_done_v1") ?: "")
                .split(',').mapNotNull { it.trim().toLongOrNull() }.toMutableSet()
            val creditWork = records.filter { it.vocadbState == 1 && it.id !in creditDone }
            if (creditWork.isNotEmpty()) {
                var creditChanged = false
                for ((i, r) in creditWork.withIndex()) {
                    statusText = "VocaDBクレジットを登録中…（${i + 1}/${creditWork.size}）"
                    if (NetworkGate.isMetered(context)) return
                    try {
                        val meta = VocaDbManager.fetchSongMeta(r.title, r.artist)
                        if (meta != null) {
                            if (meta.credits.isNotEmpty()) {
                                libraryDb.addCreditsIgnore(r.id, meta.credits)
                            }
                            creditDone.add(r.id)
                            creditChanged = true
                        }
                    } catch (e: Exception) {
                        // 通信失敗は次回また試す
                    }
                    delay(150)
                }
                if (creditChanged) {
                    libraryDb.setMetaValue("vocadb_credits_done_v1", creditDone.joinToString(","))
                }
            }
        }

        // 読み仮名の自動推定（M405）: 未登録で登録が必要な名前（曲・アーティスト・アルバム）に推定を付ける。
        // Kuromoji（オフライン）を先に試し、ダメなら Wikipedia の読みを引く。どちらも「推定」印つきで登録し、
        // 読み仮名なしフォルダに残してユーザーの確認を待つ。推定できなかった名前は30日あけて再挑戦する
        try {
            val apm = AppPreferenceManager(context)
            val yomiMapNow = apm.getYomiMap()
            val yomiAttempts = state.optJSONObject("yomiAttempts") ?: JSONObject()
            val yomiTargets = LinkedHashMap<String, String>()
            for (t in tracks) {
                if (needsYomiRegistration(t.label, yomiMapNow[t.packageName] ?: "")) yomiTargets[t.packageName] = t.label
                val artistName = t.artist
                if (artistName.isNotBlank()) {
                    val key = "artist::$artistName"
                    if (needsYomiRegistration(artistName, yomiMapNow[key] ?: "")) yomiTargets[key] = artistName
                }
                val albumName = t.album
                if (albumName.isNotBlank()) {
                    val key = "album::$albumName"
                    if (needsYomiRegistration(albumName, yomiMapNow[key] ?: "")) yomiTargets[key] = albumName
                }
            }
            val yomiNow = System.currentTimeMillis()
            val yomiWork = yomiTargets.filter { (key, _) -> yomiNow - yomiAttempts.optLong(key, 0L) >= 30L * 24 * 60 * 60 * 1000 }
            if (yomiWork.isNotEmpty()) {
                for ((i, entry) in yomiWork.entries.withIndex()) {
                    statusText = "読み仮名を推定中…（${i + 1}/${yomiWork.size}）"
                    if (NetworkGate.isMetered(context)) return
                    yomiAttempts.put(entry.key, System.currentTimeMillis())
                    val estimated = try { YomiEstimator.estimateYomi(entry.value) } catch (e: Exception) { null }
                    val yomi = estimated ?: try { ArtistInfoManager.wikipediaYomi(entry.value) } catch (e: Exception) { null }
                    if (!yomi.isNullOrBlank()) apm.setYomi(entry.key, yomi, estimated = true)
                }
                state.put("yomiAttempts", yomiAttempts)
                writeState(context, state)
            }
        } catch (e: Exception) {
            // 推定の失敗は先行キャッシュ全体を止めない
        }

        // MVサムネイル（M359。M400でDB管理へ）: 取得状態はDB（thumbState／thumbMissAt）で管理し、
        // 未取得と「未発見から30日経過した分」だけを対象にする。旧MD5キーのファイルは楽曲IDへ付け替える。
        // 取得元は MusicBrainz→ニコニコ の順（ThumbnailManager側。M414で画質優先に戻した）。間隔は MusicBrainz の制限に合わせる
        if (libraryDb != null && records.isNotEmpty()) {
            val nowMs = System.currentTimeMillis()
            val migratedMiss = HashMap<Long, Long>()
            for (r in records) {
                val missTs = ThumbnailManager.migrateLegacyFile(context, r.id, r.title, r.artist)
                if (missTs != null) {
                    migratedMiss[r.id] = missTs
                    if (r.thumbState == 0) {
                        try {
                            libraryDb.updateThumbState(r.id, 2, missTs, null)
                        } catch (e: Exception) {
                            // 状態が書けなくても移行自体は進める
                        }
                    }
                }
            }
            // M414: ニコニコ導入前に「未発見」になった曲は、初回だけ30日を待たずに探し直す
            val nicoRecheck = try {
                libraryDb.getMetaValue("nico_recheck_v1") != "1"
            } catch (e: Exception) {
                false
            }
            // M416: ニコニコ由来の小さいサムネイル（130×100）を .M 版（320×180）で取り直す（初回のみ）
            val nicoHires = try {
                libraryDb.getMetaValue("nico_hires_v1") != "1"
            } catch (e: Exception) {
                false
            }
            if (nicoHires) {
                var hiresCompleted = true
                val hiresTargets = records.filter { r ->
                    r.nicoId.isNotBlank() && ThumbnailManager.thumbFileForId(context, r.id).exists() &&
                        ThumbnailManager.thumbWidthForId(context, r.id) in 1..200
                }
                for ((i, r) in hiresTargets.withIndex()) {
                    statusText = "サムネイルを高画質化中…（${i + 1}/${hiresTargets.size}）"
                    if (NetworkGate.isMetered(context)) {
                        hiresCompleted = false
                        break
                    }
                    try {
                        ThumbnailManager.refetchNicoThumbHiRes(context, r.id, r.title, r.artist)
                    } catch (e: Exception) {
                        // 1曲の失敗で残りを止めない
                    }
                    delay(1100)
                }
                if (hiresCompleted) {
                    try {
                        libraryDb.setMetaValue("nico_hires_v1", "1")
                    } catch (e: Exception) {
                        // フラグが書けなくても高画質化自体は進める
                    }
                }
            }
            // M417: ニコニコ由来のサムネイル（幅400以下）を、VocaDB等の発見経路で
            // YouTube 高画質に差し替えられないか初回だけ探す
            // M417fix: 対象条件の nicoId 保存済み必須を外す（DB化前に取得した曲は nicoId が
            // 空で漏れていた）。幅400以下は実質ニコニコ由来だけなので幅だけで判定し、v2で再実行する
            // M417fix2: VocaDB検索の原曲優先化に合わせて v3 で再実行する
            val vocaUpgrade = try {
                libraryDb.getMetaValue("vocadb_upgrade_v3") != "1"
            } catch (e: Exception) {
                false
            }
            if (vocaUpgrade) {
                var upgradeCompleted = true
                val upgradeTargets = records.filter { r ->
                    ThumbnailManager.thumbFileForId(context, r.id).exists() &&
                        ThumbnailManager.thumbWidthForId(context, r.id) in 1..400
                }
                for ((i, r) in upgradeTargets.withIndex()) {
                    statusText = "サムネイルを高画質化中…（${i + 1}/${upgradeTargets.size}）"
                    if (NetworkGate.isMetered(context)) {
                        upgradeCompleted = false
                        break
                    }
                    try {
                        ThumbnailManager.upgradeThumbViaDiscovery(context, r.id, r.title, r.artist)
                    } catch (e: Exception) {
                        // 1曲の失敗で残りを止めない
                    }
                    delay(1100)
                }
                if (upgradeCompleted) {
                    try {
                        libraryDb.setMetaValue("vocadb_upgrade_v3", "1")
                    } catch (e: Exception) {
                        // フラグが書けなくても高画質化自体は進める
                    }
                }
            }
            // M594: ニコニコ由来の背景を iTunes 公式MV画像で取り直す（初回のみ。取れなければ既存のまま）
            val itunesUpgrade = try {
                libraryDb.getMetaValue("itunes_upgrade_v1") != "1"
            } catch (e: Exception) {
                false
            }
            if (itunesUpgrade) {
                var itunesCompleted = true
                val itunesTargets = records.filter { r ->
                    r.nicoId.isNotBlank() && ThumbnailManager.thumbFileForId(context, r.id).exists()
                }
                for ((i, r) in itunesTargets.withIndex()) {
                    statusText = "背景画像を iTunes で取り直し中…（${i + 1}/${itunesTargets.size}）"
                    if (NetworkGate.isMetered(context)) {
                        itunesCompleted = false
                        break
                    }
                    try {
                        ThumbnailManager.upgradeThumbViaItunes(context, r.id, r.title, r.artist)
                    } catch (e: Exception) {
                        // 1曲の失敗で残りを止めない
                    }
                    delay(1100)
                }
                if (itunesCompleted) {
                    try {
                        libraryDb.setMetaValue("itunes_upgrade_v1", "1")
                    } catch (e: Exception) {
                        // フラグが書けなくても取り直し自体は進める
                    }
                }
            }
            // M603: 埋め込み絵が無い曲（.noneマーカー）にジャケットを自動取得する
            val artDir = java.io.File(context.filesDir, "album_art")
            val jacketTargets = records.filter { r ->
                java.io.File(artDir, "track_${r.id}.none").exists() &&
                    !java.io.File(artDir, "track_${r.id}_hq.jpg").exists() &&
                    !java.io.File(artDir, "track_${r.id}_custom.jpg").exists()
            }
            for ((i, r) in jacketTargets.withIndex()) {
                statusText = "ジャケットを自動取得中…（${i + 1}/${jacketTargets.size}）"
                if (NetworkGate.isMetered(context)) break
                try {
                    ThumbnailManager.autoFetchArtwork(context, r.id, r.title, r.artist)
                } catch (e: Exception) {
                    // 1曲の失敗で残りを止めない
                }
                delay(1100)
            }
            val thumbWork = records.filter { r ->
                if (r.thumbState == 3) {
                    // アートワーク代用（M416）は自動取得の対象外
                    false
                } else if (ThumbnailManager.thumbFileForId(context, r.id).exists()) {
                    false
                } else {
                    val missAt = if (nicoRecheck) 0L else (migratedMiss[r.id] ?: if (r.thumbState == 2) r.thumbMissAt else 0L)
                    !(missAt > 0L && nowMs - missAt < 30L * 24 * 60 * 60 * 1000)
                }
            }
            if (thumbWork.isNotEmpty()) {
                for ((i, r) in thumbWork.withIndex()) {
                    statusText = "サムネイルを取得中…（${i + 1}/${thumbWork.size}）"
                    if (NetworkGate.isMetered(context)) return
                    try {
                        ThumbnailManager.fetchThumbnailById(context, r.id, r.title, r.artist)
                    } catch (e: Exception) {
                        // 1曲の失敗で残りを止めない
                    }
                    delay(1100)
                }
            }
            if (nicoRecheck) {
                try {
                    libraryDb.setMetaValue("nico_recheck_v1", "1")
                } catch (e: Exception) {
                    // 書けなくても次回また探し直すだけ
                }
            }
        }

    }

    /** 音声スペックを端末内で読み取ってDBへ書く（M400。読めなかった項目は0のまま空欄として残る） */
    private fun fillAudioSpecs(db: LibraryDatabase, r: TrackRecord) {
        var bitrate = 0
        var sampleRate = 0
        var bitDepth = 0
        try {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(r.filePath)
                bitrate = (retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000
                sampleRate = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
            } finally {
                retriever.release()
            }
        } catch (e: Exception) {
            // 読めない曲は空欄のまま（次回また試す）
        }
        try {
            val extractor = android.media.MediaExtractor()
            try {
                extractor.setDataSource(r.filePath)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = try {
                        format.getString(android.media.MediaFormat.KEY_MIME)
                    } catch (e: Exception) {
                        null
                    } ?: continue
                    if (!mime.startsWith("audio")) continue
                    if (sampleRate == 0 && format.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
                    }
                    // ビット深度はPCM系の符号化形式から分かる時だけ採る
                    if (bitDepth == 0 && format.containsKey(android.media.MediaFormat.KEY_PCM_ENCODING)) {
                        bitDepth = when (format.getInteger(android.media.MediaFormat.KEY_PCM_ENCODING)) {
                            android.media.AudioFormat.ENCODING_PCM_16BIT -> 16
                            android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                            android.media.AudioFormat.ENCODING_PCM_32BIT -> 32
                            android.media.AudioFormat.ENCODING_PCM_FLOAT -> 32
                            else -> 0
                        }
                    }
                    break
                }
            } finally {
                extractor.release()
            }
        } catch (e: Exception) {
            // 読めない曲は空欄のまま
        }
        if (bitrate == 0 && sampleRate == 0 && bitDepth == 0) return
        val hiRes = bitDepth >= 24 || sampleRate > 48000
        try {
            db.updateAudioSpecs(r.id, bitrate, sampleRate, bitDepth, hiRes)
        } catch (e: Exception) {
            // 書けなくても次回また試すだけ
        }
    }
}
