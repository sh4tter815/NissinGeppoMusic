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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.alpha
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
import com.example.nissingeppomusic.data.CacheWarmupManager
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.ArtistInfoManager
import com.example.nissingeppomusic.data.CurrentArtworkHolder
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.data.InterludeBypassManager
import com.example.nissingeppomusic.MainActivity
import com.example.nissingeppomusic.data.LyricsManager
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.data.UpdateChecker
import com.example.nissingeppomusic.ui.components.*
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.snapshotFlow
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

/** 表示名（アーティスト名・アルバム名）から頭文字（日本語行／英字）を求める。MusicRepository.extractInitials と同じ規則 */

@Composable
fun MergeScreen() {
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
    remember { com.example.nissingeppomusic.data.AppConfigData.ensureLoaded(context); true }
    val music = remember { MusicController(context.applicationContext, repo.prefManager) }
    val musicPlayerManager = remember { MusicPlayerManager(context) }
    val keyboardController = LocalSoftwareKeyboardController.current

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    // 起動高速化まわり（M173 を M198 で LaunchBooster に集約）
    val launchBooster = remember { LaunchBooster() }
    val settings = remember { SettingsMirrorState(repo.prefManager) }
    val lyricsUi = remember { LyricsBrowseState() }
    val karaokeSettings = remember { KaraokeSettingsState(repo.prefManager) }
    val folderEdit = remember { FolderEditState() }
    val searchUi = remember { SearchUiState() }
    var favoriteApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var foldersMap by remember { mutableStateOf(repo.prefManager.getFoldersMap()) }

    fun refreshApps(force: Boolean = false) {
        coroutineScope.launch {
            val installed = repo.getMusicTracks(force)
            allApps = installed
            favoriteApps = installed.filter { it.isFavorite && !it.isHidden }
            foldersMap = repo.prefManager.getFoldersMap()
        }
    }

    // エクスプローラー等から「このアプリで開く」された音声ファイル
    val externalOpenUri by MainActivity.externalOpenUri.collectAsState()
    // ランチャーのアートワークタップ等からの「再生中画面で開く」要求（M298）
    val openNowPlayingRequests by MainActivity.openNowPlayingRequests.collectAsState()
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

    // 「指定してライブラリに追加」用: 追加先フォルダのピッカーと、選択待ちのファイル
    var pendingLibraryUri by remember { mutableStateOf<Uri?>(null) }
    var pendingLibraryName by remember { mutableStateOf("") }
    // M306fix: ピッカーのコールバックは changePageWithTransition の宣言より前にあるため、合図フラグ経由で遷移する
    var pendingPlayPageJump by remember { mutableStateOf(false) }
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
                    var destPath: String? = null
                    try {
                        val docId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                        if (docId.startsWith("primary:")) {
                            val rel = docId.removePrefix("primary:").trim('/')
                            val base = android.os.Environment.getExternalStorageDirectory().absolutePath
                            destPath = if (rel.isEmpty()) "$base/$destName" else "$base/$rel/$destName"
                            android.media.MediaScannerConnection.scanFile(context, arrayOf(destPath), null, null)
                        }
                    } catch (_: Exception) {}
                    // 端末側の登録を少し待ってからライブラリを更新する（コピー後の自動差分更新）
                    kotlinx.coroutines.delay(600)
                    val installed = repo.getInstalledApps(forceRefresh = true)
                    allApps = installed
                    favoriteApps = installed.filter { it.isFavorite && !it.isHidden }
                    foldersMap = repo.prefManager.getFoldersMap()
                    android.widget.Toast.makeText(context, "ライブラリに追加しました", android.widget.Toast.LENGTH_SHORT).show()
                    // コピーした曲を再生する（M306）
                    val destTrack = if (destPath != null) installed.firstOrNull { it.filePath == destPath } else null
                    if (destTrack != null) {
                        musicPlayerManager.playSong(
                            uriString = destTrack.packageName,
                            title = destTrack.label,
                            artist = destTrack.artist,
                            album = destTrack.album,
                            albumArt = destTrack.albumArt,
                            filePath = destTrack.filePath
                        )
                    } else {
                        musicPlayerManager.playSong(
                            uriString = newDocUri.toString(),
                            title = destName.substringBeforeLast('.'),
                            artist = "",
                            album = "",
                            albumArt = null,
                            filePath = destPath ?: ""
                        )
                    }
                    pendingPlayPageJump = true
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
            launchBooster.initialLoad(
                scope = coroutineScope,
                repo = repo,
                isEmpty = { allApps.isEmpty() },
                onFast = { fast ->
                    allApps = fast
                    favoriteApps = fast.filter { it.isFavorite && !it.isHidden }
                },
                onFull = { installed ->
                    allApps = installed
                    favoriteApps = installed.filter { it.isFavorite && !it.isHidden }
                    foldersMap = repo.prefManager.getFoldersMap()
                }
            )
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
    val currentPageState = remember { mutableIntStateOf(if (repo.prefManager.getStartupPage() == "last") repo.prefManager.getLastPage().coerceIn(0, 3) else 1) }
    var currentLauncherPage by currentPageState
    LaunchedEffect(currentLauncherPage) { repo.prefManager.setLastPage(currentLauncherPage) }

    val manualAccentColor = remember(settings.accentHex) { parseHexColor(settings.accentHex) }
    val manualSubColor = remember(settings.subHex) { if (settings.subHex.isEmpty()) null else parseHexColor(settings.subHex) }
    val manualThirdColor = remember(settings.thirdHex) { if (settings.thirdHex.isEmpty()) null else parseHexColor(settings.thirdHex) }

    // アートワーク連動カラー: 設定でONのとき、再生中の曲のアートワークから
    // アクセント色（前景）と背景色を抽出してテーマカラーにする
    // 背景にアートワークを使うモードか（壁紙モード以外）。単色/ぼかしは WallpaperBackground 側の style で切り替える
    val useArtworkBg = settings.bgMode != "wallpaper"
    // 傾き連動の現在値（ローパス済み）。graphicsLayer の中でのみ読むので再コンポーズは走らない
    val discTiltX = remember { mutableFloatStateOf(0f) }
    val discTiltY = remember { mutableFloatStateOf(0f) }
    // 設定ページ(0)でも止めない: 設定のプレビュー円盤も同じ傾き値で描くため
    DisposableEffect(settings.disc3d, settings.disc3dTilt, currentLauncherPage) {
        if (!settings.disc3d || !settings.disc3dTilt || currentLauncherPage !in 0..3) {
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
    var pvTopOffset by settings.pvTopOffsetState
    val headerTopDp = topPaddingDp + settings.headerOffsetY.dp
    var lyricsMasterEnabled by settings.lyricsMasterEnabledState
    // ページ切り替えまわりの状態（M216 で PageSwitchState に集約）
    val pageSwitchState = remember { PageSwitchState(repo.prefManager.getDialVisibility()) }
    var pvOffsetX by settings.pvOffsetXState
    var discOffsetY by settings.discOffsetYState
    val layoutEditModeState = remember { mutableStateOf(false) }
    var layoutEditMode by layoutEditModeState
    val pvEffWidth = if (settings.pvWidthDp.isNaN()) screenWidthDp - 56f else settings.pvWidthDp
    val pvEffHeight = if (settings.pvHeightDp.isNaN()) 200f else settings.pvHeightDp

    LaunchedEffect(settings.keepScreenOnPref, musicPlayerManager.isPlaying) {
        view.keepScreenOn = settings.keepScreenOnPref && musicPlayerManager.isPlaying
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
    val lyricsPvMode = settings.lyricsDisplayMode == "video"
    val lyricsRefreshTickState = remember { mutableStateOf(0) }
    var lyricsRefreshTick by lyricsRefreshTickState
    // パレットの状態はホルダーに集約（M386: BackgroundController の PaletteState）
    val paletteState = remember { PaletteState() }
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
    var backgroundUpdateKey by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // パレット抽出・共有の効果は BackgroundController 側（M386）。ここは呼び出しだけ
    PaletteEffects(
        state = paletteState,
        context = context,
        prefManager = repo.prefManager,
        currentPage = currentLauncherPage,
        backgroundUpdateKey = backgroundUpdateKey,
        matchArtwork = settings.matchArtwork,
        matchWallpaper = settings.matchWallpaper,
        localInCharge = localInCharge,
        music = music,
        musicPlayerManager = musicPlayerManager,
        bgMode = settings.bgMode
    )
    // 配色の優先順位（ランチャーと同一仕様）: 固定色があれば常にそれ。「自動」（空文字）ならアートワーク連動、
    // 取れなければ壁紙、それも無ければ既定の赤。コントラスト不足は白へ混ぜず明度だけを段階的に上げる
    val paletteAccent = when {
        settings.matchArtwork && paletteState.artworkAccent != null -> paletteState.artworkAccent
        settings.matchWallpaper && paletteState.wallpaperAccent != null -> paletteState.wallpaperAccent
        else -> null
    }
    val paletteBackground = if (settings.matchArtwork && paletteState.artworkAccent != null) paletteState.artworkBackground else paletteState.wallpaperBackground
    val accentColor = if (settings.accentHex.isNotEmpty()) {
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
        ?: (if (settings.matchArtwork) paletteState.artworkSub else null)
        ?: (if (settings.matchWallpaper) paletteState.wallpaperSub else null)
        ?: ensureSubDistinct(accentColor, rotateHueColor(accentColor, 55f))
    // 第3色: 固定色 > アートワーク > 壁紙 > トライアド（120°/240°のうち第2色から遠い方）
    val thirdColor = manualThirdColor
        ?: (if (settings.matchArtwork) paletteState.artworkThird else null)
        ?: (if (settings.matchWallpaper) paletteState.wallpaperThird else null)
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

    // 歌詞ブラウズ（画面上部を長押し→歌詞全文をラック式にステップスクロール→離すとその行へジャンプ）
    val activePositionProvider: () -> Long = { if (localInCharge) musicPlayerManager.currentPosition else music.positionMs }
    var isLyricsBrowsing by lyricsUi.isLyricsBrowsingState
    // 歌詞フルスクリーン（横画面）: PVモードではPVだけ、1行/複数行モードでは曲名などと一緒に表示
    // 歌詞ページ内: PV表示モードとフルスクリーン（横画面）の状態。歌詞ページを閉じたら戻す
    var browsePvMode by lyricsUi.browsePvModeState
    var browseFullscreen by lyricsUi.browseFullscreenState
    var browseLandscape by lyricsUi.browseLandscapeState
    var browseCrt43 by lyricsUi.browseCrt43State
    // PV側の☰から標準側のメニューを開くための信号（増えるたびにメニューを開く）
    // カラオケモード（歌詞ページ内）: ボーカルキャンセルのオンオフはトグル側に任せ、
    // モードの出入りでは自動で切り替えない（M332）
    val karaokeModeState = remember { mutableStateOf(false) }
    var karaokeMode by karaokeModeState
    var karaokeVcLevel by karaokeSettings.karaokeVcLevelState
    var karaokeKey by karaokeSettings.karaokeKeyState
    var karaokeSpeed by karaokeSettings.karaokeSpeedState
    fun exitKaraokeMode() = exitKaraokeModeState(karaokeModeState)
    LaunchedEffect(isLyricsBrowsing) {
        if (!isLyricsBrowsing) {
            browsePvMode = false
            browseFullscreen = false
            browseLandscape = false
            browseCrt43 = false
            // メニュー表示信号は使い切り: 閉じるときに戻さないと、次に開いた瞬間に
            // 前回の信号（>0）でメニューが自動で開いてしまう
            lyricsUi.browseMenuSignalState.intValue = 0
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
    var showLyricSearch by lyricsUi.showLyricSearchState
    // ライブラリ／フォルダのヘッダーのアートワーク拡大用（M294）
    var artworkViewerOpen by lyricsUi.artworkViewerOpenState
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
    LaunchedEffect(lyricsUi.pvFullscreen, browseLandscape) {
        pvActivity?.requestedOrientation = if (lyricsUi.pvFullscreen || browseLandscape) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    // 曲ごとの歌詞タイミング補正（ミリ秒）と、その調整パネルの表示状態
    var lyricOffsetMs by lyricsUi.lyricOffsetMsState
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

    // 歌詞モード（ボタンだけ先に用意。歌詞ページは後で作る）

    // 同期歌詞: 歌詞モードONの間、再生中の曲の同期歌詞を取得して現在の1行を表示する
    var lyricsLines by lyricsUi.lyricsLinesState
    var lyricsSongUri by lyricsUi.lyricsSongUriState
    // 歌詞が見つからなかった曲は、その曲の間だけ歌詞表示をオフにする（曲が変われば自動で再検索）
    // 歌詞の対訳（洋楽向け）: 歌詞ブラウズ内のボタンでON/OFFする
    var translationEnabled by lyricsUi.translationEnabledState
    LaunchedEffect(Unit) {
        translationEnabled = repo.prefManager.isLyricTranslationEnabled()
    }
    LaunchedEffect(lyricsLines, translationEnabled) {
        lyricsUi.lyricTranslations =  null
        val lines = lyricsLines
        if (translationEnabled && lines != null && lines.isNotEmpty()) {
            lyricsUi.lyricTranslations =  LyricsManager.translateToJapanese(
                context,
                musicPlayerManager.currentTitle,
                musicPlayerManager.currentArtist,
                musicPlayerManager.currentAlbum,
                lines,
                fillChunkLines = true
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
        if (karaokeMode) exitKaraokeMode()
        else enterKaraokeModeStates(
            repo.prefManager, karaokeModeState, lyricsUi.browsePvModeState,
            karaokeSettings.karaokeVcEnabledState, karaokeSettings.karaokeVcLevelState, karaokeSettings.karaokeKeyState, karaokeSettings.karaokeSpeedState
        )
    }
    val activeLyricsLines: List<LyricLine>? = if (isLocalPlayback) lyricsLines else music.lyricLines.takeIf { it.isNotEmpty() }
    val activePositionMs: Long = if (isLocalPlayback) musicPlayerManager.currentPosition else music.positionMs
    val activeOffsetMs: Long = if (isLocalPlayback) lyricOffsetMs else music.lyricOffsetMs
    val activeLyricsSource: String = if (isLocalPlayback) lyricsUi.lyricsSource else music.lyricsSource
    val activeLyricsLoading: Boolean = if (isLocalPlayback) lyricsUi.lyricsLoading else music.lyricsLoading
    val activeTranslations: List<String>? = if (isLocalPlayback) lyricsUi.lyricTranslations else music.translations
    val activeTitle: String = if (isLocalPlayback) musicPlayerManager.currentTitle else music.trackTitle
    val activeArtist: String = if (isLocalPlayback) musicPlayerManager.currentArtist else music.trackArtist
    val activeAlbum: String = if (isLocalPlayback) musicPlayerManager.currentAlbum else music.trackAlbum
    // タイトルコールの英題サブタイトル（M424。VocaDBで取得した分だけ。外部再生では出さない）
    val activeTitleEn: String = if (isLocalPlayback) {
        allApps.firstOrNull { it.label == activeTitle && it.artist == activeArtist && it.album == activeAlbum }?.titleEn ?: ""
    } else ""
    val activeDurationMs: Long = if (isLocalPlayback) musicPlayerManager.duration else music.durationMs
    // 間奏バイパス（M409）: 再生位置と歌詞から間奏判定を DSP 側へ伝える
    LaunchedEffect(activePositionMs, activeLyricsLines, activeOffsetMs) {
        InterludeBypassManager.update(activePositionMs + activeOffsetMs, activeLyricsLines ?: emptyList())
    }
    // 歌詞ブラウズのメニュー用トグル状態（ランチャー版ブラウズのフル機能に必要）
    var karaokeUnderlay by karaokeSettings.karaokeUnderlayState
    val pvEnabledState = remember { mutableStateOf(repo.prefManager.isPvEnabled()) }
    var pvEnabled by pvEnabledState
    val lyricsBoldUiState = remember { mutableStateOf(repo.prefManager.isLyricsBold()) }
    var lyricsBoldUi by lyricsBoldUiState
    val boldScopeUiState = remember { mutableStateOf(repo.prefManager.getLyricsBoldScope()) }
    var boldScopeUi by boldScopeUiState
    // 音質（DSP帯域拡張）: 状態と切り替え処理はホルダーに集約（M194）
    val aq = remember { AudioQualityState(repo.prefManager, musicPlayerManager) }
    var discDropOnPv by remember { mutableStateOf(repo.prefManager.isDiscDropOnPvEnabled()) }
    var showAudioQualityDialog by remember { mutableStateOf(false) }
    var audioQualityInitialCategory by remember { mutableIntStateOf(0) }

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

    LaunchedEffect(lyricsUi.lyricsDisabledUri) {
        if (lyricsUi.lyricsDisabledUri != null) {
            lyricsUi.notFoundMsgVisible =  true
            delay(4000)
            lyricsUi.notFoundMsgVisible =  false
        }
    }
    LaunchedEffect(lyricsUi.showLyrics, musicPlayerManager.currentSongUri, lyricsRefreshTick) {
        val uri = musicPlayerManager.currentSongUri
        if (lyricsUi.showLyrics && uri != null && uri != lyricsSongUri) {
            lyricsUi.lyricsLoading =  true
            lyricsLines = null // 前の曲の歌詞が残らないよう、取得開始で即クリア
            lyricsUi.lyricsSource =  ""
            lyricsUi.lyricsNotFound =  false
            val song = allApps.firstOrNull { it.packageName == uri }
            // 取得の待ち合わせと照合は LyricsManager 側（M386）
            val outcome = LyricsManager.fetchCurrentSongLyrics(context, musicPlayerManager, uri, song)
            lyricsLines = outcome.lines
            lyricsUi.lyricsSource =  outcome.source
            lyricsSongUri = uri
            lyricsUi.lyricsNotFound =  outcome.lines == null
            if (outcome.lines == null) lyricsUi.lyricsDisabledUri =  uri else if (lyricsUi.lyricsDisabledUri == uri) lyricsUi.lyricsDisabledUri =  null
            lyricsUi.lyricsLoading =  false
        }
    }

    var showWelcomeTutorial by remember { mutableStateOf(false) }
    var showIndexTutorial by remember { mutableStateOf(false) }
    var showHideTutorial by remember { mutableStateOf(false) }

    var searchDestJumpKey by searchUi.searchDestJumpKeyState
    // ページが切り替わるたびにアクセントカラー等を自動再読込
    LaunchedEffect(currentLauncherPage) {
        settings.accentHex =  repo.prefManager.getAccentColorHex()
        settings.searchDestSel =  repo.prefManager.getSearchDestinations()
        settings.subHex =  repo.prefManager.getSubColorHex()
        settings.thirdHex =  repo.prefManager.getThirdColorHex()
        settings.matchArtwork =  repo.prefManager.isMatchArtworkColor()
        settings.bgMode =  repo.prefManager.getBackgroundMode()
        settings.bgOverlay =  repo.prefManager.getBackgroundOverlay()
        settings.matchWallpaper =  repo.prefManager.isMatchWallpaperColor()
        settings.homeDiscLayout =  repo.prefManager.getHomeDiscLayout()
        settings.disc3d =  repo.prefManager.isDisc3dEnabled()
        settings.uiStyleLibrary =  repo.prefManager.getUiStyleLibrary()
        settings.uiStyleFolder =  repo.prefManager.getUiStyleFolder()
        settings.disc3dTilt =  repo.prefManager.isDisc3dTiltEnabled()
        settings.liquidBackground =  repo.prefManager.isLiquidBackgroundEnabled()
        settings.lyricsDisplayMode =  repo.prefManager.getLyricsDisplayMode()
        settings.lyricsPvFont =  repo.prefManager.getLyricsPvFont()
        discDropOnPv = repo.prefManager.isDiscDropOnPvEnabled()
        aq.reloadFromPrefs()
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


    var searchQuery by searchUi.searchQueryState
    var searchPanelOpen by searchUi.searchPanelOpenState
    LaunchedEffect(currentLauncherPage) { if (currentLauncherPage != 2) searchPanelOpen = false }
    // 検索の行き先: 外部サービスの検索へクエリを渡す
    fun openExternalSearch(kind: String) = openExternalSearchForQuery(context, kind, searchQuery)
        // M242fix: 並び替え関連の状態はホルダーに集約（MergeScreen の捕捉ワード数対策）
        val librarySortState = remember { LibrarySortState(repo.prefManager.getLibrarySortMode(), repo.prefManager.getLibrarySortDescending()) }
        val selectedAlbumFilterState = remember { mutableStateOf<String?>(null) }
        var selectedAlbumFilter by selectedAlbumFilterState
        val selectedArtistFilterState = remember { mutableStateOf<String?>(null) }
        var selectedArtistFilter by selectedArtistFilterState
    var isSearchActive by searchUi.isSearchActiveState

    // ページ切り替え時の一時的引っ込みアニメーション用状態
    val transitionState = remember { mutableStateOf(false) }
    var isTransitioning by transitionState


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
                settings.customBackgroundPath =  path
            } catch (_: Exception) {}
        }
    }

    var selectedAppForOption by remember { mutableStateOf<AppInfo?>(null) }
    // アルバム／アーティストの読み仮名登録ダイアログの対象（packageName に "album::名前" / "artist::名前"、customYomi に現在の読みが入る）
    val yomiEditState = remember { YomiEditState() }
    val favoritePlayState = remember { FavoritePlayState() }
    var yomiVersion by remember { mutableIntStateOf(0) }

    var showSettingsScreen by remember { mutableStateOf(false) }

    // --- フォルダ管理状態 (Page 2 用) ---
    var showDeleteFolderDialog by folderEdit.showDeleteFolderDialogState
    var showPlaylistReorderDialog by folderEdit.showPlaylistReorderDialogState


    var isEditingFolder by folderEdit.isEditingFolderState
    var editingFolderNameInput by folderEdit.editingFolderNameInputState
    var editingSelectedPackages by folderEdit.editingSelectedPackagesState


    var isHideMode by folderEdit.isHideModeState
    var showPasscodeDialog by folderEdit.showPasscodeDialogState
    val indexTapCountState = remember { mutableIntStateOf(0) }
    var indexTapCount by indexTapCountState
    val lastIndexTapMsState = remember { mutableLongStateOf(0L) }
    var lastIndexTapMs by lastIndexTapMsState


    var newFolderNameInput by folderEdit.newFolderNameInputState

    val folderList = remember(foldersMap) {
        foldersMap.map { (id, pair) -> Pair(id, pair.first) }
    }

    // フォルダ左円・フォルダ右円・一覧右円は共通部品（DiscCarousel）の状態で駆動する
    val folderDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 24f)
    val folderSelectedIndexState = remember { mutableIntStateOf(0) }
    var folderSelectedIndex by folderSelectedIndexState
    val folderAppDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 20f)
    val trackDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 20f)
    // 曲一覧・フォルダのハイライト連動（背景・ヘッダー）用の状態ホルダー（M218）
    val browseFocus = remember { BrowseFocusState() }
    // ハイライトが落ち着いてから、背景用のアートワークとパレットを差し替える（M218）
    // フォーカスの即時反映・落ち着き反映・情報ポップアップの効果は BrowseFocusState 側（M386）
    BrowseFocusEffects(browseFocus = browseFocus, currentPage = currentLauncherPage, context = context, bgMode = settings.bgMode)
    val isHoldingFolderWheelState = remember { mutableStateOf(false) }
    var isHoldingFolderWheel by isHoldingFolderWheelState
    val folderStepAngle = 24f

    // フォルダ画面の階層ナビ（M169b）: 左円の項目は階層（ルート=3カテゴリ／ランキング／おすすめ／Myプレイリスト）ごとに変わる
    var folderNavPath by remember { mutableStateOf<List<String>>(emptyList()) }
    val folderPendingFocusIdState = remember { mutableStateOf<String?>(null) }
    var folderPendingFocusId by folderPendingFocusIdState
    val rankingArtistState = remember { mutableStateOf<String?>(null) }
    var rankingArtist by rankingArtistState
    val folderNavEntries = remember(folderNavPath, foldersMap, allApps) { buildFolderNavEntries(folderNavPath, foldersMap, allApps) }
    // フォルダ/並び替えまわりの効果は FolderNav 側（M387）。ここは呼び出しだけ
    FolderNavEffects(
        sortState = librarySortState,
        selectedAlbumFilter = selectedAlbumFilter,
        selectedArtistFilter = selectedArtistFilter,
        albumFilterState = selectedAlbumFilterState,
        artistFilterState = selectedArtistFilterState,
        trackDiscState = trackDiscState,
        scope = coroutineScope,
        navPath = folderNavPath,
        navEntries = folderNavEntries,
        pendingFocusState = folderPendingFocusIdState,
        selectedIndexState = folderSelectedIndexState,
        folderDiscState = folderDiscState,
        stepAngle = folderStepAngle,
        rankingArtistState = rankingArtistState
    )
    // フォルダ項目の組み立ては FolderNav 側（M386）
    val folderEntries = remember(folderNavEntries) { buildFolderEntries(folderNavEntries, accentColor) }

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
        (settings.homeDiscLayout == "artwork" || (settings.homeDiscLayout == "auto" && musicPlayerManager.isPlaying))
    val activeDisc1CenterX = if (isBigDiscLayout) disc1CenterXHome else disc1CenterXNormal
    // PV表示中は左右の円盤を少し下げて、上の歌詞文字と被らないようにする
    val pvDiscShiftY by animateFloatAsState(
        targetValue = when {
            !discDropOnPv -> 0f
            settings.lyricsDisplayMode == "multi" && lyricsUi.showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing && activeLyricsLines != null -> 120f
            lyricsPvMode && lyricsUi.showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing && activeLyricsLines != null -> 80f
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
    // 起動時に全並び順の一覧を裏で先に組み立ててキャッシュへ入れておく（M379）。
    // スクロール中や並び替えの切り替え時は、キャッシュ済みの結果を返すだけにする
    LaunchedEffect(allApps) {
        if (allApps.isNotEmpty()) {
            withContext(Dispatchers.Default) {
                for (m in listOf("title", "artist", "album", "added", "usage", "recent")) {
                    computeDisplayedAppsBase("", allApps, false, m, null, null, playCounts, lastPlayedMap, repo.prefManager, false, context)
                }
            }
        }
    }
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
    // お気に入り（M171 を M198 で FavoriteManager に集約）: 現在の曲のキーと登録状態、中央バーストの駆動
    val favoriteManager = remember { FavoriteManager(repo.prefManager) }
    val currentFavoriteKey: String? = favoriteManager.keyFor(
        isLocalPlayback = isLocalPlayback,
        localFilePath = musicPlayerManager.queue.getOrNull(musicPlayerManager.currentQueueIndex)?.filePath,
        extTitle = music.trackTitle,
        extArtist = music.trackArtist,
        extPackage = music.sessionPackage
    )
    val isCurrentFavorite = favoriteManager.isFavorite(currentFavoriteKey)
    // 中央バーストの状態（M215: 最大ラムダの捕捉を減らすため CenterBurstState に集約）
    val centerBursts = remember { CenterBurstState() }
    // ソート変更を検出して中央バーストを出す（M375）。初回は前回値の記録だけして出さない
    LaunchedEffect(librarySortState.mode, librarySortState.descending, librarySortState.albumByTitle) {
        val st = centerBursts
        if (!st.sortInit) {
            st.sortInit = true
            st.sortPrevMode = librarySortState.mode
            st.sortPrevDesc = librarySortState.descending
            st.sortPrevAlbumByTitle = librarySortState.albumByTitle
        } else {
            val kind = when {
                librarySortState.mode != st.sortPrevMode -> "mode:" + librarySortState.mode
                librarySortState.albumByTitle != st.sortPrevAlbumByTitle -> if (librarySortState.albumByTitle) "mode:albumTitle" else "mode:albumTrack"
                else -> if (librarySortState.descending) "dir:desc" else "dir:asc"
            }
            st.sortPrevMode = librarySortState.mode
            st.sortPrevDesc = librarySortState.descending
            st.sortPrevAlbumByTitle = librarySortState.albumByTitle
            st.sort = kind to (st.sort.second + 1)
        }
    }
    fun toggleFavorite() {
        val key = currentFavoriteKey ?: return
        centerBursts.favorited = favoriteManager.toggle(key, context, music.art)
        centerBursts.favTrigger++
    }
    // 歌詞キャッシュの事前取得（M173 を M198 で LaunchBooster 側へ集約）
    LyricsPrecacheEffect(allApps = allApps, context = context, booster = launchBooster)
    // M369: アーティスト画像の先行取得は廃止。取得は起動時・復帰時の差分更新（CacheWarmupManager）だけに一本化
    // 索引まわりのデータ（M385: 計算は全部 IndexManager 側。ここは保持だけ）
    val usageTierOf: Map<String, Int> = remember(playCounts, allApps) { computeUsageTierMap(allApps, playCounts) }
    val recentIndexData = remember(allApps, lastPlayedMap) { computeRecentIndexData(allApps, lastPlayedMap) }
    // 追加日モードの索引データ（M382: 計算は IndexManager 側。ここは保持だけ）
    val addedIndexData = remember(allApps) { computeAddedIndexData(allApps) }
    val usageIndexActive = librarySortState.mode == "usage" && searchQuery.isBlank() && !isHideMode && selectedAlbumFilter == null && selectedArtistFilter == null
    val recentIndexActive = librarySortState.mode == "recent" && searchQuery.isBlank() && !isHideMode && selectedAlbumFilter == null && selectedArtistFilter == null
    val addedIndexActive = librarySortState.mode == "added" && searchQuery.isBlank() && !isHideMode && selectedAlbumFilter == null && selectedArtistFilter == null
    // 索引ダイヤルに出す文字の判定材料（M372）: 全曲を1回だけ走査して集合にしておく。
    // 以前は文字ごとに allApps.any {} を回していたため、再コンポーズのたびに全件走査が走って更新が遅かった
    val presentInitials = remember(allApps) { computePresentInitials(allApps) }
    val indexShowEnglish = repo.prefManager.isIndexShowEnglish()
    val indexKanaMode = repo.prefManager.getIndexMode() == "kana"
    val indexHideEmpty = repo.prefManager.isIndexHideEmptyEnabled()
    val indexItems: List<String> = remember(usageIndexActive, recentIndexActive, addedIndexActive, presentInitials, recentIndexData, addedIndexData, indexShowEnglish, indexHideEmpty, indexKanaMode, allApps) {
        when {
            usageIndexActive -> listOf("★★★★★", "★★★★", "★★★", "★★", "★")
            recentIndexActive -> RECENT_INDEX_ORDER.filter { it in recentIndexData.presentLabels }
            addedIndexActive -> ADDED_INDEX_ORDER.filter { it in addedIndexData.presentLabels }
            else -> {
                // 索引の英語行の表示と、該当する曲がない行の非表示（ランチャー版の索引仕様を移行）
                val all = if (indexKanaMode) INDEX_ITEMS_KANA else INDEX_ITEMS
                val base = if (indexShowEnglish) all else all.filter { it[0].code > 128 }
                val present = if (indexKanaMode) allApps.filter { !it.isHidden }.map { kanaInitialOf(it) }.toSet() else presentInitials
                if (!indexHideEmpty) base else base.filter { it in present }.ifEmpty { base }
            }
        }
    }
    val indexGroupOf: (AppInfo) -> String = { app ->
        when {
            usageIndexActive -> "★".repeat(usageTierOf[app.packageName] ?: 1)
            recentIndexActive -> recentIndexData.labelOf[app.packageName] ?: "未再生"
            addedIndexActive -> addedIndexData.labelOf[app.packageName] ?: "不明"
            else -> if (indexKanaMode) kanaInitialOf(app) else app.initialJapanese.ifBlank { "＃" }
        }
    }

    // --- 左側（索引ダイヤル）の状態管理 ---
    val indexDiscState = key(indexItems.size) { rememberDiscCarouselState(initialIndex = 0, stepAngle = 360f / indexItems.size) }
    val indexEntries = remember(indexItems) { indexItems.map { DiscEntry(id = it, label = it, icon = {}) } }
    val indexSelectedState = rememberIndexSelected(repo.prefManager, indexItems)
    var indexSelected by indexSelectedState
    val isHoldingLeftState = remember { mutableStateOf(false) }
    var isHoldingLeft by isHoldingLeftState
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
    var lastHapticIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(selectedIndex) {
        if ((selectedIndex != -1) && (selectedIndex != lastHapticIndex) && (lastHapticIndex != -1)) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastHapticIndex = selectedIndex
    }

    // ページ遷移の実行は PageSwitchLayer 側（M387）。ここは配線だけ
    fun changePageWithTransition(targetPage: Int) = requestPageChange(
        scope = coroutineScope,
        pageState = currentPageState,
        transitionState = transitionState,
        switchState = pageSwitchState,
        targetPage = targetPage,
        speed = settings.pageTransitionSpeed,
        clearHolds = { isHoldingLeft = false; isHoldingRight = false; isHoldingFolderWheel = false },
        clearSearch = { isSearchActive = false; searchQuery = ""; keyboardController?.hide() }
    )

    // M306fix: コピー先を指定して再生したときの遷移合図を拾う
    LaunchedEffect(pendingPlayPageJump) {
        if (pendingPlayPageJump) {
            pendingPlayPageJump = false
            changePageWithTransition(1)
        }
    }

    // ランチャーのアートワークタップ等から開かれたら、再生中画面（ページ1）に戻す（M298）
    LaunchedEffect(openNowPlayingRequests) {
        if (openNowPlayingRequests > 0) changePageWithTransition(1)
    }

    // 曲タップ: 表示中の一覧をそのまま再生キューにして、タップした曲から再生する
    val onAppClick: (String, List<AppInfo>) -> Unit = { songUri, contextList ->
        coroutineScope.launch {
            // M610: タグ等の疑似項目は曲ではないので再生しない（タイトルにタグ名が入って止まる不具合）
            if (listOf("tag::", "cat::", "smart::", "meaning::", "color::", "quiz::", "rank::", "folder::").any { songUri.startsWith(it) }) {
                return@launch
            }
            if (songUri.startsWith("ext|")) {
                // 外部お気に入りの再生は FavoriteManager 側の集約関数で処理する（M253）
                handleExtFavoriteTap(songUri, music, context) { kind, q -> openExternalSearchForQuery(context, kind, q) }
                return@launch
            }
            val song = contextList.find { it.packageName == songUri }
                ?: allApps.find { it.packageName == songUri }
            if (song != null) {
                val queueApps = contextList.filter {
                    !it.packageName.startsWith("album::") && !it.packageName.startsWith("artist::") &&
                        !it.packageName.startsWith("tag::") && !it.packageName.startsWith("cat::") &&
                        !it.packageName.startsWith("smart::") &&
                        !it.packageName.startsWith("ext|") &&
                        // 苦手の曲は自動でキューに入れない（M435。タップした曲自身は自分で選んだので例外）
                        (!it.isNigate || it.packageName == songUri)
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

    // M504: ページ遷移パララックス（ヘッダーは円盤より小さく・遅れて動く）
    val headerParallaxX by animateFloatAsState(
        targetValue = if (isTransitioning) -26f * pageSwitchState.transitionDirection else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "HeaderParallaxX"
    )

    // M524: 背景パララックスのページ遷移ぶん（背景は一番奥なので、ヘッダーより小さく・もっと遅れて動く）
    // M528: 拡大による粗さが目立つため、動きも拡大も最低限に弱めた（少しだけ視差がかかる程度）
    val bgParallaxX by animateFloatAsState(
        targetValue = if (isTransitioning) -6f * pageSwitchState.transitionDirection else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "BgParallaxX"
    )

    val appDiscIconSize = repo.prefManager.getAppDiscIconSizeDp()
    val appDiscTextSize = repo.prefManager.getAppDiscTextSizeSp()
    val appDiscLetterSpacing = repo.prefManager.getAppDiscLetterSpacingSp()
    val appDiscStepAngle = repo.prefManager.getAppDiscStepAngle()


    // フォントのダウンロードと解決（M178 の Main 側処理を M198 で FontDownload 側のホルダーに集約）
    val fontFamilies = rememberAppFontFamilies(context, repo.prefManager, settings.fontChoice, settings.customFontPath, settings.useCustomFont, settings.lyricsPvFont)
    val currentFontFamily = fontFamilies.ui

    // 歌詞フォント（ブラウズ表示をルートBoxの外へ出すため、本体レベルで用意する）
    val lyricsFontFamily = fontFamilies.lyrics
    val lyricsEnFontFamily = fontFamilies.lyricsEn
    val lyricsBold = repo.prefManager.isLyricsBold()
    val lyricWeight = if (lyricsBold) FontWeight.Bold else FontWeight.Normal
    // 太字の適用範囲（ランチャーと同一仕様）: PVとホーム表示はホーム側、ブラウズと全画面はページ側
    val boldScope = repo.prefManager.getLyricsBoldScope()
    val homeLyricWeight = if (lyricsBold && boldScope != "pages") FontWeight.Bold else FontWeight.Normal
    val pagesLyricWeight = if (lyricsBold && boldScope != "home") FontWeight.Bold else FontWeight.Normal

    // 初回起動時の見た目選択（M516／M517）: 選ぶまで本体へ入らない。エリアごとに個別適用
    if (!settings.styleOnboardingDone) {
        FirstRunStylePickerScreen(
            accentColor = accentColor,
            fontFamily = currentFontFamily,
            onChosen = { lib, fld, setStyle, pop ->
                repo.prefManager.setUiStyleLibrary(lib)
                repo.prefManager.setUiStyleFolder(fld)
                repo.prefManager.setUiStyleSettings(setStyle)
                repo.prefManager.setUiStylePopup(pop)
                repo.prefManager.setStyleOnboardingDone(true)
                settings.uiStyleLibrary = lib
                settings.uiStyleFolder = fld
                settings.styleOnboardingDone = true
            }
        )
        return
    }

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
                            pageSwitchState.dialLastTouchMs = System.currentTimeMillis()
                        }
                        // M247: ページダイヤルのタッチ追跡（帯の中で始まった横スワイプだけを拾う）
                        pageSwitchState.handleDialEvent(event)
                    }
                }
            }
        ) {
        // M367: 標準ブラウズでもPVと同じく背景（アートワーク）を見せるため、背面ぼかしは廃止した
        // （暗さは歌詞側のベールと browseDim で従来どおり保つ）
        val browseBlurRadius by animateFloatAsState(
            targetValue = 0f,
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
            // 曲一覧・フォルダではハイライト中の曲の背景に切り替える（M218）
            val browseBgActive = (currentLauncherPage == 2 || currentLauncherPage == 3) && browseFocus.track != null && (browseFocus.artwork != null || (settings.bgMode == "youtube" && browseFocus.thumbnail != null))
            val browsePalette = if (browseBgActive) (if (settings.bgMode == "youtube") browseFocus.thumbnailPalette ?: browseFocus.palette else browseFocus.palette) else null
            // 背景の切り替わりはディゾルブ（クロスフェード）でつなぐ（M224）
            val playingArtNow = if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt
            val bgArtNow = if (browseBgActive) (if (settings.bgMode == "youtube") browseFocus.thumbnail ?: browseFocus.artwork else browseFocus.artwork) else if (useArtworkBg || settings.bgOverlay == "artwork" || settings.bgOverlay == "blur") (if (settings.bgMode == "youtube") paletteState.currentThumbnail ?: playingArtNow else playingArtNow) else null
            // 背景の切り取り範囲（曲ごと、M593）
            val bgCrop = if (browseBgActive) {
                browseFocus.track?.let { repo.prefManager.getBgCrop(it.label, it.artist) }
            } else {
                repo.prefManager.getBgCrop(musicPlayerManager.currentTitle, musicPlayerManager.currentArtist)
            }
            val bgColorNow = browsePalette?.background ?: paletteState.artworkBackground
            val bgAccentNow = browsePalette?.primary ?: effectiveAccent
            val bgSubNow = browsePalette?.secondary ?: effectiveSub
            val bgThirdNow = browsePalette?.third ?: effectiveThird
            BackgroundDissolveEffect(browseFocus.dissolve, bgArtNow, bgColorNow, bgAccentNow, bgSubNow, bgThirdNow)
            val dissolve = browseFocus.dissolve
            val bgStyle = when (settings.bgMode) { "artwork_blur" -> "blur"; "artwork", "youtube" -> "raw"; else -> "solid" }
            val bgStatic = isLyricsBrowsing || lyricsUi.pvFullscreen || !(musicPlayerManager.isPlaying || music.isPlaying)
            val bgPath = repo.prefManager.getPageWallpaperPath(currentLauncherPage) ?: settings.customBackgroundPath
            // M524: 背景パララックス（ページ遷移＋端末の傾き）。端が覗かないよう少し拡大し、
            // 傾きぶんは graphicsLayer 内で傾き状態を直接読む（再コンポーズなし）。
            // ディゾルブの2枚とも同じ変換で一緒に動かす。傾き値は円盤3D＋傾き連動がONのときだけ流れる
            val bgParallaxModifier = Modifier.graphicsLayer {
                translationX = (bgParallaxX - discTiltY.value * 0.3f) * density
                translationY = discTiltX.value * 0.25f * density
                scaleX = 1.06f
                scaleY = 1.06f
            }
            if (dissolve.hasPrev && dissolve.fade.value < 1f) {
                WallpaperBackground(
                    modifier = Modifier.zIndex(-2f).then(bgParallaxModifier),
                    customPath = bgPath,
                    updateKey = backgroundUpdateKey,
                    isHome = (currentLauncherPage == 1),
                    currentAlbumArt = dissolve.prevArt,
                    dynamicBackground = dissolve.prevBg,
                    artworkBackgroundStyle = bgStyle,
                    overlayMode = settings.bgOverlay,
                    liquidEnabled = settings.liquidBackground,
                    liquidAccent = dissolve.prevAccent,
                    liquidSub = dissolve.prevSub,
                    liquidThird = dissolve.prevThird,
                    staticMode = bgStatic,
                    liquidSpeed = settings.liquidSpeed,
                    liquidAlphaMul = settings.liquidAlpha,
                    wallpaperBlurDp = settings.wallpaperBlur,
                    cropFocusX = bgCrop?.focusX ?: 0f,
                    cropFocusY = bgCrop?.focusY ?: 0f,
                    cropZoom = bgCrop?.zoom ?: 1f,
                    cropFitWhole = bgCrop?.fitWhole ?: false
                )
            }
            WallpaperBackground(
                modifier = Modifier.zIndex(-2f).then(if (dissolve.hasPrev) Modifier.alpha(dissolve.fade.value) else Modifier).then(bgParallaxModifier),
                customPath = bgPath,
                updateKey = backgroundUpdateKey,
                isHome = (currentLauncherPage == 1),
                currentAlbumArt = if (dissolve.initialized) dissolve.displayedArt else bgArtNow,
                dynamicBackground = if (dissolve.initialized) dissolve.displayedBg else bgColorNow,
                artworkBackgroundStyle = bgStyle,
                overlayMode = settings.bgOverlay,
                liquidEnabled = settings.liquidBackground,
                liquidAccent = if (dissolve.initialized) dissolve.displayedAccent else bgAccentNow,
                liquidSub = if (dissolve.initialized) dissolve.displayedSub else bgSubNow,
                liquidThird = if (dissolve.initialized) dissolve.displayedThird else bgThirdNow,
                staticMode = bgStatic,
                liquidSpeed = settings.liquidSpeed,
                liquidAlphaMul = settings.liquidAlpha,
                wallpaperBlurDp = settings.wallpaperBlur,
                cropFocusX = bgCrop?.focusX ?: 0f,
                cropFocusY = bgCrop?.focusY ?: 0f,
                cropZoom = bgCrop?.zoom ?: 1f,
                cropFitWhole = bgCrop?.fitWhole ?: false
            )

            val pvPartsEntry = repo.prefManager.isPvPartsEntryEnabled()
            // 「暗」の暗転を画面全体へ回すための受け渡し状態（実体はホルダー側、M292）
            val pvDarkVeil = remember { PvDarkVeilState() }
            // 「暗」を含む歌詞行の暗転ベール（M476で背景の直上へ移動）: 背景だけを少し暗くし、
            // 歌詞・円盤・ヘッダーなど上に重なる要素の明るさは変えない
            if (pvDarkVeil.alpha > 0.001f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = pvDarkVeil.alpha)))
            }
            // ホームの歌詞表示（PV／取得中／見つからない／複数行）: M217 で HomeLyricsLayer へ分離
            HomeLyricsLayer(
                partsEntry = pvPartsEntry,
                lyricsPvMode = lyricsPvMode,
                showLyrics = lyricsUi.showLyrics,
                lyricsMasterEnabled = lyricsMasterEnabled,
                currentPage = currentLauncherPage,
                isLyricsBrowsing = isLyricsBrowsing,
                isRackShown = isRackShown,
                lyricsDisplayMode = settings.lyricsDisplayMode,
                lines = activeLyricsLines,
                positionMs = activePositionMs,
                isPlaying = if (isLocalPlayback) musicPlayerManager.isPlaying else music.isPlaying,
                lyricOffsetMs = activeOffsetMs,
                lyricsLoading = activeLyricsLoading,
                translations = activeTranslations,
                translationEnabled = translationEnabled,
                notFoundMsgVisible = lyricsUi.notFoundMsgVisible,
                lyricsBold = lyricsBold,
                boldScope = boldScope,
                fontFamily = lyricsFontFamily,
                enFontFamily = lyricsEnFontFamily,
                lyricWeight = homeLyricWeight,
                effectiveAccent = effectiveAccent,
                accentColor = accentColor,
                effectiveSub = effectiveSub,
                effectiveThird = effectiveThird,
                accentGlow = accentGlow,
                pvOffsetX = pvOffsetX,
                pvEffWidth = pvEffWidth,
                pvEffHeight = pvEffHeight,
                pvTopOffset = pvTopOffset,
                pvFontScale = settings.pvFontScale,
                pvTextColorMode = settings.pvTextColorMode,
                pvInterludeArt = settings.pvInterludeArt,
                disc3d = settings.disc3d,
                discTiltX = discTiltX,
                discTiltY = discTiltY,
                karaokeUnderlay = karaokeUnderlay,
                karaokeHalo = karaokeSettings.karaokeHalo,
                screenWidthDp = screenWidthDp,
                topPaddingDp = topPaddingDp,
                onSeek = { ms -> if (isLocalPlayback) musicPlayerManager.seekTo(ms) else music.seekTo(ms) },
                onNextTrack = {
                    if (isLocalPlayback) {
                        val qi = musicPlayerManager.currentQueueIndex
                        if (qi >= 0) musicPlayerManager.playAtQueuePosition(qi + 1)
                    }
                },
                darkVeil = pvDarkVeil,
                songTitle = activeTitle,
                songSubTitle = activeTitleEn,
                songArtist = activeArtist
            )

            // --- メインコンテンツ描画 (0: 設定, 1: ホーム, 2: アプリ一覧, 3: フォルダ) ---
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = transitionAlpha }
            ) {
                if (!(isLyricsBrowsing && browsePvMode)) {
                when (currentLauncherPage) {
                    0 -> {
                        // --- 0: 設定画面 ---
                        SettingsScreen(
                            repo = repo,
                            searchDestJumpKey = searchDestJumpKey,
                            onSearchDestJumpConsumed = { searchDestJumpKey = 0 },
                            pendingSettingsSearch = browseFocus.pendingSettingsSearch,
                            onPendingSettingsSearchConsumed = { browseFocus.pendingSettingsSearch = null },
                            onSearchInLibrary = { q ->
                                searchQuery = q
                                changePageWithTransition(2)
                            },
                            onExternalSearchForQuery = { k, q -> openExternalSearchForQuery(context, k, q) },
                            onBack = {
                                changePageWithTransition(1)
                            },
                            onChanged = {
                                settings.accentHex =  repo.prefManager.getAccentColorHex()
        settings.searchDestSel =  repo.prefManager.getSearchDestinations()
                                settings.customBackgroundPath =  repo.prefManager.getCustomBackgroundPath()
                                backgroundUpdateKey = System.currentTimeMillis()
                                settings.customFontPath =  repo.prefManager.getCustomFontPath()
                                settings.useCustomFont =  repo.prefManager.isUseCustomFont()
                                settings.fontChoice =  repo.prefManager.getFontChoice()
                                settings.liquidBackground =  repo.prefManager.isLiquidBackgroundEnabled()
                                settings.bgMode =  repo.prefManager.getBackgroundMode()
                                settings.bgOverlay =  repo.prefManager.getBackgroundOverlay()
                                settings.matchArtwork =  repo.prefManager.isMatchArtworkColor()
                                settings.matchWallpaper =  repo.prefManager.isMatchWallpaperColor()
                                settings.liquidSpeed =  repo.prefManager.getLiquidSpeed()
                                settings.liquidAlpha =  repo.prefManager.getLiquidAlpha()
                                settings.wallpaperBlur =  repo.prefManager.getWallpaperBlurDp()
                                settings.pvFontScale =  repo.prefManager.getPvFontScale()
                                pvTopOffset = repo.prefManager.getPvTopOffsetDp()
                                settings.pvTextColorMode =  repo.prefManager.getPvTextColor()
                                settings.pvInterludeArt =  repo.prefManager.isPvInterludeArtEnabled()
                                lyricsMasterEnabled = repo.prefManager.isLyricsEnabled()
                                settings.keepScreenOnPref =  repo.prefManager.isKeepScreenOn()
                                pageSwitchState.dialVisibility = repo.prefManager.getDialVisibility()
                                settings.pageTransitionSpeed =  repo.prefManager.getPageTransitionSpeed()
                                settings.dateDisplayMode =  repo.prefManager.getDateDisplayMode()
                                settings.clockSeconds =  repo.prefManager.isClockShowSeconds()
                                settings.clock12h =  repo.prefManager.isClock12h()
                                settings.clockBattery =  repo.prefManager.isClockShowBattery()
                                settings.dateWareki =  repo.prefManager.isDateWareki()
                                settings.clockOffsetX =  repo.prefManager.getClockOffsetXDp()
                                settings.clockOffsetY =  repo.prefManager.getClockOffsetYDp()
                                pvOffsetX = repo.prefManager.getPvOffsetXDp()
                            },
                            onAppsUpdated = {
                                refreshApps()
                            },
                            accentColor = accentColor,
                            disc3d = settings.disc3d,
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
                    artworkViewerOpenState = lyricsUi.artworkViewerOpenState,
                    onHeaderInfoClick = {
                        // 曲名タップは楽曲詳細ポップアップを開く（M466。旧: アーティスト情報）
                        val k = currentFavoriteKey
                        if (k != null) {
                            allApps.firstOrNull { it.filePath == k }?.let { app -> selectedAppForOption = app }
                        }
                    },
                    disc1CenterY = disc1CenterY,
                    disc1RadiusDp = disc1RadiusDp,
                    disc2CenterY = disc2CenterY,
                    disc2RadiusDp = disc2RadiusDp,
                    disc3d = settings.disc3d,
                    discTiltX = discTiltX,
                    discTiltY = discTiltY,
                    homeLyricWeight = homeLyricWeight,
                    isLocalPlayback = isLocalPlayback,
                    isLyricsBrowsing = isLyricsBrowsing,
                    hideDiscs = isLyricsBrowsing && !browsePvMode,
                    isRackShownState = isRackShownState,
                    lyricsDisplayMode = settings.lyricsDisplayMode,
                    lyricsEnFontFamily = lyricsEnFontFamily,
                    lyricsFontFamily = lyricsFontFamily,
                    lyricsNotFound = lyricsUi.lyricsNotFound,
                    music = music,
                    musicPlayerManager = musicPlayerManager,
                    notFoundMsgVisible = lyricsUi.notFoundMsgVisible,
                    pvFullscreen = lyricsUi.pvFullscreen,
                    repo = repo,
                    screenHeightDp = screenHeightDp,
                    screenWidthDp = screenWidthDp,
                    showLyrics = lyricsUi.showLyrics,
                    subColor = subColor,
                    thirdColor = thirdColor,
                    topPaddingDp = topPaddingDp,
                    translationEnabled = translationEnabled,
                    changePageWithTransition = ::changePageWithTransition,
                    isTransitioning = isTransitioning,
                    pageTransitionDirection = pageSwitchState.transitionDirection,
                    bandwidthExtEnabled = aq.bandwidthExtEnabled,
                    onLyricsButtonTap = {
                        val lines = activeLyricsLines
                        if (lines == null) {
                            // 歌詞が取得できていないときは「歌詞なし」ページを開く（再検索ボタン付き）
                            lyricsUi.lyricsBrowseStartIndex =  0
                            isLyricsBrowsing = true
                        } else {
                            lyricsUi.lyricsBrowseStartIndex =  lines.indexOfLast {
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
                        lyricsUi.showLyrics =  true
                    },
                    effectsActive = !repo.prefManager.isBitPerfectEnabled() && (repo.prefManager.isNormalizeEnabled() || repo.prefManager.isCompressorEnabled() || repo.prefManager.isEnhancerEnabled() || repo.prefManager.isBandwidthExtensionEnabled() || repo.prefManager.isSurroundEnabled() || repo.prefManager.isAnalogAmpEnabled() || repo.prefManager.isCassetteModeEnabled() || repo.prefManager.isVinylNoiseEnabled() || repo.prefManager.isPitch432Enabled() || repo.prefManager.isVocalCancelEnabled()),
                    onAudioQualityClick = { audioQualityInitialCategory = 0; showAudioQualityDialog = true },

                    isFavorite = isCurrentFavorite,
                    onFavoriteClick = { toggleFavorite() },
                    onSearchClick = { changePageWithTransition(2); searchPanelOpen = true },
                    onPlaybackFeedback = { kind -> centerBursts.playback = kind to (centerBursts.playback.second + 1) },
                    onEnterLayoutEdit = {
                        if (!layoutEditMode && !isLyricsBrowsing) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            layoutEditMode = true
                        }
                    }
                )
                2 -> {
                    // --- 2: アプリ一覧画面 ---
                    if (settings.uiStyleLibrary == "list") {
                        IndexListColumn(
                            chars = indexItems,
                            selectedIndex = indexSelected,
                            accentColor = accentColor,
                            onSelect = { indexSelected = it },
                            modifier = Modifier.padding(start = 16.dp, top = headerTopDp + 130.dp, bottom = 148.dp).width(160.dp).fillMaxHeight()
                        )
                    } else {
                    DiscWheel(
                        entries = indexEntries,
                        side = DiscSide.LEFT,
                        accentColor = accentColor,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (settings.disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 40f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                        state = indexDiscState,
                        tiltX = discTiltX,
                        tiltY = discTiltY,
                        tiltBaseX = 40f,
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
                    }

                                        val displayedAppsBase = remember(searchQuery, allApps, isHideMode, librarySortState.mode, selectedAlbumFilter, selectedArtistFilter, librarySortState.albumByTitle, yomiVersion, playCounts, lastPlayedMap, browseFocus.artistInfoVersion) {
                                            computeDisplayedAppsBase(searchQuery, allApps, isHideMode, librarySortState.mode, selectedAlbumFilter, selectedArtistFilter, playCounts, lastPlayedMap, repo.prefManager, librarySortState.albumByTitle, context)
                                        }

                    val displayedApps = remember(displayedAppsBase, librarySortState.descending, selectedAlbumFilter, librarySortState.albumByTitle) {
                        // M242: トラック順のときだけ反転しない（曲順そのまま）。曲名モードでは他の並びと同じく反転できる
                        if (librarySortState.descending && (selectedAlbumFilter == null || librarySortState.albumByTitle)) displayedAppsBase.reversed() else displayedAppsBase
                    }
                    val trackDiscItems = remember(displayedApps, usageIndexActive, recentIndexActive, addedIndexActive, usageTierOf, recentIndexData, addedIndexData, selectedAlbumFilter, librarySortState.albumByTitle) { buildDiscItems(displayedApps, selectedAlbumFilter == null || librarySortState.albumByTitle, groupOf = indexGroupOf) }
                    // ハイライト中の曲を背景・ヘッダー連動用に報告する（M218。選択位置は DiscCarousel と同じ式で回転角から算出）
                    LaunchedEffect(trackDiscItems, isHideMode, searchQuery, librarySortState.mode) {
                        val loopableNow = !isHideMode && searchQuery.isBlank() && (librarySortState.mode == "title" || librarySortState.mode == "usage" || librarySortState.mode == "recent" || librarySortState.mode == "added" || (librarySortState.mode == "artist" && selectedArtistFilter == null) || (librarySortState.mode == "album" && selectedAlbumFilter == null))
                        var revertJob: kotlinx.coroutines.Job? = null
                        var lastRot = Float.NaN
                        var lastSampleMs = 0L
                        var fastScroll = false
                        snapshotFlow { trackDiscState.rotationAnim.value to trackDiscState.isScrolling }.collect { (rot, scrolling) ->
                            if (settings.uiStyleLibrary == "list") return@collect
                            // 速いスクロール中はヘッダー・背景を更新しない（M224。遅い時は随時、止まったら必ず追従）
                            val nowMs = System.currentTimeMillis()
                            if (lastRot.isNaN()) {
                                lastRot = rot
                                lastSampleMs = nowMs
                            } else if (nowMs - lastSampleMs >= 40L) {
                                fastScroll = kotlin.math.abs(rot - lastRot) / (nowMs - lastSampleMs).toFloat() * 1000f > 300f
                                lastRot = rot
                                lastSampleMs = nowMs
                            }
                            if (!scrolling) fastScroll = false
                            if (fastScroll) revertJob?.cancel()
                            val count = trackDiscItems.size
                            if (count > 0 && !fastScroll) {
                                val rawIdx = (-rot / trackDiscState.stepAngle).roundToInt()
                                val idx = if (loopableNow) ((rawIdx % count) + count) % count else rawIdx.coerceIn(0, count - 1)
                                val app = (trackDiscItems.getOrNull(idx) as? DiscItem.AppEntry)?.app
                                val isTrack = app != null && !app.packageName.startsWith("album::") && !app.packageName.startsWith("artist::")
                                val infoSubject = when {
                                    app == null -> null
                                    app.packageName.startsWith("artist::") -> InfoSubject.Artist(app.packageName.removePrefix("artist::"))
                                    app.packageName.startsWith("album::") -> InfoSubject.Album(app.packageName.removePrefix("album::"), app.artist)
                                    else -> null
                                }
                                if (isTrack) {
                                    revertJob?.cancel()
                                    browseFocus.infoSubject = null
                                    browseFocus.infoPopupOpen = false
                                    if (browseFocus.track != app) browseFocus.track = app
                                } else if (infoSubject != null) {
                                    // アーティスト／アルバムに止まったら、その情報を表示する（M289。再生中の曲へは戻さない）
                                    revertJob?.cancel()
                                    browseFocus.infoSubject = infoSubject
                                    if (browseFocus.track != app) browseFocus.track = app
                                } else if (browseFocus.track != null && revertJob?.isActive != true) {
                                    // 曲でない項目（索引など）に止まったら、少し待って再生中の曲へ戻す（M223）
                                    revertJob = launch {
                                        delay(300)
                                        browseFocus.track = null
                                        browseFocus.infoSubject = null
                                        browseFocus.infoPopupOpen = false
                                    }
                                }
                            }
                        }
                    }
                    LaunchedEffect(selectedIndexChar) {
                        if (!selectedIndexChar.isNullOrEmpty() && trackDiscItems.isNotEmpty() && (selectedAlbumFilter == null || librarySortState.albumByTitle)) {
                            val targetIndex = trackDiscItems.indexOfFirst { item ->
                                when (item) {
                                    is DiscItem.IndexEntry -> item.char.equals(selectedIndexChar, ignoreCase = true)
                                    is DiscItem.AppEntry -> (indexGroupOf(item.app) == selectedIndexChar) || (item.app.initialJapanese == selectedIndexChar)
                                }
                            }
                            if (targetIndex != -1) {
                                val rawTarget = -targetIndex * appDiscStepAngle
                                val loopable = !isHideMode && searchQuery.isBlank() && (librarySortState.mode == "title" || librarySortState.mode == "usage" || librarySortState.mode == "recent" || librarySortState.mode == "added" || (librarySortState.mode == "artist" && selectedArtistFilter == null) || (librarySortState.mode == "album" && selectedAlbumFilter == null))
                                val targetAngle = if (loopable) rawTarget else rawTarget.coerceIn(-((trackDiscItems.size - 1) * appDiscStepAngle).coerceAtLeast(0f), 0f)
                                snapDiscTo(coroutineScope, trackDiscState, targetAngle)
                            }
                        }
                    }
                    // 絞り込みを閉じたら、元いたアーティスト／アルバム項目の位置へ戻る（M341）
                    LaunchedEffect(trackDiscItems, selectedArtistFilter, selectedAlbumFilter) {
                        val targetPkg = librarySortState.pendingDiscRestore ?: return@LaunchedEffect
                        if (trackDiscItems.isEmpty()) return@LaunchedEffect
                        val targetIndex = trackDiscItems.indexOfFirst { (it as? DiscItem.AppEntry)?.app?.packageName == targetPkg }
                        librarySortState.pendingDiscRestore = null
                        if (targetIndex >= 0) {
                            val rawTarget = -targetIndex * appDiscStepAngle
                            val loopable = !isHideMode && searchQuery.isBlank() && (librarySortState.mode == "title" || librarySortState.mode == "usage" || librarySortState.mode == "recent" || librarySortState.mode == "added" || (librarySortState.mode == "artist" && selectedArtistFilter == null) || (librarySortState.mode == "album" && selectedAlbumFilter == null))
                            val targetAngle = if (loopable) rawTarget else rawTarget.coerceIn(-((trackDiscItems.size - 1) * appDiscStepAngle).coerceAtLeast(0f), 0f)
                            snapDiscTo(coroutineScope, trackDiscState, targetAngle)
                        } else {
                            snapDiscTo(coroutineScope, trackDiscState, 0f)
                        }
                    }
                    // 検索で1件も見つからない時は、右円の位置にメッセージと閉じるボタンを出す（M307）
                    if (searchQuery.isNotBlank() && trackDiscItems.isEmpty() && !isHideMode) {
                        Box(modifier = Modifier.fillMaxSize().zIndex(5f)) {
                            Column(
                                modifier = Modifier
                                    .offset(x = (animatedDisc2CenterX - disc2RadiusDp - 196).dp, y = (disc2CenterY - 44).dp)
                                    .width(196.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "見つかりませんでした",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accentColor.copy(alpha = 0.16f))
                                        .border(1.dp, accentColor, RoundedCornerShape(10.dp))
                                        .pressScale()
                                        .clickable {
                                            searchQuery = ""
                                            searchPanelOpen = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    LucideIcon(icon = LucideX, size = 15.dp, color = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("検索結果を閉じる", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    if (settings.uiStyleLibrary == "list") {
                        TrackListColumn(
                            items = trackDiscItems,
                            jumpChar = selectedIndexChar,
                            jumpEnabled = selectedAlbumFilter == null || librarySortState.albumByTitle,
                            groupOf = indexGroupOf,
                            playingKey = musicPlayerManager.currentSongUri,
                            accentColor = accentColor,
                            onItemClick = { app ->
                                if (app.packageName.startsWith("album::")) {
                                    selectedAlbumFilter = app.packageName.removePrefix("album::")
                                } else if (app.packageName.startsWith("artist::")) {
                                    selectedArtistFilter = app.packageName.removePrefix("artist::")
                                } else if (searchQuery.isNotBlank() && !isHideMode) {
                                    onAppClick(app.packageName, allApps.filter { !it.isHidden })
                                } else {
                                    onAppClick(app.packageName, displayedApps)
                                }
                            },
                            onItemLongClick = { app ->
                                if (app.packageName.startsWith("album::") || app.packageName.startsWith("artist::")) {
                                    yomiEditState.startLongPress(allApps, repo.prefManager.getYomiMap(), repo.prefManager.getEstimatedYomiKeys(), app)
                                } else {
                                    selectedAppForOption = app
                                }
                            },
                            // M535: リスト真ん中の項目をフォーカス対象にしてヘッダー・背景を追従させる
                            onCenterItemChange = { app ->
                                when {
                                    app == null -> Unit
                                    app.packageName.startsWith("artist::") -> {
                                        browseFocus.infoSubject = InfoSubject.Artist(app.packageName.removePrefix("artist::"))
                                        if (browseFocus.track != app) browseFocus.track = app
                                    }
                                    app.packageName.startsWith("album::") -> {
                                        browseFocus.infoSubject = InfoSubject.Album(app.packageName.removePrefix("album::"), app.artist)
                                        if (browseFocus.track != app) browseFocus.track = app
                                    }
                                    else -> {
                                        browseFocus.infoSubject = null
                                        browseFocus.infoPopupOpen = false
                                        if (browseFocus.track != app) browseFocus.track = app
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize().padding(start = 188.dp, top = headerTopDp + 130.dp, end = 10.dp, bottom = 148.dp)
                        )
                    } else {
                    DiscCarousel(
                        itemCount = trackDiscItems.size,
                        modifier = Modifier.fillMaxSize()
                            .graphicsLayer {
                                if (settings.disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 40f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                        discCenterXDp = animatedDisc2CenterX,
                        discCenterYDp = disc2CenterY,
                        discRadiusDp = disc2RadiusDp,
                        stepAngle = appDiscStepAngle,
                        isRightDisc = true,
                        isLoopable = (!isHideMode && searchQuery.isBlank() && (librarySortState.mode == "title" || librarySortState.mode == "usage" || librarySortState.mode == "recent" || librarySortState.mode == "added" || (librarySortState.mode == "artist" && selectedArtistFilter == null) || (librarySortState.mode == "album" && selectedAlbumFilter == null))),
                        fadeLabelsOnScroll = false,
                        state = trackDiscState,
                        onHoldingChanged = { isHoldingRight = it },
                        tiltX = discTiltX,
                        tiltY = discTiltY,
                        tiltBaseX = 40f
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
                                iconTilt3d = settings.disc3d,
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
                                        yomiEditState.startLongPress(allApps, repo.prefManager.getYomiMap(), repo.prefManager.getEstimatedYomiKeys(), app)
                                    } else {
                                        selectedAppForOption = app
                                    }
                                }
                            )
                        }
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
                                if (settings.disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 40f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                        state = indexDiscState,
                        tiltX = discTiltX,
                        tiltY = discTiltY,
                        tiltBaseX = 40f,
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
                        if (settings.uiStyleFolder == "list") {
                            FolderListColumn(
                                entries = folderEntries,
                                selectedIndex = folderSelectedIndex,
                                accentColor = accentColor,
                                onSelect = { folderSelectedIndex = it },
                                modifier = Modifier.padding(start = 16.dp, top = headerTopDp + 130.dp, bottom = 148.dp).width(160.dp).fillMaxHeight()
                            )
                        } else {
                        DiscWheel(
                            entries = folderEntries,
                            iconSizeDp = appDiscIconSize,
                            side = DiscSide.LEFT,
                            accentColor = accentColor,
                            modifier = Modifier.fillMaxSize()
                            .graphicsLayer {
                                if (settings.disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 40f + discTiltX.value
                                    rotationY = discTiltY.value
                                    cameraDistance = 6.5f * density
                                }
                            },
                            state = folderDiscState,
                            tiltX = discTiltX,
                            tiltY = discTiltY,
                            tiltBaseX = 40f,
                            gesturesEnabled = false,
                            holdExpand = true,
                            holdActive = isHoldingFolderWheel,
                            focusedLabelOnly = true,
                            fadeLabelsOnScroll = false,
                            accentSelectedLabel = true,
                            verticalRestLabel = true,
                            textSizeSp = appDiscTextSize,
                            letterSpacingSp = appDiscLetterSpacing,
                            stepAngle = folderStepAngle,
                            discCenterXDp = animatedDisc1CenterX,
                            discCenterYDp = disc1CenterY,
                            contentKey = folderNavPath.joinToString("/") + "|" + (rankingArtist ?: ""),
                            onFocusChange = { folderSelectedIndex = it },
                        )
                        }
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
                    val autoFolderContent = rememberAutoFolderContent(
                        selectedNavId = selectedNavId,
                        isEditingFolder = isEditingFolder,
                        allApps = allApps,
                        trackPlayStats = trackPlayStats,
                        lyricsPresence = lyricsPresence,
                        favoritePaths = favoriteManager.paths,
                        foldersMap = foldersMap,
                        folderPackages = folderPackages,
                        rankingArtist = rankingArtist,
                        favoriteOrder = repo.prefManager.getFavoritePathsOrder(),
                        yomiMap = repo.prefManager.getYomiMap(),
                        estimatedYomiKeys = repo.prefManager.getEstimatedYomiKeys()
                    )
                    val rankingTracks = autoFolderContent.rankingTracks
                    val rankingRanks = autoFolderContent.rankingRanks
                    val rankingArtists = autoFolderContent.rankingArtists
                    val discApps = autoFolderContent.discApps

                    val folderDiscItems = remember(discApps, isEditingFolder, rankingRanks, selectedNavId) {
                        buildDiscItems(
                            discApps, isEditingFolder,
                            ranks = if (selectedNavId == "rank::title") rankingRanks else emptyMap(),
                            groupOf = { it.initialJapanese.ifBlank { "＃" } }
                        )
                    }
                    // ハイライト中の曲を背景・ヘッダー連動用に報告する（M218。疑似エントリは filePath が空なので対象外。
                    // ただし外部お気に入りは packageName が "ext|" で始まる実曲なので対象に含める = M273）
                    LaunchedEffect(folderDiscItems) {
                        var revertJob: kotlinx.coroutines.Job? = null
                        var lastRot = Float.NaN
                        var lastSampleMs = 0L
                        var fastScroll = false
                        snapshotFlow { folderAppDiscState.rotationAnim.value to folderAppDiscState.isScrolling }.collect { (rot, scrolling) ->
                            if (settings.uiStyleFolder == "list" && !isEditingFolder) return@collect
                            // 速いスクロール中はヘッダー・背景を更新しない（M224。遅い時は随時、止まったら必ず追従）
                            val nowMs = System.currentTimeMillis()
                            if (lastRot.isNaN()) {
                                lastRot = rot
                                lastSampleMs = nowMs
                            } else if (nowMs - lastSampleMs >= 40L) {
                                fastScroll = kotlin.math.abs(rot - lastRot) / (nowMs - lastSampleMs).toFloat() * 1000f > 300f
                                lastRot = rot
                                lastSampleMs = nowMs
                            }
                            if (!scrolling) fastScroll = false
                            if (fastScroll) revertJob?.cancel()
                            val count = folderDiscItems.size
                            if (count > 0 && !fastScroll) {
                                val idx = (-rot / folderAppDiscState.stepAngle).roundToInt().coerceIn(0, count - 1)
                                val app = (folderDiscItems.getOrNull(idx) as? DiscItem.AppEntry)?.app
                                val folderInfoSubject = when {
                                    app == null -> null
                                    app.packageName.startsWith("artist::") -> InfoSubject.Artist(app.packageName.removePrefix("artist::"))
                                    app.packageName.startsWith("album::") -> InfoSubject.Album(app.packageName.removePrefix("album::"), app.artist)
                                    else -> null
                                }
                                if (folderInfoSubject != null) {
                                    // アーティスト／アルバムに止まったら、その情報を表示する（M289）
                                    revertJob?.cancel()
                                    browseFocus.infoSubject = folderInfoSubject
                                    if (browseFocus.track?.packageName != app?.packageName) browseFocus.track = app
                                } else if (app != null && (app.filePath.isNotBlank() || app.packageName.startsWith("ext|"))) {
                                    revertJob?.cancel()
                                    browseFocus.infoSubject = null
                                    browseFocus.infoPopupOpen = false
                                    if (browseFocus.track?.packageName != app.packageName) browseFocus.track = app
                                } else if (browseFocus.track != null && revertJob?.isActive != true) {
                                    // フォルダ等の曲でない項目に止まったら、少し待って再生中の曲へ戻す（M223）
                                    revertJob = launch {
                                        delay(300)
                                        browseFocus.track = null
                                        browseFocus.infoSubject = null
                                        browseFocus.infoPopupOpen = false
                                    }
                                }
                            }
                        }
                    }
                    LaunchedEffect(selectedIndexChar, isEditingFolder) {
                        val char = if (isEditingFolder) selectedIndexChar else null
                        if (!char.isNullOrEmpty() && folderDiscItems.isNotEmpty()) {
                            val targetIndex = folderDiscItems.indexOfFirst { item ->
                                when (item) {
                                    is DiscItem.IndexEntry -> item.char.equals(char, ignoreCase = true)
                                    is DiscItem.AppEntry -> (item.app.initialJapanese == char)
                                }
                            }
                            if (targetIndex != -1) {
                                val targetAngle = (-targetIndex * appDiscStepAngle).coerceIn(-((folderDiscItems.size - 1) * appDiscStepAngle).coerceAtLeast(0f), 0f)
                                snapDiscTo(coroutineScope, folderAppDiscState, targetAngle)
                            }
                        }
                    }

                    // フォルダ右側の項目タップの決定動作（M518で DiscAppItem から抽出。円盤とリストで共用）
                    val folderActivate: (AppInfo) -> Unit = { app ->
                        when {
                        // 右円の疑似エントリは階層移動に使う（M169b）
                        app.packageName == "rank::title" || app.packageName == "rank::artist" -> {
                            folderNavPath = listOf("ranking")
                            folderPendingFocusId = app.packageName
                        }
                        app.packageName.startsWith("smart::") -> {
                            folderNavPath = listOf("recommend")
                            folderPendingFocusId = app.packageName
                        }
                        // M646: おすすめ内の意味マップ等は右円タップでも開く
                        app.packageName == "cat::meaning" -> folderNavPath = listOf("meaning")
                        app.packageName == "cat::color" -> folderNavPath = listOf("color")
                        app.packageName == "cat::quiz" -> folderNavPath = listOf("quiz")
                        app.packageName == "NEW_FOLDER" -> {
                            // 新規作成は階層移動せず、作成ポップアップを開く（M274）
                            folderEdit.showNewFolderDialog =  true
                        }
                        app.packageName.startsWith("folder::") -> {
                            // フォルダの中から子フォルダを開くときは階層を1段深くする（入れ子、M274）
                            val parentId = selectedFolderId?.takeIf { it != "NEW_FOLDER" }
                            folderNavPath = if (parentId != null) {
                                folderNavPath + "folder::$parentId"
                            } else {
                                listOf("myplaylists")
                            }
                            folderPendingFocusId = app.packageName
                        }
                        app.packageName.startsWith("artist::") -> {
                            if (selectedNavId == "smart::favorites") {
                                // お気に入りのアーティストはライブラリのアーティスト絞り込みへ（M290）
                                selectedArtistFilter = app.packageName.removePrefix("artist::")
                                changePageWithTransition(2)
                            } else if (selectedNavId == "smart::noruby") {
                                // 読み仮名なしフォルダではタップで読み仮名登録を開く（M231。M403で連続登録に）
                                yomiEditState.start(folderDiscItems.mapNotNull { (it as? DiscItem.AppEntry)?.app }, app)
                            } else if (selectedNavId == "rank::artist") {
                                val name = app.packageName.removePrefix("artist::")
                                rankingArtist = if (rankingArtist == name) null else name
                            }
                        }
                        app.packageName.startsWith("album::") -> {
                            if (selectedNavId == "smart::favorites") {
                                // お気に入りのアルバムはライブラリのアルバム絞り込みへ（M290）
                                selectedAlbumFilter = app.packageName.removePrefix("album::")
                                changePageWithTransition(2)
                            } else if (selectedNavId == "smart::noruby") {
                                yomiEditState.start(folderDiscItems.mapNotNull { (it as? DiscItem.AppEntry)?.app }, app)
                            }
                        }
                        selectedNavId == "smart::noruby" -> {
                            // 読み仮名なしフォルダでは曲タップでも読み仮名登録を開く（M403）
                            yomiEditState.start(folderDiscItems.mapNotNull { (it as? DiscItem.AppEntry)?.app }, app)
                        }
                        selectedNavId == "smart::favorites" && !app.packageName.startsWith("ext|") -> {
                            // お気に入りからの再生は範囲ポップアップを出す（M435）
                            favoritePlayState.open(app, discApps)
                        }
                        else -> onAppClick(app.packageName, discApps)
                    }
                    }
                    if (settings.uiStyleFolder == "list" && !isEditingFolder) {
                        TrackListColumn(
                            items = folderDiscItems,
                            jumpChar = null,
                            jumpEnabled = false,
                            groupOf = { it.initialJapanese.ifBlank { "＃" } },
                            playingKey = musicPlayerManager.currentSongUri,
                            accentColor = accentColor,
                            onItemClick = { app -> folderActivate(app) },
                            onItemLongClick = { app ->
                                if (selectedNavId == "smart::noruby") {
                                    yomiEditState.start(folderDiscItems.mapNotNull { (it as? DiscItem.AppEntry)?.app }, app)
                                } else {
                                    selectedAppForOption = app
                                }
                            },
                            // M535: リスト真ん中の項目をフォーカス対象にしてヘッダー・背景を追従させる
                            onCenterItemChange = { app ->
                                when {
                                    app == null -> Unit
                                    app.packageName.startsWith("artist::") -> {
                                        browseFocus.infoSubject = InfoSubject.Artist(app.packageName.removePrefix("artist::"))
                                        if (browseFocus.track?.packageName != app.packageName) browseFocus.track = app
                                    }
                                    app.packageName.startsWith("album::") -> {
                                        browseFocus.infoSubject = InfoSubject.Album(app.packageName.removePrefix("album::"), app.artist)
                                        if (browseFocus.track?.packageName != app.packageName) browseFocus.track = app
                                    }
                                    app.filePath.isNotBlank() || app.packageName.startsWith("ext|") -> {
                                        browseFocus.infoSubject = null
                                        browseFocus.infoPopupOpen = false
                                        if (browseFocus.track?.packageName != app.packageName) browseFocus.track = app
                                    }
                                    else -> Unit
                                }
                            },
                            modifier = Modifier.fillMaxSize().padding(start = 188.dp, top = headerTopDp + 130.dp, end = 10.dp, bottom = 148.dp)
                        )
                    } else {
                    DiscCarousel(
                        itemCount = folderDiscItems.size,
                        modifier = Modifier.fillMaxSize()
                            .graphicsLayer {
                                if (settings.disc3d) {
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    rotationX = 40f + discTiltX.value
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
                        contentKey = "f|" + folderNavPath.joinToString("/") + "|" + (selectedNavId ?: "") + "|" + (rankingArtist ?: ""),
                        onHoldingChanged = { isHoldingRight = it },
                        tiltX = discTiltX,
                        tiltY = discTiltY,
                        tiltBaseX = 40f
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
                                iconTilt3d = settings.disc3d,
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
                                        } else {
                                            folderActivate(app)
                                        }
                                    } else {
                                        folderAppDiscState.animateToIndex(index)
                                    }
                                },
                                onLongClick = { app ->
                                    if (!isEditingFolder) {
                                        if (selectedNavId == "smart::noruby") {
                                            // 読み仮名なしフォルダでは長押しでもタップと同じ連続登録を開く（M433）
                                            yomiEditState.start(folderDiscItems.mapNotNull { (it as? DiscItem.AppEntry)?.app }, app)
                                        } else {
                                            selectedAppForOption = app
                                        }
                                    }
                                }
                            )
                        }
                    }
                    }
                }
            }
                }
        }


        // バックグラウンド処理中サイン（M173、M283でラベル追加）: 全ページ共通で画面上部中央に小さく出す
        if (launchBooster.busyCount > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = insets.calculateTopPadding() + 6.dp + if (CacheWarmupManager.statusText != null) 29.dp else 0.dp)
                    .zIndex(300f),
                contentAlignment = Alignment.TopCenter
            ) {
                // 表示は共通ピルに統一（M389: 差分更新の表示と同じ部品・見た目・フォント）
                TopLoadingPill(launchBooster.busyLabel)
            }
        }

        // お気に入りのバーストアニメーション（M171、タッチは透過）
        FavoriteBurstOverlay(trigger = centerBursts.favTrigger, favorited = centerBursts.favorited)
        // 再生操作のフィードバック（M208、共通部品 CenterBurstOverlay）: 白アイコンを中央に出す
        CenterBurstOverlay(
            trigger = centerBursts.playback.second,
            icon = when (centerBursts.playback.first) {
                "pause" -> LucidePause
                "next" -> LucideSkipForward
                "prev" -> LucideSkipBack
                else -> LucidePlay
            },
            // M436: ソート変更と同じく、アイコンの下に文字を出す
            label = when (centerBursts.playback.first) {
                "pause" -> "一時停止"
                "next" -> "次の曲"
                "prev" -> "前の曲"
                else -> "再生"
            },
            color = Color.White
        )
        // ソート変更のフィードバック（M375）: アイコン＋現在の並び順を中央にポンと出す
        CenterBurstOverlay(
            trigger = centerBursts.sort.second,
            icon = when (centerBursts.sort.first) {
                "mode:artist" -> LucideMic
                "mode:album" -> LucideDisc
                "mode:albumTrack" -> LucideListOrdered
                "mode:usage" -> LucidePlay
                "mode:recent" -> LucideTimer
                "mode:added" -> LucideCalendar
                "dir:desc" -> LucideArrowDown
                "dir:asc" -> LucideArrowUp
                else -> LucideListMusic
            },
            label = when (centerBursts.sort.first) {
                "mode:artist" -> "アーティスト"
                "mode:album" -> "アルバム"
                "mode:albumTrack" -> "トラック順"
                "mode:albumTitle" -> "曲名"
                "mode:usage" -> "再生数順"
                "mode:recent" -> "最近再生順"
                "mode:added" -> "追加日"
                "dir:desc" -> "降順"
                "dir:asc" -> "昇順"
                else -> "曲名"
            },
            color = Color.White
        )

        // 音楽アプリのホームに時計は置かない（2026-12-01 削除決定。時計はランチャー側の役割）

        // --- レイアウト編集モードのUI（ランチャーの LayoutParts を移植） ---
        BackHandler(enabled = layoutEditMode) { layoutEditMode = false }
        LayoutEditHandles(
            repo = repo, accentColor = accentColor, layoutEditMode = layoutEditMode, currentPage = currentLauncherPage,
            topPaddingDp = topPaddingDp, headerTopDp = headerTopDp, screenWidthDp = screenWidthDp,
            pvOffset = rememberUpdatedState(pvOffsetX), onPvOffsetChange = { pvOffsetX = it },
            pvTop = rememberUpdatedState(pvTopOffset), onPvTopChange = { pvTopOffset = it },
            pvWidth = rememberUpdatedState(settings.pvWidthDp), onPvWidthChange = { settings.pvWidthDp =  it },
            pvHeight = rememberUpdatedState(settings.pvHeightDp), onPvHeightChange = { settings.pvHeightDp =  it },
            pvEffWidth = pvEffWidth, pvEffHeight = pvEffHeight,
            disc1CenterX = animatedDisc1CenterX, disc1CenterY = disc1CenterY, disc2CenterX = disc2CenterX, disc2CenterY = disc2CenterY,
            discOffsetY = rememberUpdatedState(discOffsetY), onDiscOffsetYChange = { discOffsetY = it },
            animatedDisc1CenterX = animatedDisc1CenterX, disc1RadiusDp = disc1RadiusDp, lyricsDiscDrop = pvDiscShiftY,
            tonearmScale = rememberUpdatedState(settings.tonearmScale), onTonearmScaleChange = { settings.tonearmScale =  it },
            headerOffsetY = rememberUpdatedState(settings.headerOffsetY), onHeaderOffsetYChange = { settings.headerOffsetY =  it }
        )


        // レイアウト編集モード: 完了ボタンとヒント（全ページ共通）
        LayoutEditFinishBar(
            accentColor = accentColor, topPaddingDp = topPaddingDp, currentPage = currentLauncherPage,
            layoutEditMode = layoutEditMode, onFinish = { layoutEditMode = false }
        )

        // --- 画面下部 ページ切り替え（M216 で PageSwitchLayer へ分離） ---
        PageSwitchLayer(
            state = pageSwitchState,
            currentPage = currentLauncherPage,
            isRackShown = isRackShown,
            isLyricsBrowsing = isLyricsBrowsing,
            pvFullscreen = lyricsUi.pvFullscreen,
            pageSwitchStyle = repo.prefManager.getPageSwitchStyle(),
            accentColor = accentColor,
            accentGlow = accentGlow,
            bottomPaddingDp = bottomPaddingDp,
            disc3d = settings.disc3d,
            discTiltX = discTiltX,
            discTiltY = discTiltY,
            onPageSelected = { stop -> changePageWithTransition(stop) }
        )

        // 歌詞フルスクリーン（横画面）: PVモードならPVだけ、1行/複数行モードなら曲名・アーティストと一緒に歌詞を表示
        if (lyricsUi.pvFullscreen && currentLauncherPage == 1) {
            LyricsFullscreenOverlay(
                lines = activeLyricsLines,
                positionMs = activePositionMs,
                lyricOffsetMs = activeOffsetMs,
                displayMode = settings.lyricsDisplayMode,
                bold = lyricsBold && boldScope != "home",
                fontFamily = lyricsFontFamily,
                enFontFamily = lyricsEnFontFamily,
                partsEntry = pvPartsEntry,
                pvTilt3d = settings.disc3d,
                lyricWeight = pagesLyricWeight,
                accentColor = accentColor,
                subColor = effectiveSub,
                thirdColor = effectiveThird,
                karaokeUnderlay = karaokeUnderlay,
                underlayHaloDp = karaokeSettings.karaokeHalo,
                artwork = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art,
                artworkBackground = paletteState.artworkBackground,
                liquidEnabled = settings.liquidBackground,
                title = activeTitle,
                artist = activeArtist,
                album = activeAlbum,
                subTitle = activeTitleEn,
                isPlaying = if (isLocalPlayback) musicPlayerManager.isPlaying else music.isPlaying,
                onClose = { lyricsUi.pvFullscreen =  false },
                onSeek = { ms -> if (isLocalPlayback) musicPlayerManager.seekTo(ms) else music.seekTo(ms) },
                pvFontScale = settings.pvFontScale,
                pvBaseColor = when (settings.pvTextColorMode) {
                    "accent" -> effectiveAccent
                    "black" -> Color.Black
                    else -> Color.White
                },
                pvInterludeArt = settings.pvInterludeArt
            )
        }

        // --- タッチ操作パネル (左半分: アプリ一覧(2) & フォルダ(3)) ---
        // ライブラリ（2）とフォルダ（3）のタッチ操作パネル〜上部レイヤー（M196 で LibraryFolderLayer へ切り出し）
        LibraryFolderLayer(
            accentColor = accentColor,
            topPaddingDp = topPaddingDp,
            bottomPaddingDp = bottomPaddingDp,
            headerTopDp = headerTopDp,
            currentLauncherPage = currentLauncherPage,
            isTransitioning = isTransitioning,
            repo = repo,
            coroutineScope = coroutineScope,
            haptic = haptic,
            keyboardController = keyboardController,
            view = view,
            folderDiscState = folderDiscState,
            indexDiscState = indexDiscState,
            folderNavEntries = folderNavEntries,
            folderStepAngle = folderStepAngle,
            stepAngle = stepAngle,
            foldersMap = foldersMap,
            selectedFolderId = selectedFolderId,
            selectedFolderName = selectedFolderName,
            searchDestSel = settings.searchDestSel,
            refreshApps = { refreshApps() },
            onFolderEntryActivate = { id ->
                if (id == "NEW_FOLDER") {
                    folderEdit.showNewFolderDialog =  true
                } else {
                    val prevPath = folderNavPath
                    folderNavPath = folderNavTransition(prevPath, id)
                    if (id == "__back") {
                        prevPath.lastOrNull()?.takeIf { it.startsWith("folder::") }
                            ?.let { folderPendingFocusId = it }
                    }
                }
            },
            onFolderBack = {
                if (rankingArtist != null) {
                    rankingArtist = null
                } else {
                    // 入れ子から戻るときは、抜けたフォルダに左円のフォーカスを戻す（M274）
                    val prevPath = folderNavPath
                    folderNavPath = prevPath.dropLast(1)
                    prevPath.lastOrNull()?.takeIf { it.startsWith("folder::") }
                        ?.let { folderPendingFocusId = it }
                }
            },
            folderBackEnabled = rankingArtist != null || folderNavPath.isNotEmpty(),
            folderDiscCenterXDp = animatedDisc1CenterX,
            folderDiscCenterYDp = disc1CenterY,
            folderChipLabel = when {
                rankingArtist != null -> rankingArtist
                folderNavPath.lastOrNull() == "ranking" -> "ランキング"
                folderNavPath.lastOrNull() == "recommend" -> "おすすめ"
                folderNavPath.lastOrNull() == "myplaylists" -> "Myプレイリスト"
                folderNavPath.lastOrNull() == "tags" -> "タグ"
                folderNavPath.lastOrNull() == "meaning" -> "意味マップ"
                folderNavPath.lastOrNull() == "color" -> "ジャケット色"
                folderNavPath.lastOrNull() == "quiz" -> "イントロクイズ"
                else -> null
            },
            folderDescText = if (rankingArtist != null) "${rankingArtist} の曲" else folderEntryDescription(selectedNavId, foldersMap),
            changePageWithTransition = { p -> changePageWithTransition(p) },
            openExternalSearch = { k ->
                val pkg = when (k) {
                    "spotify" -> "com.spotify.music"
                    "ytmusic" -> "com.google.android.apps.youtube.music"
                    "youtube" -> "com.google.android.youtube"
                    "apple" -> "com.apple.android.music"
                    "soundcloud" -> "com.soundcloud.android"
                    else -> ""
                }
                // Spotify は MediaSession の検索再生を受け付けても実際には再生しないことがあり、
                // 成功扱いになるとリンク方式へのフォールバックも走らず無反応になるため、最初からリンクで開く
                if (k == "spotify") {
                    openExternalSearch(k)
                } else if (pkg.isBlank() || !music.playFromSearch(pkg, searchQuery.trim())) {
                    openExternalSearch(k)
                }
            },
            searchQueryState = searchUi.searchQueryState,
            searchPanelOpenState = searchUi.searchPanelOpenState,
            librarySortState = librarySortState,
            selectedAlbumFilterState = selectedAlbumFilterState,
            selectedArtistFilterState = selectedArtistFilterState,
            isSearchActiveState = searchUi.isSearchActiveState,
            searchDestJumpKeyState = searchUi.searchDestJumpKeyState,
            onSearchInSettings = { q ->
                browseFocus.pendingSettingsSearch = q
                changePageWithTransition(0)
            },
            showDeleteFolderDialogState = folderEdit.showDeleteFolderDialogState,
            showPlaylistReorderDialogState = folderEdit.showPlaylistReorderDialogState,
            isEditingFolderState = folderEdit.isEditingFolderState,
            editingFolderNameInputState = folderEdit.editingFolderNameInputState,
            editingSelectedPackagesState = folderEdit.editingSelectedPackagesState,
            isHideModeState = folderEdit.isHideModeState,
            showPasscodeDialogState = folderEdit.showPasscodeDialogState,
            indexTapCountState = indexTapCountState,
            lastIndexTapMsState = lastIndexTapMsState,
            newFolderNameInputState = folderEdit.newFolderNameInputState,
            isHoldingFolderWheelState = isHoldingFolderWheelState,
            isHoldingLeftState = isHoldingLeftState,
            libraryListStyle = settings.uiStyleLibrary == "list",
            folderListStyle = settings.uiStyleFolder == "list",
        )

        // M650: ぼかしポップアップで画面中央に
        if (currentLauncherPage == 3 && folderNavPath == listOf("quiz")) {
          BlurDialog(onDismissRequest = { folderNavPath = listOf("recommend") }) {
            IntroQuizLayer(
                tracks = allApps,
                onPlaySong = { uri, songs ->
                    songs.firstOrNull { it.packageName == uri }?.let { song ->
                        musicPlayerManager.playSong(song.packageName, song.label, song.artist, song.album, song.albumArt, song.filePath)
                    }
                },
                onPause = { musicPlayerManager.pause() }
            )
          }
        }
        if (currentLauncherPage == 3 && folderNavPath == listOf("color")) {
          BlurDialog(onDismissRequest = { folderNavPath = listOf("recommend") }) {
            JacketColorLayer(
                tracks = allApps,
                onPlaySong = { uri, songs -> onAppClick(uri, songs) }
            )
          }
        }
        if (currentLauncherPage == 3 && folderNavPath == listOf("meaning")) {
          BlurDialog(onDismissRequest = { folderNavPath = listOf("recommend") }) {
            MeaningMapLayer(
                tracks = allApps,
                onPlaySong = { uri, songs -> onAppClick(uri, songs) }
            )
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



        // 曲一覧・フォルダ: ハイライト中の曲のヘッダー（M218、ホームと共通部品・同じデザイン）
        // 検索が開いている間は、同じ場所が検索欄に切り替わる
        if ((currentLauncherPage == 2 || currentLauncherPage == 3) && !isTransitioning && !isHideMode) {
            Box(modifier = Modifier.fillMaxSize()) {
                // 曲情報と検索欄はフェードで切り替わる（M218b）
                Crossfade(targetState = searchPanelOpen, label = "browseHeaderSearch") { searchOpen ->
                if (searchOpen) {
                    SearchFieldHeader(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        accentColor = accentColor,
                        onClose = {
                            searchPanelOpen = false
                            searchQuery = ""
                            keyboardController?.hide()
                        },
                        modifier = Modifier.padding(start = 28.dp, top = topPaddingDp + 48.dp, end = 20.dp)
                    )
                } else {
                    val bt = browseFocus.track
                    val infoSubj = browseFocus.infoSubject
                    val headerInfo = if (bt != null && infoSubj != null) {
                        // アーティスト／アルバムにフォーカス中は、その情報をヘッダーに出す（M289）
                        when (infoSubj) {
                            is InfoSubject.Artist -> SongHeaderInfo(
                                key = "artist:" + infoSubj.name,
                                artwork = browseFocus.infoImage ?: bt.albumArt,
                                title = infoSubj.name,
                                artist = browseFocus.infoDesc ?: "",
                                album = ""
                            )
                            is InfoSubject.Album -> SongHeaderInfo(
                                key = "album:" + infoSubj.name,
                                artwork = bt.albumArt,
                                title = infoSubj.name,
                                artist = infoSubj.artist,
                                album = browseFocus.infoDesc ?: ""
                            )
                        }
                    } else if (bt != null) {
                        SongHeaderInfo(
                            key = "browse:" + bt.packageName,
                            artwork = bt.albumArt,
                            title = bt.label,
                            artist = bt.artist,
                            album = bt.album
                        )
                    } else {
                        // ハイライトが曲でない時は再生中の曲情報を出す（M223/M224）
                        SongHeaderInfo(
                            key = "playing:" + (currentFavoriteKey ?: "none"),
                            artwork = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art,
                            title = if (isLocalPlayback) musicPlayerManager.currentTitle else music.trackTitle,
                            artist = if (isLocalPlayback) musicPlayerManager.currentArtist else music.trackArtist,
                            album = if (isLocalPlayback) musicPlayerManager.currentAlbum else music.trackAlbum
                        )
                    }
                    SongInfoHeader(
                        info = headerInfo,
                        status = when {
                            infoSubj != null -> SongHeaderStatus.NONE
                            bt != null -> {
                                val btKey = if (bt.packageName.startsWith("artist::") || bt.packageName.startsWith("album::") || bt.packageName.startsWith("ext|")) bt.packageName else bt.filePath
                                if (currentFavoriteKey != null && btKey == currentFavoriteKey) SongHeaderStatus.NOW_PLAYING else SongHeaderStatus.SELECTED
                            }
                            else -> SongHeaderStatus.NOW_PLAYING
                        },
                        accentColor = accentColor,
                        isFavorite = if (bt != null) favoriteManager.isFavorite(if (bt.packageName.startsWith("artist::") || bt.packageName.startsWith("album::") || bt.packageName.startsWith("ext|")) bt.packageName else bt.filePath) else isCurrentFavorite,
                        accentGlow = accentGlow,
                        showButtons = !isLyricsBrowsing, // 歌詞表示中は裏のハート・検索を隠す（歌詞側ヘッダーとダブるため。M411）
                        onFavoriteClick = {
                            if (bt != null) {
                                val btKey = if (bt.packageName.startsWith("artist::") || bt.packageName.startsWith("album::") || bt.packageName.startsWith("ext|")) bt.packageName else bt.filePath
                                if (btKey.isNotBlank()) {
                                    centerBursts.favorited = favoriteManager.toggle(btKey)
                                    centerBursts.favTrigger++
                                }
                            } else {
                                toggleFavorite()
                            }
                        },
                        onSearchClick = { searchPanelOpen = true },
                        onInfoLongPress = { val t = bt; if (t != null) { selectedAppForOption = t } else { if (isLocalPlayback) { val k = currentFavoriteKey; if (k != null) { allApps.firstOrNull { it.filePath == k }?.let { app -> selectedAppForOption = app } } } } },
                        onInfoClick = if (infoSubj != null) ({ browseFocus.infoPopupOpen = true }) else ({ val t = bt; if (t != null) { selectedAppForOption = t } else if (isLocalPlayback) { val k = currentFavoriteKey; if (k != null) { allApps.firstOrNull { it.filePath == k }?.let { app -> selectedAppForOption = app } } } }),
                        // M532: フォーカス中の曲が無い時（リスト式や索引フォーカス時）は再生中の曲を開く。
                        // 以前は null でタップが無反応になっていた
                        onArtworkClick = {
                            val t = browseFocus.track ?: currentFavoriteKey?.let { k -> allApps.firstOrNull { it.filePath == k } }
                            if (t != null) lyricsUi.browseViewerTrack = t
                        },
                        modifier = Modifier
                            .padding(start = 28.dp, top = topPaddingDp + 48.dp)
                            .graphicsLayer {
                                // M504: ページ遷移パララックス
                                translationX = headerParallaxX * density
                                // M526: 端末の傾きは横移動ではなく3D回転で効かせる（円盤と同じ1.0倍。M525の移動は撤回）
                                rotationX = discTiltX.value
                                rotationY = discTiltY.value
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                cameraDistance = 8f * density
                            }
                    )
                }
                }
            }
        }

        // ライブラリ／フォルダのヘッダーのアートワーク拡大（M294）
        lyricsUi.browseViewerTrack?.let { viewerTrack ->
            ArtworkViewerDialog(
                track = viewerTrack,
                artwork = viewerTrack.albumArt,
                onDismiss = { lyricsUi.browseViewerTrack = null },
                onArtworkChanged = { refreshApps() }
            )
        }

        // アーティスト／アルバム情報のポップアップ（M289）
        if (browseFocus.infoPopupOpen) {
            val subj = browseFocus.infoSubject
            if (subj != null) {
                ArtistInfoPopup(
                    image = browseFocus.infoImage ?: browseFocus.track?.albumArt,
                    title = when (subj) {
                        is InfoSubject.Artist -> subj.name
                        is InfoSubject.Album -> subj.name
                    },
                    subtitle = when (subj) {
                        is InfoSubject.Artist -> ""
                        is InfoSubject.Album -> subj.artist
                    },
                    description = browseFocus.infoDesc,
                    descSource = browseFocus.infoDescSource,
                    onDismiss = { browseFocus.infoPopupOpen = false },
                    onJumpToArtist = { artistName ->
                        // そのアーティストの曲一覧（ライブラリの絞り込み）へジャンプする（M463）
                        browseFocus.infoPopupOpen = false
                        selectedAppForOption = null
                        selectedAlbumFilter = null
                        selectedArtistFilter = artistName
                        searchQuery = ""
                        searchPanelOpen = false
                        currentLauncherPage = 2
                    },
                    artistName = (subj as? InfoSubject.Artist)?.name,
                    browseFocus = browseFocus,
                    trackTitle = browseFocus.track?.label,
                    trackArtist = browseFocus.track?.artist
                )
            }
        }

        // M365: 重い処理中の読み込み表示（画面中央のぐるぐる）
        if (librarySortState.busyVisible) {
            Box(
                modifier = Modifier.fillMaxSize().zIndex(400f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(44.dp), strokeWidth = 3.dp)
            }
        }

        // 初回インストール時のライブラリ構築中オーバーレイ（M380、M529で初回のみに限定）
        LibraryLoadingOverlay(
            loading = allApps.isEmpty() && launchBooster.busyCount > 0 && !launchBooster.hasSavedLibrary
        )

        // 複数アーティストの候補選択（M363）
        browseFocus.artistChooser?.let { groups ->
            ArtistChooserDialog(
                groups = groups,
                onSelect = { name ->
                    browseFocus.artistChooser = null
                    browseFocus.infoSubject = InfoSubject.Artist(name)
                    browseFocus.infoPopupOpen = true
                },
                onDismiss = { browseFocus.artistChooser = null }
            )
        }

        // 音質（DSP帯域拡張）ダイアログ: 再生中に切り替えて聞き比べる用
        // 音質（DSP帯域拡張）ダイアログ: 再生中に切り替えて聞き比べる用（M194 で AudioQualityDialog へ切り出し）
        if (showAudioQualityDialog) {
            AudioQualityDialog(
                initialCategory = audioQualityInitialCategory,
                aq = aq,
                accentColor = accentColor,
                externalPlayback = !isLocalPlayback,
                outputSampleRate = musicPlayerManager.exoPlayer.audioFormat?.sampleRate ?: 0,
                onDismiss = { showAudioQualityDialog = false }
            )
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
                        lyricsUi.lyricsSource =  source
                        lyricsSongUri = musicPlayerManager.currentSongUri
                        if (lyricsUi.lyricsDisabledUri == musicPlayerManager.currentSongUri) lyricsUi.lyricsDisabledUri =  null
                    } else {
                        music.lyricLines = applied
                        music.lyricsSource = source
                    }
                    lyricsUi.showLyrics =  true
                },
                onCleared = {
                    if (isLocalPlayback) {
                        lyricsLines = null
                        lyricsSongUri = null
                        lyricsUi.lyricsSource =  ""
                        lyricsUi.lyricsNotFound =  false
                        if (lyricsUi.lyricsDisabledUri == musicPlayerManager.currentSongUri) lyricsUi.lyricsDisabledUri =  null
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

        // エクスプローラー等から開かれた音声ファイルの扱いを選ぶダイアログ（M188 で MainDialogs.kt へ切り出し）
        if (externalOpenUri != null) {
            ExternalFileOpenDialog(
                uri = externalOpenUri!!,
                fileName = externalFileName,
                accentColor = accentColor,
                fontFamily = currentFontFamily,
                musicPlayerManager = musicPlayerManager,
                onDismiss = { MainActivity.externalOpenUri.value = null },
                onLibraryRefreshed = {
                    coroutineScope.launch {
                        val installed = repo.getInstalledApps(forceRefresh = true)
                        allApps = installed
                        favoriteApps = installed.filter { it.isFavorite && !it.isHidden }
                        foldersMap = repo.prefManager.getFoldersMap()
                    }
                },
                onPickLibraryDir = { pickedUri, pickedName ->
                    pendingLibraryUri = pickedUri
                    pendingLibraryName = pickedName
                    MainActivity.externalOpenUri.value = null
                    libraryDirPicker.launch(null)
                }
            )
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
                    // 子フォルダ参照（folder::）は元の位置に残して保存する（M274。参照を落とすと入れ子が消える）
                    val mergedOrder = mergeFolderReorder(foldersMap[fid]?.second ?: emptyList(), newOrder)
                    repo.prefManager.saveFolder(fid, selectedFolderName, mergedOrder)
                    refreshApps()
                    showPlaylistReorderDialog = false
                }
            )
        }

        // 3. フォルダ削除確認ダイアログ（M188 で MainDialogs.kt へ切り出し）
        if (showDeleteFolderDialog && selectedFolderId != null) {
            FolderDeleteDialog(
                folderName = selectedFolderName,
                onConfirm = {
                    repo.prefManager.deleteFolder(selectedFolderId)
                    refreshApps()
                    showDeleteFolderDialog = false
                },
                onDismiss = { showDeleteFolderDialog = false }
            )
        }

        // 2.7 新規フォルダ作成ポップアップ（M274）: フォルダを開いているときはその中への入れ子作成になる
        if (folderEdit.showNewFolderDialog) {
            NewFolderDialog(
                name = newFolderNameInput,
                onNameChange = { newFolderNameInput = it },
                accentColor = accentColor,
                onConfirm = {
                    val name = newFolderNameInput.ifBlank { "新規フォルダ" }
                    val newId = System.currentTimeMillis().toString()
                    repo.prefManager.saveFolder(newId, name, emptyList())
                    val parentId = selectedFolderId?.takeIf { it != "NEW_FOLDER" }
                    if (parentId != null) {
                        foldersMap[parentId]?.let { parent ->
                            repo.prefManager.saveFolder(parentId, parent.first, parent.second + "folder::$newId")
                        }
                    }
                    refreshApps()
                    newFolderNameInput = ""
                    folderEdit.showNewFolderDialog =  false
                },
                onDismiss = { folderEdit.showNewFolderDialog =  false }
            )
        }

        // 3. フォルダ内アプリ選択モーダル
        if (folderEdit.showFolderAppSelectDialog && selectedFolderId != null) {
            FolderAppSelectDialog(
                folderName = selectedFolderName,
                allApps = allApps,
                selectedPackages = foldersMap[selectedFolderId]?.second ?: emptyList(),
                onDismiss = { folderEdit.showFolderAppSelectDialog =  false },
                onSave = { updatedPackages ->
                    repo.prefManager.saveFolder(selectedFolderId, selectedFolderName, updatedPackages)
                    refreshApps()
                }
            )
        }

        // 3.5 読み仮名登録ダイアログ（M403: 連続登録。M433で長押し経由も同じ開始方法に統一）
        val yomiDialogTarget = yomiEditState.current
        yomiDialogTarget?.let { target ->
            val yomiConfirmText = if (yomiEditState.remaining > 0) "保存して次へ（残り${yomiEditState.remaining}件）" else "保存"
            val saveYomi: (String) -> Unit = { yomi ->
                repo.setYomi(target.packageName, yomi)
                yomiVersion++
                if (!yomiEditState.advance()) yomiEditState.clear()
            }
            val dismissYomi: () -> Unit = {
                yomiEditState.clear()
            }
            // M434: 複数件の連続登録の時だけ「スキップ」（保存せず次へ。残りは未登録のまま残る）
            val skipYomi: (() -> Unit)? = if (yomiEditState.queue.size > 1) {
                { if (!yomiEditState.advance()) yomiEditState.clear() }
            } else null
            val targetEstimated = repo.prefManager.getEstimatedYomiKeys().contains(target.packageName)
            if (!target.packageName.startsWith("artist::") && !target.packageName.startsWith("album::")) {
                TrackYomiDialog(
                    app = target,
                    currentYomi = target.customYomi,
                    accentColor = accentColor,
                    onSave = saveYomi,
                    onDismiss = dismissYomi,
                    confirmText = yomiConfirmText,
                    estimated = targetEstimated,
                    onSkip = skipYomi
                )
            } else {
                NameYomiDialog(
                    name = target.label,
                    kindLabel = if (target.packageName.startsWith("album::")) "アルバム" else "アーティスト",
                    currentYomi = target.customYomi,
                    onSave = saveYomi,
                    onDismiss = dismissYomi,
                    confirmText = yomiConfirmText,
                    estimated = targetEstimated,
                    onSkip = skipYomi
                )
            }
        }

        // 3.6 お気に入り再生の範囲ポップアップ（M435）
        favoritePlayState.target?.let { song ->
            FavoritePlayScopeDialog(
                song = song,
                onSelect = { scope ->
                    val q = buildFavoritePlayQueue(scope, song, favoritePlayState.favorites, allApps)
                    favoritePlayState.clear()
                    onAppClick(song.packageName, q)
                },
                onDismiss = { favoritePlayState.clear() }
            )
        }

        // 4. アプリ長押し設定ダイアログ
        selectedAppForOption?.let { app ->
            AppOptionDialog(
                app = app,
                status = if (currentFavoriteKey != null && (if (app.packageName.startsWith("ext|")) app.packageName else app.filePath) == currentFavoriteKey) SongHeaderStatus.NOW_PLAYING else SongHeaderStatus.SELECTED,
                onDismiss = { selectedAppForOption = null },
                onToggleFavorite = { targetApp ->
                    repo.setFavorite(targetApp.packageName, !targetApp.isFavorite)
                    refreshApps()
                },
                onOpenYomiEditor = { targetApp ->
                    yomiEditState.startLongPress(allApps, repo.prefManager.getYomiMap(), repo.prefManager.getEstimatedYomiKeys(), targetApp)
                },
                onPlayNext = { targetApp ->
                    musicPlayerManager.playNext(
                        MusicPlayerManager.QueueItem(targetApp.packageName, targetApp.label, targetApp.artist, targetApp.album, targetApp.albumArt, targetApp.filePath)
                    )
                },
                onToggleNigate = { targetApp ->
                    repo.setNigate(targetApp.packageName, !targetApp.isNigate)
                    refreshApps()
                },
                onTagsEdited = {
                    // タグ編集後は即更新し、MediaStore への反映遅れに備えて少し置いてもう一度更新する（M461）
                    refreshApps(true)
                    coroutineScope.launch { delay(1500); refreshApps(true) }
                },
                onSaveCredits = { targetApp, credits ->
                    repo.setTrackCredits(targetApp, credits)
                    CacheWarmupManager.warmupCreditArtists(context, credits.map { it.name })
                    refreshApps(true)
                },
                onShowArtistInfo = { personName ->
                    // クレジットの人・詳細ヘッダーから、その人のアーティスト情報を出す（M463）
                    browseFocus.infoSubject = InfoSubject.Artist(personName)
                    browseFocus.infoPopupOpen = true
                    coroutineScope.launch { applyImmediateBrowseFocus(browseFocus, context, null) }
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
                onRemoveFromLibrary = { targetApp ->
                    coroutineScope.launch {
                        repo.removeFromLibrary(targetApp)
                        refreshApps()
                    }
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
                },
                onNavigateToAlbum = { targetApp ->
                    selectedAppForOption = null
                    if (targetApp.album.isNotBlank()) {
                        selectedAlbumFilter = targetApp.album
                        selectedArtistFilter = null
                        searchQuery = ""
                        changePageWithTransition(2)
                    }
                },
                onNavigateToArtist = { targetApp ->
                    selectedAppForOption = null
                    if (targetApp.artist.isNotBlank()) {
                        // M333: 共演表記は先頭のアーティストへ移動する
                        selectedArtistFilter = splitArtists(targetApp.artist).firstOrNull() ?: targetApp.artist
                        selectedAlbumFilter = null
                        searchQuery = ""
                        changePageWithTransition(2)
                    }
                }
            )
        }

            // ブラウズ中の暗幕（ぼかした背景をさらに暗くして歌詞を読みやすくする）
            if (browseDimAlpha > 0.01f) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = browseDimAlpha)))
            }
        }
                    // アートワーク拡大表示: ホームのヘッダーにあるサムネイルをタップで開く（M188 で MainDialogs.kt へ切り出し）
                    // ローカル再生で曲が特定できれば新しいビューア（M429）、他アプリのセッション等はシンプル版で開く（M429fix）
                    if (artworkViewerOpen) {
                        val viewerArt = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art
                        val viewerTrack = if (isLocalPlayback) {
                            allApps.firstOrNull { it.packageName == musicPlayerManager.currentSongUri }
                        } else {
                            null
                        }
                        if (viewerArt != null && viewerTrack != null) {
                            ArtworkViewerDialog(
                                track = viewerTrack,
                                artwork = viewerArt,
                                onDismiss = { artworkViewerOpen = false },
                                onArtworkChanged = { refreshApps() }
                            )
                        } else if (viewerArt != null) {
                            ArtworkViewerDialog(artwork = viewerArt, onDismiss = { artworkViewerOpen = false })
                        }
                    }
                    // 歌詞ブラウズ中: 本体とクローム（別ファイルの層に切り出し）
                    LyricsBrowseLayer(
                        isLyricsBrowsing = isLyricsBrowsing,
                        tiltX = discTiltX, tiltY = discTiltY,
                        isLyricsBrowsingState = lyricsUi.isLyricsBrowsingState,
                        browseFullscreenState = lyricsUi.browseFullscreenState,
                        pvEnabledState = pvEnabledState,
                        lyricsMasterEnabledState = settings.lyricsMasterEnabledState,
                        karaokeUnderlayState = karaokeSettings.karaokeUnderlayState,
                        lyricsBoldUiState = lyricsBoldUiState,
                        boldScopeUiState = boldScopeUiState,
                        lyricOffsetMsState = lyricsUi.lyricOffsetMsState,
                        translationEnabledState = lyricsUi.translationEnabledState,
                        lyricsSongUriState = lyricsUi.lyricsSongUriState,
                        lyricsLinesState = lyricsUi.lyricsLinesState,
                        showLyricSearchState = lyricsUi.showLyricSearchState,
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
                        activeTitleEn = activeTitleEn,
                        activeTranslations = activeTranslations,
                        context = context,
                        coroutineScope = coroutineScope,
                        currentFontFamily = currentFontFamily,
                        effectiveSub = effectiveSub,
                        effectiveThird = effectiveThird,
                        karaokeHalo = karaokeSettings.karaokeHalo,
                        lyricsBrowseStartIndex = lyricsUi.lyricsBrowseStartIndex,
                        lyricsEnFontFamily = lyricsEnFontFamily,
                        lyricsFontFamily = lyricsFontFamily,
                        music = music,
                        musicPlayerManager = musicPlayerManager,
                        pagesLyricWeight = pagesLyricWeight,
                        repo = repo,
                        subColor = subColor,
                        thirdColor = thirdColor,
                        topPaddingDp = topPaddingDp,
                        browseMenuSignalState = lyricsUi.browseMenuSignalState,
                        timingEditorOpenState = lyricsUi.timingEditorOpenState,
                        positionProvider = activePositionProvider,
                        browsePvModeState = lyricsUi.browsePvModeState,
                        browseLandscapeState = lyricsUi.browseLandscapeState,
                        browseCrt43State = lyricsUi.browseCrt43State,
                        karaokeVcLevelState = karaokeSettings.karaokeVcLevelState,
                        karaokeVcWidthState = karaokeSettings.karaokeVcWidthState,
                        karaokeVcHighCutState = karaokeSettings.karaokeVcHighCutState,
                        karaokeInterludeBypassState = karaokeSettings.karaokeInterludeBypassState,
                        karaokeVcEnabledState = karaokeSettings.karaokeVcEnabledState,
                        karaokeVcMidBoostState = karaokeSettings.karaokeVcMidBoostState,
                        onOpenKaraokeSettings = { audioQualityInitialCategory = 3; showAudioQualityDialog = true },
                        karaokeBandLowState = karaokeSettings.karaokeBandLowState,
                        karaokeBandHighState = karaokeSettings.karaokeBandHighState,
                        karaokeKeyState = karaokeSettings.karaokeKeyState,
                        karaokeSpeedState = karaokeSettings.karaokeSpeedState,
                        karaokeMode = karaokeMode,
                        karaokeUnderlay = karaokeUnderlay,
                        bottomPaddingDp = bottomPaddingDp,
                        exitKaraokeMode = { exitKaraokeMode() },
                        toggleKaraokeMode = { toggleKaraokeMode() },
                        onPvMenuOpen = { browsePvMode = false; lyricsUi.browseMenuSignalState.intValue++ },
                        isFavorite = isCurrentFavorite,
                        onFavoriteClick = { toggleFavorite() }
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

