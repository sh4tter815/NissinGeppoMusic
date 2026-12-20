package com.example.nissingeppomusic.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.nissingeppomusic.service.PlaybackService
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

class MusicPlayerManager(context: Context) {
    private val appContext = context.applicationContext
    // プレイヤーとセッションは PlaybackCore が所有し、PlaybackService と共有する
    val exoPlayer: ExoPlayer = PlaybackCore.player(appContext)

    var isPlaying by mutableStateOf(false)
    // 再生の読み込み中（バッファリング中）。選曲直後のぐるぐる表示に使う
    var isBuffering by mutableStateOf(false)
        private set
    var currentSongUri by mutableStateOf<String?>(null)
        private set
    var currentTitle by mutableStateOf("")
        private set
    var currentArtist by mutableStateOf("")
        private set
    var currentAlbum by mutableStateOf("")
        private set
    var currentAlbumArt by mutableStateOf<Bitmap?>(null)
        private set
    var currentFileInfo by mutableStateOf("不明")
    // 現在の曲の実測ビットレート(kbps)。0は不明（M211: エンハンサー自動有効化の判定用）
    var currentBitrateKbps by mutableStateOf(0)
        private set
    // 現在の曲のサンプルレート(Hz)とビット深度。0は不明（M213: ハイレゾ判定用）
    var currentSampleRate by mutableStateOf(0)
        private set
    var currentBitsPerSample by mutableStateOf(0)
        private set

    var currentPosition by mutableStateOf(0L)
        private set
    var duration by mutableStateOf(0L)
        private set
    /** duration が「どの曲の長さか」を示す。選曲直後は前の曲の長さが残るため、歌詞照合ではこちらで鮮度を確認する */
    var durationSongUri by mutableStateOf<String?>(null)
        private set

    private val prefManager = AppPreferenceManager(appContext)

    // 再生キュー（曲をタップしたとき、その一覧をそのままキューとして再生する）
    data class QueueItem(
        val uriString: String,
        val title: String,
        val artist: String,
        val album: String,
        val albumArt: Bitmap?,
        val filePath: String
    )

    var queue: List<QueueItem> = emptyList()
        private set
    var currentQueueIndex by mutableStateOf(-1)
        private set

    // 実際の再生順（シャッフル時はシャッフル後の順序）で並べたキュー。ラック表示用
    var playOrder by mutableStateOf<List<QueueItem>>(emptyList())
        private set
    var playOrderIndices by mutableStateOf<List<Int>>(emptyList())
        private set
    var playOrderCurrentPos by mutableStateOf(0)
        private set
    // リピート: 0=オフ, 1=全曲リピート, 2=1曲リピート
    var repeatMode by mutableStateOf(0)
        private set
    var shuffleEnabled by mutableStateOf(false)
        private set

