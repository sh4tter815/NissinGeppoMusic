package com.example.nissingeppomusic.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import android.graphics.drawable.ColorDrawable
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.nissingeppomusic.data.AppPreferenceManager
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import androidx.core.content.res.ResourcesCompat
import com.example.nissingeppomusic.R
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.ui.LyricsPvLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.nissingeppomusic.ui.components.parseFontFamily
import com.example.nissingeppomusic.data.LyricsManager
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideListMusic
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.draw.blur
import com.example.nissingeppomusic.ui.LyricEffectsData
import com.example.nissingeppomusic.ui.splitLyricUnits
import com.example.nissingeppomusic.ui.lyricInterludeThresholdMs
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 対象ランチャーのホーム画面の上に、アートワーク＋PV歌詞を表示する常駐オーバーレイ。
 * 表示はタッチ透過。ホーム画面が見えている間だけ出す。
 */
class LyricsOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var windowManager: WindowManager? = null
    // PVオーバーレイ（対象ランチャーのホーム画面の上にアートワーク＋PVを出す）用
    private val pvFullLinesState = mutableStateOf<List<LyricLine>>(emptyList())
    private val pvFullPosState = mutableStateOf(0L)
    private val pvArtState = mutableStateOf<android.graphics.Bitmap?>(null)
    private val pvAccentState = mutableStateOf(androidx.compose.ui.graphics.Color(0xFFE53935))
    private val pvFontScaleState = mutableStateOf(1f)
    private val pvBaseColorState = mutableStateOf(androidx.compose.ui.graphics.Color.White)
    private val pvBgOverlayState = mutableStateOf("off")
    private val pvWallpaperState = mutableStateOf<android.graphics.Bitmap?>(null)
    private var lastWallpaperPath: String? = null
    private val pvRubyState = mutableStateOf(true)
    private val pvInterludeArtState = mutableStateOf(true)
    private var pvOverlayView: ComposeView? = null
    private var pvOverlayOwner: OverlayLifecycleOwner? = null
    private var pvOverlayAttached = false
    private var lyricsButtonView: ComposeView? = null
    private var lyricsButtonOwner: OverlayLifecycleOwner? = null
    private var lyricsButtonAttached = false
    // 一行／複数行モード用の歌詞だけの窓（PV窓とは別）
    private var linesOverlayView: ComposeView? = null
    private var linesOverlayOwner: OverlayLifecycleOwner? = null
    private var linesOverlayAttached = false
    private var discOverlayView: ComposeView? = null
    private var discOverlayOwner: OverlayLifecycleOwner? = null
    private var discOverlayAttached = false
    private var discOverlayParams: WindowManager.LayoutParams? = null
    private var discAppliedRect: Triple<Int, Int, Int>? = null
    private var discAppliedTouch: Boolean? = null
    @Volatile private var discRectLeft: Int = -1
    @Volatile private var discRectTop: Int = -1
    @Volatile private var discRectSize: Int = 0
    @Volatile private var discRackOpen: Boolean = false
    // オーバーレイ側のウィジェット自身のラックが開いているか（開いている間は窓を全画面に広げる）
    private var discOwnRackOpen: Boolean = false
    private val linesOverlayModeState = mutableStateOf("pv")
    // オーバーレイ編集モード（5回タップで入る。他アプリを見ながら位置・サイズを調整する）
    private var pvOverlayParams: WindowManager.LayoutParams? = null
    private val pvEditState = mutableStateOf(false)
    private val pvOverlayOffsetXState = mutableStateOf(0f)
    private val pvOverlayOffsetYState = mutableStateOf(0f)
    private val pvOverlayWidthState = mutableStateOf(0f)
    private val pvOverlayHeightState = mutableStateOf(0f)
    private var pvHandleStartX = 0f
    private var pvHandleStartY = 0f
    private var pvHandleStartW = 0f
    private var pvHandleStartH = 0f
    private var editChromeView: View? = null
    private var editChromeParams: WindowManager.LayoutParams? = null
    private var pvCatcherView: View? = null
    private var pvTapCount = 0
    private var pvFirstTapMs = 0L
    // 対象ランチャーからの「ホーム画面が見えている」信号
    @Volatile private var homeSignalPkg: String? = null
    @Volatile private var homeSignalVisible: Boolean = false
    @Volatile private var homeSignalAtMs: Long = 0L
    private val pvFontState = mutableStateOf<FontFamily?>(null)
    private val pvEnFontState = mutableStateOf<FontFamily?>(null)
    private val pvBoldState = mutableStateOf(false)

    private var currentLine = ""
    private var accentColorInt: Int = Color.rgb(229, 57, 53)
    // アクセント設定が「自動」（空文字）のとき true。この場合はアートワーク抽出色を使う
    private var accentIsAuto: Boolean = true

    private var trackKey = ""
    private var trackTitle = ""
    private var trackArtist = ""
    private var trackAlbum = ""
    private var trackDurationMs = 0L
    private var lyricLines: List<LyricLine> = emptyList()
    private var lyricOffsetMs = 0L
    private var fetchJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isAlive = true
        lastHeartbeatMs = SystemClock.elapsedRealtime()
        startForegroundWithNotification()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        try {
            startPvSettingsLoop()
            startSessionLoops()
        } catch (e: Exception) {
            // 窓やセッションの初期化に失敗しても、前景化したサービス自体は生かしておく（次回 start で修復する）
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 前景化を最初に済ませる（startForegroundService の制限時間に間に合わせるため、修復より先に呼ぶ）
        startForegroundWithNotification()
        // 対象ランチャーからの「ホーム画面が見えている」信号（PVオーバーレイの表示判定に使う）
        if (intent?.action == ACTION_HOME_VISIBILITY) {
            homeSignalPkg = intent.getStringExtra(EXTRA_PKG)
            homeSignalVisible = intent.getBooleanExtra(EXTRA_HOME_VISIBLE, false)
            homeSignalAtMs = SystemClock.elapsedRealtime()
            // オーバーレイ円盤用: ランチャー側の円盤の位置・大きさとラック開閉状態（付いてない信号では保持）
            if (intent.hasExtra("disc_size")) {
                discRectLeft = intent.getIntExtra("disc_left", -1)
                discRectTop = intent.getIntExtra("disc_top", -1)
                discRectSize = intent.getIntExtra("disc_size", 0)
                discRackOpen = intent.getBooleanExtra("rack_open", false)
            }
        }
        // 信号だけで起動された場合、表示機能が全部OFFなら通知だけ残らないよう即座に止める
        if (intent?.action == ACTION_HOME_VISIBILITY) {
            val apm = AppPreferenceManager(this)
            if (!apm.isPvOverlayEnabled() && intent.getStringExtra(EXTRA_PKG) != "com.example.nissingeppolauncher") {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        // 起動のたびに表示判定をやり直す（音楽アプリが前面に来た直後にボタンが残るのを防ぐ）
        try { updatePvOverlayVisibility() } catch (e: Exception) { }
        return START_STICKY
    }

    override fun onDestroy() {
        isAlive = false
        serviceScope.cancel()
        detachPvOverlay()
        detachLyricsButton()
        detachDiscOverlay()
        super.onDestroy()
    }

    private fun startForegroundWithNotification() {
        val channelId = "lyrics_overlay"
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(channelId) == null) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "歌詞オーバーレイ", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val notification: Notification = Notification.Builder(this, channelId)
            .setContentTitle("歌詞オーバーレイを表示中")
            .setContentText("対象アプリのホーム画面に歌詞を表示しています")
            .setSmallIcon(applicationInfo.icon)
            .setOngoing(true)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(9201, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(9201, notification)
            }
        } catch (e: Exception) {
            try {
                startForeground(9201, notification)
            } catch (e2: Exception) {
                // 前景化に失敗してもオーバーレイ自体は続ける
            }
        }
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()










    // PVオーバーレイの表示設定（フォント・太字・色・ルビ等）を定期的に設定から読み直す
    private fun startPvSettingsLoop() {
        serviceScope.launch {
            LyricEffectsData.init(this@LyricsOverlayService)
            while (true) {
                val apm = AppPreferenceManager(this@LyricsOverlayService)
                pvFontScaleState.value = apm.getPvFontScale()
                pvRubyState.value = apm.isPvRubyEnabled()
                pvInterludeArtState.value = apm.isPvInterludeArtEnabled()
                pvBaseColorState.value = when (apm.getPvTextColor()) {
                    "accent" -> pvAccentState.value
                    "black" -> androidx.compose.ui.graphics.Color.Black
                    else -> androidx.compose.ui.graphics.Color.White
                }
                val jpChoice = apm.getLyricsPvFont()
                pvFontState.value = parseFontFamily(jpChoice, if (jpChoice == "custom") apm.getCustomFontPath() else null)
                val enChoice = apm.getLyricsEnFont()
                pvEnFontState.value = if (enChoice == "same") pvFontState.value else parseFontFamily(enChoice, if (enChoice == "custom") apm.getLyricsEnCustomFontPath() else null)
                pvBoldState.value = apm.isLyricsBoldHome()
                val accentHex = apm.getAccentColorHex()
                accentIsAuto = accentHex.isBlank()
                if (!accentIsAuto) {
                    accentColorInt = try { Color.parseColor(accentHex) } catch (e: Exception) { accentColorInt }
                }
                pvBgOverlayState.value = apm.getBackgroundOverlay()
                if (pvBgOverlayState.value == "wallpaper") {
                    val path = apm.getCustomBackgroundPath()
                    if (path != lastWallpaperPath) {
                        lastWallpaperPath = path
                        pvWallpaperState.value = try {
                            path?.let { java.io.File(it) }?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }
                        } catch (e: Exception) { null }
                    }
                }
                // 前面アプリの変化に追随して表示判定をやり直す（ボタンの残留防止）
                try { updatePvOverlayVisibility() } catch (e: Exception) { }
                delay(5000)
            }
        }
    }

    private fun activeController(): android.media.session.MediaController? {
        return try {
            val msm = getSystemService(MediaSessionManager::class.java) ?: return null
            val comp = ComponentName(this, LauncherMediaListenerService::class.java)
            val controllers = msm.getActiveSessions(comp)
            controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()
        } catch (e: Exception) {
            null
        }
    }

    private fun startSessionLoops() {
        // 曲情報のポーリング（変わったら歌詞を取り直す）
        serviceScope.launch {
            while (true) {
                try {
                    val metadata = activeController()?.metadata
                    val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
                    val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
                    val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
                    val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
                    val key = "$title|$artist|$album"
                    if (key != trackKey) {
                        pvArtState.value = try {
                            metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                        } catch (e: Exception) { null }
                        // アートワークが取れたら色を抽出する。自動モードなら自分のアクセントに使い、
                        // ランチャーへも共有する（アプリ本体を開いていない再生中でも色と背景が渡るように）
                        val newArt = pvArtState.value
                        if (newArt != null) {
                            try {
                                val palette = com.example.nissingeppomusic.ui.extractArtworkColors(newArt)
                                if (accentIsAuto) {
                                    accentColorInt = palette.primary.toArgb()
                                }
                                com.example.nissingeppomusic.ui.sendPaletteToLauncher(
                                    this@LyricsOverlayService,
                                    palette.primary, palette.secondary, palette.third, palette.background,
                                    "$title|$artist"
                                )
                                // オーバーレイ円盤（ウィジェット）へ渡す色も同じ抽出結果で更新する
                                OverlayDiscState.accentArgb.value = accentColorInt
                                OverlayDiscState.subArgb.value = palette.secondary.toArgb()
                                OverlayDiscState.thirdArgb.value = palette.third.toArgb()
                                OverlayDiscState.paletteKey.value = key
                            } catch (e: Exception) { }
                        }
                        trackKey = key
                        trackTitle = title
                        trackArtist = artist
                        trackAlbum = album
                        trackDurationMs = duration
                        lyricLines = emptyList()
                        currentLine = ""
                        fetchJob?.cancel()
                        if (title.isNotBlank()) {
                            fetchJob = serviceScope.launch {
                                delay(600)
                                // アプリ内と同じ歌詞になるよう、ローカルライブラリから曲を引き当てて
                                // ファイルパスとライブラリ側の曲名・アーティスト・アルバムで取得する
                                // （同フォルダの .lrc 優先とキャッシュのキーがアプリ内と一致する）
                                val localTrack = try {
                                    val tracks = com.example.nissingeppomusic.data.MusicRepository(this@LyricsOverlayService).getMusicTracks()
                                    tracks.firstOrNull { it.label == title && (artist.isBlank() || it.artist == artist) }
                                        ?: tracks.firstOrNull { it.label == title }
                                } catch (e: Exception) { null }
                                val lines = LyricsManager.getSyncedLyrics(
                                    this@LyricsOverlayService,
                                    localTrack?.label ?: title,
                                    localTrack?.artist ?: artist,
                                    localTrack?.album ?: album,
                                    duration,
                                    localTrack?.filePath
                                )
                                if (trackKey == key) {
                                    lyricLines = lines ?: emptyList()
                                    pvFullLinesState.value = lyricLines
                                    lyricOffsetMs = AppPreferenceManager(this@LyricsOverlayService)
                                        .getLyricOffsetMs(title, artist)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    // セッションが読めないときは表示を維持する
                }
                delay(1500)
            }
        }
        // 再生位置のポーリング（現在の行を割り出す）
        serviceScope.launch {
            while (true) {
                try {
                    lastHeartbeatMs = SystemClock.elapsedRealtime()
                    val lines = lyricLines
                    if (lines.isNotEmpty()) {
                        val ps = activeController()?.playbackState
                        if (ps != null) {
                            val nowMs = SystemClock.elapsedRealtime()
                            val playing = ps.state == PlaybackState.STATE_PLAYING
                            val reportedMs = if (playing) {
                                ps.position + ((nowMs - ps.lastPositionUpdateTime) * ps.playbackSpeed).toLong()
                            } else {
                                ps.position
                            }
                            val posMs = reportedMs + lyricOffsetMs
                            val curIdx = lines.indexOfLast { it.timeMs <= posMs }
                            val curLine = lines.getOrNull(curIdx)
                            val nextLine = lines.getOrNull(curIdx + 1)
                            val inInterlude = when {
                                curLine == null -> nextLine != null && (nextLine.timeMs - posMs) > lyricInterludeThresholdMs(lines)
                                nextLine == null -> (posMs - curLine.timeMs) > 15000
                                else -> (nextLine.timeMs - curLine.timeMs) > lyricInterludeThresholdMs(lines) && (posMs - curLine.timeMs) > 10000
                            }
                            val newLine = when {
                                inInterlude -> "♪"
                                curLine != null -> curLine.text
                                else -> ""
                            }
                            if (newLine != currentLine) {
                                currentLine = newLine
                            }
                            pvFullPosState.value = posMs
                            pvAccentState.value = androidx.compose.ui.graphics.Color(accentColorInt)
                            updatePvOverlayVisibility()
                        }
                    } else if (currentLine.isNotEmpty()) {
                        currentLine = ""
                        pvFullLinesState.value = emptyList()
                        updatePvOverlayVisibility()
                    }
                } catch (e: Exception) {
                    // 読めないときは表示を維持する
                }
                val pmNow = getSystemService(Context.POWER_SERVICE) as PowerManager
                val screenOff = !pmNow.isInteractive
                val saving = screenOff || AppPreferenceManager(this@LyricsOverlayService).isPowerSaveActive(this@LyricsOverlayService)
                delay(
                    when {
                        screenOff -> 1000L
                        saving -> 500L
                        else -> 120L
                    }
                )
            }
        }
    }


    private var appliedFontKey: String? = null
    private var lyricTypeface: Typeface = Typeface.DEFAULT
    private var enTypeface: Typeface? = null







    // ===== PVオーバーレイ（対象ランチャーのホーム画面の上にだけ出す） =====

    /** オーバーレイ対象ランチャー: 設定値があればそれ、無ければ現在のデフォルトホームアプリ */
    private fun overlayTargetPkg(): String {
        val pref = AppPreferenceManager(this).getOverlayTargetLauncher()
        if (pref.isNotBlank()) return pref
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = try { packageManager.resolveActivity(homeIntent, 0) } catch (e: Exception) { null }
        return resolved?.activityInfo?.packageName ?: "com.example.nissingeppolauncher"
    }

    /** 使用状況アクセスがある場合だけ、直近の前面アプリを返す（他社ランチャー向けの汎用判定） */
    private fun usageForegroundPkg(): String? {
        return try {
            val ops = getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
            val mode = ops.unsafeCheckOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName
            )
            if (mode != android.app.AppOpsManager.MODE_ALLOWED) return null
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 30000, now)
            val ev = android.app.usage.UsageEvents.Event()
            var last: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                if (ev.eventType == android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND) last = ev.packageName
            }
            last
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 対象ランチャーの「ホーム画面」が見えているか。
     * 対象ランチャー自身からの信号が新しければそれを正とする（ドロワーや他ページでは信号が切れる）。
     * 信号が無い対象（他社ランチャー）は使用状況アクセスによる前面判定にフォールバックする。
     */
    private fun targetHomeVisible(): Boolean {
        val target = overlayTargetPkg()
        val fresh = SystemClock.elapsedRealtime() - homeSignalAtMs < 15000L
        if (fresh && homeSignalPkg == target) return homeSignalVisible
        return usageForegroundPkg() == target
    }

    /**
     * オーバーレイ円盤専用の「ホーム画面が見えているか」。
     * 使用状況アクセスの判定は HyperOS のタスク一覧などで誤判定して他のアプリの上に
     * 円盤が残ることがあるため、円盤は対象ランチャーからの新しい信号があるときだけ出す。
     */
    private fun discHomeVisible(): Boolean {
        val target = overlayTargetPkg()
        val fresh = SystemClock.elapsedRealtime() - homeSignalAtMs < 15000L
        return fresh && homeSignalPkg == target && homeSignalVisible
    }

    private fun updatePvOverlayVisibility() {
        val mode = AppPreferenceManager(this).getPvOverlayMode()
        val show = mode == "pv" &&
            !launcherInForeground &&
            trackTitle.isNotBlank() &&
            pvFullLinesState.value.isNotEmpty() &&
            targetHomeVisible()
        if (show && !pvOverlayAttached) attachPvOverlay()
        else if (!show && pvOverlayAttached) detachPvOverlay()
        // 一行／複数行モード: PV窓ではなく歌詞だけの小さい窓を出す
        linesOverlayModeState.value = mode
        val showLines = (mode == "line" || mode == "multi") &&
            !launcherInForeground &&
            trackTitle.isNotBlank() &&
            pvFullLinesState.value.isNotEmpty() &&
            targetHomeVisible()
        if (showLines && !linesOverlayAttached) attachLinesOverlay()
        else if (!showLines && linesOverlayAttached) detachLinesOverlay()
        updateLyricsButtonVisibility()
        try { updateDiscOverlayVisibility() } catch (e: Exception) { }
    }

    // 歌詞ボタン（オーバーレイ版）: ホーム画面が見えている間だけ右上に出す。
    // タップで音楽アプリの歌詞ページを開き、長押しで歌詞を取り直す（本体のボタンと同じ役割）
    private fun updateLyricsButtonVisibility() {
        val show = AppPreferenceManager(this).getPvOverlayMode() != "off" && !launcherInForeground && trackTitle.isNotBlank() && targetHomeVisible()
        if (show && !lyricsButtonAttached) attachLyricsButton()
        else if (!show && lyricsButtonAttached) detachLyricsButton()
    }

    @OptIn(ExperimentalFoundationApi::class)
    private fun attachLyricsButton() {
        val wm = windowManager ?: getSystemService(WindowManager::class.java)?.also { windowManager = it } ?: return
        if (!Settings.canDrawOverlays(this)) return
        try {
            val owner = OverlayLifecycleOwner()
            owner.performCreate()
            lyricsButtonOwner = owner
            val view = ComposeView(this).apply {
                setViewTreeLifecycleOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setBackgroundColor(Color.TRANSPARENT)
                setContent {
                    Box(
                        modifier = androidx.compose.ui.Modifier
                            .size(40.dp)
                            .combinedClickable(
                                onClick = { onLyricsButtonTap() },
                                onLongClick = { refreshOverlayLyrics() }
                            ),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        LucideIcon(
                            icon = LucideListMusic,
                            size = 24.dp,
                            color = pvAccentState.value,
                            modifier = androidx.compose.ui.Modifier.blur(6.dp)
                        )
                        LucideIcon(
                            icon = LucideListMusic,
                            size = 24.dp,
                            color = pvAccentState.value
                        )
                    }
                }
            }
            val density = resources.displayMetrics.density
            val statusBarH = try {
                val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
                if (resId > 0) resources.getDimensionPixelSize(resId) else (24 * density).toInt()
            } catch (e: Exception) {
                (24 * density).toInt()
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = (22 * density).toInt()
                y = statusBarH + (48 * density).toInt()
            }
            wm.addView(view, params)
            lyricsButtonView = view
            lyricsButtonAttached = true
            owner.performResume()
        } catch (e: Exception) {
            lyricsButtonAttached = false
        }
    }

    private fun detachLyricsButton() {
        val view = lyricsButtonView
        if (view != null && lyricsButtonAttached) {
            try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                // 既に外れていたら何もしない
            }
        }
        lyricsButtonAttached = false
        lyricsButtonView = null
        lyricsButtonOwner?.performDestroy()
        lyricsButtonOwner = null
    }

    private fun onLyricsButtonTap() {
        try {
            AppPreferenceManager(this).requestOpenLyrics()
            val intent = Intent(this, com.example.nissingeppomusic.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
        } catch (e: Exception) {
            // 起動できなくてもサービスは継続する
        }
    }

    // 歌詞ボタンの長押し: キャッシュを無効化し、ポーリング側で取り直させる
    private fun refreshOverlayLyrics() {
        try {
            LyricsManager.invalidateCache(this, trackTitle, trackArtist, trackAlbum)
        } catch (e: Exception) {
            // キャッシュが無くても取り直しは進める
        }
        trackKey = ""
    }

    // ランチャーへPVオーバーレイの表示状態を知らせる（円盤を下げる判定に使う。段階③の先行配線）
    private fun notifyLauncherPvState(showing: Boolean) {
        try {
            val intent = Intent(ACTION_PV_STATE).apply {
                setPackage("com.example.nissingeppolauncher")
                putExtra("pv_showing", showing)
            }
            sendBroadcast(intent)
        } catch (e: Exception) {
            // ランチャーが無くても何もしない
        }
    }

    // ===== オーバーレイ円盤（ランチャーの左円の場所に、音楽アプリ側から出す円盤） =====

    private fun notifyLauncherDiscState(showing: Boolean) {
        try {
            val intent = Intent(ACTION_DISC_STATE).apply {
                setPackage("com.example.nissingeppolauncher")
                putExtra("disc_showing", showing)
            }
            sendBroadcast(intent)
        } catch (e: Exception) {
            // ランチャーが無くても何もしない
        }
    }

    private fun updateDiscOverlayVisibility() {
        // 円盤の中身はウィジェット自身がセッションを見て描くので、ここでは表示の着脱と
        // 窓の幾何・幾何状態の受け渡しだけを行う
        OverlayDiscState.pvShowing.value = pvOverlayAttached
        updateDiscGeometryStates()
        val show = !launcherInForeground &&
            trackTitle.isNotBlank() &&
            discRectSize > 0 &&
            (!discRackOpen || discOwnRackOpen) &&
            discHomeVisible()
        if (show && !discOverlayAttached) {
            attachDiscOverlay()
        } else if (!show && discOverlayAttached) {
            detachDiscOverlay()
        } else if (show && discOverlayAttached) {
            // 位置・大きさ・タッチ可否が変わっていたら窓へ反映し、表示中信号の鮮度も保つ
            val touch = AppPreferenceManager(this).isOverlayDiscTouchEnabled()
            val rect = Triple(discRectLeft, discRectTop, discRectSize)
            if (!discOwnRackOpen && (rect != discAppliedRect || touch != discAppliedTouch)) {
                val params = discOverlayParams
                val view = discOverlayView
                if (params != null && view != null) {
                    val winX = maxOf(0, discRectLeft)
                    val winY = maxOf(0, discRectTop)
                    val winW = discRectSize - (winX - discRectLeft)
                    val winH = discRectSize - (winY - discRectTop)
                    if (winW > 0 && winH > 0) {
                    params.width = winW
                    params.height = winH
                    params.x = winX
                    params.y = winY
                    OverlayDiscState.canvasWPx.value = resources.displayMetrics.widthPixels
                    OverlayDiscState.canvasHPx.value = resources.displayMetrics.heightPixels
                    OverlayDiscState.canvasShiftXPx.value = -winX
                    OverlayDiscState.canvasShiftYPx.value = -winY
                    params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        (if (touch) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                    try { windowManager?.updateViewLayout(view, params) } catch (e: Exception) { }
                    discAppliedRect = rect
                    discAppliedTouch = touch
                    }
                }
            }
            notifyLauncherDiscState(true)
        }
    }

    private fun attachDiscOverlay() {
        val wm = windowManager ?: getSystemService(WindowManager::class.java)?.also { windowManager = it } ?: return
        if (!Settings.canDrawOverlays(this)) return
        if (discRectSize <= 0) return
        // HyperOS では負の座標の窓が画面内へ押し戻されてしまうので、窓は見える範囲だけの
        // 大きさにして、円盤そのものは窓の中でずらして描く（元の位置にぴったり重ねるため）
        val winX = maxOf(0, discRectLeft)
        val winY = maxOf(0, discRectTop)
        val winW = discRectSize - (winX - discRectLeft)
        val winH = discRectSize - (winY - discRectTop)
        if (winW <= 0 || winH <= 0) return
        OverlayDiscState.canvasWPx.value = resources.displayMetrics.widthPixels
        OverlayDiscState.canvasHPx.value = resources.displayMetrics.heightPixels
        OverlayDiscState.canvasShiftXPx.value = -winX
        OverlayDiscState.canvasShiftYPx.value = -winY
        try {
            val owner = OverlayLifecycleOwner()
            owner.performCreate()
            discOverlayOwner = owner
            val view = ComposeView(this).apply {
                setViewTreeLifecycleOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setBackgroundColor(Color.TRANSPARENT)
                setContent {
                    OverlayDiscView(
                        onOpenAppRequest = { onDiscDoubleTap() },
                        onRackVisibilityChanged = { open -> onDiscRackVisibilityChanged(open) },
                        onThemeSettingsRequest = { onDiscThemeRequest() }
                    )
                }
            }
            val touch = AppPreferenceManager(this).isOverlayDiscTouchEnabled()
            val params = WindowManager.LayoutParams(
                winW,
                winH,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    (if (touch) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = winX
                y = winY
            }
            wm.addView(view, params)
            discOverlayView = view
            discOverlayParams = params
            discOverlayAttached = true
            discAppliedRect = Triple(discRectLeft, discRectTop, discRectSize)
            discAppliedTouch = touch
            owner.performResume()
            notifyLauncherDiscState(true)
        } catch (e: Exception) {
            discOverlayAttached = false
        }
    }

    private fun detachDiscOverlay() {
        val view = discOverlayView
        if (view != null && discOverlayAttached) {
            try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                // 既に外れていたら何もしない
            }
        }
        if (discOverlayAttached) notifyLauncherDiscState(false)
        discOverlayAttached = false
        discOverlayView = null
        discOverlayParams = null
        discAppliedRect = null
        discAppliedTouch = null
        discOwnRackOpen = false
        OverlayDiscState.rackMode.value = false
        discOverlayOwner?.performDestroy()
        discOverlayOwner = null
    }

    /** ウィジェットへ渡す円盤の幾何（dp）を、現在の報告 rect とラック状態から計算して状態へ書く */
    private fun updateDiscGeometryStates() {
        if (discRectSize <= 0) return
        val density = resources.displayMetrics.density
        if (density <= 0f) return
        val radiusDp = discRectSize / 2f / density
        OverlayDiscState.radiusDp.value = radiusDp
        // ウィジェットには常に画面上の中心を渡す（キャンバス全体が画面と一致する方式のため、
        // 通常時もラック時も座標の基準は切り替わらない）
        OverlayDiscState.centerXDp.value = (discRectLeft + discRectSize / 2f) / density
        OverlayDiscState.centerYDp.value = (discRectTop + discRectSize / 2f) / density
    }

    /** ウィジェット側のラック開閉に合わせて、窓を全画面⇔円盤の見える範囲に切り替える */
    private fun onDiscRackVisibilityChanged(open: Boolean) {
        if (open == discOwnRackOpen) return
        discOwnRackOpen = open
        OverlayDiscState.rackMode.value = open
        updateDiscGeometryStates()
        val params = discOverlayParams ?: return
        val view = discOverlayView ?: return
        try {
            if (open) {
                val dm = resources.displayMetrics
                params.width = dm.widthPixels
                params.height = dm.heightPixels
                params.x = 0
                params.y = 0
                OverlayDiscState.canvasShiftXPx.value = 0
                OverlayDiscState.canvasShiftYPx.value = 0
            } else {
                val winX = maxOf(0, discRectLeft)
                val winY = maxOf(0, discRectTop)
                params.width = discRectSize - (winX - discRectLeft)
                params.height = discRectSize - (winY - discRectTop)
                params.x = winX
                params.y = winY
                OverlayDiscState.canvasShiftXPx.value = -winX
                OverlayDiscState.canvasShiftYPx.value = -winY
            }
            windowManager?.updateViewLayout(view, params)
        } catch (e: Exception) { }
    }

    /** テーマ設定の要求（オーバーレイからは音楽アプリ本体を開く） */
    private fun onDiscThemeRequest() {
        try {
            val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: Exception) { }
    }

    // ウィジェットの「アプリを開く」アクションの受け口。飛び先は設定（日進月歩／再生中のアプリ）で決める
    private fun onDiscDoubleTap() {
        try {
            val target = AppPreferenceManager(this).getOverlayDiscDoubleTap()
            val pkg = if (target == "source") {
                try { activeController()?.packageName } catch (e: Exception) { null }
            } else {
                packageName
            } ?: packageName
            val intent = packageManager.getLaunchIntentForPackage(pkg)
                ?: packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
            }
        } catch (e: Exception) { }
    }

    private fun attachPvOverlay() {
        val wm = windowManager ?: getSystemService(WindowManager::class.java)?.also { windowManager = it } ?: return
        if (!Settings.canDrawOverlays(this)) return
        try {
            val owner = OverlayLifecycleOwner()
            owner.performCreate()
            pvOverlayOwner = owner
            val view = ComposeView(this).apply {
                setViewTreeLifecycleOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setBackgroundColor(Color.TRANSPARENT)
                setContent { PvOverlayContent() }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 0
                y = 0
            }
            wm.addView(view, params)
            pvOverlayView = view
            pvOverlayAttached = true
            notifyLauncherPvState(true)
            pvOverlayParams = params
            val apm = AppPreferenceManager(this)
            pvOverlayOffsetXState.value = apm.getOverlayPvOffsetX()
            pvOverlayOffsetYState.value = apm.getOverlayPvOffsetY()
            pvOverlayWidthState.value = apm.getOverlayPvW()
            pvOverlayHeightState.value = apm.getOverlayPvH()
            attachPvCatcher(wm)
            owner.performResume()
        } catch (e: Exception) {
            pvOverlayAttached = false
        }
    }

    private fun detachPvOverlay() {
        if (pvEditState.value) exitPvEditMode(save = false)
        detachPvCatcher()
        val view = pvOverlayView
        if (view != null && pvOverlayAttached) {
            try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                // 既に外れていたら何もしない
            }
        }
        pvOverlayAttached = false
        pvOverlayView = null
        pvOverlayParams = null
        pvOverlayOwner?.performDestroy()
        pvOverlayOwner = null
        notifyLauncherPvState(false)
    }

    private fun attachLinesOverlay() {
        val wm = windowManager ?: getSystemService(WindowManager::class.java)?.also { windowManager = it } ?: return
        if (!Settings.canDrawOverlays(this)) return
        try {
            val owner = OverlayLifecycleOwner()
            owner.performCreate()
            linesOverlayOwner = owner
            val view = ComposeView(this).apply {
                setViewTreeLifecycleOwner(owner)
                setViewTreeViewModelStoreOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setBackgroundColor(Color.TRANSPARENT)
                setContent { LinesOverlayContent() }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                x = 0
                y = (100 * resources.displayMetrics.density).toInt()
            }
            wm.addView(view, params)
            linesOverlayView = view
            linesOverlayAttached = true
            owner.performResume()
        } catch (e: Exception) {
            linesOverlayAttached = false
        }
    }

    private fun detachLinesOverlay() {
        val view = linesOverlayView
        if (view != null && linesOverlayAttached) {
            try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                // 既に外れていたら何もしない
            }
        }
        linesOverlayAttached = false
        linesOverlayView = null
        linesOverlayOwner?.performDestroy()
        linesOverlayOwner = null
    }

    // 一行モード=現在の行だけ、複数行モード=前の行・現在の行・次の行を画面下部に字幕のように出す
    @Composable
    private fun LinesOverlayContent() {
        val lines = pvFullLinesState.value
        val pos = pvFullPosState.value + lyricOffsetMs
        val idx = lines.indexOfLast { it.timeMs <= pos }
        val multi = linesOverlayModeState.value == "multi"
        val shadow = Shadow(color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.85f), blurRadius = 8f)
        Column(
            modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (multi) {
                lines.getOrNull(idx - 1)?.let {
                    Text(it.text, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = pvFontState.value, shadow = shadow))
                }
            }
            lines.getOrNull(idx)?.let {
                Text(it.text, color = androidx.compose.ui.graphics.Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = pvFontState.value, shadow = shadow))
            }
            if (multi) {
                lines.getOrNull(idx + 1)?.let {
                    Text(it.text, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = pvFontState.value, shadow = shadow))
                }
            }
        }
    }

    @Composable
    private fun PvOverlayContent() {
        val lines = pvFullLinesState.value
        val art = pvArtState.value
        val pvEditing = pvEditState.value
        val pvRootMod = androidx.compose.ui.Modifier.fillMaxSize().then(
            if (pvEditing) {
                androidx.compose.ui.Modifier.pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val d = resources.displayMetrics.density
                        pvOverlayOffsetXState.value = (pvOverlayOffsetXState.value + drag.x / d).coerceIn(-300f, 900f)
                        pvOverlayOffsetYState.value = (pvOverlayOffsetYState.value + drag.y / d).coerceIn(-150f, 900f)
                    }
                }
            } else {
                androidx.compose.ui.Modifier
            }
        )
        Box(modifier = pvRootMod) {
            val density = resources.displayMetrics.density
            val fullWDp = resources.displayMetrics.widthPixels / density
            val fullHDp = resources.displayMetrics.heightPixels / density
            val blockW = if (pvOverlayWidthState.value > 0f) pvOverlayWidthState.value else fullWDp
            val blockH = if (pvOverlayHeightState.value > 0f) pvOverlayHeightState.value else fullHDp
            // PVとアートワークのブロック（位置と大きさは編集モードで変えられる）
            Box(
                modifier = androidx.compose.ui.Modifier
                    .offset(x = pvOverlayOffsetXState.value.dp, y = pvOverlayOffsetYState.value.dp)
                    .size(blockW.dp, blockH.dp)
            ) {
                // 背景は「オーバーレイ」設定（bgOverlay）に従う。off のときは歌詞だけ出す
                val bgMode = pvBgOverlayState.value
                if (art != null && bgMode == "artwork") {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = null,
                        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.5f
                    )
                    Box(
                        modifier = androidx.compose.ui.Modifier.fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f))
                    )
                } else if (art != null && bgMode == "blur") {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = null,
                        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.5f
                    )
                    Box(
                        modifier = androidx.compose.ui.Modifier.fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f))
                    )
                } else if (bgMode == "wallpaper") {
                    pvWallpaperState.value?.let { wp ->
                        Image(
                            bitmap = wp.asImageBitmap(),
                            contentDescription = null,
                            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = androidx.compose.ui.Modifier.fillMaxSize()
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f))
                        )
                    }
                }
                if (lines.isNotEmpty()) {
                    LyricsPvLayer(
                        lines = lines,
                        positionMs = pvFullPosState.value,
                        lyricOffsetMs = lyricOffsetMs,
                        bold = pvBoldState.value,
                        fontFamily = pvFontState.value,
                        accentColor = pvAccentState.value,
                        screenWidthDp = blockW,
                        translationEnabled = false,
                        translations = null,
                        pvTopDp = 150.dp,
                        interludeTopDp = 150.dp,
                        translationTopDp = 150.dp,
                        partsEntry = false,
                        enFontFamily = pvEnFontState.value,
                        onSeek = { pos -> try { activeController()?.transportControls?.seekTo(pos) } catch (e: Exception) {} },
                        onNextTrack = { try { activeController()?.transportControls?.skipToNext() } catch (e: Exception) {} },
                        pvFontScale = pvFontScaleState.value,
                        pvBaseColor = pvBaseColorState.value,
                        pvRuby = pvRubyState.value,
                        pvInterludeArt = pvInterludeArtState.value
                    )
                }
                if (pvEditState.value) {
                    Box(modifier = androidx.compose.ui.Modifier.fillMaxSize().border(2.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.45f)))
                }
            }
            if (pvEditState.value) {
                Text(
                    text = "ドラッグで移動 · 右下の↘で大きさ · 「完了」で保存",
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 12.sp,
                    modifier = androidx.compose.ui.Modifier.align(Alignment.TopCenter).padding(top = 56.dp)
                )
            }
        }
    }


    // ===== オーバーレイ編集モード（5回タップで入る） =====






    // 全画面PVオーバーレイはタッチ透過なので、右下の隅に小さなタップ受け窓を置く
    private fun attachPvCatcher(wm: WindowManager) {
        if (pvCatcherView != null) return
        if (!Settings.canDrawOverlays(this)) return
        try {
            val size = dp(64f)
            val v = View(this)
            v.setOnClickListener { onPvCatcherTapped() }
            val params = WindowManager.LayoutParams(
                size,
                size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                x = dp(8f)
                y = dp(72f)
            }
            wm.addView(v, params)
            pvCatcherView = v
        } catch (e: Exception) {
            pvCatcherView = null
        }
    }

    private fun detachPvCatcher() {
        val v = pvCatcherView
        if (v != null) {
            try { windowManager?.removeView(v) } catch (e: Exception) {}
        }
        pvCatcherView = null
    }

    private fun onPvCatcherTapped() {
        if (pvEditState.value) return
        val now = SystemClock.elapsedRealtime()
        if (now - pvFirstTapMs > 2500) {
            pvTapCount = 0
            pvFirstTapMs = now
        }
        pvTapCount++
        if (pvTapCount >= 5) {
            pvTapCount = 0
            enterPvEditMode()
        }
    }

    private fun enterPvEditMode() {
        if (pvEditState.value) return
        pvEditState.value = true
        val p = pvOverlayParams
        val v = pvOverlayView
        if (p != null && v != null) {
            p.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            try { windowManager?.updateViewLayout(v, p) } catch (e: Exception) {}
        }
        attachEditChrome()
    }

    private fun exitPvEditMode(save: Boolean) {
        if (!pvEditState.value) return
        pvEditState.value = false
        detachEditChrome()
        val p = pvOverlayParams
        val v = pvOverlayView
        if (p != null && v != null) {
            p.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            try { windowManager?.updateViewLayout(v, p) } catch (e: Exception) {}
        }
        if (save) {
            AppPreferenceManager(this).setOverlayPvGeometry(
                pvOverlayOffsetXState.value, pvOverlayOffsetYState.value,
                pvOverlayWidthState.value, pvOverlayHeightState.value
            )
        }
    }

    private fun chromeBg(): GradientDrawable {
        val g = GradientDrawable()
        g.shape = GradientDrawable.RECTANGLE
        g.cornerRadius = dp(999f).toFloat()
        g.setColor(android.graphics.Color.argb(230, 34, 42, 54))
        return g
    }

    // 編集モード中だけ出す小さな操作窓（完了ボタン＋ステータス帯用は右下の変形ハンドル↘）
    private fun attachEditChrome() {
        detachEditChrome()
        val wm = windowManager ?: getSystemService(WindowManager::class.java)?.also { windowManager = it } ?: return
        if (!Settings.canDrawOverlays(this)) return
        try {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val done = TextView(this).apply {
                text = "完了"
                setTextColor(android.graphics.Color.WHITE)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                background = chromeBg()
                setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
                setOnClickListener {
                    exitPvEditMode(save = true)
                }
            }
            row.addView(done)
            run {
                val handle = TextView(this).apply {
                    text = "↘"
                    setTextColor(android.graphics.Color.WHITE)
                    textSize = 18f
                    gravity = Gravity.CENTER
                    background = chromeBg()
                    layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f)).apply { leftMargin = dp(10f) }
                    setOnTouchListener { _, e -> onChromeHandleTouch(e) }
                }
                row.addView(handle)
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 0
                y = 0
            }
            editChromeParams = params
            wm.addView(row, params)
            editChromeView = row
            positionEditChrome()
        } catch (e: Exception) {
            editChromeView = null
        }
    }

    private fun detachEditChrome() {
        val view = editChromeView
        if (view != null) {
            try { windowManager?.removeView(view) } catch (e: Exception) {}
        }
        editChromeView = null
        editChromeParams = null
    }

    private fun positionEditChrome() {
        val view = editChromeView ?: return
        val params = editChromeParams ?: return
        val wm = windowManager ?: return
        val chromeW = view.width
        val chromeH = view.height
        if (chromeW == 0 || chromeH == 0) {
            view.post { positionEditChrome() }
            return
        }
        val d = resources.displayMetrics.density
        val fullW = resources.displayMetrics.widthPixels / d
        val fullH = resources.displayMetrics.heightPixels / d
        val bw = if (pvOverlayWidthState.value > 0f) pvOverlayWidthState.value else fullW
        val bh = if (pvOverlayHeightState.value > 0f) pvOverlayHeightState.value else fullH
        params.x = (dp(pvOverlayOffsetXState.value + bw) - chromeW).coerceIn(0, resources.displayMetrics.widthPixels - chromeW)
        params.y = (dp(pvOverlayOffsetYState.value + bh) + dp(4f)).coerceIn(0, resources.displayMetrics.heightPixels - chromeH)
        try { wm.updateViewLayout(view, params) } catch (e: Exception) {}
    }

    // 右下の↘ハンドルのドラッグでPVオーバーレイの大きさを変える
    private fun onChromeHandleTouch(e: android.view.MotionEvent): Boolean {
        val d = resources.displayMetrics.density
        val fullW = resources.displayMetrics.widthPixels / d
        val fullH = resources.displayMetrics.heightPixels / d
        when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    pvHandleStartX = e.rawX
                    pvHandleStartY = e.rawY
                    pvHandleStartW = if (pvOverlayWidthState.value > 0f) pvOverlayWidthState.value else fullW
                    pvHandleStartH = if (pvOverlayHeightState.value > 0f) pvOverlayHeightState.value else fullH
                    return true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    pvOverlayWidthState.value = (pvHandleStartW + (e.rawX - pvHandleStartX) / d).coerceIn(120f, fullW)
                    pvOverlayHeightState.value = (pvHandleStartH + (e.rawY - pvHandleStartY) / d).coerceIn(120f, fullH)
                    positionEditChrome()
                    return true
                }
                else -> return true
        }
    }

    companion object {
        // ランチャーから「ホーム画面が見えている」ことを知らせる信号
        const val ACTION_HOME_VISIBILITY = "com.example.nissingeppomusic.action.HOME_VISIBILITY"
        // ランチャーへ「PVオーバーレイ表示中」を知らせる信号（円盤を下げる判定用）
        const val ACTION_PV_STATE = "com.example.nissingeppomusic.action.PV_STATE"
        // ランチャーへ「オーバーレイ円盤表示中」を知らせる信号（ランチャー側の円盤の絵を消す判定用）
        const val ACTION_DISC_STATE = "com.example.nissingeppomusic.action.DISC_STATE"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_HOME_VISIBLE = "home_visible"
        // ランチャー本体が前面にいる間はオーバーレイを隠す（本体側で同じ歌詞が見えているため）
        @Volatile
        var launcherInForeground: Boolean = false

        // 自己修復用: サービスの生存と最終応答時刻（メイン側が再起動の要否を判断する）
        @Volatile
        var isAlive: Boolean = false

        @Volatile
        var lastHeartbeatMs: Long = 0L

        fun start(context: Context) {
            try {
                val intent = Intent(context, LyricsOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= 26) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                // 起動できない環境では何もしない
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, LyricsOverlayService::class.java))
            } catch (e: Exception) {
                // 止まっていれば何もしない
            }
        }
    }
}

// Service のオーバーレイで Compose を動かすための最小ライフサイクル所有者
private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val controller = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
    fun performCreate() {
        controller.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }
    fun performResume() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }
    fun performDestroy() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}
