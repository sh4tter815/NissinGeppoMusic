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
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.ArtistInfoManager
import com.example.nissingeppomusic.data.CurrentArtworkHolder
import com.example.nissingeppomusic.data.LyricLine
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
    val music = remember { MusicController(context.applicationContext, repo.prefManager) }
    val musicPlayerManager = remember { MusicPlayerManager(context) }
    val keyboardController = LocalSoftwareKeyboardController.current

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    // 起動高速化まわり（M173 を M198 で LaunchBooster に集約）
    val launchBooster = remember { LaunchBooster() }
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
    // ページ切り替えまわりの状態（M216 で PageSwitchState に集約）
    val pageSwitchState = remember { PageSwitchState(repo.prefManager.getDialVisibility()) }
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
    // カラオケモード（歌詞ページ内）: ボーカルキャンセルのオンオフはトグル側に任せ、
    // モードの出入りでは自動で切り替えない（M332）
    var karaokeMode by remember { mutableStateOf(false) }
    val karaokeVcLevelState = remember { mutableStateOf(repo.prefManager.getVocalCancelLevel()) }
    val karaokeVcWidthState = remember { mutableStateOf(repo.prefManager.getVocalCancelWidth()) }
    val karaokeVcEnabledState = remember { mutableStateOf(repo.prefManager.isVocalCancelEnabled()) }
    val guideMelodyState = remember { mutableStateOf(repo.prefManager.isGuideMelodyEnabled()) }
    val karaokeVcMidBoostState = remember { mutableStateOf(repo.prefManager.getVocalCancelMidBoost()) }
    val karaokeBandLowState = remember { mutableStateOf(repo.prefManager.getVocalBandLowHz()) }
    val karaokeBandHighState = remember { mutableStateOf(repo.prefManager.getVocalBandHighHz()) }
    var karaokeVcLevel by karaokeVcLevelState
    val karaokeKeyState = remember { mutableStateOf(repo.prefManager.getKeySemitones()) }
    var karaokeKey by karaokeKeyState
    val karaokeSpeedState = remember { mutableStateOf(repo.prefManager.getPlaybackSpeed()) }
    var karaokeSpeed by karaokeSpeedState
    fun exitKaraokeMode() {
        if (karaokeMode) {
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
    // ライブラリ／フォルダのヘッダーのアートワーク拡大用（M294）
    var browseViewerArt by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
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
        if (karaokeMode) {
            exitKaraokeMode()
        } else {
            karaokeVcEnabledState.value = repo.prefManager.isVocalCancelEnabled()
            guideMelodyState.value = repo.prefManager.isGuideMelodyEnabled()
            karaokeVcLevel = repo.prefManager.getVocalCancelLevel()
            karaokeKey = repo.prefManager.getKeySemitones()
            karaokeSpeed = repo.prefManager.getPlaybackSpeed()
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
    val searchDestJumpKeyState = remember { mutableStateOf(0) }
    var searchDestJumpKey by searchDestJumpKeyState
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

    val searchQueryState = remember { mutableStateOf("") }

    var searchQuery by searchQueryState
    val searchPanelOpenState = remember { mutableStateOf(false) }
    var searchPanelOpen by searchPanelOpenState
    LaunchedEffect(currentLauncherPage) { if (currentLauncherPage != 2) searchPanelOpen = false }
    // 検索の行き先: 外部サービスの検索へクエリを渡す
    fun openExternalSearchForQuery(kind: String, rawQuery: String) {
        val enc = Uri.encode(rawQuery.trim())
        if (kind == "spotify") {
            // spotify:search: スキームは現行の Spotify アプリが受け付けず無反応になるため、
            // open.spotify.com のアプリリンクを Spotify 指名で開く（指名で開けなければ通常リンクで開く）
            val url = "https://open.spotify.com/search/$enc"
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.spotify.music"))
            } catch (e: Exception) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (e2: Exception) { }
            }
            return
        }
        val uri = when (kind) {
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
        } catch (e: Exception) { }
    }

    fun openExternalSearch(kind: String) = openExternalSearchForQuery(kind, searchQuery)
        // M242fix: 並び替え関連の状態はホルダーに集約（MergeScreen の捕捉ワード数対策）
        val librarySortState = remember { LibrarySortState(repo.prefManager.getLibrarySortMode(), repo.prefManager.getLibrarySortDescending()) }
        val selectedAlbumFilterState = remember { mutableStateOf<String?>(null) }
        var selectedAlbumFilter by selectedAlbumFilterState
        val selectedArtistFilterState = remember { mutableStateOf<String?>(null) }
        var selectedArtistFilter by selectedArtistFilterState
    val isSearchActiveState = remember { mutableStateOf(false) }
    var isSearchActive by isSearchActiveState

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
    var showNewFolderDialog by remember { mutableStateOf(false) }
    val showDeleteFolderDialogState = remember { mutableStateOf(false) }
    var showDeleteFolderDialog by showDeleteFolderDialogState
    val showPlaylistReorderDialogState = remember { mutableStateOf(false) }
    var showPlaylistReorderDialog by showPlaylistReorderDialogState

    val isEditingFolderState = remember { mutableStateOf(false) }

    var isEditingFolder by isEditingFolderState
    val editingFolderNameInputState = remember { mutableStateOf("") }
    var editingFolderNameInput by editingFolderNameInputState
    val editingSelectedPackagesState = remember { mutableStateOf<Set<String>>(emptySet()) }
    var editingSelectedPackages by editingSelectedPackagesState

    val isHideModeState = remember { mutableStateOf(false) }

    var isHideMode by isHideModeState
    val showPasscodeDialogState = remember { mutableStateOf(false) }
    var showPasscodeDialog by showPasscodeDialogState
    val indexTapCountState = remember { mutableIntStateOf(0) }
    var indexTapCount by indexTapCountState
    val lastIndexTapMsState = remember { mutableLongStateOf(0L) }
    var lastIndexTapMs by lastIndexTapMsState

    val newFolderNameInputState = remember { mutableStateOf("") }

    var newFolderNameInput by newFolderNameInputState

    val folderList = remember(foldersMap) {
        foldersMap.map { (id, pair) -> Pair(id, pair.first) }
    }

    // フォルダ左円・フォルダ右円・一覧右円は共通部品（DiscCarousel）の状態で駆動する
    val folderDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 24f)
    var folderSelectedIndex by remember { mutableIntStateOf(0) }
    val folderAppDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 20f)
    val trackDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 20f)
    // 曲一覧・フォルダのハイライト連動（背景・ヘッダー）用の状態ホルダー（M218）
    val browseFocus = remember { BrowseFocusState() }
    // ハイライトが落ち着いてから、背景用のアートワークとパレットを差し替える（M218）
    LaunchedEffect(browseFocus.track, currentLauncherPage) {
        if (currentLauncherPage == 2 || currentLauncherPage == 3) {
            val t = browseFocus.track
            if (t != null) {
                // キャッシュ済みの情報は、落ち着くのを待たずスクロール中でも即反映する（M353）
                // M374: 曲（情報対象でないもの）は即時反映しない。背景がスクロール中ずっと入れ替わって
                // チカチカするため、曲の背景は落ち着いてから（下の delay の後）だけ更新する
                if (browseFocus.infoSubject != null) {
                    applyImmediateBrowseFocus(browseFocus, context, t.albumArt)
                }
                delay(350)
                // M377: 同じフォーカスへの落ち着き反映は1回だけ（再反映の繰り返しが取得ループになっていた）
                val settleKey = browseFocus.infoSubject?.let { s ->
                    when (s) {
                        is InfoSubject.Artist -> "artist::" + s.name
                        is InfoSubject.Album -> "album::" + s.name + "|" + s.artist
                    }
                } ?: ("track::" + t.packageName + "|" + t.filePath)
                if (browseFocus.lastSettledFocusKey == settleKey) {
                    browseFocus.infoLoading = false
                    return@LaunchedEffect
                }
                browseFocus.lastSettledFocusKey = settleKey
                val subj = browseFocus.infoSubject
                if (subj != null) {
                    // アーティスト／アルバムにフォーカス中は、情報（画像・説明）を取得して差し替える（M289）
                    // M369: フォーカス時の取得は廃止し、キャッシュだけを使う（取得は起動時の差分更新のみ）
                    browseFocus.infoLoading = true
                    val info = when (subj) {
                        is InfoSubject.Artist -> ArtistInfoManager.cachedArtistInfo(context, subj.name)
                        is InfoSubject.Album -> ArtistInfoManager.cachedAlbumInfo(context, subj.name, subj.artist)
                    }
                    browseFocus.infoDesc = info?.description
                    browseFocus.infoImage = info?.image
                    browseFocus.infoFromCache = info?.fromCache == true
                    browseFocus.infoFetchedAt = info?.fetchedAt
                    // アーティスト画像が取れたら、円盤アイコンへも反映させる（M334）
                    // M373: 同じ画像では版数を上げない（上げ続けるとリスト再計算→フォーカス再実行の無限ループになる）
                    if (subj is InfoSubject.Artist && info?.image != null) {
                        val stamp = subj.name + "@" + (info.fetchedAt ?: 0L)
                        if (browseFocus.appliedInfoImageStamps.add(stamp)) browseFocus.artistInfoVersion++
                    }
                    val art = info?.image ?: t.albumArt
                    browseFocus.artwork = art
                    browseFocus.palette = art?.let { withContext(Dispatchers.Default) { extractArtworkColors(it) } }
                    browseFocus.infoLoading = false
                } else {
                    browseFocus.infoLoading = false
                    browseFocus.infoDesc = null
                    browseFocus.infoImage = null
                    browseFocus.infoFromCache = false
                    browseFocus.infoFetchedAt = null
                    browseFocus.artwork = t.albumArt
                    browseFocus.palette = t.albumArt?.let { withContext(Dispatchers.Default) { extractArtworkColors(it) } }
                }
            } else {
                // ハイライトが曲でなくなったら、背景も再生中の曲へ戻す（M225）
                browseFocus.lastSettledFocusKey = null
                browseFocus.infoLoading = false
                browseFocus.artwork = null
                browseFocus.palette = null
                browseFocus.infoDesc = null
                browseFocus.infoImage = null
                browseFocus.infoFromCache = false
                browseFocus.infoFetchedAt = null
            }
        }
    }
    // 情報ポップアップを開いたときは、ページに関係なく説明・画像を表示する（M294）
    // M369: ネットワーク取得はせず、キャッシュだけを使う（取得は起動時の差分更新のみ）
    LaunchedEffect(browseFocus.infoPopupOpen, browseFocus.infoSubject) {
        val subj = browseFocus.infoSubject
        if (browseFocus.infoPopupOpen && subj != null) {
            browseFocus.infoLoading = true
            try {
                val info = when (subj) {
                    is InfoSubject.Artist -> ArtistInfoManager.cachedArtistInfo(context, subj.name)
                    is InfoSubject.Album -> ArtistInfoManager.cachedAlbumInfo(context, subj.name, subj.artist)
                }
                browseFocus.infoDesc = info?.description
                browseFocus.infoImage = info?.image
                browseFocus.infoFromCache = info?.fromCache == true
                browseFocus.infoFetchedAt = info?.fetchedAt
            } finally {
                browseFocus.infoLoading = false
            }
        }
    }
    fun snapDiscTo(state: DiscCarouselState, angle: Float) {
        state.rawRotation = angle
        coroutineScope.launch { state.rotationAnim.snapTo(angle) }
    }
    val isHoldingFolderWheelState = remember { mutableStateOf(false) }
    var isHoldingFolderWheel by isHoldingFolderWheelState
    val folderStepAngle = 24f

    // フォルダ画面の階層ナビ（M169b）: 左円の項目は階層（ルート=3カテゴリ／ランキング／おすすめ／Myプレイリスト）ごとに変わる
    var folderNavPath by remember { mutableStateOf<List<String>>(emptyList()) }
    var folderPendingFocusId by remember { mutableStateOf<String?>(null) }
    var rankingArtist by remember { mutableStateOf<String?>(null) }
    val folderNavEntries = remember(folderNavPath, foldersMap) { buildFolderNavEntries(folderNavPath, foldersMap) }
    LaunchedEffect(folderNavPath) {
        folderSelectedIndex = 0
        snapDiscTo(folderDiscState, 0f)
        rankingArtist = null
    }
    // ライブラリ: 並び替え/絞り込みが変わった時だけ先頭へ戻す（M190。ページ入場では戻さない）
    // ただし絞り込みを閉じた時は先頭へ戻さず、元いた項目へ戻す（M341）
    LaunchedEffect(librarySortState.mode, selectedAlbumFilter, selectedArtistFilter) {
        val clearedPkg = when {
            librarySortState.prevArtistFilter != null && selectedArtistFilter == null -> "artist::" + librarySortState.prevArtistFilter
            librarySortState.prevAlbumFilter != null && selectedAlbumFilter == null -> "album::" + librarySortState.prevAlbumFilter
            else -> null
        }
        librarySortState.prevArtistFilter = selectedArtistFilter
        librarySortState.prevAlbumFilter = selectedAlbumFilter
        if (clearedPkg != null) {
            librarySortState.pendingDiscRestore = clearedPkg
        } else {
            trackDiscState.rawRotation = 0f
            coroutineScope.launch { trackDiscState.rotationAnim.snapTo(0f) }
        }
    }
    // M365: 絞り込みを閉じる処理は重いので、先に読み込み表示を出してから実行する
    LaunchedEffect(librarySortState.filterClearCount) {
        if (librarySortState.filterClearCount == 0) return@LaunchedEffect
        val kind = librarySortState.filterClearKind ?: return@LaunchedEffect
        librarySortState.busyVisible = true
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        when (kind) {
            "artist" -> selectedArtistFilter = null
            "album" -> selectedAlbumFilter = null
            "both" -> {
                selectedArtistFilter = null
                selectedAlbumFilter = null
            }
        }
        librarySortState.filterClearKind = null
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        delay(60)
        librarySortState.busyVisible = false
    }
    // M242: アルバムを切り替えたら並びは既定のトラック順に戻す
    LaunchedEffect(selectedAlbumFilter) { librarySortState.albumByTitle = false }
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
            val pseudoIcon = folderPseudoIcon(e.id)
            when {
                e.id == "NEW_FOLDER" -> DiscEntry(id = e.id, label = e.label, icon = { WhitePlusIcon(size = 36.dp, color = Color.White) })
                e.id == "__back" -> DiscEntry(id = e.id, label = e.label, icon = { DiscGlyph("back", accentColor) })
                pseudoIcon != null -> DiscEntry(id = e.id, label = e.label, icon = { LucideIcon(icon = pseudoIcon, size = 36.dp, color = Color.White) })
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
    val usageTierOf: Map<String, Int> = remember(playCounts, allApps) {
        val used = allApps.filter { (playCounts[it.filePath] ?: 0) > 0 }
            .sortedByDescending { playCounts[it.filePath] ?: 0 }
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
            val ts = lastPlayedMap[app.filePath] ?: 0L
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
    // 追加日モードの日付ラベル（M381: recentLabelOf と同じ区切りで、取り込み日時から作る）
    val addedLabelOf: Map<String, String> = remember(allApps) {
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
            val ts = app.dateAdded
            map[app.packageName] = if (ts <= 0L) {
                "不明"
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
    val addedIndexOrder = listOf("今日", "昨日", "2日前", "3日前", "4日前", "5日前", "6日前", "1週間以上前", "1か月以上前", "不明")
    val recentIndexOrder = listOf("今日", "昨日", "2日前", "3日前", "4日前", "5日前", "6日前", "1週間以上前", "1か月以上前", "未再生")
    val usageIndexActive = librarySortState.mode == "usage" && searchQuery.isBlank() && !isHideMode && selectedAlbumFilter == null && selectedArtistFilter == null
    val recentIndexActive = librarySortState.mode == "recent" && searchQuery.isBlank() && !isHideMode && selectedAlbumFilter == null && selectedArtistFilter == null
    val addedIndexActive = librarySortState.mode == "added" && searchQuery.isBlank() && !isHideMode && selectedAlbumFilter == null && selectedArtistFilter == null
    // 索引ダイヤルに出す文字の判定材料（M372）: 全曲を1回だけ走査して集合にしておく。
    // 以前は文字ごとに allApps.any {} を回していたため、再コンポーズのたびに全件走査が走って更新が遅かった
    val presentInitials = remember(allApps) {
        buildSet {
            for (app in allApps) {
                if (app.isHidden) continue
                add(app.initialJapanese.ifBlank { "＃" })
                if (app.initialEnglish.isNotBlank()) add(app.initialEnglish)
            }
        }
    }
    val presentRecentLabels = remember(allApps, recentLabelOf) {
        buildSet {
            for (app in allApps) {
                if (app.isHidden) continue
                add(recentLabelOf[app.packageName] ?: "未再生")
            }
        }
    }
    val indexShowEnglish = repo.prefManager.isIndexShowEnglish()
    val indexHideEmpty = repo.prefManager.isIndexHideEmptyEnabled()
    val presentAddedLabels = remember(allApps, addedLabelOf) {
        buildSet {
            for (app in allApps) {
                if (app.isHidden) continue
                add(addedLabelOf[app.packageName] ?: "不明")
            }
        }
    }
    val indexItems: List<String> = remember(usageIndexActive, recentIndexActive, addedIndexActive, presentInitials, presentRecentLabels, presentAddedLabels, indexShowEnglish, indexHideEmpty) {
        when {
            usageIndexActive -> listOf("★★★★★", "★★★★", "★★★", "★★", "★")
            recentIndexActive -> recentIndexOrder.filter { it in presentRecentLabels }
            addedIndexActive -> addedIndexOrder.filter { it in presentAddedLabels }
            else -> {
                // 索引の英語行の表示と、該当する曲がない行の非表示（ランチャー版の索引仕様を移行）
                val base = if (indexShowEnglish) INDEX_ITEMS else INDEX_ITEMS.filter { it[0].code > 128 }
                if (!indexHideEmpty) base else base.filter { it in presentInitials }.ifEmpty { base }
            }
        }
    }
    val indexGroupOf: (AppInfo) -> String = { app ->
        when {
            usageIndexActive -> "★".repeat(usageTierOf[app.packageName] ?: 1)
            recentIndexActive -> recentLabelOf[app.packageName] ?: "未再生"
            addedIndexActive -> addedLabelOf[app.packageName] ?: "不明"
            else -> app.initialJapanese.ifBlank { "＃" }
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

    fun changePageWithTransition(targetPage: Int) {
        // M282: 遷移の実行中に来たリクエストは捨てずに「最新の1件だけ」保持する。
        // 捨てると、高速でダイヤルを回したときにダイヤルの表示だけ進んで実際のページが
        // 追いつかず、両者がずれる（2026-12-05 実機報告）
        if (isTransitioning) {
            pageSwitchState.pendingPage = targetPage
            return
        }
        if (currentLauncherPage == targetPage) return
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
            val pending = pageSwitchState.pendingPage
            if (pending >= 0) {
                pageSwitchState.pendingPage = -1
                if (pending != currentLauncherPage) changePageWithTransition(pending)
            }
        }
    }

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
            if (songUri.startsWith("ext|")) {
                // 外部お気に入りの再生は FavoriteManager 側の集約関数で処理する（M253）
                handleExtFavoriteTap(songUri, music, context) { kind, q -> openExternalSearchForQuery(kind, q) }
                return@launch
            }
            val song = contextList.find { it.packageName == songUri }
                ?: allApps.find { it.packageName == songUri }
            if (song != null) {
                val queueApps = contextList.filter {
                    !it.packageName.startsWith("album::") && !it.packageName.startsWith("artist::") &&
                        !it.packageName.startsWith("ext|")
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

    // フォントのダウンロードと解決（M178 の Main 側処理を M198 で FontDownload 側のホルダーに集約）
    val fontFamilies = rememberAppFontFamilies(context, repo.prefManager, fontChoice, customFontPath, useCustomFont, lyricsPvFont)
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
            val browseBgActive = (currentLauncherPage == 2 || currentLauncherPage == 3) && browseFocus.track != null && browseFocus.artwork != null
            val browsePalette = if (browseBgActive) browseFocus.palette else null
            // 背景の切り替わりはディゾルブ（クロスフェード）でつなぐ（M224）
            val bgArtNow = if (browseBgActive) browseFocus.artwork else if (useArtworkBg || bgOverlay == "artwork" || bgOverlay == "blur") (if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt) else null
            val bgColorNow = browsePalette?.background ?: artworkBackground
            val bgAccentNow = browsePalette?.primary ?: effectiveAccent
            val bgSubNow = browsePalette?.secondary ?: effectiveSub
            val bgThirdNow = browsePalette?.third ?: effectiveThird
            BackgroundDissolveEffect(browseFocus.dissolve, bgArtNow, bgColorNow, bgAccentNow, bgSubNow, bgThirdNow)
            val dissolve = browseFocus.dissolve
            val bgStyle = when (bgMode) { "artwork_blur" -> "blur"; "artwork" -> "raw"; else -> "solid" }
            val bgStatic = isLyricsBrowsing || pvFullscreen || !(musicPlayerManager.isPlaying || music.isPlaying)
            val bgPath = repo.prefManager.getPageWallpaperPath(currentLauncherPage) ?: customBackgroundPath
            if (dissolve.hasPrev && dissolve.fade.value < 1f) {
                WallpaperBackground(
                    modifier = Modifier.zIndex(-2f),
                    customPath = bgPath,
                    updateKey = backgroundUpdateKey,
                    isHome = (currentLauncherPage == 1),
                    currentAlbumArt = dissolve.prevArt,
                    dynamicBackground = dissolve.prevBg,
                    artworkBackgroundStyle = bgStyle,
                    overlayMode = bgOverlay,
                    liquidEnabled = liquidBackground,
                    liquidAccent = dissolve.prevAccent,
                    liquidSub = dissolve.prevSub,
                    liquidThird = dissolve.prevThird,
                    staticMode = bgStatic,
                    liquidSpeed = liquidSpeed,
                    liquidAlphaMul = liquidAlpha,
                    wallpaperBlurDp = wallpaperBlur
                )
            }
            WallpaperBackground(
                modifier = Modifier.zIndex(-2f).then(if (dissolve.hasPrev) Modifier.alpha(dissolve.fade.value) else Modifier),
                customPath = bgPath,
                updateKey = backgroundUpdateKey,
                isHome = (currentLauncherPage == 1),
                currentAlbumArt = if (dissolve.initialized) dissolve.displayedArt else bgArtNow,
                dynamicBackground = if (dissolve.initialized) dissolve.displayedBg else bgColorNow,
                artworkBackgroundStyle = bgStyle,
                overlayMode = bgOverlay,
                liquidEnabled = liquidBackground,
                liquidAccent = if (dissolve.initialized) dissolve.displayedAccent else bgAccentNow,
                liquidSub = if (dissolve.initialized) dissolve.displayedSub else bgSubNow,
                liquidThird = if (dissolve.initialized) dissolve.displayedThird else bgThirdNow,
                staticMode = bgStatic,
                liquidSpeed = liquidSpeed,
                liquidAlphaMul = liquidAlpha,
                wallpaperBlurDp = wallpaperBlur
            )

            val pvPartsEntry = repo.prefManager.isPvPartsEntryEnabled()
            // 「暗」の暗転を画面全体へ回すための受け渡し状態（実体はホルダー側、M292）
            val pvDarkVeil = remember { PvDarkVeilState() }
            // ホームの歌詞表示（PV／取得中／見つからない／複数行）: M217 で HomeLyricsLayer へ分離
            HomeLyricsLayer(
                partsEntry = pvPartsEntry,
                lyricsPvMode = lyricsPvMode,
                showLyrics = showLyrics,
                lyricsMasterEnabled = lyricsMasterEnabled,
                currentPage = currentLauncherPage,
                isLyricsBrowsing = isLyricsBrowsing,
                isRackShown = isRackShown,
                lyricsDisplayMode = lyricsDisplayMode,
                lines = activeLyricsLines,
                positionMs = activePositionMs,
                lyricOffsetMs = activeOffsetMs,
                lyricsLoading = activeLyricsLoading,
                translations = activeTranslations,
                translationEnabled = translationEnabled,
                notFoundMsgVisible = notFoundMsgVisible,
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
                pvFontScale = pvFontScale,
                pvTextColorMode = pvTextColorMode,
                pvRuby = pvRuby,
                pvInterludeArt = pvInterludeArt,
                disc3d = disc3d,
                discTiltX = discTiltX,
                discTiltY = discTiltY,
                karaokeUnderlay = karaokeUnderlay,
                karaokeHalo = karaokeHalo,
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
                songTitle = activeTitle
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
                            onExternalSearchForQuery = { k, q -> openExternalSearchForQuery(k, q) },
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
                                pageSwitchState.dialVisibility = repo.prefManager.getDialVisibility()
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
                    onHeaderInfoClick = { artist ->
                        // M363: 複数アーティストは候補から選ばせる（分割前の名前で引かない）
                        requestArtistInfo(browseFocus, artist)
                    },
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
                    hideDiscs = isLyricsBrowsing && !browsePvMode,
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
                    bandwidthExtEnabled = aq.bandwidthExtEnabled,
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
                    effectsActive = !repo.prefManager.isBitPerfectEnabled() && (repo.prefManager.isNormalizeEnabled() || repo.prefManager.isCompressorEnabled() || repo.prefManager.isEnhancerEnabled() || repo.prefManager.isBandwidthExtensionEnabled() || repo.prefManager.isSurroundEnabled() || repo.prefManager.isAnalogAmpEnabled() || repo.prefManager.isCassetteModeEnabled() || repo.prefManager.isVinylNoiseEnabled() || repo.prefManager.isPitch432Enabled() || repo.prefManager.isVocalCancelEnabled()),
                    onAudioQualityClick = { audioQualityInitialCategory = 0; showAudioQualityDialog = true },
                    onHeaderInfoLongPress = { if (isLocalPlayback) { val k = currentFavoriteKey; if (k != null) { allApps.firstOrNull { it.filePath == k }?.let { app -> selectedAppForOption = app } } } },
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

                                        val displayedAppsBase = remember(searchQuery, allApps, isHideMode, librarySortState.mode, selectedAlbumFilter, selectedArtistFilter, librarySortState.albumByTitle, yomiVersion, playCounts, lastPlayedMap, browseFocus.artistInfoVersion) {
                                            computeDisplayedAppsBase(searchQuery, allApps, isHideMode, librarySortState.mode, selectedAlbumFilter, selectedArtistFilter, playCounts, lastPlayedMap, repo.prefManager, librarySortState.albumByTitle, context)
                                        }

                    val displayedApps = remember(displayedAppsBase, librarySortState.descending, selectedAlbumFilter, librarySortState.albumByTitle) {
                        // M242: トラック順のときだけ反転しない（曲順そのまま）。曲名モードでは他の並びと同じく反転できる
                        if (librarySortState.descending && (selectedAlbumFilter == null || librarySortState.albumByTitle)) displayedAppsBase.reversed() else displayedAppsBase
                    }
                    val trackDiscItems = remember(displayedApps, usageIndexActive, recentIndexActive, addedIndexActive, usageTierOf, recentLabelOf, addedLabelOf, selectedAlbumFilter, librarySortState.albumByTitle) { buildDiscItems(displayedApps, selectedAlbumFilter == null || librarySortState.albumByTitle, groupOf = indexGroupOf) }
                    // ハイライト中の曲を背景・ヘッダー連動用に報告する（M218。選択位置は DiscCarousel と同じ式で回転角から算出）
                    LaunchedEffect(trackDiscItems, isHideMode, searchQuery, librarySortState.mode) {
                        val loopableNow = !isHideMode && searchQuery.isBlank() && (librarySortState.mode == "title" || librarySortState.mode == "usage" || librarySortState.mode == "recent" || librarySortState.mode == "added" || (librarySortState.mode == "artist" && selectedArtistFilter == null) || (librarySortState.mode == "album" && selectedAlbumFilter == null))
                        var revertJob: kotlinx.coroutines.Job? = null
                        var lastRot = Float.NaN
                        var lastSampleMs = 0L
                        var fastScroll = false
                        snapshotFlow { trackDiscState.rotationAnim.value to trackDiscState.isScrolling }.collect { (rot, scrolling) ->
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
                                snapDiscTo(trackDiscState, targetAngle)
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
                            snapDiscTo(trackDiscState, targetAngle)
                        } else {
                            snapDiscTo(trackDiscState, 0f)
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
                        isLoopable = (!isHideMode && searchQuery.isBlank() && (librarySortState.mode == "title" || librarySortState.mode == "usage" || librarySortState.mode == "recent" || librarySortState.mode == "added" || (librarySortState.mode == "artist" && selectedArtistFilter == null) || (librarySortState.mode == "album" && selectedAlbumFilter == null))),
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
                            stepAngle = folderStepAngle,
                            discCenterXDp = animatedDisc1CenterX,
                            discCenterYDp = disc1CenterY,
                            contentKey = folderNavPath.joinToString("/") + "|" + (rankingArtist ?: ""),
                            onFocusChange = { folderSelectedIndex = it },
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
                        yomiMap = repo.prefManager.getYomiMap()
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
                                    if (browseFocus.track != app) browseFocus.track = app
                                } else if (app != null && (app.filePath.isNotBlank() || app.packageName.startsWith("ext|"))) {
                                    revertJob?.cancel()
                                    browseFocus.infoSubject = null
                                    browseFocus.infoPopupOpen = false
                                    if (browseFocus.track != app) browseFocus.track = app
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
                        contentKey = "f|" + folderNavPath.joinToString("/") + "|" + (selectedNavId ?: "") + "|" + (rankingArtist ?: ""),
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
                                            app.packageName == "NEW_FOLDER" -> {
                                                // 新規作成は階層移動せず、作成ポップアップを開く（M274）
                                                showNewFolderDialog = true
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
                                                    // 読み仮名なしフォルダではタップで読み仮名登録を開く（M231）
                                                    nameYomiTarget = app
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
                                                    nameYomiTarget = app
                                                }
                                            }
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


        // バックグラウンド処理中サイン（M173、M283でラベル追加）: 全ページ共通で画面上部中央に小さく出す
        if (launchBooster.busyCount > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = insets.calculateTopPadding() + 6.dp)
                    .zIndex(300f),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    val busyLabel = launchBooster.busyLabel
                    if (busyLabel != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = busyLabel,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontFamily = LocalLauncherFontFamily.current
                        )
                    }
                }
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
            pvWidth = rememberUpdatedState(pvWidthDp), onPvWidthChange = { pvWidthDp = it },
            pvHeight = rememberUpdatedState(pvHeightDp), onPvHeightChange = { pvHeightDp = it },
            pvEffWidth = pvEffWidth, pvEffHeight = pvEffHeight,
            disc1CenterX = animatedDisc1CenterX, disc1CenterY = disc1CenterY, disc2CenterX = disc2CenterX, disc2CenterY = disc2CenterY,
            discOffsetY = rememberUpdatedState(discOffsetY), onDiscOffsetYChange = { discOffsetY = it },
            animatedDisc1CenterX = animatedDisc1CenterX, disc1RadiusDp = disc1RadiusDp, lyricsDiscDrop = pvDiscShiftY,
            tonearmScale = rememberUpdatedState(tonearmScale), onTonearmScaleChange = { tonearmScale = it },
            headerOffsetY = rememberUpdatedState(headerOffsetY), onHeaderOffsetYChange = { headerOffsetY = it }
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
            pvFullscreen = pvFullscreen,
            pageSwitchStyle = repo.prefManager.getPageSwitchStyle(),
            accentColor = accentColor,
            accentGlow = accentGlow,
            bottomPaddingDp = bottomPaddingDp,
            disc3d = disc3d,
            discTiltX = discTiltX,
            discTiltY = discTiltY,
            onPageSelected = { stop -> changePageWithTransition(stop) }
        )

        // 「暗」を含む歌詞行の暗転ベール: PV枠内ではなく画面全体を少し暗くする（M292）
        if (pvDarkVeil.alpha > 0.001f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = pvDarkVeil.alpha)))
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
            searchDestSel = searchDestSel,
            refreshApps = refreshApps,
            onFolderEntryActivate = { id ->
                if (id == "NEW_FOLDER") {
                    showNewFolderDialog = true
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
            searchQueryState = searchQueryState,
            searchPanelOpenState = searchPanelOpenState,
            librarySortState = librarySortState,
            selectedAlbumFilterState = selectedAlbumFilterState,
            selectedArtistFilterState = selectedArtistFilterState,
            isSearchActiveState = isSearchActiveState,
            searchDestJumpKeyState = searchDestJumpKeyState,
            onSearchInSettings = { q ->
                browseFocus.pendingSettingsSearch = q
                changePageWithTransition(0)
            },
            showDeleteFolderDialogState = showDeleteFolderDialogState,
            showPlaylistReorderDialogState = showPlaylistReorderDialogState,
            isEditingFolderState = isEditingFolderState,
            editingFolderNameInputState = editingFolderNameInputState,
            editingSelectedPackagesState = editingSelectedPackagesState,
            isHideModeState = isHideModeState,
            showPasscodeDialogState = showPasscodeDialogState,
            indexTapCountState = indexTapCountState,
            lastIndexTapMsState = lastIndexTapMsState,
            newFolderNameInputState = newFolderNameInputState,
            isHoldingFolderWheelState = isHoldingFolderWheelState,
            isHoldingLeftState = isHoldingLeftState,
        )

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
                        onInfoClick = if (infoSubj != null) ({ browseFocus.infoPopupOpen = true }) else if (headerInfo.artist.isNotBlank()) ({ requestArtistInfo(browseFocus, headerInfo.artist) }) else null,
                        onArtworkClick = if (headerInfo.artwork != null) ({ browseViewerArt = headerInfo.artwork }) else null,
                        modifier = Modifier.padding(start = 28.dp, top = topPaddingDp + 48.dp)
                    )
                }
                }
            }
        }

        // ライブラリ／フォルダのヘッダーのアートワーク拡大（M294）
        browseViewerArt?.let { art ->
            ArtworkViewerDialog(artwork = art, onDismiss = { browseViewerArt = null })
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
                    onDismiss = { browseFocus.infoPopupOpen = false },
                    artistName = (subj as? InfoSubject.Artist)?.name,
                    browseFocus = browseFocus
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

        // 初回起動時のライブラリ構築中／更新中オーバーレイ（M380）
        LibraryLoadingOverlay(
            loading = allApps.isEmpty() && launchBooster.busyCount > 0,
            updating = launchBooster.updateNoticeVisible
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
        if (showNewFolderDialog) {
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
                    showNewFolderDialog = false
                },
                onDismiss = { showNewFolderDialog = false }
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
                status = if (currentFavoriteKey != null && (if (app.packageName.startsWith("ext|")) app.packageName else app.filePath) == currentFavoriteKey) SongHeaderStatus.NOW_PLAYING else SongHeaderStatus.SELECTED,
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
                    if (artworkViewerOpen) {
                        val viewerArt = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art
                        if (viewerArt != null) {
                            ArtworkViewerDialog(artwork = viewerArt, onDismiss = { artworkViewerOpen = false })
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
                        karaokeVcWidthState = karaokeVcWidthState,
                        karaokeVcEnabledState = karaokeVcEnabledState,
                        guideMelodyState = guideMelodyState,
                        karaokeVcMidBoostState = karaokeVcMidBoostState,
                        onOpenKaraokeSettings = { audioQualityInitialCategory = 3; showAudioQualityDialog = true },
                        karaokeBandLowState = karaokeBandLowState,
                        karaokeBandHighState = karaokeBandHighState,
                        karaokeKeyState = karaokeKeyState,
                        karaokeSpeedState = karaokeSpeedState,
                        karaokeMode = karaokeMode,
                        karaokeUnderlay = karaokeUnderlay,
                        bottomPaddingDp = bottomPaddingDp,
                        exitKaraokeMode = { exitKaraokeMode() },
                        toggleKaraokeMode = { toggleKaraokeMode() },
                        onPvMenuOpen = { browsePvMode = false; browseMenuSignalState.intValue++ },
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