    private val playerScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var progressJob: Job? = null
    private var queueBuildJob: Job? = null
    private var queueArtJob: Job? = null
    private var queueRequestId = 0

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlayingChanged: Boolean) {
                isPlaying = isPlayingChanged
                if (isPlayingChanged) {
                    startProgressTicker()
                } else {
                    stopProgressTicker()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    isPlaying = false
                    stopProgressTicker()
                    currentPosition = 0L
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // 曲が切り替わったら（自動送り・シャッフル含む）表示情報をキュー側に同期する
                val item = mediaItem ?: return
                val idx = queue.indexOfFirst { it.uriString == item.mediaId }
                if (idx >= 0) {
                    applyQueueItem(queue[idx], idx)
                    // M609: 曲切り替わり直後にキュー項目を差し替えると再生が点滅して止まるため、
                    // アートワークの付け替えはしない（表示側は currentAlbumArt を使う）
                    artworkItemIndex = idx
                }
                refreshPlayOrder()
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                refreshPlayOrder()
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                // MMR／MediaExtractor で形式情報が取れなかった曲向けの補完（M471）:
                // プレイヤーが実際に読み取った音声フォーマットからビットレートと
                // サンプルレートを埋め、エンハンサーの自動判定をやり直す。
                // （yt-dlp の Opus 入り m4a 等、システムの Retriever が読めない形式対策）
                if (currentBitrateKbps > 0 && currentSampleRate > 0) return
                if (exoPlayer.currentMediaItem?.mediaId != currentSongUri) return
                for (group in tracks.groups) {
                    if (group.type != androidx.media3.common.C.TRACK_TYPE_AUDIO || !group.isSelected) continue
                    for (i in 0 until group.length) {
                        if (!group.isTrackSelected(i)) continue
                        val f = group.getTrackFormat(i)
                        var filled = false
                        if (currentBitrateKbps == 0 && f.bitrate > 0) { currentBitrateKbps = f.bitrate / 1000; filled = true }
                        if (currentSampleRate == 0 && f.sampleRate > 0) { currentSampleRate = f.sampleRate; filled = true }
                        if (filled) {
                            val cur = queue.getOrNull(currentQueueIndex)
                            if (cur != null) {
                                val codec = when {
                                    f.sampleMimeType?.contains("opus", true) == true -> "Opus"
                                    f.sampleMimeType?.contains("mp4a", true) == true || f.sampleMimeType?.contains("aac", true) == true -> "AAC"
                                    f.sampleMimeType?.contains("flac", true) == true -> "FLAC"
                                    f.sampleMimeType?.contains("mpeg", true) == true -> "MP3"
                                    f.sampleMimeType?.contains("raw", true) == true -> "PCM"
                                    else -> null
                                }
                                currentFileInfo = formatAudioFileInfo(cur.filePath, cur.uriString, currentBitrateKbps, currentSampleRate, currentBitsPerSample, codec)
                            }
                            applyEnhancerAuto()
                        }
                        return
                    }
                }
            }
        })

        // リピート／シャッフルの保存値を復元
        repeatMode = prefManager.getRepeatMode().coerceIn(0, 2)
        exoPlayer.repeatMode = when (repeatMode) {
            1 -> Player.REPEAT_MODE_ALL
            2 -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        shuffleEnabled = prefManager.isShuffleEnabled()
        exoPlayer.shuffleModeEnabled = shuffleEnabled
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = playerScope.launch {
            while (true) {
                if (exoPlayer.isPlaying) {
                    val rawPos = exoPlayer.currentPosition
                    // M319: スピードを自前DSPで処理するため、プレイヤーの位置報告は
                    // 実コンテンツ位置より 1/speed 倍速く進む。speed を掛けて戻してから、
                    // M311: 変換のフレーム遅延ぶん「聞こえている位置」は後ろにあるので差し引く
                    val contentPos = (rawPos * PlaybackTuningConfig.speedFactor()).toLong()
                    val pos = (contentPos - PlaybackTuningConfig.latencyMs() - WideCenterConfig.latencyMs()).coerceAtLeast(0L)
                    // M229: プレイヤーの位置報告が小さく後退する揺れを吸収する（円盤・歌詞ワイプの逆行防止）。
                    // 300ms以内の後退は前回値を保持し、それ以上のジャンプ（シーク・曲の切り替わり等）はそのまま受け入れる
                    currentPosition = if (pos >= currentPosition || currentPosition - pos > 300L) pos else currentPosition
                    val realDuration = exoPlayer.duration
                    if (realDuration > 0) {
                        duration = realDuration
                        durationSongUri = currentSongUri
                    }
                }
                delay(200)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    /** アートワーク付きアートワークを埋め込むのは常に1曲だけにするための管理 */
    private var artworkItemIndex: Int = -1

    private fun buildMediaItem(item: QueueItem, withArtwork: Boolean): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(item.artist)
            .setAlbumTitle(item.album)
        if (withArtwork) {
            // 通知やランチャーの円盤にジャケットを出すため、再生中の曲にだけ
            // アートワークをメタデータへ埋め込む（640px・JPEG88）
            item.albumArt?.let { art ->
                try {
                    val scale = 640f / maxOf(art.width, art.height).coerceAtLeast(1)
                    val small = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            art,
                            (art.width * scale).toInt().coerceAtLeast(1),
                            (art.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        art
                    }
                    val stream = ByteArrayOutputStream()
                    small.compress(Bitmap.CompressFormat.JPEG, 88, stream)
                    metadata.setArtworkData(stream.toByteArray(), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                } catch (_: Exception) {
                }
            }
        }
        return MediaItem.Builder()
            .setUri(Uri.parse(item.uriString))
            .setMediaId(item.uriString)
            .setMediaMetadata(metadata.build())
            .build()
    }

    /** 曲が切り替わったら、アートワーク埋め込みを新しい再生曲へ付け替える */
    private fun moveArtworkTo(index: Int) {
        try {
            if (artworkItemIndex == index) return
            val prev = artworkItemIndex
            if (prev in queue.indices) {
                exoPlayer.replaceMediaItem(prev, buildMediaItem(queue[prev], withArtwork = false))
            }
            if (index in queue.indices && index != exoPlayer.currentMediaItemIndex) {
                // 再生中の曲を差し替えると0秒で止まるため、現在曲は差し替えない（M608）
                exoPlayer.replaceMediaItem(index, buildMediaItem(queue[index], withArtwork = true))
            }
            artworkItemIndex = index
        } catch (_: Exception) {
        }
    }

    private fun applyQueueItem(item: QueueItem, index: Int) {
        currentQueueIndex = index
        currentSongUri = item.uriString
        currentTitle = item.title
        currentArtist = item.artist
        currentAlbum = item.album
        currentAlbumArt = item.albumArt
        currentBitrateKbps = computeBitrateKbps(item.filePath)
        val srBits = computeSampleRateAndBits(item.filePath)
        currentSampleRate = srBits.first
        currentBitsPerSample = srBits.second
        currentFileInfo = formatAudioFileInfo(item.filePath, item.uriString, currentBitrateKbps, srBits.first, srBits.second)
        applyEnhancerAuto()
        currentPosition = 0L
        duration = exoPlayer.duration.coerceAtLeast(1000L)
    }

    /**
     * 選択中の曲の原画（最大1000px）が読み込めたら差し替える。
     * ホームの大円盤表示・セッション用アート・キュー内アートが差し替わる。
     * 今表示中のものより小さい画像では差し替えない。
     */
    fun upgradeCurrentArtwork(uriString: String, bitmap: Bitmap) {
        try {
            if (currentSongUri != uriString) return
            val current = currentAlbumArt
            if (current != null && current.width >= bitmap.width && current.height >= bitmap.height) return
            currentAlbumArt = bitmap
            val idx = currentQueueIndex
            if (idx in queue.indices && queue[idx].uriString == uriString) {
                val updated = queue.toMutableList()
                updated[idx] = updated[idx].copy(albumArt = bitmap)
                queue = updated
                if (artworkItemIndex == idx) {
                    exoPlayer.replaceMediaItem(idx, buildMediaItem(updated[idx], withArtwork = true))
                }
            }
        } catch (_: Exception) {}
    }

    fun playQueue(items: List<QueueItem>, startIndex: Int) {
        if (items.isEmpty()) return
        try {
            queue = items
            val start = startIndex.coerceIn(0, items.size - 1)
            // 表示（曲名・アート等）の同期は即時に行い、タップへの反応を先に見せる
            applyQueueItem(items[start], start)
            isBuffering = true
            // メディア通知を出すフォアグラウンドサービスを起動する
            try {
                ContextCompat.startForegroundService(
                    appContext,
                    Intent(appContext, PlaybackService::class.java)
                )
            } catch (_: Exception) {
            }
            // キュー全曲分のMediaItem構築は曲数が多いと重く、タップ直後に固まる原因になる。
            // 構築だけ裏スレッドで行い、終わってからプレイヤーへ渡す。
            // アートワーク画像は「再生中の1曲」にだけ埋め込む。全曲に埋め込むと
            // キュー全体が巨大化し、Bluetooth側がキュー取得で落ちる（BadParcelable）ため
            val myRequestId = ++queueRequestId
            queueBuildJob?.cancel()
            queueBuildJob = playerScope.launch {
                val mediaItems = withContext(Dispatchers.Default) {
                    items.mapIndexed { index, item ->
                        buildMediaItem(item, withArtwork = index == start)
                    }
                }
                // 待っている間に別の選曲が来ていたら、この結果は古いので捨てる。
                // 以前は「queue !== items」の同一性で判定していたが、原画差し替えが queue を
                // コピーに差し替えるため、初回選曲の構築結果まで誤って捨ててしまい、
                // 「1回目の選曲が読み込まれず、2回押すと切り替わる」不具合になっていた
                if (myRequestId != queueRequestId) return@launch
                artworkItemIndex = start
                exoPlayer.setMediaItems(mediaItems, start, 0L)
                exoPlayer.prepare()
                exoPlayer.play()
                isPlaying = true
            }
            // キュー内の他曲のアートが未読込なら裏で補完する（ラック表示用）。
            // 一覧の構築は高速化のため保存済みキャッシュしか使わないので、ここで取り直す
            queueArtJob?.cancel()
            queueArtJob = playerScope.launch {
                val artRepo = MusicRepository(appContext)
                // 重くならないよう、補完は最大20秒で打ち切る（残りは再生されたときに個別に読まれる）
                val artDeadline = System.currentTimeMillis() + 20_000L
                items.forEachIndexed { idx, item ->
                    if (System.currentTimeMillis() > artDeadline) return@launch
                    if (item.albumArt != null) return@forEachIndexed
                    val bmp = withContext(Dispatchers.IO) {
                        artRepo.loadArtworkForTrack(item.filePath, item.uriString)
                    }
                    if (bmp != null && myRequestId == queueRequestId && idx in queue.indices && queue[idx].uriString == item.uriString) {
                        val updated = queue.toMutableList()
                        updated[idx] = updated[idx].copy(albumArt = bmp)
                        queue = updated
                        if (idx == currentQueueIndex && currentAlbumArt == null) currentAlbumArt = bmp
                    }
                }
            }
        } catch (_: Exception) {}
    }

    /** 再生を止めて「楽曲未選択」の状態に戻す（ラックの左スワイプ停止用） */
    fun stopPlayback() {
        try {
            queueBuildJob?.cancel()
            queueArtJob?.cancel()
            stopProgressTicker()
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        } catch (_: Exception) {}
        queue = emptyList()
        currentQueueIndex = -1
        artworkItemIndex = -1
        playOrder = emptyList()
        playOrderIndices = emptyList()
        playOrderCurrentPos = 0
        currentSongUri = null
        currentTitle = ""
        currentArtist = ""
        currentAlbum = ""
        currentAlbumArt = null
        currentFileInfo = "不明"
        currentBitrateKbps = 0
        currentSampleRate = 0
        currentBitsPerSample = 0
        applyEnhancerAuto()
        currentPosition = 0L
        duration = 0L
        durationSongUri = null
        queueRequestId++
        isPlaying = false
        isBuffering = false
    }

    fun playSong(uriString: String, title: String, artist: String = "", album: String = "", albumArt: Bitmap? = null, filePath: String = "") {
        playQueue(listOf(QueueItem(uriString, title, artist, album, albumArt, filePath)), 0)
    }

    /**
     * 次に再生（M435）: キューを作り直さず、再生中の曲の直後に1曲だけ差し込む。
     * キューが空ならその曲だけを再生する
     */
    fun playNext(item: QueueItem) {
        try {
            if (queue.isEmpty() || currentQueueIndex < 0) {
                playQueue(listOf(item), 0)
                return
            }
            val insertAt = (currentQueueIndex + 1).coerceIn(0, queue.size)
            val updated = queue.toMutableList()
            updated.add(insertAt, item)
            queue = updated
            val playerIndex = (exoPlayer.currentMediaItemIndex + 1).coerceIn(0, exoPlayer.mediaItemCount)
            exoPlayer.addMediaItem(playerIndex, buildMediaItem(item, withArtwork = false))
            refreshPlayOrder()
        } catch (_: Exception) {}
    }

    // リピート切替: オフ → 全曲 → 1曲 → オフ…
    fun cycleRepeatMode() {
        repeatMode = (repeatMode + 1) % 3
        exoPlayer.repeatMode = when (repeatMode) {
            1 -> Player.REPEAT_MODE_ALL
            2 -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        prefManager.setRepeatMode(repeatMode)
        refreshPlayOrder()
    }

    fun toggleShuffle() {
        shuffleEnabled = !shuffleEnabled
        exoPlayer.shuffleModeEnabled = shuffleEnabled
        prefManager.setShuffleEnabled(shuffleEnabled)
        refreshPlayOrder()
    }

    /**
     * 実際の再生順（シャッフル時はシャッフル後の順序）でキューを並べ直す。
     * プレイヤーのタイムラインを前後に辿って、現在曲を中心に再生順リストを作る。
     * 全曲リピート時は端で折り返す。
     */
    fun refreshPlayOrder() {
        if (queue.isEmpty()) {
            playOrder = emptyList()
            playOrderIndices = emptyList()
            playOrderCurrentPos = 0
            return
        }
        try {
            val timeline = exoPlayer.currentTimeline
            val currentIdx = exoPlayer.currentMediaItemIndex
            if (timeline.isEmpty || currentIdx !in queue.indices) {
                playOrder = queue
                playOrderIndices = queue.indices.toList()
                playOrderCurrentPos = currentIdx.coerceIn(0, queue.size - 1)
                return
            }
            val shuffle = shuffleEnabled
            // 全曲リピート時は列挙も折り返す（現在曲に戻ってきたら止めるので重複しない）
            val repeatForWalk = if (repeatMode == 1) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF

            val prevList = mutableListOf<Int>()
            var p = currentIdx
            while (prevList.size < queue.size - 1) {
                val prev = timeline.getPreviousWindowIndex(p, repeatForWalk, shuffle)
                if (prev == -1 || prev == currentIdx) break
                prevList.add(prev)
                p = prev
            }
            val nextList = mutableListOf<Int>()
            var n = currentIdx
            while (nextList.size < queue.size - 1) {
                val next = timeline.getNextWindowIndex(n, repeatForWalk, shuffle)
                if (next == -1 || next == currentIdx) break
                nextList.add(next)
                n = next
            }
            val order = prevList.reversed() + listOf(currentIdx) + nextList
            playOrderIndices = order
            playOrder = order.map { queue[it] }
            playOrderCurrentPos = prevList.size
        } catch (e: Exception) {
            playOrder = queue
            playOrderIndices = queue.indices.toList()
            playOrderCurrentPos = currentQueueIndex.coerceIn(0, queue.size - 1)
        }
    }

    // ラックで選んだ再生順ポジションへジャンプして再生する
    fun playAtQueuePosition(position: Int) {
        val mediaIdx = playOrderIndices.getOrNull(position) ?: return
        try {
            exoPlayer.seekTo(mediaIdx, 0L)
            exoPlayer.play()
        } catch (_: Exception) {}
    }

    /** 詳細情報に出す形式ラベル。実測できた項目だけで組み立て、不明な項目は出さない（M472。
     *  以前は「44.1kHz ・ 32bit」決め打ち＋不明な拡張子も FLAC と表示していた） */
    private fun formatAudioFileInfo(
        filePath: String,
        uriString: String,
        kbps: Int = computeBitrateKbps(filePath),
        sampleRate: Int = 0,
        bits: Int = 0,
        codecLabel: String? = null
    ): String {
        val ext = filePath.substringAfterLast('.', "").uppercase()
        val format = codecLabel ?: when (ext) {
            "FLAC" -> "FLAC"
            "MP3" -> "MP3"
            "WAV" -> "WAV"
            "OGG" -> "OGG"
            "OPUS" -> "Opus"
            "M4A", "AAC", "MP4" -> "M4A"
            else -> ext.ifBlank { "不明" }
        }
        val parts = mutableListOf(format)
        if (sampleRate > 0) parts.add(if (sampleRate % 1000 == 0) "${sampleRate / 1000}kHz" else "${sampleRate / 1000.0}kHz")
        if (bits > 0) parts.add("${bits}bit")
        if (kbps > 0) parts.add("${kbps}kbps")
        return parts.joinToString(" ・ ")
    }

    // ビットレート(kbps)を実ファイルから計算する。
    // メタデータにビットレートがあればそれを使い、なければ「ファイルサイズ×8÷再生時間」で求める
    private fun computeBitrateKbps(filePath: String): Int {
        if (filePath.isBlank()) return 0
        return try {
            val mmr = android.media.MediaMetadataRetriever()
            try {
                mmr.setDataSource(filePath)
                val direct = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
                if (direct != null && direct > 0) {
                    direct / 1000
                } else {
                    val durationMs = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val sizeBytes = java.io.File(filePath).length()
                    if (durationMs > 0 && sizeBytes > 0) {
                        (sizeBytes * 8L * 1000L / durationMs / 1000L).toInt()
                    } else {
                        0
                    }
                }
            } finally {
                mmr.release()
            }
        } catch (e: Exception) {
            0
        }
    }

    /** サンプルレートとビット深度を実測する（M213: ハイレゾ判定用）。取れなければ 0 */
    private fun computeSampleRateAndBits(filePath: String): Pair<Int, Int> {
        if (filePath.isBlank()) return 0 to 0
        return try {
            val ex = android.media.MediaExtractor()
            try {
                ex.setDataSource(filePath)
                var sr = 0
                var bits = 0
                for (i in 0 until ex.trackCount) {
                    val f = ex.getTrackFormat(i)
                    val mime = f.getString(android.media.MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        if (f.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) sr = f.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
                        if (f.containsKey("bits-per-sample")) bits = f.getInteger("bits-per-sample")
                        break
                    }
                }
                sr to bits
            } finally {
                ex.release()
            }
        } catch (e: Exception) {
            0 to 0
        }
    }

    /** エンハンサーの実効状態を再計算する（M211）: 手動ON、または自動ON＆現曲が300kbps以下の圧縮音源なら有効 */
    fun applyEnhancerAuto() {
        EnhancerConfig.enabled = prefManager.isEnhancerEnabled() ||
            (prefManager.isEnhancerAutoCompressed() && currentBitrateKbps in 1..300)
    }

    /** 再生チューニングの反映先はチェーン内の PitchShiftProcessor（PlaybackTuningConfig
     *  経由で即反映）。M319: PlaybackParameters は常に等倍に保ち、media3 側の
     *  速度・音程変換（Sonic）を使わない（キー低下時と同じフリーズの再発防止）。 */
    fun applyPlaybackTuning() {
        exoPlayer.playbackParameters = androidx.media3.common.PlaybackParameters(1f, 1f)
    }

    fun seekTo(positionMs: Long) {
        try {
            exoPlayer.seekTo(positionMs)
            currentPosition = positionMs
        } catch (_: Exception) {}
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                exoPlayer.prepare()
            }
            exoPlayer.play()
        }
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun resume() {
        if (currentSongUri != null) {
            exoPlayer.play()
        }
    }

    fun stop() {
        exoPlayer.stop()
        isPlaying = false
        stopProgressTicker()
    }

    fun release() {
        // プレイヤーとセッションは PlaybackCore（サービス側）が所有するため、ここでは解放しない
        stopProgressTicker()
        playerScope.cancel()
    }
}
