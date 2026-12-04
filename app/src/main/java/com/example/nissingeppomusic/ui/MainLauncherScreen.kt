package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.CurrentArtworkHolder
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.MainActivity
import com.example.nissingeppomusic.data.LyricsManager
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.data.UpdateChecker
import com.example.nissingeppomusic.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

/** 表示名（アーティスト名・アルバム名）から頭文字（日本語行／英字）を求める。MusicRepository.extractInitials と同じ規則 */

@Composable
fun MainLauncherScreen() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    val insets = WindowInsets.systemBars.asPaddingValues()
    val topPaddingDp = insets.calculateTopPadding()
    val bottomPaddingDp = insets.calculateBottomPadding()

    val screenWidthDp = configuration.screenWidthDp.toFloat()
    val screenHeightDp = configuration.screenHeightDp.toFloat()

    val coroutineScope = rememberCoroutineScope()
    val repo = remember { AppRepository(context) }
    val music = remember { MusicController(context.applicationContext, repo.prefManager) }
    val musicPlayerManager = remember { MusicPlayerManager(context) }
    val keyboardController = LocalSoftwareKeyboardController.current

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    // バックグラウンド処理中サイン用カウンタ（M173）
    var backgroundBusyCount by remember { mutableIntStateOf(0) }
    var favoriteApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var foldersMap by remember { mutableStateOf(repo.prefManager.getFoldersMap()) }

    val refreshApps: () -> Unit = {
        coroutineScope.launch {
            val installed = repo.getInstalledApps()
            allApps = installed
            favoriteApps = installed.filter { it.isFavorite && !it.isHidden }
            foldersMap = repo.prefManager.getFoldersMap()
        }
    }

    // 初回ロード（M173）: 保存済みレコードを即表示し、差分スキャンは裏で回して後から差し替える
    val initialLoadApps: () -> Unit = {
        coroutineScope.launch {
            val fast = withContext(Dispatchers.IO) { repo.loadSavedTracksFast() }
            if (fast != null && allApps.isEmpty()) {
                allApps = fast
                favoriteApps = fast.filter { it.isFavorite && !it.isHidden }
            }
            backgroundBusyCount++
            try {
                val installed = repo.getInstalledApps()
                allApps = installed
                favoriteApps = installed.filter { it.isFavorite && !it.isHidden }
                foldersMap = repo.prefManager.getFoldersMap()
            } finally {
                backgroundBusyCount--
            }
        }
    }

    // エクスプローラー等から「このアプリで開く」された音声ファイル
    val externalOpenUri by MainActivity.externalOpenUri.collectAsState()
    var externalFileName by remember { mutableStateOf("") }
    LaunchedEffect(externalOpenUri) {
        val uri = externalOpenUri
        externalFileName = if (uri == null) "" else withContext(Dispatchers.IO) {
            var name = ""
            try {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) name = c.getString(idx) ?: ""
                    }
                }
            } catch (_: Exception) {}
            if (name.isBlank()) name = uri.lastPathSegment?.substringAfterLast('/') ?: "音声ファイル"
            name
        }
    }

    // 外部から開かれたファイルをコピーする（同名があれば連番を付ける。成功したら File、失敗は null）
    suspend fun copyExternalFile(uri: Uri, destDir: File, fileName: String): File? = withContext(Dispatchers.IO) {
        try {
            destDir.mkdirs()
            var target = File(destDir, fileName)
            if (target.exists()) {
                val base = fileName.substringBeforeLast('.', fileName)
                val ext = fileName.substringAfterLast('.', "")
                var n = 2
                while (target.exists()) {
                    target = File(destDir, if (ext.isEmpty()) "$base ($n)" else "$base ($n).$ext")
                    n++
                }
            }
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            input.use { ins -> target.outputStream().use { out -> ins.copyTo(out) } }
            target
        } catch (_: Exception) { null }
    }

    // 「指定してライブラリに追加」用: 追加先フォルダのピッカーと、選択待ちのファイル
    var pendingLibraryUri by remember { mutableStateOf<Uri?>(null) }
    var pendingLibraryName by remember { mutableStateOf("") }
    val libraryDirPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val srcUri = pendingLibraryUri
        val srcName = pendingLibraryName
        pendingLibraryUri = null
        if (treeUri != null && srcUri != null) {
            coroutineScope.launch {
                val destName = srcName.ifBlank { "audio" }
                val newDocUri = withContext(Dispatchers.IO) {
                    try {
                        val mime = context.contentResolver.getType(srcUri) ?: "audio/*"
                        val treeDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                        val parentDocUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
                        val created = android.provider.DocumentsContract.createDocument(context.contentResolver, parentDocUri, mime, destName)
                        if (created != null) {
                            val input = context.contentResolver.openInputStream(srcUri)
                            val output = context.contentResolver.openOutputStream(created)
                            if (input != null && output != null) {
                                input.use { ins -> output.use { out -> ins.copyTo(out) } }
                                created
                            } else null
                        } else null
                    } catch (_: Exception) { null }
                }
                if (newDocUri != null) {
                    // 実パスが分かる場所（内部ストレージ直下）なら MediaStore 登録を促す
                    try {
                        val docId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                        if (docId.startsWith("primary:")) {
                            val rel = docId.removePrefix("primary:").trim('/')
                            val base = android.os.Environment.getExternalStorageDirectory().absolutePath
                            val destPath = if (rel.isEmpty()) "$base/$destName" else "$base/$rel/$destName"
                            android.media.MediaScannerConnection.scanFile(context, arrayOf(destPath), null, null)
                        }
                    } catch (_: Exception) {}
                    // 端末側の登録を少し待ってからライブラリを更新する
                    kotlinx.coroutines.delay(600)
                    val installed = repo.getInstalledApps(forceRefresh = true)
                    allApps = installed
                    favoriteApps = installed.filter { it.isFavorite && !it.isHidden }
                    foldersMap = repo.prefManager.getFoldersMap()
                    android.widget.Toast.makeText(context, "ライブラリに追加しました", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    android.widget.Toast.makeText(context, "ライブラリに追加できませんでした", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            refreshApps()
        }
    }

    LaunchedEffect(Unit) {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            android.Manifest.permission.READ_MEDIA_AUDIO
        } else {
            android.Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (context.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            initialLoadApps()
        } else {
            permissionLauncher.launch(permission)
        }
    }

    // 通知権限（メディア通知を出すために必要）
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ページ管理 (0: 設定, 1: ホーム, 2: アプリ一覧, 3: フォルダ)
    var currentLauncherPage by remember { mutableIntStateOf(if (repo.prefManager.getStartupPage() == "last") repo.prefManager.getLastPage().coerceIn(0, 3) else 1) }
    LaunchedEffect(currentLauncherPage) { repo.prefManager.setLastPage(currentLauncherPage) }

    var accentHex by remember { mutableStateOf(repo.prefManager.getAccentColorHex()) }
    val manualAccentColor = remember(accentHex) { parseHexColor(accentHex) }
    var subHex by remember { mutableStateOf(repo.prefManager.getSubColorHex()) }
    val manualSubColor = remember(subHex) { if (subHex.isEmpty()) null else parseHexColor(subHex) }
    var thirdHex by remember { mutableStateOf(repo.prefManager.getThirdColorHex()) }
    val manualThirdColor = remember(thirdHex) { if (thirdHex.isEmpty()) null else parseHexColor(thirdHex) }
    var matchWallpaper by remember { mutableStateOf(repo.prefManager.isMatchWallpaperColor()) }

    // アートワーク連動カラー: 設定でONのとき、再生中の曲のアートワークから
    // アクセント色（前景）と背景色を抽出してテーマカラーにする
    var matchArtwork by remember { mutableStateOf(repo.prefManager.isMatchArtworkColor()) }
    var bgMode by remember { mutableStateOf(repo.prefManager.getBackgroundMode()) }
    // 背景にアートワークを使うモードか（壁紙モード以外）。単色/ぼかしは WallpaperBackground 側の style で切り替える
    val useArtworkBg = bgMode != "wallpaper"
    var bgOverlay by remember { mutableStateOf(repo.prefManager.getBackgroundOverlay()) }
    var homeDiscLayout by remember { mutableStateOf(repo.prefManager.getHomeDiscLayout()) }
    var disc3d by remember { mutableStateOf(repo.prefManager.isDisc3dEnabled()) }
    var disc3dTilt by remember { mutableStateOf(repo.prefManager.isDisc3dTiltEnabled()) }
    // 傾き連動の現在値（ローパス済み）。graphicsLayer の中でのみ読むので再コンポーズは走らない
    val discTiltX = remember { mutableFloatStateOf(0f) }
    val discTiltY = remember { mutableFloatStateOf(0f) }
    // 設定ページ(0)でも止めない: 設定のプレビュー円盤も同じ傾き値で描くため
    DisposableEffect(disc3d, disc3dTilt, currentLauncherPage) {
        if (!disc3d || !disc3dTilt || currentLauncherPage !in 0..3) {
            discTiltX.value = 0f
            discTiltY.value = 0f
            return@DisposableEffect onDispose { }
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || sensor == null) return@DisposableEffect onDispose { }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val k = 0.14f
                val targetY = (e.values[0] / 9.8f * 14f).coerceIn(-14f, 14f)
                val targetX = ((e.values[1] - 9.8f) / 9.8f * 14f).coerceIn(-14f, 14f)
                discTiltY.value += (targetY - discTiltY.value) * k
                discTiltX.value += (targetX - discTiltX.value) * k
            }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) { }
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    var liquidBackground by remember { mutableStateOf(repo.prefManager.isLiquidBackgroundEnabled()) }
    var liquidSpeed by remember { mutableFloatStateOf(repo.prefManager.getLiquidSpeed()) }
    var liquidAlpha by remember { mutableFloatStateOf(repo.prefManager.getLiquidAlpha()) }
    var wallpaperBlur by remember { mutableFloatStateOf(repo.prefManager.getWallpaperBlurDp()) }
    var pvFontScale by remember { mutableFloatStateOf(repo.prefManager.getPvFontScale()) }
    val pvTopOffsetState = remember { mutableFloatStateOf(repo.prefManager.getPvTopOffsetDp()) }
    var pvTopOffset by pvTopOffsetState
    var headerOffsetY by remember { mutableFloatStateOf(repo.prefManager.getHeaderOffsetY()) }
    val headerTopDp = topPaddingDp + headerOffsetY.dp
    var pvTextColorMode by remember { mutableStateOf(repo.prefManager.getPvTextColor()) }
    var pvRuby by remember { mutableStateOf(repo.prefManager.isPvRubyEnabled()) }
    var pvInterludeArt by remember { mutableStateOf(repo.prefManager.isPvInterludeArtEnabled()) }
    val lyricsMasterEnabledState = remember { mutableStateOf(repo.prefManager.isLyricsEnabled()) }
    var lyricsMasterEnabled by lyricsMasterEnabledState
    var keepScreenOnPref by remember { mutableStateOf(repo.prefManager.isKeepScreenOn()) }
    var dialVisibility by remember { mutableStateOf(repo.prefManager.getDialVisibility()) }
    var dialLastTouchMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pageTransitionSpeed by remember { mutableFloatStateOf(repo.prefManager.getPageTransitionSpeed()) }
    var dateDisplayMode by remember { mutableStateOf(repo.prefManager.getDateDisplayMode()) }
    var clockSeconds by remember { mutableStateOf(repo.prefManager.isClockShowSeconds()) }
    var clock12h by remember { mutableStateOf(repo.prefManager.isClock12h()) }
    var clockBattery by remember { mutableStateOf(repo.prefManager.isClockShowBattery()) }
    var dateWareki by remember { mutableStateOf(repo.prefManager.isDateWareki()) }
    var clockOffsetX by remember { mutableFloatStateOf(repo.prefManager.getClockOffsetXDp()) }
    var clockOffsetY by remember { mutableFloatStateOf(repo.prefManager.getClockOffsetYDp()) }
    val pvOffsetXState = remember { mutableFloatStateOf(repo.prefManager.getPvOffsetXDp()) }
    var pvOffsetX by pvOffsetXState
    val discOffsetYState = remember { mutableFloatStateOf(repo.prefManager.getDiscOffsetY()) }
    var discOffsetY by discOffsetYState
    val layoutEditModeState = remember { mutableStateOf(false) }
    var layoutEditMode by layoutEditModeState
    var pvWidthDp by remember { mutableFloatStateOf(repo.prefManager.getPvWidth()) }
    var pvHeightDp by remember { mutableFloatStateOf(repo.prefManager.getPvHeight()) }
    val pvEffWidth = if (pvWidthDp.isNaN()) screenWidthDp - 56f else pvWidthDp
    val pvEffHeight = if (pvHeightDp.isNaN()) 200f else pvHeightDp
    var tonearmScale by remember { mutableFloatStateOf(repo.prefManager.getTonearmScale()) }

    // --- 他社製ウィジェット（AppWidget）: ホストと配置（ランチャーから移植） ---
    val appWidgetManager = remember { android.appwidget.AppWidgetManager.getInstance(context) }
    val appWidgetHost = remember { android.appwidget.AppWidgetHost(context, 42) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        appWidgetHost.startListening()
        onDispose { appWidgetHost.stopListening() }
    }
    var widgetPlacements by remember { mutableStateOf(repo.prefManager.getWidgetPlacements()) }
    var pendingWidgetId by remember { mutableStateOf(-1) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    val addWidgetPlacement: (Int) -> Unit = { wid ->
        val info = appWidgetManager.getAppWidgetInfo(wid)
        val wDp = (info?.minWidth ?: 180).toFloat().coerceIn(80f, 340f)
        val hDp = (info?.minHeight ?: 110).toFloat().coerceIn(60f, 340f)
        val next = widgetPlacements + com.example.nissingeppomusic.data.WidgetPlacement(wid, 16f, 380f, wDp, hDp)
        widgetPlacements = next
        repo.prefManager.setWidgetPlacements(next)
    }
    val widgetConfigureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val wid = pendingWidgetId
        if (wid >= 0) {
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                addWidgetPlacement(wid)
            } else {
                appWidgetHost.deleteAppWidgetId(wid)
            }
        }
        pendingWidgetId = -1
    }
    val proceedAfterWidgetBind: (Int) -> Unit = { wid ->
        val info = appWidgetManager.getAppWidgetInfo(wid)
        val configure = info?.configure
        if (configure != null) {
            pendingWidgetId = wid
            widgetConfigureLauncher.launch(
                android.content.Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                    .setComponent(configure)
                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, wid)
            )
        } else {
            addWidgetPlacement(wid)
        }
    }
    val widgetBindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val wid = pendingWidgetId
        pendingWidgetId = -1
        if (wid >= 0) {
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                proceedAfterWidgetBind(wid)
            } else {
                appWidgetHost.deleteAppWidgetId(wid)
            }
        }
    }
    LaunchedEffect(widgetPlacements) {
        val valid = widgetPlacements.filter { appWidgetManager.getAppWidgetInfo(it.id) != null }
        if (valid.size != widgetPlacements.size) {
            widgetPlacements = valid
            repo.prefManager.setWidgetPlacements(valid)
        }
    }
    LaunchedEffect(keepScreenOnPref, musicPlayerManager.isPlaying) {
        view.keepScreenOn = keepScreenOnPref && musicPlayerManager.isPlaying
    }
    LaunchedEffect(Unit) {
        while (true) {
            val sleepEnd = repo.prefManager.getSleepTimerEndMs()
            if (sleepEnd > 0L && System.currentTimeMillis() >= sleepEnd) {
                musicPlayerManager.stopPlayback()
                repo.prefManager.setSleepTimerEndMs(0L)
            }
            delay(15000)
        }
    }
    LaunchedEffect(currentLauncherPage) {
        if (currentLauncherPage == 1 && repo.prefManager.isLayoutEditRequested()) {
            repo.prefManager.clearLayoutEditRequest()
            layoutEditMode = true
        }
    }
    var lyricsDisplayMode by remember { mutableStateOf(repo.prefManager.getLyricsDisplayMode()) }
    val lyricsPvMode = lyricsDisplayMode == "video"
    var lyricsPvFont by remember { mutableStateOf(repo.prefManager.getLyricsPvFont()) }
    val lyricsRefreshTickState = remember { mutableStateOf(0) }
    var lyricsRefreshTick by lyricsRefreshTickState
    var artworkAccent by remember { mutableStateOf<Color?>(null) }
    var artworkSub by remember { mutableStateOf<Color?>(null) }
    var artworkThird by remember { mutableStateOf<Color?>(null) }
    var artworkBackground by remember { mutableStateOf<Color?>(null) }
    var wallpaperAccent by remember { mutableStateOf<Color?>(null) }
    var wallpaperSub by remember { mutableStateOf<Color?>(null) }
    var wallpaperThird by remember { mutableStateOf<Color?>(null) }
    var wallpaperBackground by remember { mutableStateOf<Color?>(null) }
    // 主役判定: 他アプリのセッションが別の曲を再生中なら、そちらが主役。
    // ローカルが一時停止のまま残っていても引きずらない（曲名・歌詞・色・画像すべてこの判定で切り替える）
    val externalHasTrack = music.trackTitle.isNotBlank() &&
        (music.trackTitle != musicPlayerManager.currentTitle || music.trackArtist != musicPlayerManager.currentArtist)
    val externalSessionActive = music.isPlaying && externalHasTrack
    // どちらも止まっているときは、最後に再生していた側を主役のままにする。
    // 他アプリを一時停止しただけで主役がローカルへ戻ると、右円での再開がローカルを再生してしまうため
    var lastActiveExternal by remember { mutableStateOf(false) }
    LaunchedEffect(music.isPlaying, musicPlayerManager.isPlaying) {
        if (musicPlayerManager.isPlaying) lastActiveExternal = false
        else if (music.isPlaying && externalHasTrack) lastActiveExternal = true
    }
    val localInCharge = musicPlayerManager.currentSongUri != null &&
        (musicPlayerManager.isPlaying || (!externalSessionActive && !(lastActiveExternal && externalHasTrack)))
    LaunchedEffect(musicPlayerManager.currentAlbumArt, music.art, matchArtwork) {
        // 抽出対象は「いま再生している側」のアートワーク（ローカル再生中はローカル、それ以外は外部セッション）
        val art = if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt
        if (art != null) {
            val palette = withContext(Dispatchers.Default) { extractArtworkColors(art) }
            artworkAccent = palette.primary
            artworkSub = palette.secondary
            artworkThird = palette.third
            artworkBackground = palette.background
        } else {
            artworkAccent = null
            artworkSub = null
            artworkThird = null
            artworkBackground = null
        }
    }
    var backgroundUpdateKey by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // 壁紙からのパレット抽出（配色を壁紙に合わせるONのとき）
    LaunchedEffect(matchWallpaper, currentLauncherPage, backgroundUpdateKey) {
        if (matchWallpaper) {
            val path = repo.prefManager.getPageWallpaperPath(currentLauncherPage) ?: repo.prefManager.getCustomBackgroundPath()
            val palette = withContext(Dispatchers.Default) {
                try {
                    val bmp = android.graphics.BitmapFactory.decodeFile(path)
                    if (bmp != null) {
                        val small = android.graphics.Bitmap.createScaledBitmap(bmp, 48, 48, true)
                        extractArtworkColors(small)
                    } else null
                } catch (e: Exception) {
                    null
                }
            }
            wallpaperAccent = palette?.primary
            wallpaperSub = palette?.secondary
            wallpaperThird = palette?.third
            wallpaperBackground = palette?.background
        } else {
            wallpaperAccent = null
            wallpaperSub = null
            wallpaperThird = null
            wallpaperBackground = null
        }
    }
    // 抽出したパレットをランチャーへ共有する（段階①: 色の共有）
    // 自分の「アートワークに合わせる」がOFFで accent が無くても、ランチャーの背景（単色など）が
    // 色を使うので、アートワークがあれば色を抽出して送る。accent が無いときに送ると
    // cleared 扱いでランチャー側のパレットが消えてしまうため、アートが無いときは何も送らない
    LaunchedEffect(artworkAccent, artworkSub, artworkThird, artworkBackground, localInCharge, music.trackTitle, music.trackArtist, musicPlayerManager.currentAlbumArt, music.art) {
        val trackKey = if (localInCharge) {
            musicPlayerManager.currentTitle + "|" + musicPlayerManager.currentArtist
        } else {
            music.trackTitle + "|" + music.trackArtist
        }
        if (artworkAccent != null) {
            sendPaletteToLauncher(context, artworkAccent, artworkSub, artworkThird, artworkBackground, trackKey)
        } else {
            val art = if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt
            if (art != null && trackKey.isNotBlank() && trackKey != "|") {
                val palette = withContext(Dispatchers.Default) { extractArtworkColors(art) }
                sendPaletteToLauncher(context, palette.primary, palette.secondary, palette.third, palette.background, trackKey)
            }
        }
    }
    // ランチャーへ渡すアートワーク（段階②: 画像の共有）。受け口を最新に保ち、読み取り許可も付ける
    LaunchedEffect(musicPlayerManager.currentAlbumArt, music.art, localInCharge) {
        val art = if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt
        CurrentArtworkHolder.bitmap = art
        if (art != null) {
            try {
                context.grantUriPermission(
                    "com.example.nissingeppolauncher",
                    android.net.Uri.parse("content://com.example.nissingeppomusic.artwork/current"),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                // ランチャーが入っていない環境では何もしない
            }
        }
    }
    // 配色の優先順位（ランチャーと同一仕様）: 固定色があれば常にそれ。「自動」（空文字）ならアートワーク連動、
    // 取れなければ壁紙、それも無ければ既定の赤。コントラスト不足は白へ混ぜず明度だけを段階的に上げる
    val paletteAccent = when {
        matchArtwork && artworkAccent != null -> artworkAccent
        matchWallpaper && wallpaperAccent != null -> wallpaperAccent
        else -> null
    }
    val paletteBackground = if (matchArtwork && artworkAccent != null) artworkBackground else wallpaperBackground
    val accentColor = if (accentHex.isNotEmpty()) {
        manualAccentColor
    } else if (paletteAccent != null) {
        val extracted = paletteAccent!!
        val bg = paletteBackground
        if (bg != null && contrastRatio(extracted, bg) < 2.8f) {
            var adjusted: Color = extracted
            var guard = 0
            while (contrastRatio(adjusted, bg) < 3.0f && guard < 12) {
                guard++
                val next = brightenStepKeepingHue(adjusted)
                if (next == adjusted) break
                adjusted = next
            }
            adjusted
        } else {
            extracted
        }
    } else {
        Color(0xFFE53935)
    }
    // 第2色: 固定色 > アートワーク > 壁紙 > アクセントから55°回転して十分に離す
    val subColor = manualSubColor
        ?: (if (matchArtwork) artworkSub else null)
        ?: (if (matchWallpaper) wallpaperSub else null)
        ?: ensureSubDistinct(accentColor, rotateHueColor(accentColor, 55f))
    // 第3色: 固定色 > アートワーク > 壁紙 > トライアド（120°/240°のうち第2色から遠い方）
    val thirdColor = manualThirdColor
        ?: (if (matchArtwork) artworkThird else null)
        ?: (if (matchWallpaper) wallpaperThird else null)
        ?: run {
            val triA = rotateHueColor(accentColor, 120f)
            val triB = rotateHueColor(accentColor, 240f)
            if (hueDistanceOf(triA, subColor) >= hueDistanceOf(triB, subColor)) triA else triB
        }
    val effectiveAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 800),
        label = "pvAccentFlash"
    )
    val effectiveSub by animateColorAsState(
        targetValue = subColor,
        animationSpec = tween(durationMillis = 800),
        label = "pvSubFlash"
    )
    val effectiveThird by animateColorAsState(
        targetValue = thirdColor,
        animationSpec = tween(durationMillis = 800),
        label = "pvThirdFlash"
    )

    // 抽出アクセント色と背景色のコントラストが低いときは、アクセント色の
    // アイコンや文字にグロー（発光）をかけて見やすくする
    // グローはアクセントの色味に関係なく常時ON（ユーザー希望）
    val accentGlow = true

    // 選曲されたら、その曲の原画（最大1000px）を読み込んでホーム表示を高画質化する。
    // 一覧やラックのアートは通常キャッシュのまま（軽さ優先）、ホームだけ原画に差し替わる
    LaunchedEffect(musicPlayerManager.currentSongUri) {
        val uri = musicPlayerManager.currentSongUri?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val path = musicPlayerManager.queue.getOrNull(musicPlayerManager.currentQueueIndex)?.filePath ?: ""
        val hq = withContext(Dispatchers.IO) { repo.loadOriginalArtwork(path, uri) }
        if (hq != null) musicPlayerManager.upgradeCurrentArtwork(uri, hq)
    }

    // ラック（左円のキュー表示）表示中は、右円と下ダイヤルを隠す
    val isRackShownState = remember { mutableStateOf(false) }
    var isRackShown by isRackShownState

    // 下ダイヤルを押して拡大している間は、リピート/シャッフルボタンを隠す
    var isDialPressed by remember { mutableStateOf(false) }

    // 歌詞ブラウズ（画面上部を長押し→歌詞全文をラック式にステップスクロール→離すとその行へジャンプ）
    val isLyricsBrowsingState = remember { mutableStateOf(false) }
    val timingEditorOpenState = remember { mutableStateOf(false) }
    val activePositionProvider: () -> Long = { if (localInCharge) musicPlayerManager.currentPosition else music.positionMs }
    var isLyricsBrowsing by isLyricsBrowsingState
    // 歌詞フルスクリーン（横画面）: PVモードではPVだけ、1行/複数行モードでは曲名などと一緒に表示
    var pvFullscreen by remember { mutableStateOf(false) }
    // 歌詞ページ内: PV表示モードとフルスクリーン（横画面）の状態。歌詞ページを閉じたら戻す
    val browsePvModeState = remember { mutableStateOf(false) }
    var browsePvMode by browsePvModeState
    val browseFullscreenState = remember { mutableStateOf(false) }
    var browseFullscreen by browseFullscreenState
    val browseLandscapeState = remember { mutableStateOf(false) }
    var browseLandscape by browseLandscapeState
    // PV側の☰から標準側のメニューを開くための信号（増えるたびにメニューを開く）
    val browseMenuSignalState = remember { mutableIntStateOf(0) }
    // カラオケモード（歌詞ページ内）: 入る前のボーカルキャンセル状態を覚えて、抜けるときに戻す
    var karaokeMode by remember { mutableStateOf(false) }
    var karaokePrevVocalCancel by remember { mutableStateOf(false) }
    val karaokeVcLevelState = remember { mutableStateOf(repo.prefManager.getVocalCancelLevel()) }
    var karaokeVcLevel by karaokeVcLevelState
    val karaokeKeyState = remember { mutableStateOf(repo.prefManager.getKeySemitones()) }
    var karaokeKey by karaokeKeyState
    val karaokeSpeedState = remember { mutableStateOf(repo.prefManager.getPlaybackSpeed()) }
    var karaokeSpeed by karaokeSpeedState
    fun exitKaraokeMode() {
        if (karaokeMode) {
            repo.prefManager.setVocalCancelEnabled(karaokePrevVocalCancel)
            karaokeMode = false
        }
    }
    LaunchedEffect(isLyricsBrowsing) {
        if (!isLyricsBrowsing) {
            browsePvMode = false
            browseFullscreen = false
            browseLandscape = false
            // メニュー表示信号は使い切り: 閉じるときに戻さないと、次に開いた瞬間に
            // 前回の信号（>0）でメニューが自動で開いてしまう
            browseMenuSignalState.intValue = 0
            exitKaraokeMode()
        }
    }

    // 没入モード中はシステムバー（ナビゲーションバー＋ステータスバー）を隠す（端スワイプで一時的に出る）
    val immersiveView = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(browseFullscreen) {
        val activity = context as? android.app.Activity ?: return@LaunchedEffect
        val controller = androidx.core.view.WindowCompat.getInsetsController(activity.window, immersiveView)
        if (browseFullscreen) {
            controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }

    // アプリ内アップデート: 起動時に新ビルドを確認する（6時間に1回まで）
    var updateInfo by remember { mutableStateOf<UpdateChecker.LatestRelease?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    val showLyricSearchState = remember { mutableStateOf(false) }
    var showLyricSearch by showLyricSearchState
    val artworkViewerOpenState = remember { mutableStateOf(false) }
    var artworkViewerOpen by artworkViewerOpenState
    var lyricsSource by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val info = UpdateChecker.checkIfDue(context)
        if (info != null) {
            updateInfo = info
            showUpdateDialog = true
        }
    }
    // 歌詞エフェクトデータ: 端末キャッシュを読み込んでから、配信データの更新を確認する
    LaunchedEffect(Unit) {
        LyricEffectsData.init(context)
    }
    val pvActivity = LocalContext.current as? android.app.Activity
    LaunchedEffect(pvFullscreen, browseLandscape) {
        pvActivity?.requestedOrientation = if (pvFullscreen || browseLandscape) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    // 曲ごとの歌詞タイミング補正（ミリ秒）と、その調整パネルの表示状態
    val lyricOffsetMsState = remember { mutableStateOf(0L) }
    var lyricOffsetMs by lyricOffsetMsState
    // 再生履歴の記録（再生数・最終再生日時を独自に保持する）
    var playHistoryVersion by remember { mutableIntStateOf(0) }
    var lastRecordedPlayKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(musicPlayerManager.currentSongUri, musicPlayerManager.currentQueueIndex) {
        val uri = musicPlayerManager.currentSongUri?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val path = musicPlayerManager.queue.getOrNull(musicPlayerManager.currentQueueIndex)?.filePath ?: return@LaunchedEffect
        val key = path + "|" + uri
        if (key != lastRecordedPlayKey) {
            lastRecordedPlayKey = key
            repo.prefManager.recordPlay(path)
            playHistoryVersion++
        }
    }

    LaunchedEffect(musicPlayerManager.currentTitle, musicPlayerManager.currentArtist) {
        lyricOffsetMs = repo.prefManager.getLyricOffsetMs(
            musicPlayerManager.currentTitle, musicPlayerManager.currentArtist
        )
    }
    var lyricsBrowseStartIndex by remember { mutableIntStateOf(0) }

    // 歌詞モード（ボタンだけ先に用意。歌詞ページは後で作る）
    var showLyrics by remember { mutableStateOf(true) }

    // 同期歌詞: 歌詞モードONの間、再生中の曲の同期歌詞を取得して現在の1行を表示する
    val lyricsLinesState = remember { mutableStateOf<List<LyricLine>?>(null) }
    var lyricsLines by lyricsLinesState
    val lyricsSongUriState = remember { mutableStateOf<String?>(null) }
    var lyricsSongUri by lyricsSongUriState
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsNotFound by remember { mutableStateOf(false) }
    // 歌詞が見つからなかった曲は、その曲の間だけ歌詞表示をオフにする（曲が変われば自動で再検索）
    var lyricsDisabledUri by remember { mutableStateOf<String?>(null) }
    var notFoundMsgVisible by remember { mutableStateOf(false) }
    // 歌詞の対訳（洋楽向け）: 歌詞ブラウズ内のボタンでON/OFFする
    var lyricTranslations by remember { mutableStateOf<List<String>?>(null) }
    val translationEnabledState = remember { mutableStateOf(false) }
    var translationEnabled by translationEnabledState
    LaunchedEffect(Unit) {
        translationEnabled = repo.prefManager.isLyricTranslationEnabled()
    }
    LaunchedEffect(lyricsLines, translationEnabled) {
        lyricTranslations = null
        val lines = lyricsLines
        if (translationEnabled && lines != null && lines.isNotEmpty()) {
            lyricTranslations = LyricsManager.translateToJapanese(
                context,
                musicPlayerManager.currentTitle,
                musicPlayerManager.currentArtist,
                musicPlayerManager.currentAlbum,
                lines
            )
        }
    }

    // 外部セッション（Spotify等）の歌詞・再生状態は MusicController が担う
    MusicSessionEffects(music, translationEnabled)

    // ローカル再生中は、その曲のファイルパスを MusicController に渡す（同フォルダ .lrc の優先取得用）
    LaunchedEffect(musicPlayerManager.currentSongUri, allApps) {
        val uri = musicPlayerManager.currentSongUri
        music.lyricsFilePath = if (uri == null) null else allApps.firstOrNull { it.packageName == uri }?.filePath
    }

    // 表示用の歌詞ソース: ローカル再生中は従来の取得フロー、そうでなければ外部セッション
    val isLocalPlayback = localInCharge
    fun toggleKaraokeMode() {
        if (karaokeMode) {
            exitKaraokeMode()
        } else {
            karaokePrevVocalCancel = repo.prefManager.isVocalCancelEnabled()
            karaokeVcLevel = repo.prefManager.getVocalCancelLevel()
            karaokeKey = repo.prefManager.getKeySemitones()
            karaokeSpeed = repo.prefManager.getPlaybackSpeed()
            if (isLocalPlayback) {
                repo.prefManager.setVocalCancelEnabled(true)
            }
            // 外部アプリ再生中はトーストを出さない（テロップ側のグレーアウト＋注意書きで伝える）
            browsePvMode = false
            karaokeMode = true
        }
    }
    val activeLyricsLines: List<LyricLine>? = if (isLocalPlayback) lyricsLines else music.lyricLines.takeIf { it.isNotEmpty() }
    val activePositionMs: Long = if (isLocalPlayback) musicPlayerManager.currentPosition else music.positionMs
    val activeOffsetMs: Long = if (isLocalPlayback) lyricOffsetMs else music.lyricOffsetMs
    val activeLyricsSource: String = if (isLocalPlayback) lyricsSource else music.lyricsSource
    val activeLyricsLoading: Boolean = if (isLocalPlayback) lyricsLoading else music.lyricsLoading
    val activeTranslations: List<String>? = if (isLocalPlayback) lyricTranslations else music.translations
    val activeTitle: String = if (isLocalPlayback) musicPlayerManager.currentTitle else music.trackTitle
    val activeArtist: String = if (isLocalPlayback) musicPlayerManager.currentArtist else music.trackArtist
    val activeAlbum: String = if (isLocalPlayback) musicPlayerManager.currentAlbum else music.trackAlbum
    val activeDurationMs: Long = if (isLocalPlayback) musicPlayerManager.duration else music.durationMs
    // 歌詞ブラウズのメニュー用トグル状態（ランチャー版ブラウズのフル機能に必要）
    val karaokeUnderlayState = remember { mutableStateOf(repo.prefManager.isKaraokeUnderlayEnabled()) }
    var karaokeUnderlay by karaokeUnderlayState
    var karaokeHalo by remember { mutableFloatStateOf(repo.prefManager.getKaraokeUnderlayHalo()) }
    val pvEnabledState = remember { mutableStateOf(repo.prefManager.isPvEnabled()) }
    var pvEnabled by pvEnabledState
    val lyricsBoldUiState = remember { mutableStateOf(repo.prefManager.isLyricsBold()) }
    var lyricsBoldUi by lyricsBoldUiState
    val boldScopeUiState = remember { mutableStateOf(repo.prefManager.getLyricsBoldScope()) }
    var boldScopeUi by boldScopeUiState
    // 音質（DSP帯域拡張）: ホームの音質ボタン用
    var bandwidthExtEnabled by remember { mutableStateOf(repo.prefManager.isBandwidthExtensionEnabled()) }
    var bandwidthExtLevel by remember { mutableFloatStateOf(repo.prefManager.getBandwidthExtensionLevel()) }
    var discDropOnPv by remember { mutableStateOf(repo.prefManager.isDiscDropOnPvEnabled()) }
    var vocalCancelEnabled by remember { mutableStateOf(repo.prefManager.isVocalCancelEnabled()) }
    var vocalCancelLevel by remember { mutableFloatStateOf(repo.prefManager.getVocalCancelLevel()) }
    var cassetteEnabled by remember { mutableStateOf(repo.prefManager.isCassetteModeEnabled()) }
    var cassetteLevel by remember { mutableFloatStateOf(repo.prefManager.getCassetteLevel()) }
    var pitch432Enabled by remember { mutableStateOf(repo.prefManager.isPitch432Enabled()) }
    var normalizeEnabled by remember { mutableStateOf(repo.prefManager.isNormalizeEnabled()) }
    var compressorEnabled by remember { mutableStateOf(repo.prefManager.isCompressorEnabled()) }
    var compressorLevel by remember { mutableFloatStateOf(repo.prefManager.getCompressorLevel()) }
    var enhancerEnabled by remember { mutableStateOf(repo.prefManager.isEnhancerEnabled()) }
    var enhancerLevel by remember { mutableFloatStateOf(repo.prefManager.getEnhancerLevel()) }
    var analogAmpEnabled by remember { mutableStateOf(repo.prefManager.isAnalogAmpEnabled()) }
    var analogAmpLevel by remember { mutableFloatStateOf(repo.prefManager.getAnalogAmpLevel()) }
    var playbackSpeed by remember { mutableFloatStateOf(repo.prefManager.getPlaybackSpeed()) }
    var keySemitones by remember { mutableIntStateOf(repo.prefManager.getKeySemitones()) }
    var bitPerfectEnabled by remember { mutableStateOf(repo.prefManager.isBitPerfectEnabled()) }
    var showAudioQualityDialog by remember { mutableStateOf(false) }

    // ステータスバー歌詞オーバーレイ: 設定がONで権限があればサービスを起動しておく
LaunchedEffect(Unit) {
        if (repo.prefManager.isLyricsEnabled() && repo.prefManager.isPvOverlayEnabled() && android.provider.Settings.canDrawOverlays(context)) {
            // 自己修復: サービスが死んでいる・応答していないときは、トグルし直さなくても再起動する
            val svc = com.example.nissingeppomusic.service.LyricsOverlayService
            // 再起動は start の呼び直しだけで行う。stop を挟むと前景サービスの開始が競合し、
            // 制限時間内に前景化できずアプリごと落ちることがあるため、ここでは止めない
            svc.start(context)
        }
    }

// 権限画面から戻った直後など、画面が再表示されるタイミングでも起動を確認する
    // （初回起動チェックだけだと、許可した後にサービスが始まらないことがあった）
    val overlayLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
DisposableEffect(overlayLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                com.example.nissingeppomusic.service.LyricsOverlayService.launcherInForeground = true
                // オーバーレイの歌詞ボタンから開かれたときは、そのまま歌詞ページを出す
                if (repo.prefManager.isOpenLyricsRequested()) {
                    repo.prefManager.clearOpenLyricsRequest()
                    isLyricsBrowsing = true
                }
                if (repo.prefManager.isLyricsEnabled() && repo.prefManager.isPvOverlayEnabled() && android.provider.Settings.canDrawOverlays(context)) {
                    val svc = com.example.nissingeppomusic.service.LyricsOverlayService
                    svc.start(context)
                }
            } else if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                com.example.nissingeppomusic.service.LyricsOverlayService.launcherInForeground = false
            }
        }
        overlayLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { overlayLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(lyricsDisabledUri) {
        if (lyricsDisabledUri != null) {
            notFoundMsgVisible = true
            delay(4000)
            notFoundMsgVisible = false
        }
    }
    LaunchedEffect(showLyrics, musicPlayerManager.currentSongUri, lyricsRefreshTick) {
        val uri = musicPlayerManager.currentSongUri
        if (showLyrics && uri != null && uri != lyricsSongUri) {
            lyricsLoading = true
            lyricsLines = null // 前の曲の歌詞が残らないよう、取得開始で即クリア
            lyricsSource = ""
            lyricsNotFound = false
            val song = allApps.firstOrNull { it.packageName == uri }
            // 選曲直後は「前の曲の長さ」が残っていて、それを使うと別曲・別バージョンの歌詞を
            // 掴む誤照合の原因になる。この曲の長さが確定するまで最大2秒だけ待つ
            var waitedMs = 0
            while (waitedMs < 2000 && !(musicPlayerManager.durationSongUri == uri && musicPlayerManager.duration > 0L)) {
                delay(100)
                waitedMs += 100
            }
            val fetchDurationMs = if (musicPlayerManager.durationSongUri == uri) musicPlayerManager.duration else 0L
            val result = LyricsManager.getSyncedLyrics(
                context = context,
                title = musicPlayerManager.currentTitle,
                artist = musicPlayerManager.currentArtist,
                album = musicPlayerManager.currentAlbum,
                durationMs = fetchDurationMs,
                filePath = song?.filePath
            )
            lyricsLines = result
            lyricsSource = if (result != null) LyricsManager.lastFetchSource else ""
            lyricsSongUri = uri
            lyricsNotFound = result == null
            if (result == null) lyricsDisabledUri = uri else if (lyricsDisabledUri == uri) lyricsDisabledUri = null
            lyricsLoading = false
        }
    }

    var showWelcomeTutorial by remember { mutableStateOf(false) }
    var showIndexTutorial by remember { mutableStateOf(false) }
    var showHideTutorial by remember { mutableStateOf(false) }

    var searchDestSel by remember { mutableStateOf(repo.prefManager.getSearchDestinations()) }
    var searchDestJumpKey by remember { mutableStateOf(0) }
    // ページが切り替わるたびにアクセントカラー等を自動再読込
    LaunchedEffect(currentLauncherPage) {
        accentHex = repo.prefManager.getAccentColorHex()
        searchDestSel = repo.prefManager.getSearchDestinations()
        subHex = repo.prefManager.getSubColorHex()
        thirdHex = repo.prefManager.getThirdColorHex()
        matchArtwork = repo.prefManager.isMatchArtworkColor()
        bgMode = repo.prefManager.getBackgroundMode()
        bgOverlay = repo.prefManager.getBackgroundOverlay()
        matchWallpaper = repo.prefManager.isMatchWallpaperColor()
        homeDiscLayout = repo.prefManager.getHomeDiscLayout()
        disc3d = repo.prefManager.isDisc3dEnabled()
        disc3dTilt = repo.prefManager.isDisc3dTiltEnabled()
        liquidBackground = repo.prefManager.isLiquidBackgroundEnabled()
        lyricsDisplayMode = repo.prefManager.getLyricsDisplayMode()
        lyricsPvFont = repo.prefManager.getLyricsPvFont()
        discDropOnPv = repo.prefManager.isDiscDropOnPvEnabled()
        vocalCancelEnabled = repo.prefManager.isVocalCancelEnabled()
        vocalCancelLevel = repo.prefManager.getVocalCancelLevel()
        cassetteEnabled = repo.prefManager.isCassetteModeEnabled()
        cassetteLevel = repo.prefManager.getCassetteLevel()
        pitch432Enabled = repo.prefManager.isPitch432Enabled()
        playbackSpeed = repo.prefManager.getPlaybackSpeed()
        keySemitones = repo.prefManager.getKeySemitones()
        bitPerfectEnabled = repo.prefManager.isBitPerfectEnabled()
        musicPlayerManager.applyPlaybackTuning()
        if (currentLauncherPage == 1) {
            if (!repo.prefManager.isFirstWelcomeTutorialShown()) {
                showWelcomeTutorial = true
            }
        } else if (currentLauncherPage == 2) {
            if (!repo.prefManager.isFirstIndexTutorialShown()) {
                showIndexTutorial = true
            } else if (!repo.prefManager.isFirstHideTutorialShown()) {
                showHideTutorial = true
            }
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var searchPanelOpen by remember { mutableStateOf(false) }
    LaunchedEffect(currentLauncherPage) { if (currentLauncherPage != 2) searchPanelOpen = false }
    // 検索の行き先: 外部サービスの検索へクエリを渡す
    fun openExternalSearch(kind: String) {
        val enc = Uri.encode(searchQuery.trim())
        val uri = when (kind) {
            "spotify" -> "spotify:search:$enc"
            "ytmusic" -> "https://music.youtube.com/search?q=$enc"
            "youtube" -> "https://www.youtube.com/results?search_query=$enc"
            "apple" -> "https://music.apple.com/jp/search?term=$enc"
            "soundcloud" -> "https://soundcloud.com/search?q=$enc"
            "niconico" -> "https://www.nicovideo.jp/search/$enc"
            "amazon" -> "https://music.amazon.co.jp/search/$enc"
            "linemusic" -> "https://music.line.me/webapp/search?query=$enc"
            "awa" -> "https://s.awa.fm/search?q=$enc"
            else -> null
        } ?: return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
        } catch (e: Exception) {
            if (kind == "spotify") {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/$enc")))
                } catch (e2: Exception) { }
            }
        }
    }
        var librarySortMode by remember { mutableStateOf(repo.prefManager.getLibrarySortMode()) }
        var librarySortDescending by remember { mutableStateOf(repo.prefManager.getLibrarySortDescending()) }
        var selectedAlbumFilter by remember { mutableStateOf<String?>(null) }
        var selectedArtistFilter by remember { mutableStateOf<String?>(null) }
    var isSearchActive by remember { mutableStateOf(false) }

    // ページ切り替え時の一時的引っ込みアニメーション用状態
    var isTransitioning by remember { mutableStateOf(false) }

    var customBackgroundPath by remember { mutableStateOf(repo.prefManager.getCustomBackgroundPath()) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                val destFile = File(context.filesDir, "custom_bg.png")
                FileOutputStream(destFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                val path = destFile.absolutePath
                repo.prefManager.setCustomBackgroundPath(path)
                customBackgroundPath = path
            } catch (_: Exception) {}
        }
    }

    var selectedAppForOption by remember { mutableStateOf<AppInfo?>(null) }
    // アルバム／アーティストの読み仮名登録ダイアログの対象（packageName に "album::名前" / "artist::名前"、customYomi に現在の読みが入る）
    var nameYomiTarget by remember { mutableStateOf<AppInfo?>(null) }
    var yomiVersion by remember { mutableIntStateOf(0) }

    var showSettingsScreen by remember { mutableStateOf(false) }

    // --- フォルダ管理状態 (Page 2 用) ---
    var showFolderAppSelectDialog by remember { mutableStateOf(false) }
    var showDeleteFolderDialog by remember { mutableStateOf(false) }
    var showPlaylistReorderDialog by remember { mutableStateOf(false) }

    var isEditingFolder by remember { mutableStateOf(false) }
    var editingFolderNameInput by remember { mutableStateOf("") }
    var editingSelectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }

    var isHideMode by remember { mutableStateOf(false) }
    var showPasscodeDialog by remember { mutableStateOf(false) }
    var indexTapCount by remember { mutableIntStateOf(0) }
    var lastIndexTapMs by remember { mutableLongStateOf(0L) }

    var newFolderNameInput by remember { mutableStateOf("") }

    val folderList = remember(foldersMap) {
        foldersMap.map { (id, pair) -> Pair(id, pair.first) }
    }

    // フォルダ左円・フォルダ右円・一覧右円は共通部品（DiscCarousel）の状態で駆動する
    val folderDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 24f)
    var folderSelectedIndex by remember { mutableIntStateOf(0) }
    val folderAppDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 20f)
    val trackDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 20f)
    fun snapDiscTo(state: DiscCarouselState, angle: Float) {
        state.rawRotation = angle
        coroutineScope.launch { state.rotationAnim.snapTo(angle) }
    }
    var isHoldingFolderWheel by remember { mutableStateOf(false) }
    val folderStepAngle = 24f

    // フォルダ画面の階層ナビ（M169b）: 左円の項目は階層（ルート=3カテゴリ／ランキング／おすすめ／Myプレイリスト）ごとに変わる
    var folderNavPath by remember { mutableStateOf<List<String>>(emptyList()) }
    var folderPendingFocusId by remember { mutableStateOf<String?>(null) }
    var rankingArtist by remember { mutableStateOf<String?>(null) }
    val folderNavEntries = remember(folderNavPath, folderList) { buildFolderNavEntries(folderNavPath, folderList) }
    LaunchedEffect(folderNavPath) {
        folderSelectedIndex = 0
        snapDiscTo(folderDiscState, 0f)
        rankingArtist = null
    }
    // ライブラリ: 並び替え/絞り込みが変わった時だけ先頭へ戻す（M190。ページ入場では戻さない）
    LaunchedEffect(librarySortMode, selectedAlbumFilter, selectedArtistFilter) {
        trackDiscState.rawRotation = 0f
        coroutineScope.launch { trackDiscState.rotationAnim.snapTo(0f) }
    }
    LaunchedEffect(folderNavEntries, folderPendingFocusId) {
        val pid = folderPendingFocusId ?: return@LaunchedEffect
        val idx = folderNavEntries.indexOfFirst { it.id == pid }
        if (idx >= 0) {
            folderSelectedIndex = idx
            snapDiscTo(folderDiscState, (-idx * folderStepAngle).coerceIn(-((folderNavEntries.size - 1) * folderStepAngle).coerceAtLeast(0f), 0f))
            folderPendingFocusId = null
        }
    }
    val folderEntries = remember(folderNavEntries) {
        folderNavEntries.map { e ->
            when {
                e.id == "NEW_FOLDER" -> DiscEntry(id = e.id, label = e.label, icon = { WhitePlusIcon(size = 36.dp, color = Color.White) })
                e.id == "__back" -> DiscEntry(id = e.id, label = e.label, icon = { LucideIcon(LucideRotateCcw, size = 30.dp, color = Color.White) })
                else -> DiscEntry(id = e.id, label = e.label, icon = { WhiteFolderIcon(size = 36.dp, color = Color.White) })
            }
        }
    }

    val selectedNavEntry = folderNavEntries.getOrNull(folderSelectedIndex)
    val selectedNavId = selectedNavEntry?.id

    val defaultFolderName = "フォルダ"
    // 手動フォルダが選択されているときだけ従来どおりフォルダIDを返す（上部バーや削除ダイアログはこの前提で動く）
    val selectedFolderId = when {
        selectedNavId == "NEW_FOLDER" -> "NEW_FOLDER"
        selectedNavId?.startsWith("folder::") == true -> selectedNavId.removePrefix("folder::")
        else -> null
    }
    val selectedFolderName = selectedNavEntry?.label ?: defaultFolderName

    // --- 左右の円の固定絶対座標配置 ---
    val disc1RadiusDp = 165f
    val disc1CenterXNormal = -80f
    val disc1CenterXHome = 15f // ホーム画面ではさらに右へ寄せてジャケットを見やすく
    // レイアウト設定: 大きめ（常時）／従来（常時）／自動（再生中だけ大きめ、停止すると引っ込む）
    val isBigDiscLayout = currentLauncherPage == 1 &&
        (homeDiscLayout == "artwork" || (homeDiscLayout == "auto" && musicPlayerManager.isPlaying))
    val activeDisc1CenterX = if (isBigDiscLayout) disc1CenterXHome else disc1CenterXNormal
    // PV表示中は左右の円盤を少し下げて、上の歌詞文字と被らないようにする
    val pvDiscShiftY by animateFloatAsState(
        targetValue = when {
            !discDropOnPv -> 0f
            lyricsDisplayMode == "multi" && showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing && activeLyricsLines != null -> 120f
            lyricsPvMode && showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing && activeLyricsLines != null -> 80f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "pvDiscShiftY"
    )
    val disc1CenterY = screenHeightDp * 0.50f + pvDiscShiftY + discOffsetY

    val disc2RadiusDp = 165f
    val disc2CenterX = screenWidthDp + 80f
    val disc2CenterY = screenHeightDp * 0.50f + pvDiscShiftY + discOffsetY

    // 再生履歴にもとづく並び替え（再生数順・最近再生順）用の索引
    val playCounts: Map<String, Int> = remember(playHistoryVersion, allApps) { repo.prefManager.getPlayCounts() }
    val lastPlayedMap: Map<String, Long> = remember(playHistoryVersion, allApps) { repo.prefManager.getLastPlayedMap() }
    // フォルダ画面用: 統合再生統計・お気に入り・歌詞の有無（M169b/M170）
    val trackPlayStats = remember(playCounts, lastPlayedMap, allApps) { aggregatedTrackStats(allApps, playCounts, lastPlayedMap) }
    var favoritePaths by remember { mutableStateOf(repo.prefManager.getFavoritePaths()) }
    var lyricsPresence by remember { mutableStateOf<Map<String, Triple<Boolean, Boolean, Boolean>>>(emptyMap()) }
    LaunchedEffect(allApps) {
        if (allApps.isNotEmpty()) {
            val tracksSnapshot = allApps
            lyricsPresence = withContext(Dispatchers.IO) {
                tracksSnapshot.mapNotNull { t ->
                    LyricsManager.lyricsPresenceForFile(context, t.filePath.ifEmpty { t.packageName }, t.label, t.artist, t.album)
                        ?.let { p -> t.packageName to p }
                }.toMap()
            }
        }
    }
    // お気に入り（M171）: 現在の曲のキーと登録状態、中央バーストの駆動
    val currentFavoriteKey: String? = if (isLocalPlayback) {
        musicPlayerManager.queue.getOrNull(musicPlayerManager.currentQueueIndex)?.filePath?.takeIf { it.isNotBlank() }
    } else if (music.trackTitle.isNotBlank()) {
        "ext|" + music.trackTitle + "|" + music.trackArtist
    } else null
    val isCurrentFavorite = currentFavoriteKey != null && favoritePaths.contains(currentFavoriteKey)
    var favBurstTrigger by remember { mutableIntStateOf(0) }
    var favBurstFavorited by remember { mutableStateOf(true) }
    fun toggleFavorite() {
        val key = currentFavoriteKey ?: return
        val now = !favoritePaths.contains(key)
        repo.prefManager.setFavoritePath(key, now)
        favoritePaths = repo.prefManager.getFavoritePaths()
        favBurstFavorited = now
        favBurstTrigger++
    }
    fun favoriteFromDoubleTap() {
        val key = currentFavoriteKey ?: return
        if (!favoritePaths.contains(key)) {
            repo.prefManager.setFavoritePath(key, true)
            favoritePaths = repo.prefManager.getFavoritePaths()
        }
        favBurstFavorited = true
        favBurstTrigger++
    }
    // 歌詞キャッシュの事前取得（M173）: 未取得の曲を裏で順に取得する（初回は全曲、以降は差分のみ）
    var lyricsPrecacheDone by remember { mutableStateOf(false) }
    LaunchedEffect(allApps) {
        if (allApps.isEmpty() || lyricsPrecacheDone) return@LaunchedEffect
        lyricsPrecacheDone = true
        val targets = allApps.distinctBy { it.label + "\u0001" + it.artist + "\u0001" + it.album }
        backgroundBusyCount++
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
            backgroundBusyCount--
        }
    }
    val usageTierOf: Map<String, Int> = remember(playCounts, allApps) {
        val used = allApps.filter { (playCounts[it.packageName] ?: 0) > 0 }
            .sortedByDescending { playCounts[it.packageName] ?: 0 }
        val n = used.size
        val map = HashMap<String, Int>()
        if (n > 0) {
            used.forEachIndexed { rank, app ->
                map[app.packageName] = 5 - minOf(4, (rank * 5) / n)
            }
        }
        map
    }
    val recentLabelOf: Map<String, String> = remember(lastPlayedMap, allApps) {
        fun dayStart(t: Long): Long {
            val c = java.util.Calendar.getInstance()
            c.timeInMillis = t
            c.set(java.util.Calendar.HOUR_OF_DAY, 0)
            c.set(java.util.Calendar.MINUTE, 0)
            c.set(java.util.Calendar.SECOND, 0)
            c.set(java.util.Calendar.MILLISECOND, 0)
            return c.timeInMillis
        }
        val todayStart = dayStart(System.currentTimeMillis())
        val map = HashMap<String, String>()
        for (app in allApps) {
            val ts = lastPlayedMap[app.packageName] ?: 0L
            map[app.packageName] = if (ts <= 0L) {
                "未再生"
            } else {
                val days = Math.round((todayStart - dayStart(ts)).toDouble() / 86400000.0).toInt().coerceAtLeast(0)
                when {
                    days <= 0 -> "今日"
                    days == 1 -> "昨日"
                    days in 2..6 -> "${days}日前"
                    days in 7..29 -> "1週間以上前"
                    else -> "1か月以上前"
                }
            }
        }
        map
    }
    val recentIndexOrder = listOf("今日", "昨日", "2日前", "3日前", "4日前", "5日前", "6日前", "1週間以上前", "1か月以上前", "未再生")
    val usageIndexActive = librarySortMode == "usage" && searchQuery.isBlank() && !isHideMode && selectedAlbumFilter == null && selectedArtistFilter == null
    val recentIndexActive = librarySortMode == "recent" && searchQuery.isBlank() && !isHideMode && selectedAlbumFilter == null && selectedArtistFilter == null
    val indexItems: List<String> = when {
        usageIndexActive -> listOf("★★★★★", "★★★★", "★★★", "★★", "★")
        recentIndexActive -> recentIndexOrder.filter { label -> allApps.any { !it.isHidden && (recentLabelOf[it.packageName] ?: "未再生") == label } }
        else -> {
            // 索引の英語行の表示と、該当する曲がない行の非表示（ランチャー版の索引仕様を移行）
            val showEn = repo.prefManager.isIndexShowEnglish()
            val base = if (showEn) INDEX_ITEMS else INDEX_ITEMS.filter { it[0].code > 128 }
            if (!repo.prefManager.isIndexHideEmptyEnabled()) base else base.filter { c ->
                allApps.any { app ->
                    !app.isHidden && (app.initialJapanese.ifBlank { "＃" } == c || app.initialEnglish == c)
                }
            }.ifEmpty { base }
        }
    }
    val indexGroupOf: (AppInfo) -> String = { app ->
        when {
            usageIndexActive -> "★".repeat(usageTierOf[app.packageName] ?: 1)
            recentIndexActive -> recentLabelOf[app.packageName] ?: "未再生"
            else -> app.initialJapanese.ifBlank { "＃" }
        }
    }

    // --- 左側（索引ダイヤル）の状態管理 ---
    val indexDiscState = key(indexItems.size) { rememberDiscCarouselState(initialIndex = 0, stepAngle = 360f / indexItems.size) }
    val indexEntries = remember(indexItems) { indexItems.map { DiscEntry(id = it, label = it, icon = {}) } }
    var indexSelected by remember { mutableIntStateOf(repo.prefManager.getAppListIndexChar()?.let { c -> indexItems.indexOf(c) }?.takeIf { it >= 0 } ?: 0) }
    var isHoldingLeft by remember { mutableStateOf(false) }
    var isHoldingRight by remember { mutableStateOf(false) }
    val stepAngle = 360f / indexItems.size

    val animatedDisc1CenterX by animateFloatAsState(
        targetValue = when {
            isTransitioning -> -disc1RadiusDp
            else -> activeDisc1CenterX
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "Disc1CenterX"
    )

    val animatedDisc2CenterX by animateFloatAsState(
        targetValue = when {
            isTransitioning || isHoldingLeft || isHoldingFolderWheel -> screenWidthDp + disc2RadiusDp
            else -> disc2CenterX
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "Disc2CenterX"
    )

    val selectedIndex = indexSelected
    val selectedIndexChar = remember(selectedIndex, indexItems) {
        if (selectedIndex in indexItems.indices) indexItems[selectedIndex] else null
    }
    // 索引の選択位置を保持する（M190。ランチャーと同じ方式）
    LaunchedEffect(selectedIndexChar) {
        selectedIndexChar?.let { repo.prefManager.saveAppListIndexChar(it) }
    }

    var lastHapticIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(selectedIndex) {
        if ((selectedIndex != -1) && (selectedIndex != lastHapticIndex) && (lastHapticIndex != -1)) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastHapticIndex = selectedIndex
    }

    fun changePageWithTransition(targetPage: Int) {
        if (currentLauncherPage == targetPage || isTransitioning) return
        coroutineScope.launch {
            isHoldingLeft = false
            isHoldingRight = false
            isHoldingFolderWheel = false
            isTransitioning = true
            delay((220 / pageTransitionSpeed).toLong().coerceAtLeast(0L))
            currentLauncherPage = targetPage
            isSearchActive = false
            searchQuery = ""
            keyboardController?.hide()
            delay(60)
            isTransitioning = false
        }
    }

    // 曲タップ: 表示中の一覧をそのまま再生キューにして、タップした曲から再生する
    val onAppClick: (String, List<AppInfo>) -> Unit = { songUri, contextList ->
        coroutineScope.launch {
            val song = contextList.find { it.packageName == songUri }
                ?: allApps.find { it.packageName == songUri }
            if (song != null) {
                val queueApps = contextList.filter {
                    !it.packageName.startsWith("album::") && !it.packageName.startsWith("artist::")
                }
                val startIndex = queueApps.indexOfFirst { it.packageName == songUri }
                if (queueApps.size > 1 && startIndex >= 0) {
                    musicPlayerManager.playQueue(
                        queueApps.map {
                            MusicPlayerManager.QueueItem(it.packageName, it.label, it.artist, it.album, it.albumArt, it.filePath)
                        },
                        startIndex
                    )
                } else {
                    musicPlayerManager.playSong(
                        uriString = song.packageName,
                        title = song.label,
                        artist = song.artist,
                        album = song.album,
                        albumArt = song.albumArt,
                        filePath = song.filePath
                    )
                }
                changePageWithTransition(1)
            }
        }
    }

    val transitionAlpha by animateFloatAsState(
        targetValue = if (isTransitioning) 0.0f else 1.0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "TransitionAlpha"
    )

    val appDiscIconSize = repo.prefManager.getAppDiscIconSizeDp()
    val appDiscTextSize = repo.prefManager.getAppDiscTextSizeSp()
    val appDiscLetterSpacing = repo.prefManager.getAppDiscLetterSpacingSp()
    val appDiscStepAngle = repo.prefManager.getAppDiscStepAngle()

    var fontChoice by remember { mutableStateOf(repo.prefManager.getFontChoice()) }
    var customFontPath by remember { mutableStateOf(repo.prefManager.getCustomFontPath()) }
    var useCustomFont by remember { mutableStateOf(repo.prefManager.isUseCustomFont()) }

    // フォントのダウンロード式化（M178）: 選択中のフォントが未ダウンロードなら裏で取得する
    var fontDlTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val keys = listOf(fontChoice, lyricsPvFont, repo.prefManager.getLyricsEnFont()).distinct()
        var changed = false
        for (k in keys) {
            if (FontDownloader.isDownloadable(k) && !FontDownloader.isDownloaded(context, k)) {
                if (FontDownloader.download(context, k)) changed = true
            }
        }
        if (changed) fontDlTick++
    }

    val currentFontFamily = remember(fontChoice, customFontPath, useCustomFont, fontDlTick) {
        parseFontFamily(fontChoice, if (useCustomFont) customFontPath else null)
    }

    // 歌詞フォント（ブラウズ表示をルートBoxの外へ出すため、本体レベルで用意する）
    val lyricsFontFamily = parseFontFamily(lyricsPvFont, if (lyricsPvFont == "custom") customFontPath else null)
    val lyricsEnFontChoice = repo.prefManager.getLyricsEnFont()
    val lyricsEnFontFamily = if (lyricsEnFontChoice == "same") lyricsFontFamily else parseFontFamily(lyricsEnFontChoice, if (lyricsEnFontChoice == "custom") repo.prefManager.getLyricsEnCustomFontPath() else null)
    val lyricsBold = repo.prefManager.isLyricsBold()
    val lyricWeight = if (lyricsBold) FontWeight.Bold else FontWeight.Normal
    // 太字の適用範囲（ランチャーと同一仕様）: PVとホーム表示はホーム側、ブラウズと全画面はページ側
    val boldScope = repo.prefManager.getLyricsBoldScope()
    val homeLyricWeight = if (lyricsBold && boldScope != "pages") FontWeight.Bold else FontWeight.Normal
    val pagesLyricWeight = if (lyricsBold && boldScope != "home") FontWeight.Bold else FontWeight.Normal

    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = currentFontFamily),
        LocalLauncherFontFamily provides currentFontFamily
    ) {
        Box(
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed && !it.previousPressed }) {
                            dialLastTouchMs = System.currentTimeMillis()
                        }
                    }
                }
            }
        ) {
        // 歌詞ブラウズ中は背面全体をぼかす（ブラウズ本体はBoxの外に出して鮮明に保つ）
        val browseBlurRadius by animateFloatAsState(
            targetValue = if (isLyricsBrowsing && !browsePvMode) 22f else 0f,
            animationSpec = tween(durationMillis = 320),
            label = "browseBlur"
        )
        val browseDimAlpha by animateFloatAsState(
            targetValue = if (isLyricsBrowsing) 0.38f else 0f,
            animationSpec = tween(durationMillis = 320),
            label = "browseDim"
        )
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val r = browseBlurRadius
                renderEffect = if (r > 0.5f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    androidx.compose.ui.graphics.BlurEffect(r, r, androidx.compose.ui.graphics.TileMode.Clamp)
                } else {
                    null
                }
            }
        ) {
            WallpaperBackground(
                customPath = repo.prefManager.getPageWallpaperPath(currentLauncherPage) ?: customBackgroundPath,
                updateKey = backgroundUpdateKey,
                isHome = (currentLauncherPage == 1),
                currentAlbumArt = if (useArtworkBg || bgOverlay == "artwork" || bgOverlay == "blur") (if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt) else null,
                dynamicBackground = artworkBackground,
                artworkBackgroundStyle = when (bgMode) { "artwork_blur" -> "blur"; "artwork" -> "raw"; else -> "solid" },
                overlayMode = bgOverlay,
                liquidEnabled = liquidBackground,
                liquidAccent = effectiveAccent,
                liquidSub = effectiveSub,
                liquidThird = effectiveThird,
                staticMode = isLyricsBrowsing || pvFullscreen || !(musicPlayerManager.isPlaying || music.isPlaying),
                liquidSpeed = liquidSpeed,
                liquidAlphaMul = liquidAlpha,
                wallpaperBlurDp = wallpaperBlur
            )

            // 文字PV風レイヤー: 背景のすぐ上（他の要素の奥）に、行ごとに大きさ・傾き・位置を変えて大きく表示
            val pvPartsEntry = repo.prefManager.isPvPartsEntryEnabled()
            if (lyricsPvMode && showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing && !isRackShown) {
                val pvLines = activeLyricsLines
                if (pvLines != null) {
                    Box(modifier = Modifier.offset(x = pvOffsetX.dp)) {
                        LyricsPvLayer(
                            lines = pvLines,
                            positionMs = activePositionMs,
                            lyricOffsetMs = activeOffsetMs,
                            bold = lyricsBold && boldScope != "pages",
                            fontFamily = lyricsFontFamily,
                            accentColor = effectiveAccent,
                            screenWidthDp = pvEffWidth,
                            translationEnabled = translationEnabled,
                            translations = activeTranslations,
                            pvTopDp = (195f + pvTopOffset).dp,
                            interludeTopDp = (175f + pvTopOffset).dp,
                            translationTopDp = 350.dp,
                            partsEntry = pvPartsEntry,
                            enFontFamily = lyricsEnFontFamily,
                            pvTilt3d = disc3d,
                            tiltX = discTiltX,
                            tiltY = discTiltY,
                            onSeek = { ms -> if (isLocalPlayback) musicPlayerManager.seekTo(ms) else music.seekTo(ms) },
                            onNextTrack = {
                                if (isLocalPlayback) {
                                    val qi = musicPlayerManager.currentQueueIndex
                                    if (qi >= 0) musicPlayerManager.playAtQueuePosition(qi + 1)
                                }
                            },
                            pvFontScale = pvFontScale * (pvEffHeight / 200f),
                            pvBaseColor = when (pvTextColorMode) {
                                "accent" -> effectiveAccent
                                "black" -> Color.Black
                                else -> Color.White
                            },
                            pvRuby = pvRuby,
                            pvInterludeArt = pvInterludeArt
                        )
                    }
                }
            }

            // 歌詞の取得中は、PV／複数行モードでも前の曲の歌詞を残さず読み込み表示を出す
            if (showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing && activeLyricsLoading && activeLyricsLines == null && lyricsDisplayMode != "line") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 215.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = accentColor, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = "取得中…",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 15.sp,
                            style = LocalTextStyle.current.copy(fontFamily = lyricsFontFamily)
                        )
                    }
                }
            }

            if (showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing && notFoundMsgVisible && lyricsDisplayMode != "line") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 215.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "歌詞が見つかりませんでした",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 15.sp,
                        style = LocalTextStyle.current.copy(fontFamily = lyricsFontFamily)
                    )
                }
            }

            // 複数行モード: 円を下げてできた上の空白に、前・今・次の3行を表示（今の行が大きめ）
            if (lyricsDisplayMode == "multi" && showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing) {
                val multiLines = activeLyricsLines
                if (multiLines != null) {
                    LauncherMultiLineLyrics(
                        lines = multiLines,
                        positionMs = activePositionMs,
                        lyricOffsetMs = activeOffsetMs,
                        translationEnabled = translationEnabled,
                        translations = activeTranslations,
                        fontFamily = lyricsFontFamily,
                        enFontFamily = lyricsEnFontFamily,
                        lyricWeight = homeLyricWeight,
                        accentColor = accentColor,
                        subColor = effectiveSub,
                        thirdColor = effectiveThird,
                        accentGlow = accentGlow,
                        karaokeUnderlay = karaokeUnderlay,
                        underlayHaloDp = karaokeHalo,
                        screenWidthDp = screenWidthDp,
                        topPaddingDp = topPaddingDp,
                    )
                }
            }

            // --- メインコンテンツ描画 (0: 設定, 1: ホーム, 2: アプリ一覧, 3: フォルダ) ---
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = transitionAlpha }
            ) {
                // お気に入り登録用のダブルタップ検知（M171）: ホーム画面で、上のレイヤーが消費しなかったダブルタップだけを受ける
                if (currentLauncherPage == 1 && !isLyricsBrowsing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(onDoubleTap = { favoriteFromDoubleTap() })
                            }
                    )
                }
                if (!(isLyricsBrowsing && browsePvMode)) {
                when (currentLauncherPage) {
                    0 -> {
                        // --- 0: 設定画面 ---
                        SettingsScreen(
                            repo = repo,
                            searchDestJumpKey = searchDestJumpKey,
                            onSearchDestJumpConsumed = { searchDestJumpKey = 0 },
                            onBack = {
                                changePageWithTransition(1)
                            },
                            onChanged = {
                                accentHex = repo.prefManager.getAccentColorHex()
        searchDestSel = repo.prefManager.getSearchDestinations()
                                customBackgroundPath = repo.prefManager.getCustomBackgroundPath()
                                backgroundUpdateKey = System.currentTimeMillis()
                                customFontPath = repo.prefManager.getCustomFontPath()
                                useCustomFont = repo.prefManager.isUseCustomFont()
                                fontChoice = repo.prefManager.getFontChoice()
                                liquidBackground = repo.prefManager.isLiquidBackgroundEnabled()
                                bgMode = repo.prefManager.getBackgroundMode()
                                bgOverlay = repo.prefManager.getBackgroundOverlay()
                                matchArtwork = repo.prefManager.isMatchArtworkColor()
                                matchWallpaper = repo.prefManager.isMatchWallpaperColor()
                                liquidSpeed = repo.prefManager.getLiquidSpeed()
                                liquidAlpha = repo.prefManager.getLiquidAlpha()
                                wallpaperBlur = repo.prefManager.getWallpaperBlurDp()
                                pvFontScale = repo.prefManager.getPvFontScale()
                                pvTopOffset = repo.prefManager.getPvTopOffsetDp()
                                pvTextColorMode = repo.prefManager.getPvTextColor()
                                pvRuby = repo.prefManager.isPvRubyEnabled()
                                pvInterludeArt = repo.prefManager.isPvInterludeArtEnabled()
                                lyricsMasterEnabled = repo.prefManager.isLyricsEnabled()
                                keepScreenOnPref = repo.prefManager.isKeepScreenOn()
                                dialVisibility = repo.prefManager.getDialVisibility()
                                pageTransitionSpeed = repo.prefManager.getPageTransitionSpeed()
                                dateDisplayMode = repo.prefManager.getDateDisplayMode()
                                clockSeconds = repo.prefManager.isClockShowSeconds()
                                clock12h = repo.prefManager.isClock12h()
                                clockBattery = repo.prefManager.isClockShowBattery()
                                dateWareki = repo.prefManager.isDateWareki()
                                clockOffsetX = repo.prefManager.getClockOffsetXDp()
                                clockOffsetY = repo.prefManager.getClockOffsetYDp()
                                pvOffsetX = repo.prefManager.getPvOffsetXDp()
                            },
                            onAppsUpdated = {
                                refreshApps()
                            },
                            accentColor = accentColor,
                            disc3d = disc3d,
                            tiltX = discTiltX,
                            tiltY = discTiltY
                        )
                    }
                1 -> HomePageSection(
                    accentColor = accentColor,
                    accentGlow = accentGlow,
                    activeLyricsLines = activeLyricsLines,
                    activeLyricsLoading = activeLyricsLoading,
                    activeOffsetMs = activeOffsetMs,
                    activePositionMs = activePositionMs,
                    activeTranslations = activeTranslations,
                    animatedDisc1CenterX = animatedDisc1CenterX,
                    animatedDisc2CenterX = animatedDisc2CenterX,
                    artworkViewerOpenState = artworkViewerOpenState,
                    disc1CenterY = disc1CenterY,
                    disc1RadiusDp = disc1RadiusDp,
                    disc2CenterY = disc2CenterY,
                    disc2RadiusDp = disc2RadiusDp,
                    disc3d = disc3d,
                    discTiltX = discTiltX,
                    discTiltY = discTiltY,
                    homeLyricWeight = homeLyricWeight,
                    isLocalPlayback = isLocalPlayback,
                    isLyricsBrowsing = isLyricsBrowsing,
                    isRackShownState = isRackShownState,
                    lyricsDisplayMode = lyricsDisplayMode,
                    lyricsEnFontFamily = lyricsEnFontFamily,
                    lyricsFontFamily = lyricsFontFamily,
                    lyricsNotFound = lyricsNotFound,
                    music = music,
                    musicPlayerManager = musicPlayerManager,
                    notFoundMsgVisible = notFoundMsgVisible,
                    pvFullscreen = pvFullscreen,
                    repo = repo,
                    screenHeightDp = screenHeightDp,
                    screenWidthDp = screenWidthDp,
                    showLyrics = showLyrics,
                    subColor = subColor,
                    thirdColor = thirdColor,
                    topPaddingDp = topPaddingDp,
                    translationEnabled = translationEnabled,
                    changePageWithTransition = ::changePageWithTransition,
                    bandwidthExtEnabled = bandwidthExtEnabled,
                    onLyricsButtonTap = {
                        val lines = activeLyricsLines
                        if (lines == null) {
                            // 歌詞が取得できていないときは「歌詞なし」ページを開く（再検索ボタン付き）
                            lyricsBrowseStartIndex = 0
                            isLyricsBrowsing = true
                        } else {
                            lyricsBrowseStartIndex = lines.indexOfLast {
                                it.timeMs <= activePositionMs + activeOffsetMs
                            }.coerceAtLeast(0)
                            isLyricsBrowsing = true
                        }
                    },
                    onLyricsButtonLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        // 歌詞の再取得（誤った歌詞を掴んだとき用）: キャッシュを消して取り直す
                        LyricsManager.invalidateCache(context, activeTitle, activeArtist, activeAlbum)
                        if (isLocalPlayback) {
                            lyricsSongUri = null
                            lyricsLines = null
                            lyricsRefreshTick++
                        } else {
                            music.lyricLines = emptyList()
                            music.currentLineText = ""
                            music.refreshLyrics()
                        }
                        showLyrics = true
                    },
                    onAudioQualityClick = { showAudioQualityDialog = true },
                    isFavorite = isCurrentFavorite,
                    onFavoriteClick = { toggleFavorite() },
                    onEnterLayoutEdit = {
                        if (!layoutEditMode && !isLyricsBrowsing) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            layoutEditMode = true
                        }
                    }
                )
                2 -> {
                    // --- 2: アプリ一覧画面 ---
                    DiscWheel(
                        entries = indexEntries,
                        side = DiscSide.LEFT,
                        accentColor = accentColor,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 27f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                        state = indexDiscState,
                        iconSizeDp = appDiscIconSize,
                        gesturesEnabled = false,
                        holdExpand = true,
                        holdActive = isHoldingLeft,
                        fadeLabelsOnScroll = false,
                        accentSelectedLabel = true,
                        verticalRestLabel = true,
                        stepAngle = stepAngle,
                        isLoopable = true,
                        discCenterXDp = animatedDisc1CenterX,
                        discCenterYDp = disc1CenterY,
                        textSizeSp = appDiscTextSize,
                        letterSpacingSp = appDiscLetterSpacing,
                        dotMarkers = true,
                        restLabelText = selectedIndexChar,
                        onFocusChange = { indexSelected = it },
                        centerContent = {
                            WhiteSearchIcon(size = 24.dp)
                        }
                    )

                                        val displayedAppsBase = remember(searchQuery, allApps, isHideMode, librarySortMode, selectedAlbumFilter, selectedArtistFilter, yomiVersion, playCounts, lastPlayedMap) {
                        when {
                            isHideMode -> allApps.filter { it.isHidden }
                            selectedAlbumFilter != null -> {
                                allApps
                                    .filter { it.album == selectedAlbumFilter && !it.isHidden }
                                    .sortedWith(compareBy({ if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }, { it.label }))
                                    .mapIndexed { index, track -> track.copy(label = "${index + 1}. ${track.label}") }
                            }
                            selectedArtistFilter != null -> {
                                // アーティストの全曲をアルバムに関係なく五十音順に並べ、曲名の頭文字でインデックスする
                                allApps
                                    .filter { it.artist == selectedArtistFilter && !it.isHidden }
                                    .map { track ->
                                        // 頭文字は曲名基準に付け替える（通常の頭文字はアーティスト名基準のため）
                                        val (jp, en) = initialsOfLabel(if (track.customYomi.isNotBlank()) track.customYomi else track.label)
                                        if (track.initialJapanese == jp && track.initialEnglish == en) track
                                        else track.copy(initialJapanese = jp, initialEnglish = en)
                                    }
                                    .sortedWith(compareBy(
                                        { val i = INDEX_ITEMS.indexOf(it.initialJapanese); if (i < 0) INDEX_ITEMS.size else i },
                                        { hiraganaSortKey(if (it.customYomi.isNotBlank()) it.customYomi else it.label) },
                                        { it.label.lowercase() }
                                    ))
                            }
                            searchQuery.isNotBlank() -> {
                                allApps.filter {
                                    (it.label.contains(searchQuery, ignoreCase = true) ||
                                            it.artist.contains(searchQuery, ignoreCase = true) ||
                                            it.album.contains(searchQuery, ignoreCase = true) ||
                                            it.customYomi.contains(searchQuery, ignoreCase = true) ||
                                            it.initialJapanese.contains(searchQuery, ignoreCase = true) ||
                                            it.searchAliases.any { alias -> alias.contains(searchQuery, ignoreCase = true) }) && !it.isHidden
                                }
                            }
                            librarySortMode == "album" -> {
                                val yomiMap = repo.prefManager.getYomiMap()
                                allApps.filter { !it.isHidden }
                                    .groupBy { it.album }
                                    .values
                                    .map { albumTracks ->
                                        val first = albumTracks.first()
                                        // アルバム名の読み仮名が登録されていれば、頭文字と並びは読み優先
                                        val albumYomi = yomiMap["album::" + first.album] ?: ""
                                        val (jp, en) = initialsOfLabel(if (albumYomi.isNotBlank()) albumYomi else first.album)
                                        first.copy(
                                            label = first.album,
                                            packageName = "album::" + first.album,
                                            initialJapanese = jp,
                                            initialEnglish = en,
                                            customYomi = albumYomi
                                        )
                                    }
                                    // 頭文字の行順（あ→ん→A→Z）で昇順に並べ、左ホイールのインデックスと一致させる
                                    .sortedWith(compareBy(
                                        { val i = INDEX_ITEMS.indexOf(it.initialJapanese); if (i < 0) INDEX_ITEMS.size else i },
                                        { hiraganaSortKey(if (it.customYomi.isNotBlank()) it.customYomi else it.label) },
                                        { it.label.lowercase() }
                                    ))
                            }
                            librarySortMode == "artist" -> {
                                val yomiMap = repo.prefManager.getYomiMap()
                                allApps.filter { !it.isHidden }
                                    .groupBy { it.artist }
                                    .values
                                    .map { artistTracks ->
                                        val first = artistTracks.first()
                                        // アーティスト名の読み仮名が登録されていれば、頭文字と並びは読み優先
                                        val artistYomi = yomiMap["artist::" + first.artist] ?: ""
                                        val (jp, en) = initialsOfLabel(if (artistYomi.isNotBlank()) artistYomi else first.artist)
                                        first.copy(
                                            label = first.artist,
                                            packageName = "artist::" + first.artist,
                                            initialJapanese = jp,
                                            initialEnglish = en,
                                            customYomi = artistYomi
                                        )
                                    }
                                    // 頭文字の行順（あ→ん→A→Z）で昇順に並べ、左ホイールのインデックスと一致させる
                                    .sortedWith(compareBy(
                                        { val i = INDEX_ITEMS.indexOf(it.initialJapanese); if (i < 0) INDEX_ITEMS.size else i },
                                        { hiraganaSortKey(if (it.customYomi.isNotBlank()) it.customYomi else it.label) },
                                        { it.label.lowercase() }
                                    ))
                            }
                            librarySortMode == "usage" -> {
                                allApps.filter { !it.isHidden }
                                    .sortedWith(compareByDescending<AppInfo> { playCounts[it.packageName] ?: 0 }.thenBy { it.label.lowercase() })
                            }
                            librarySortMode == "recent" -> {
                                allApps.filter { !it.isHidden }
                                    .sortedWith(compareByDescending<AppInfo> { lastPlayedMap[it.packageName] ?: 0L }.thenBy { it.label.lowercase() })
                            }
                            else -> allApps.filter { !it.isHidden }
                        }
                    }

                    val displayedApps = remember(displayedAppsBase, librarySortDescending) {
                        if (librarySortDescending) displayedAppsBase.reversed() else displayedAppsBase
                    }
                    val trackDiscItems = remember(displayedApps, usageIndexActive, recentIndexActive, usageTierOf, recentLabelOf) { buildDiscItems(displayedApps, true, groupOf = indexGroupOf) }
                    LaunchedEffect(selectedIndexChar) {
                        if (!selectedIndexChar.isNullOrEmpty() && trackDiscItems.isNotEmpty()) {
                            val targetIndex = trackDiscItems.indexOfFirst { item ->
                                when (item) {
                                    is DiscItem.IndexEntry -> item.char.equals(selectedIndexChar, ignoreCase = true)
                                    is DiscItem.AppEntry -> (indexGroupOf(item.app) == selectedIndexChar) || (item.app.initialJapanese == selectedIndexChar) || (item.app.initialEnglish.equals(selectedIndexChar, ignoreCase = true))
                                }
                            }
                            if (targetIndex != -1) {
                                val rawTarget = -targetIndex * appDiscStepAngle
                                val loopable = !isHideMode && searchQuery.isBlank() && (librarySortMode == "title" || librarySortMode == "usage" || librarySortMode == "recent")
                                val targetAngle = if (loopable) rawTarget else rawTarget.coerceIn(-((trackDiscItems.size - 1) * appDiscStepAngle).coerceAtLeast(0f), 0f)
                                snapDiscTo(trackDiscState, targetAngle)
                            }
                        }
                    }
                    DiscCarousel(
                        itemCount = trackDiscItems.size,
                        modifier = Modifier.fillMaxSize()
                            .graphicsLayer {
                                if (disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 27f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                        discCenterXDp = animatedDisc2CenterX,
                        discCenterYDp = disc2CenterY,
                        discRadiusDp = disc2RadiusDp,
                        stepAngle = appDiscStepAngle,
                        isRightDisc = true,
                        isLoopable = (!isHideMode && searchQuery.isBlank() && (librarySortMode == "title" || librarySortMode == "usage" || librarySortMode == "recent")),
                        fadeLabelsOnScroll = false,
                        state = trackDiscState,
                        onHoldingChanged = { isHoldingRight = it }
                    ) { index, rad, labelAlpha, isSelected ->
                        val di = trackDiscItems.getOrNull(index)
                        if (di != null) {
                            DiscAppItem(
                                item = di,
                                discCenterXDp = animatedDisc2CenterX,
                                discCenterYDp = disc2CenterY,
                                discRadiusDp = disc2RadiusDp,
                                rad = rad,
                                labelAlpha = labelAlpha,
                                textSizeSp = appDiscTextSize,
                                iconSizeDp = appDiscIconSize,
                                letterSpacingSp = appDiscLetterSpacing,
                                accentColor = accentColor,
                                selectedPackages = null,
                                iconTilt3d = disc3d,
                                isFocused = isSelected,
                                onAppClick = { app ->
                                    if (isSelected) {
                                        if (app.packageName.startsWith("album::")) {
                                            selectedAlbumFilter = app.packageName.removePrefix("album::")
                                        } else if (app.packageName.startsWith("artist::")) {
                                            selectedArtistFilter = app.packageName.removePrefix("artist::")
                                        } else if (searchQuery.isNotBlank() && !isHideMode) {
                                            onAppClick(app.packageName, allApps.filter { !it.isHidden })
                                        } else {
                                            onAppClick(app.packageName, displayedApps)
                                        }
                                    } else {
                                        trackDiscState.animateToIndex(index)
                                    }
                                },
                                onLongClick = { app ->
                                    if (app.packageName.startsWith("album::") || app.packageName.startsWith("artist::")) {
                                        nameYomiTarget = app
                                    } else {
                                        selectedAppForOption = app
                                    }
                                }
                            )
                        }
                    }
                }
                3 -> {
                    // --- 3: フォルダ画面 ---
                    if (isEditingFolder) {
                    DiscWheel(
                        entries = indexEntries,
                        side = DiscSide.LEFT,
                        accentColor = accentColor,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 27f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                        state = indexDiscState,
                        iconSizeDp = appDiscIconSize,
                        gesturesEnabled = false,
                        holdExpand = true,
                        holdActive = isHoldingLeft,
                        fadeLabelsOnScroll = false,
                        accentSelectedLabel = true,
                        verticalRestLabel = true,
                        stepAngle = stepAngle,
                        isLoopable = true,
                        discCenterXDp = animatedDisc1CenterX,
                        discCenterYDp = disc1CenterY,
                        textSizeSp = appDiscTextSize,
                        letterSpacingSp = appDiscLetterSpacing,
                        dotMarkers = true,
                        restLabelText = selectedIndexChar,
                        onFocusChange = { indexSelected = it }
                    )
                    } else {
                        // 左側: フォルダ選択ダイヤル
                        DiscWheel(
                            entries = folderEntries,
                            iconSizeDp = appDiscIconSize,
                            side = DiscSide.LEFT,
                            accentColor = accentColor,
                            modifier = Modifier.fillMaxSize()
                            .graphicsLayer {
                                if (disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 27f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                            state = folderDiscState,
                            gesturesEnabled = false,
                            holdExpand = true,
                            holdActive = isHoldingFolderWheel,
                            focusedLabelOnly = true,
                            fadeLabelsOnScroll = false,
                            accentSelectedLabel = true,
                            verticalRestLabel = true,
                            textSizeSp = appDiscTextSize,
                            letterSpacingSp = appDiscLetterSpacing,
                            stepAngle = appDiscStepAngle,
                            discCenterXDp = animatedDisc1CenterX,
                            discCenterYDp = disc1CenterY,
                            onFocusChange = { folderSelectedIndex = it },
                            onEntryClick = { idx ->
                                when (folderNavEntries.getOrNull(idx)?.id) {
                                    "__back" -> folderNavPath = folderNavPath.dropLast(1)
                                    "cat::ranking" -> folderNavPath = listOf("ranking")
                                    "cat::recommend" -> folderNavPath = listOf("recommend")
                                    "cat::myplaylists" -> folderNavPath = listOf("myplaylists")
                                }
                            }
                        )
                    }

                    // 右側: 通常時はフォルダ内アプリ、編集時は全アプリ（チェック付き）
                    val folderPackages = remember(selectedFolderId, foldersMap) {
                        if (selectedFolderId != null && selectedFolderId != "NEW_FOLDER") {
                            foldersMap[selectedFolderId]?.second ?: emptyList()
                        } else {
                            emptyList()
                        }
                    }

                    // 右円の中身（M169b/M170）: 選択中のナビ項目に応じて切り替える
                    val rankingTracks = remember(selectedNavId, trackPlayStats, allApps) {
                        if (selectedNavId == "rank::title") rankingTopTracks(allApps, trackPlayStats) else emptyList()
                    }
                    val rankingRanks = remember(rankingTracks) {
                        rankingTracks.mapIndexed { i, t -> t.packageName to (i + 1) }.toMap()
                    }
                    val rankingArtists = remember(selectedNavId, trackPlayStats, allApps) {
                        if (selectedNavId == "rank::artist") rankingTopArtists(allApps, trackPlayStats) else emptyList()
                    }
                    val discApps = when {
                        isEditingFolder -> allApps
                        selectedNavId == "rank::title" -> rankingTracks
                        selectedNavId == "rank::artist" -> {
                            val ra = rankingArtist
                            if (ra != null) {
                                allApps.filter { it.artist == ra }
                                    .sortedByDescending { trackPlayStats[it.packageName]?.first ?: 0 }
                            } else {
                                rankingArtists.map { (artistName, _) ->
                                    val rep = allApps.firstOrNull { it.artist == artistName }
                                    AppInfo(label = artistName, packageName = "artist::$artistName", artist = artistName, albumArt = rep?.albumArt, iconBitmap = rep?.iconBitmap, icon = rep?.icon)
                                }
                            }
                        }
                        selectedNavId?.startsWith("smart::") == true -> smartFolderTracks(selectedNavId.orEmpty(), allApps, trackPlayStats, lyricsPresence, favoritePaths)
                        selectedNavId?.startsWith("cat::") == true -> folderCategoryChildren(selectedNavId.orEmpty(), allApps, foldersMap)
                        else -> folderPackages.mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
                    }

                    val folderDiscItems = remember(discApps, isEditingFolder, rankingRanks, selectedNavId) {
                        buildDiscItems(
                            discApps, isEditingFolder,
                            ranks = if (selectedNavId == "rank::title") rankingRanks else emptyMap(),
                            groupOf = { it.initialJapanese.ifBlank { "＃" } }
                        )
                    }
                    LaunchedEffect(selectedIndexChar, isEditingFolder) {
                        val char = if (isEditingFolder) selectedIndexChar else null
                        if (!char.isNullOrEmpty() && folderDiscItems.isNotEmpty()) {
                            val targetIndex = folderDiscItems.indexOfFirst { item ->
                                when (item) {
                                    is DiscItem.IndexEntry -> item.char.equals(char, ignoreCase = true)
                                    is DiscItem.AppEntry -> (item.app.initialJapanese == char) || (item.app.initialEnglish.equals(char, ignoreCase = true))
                                }
                            }
                            if (targetIndex != -1) {
                                val targetAngle = (-targetIndex * appDiscStepAngle).coerceIn(-((folderDiscItems.size - 1) * appDiscStepAngle).coerceAtLeast(0f), 0f)
                                snapDiscTo(folderAppDiscState, targetAngle)
                            }
                        }
                    }

                    DiscCarousel(
                        itemCount = folderDiscItems.size,
                        modifier = Modifier.fillMaxSize()
                            .graphicsLayer {
                                if (disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 27f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                        discCenterXDp = animatedDisc2CenterX,
                        discCenterYDp = disc2CenterY,
                        discRadiusDp = disc2RadiusDp,
                        stepAngle = appDiscStepAngle,
                        isRightDisc = true,
                        isLoopable = false,
                        fadeLabelsOnScroll = false,
                        state = folderAppDiscState,
                        onHoldingChanged = { isHoldingRight = it }
                    ) { index, rad, labelAlpha, isSelected ->
                        val di = folderDiscItems.getOrNull(index)
                        if (di != null) {
                            DiscAppItem(
                                item = di,
                                discCenterXDp = animatedDisc2CenterX,
                                discCenterYDp = disc2CenterY,
                                discRadiusDp = disc2RadiusDp,
                                rad = rad,
                                labelAlpha = labelAlpha,
                                textSizeSp = appDiscTextSize,
                                iconSizeDp = appDiscIconSize,
                                letterSpacingSp = appDiscLetterSpacing,
                                accentColor = accentColor,
                                selectedPackages = if (isEditingFolder) editingSelectedPackages else null,
                                iconTilt3d = disc3d,
                                isFocused = isSelected,
                                onAppClick = { app ->
                                    if (isSelected) {
                                        if (isEditingFolder) {
                                            val updated = editingSelectedPackages.toMutableSet()
                                            if (updated.contains(app.packageName)) {
                                                updated.remove(app.packageName)
                                            } else {
                                                updated.add(app.packageName)
                                            }
                                            editingSelectedPackages = updated
                                        } else when {
                                            // 右円の疑似エントリは階層移動に使う（M169b）
                                            app.packageName == "rank::title" || app.packageName == "rank::artist" -> {
                                                folderNavPath = listOf("ranking")
                                                folderPendingFocusId = app.packageName
                                            }
                                            app.packageName.startsWith("smart::") -> {
                                                folderNavPath = listOf("recommend")
                                                folderPendingFocusId = app.packageName
                                            }
                                            app.packageName.startsWith("folder::") -> {
                                                folderNavPath = listOf("myplaylists")
                                                folderPendingFocusId = app.packageName
                                            }
                                            app.packageName.startsWith("artist::") -> {
                                                if (selectedNavId == "rank::artist") {
                                                    val name = app.packageName.removePrefix("artist::")
                                                    rankingArtist = if (rankingArtist == name) null else name
                                                }
                                            }
                                            app.packageName.startsWith("album::") -> { }
                                            else -> onAppClick(app.packageName, discApps)
                                        }
                                    } else {
                                        folderAppDiscState.animateToIndex(index)
                                    }
                                },
                                onLongClick = { app ->
                                    if (!isEditingFolder) {
                                        selectedAppForOption = app
                                    }
                                }
                            )
                        }
                    }
                }
            }
                }
        }


        // バックグラウンド処理中サイン（M173）: 全ページ共通で画面上部中央に小さく出す
        if (backgroundBusyCount > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = insets.calculateTopPadding() + 6.dp)
                    .zIndex(300f),
                contentAlignment = Alignment.TopCenter
            ) {
                CircularProgressIndicator(color = accentColor, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        }

        // お気に入りのバーストアニメーション（M171、タッチは透過）
        FavoriteBurstOverlay(trigger = favBurstTrigger, favorited = favBurstFavorited)

        // 音楽アプリのホームに時計は置かない（2026-12-01 削除決定。時計はランチャー側の役割）

        // --- レイアウト編集モードのUI（ランチャーの LayoutParts を移植） ---
        BackHandler(enabled = layoutEditMode) { layoutEditMode = false }
        LayoutEditHandles(
            repo = repo, accentColor = accentColor, layoutEditMode = layoutEditMode, currentPage = currentLauncherPage,
            topPaddingDp = topPaddingDp, headerTopDp = headerTopDp, screenWidthDp = screenWidthDp,
            pvOffset = rememberUpdatedState(pvOffsetX), onPvOffsetChange = { pvOffsetX = it },
            pvTop = rememberUpdatedState(pvTopOffset), onPvTopChange = { pvTopOffset = it },
            pvWidth = rememberUpdatedState(pvWidthDp), onPvWidthChange = { pvWidthDp = it },
            pvHeight = rememberUpdatedState(pvHeightDp), onPvHeightChange = { pvHeightDp = it },
            pvEffWidth = pvEffWidth, pvEffHeight = pvEffHeight,
            disc1CenterX = animatedDisc1CenterX, disc1CenterY = disc1CenterY, disc2CenterX = disc2CenterX, disc2CenterY = disc2CenterY,
            discOffsetY = rememberUpdatedState(discOffsetY), onDiscOffsetYChange = { discOffsetY = it },
            animatedDisc1CenterX = animatedDisc1CenterX, disc1RadiusDp = disc1RadiusDp, lyricsDiscDrop = pvDiscShiftY,
            tonearmScale = rememberUpdatedState(tonearmScale), onTonearmScaleChange = { tonearmScale = it },
            headerOffsetY = rememberUpdatedState(headerOffsetY), onHeaderOffsetYChange = { headerOffsetY = it }
        )

        // 他社製ウィジェット（ホームのみ）
        if (currentLauncherPage == 1 && !isLyricsBrowsing) {
            HomeWidgetsLayer(
                placements = rememberUpdatedState(widgetPlacements), onPlacementsChange = { widgetPlacements = it },
                appWidgetManager = appWidgetManager, appWidgetHost = appWidgetHost,
                layoutEditMode = layoutEditMode, accentColor = accentColor, repo = repo,
                pvActive = lyricsPvMode && showLyrics && lyricsMasterEnabled && activeLyricsLines != null,
                pvLeft = 28f + pvOffsetX, pvTop = topPaddingDp.value + 150f + pvTopOffset,
                pvEffWidth = pvEffWidth, pvEffHeight = pvEffHeight
            )
        }

        // レイアウト編集モード: 完了ボタンとヒント（全ページ共通）
        LayoutEditFinishBar(
            accentColor = accentColor, topPaddingDp = topPaddingDp, currentPage = currentLauncherPage,
            layoutEditMode = layoutEditMode, onFinish = { layoutEditMode = false }, onAddWidget = { showWidgetPicker = true }
        )

        // ウィジェット選択ダイアログ（自前。システム標準のピッカーはこの端末だと開くときに落ちるため使わない）
        if (showWidgetPicker) {
            val providers = remember(showWidgetPicker) {
                try {
                    appWidgetManager.installedProviders.sortedBy { it.loadLabel(context.packageManager).lowercase() }
                } catch (_: Exception) { emptyList() }
            }
            Dialog(onDismissRequest = { showWidgetPicker = false }) {
                DialogBlurBehind()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 540.dp)
                        .padding(18.dp)
                ) {
                    Text(text = "ウィジェットを追加", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(providers) { info ->
                            val label = remember(info.provider) { try { info.loadLabel(context.packageManager) } catch (_: Exception) { info.provider.packageName } }
                            val preview = remember(info.provider) {
                                try {
                                    val d = info.loadPreviewImage(context, context.resources.displayMetrics.densityDpi)
                                        ?: info.loadIcon(context, context.resources.displayMetrics.densityDpi)
                                    if (d != null) {
                                        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                                        val cv = android.graphics.Canvas(bmp)
                                        d.setBounds(0, 0, 96, 96)
                                        d.draw(cv)
                                        bmp
                                    } else null
                                } catch (_: Exception) { null }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .pressScale(0.97f)
                                    .clickable {
                                        showWidgetPicker = false
                                        val wid = appWidgetHost.allocateAppWidgetId()
                                        val bound = try { appWidgetManager.bindAppWidgetIdIfAllowed(wid, info.provider) } catch (_: Exception) { false }
                                        if (bound) {
                                            proceedAfterWidgetBind(wid)
                                        } else {
                                            pendingWidgetId = wid
                                            widgetBindLauncher.launch(
                                                android.content.Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND)
                                                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, wid)
                                                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                                            )
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                if (preview != null) {
                                    Image(bitmap = preview.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)))
                                } else {
                                    Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.12f)))
                                }
                                Column(modifier = Modifier.padding(start = 12.dp)) {
                                    Text(text = label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    Text(text = "${info.minWidth} × ${info.minHeight} dp", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f)).pressScale(0.97f).clickable { showWidgetPicker = false }.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "キャンセル", color = Color.White, fontSize = 14.sp)
                    }
                }
            }
        }


                // --- 画面下部 ページ切り替え (ボタン式 / ダイヤル式を設定で切替、ラック表示中は隠す) ---
        // 下ダイヤル「自動」: 4秒触らないと引っ込み、下部エリアへのタッチで呼び出す（ランチャーから移行）
        var dialRetracted by remember { mutableStateOf(false) }
        LaunchedEffect(currentLauncherPage) { dialLastTouchMs = System.currentTimeMillis() }
        LaunchedEffect(isRackShown) { dialLastTouchMs = System.currentTimeMillis() }
        LaunchedEffect(dialVisibility) {
            while (true) {
                if (dialVisibility == "auto" && !dialRetracted && System.currentTimeMillis() - dialLastTouchMs > 4000) {
                    dialRetracted = true
                }
                delay(500)
            }
        }
        val dialOut = dialVisibility == "always" || !dialRetracted
        val dialAnim by animateFloatAsState(
            targetValue = if (dialOut) 1f else 0f,
            animationSpec = tween(durationMillis = 250),
            label = "dialAnim"
        )
        if (!isRackShown && !isLyricsBrowsing && !pvFullscreen && dialVisibility != "hidden" && (dialVisibility == "auto" || dialOut || dialAnim > 0.01f)) {
        if (repo.prefManager.getPageSwitchStyle() == "dial") {
            // ダイヤルは6ストップ: 0=設定, 1=ホーム(再生中), 2=曲名, 3=アーティスト, 4=アルバム, 5=プレイリスト(フォルダ)
            PeekPageDial(
                currentStop = currentLauncherPage,
                onStopSelected = { stop -> changePageWithTransition(stop) },
                accentColor = accentColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPaddingDp + 4.dp)
                    .zIndex(250f)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.any { it.pressed && !it.previousPressed }) {
                                    dialRetracted = false
                                    dialLastTouchMs = System.currentTimeMillis()
                                }
                            }
                        }
                    }
                    .graphicsLayer {
                        alpha = dialAnim
                        if (disc3d) {
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = 27f + discTiltX.value
                            rotationY = discTiltY.value
                            cameraDistance = 6.5f * density
                        }
                    },
                onPressedChanged = { isDialPressed = it },
                accentGlow = accentGlow
            )
        } else {
            BottomPageDial(
                currentPage = currentLauncherPage,
                onPageSelected = { targetPage ->
                    changePageWithTransition(targetPage)
                },
                accentColor = accentColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPaddingDp + 4.dp)
                    .zIndex(250f)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.any { it.pressed && !it.previousPressed }) {
                                    dialRetracted = false
                                    dialLastTouchMs = System.currentTimeMillis()
                                }
                            }
                        }
                    }
                    .graphicsLayer {
                        alpha = dialAnim
                        if (disc3d) {
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                            rotationX = 27f + discTiltX.value
                            rotationY = discTiltY.value
                            cameraDistance = 6.5f * density
                        }
                    }
            )
        }
        }

        // --- ホーム画面のみ: リピート／シャッフルボタンを下ダイヤルの円周（右下）の外側に沿って配置 ---
        // ダイヤルの円: 中心は帯の下端から99dp下、半径165dp。
        // ボタンは輪郭の上に乗せず、少し離して外側（輪郭+ボタン半径+余白）に中心を置く
        if (currentLauncherPage == 1 && !isRackShown && !isDialPressed && !isLyricsBrowsing) {
            val dialRadiusForButtons = 192f
            val dialCenterBelowBand = 99f
            // 主役が外部セッションのときは、表示と操作の向き先を外部へ切り替える
            val shownRepeatMode = if (isLocalPlayback) musicPlayerManager.repeatMode else music.externalRepeatMode
            val shownShuffle = if (isLocalPlayback) musicPlayerManager.shuffleEnabled else music.externalShuffleEnabled
            // リピート（円周の -141° の位置。旧歌詞ボタンがあった左下）
            run {
                val rad = -141f * (PI.toFloat() / 180f)
                val dx = dialRadiusForButtons * cos(rad)
                val dy = dialCenterBelowBand + dialRadiusForButtons * sin(rad) + 20f
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomPaddingDp + 4.dp)
                        .offset(x = dx.dp, y = dy.dp)
                        .size(40.dp)
                        .zIndex(260f)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (isLocalPlayback) musicPlayerManager.cycleRepeatMode() else music.cycleExternalRepeatMode()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (accentGlow && shownRepeatMode != 0) {
                        LucideIcon(
                            icon = if (shownRepeatMode == 2) LucideRepeatOne else LucideRepeat,
                            size = 20.dp,
                            color = accentColor,
                            modifier = Modifier.blur(6.dp)
                        )
                    }
                    LucideIcon(
                        icon = if (shownRepeatMode == 2) LucideRepeatOne else LucideRepeat,
                        size = 20.dp,
                        color = if (shownRepeatMode != 0) accentColor else Color.White.copy(alpha = 0.55f)
                    )
                }
            }
            // シャッフル（円周の -39° の位置）
            run {
                val rad = -39f * (PI.toFloat() / 180f)
                val dx = dialRadiusForButtons * cos(rad)
                val dy = dialCenterBelowBand + dialRadiusForButtons * sin(rad) + 20f
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomPaddingDp + 4.dp)
                        .offset(x = dx.dp, y = dy.dp)
                        .size(40.dp)
                        .zIndex(260f)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (isLocalPlayback) musicPlayerManager.toggleShuffle() else music.toggleExternalShuffle()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (accentGlow && shownShuffle) {
                        LucideIcon(
                            icon = LucideShuffle,
                            size = 20.dp,
                            color = accentColor,
                            modifier = Modifier.blur(6.dp)
                        )
                    }
                    LucideIcon(
                        icon = LucideShuffle,
                        size = 20.dp,
                        color = if (shownShuffle) accentColor else Color.White.copy(alpha = 0.55f)
                    )
                }
            }
        }

        // 歌詞フルスクリーン（横画面）: PVモードならPVだけ、1行/複数行モードなら曲名・アーティストと一緒に歌詞を表示
        if (pvFullscreen && currentLauncherPage == 1) {
            LyricsFullscreenOverlay(
                lines = activeLyricsLines,
                positionMs = activePositionMs,
                lyricOffsetMs = activeOffsetMs,
                displayMode = lyricsDisplayMode,
                bold = lyricsBold && boldScope != "home",
                fontFamily = lyricsFontFamily,
                enFontFamily = lyricsEnFontFamily,
                partsEntry = pvPartsEntry,
                pvTilt3d = disc3d,
                lyricWeight = pagesLyricWeight,
                accentColor = accentColor,
                subColor = effectiveSub,
                thirdColor = effectiveThird,
                karaokeUnderlay = karaokeUnderlay,
                underlayHaloDp = karaokeHalo,
                artwork = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art,
                artworkBackground = artworkBackground,
                liquidEnabled = liquidBackground,
                title = activeTitle,
                artist = activeArtist,
                album = activeAlbum,
                onClose = { pvFullscreen = false },
                onSeek = { ms -> if (isLocalPlayback) musicPlayerManager.seekTo(ms) else music.seekTo(ms) },
                pvFontScale = pvFontScale,
                pvBaseColor = when (pvTextColorMode) {
                    "accent" -> effectiveAccent
                    "black" -> Color.Black
                    else -> Color.White
                },
                pvRuby = pvRuby,
                pvInterludeArt = pvInterludeArt
            )
        }

        // --- タッチ操作パネル (左半分: アプリ一覧(2) & フォルダ(3)) ---
        if (!isTransitioning && (currentLauncherPage == 2 || currentLauncherPage == 3)) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topPaddingDp + 60.dp, bottom = bottomPaddingDp + 60.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                        .pointerInput(currentLauncherPage, isEditingFolder) {
                            awaitPointerEventScope {
                                try {
                                    while (true) {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val isIndexWheel = (currentLauncherPage == 2 || (currentLauncherPage == 3 && isEditingFolder))
                                        if (isIndexWheel) {
                                            isHoldingLeft = true
                                        } else {
                                            isHoldingFolderWheel = true
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                                        var lastY = down.position.y
                                        var maxDist = 0f
                                        val downTimeMs = System.currentTimeMillis()
                                        var accumulatedDy = 0f
                                        var currentStepCount = if (isIndexWheel) {
                                            (-indexDiscState.rawRotation / stepAngle).roundToInt()
                                        } else {
                                            (-folderDiscState.rawRotation / folderStepAngle).roundToInt().coerceIn(0, folderNavEntries.size - 1)
                                        }
                                        val stepThreshold = 40f // スワイプの感度調整

                                        drag(down.id) { change ->
                                            change.consume()
                                            maxDist = maxOf(maxDist, (change.position - down.position).getDistance())
                                            if (isIndexWheel) indexDiscState.isScrolling = true

                                            val rawDeltaY = change.position.y - lastY
                                            val deltaY = rawDeltaY * (if (repo.prefManager.isReverseScroll()) -1f else 1f)
                                            lastY = change.position.y
                                            accumulatedDy += deltaY

                                            while (accumulatedDy >= stepThreshold) {
                                                accumulatedDy -= stepThreshold
                                                currentStepCount++
                                                if (isIndexWheel) {
                                                    val targetRotation = -currentStepCount * stepAngle
                                                    indexDiscState.rawRotation = targetRotation
                                                    coroutineScope.launch {
                                                        indexDiscState.rotationAnim.animateTo(
                                                            targetValue = targetRotation,
                                                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                                        )
                                                    }
                                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                } else {
                                                    if (folderNavEntries.isNotEmpty()) {
                                                        val minFolderRotation = -((folderNavEntries.size - 1) * folderStepAngle).coerceAtLeast(0f)
                                                        val maxFolderRotation = 0f
                                                        val clampedStep = currentStepCount.coerceIn(0, folderNavEntries.size - 1)
                                                        currentStepCount = clampedStep
                                                        val targetRotation = (-clampedStep * folderStepAngle).coerceIn(minFolderRotation, maxFolderRotation)
                                                        folderDiscState.rawRotation = targetRotation
                                                        coroutineScope.launch {
                                                            folderDiscState.rotationAnim.animateTo(
                                                                targetValue = targetRotation,
                                                                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                                            )
                                                        }
                                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                    }
                                                }
                                            }

                                            while (accumulatedDy <= -stepThreshold) {
                                                accumulatedDy += stepThreshold
                                                currentStepCount--
                                                if (isIndexWheel) {
                                                    val targetRotation = -currentStepCount * stepAngle
                                                    indexDiscState.rawRotation = targetRotation
                                                    coroutineScope.launch {
                                                        indexDiscState.rotationAnim.animateTo(
                                                            targetValue = targetRotation,
                                                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                                        )
                                                    }
                                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                } else {
                                                    if (folderNavEntries.isNotEmpty()) {
                                                        val minFolderRotation = -((folderNavEntries.size - 1) * folderStepAngle).coerceAtLeast(0f)
                                                        val maxFolderRotation = 0f
                                                        val clampedStep = currentStepCount.coerceIn(0, folderNavEntries.size - 1)
                                                        currentStepCount = clampedStep
                                                        val targetRotation = (-clampedStep * folderStepAngle).coerceIn(minFolderRotation, maxFolderRotation)
                                                        folderDiscState.rawRotation = targetRotation
                                                        coroutineScope.launch {
                                                            folderDiscState.rotationAnim.animateTo(
                                                                targetValue = targetRotation,
                                                                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                                            )
                                                        }
                                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                    }
                                                }
                                            }
                                        }

                                        // 指を離した瞬間: 索引ダイヤルのタップを数え、5回タップで非表示リストを開く
                                        if (currentLauncherPage == 2 && !isEditingFolder) {
                                            val heldMs = System.currentTimeMillis() - downTimeMs
                                            if (maxDist < 14f && heldMs < 300L) {
                                                val nowTap = System.currentTimeMillis()
                                                indexTapCount = if (nowTap - lastIndexTapMs < 3000L) indexTapCount + 1 else 1
                                                lastIndexTapMs = nowTap
                                                if (indexTapCount >= 5) {
                                                    indexTapCount = 0
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    if (repo.prefManager.isUsePasscodeForHidden()) {
                                                        showPasscodeDialog = true
                                                    } else {
                                                        isHideMode = true
                                                    }
                                                }
                                            }
                                        }

                                        if (currentLauncherPage == 3 && folderNavEntries.isNotEmpty()) {
                                            if (selectedFolderId == "NEW_FOLDER") {
                                                newFolderNameInput = ""
                                            }
                                        }

                                        isHoldingLeft = false
                                        isHoldingFolderWheel = false
                                        indexDiscState.isScrolling = false
                                        folderDiscState.isScrolling = false
                                    }
                                } finally {
                                    isHoldingLeft = false
                                    isHoldingFolderWheel = false
                                    indexDiscState.isScrolling = false
                                    folderDiscState.isScrolling = false
                                }
                            }
                        }
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                )
            }
        }

        // --- 画面上部 検索ボックス / 非表示リストを閉じるボタン ---
        if (currentLauncherPage == 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier.padding(top = headerTopDp + 10.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                if (isHideMode) {
                    Row(
                        modifier = Modifier
                            .width(320.dp)
                            .height(48.dp)
                            .pressScale()
                            .clickable { isHideMode = false }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "非表示リストを閉じる ✕",
                            color = Color(0xFFFF5252),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .width(320.dp)
                            .height(48.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        LucideIcon(
                            LucideSearch, 18.dp, Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.clickable { searchPanelOpen = !searchPanelOpen }.padding(4.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Color.White,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(accentColor),
                            modifier = Modifier.weight(1f).onFocusChanged { if (it.isFocused) searchPanelOpen = true }
                        ) { innerTextField ->
                            Box(contentAlignment = Alignment.Center) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "曲を検索…",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                innerTextField()
                            }
                        }

                        if (searchQuery.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "✕",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 15.sp,
                                modifier = Modifier
                                    .pressScale()
                                    .clickable { searchQuery = "" }
                                    .padding(4.dp)
                            )
                        }
                    }
                }
                }
            }
        }

        // --- 検索の行き先パネル（ローカル / 外部サービス） ---
        if (currentLauncherPage == 2 && searchPanelOpen && searchQuery.isNotEmpty() && !isHideMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = headerTopDp + 64.dp)
                    .zIndex(240f),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .background(Color(0xE6101728), RoundedCornerShape(16.dp))
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "検索の行き先",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        LucideIcon(
                            LucideSettings, 16.dp, Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.pressScale().clickable {
                                searchPanelOpen = false
                                searchDestJumpKey++
                                changePageWithTransition(0)
                            }.padding(4.dp)
                        )
                    }
                    val allDestinations = listOf(
                        "spotify" to "Spotifyで検索",
                        "ytmusic" to "YouTube Musicで検索",
                        "youtube" to "YouTubeで検索",
                        "apple" to "Apple Musicで検索",
                        "soundcloud" to "SoundCloudで検索",
                        "niconico" to "ニコニコ動画で検索",
                        "amazon" to "Amazon Musicで検索",
                        "linemusic" to "LINE MUSICで検索",
                        "awa" to "AWAで検索"
                    )
                    val destinations = listOf("local" to "このデバイス内で検索") +
                        allDestinations.filter { searchDestSel.isEmpty() || it.first in searchDestSel }
                    destinations.forEach { (kind, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (kind != "local") openExternalSearch(kind)
                                    searchPanelOpen = false
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SearchDestinationIcon(kind)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // --- 一覧ページ: 並び替えバー（ランチャーと同じ形式: 左=基準の巡回、右=昇順/降順） ---
        if (currentLauncherPage == 2 && !isHideMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    modifier = Modifier
                        .padding(top = headerTopDp + 66.dp)
                        .width(320.dp)
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 左半分: 並び順の巡回（曲名→アーティスト→アルバム→再生数→最近再生）
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pressScale(0.96f)
                            .clickable {
                                val modes = listOf("title", "artist", "album", "usage", "recent")
                                val next = modes[(modes.indexOf(librarySortMode) + 1) % modes.size]
                                if (next != librarySortMode) {
                                    librarySortMode = next
                                    selectedAlbumFilter = null
                                    selectedArtistFilter = null
                                    repo.prefManager.setLibrarySortMode(next)
                                    AppRepository.invalidateCache()
                                    refreshApps()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            when (librarySortMode) {
                                "artist" -> LucideIcon(LucideMic, 16.dp, Color.White.copy(alpha = 0.85f))
                                "album" -> Box(modifier = Modifier.size(19.dp)) { DiscGlyph("disc", Color.White.copy(alpha = 0.85f)) }
                                "usage" -> LucideIcon(LucidePlay, 16.dp, Color.White.copy(alpha = 0.85f))
                                "recent" -> LucideIcon(LucideTimer, 16.dp, Color.White.copy(alpha = 0.85f))
                                else -> LucideIcon(LucideListMusic, 16.dp, Color.White.copy(alpha = 0.85f))
                            }
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = when (librarySortMode) {
                                    "artist" -> "アーティスト"
                                    "album" -> "アルバム"
                                    "usage" -> "再生数順"
                                    "recent" -> "最近再生順"
                                    else -> "曲名"
                                },
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    // 中央区切り線
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(Color.White.copy(alpha = 0.2f))
                    )
                    // 右半分: 昇順/降順の切替
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pressScale(0.96f)
                            .clickable {
                                librarySortDescending = !librarySortDescending
                                repo.prefManager.setLibrarySortDescending(librarySortDescending)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LucideIcon(if (librarySortDescending) LucideArrowDown else LucideArrowUp, 16.dp, accentColor)
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = if (librarySortDescending) "降順" else "昇順",
                                color = accentColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // --- 一覧ページ: アルバム絞り込み中チップ ---
        if (currentLauncherPage == 2 && selectedAlbumFilter != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = headerTopDp + 124.dp)
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    modifier = Modifier
                        .background(accentColor, RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "アルバム: $selectedAlbumFilter",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LucideIcon(
                        icon = LucideX,
                        size = 14.dp,
                        color = Color.White,
                        modifier = Modifier.clickable { selectedAlbumFilter = null }
                    )
                }
            }
        }

                // --- 一覧ページ: アーティスト絞り込み中チップ ---
        if (currentLauncherPage == 2 && selectedArtistFilter != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = headerTopDp + 124.dp)
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    modifier = Modifier
                        .background(accentColor, RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "アーティスト: $selectedArtistFilter",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LucideIcon(
                        icon = LucideX,
                        size = 14.dp,
                        color = Color.White,
                        modifier = Modifier.clickable { selectedArtistFilter = null }
                    )
                }
            }
        }

        // --- 画面上部 フォルダ名＆編集バー / 新規作成バー (フォルダ画面(3)用、半透明ダークグラス) ---
        if (currentLauncherPage == 3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier.padding(top = headerTopDp + 10.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                if (selectedFolderId == "NEW_FOLDER") {
                    Row(
                        modifier = Modifier
                            .width(320.dp)
                            .height(48.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        BasicTextField(
                            value = newFolderNameInput,
                            onValueChange = { newFolderNameInput = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Color.White,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(accentColor),
                            modifier = Modifier.weight(1f)
                        ) { innerTextField ->
                            Box(contentAlignment = Alignment.Center) {
                                if (newFolderNameInput.isEmpty()) {
                                    Text(
                                        text = "新規フォルダ名を入力...",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                innerTextField()
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val defaultNewFolderName = "新規フォルダ"
                        TextButton(
                            onClick = {
                                val name = newFolderNameInput.ifBlank { defaultNewFolderName }
                                val newId = System.currentTimeMillis().toString()
                                repo.prefManager.saveFolder(newId, name, emptyList())
                                refreshApps()
                                newFolderNameInput = ""
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("作成", color = accentColor, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (selectedFolderId != null) {
                    Row(
                        modifier = Modifier
                            .width(320.dp)
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isEditingFolder) {
                            // 編集モード中: 左半分 = 適用、右半分 = キャンセル
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pressScale(0.96f)
                                    .clickable {
                                        val name = editingFolderNameInput.ifBlank { selectedFolderName }
                                        // 並び順（M172）を壊さないよう、残す曲は保存順を維持し、追加分は末尾に足す
                                        val curOrder = foldersMap[selectedFolderId]?.second ?: emptyList()
                                        val keptOrder = curOrder.filter { editingSelectedPackages.contains(it) }
                                        val addedOrder = editingSelectedPackages.filter { !curOrder.contains(it) }
                                        repo.prefManager.saveFolder(selectedFolderId, name, keptOrder + addedOrder)
                                        refreshApps()
                                        isEditingFolder = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    WhiteCheckIcon(size = 18.dp, color = Color(0xFF4CAF50))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "適用",
                                        color = Color(0xFF4CAF50),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // 中央区切り線
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(Color.White.copy(alpha = 0.2f))
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pressScale(0.96f)
                                    .clickable {
                                        isEditingFolder = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    WhiteCloseIcon(size = 18.dp, color = Color.Gray)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "キャンセル",
                                        color = Color.LightGray,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            // 通常時: 左半分 = 編集、右半分 = 削除
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pressScale(0.96f)
                                    .clickable {
                                        editingFolderNameInput = selectedFolderName
                                        editingSelectedPackages = (foldersMap[selectedFolderId]?.second ?: emptyList()).toSet()
                                        isEditingFolder = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    WhiteEditIcon(size = 18.dp, color = accentColor)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "編集",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // 中央区切り線
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(Color.White.copy(alpha = 0.2f))
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pressScale(0.96f)
                                    .clickable {
                                        showPlaylistReorderDialog = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    WhiteHamburgerIcon(size = 18.dp, color = accentColor)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "並び替え",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // 中央区切り線
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(Color.White.copy(alpha = 0.2f))
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pressScale(0.96f)
                                    .clickable {
                                        showDeleteFolderDialog = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    WhiteDeleteIcon(size = 18.dp, color = Color(0xFFFF5252))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "削除",
                                        color = Color(0xFFFF5252),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }

        // --- 画面上部 フォルダ名編集欄 (編集モード中) ---
        if (currentLauncherPage == 3 && isEditingFolder) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = headerTopDp + 102.dp)
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    modifier = Modifier
                        .width(320.dp)
                        .height(44.dp)
                        .background(Color(0x99101728), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = editingFolderNameInput,
                        onValueChange = { editingFolderNameInput = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            fontFamily = LocalLauncherFontFamily.current
                        ),
                        cursorBrush = SolidColor(accentColor),
                        modifier = Modifier.weight(1f)
                    ) { innerTextField ->
                        Box(contentAlignment = Alignment.Center) {
                            if (editingFolderNameInput.isEmpty()) {
                                Text(
                                    text = "フォルダ名を入力...",
                                    color = Color.Gray.copy(alpha = 0.7f),
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                            innerTextField()
                        }
                    }
                }
            }
        }

        // --- システムの戻るキー対応 ---
        BackHandler(enabled = currentLauncherPage != 1 || isSearchActive || isEditingFolder) {
            if (isEditingFolder) {
                isEditingFolder = false
            } else if (isSearchActive) {
                isSearchActive = false
                searchQuery = ""
                keyboardController?.hide()
            } else if (currentLauncherPage != 1) {
                changePageWithTransition(1)
            }
        }

    }

        // --- ダイアログ類 ---
        // 0. パスコード認証ダイアログ (非表示リスト用)
        if (showPasscodeDialog) {
            PasscodeDialog(
                onDismiss = { showPasscodeDialog = false },
                onSuccess = {
                    isHideMode = true
                }
            )
        }

        // 0.0 ウェルカムチュートリアル
        if (showWelcomeTutorial) {
            TutorialDialog(
                title = "インストールしていただきありがとうございます",
                message = "インストールしていただきありがとうございます！\n\nアプリをお気に入り登録するには、アプリ一覧（三本線）でアプリを長押しし、「お気に入りに追加」をタップします。",
                onDismiss = { dontShow ->
                    if (dontShow) {
                        repo.prefManager.setFirstWelcomeTutorialShown(true)
                    }
                    showWelcomeTutorial = false
                }
            )
        }

        // 0.1 インデックスダイヤル解説チュートリアル
        if (showIndexTutorial) {
            TutorialDialog(
                title = "インデックスダイヤルの使い方",
                message = "左側の円（インデックスダイヤル）を上下にスワイプして回転させると、頭文字（あ・か・さ・た・な…）ごとにアプリリストを素早くジャンプ・スクロールできます。",
                onDismiss = { dontShow ->
                    if (dontShow) {
                        repo.prefManager.setFirstIndexTutorialShown(true)
                    }
                    showIndexTutorial = false
                    if (!repo.prefManager.isFirstHideTutorialShown()) {
                        showHideTutorial = true
                    }
                }
            )
        }

        // 0.2 非表示リスト右スワイプチュートリアル
        if (showHideTutorial) {
            TutorialDialog(
                title = "非表示リストの開き方",
                message = "曲一覧の左にある索引ダイヤルを5回タップすると、パスコード認証を経て「非表示リスト」を開くことができます。",
                onDismiss = { dontShow ->
                    if (dontShow) {
                        repo.prefManager.setFirstHideTutorialShown(true)
                    }
                    showHideTutorial = false
                }
            )
        }



        // 音質（DSP帯域拡張）ダイアログ: 再生中に切り替えて聞き比べる用
        if (showAudioQualityDialog) {
            BlurDialog(onDismissRequest = { showAudioQualityDialog = false }, modifier = Modifier.fillMaxHeight()) {
                // 画面上部に固定するヘッダー（タイトル＋✕）。下の内容だけがスクロールする
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        BlurDialogTitle(text = "音質エフェクト")
                    }
                    Box(
                        modifier = Modifier.size(40.dp).pressScale().clickable { showAudioQualityDialog = false },
                        contentAlignment = Alignment.Center
                    ) {
                        LucideIcon(icon = LucideX, size = 26.dp, color = Color.White)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                // ジャンル別ペダル＋選択中ジャンルの項目（AudioQualityPanel）
                AudioQualityPanel(
                    accentColor = accentColor,
                    externalPlayback = !isLocalPlayback,
                    normalizeEnabled = normalizeEnabled,
                    compressorEnabled = compressorEnabled,
                    compressorLevel = compressorLevel,
                    bandwidthExtEnabled = bandwidthExtEnabled,
                    bandwidthExtLevel = bandwidthExtLevel,
                    enhancerEnabled = enhancerEnabled,
                    enhancerLevel = enhancerLevel,
                    analogAmpEnabled = analogAmpEnabled,
                    analogAmpLevel = analogAmpLevel,
                    cassetteEnabled = cassetteEnabled,
                    cassetteLevel = cassetteLevel,
                    pitch432Enabled = pitch432Enabled,
                    vocalCancelEnabled = vocalCancelEnabled,
                    vocalCancelLevel = vocalCancelLevel,
                    keySemitones = keySemitones,
                    playbackSpeed = playbackSpeed,
                    bitPerfectEnabled = bitPerfectEnabled,
                    outputSampleRate = musicPlayerManager.exoPlayer.audioFormat?.sampleRate ?: 0,
                    onToggleNormalize = {
                        normalizeEnabled = !normalizeEnabled
                        repo.prefManager.setNormalizeEnabled(normalizeEnabled)
                        if (normalizeEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    },
                    onToggleCompressor = {
                        compressorEnabled = !compressorEnabled
                        repo.prefManager.setCompressorEnabled(compressorEnabled)
                        if (compressorEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    },
                    onCompressorLevelChange = { v ->
                        compressorLevel = v
                        repo.prefManager.setCompressorLevel(v)
                    },
                    onToggleBandwidthExt = {
                        bandwidthExtEnabled = !bandwidthExtEnabled
                        repo.prefManager.setBandwidthExtensionEnabled(bandwidthExtEnabled)
                        if (bandwidthExtEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    },
                    onBandwidthLevelChange = { v ->
                        bandwidthExtLevel = v
                        repo.prefManager.setBandwidthExtensionLevel(v)
                    },
                    onToggleEnhancer = {
                        enhancerEnabled = !enhancerEnabled
                        repo.prefManager.setEnhancerEnabled(enhancerEnabled)
                        if (enhancerEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    },
                    onEnhancerLevelChange = { v ->
                        enhancerLevel = v
                        repo.prefManager.setEnhancerLevel(v)
                    },
                    onToggleAnalogAmp = {
                        analogAmpEnabled = !analogAmpEnabled
                        repo.prefManager.setAnalogAmpEnabled(analogAmpEnabled)
                        if (analogAmpEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    },
                    onAnalogAmpLevelChange = { v ->
                        analogAmpLevel = v
                        repo.prefManager.setAnalogAmpLevel(v)
                    },
                    onToggleCassette = {
                        cassetteEnabled = !cassetteEnabled
                        repo.prefManager.setCassetteModeEnabled(cassetteEnabled)
                        if (cassetteEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                        musicPlayerManager.applyPlaybackTuning()
                    },
                    onCassetteLevelChange = { v ->
                        cassetteLevel = v
                        repo.prefManager.setCassetteLevel(v)
                    },
                    onTogglePitch432 = {
                        pitch432Enabled = !pitch432Enabled
                        repo.prefManager.setPitch432Enabled(pitch432Enabled)
                        if (pitch432Enabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                        musicPlayerManager.applyPlaybackTuning()
                    },
                    onToggleVocalCancel = {
                        vocalCancelEnabled = !vocalCancelEnabled
                        repo.prefManager.setVocalCancelEnabled(vocalCancelEnabled)
                        if (vocalCancelEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    },
                    onVocalCancelLevelChange = { v ->
                        vocalCancelLevel = v
                        repo.prefManager.setVocalCancelLevel(v)
                    },
                    onKeyMinus = {
                        keySemitones -= 1
                        repo.prefManager.setKeySemitones(keySemitones)
                        musicPlayerManager.applyPlaybackTuning()
                    },
                    onKeyPlus = {
                        keySemitones += 1
                        repo.prefManager.setKeySemitones(keySemitones)
                        musicPlayerManager.applyPlaybackTuning()
                    },
                    onSpeedMinus = {
                        playbackSpeed = (Math.round((playbackSpeed - 0.05f) * 100) / 100f).coerceIn(0.5f, 1.5f)
                        repo.prefManager.setPlaybackSpeed(playbackSpeed)
                        musicPlayerManager.applyPlaybackTuning()
                    },
                    onSpeedPlus = {
                        playbackSpeed = (Math.round((playbackSpeed + 0.05f) * 100) / 100f).coerceIn(0.5f, 1.5f)
                        repo.prefManager.setPlaybackSpeed(playbackSpeed)
                        musicPlayerManager.applyPlaybackTuning()
                    },
                    onToggleBitPerfect = {
                        // ビットパーフェクトは「バイパス」専用。他エフェクトの設定は保持したまま、
                        // 効かなくするだけ（DAWのソロ機能のように、解除すれば元の設定がそのまま戻る）
                        bitPerfectEnabled = !bitPerfectEnabled
                        repo.prefManager.setBitPerfectEnabled(bitPerfectEnabled)
                        musicPlayerManager.applyPlaybackTuning()
                    },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                }
            }
        }

        // タグ指定で歌詞を検索するダイアログ
        if (showLyricSearch) {
            LyricTagSearchDialog(
                accentColor = accentColor,
                currentTitle = activeTitle,
                currentArtist = activeArtist,
                currentAlbum = activeAlbum,
                currentLines = activeLyricsLines ?: emptyList(),
                onApply = { applied, source ->
                    if (isLocalPlayback) {
                        lyricsLines = applied
                        lyricsSource = source
                        lyricsSongUri = musicPlayerManager.currentSongUri
                        if (lyricsDisabledUri == musicPlayerManager.currentSongUri) lyricsDisabledUri = null
                    } else {
                        music.lyricLines = applied
                        music.lyricsSource = source
                    }
                    showLyrics = true
                },
                onCleared = {
                    if (isLocalPlayback) {
                        lyricsLines = null
                        lyricsSongUri = null
                        lyricsSource = ""
                        lyricsNotFound = false
                        if (lyricsDisabledUri == musicPlayerManager.currentSongUri) lyricsDisabledUri = null
                        lyricsRefreshTick++
                    } else {
                        music.lyricLines = emptyList()
                        music.lyricsSource = ""
                        music.refreshLyrics()
                    }
                },
                onDismiss = { showLyricSearch = false }
            )
        }

        // アップデート通知ダイアログ
        if (showUpdateDialog && updateInfo != null) {
            UpdateDialog(
                accentColor = accentColor,
                info = updateInfo!!,
                onDismiss = {
                    showUpdateDialog = false
                    UpdateChecker.markDismissed(context, updateInfo!!.buildNumber)
                }
            )
        }

        // エクスプローラー等から開かれた音声ファイルの扱いを選ぶダイアログ
        if (externalOpenUri != null) {
            val extUri = externalOpenUri!!
            BlurDialog(onDismissRequest = { MainActivity.externalOpenUri.value = null }) {
                BlurDialogTitle("ファイルを開く")
                Spacer(Modifier.height(8.dp))
                Text(externalFileName, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                        .pressScale()
                        .clickable {
                            MainActivity.externalOpenUri.value = null
                            coroutineScope.launch {
                                val copied = copyExternalFile(extUri, File(context.cacheDir, "external_open"), externalFileName.ifBlank { "audio" })
                                if (copied != null) {
                                    musicPlayerManager.playSong(Uri.fromFile(copied).toString(), copied.nameWithoutExtension, "", "", null, copied.absolutePath)
                                } else {
                                    android.widget.Toast.makeText(context, "ファイルを開けませんでした", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    Text("一時的に再生", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                        .pressScale()
                        .clickable {
                            MainActivity.externalOpenUri.value = null
                            coroutineScope.launch {
                                val musicDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC)
                                val copied = if (musicDir != null) copyExternalFile(extUri, musicDir, externalFileName.ifBlank { "audio" }) else null
                                if (copied != null) {
                                    // 元が実ファイルなら、移動として元を消す（消せなくてもよい）
                                    if (extUri.scheme == "file") {
                                        try {
                                            extUri.path?.let { p ->
                                                val srcFile = File(p)
                                                if (srcFile.absolutePath != copied.absolutePath) srcFile.delete()
                                            }
                                        } catch (_: Exception) {}
                                    }
                                    android.media.MediaScannerConnection.scanFile(context, arrayOf(copied.absolutePath), null) { _, _ ->
                                        coroutineScope.launch {
                                            val installed = repo.getInstalledApps(forceRefresh = true)
                                            allApps = installed
                                            favoriteApps = installed.filter { it.isFavorite && !it.isHidden }
                                            foldersMap = repo.prefManager.getFoldersMap()
                                        }
                                    }
                                    android.widget.Toast.makeText(context, "ライブラリに追加しました", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    android.widget.Toast.makeText(context, "ライブラリに追加できませんでした", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    Text("Musicライブラリに追加（自動）", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                        .pressScale()
                        .clickable {
                            pendingLibraryUri = extUri
                            pendingLibraryName = externalFileName
                            MainActivity.externalOpenUri.value = null
                            libraryDirPicker.launch(null)
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    Text("指定してライブラリに追加", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { MainActivity.externalOpenUri.value = null }) {
                        Text("キャンセル", color = Color.White.copy(alpha = 0.65f), fontSize = 15.sp, fontFamily = currentFontFamily)
                    }
                }
            }
        }

        // プレイリストの並び替えダイアログ（M172）
        if (showPlaylistReorderDialog && selectedFolderId != null && selectedFolderId != "NEW_FOLDER") {
            val fid = selectedFolderId
            val reorderTracks = (foldersMap[fid]?.second ?: emptyList()).mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
            PlaylistReorderDialog(
                folderName = selectedFolderName,
                tracks = reorderTracks,
                onDismiss = { showPlaylistReorderDialog = false },
                onSave = { newOrder ->
                    repo.prefManager.saveFolder(fid, selectedFolderName, newOrder)
                    refreshApps()
                    showPlaylistReorderDialog = false
                }
            )
        }

        // 3. フォルダ削除確認ダイアログ
        if (showDeleteFolderDialog && selectedFolderId != null) {
            AlertDialog(
                onDismissRequest = { showDeleteFolderDialog = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            repo.prefManager.deleteFolder(selectedFolderId)
                            refreshApps()
                            showDeleteFolderDialog = false
                        }
                    ) {
                        Text("削除", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteFolderDialog = false }) {
                        Text("キャンセル", color = Color.Gray)
                    }
                },
                title = { Text("フォルダの削除", fontSize = 18.sp) },
                text = {
                    Text(
                        text = "「$selectedFolderName」を削除してもよろしいですか？（フォルダ内のアプリ自体はアンインストールされません）",
                        color = Color.LightGray,
                        fontSize = 14.sp
                    )
                },
                containerColor = Color(0xFF141C2E),
                titleContentColor = Color.White
            )
        }

        // 3. フォルダ内アプリ選択モーダル
        if (showFolderAppSelectDialog && selectedFolderId != null) {
            FolderAppSelectDialog(
                folderName = selectedFolderName,
                allApps = allApps,
                selectedPackages = foldersMap[selectedFolderId]?.second ?: emptyList(),
                onDismiss = { showFolderAppSelectDialog = false },
                onSave = { updatedPackages ->
                    repo.prefManager.saveFolder(selectedFolderId, selectedFolderName, updatedPackages)
                    refreshApps()
                }
            )
        }

        // 3.5 アルバム／アーティストの読み仮名登録ダイアログ
        nameYomiTarget?.let { target ->
            NameYomiDialog(
                name = target.label,
                kindLabel = if (target.packageName.startsWith("album::")) "アルバム" else "アーティスト",
                currentYomi = target.customYomi,
                onSave = { yomi ->
                    repo.setYomi(target.packageName, yomi)
                    yomiVersion++
                    nameYomiTarget = null
                },
                onDismiss = { nameYomiTarget = null }
            )
        }

        // 4. アプリ長押し設定ダイアログ
        selectedAppForOption?.let { app ->
            AppOptionDialog(
                app = app,
                onDismiss = { selectedAppForOption = null },
                onToggleFavorite = { targetApp ->
                    repo.setFavorite(targetApp.packageName, !targetApp.isFavorite)
                    refreshApps()
                },
                onSetYomi = { targetApp, yomi ->
                    repo.setYomi(targetApp.packageName, yomi)
                    refreshApps()
                },
                onAddAlias = { targetApp, alias ->
                    repo.addSearchAlias(targetApp.packageName, alias)
                    refreshApps()
                },
                onRemoveAlias = { targetApp, alias ->
                    repo.removeSearchAlias(targetApp.packageName, alias)
                    refreshApps()
                },
                onToggleHide = { targetApp ->
                    val willHide = !targetApp.isHidden
                    repo.setHidden(targetApp.packageName, willHide)
                    refreshApps()
                },
                playlists = foldersMap.entries.map { (id, v) -> id to v.first },
                containingPlaylistIds = foldersMap.filterValues { app.packageName in it.second }.keys,
                onTogglePlaylist = { targetApp, fid ->
                    val cur = foldersMap[fid]
                    if (cur != null) {
                        val pkgs = cur.second.toMutableList()
                        if (targetApp.packageName in pkgs) pkgs.remove(targetApp.packageName) else pkgs.add(targetApp.packageName)
                        repo.prefManager.saveFolder(fid, cur.first, pkgs)
                        refreshApps()
                    }
                },
                onCreatePlaylist = { targetApp, name ->
                    val newId = System.currentTimeMillis().toString()
                    repo.prefManager.saveFolder(newId, name, listOf(targetApp.packageName))
                    refreshApps()
                }
            )
        }

            // ブラウズ中の暗幕（ぼかした背景をさらに暗くして歌詞を読みやすくする）
            if (browseDimAlpha > 0.01f) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = browseDimAlpha)))
            }
        }
                    // アートワーク拡大表示: ホームのヘッダーにあるサムネイルをタップで開く
                    if (artworkViewerOpen) {
                        val viewerArt = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art
                        if (viewerArt != null) {
                            BlurDialog(onDismissRequest = { artworkViewerOpen = false }) {
                                Image(
                                    bitmap = viewerArt.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .align(Alignment.CenterHorizontally)
                                        .clickable { artworkViewerOpen = false }
                                )
                            }
                        }
                    }
                    // 歌詞ブラウズ中: 本体とクローム（別ファイルの層に切り出し）
                    LyricsBrowseLayer(
                        isLyricsBrowsing = isLyricsBrowsing,
                        isLyricsBrowsingState = isLyricsBrowsingState,
                        browseFullscreenState = browseFullscreenState,
                        pvEnabledState = pvEnabledState,
                        lyricsMasterEnabledState = lyricsMasterEnabledState,
                        karaokeUnderlayState = karaokeUnderlayState,
                        lyricsBoldUiState = lyricsBoldUiState,
                        boldScopeUiState = boldScopeUiState,
                        lyricOffsetMsState = lyricOffsetMsState,
                        translationEnabledState = translationEnabledState,
                        lyricsSongUriState = lyricsSongUriState,
                        lyricsLinesState = lyricsLinesState,
                        showLyricSearchState = showLyricSearchState,
                        lyricsRefreshTickState = lyricsRefreshTickState,
                        isLocalPlayback = isLocalPlayback,
                        accentColor = accentColor,
                        accentGlow = accentGlow,
                        activeAlbum = activeAlbum,
                        activeArtist = activeArtist,
                        activeDurationMs = activeDurationMs,
                        activeLyricsLines = activeLyricsLines,
                        activeLyricsLoading = activeLyricsLoading,
                        activeLyricsSource = activeLyricsSource,
                        activeOffsetMs = activeOffsetMs,
                        activePositionMs = activePositionMs,
                        activeTitle = activeTitle,
                        activeTranslations = activeTranslations,
                        context = context,
                        coroutineScope = coroutineScope,
                        currentFontFamily = currentFontFamily,
                        effectiveSub = effectiveSub,
                        effectiveThird = effectiveThird,
                        karaokeHalo = karaokeHalo,
                        lyricsBrowseStartIndex = lyricsBrowseStartIndex,
                        lyricsEnFontFamily = lyricsEnFontFamily,
                        lyricsFontFamily = lyricsFontFamily,
                        music = music,
                        musicPlayerManager = musicPlayerManager,
                        pagesLyricWeight = pagesLyricWeight,
                        repo = repo,
                        subColor = subColor,
                        thirdColor = thirdColor,
                        topPaddingDp = topPaddingDp,
                        browseMenuSignalState = browseMenuSignalState,
                        timingEditorOpenState = timingEditorOpenState,
                        positionProvider = activePositionProvider,
                        browsePvModeState = browsePvModeState,
                        browseLandscapeState = browseLandscapeState,
                        karaokeVcLevelState = karaokeVcLevelState,
                        karaokeKeyState = karaokeKeyState,
                        karaokeSpeedState = karaokeSpeedState,
                        karaokeMode = karaokeMode,
                        karaokeUnderlay = karaokeUnderlay,
                        bottomPaddingDp = bottomPaddingDp,
                        exitKaraokeMode = { exitKaraokeMode() },
                        toggleKaraokeMode = { toggleKaraokeMode() },
                        onPvMenuOpen = { browsePvMode = false; browseMenuSignalState.intValue++ }
                    )

        }
}


/**
 * 文字PV風の1行表示。
 * 現在の行: 1文字ずつイーズアウトで大袈裟に入場（大きさ・角度・位置が文字ごとにバラバラ）。
 * 前の行（residual）: イーズインで小さく・薄く・ぼんやりしながら上へ移動して残る。
 * 漢字は大きめ、ひらがなは小さめにするとバランスが良い。
 */
/** 歌詞アイコン種別 */


/** アルバム名／アーティスト名の読み仮名を登録するダイアログ（並び替えと頭文字インデックスに使う） */

