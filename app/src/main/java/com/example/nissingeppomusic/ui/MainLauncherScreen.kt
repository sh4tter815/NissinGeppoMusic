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
private fun initialsOfLabel(label: String): Pair<String, String> {
    val firstChar = label.firstOrNull() ?: return Pair("＃", "＃")
    val englishInitial = if (firstChar.isLetter() && firstChar.code < 128) {
        firstChar.uppercaseChar().toString()
    } else {
        "＃"
    }
    return Pair(japaneseGroupOf(firstChar), englishInitial)
}

/** カタカナをひらがなに寄せて小文字化する（五十音順ソート用）。MusicRepository.toHiragana と同じ変換 */
private fun hiraganaSortKey(text: String): String {
    return text.lowercase().map { ch ->
        val code = ch.code
        if (code in 0x30A1..0x30FA) (code - 0x60).toChar() else ch
    }.joinToString("")
}

private fun japaneseGroupOf(ch: Char): String {
    val code = ch.code
    val hiraChar = when (code) {
        in 0x30A1..0x30FA -> (code - 0x60).toChar()
        else -> ch
    }
    return when (hiraChar) {
        'あ', 'い', 'う', 'え', 'お', 'ぁ', 'ぃ', 'ぅ', 'ぇ', 'ぉ' -> "あ"
        'か', 'き', 'く', 'け', 'こ', 'が', 'ぎ', 'ぐ', 'げ', 'ご' -> "か"
        'さ', 'し', 'す', 'せ', 'そ', 'ざ', 'じ', 'ず', 'ぜ', 'ぞ' -> "さ"
        'た', 'ち', 'つ', 'て', 'と', 'だ', 'ぢ', 'づ', 'で', 'ど', 'っ' -> "た"
        'な', 'に', 'ぬ', 'ね', 'の' -> "な"
        'は', 'ひ', 'ふ', 'へ', 'ほ', 'ば', 'び', 'ぶ', 'べ', 'ぼ', 'ぱ', 'ぴ', 'ぷ', 'ぺ', 'ぽ' -> "は"
        'ま', 'み', 'む', 'め', 'も' -> "ま"
        'や', 'ゆ', 'よ', 'ゃ', 'ゅ', 'ょ' -> "や"
        'ら', 'り', 'る', 'れ', 'ろ' -> "ら"
        'わ', 'を', 'ん' -> "わ"
        else -> {
            if (ch.isLetter() && ch.code < 128) ch.uppercaseChar().toString() else "＃"
        }
    }
}


/**
 * 抽出したアートワークのパレット（第1〜第3色＋背景色）をランチャーへ送る。
 * ランチャーは音楽情報を自前取得しない方針のため、色も音楽アプリから受け取る。
 * パレットが無い（再生していない／連動OFF）ときは cleared=true で送り、ランチャー側の保持分を消す。
 */
private fun sendPaletteToLauncher(context: Context, primary: Color?, sub: Color?, third: Color?, background: Color?, trackKey: String) {
    try {
        val intent = Intent()
            .setClassName("com.example.nissingeppolauncher", "com.example.nissingeppolauncher.service.LyricsOverlayService")
            .setAction("com.example.nissingeppolauncher.action.PALETTE")
        if (primary != null) {
            intent.putExtra("primary", primary.toArgb())
            intent.putExtra("sub", (sub ?: primary).toArgb())
            intent.putExtra("third", (third ?: primary).toArgb())
            intent.putExtra("background", (background ?: primary).toArgb())
            intent.putExtra("track", trackKey)
            intent.putExtra("artVersion", System.currentTimeMillis())
            intent.putExtra("cleared", false)
        } else {
            intent.putExtra("cleared", true)
        }
        context.startService(intent)
    } catch (e: Exception) {
        // ランチャーが入っていない環境では何もしない
    }
}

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
            refreshApps()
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
    var homeDiscLayout by remember { mutableStateOf(repo.prefManager.getHomeDiscLayout()) }
    var disc3d by remember { mutableStateOf(repo.prefManager.isDisc3dEnabled()) }
    var disc3dTilt by remember { mutableStateOf(repo.prefManager.isDisc3dTiltEnabled()) }
    // 傾き連動の現在値（ローパス済み）。graphicsLayer の中でのみ読むので再コンポーズは走らない
    val discTiltX = remember { mutableFloatStateOf(0f) }
    val discTiltY = remember { mutableFloatStateOf(0f) }
    DisposableEffect(disc3d, disc3dTilt, currentLauncherPage) {
        if (!disc3d || !disc3dTilt || currentLauncherPage !in 1..3) {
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
    var pvTopOffset by remember { mutableFloatStateOf(repo.prefManager.getPvTopOffsetDp()) }
    var pvTextColorMode by remember { mutableStateOf(repo.prefManager.getPvTextColor()) }
    var pvRuby by remember { mutableStateOf(repo.prefManager.isPvRubyEnabled()) }
    var pvInterludeArt by remember { mutableStateOf(repo.prefManager.isPvInterludeArtEnabled()) }
    var lyricsMasterEnabled by remember { mutableStateOf(repo.prefManager.isLyricsEnabled()) }
    var dopagakiMode by remember { mutableStateOf(repo.prefManager.isDopagakiEnabled()) }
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
    var pvOffsetX by remember { mutableFloatStateOf(repo.prefManager.getPvOffsetXDp()) }
    var discOffsetY by remember { mutableFloatStateOf(repo.prefManager.getDiscOffsetY()) }
    var layoutEditMode by remember { mutableStateOf(false) }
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
    var lyricsRefreshTick by remember { mutableStateOf(0) }
    // 歌詞PVの色フラッシュ: 色名ヒットの行で一時的にアクセント色をその色へ寄せる
    var pvFlashColor by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(pvFlashColor) {
        if (pvFlashColor != null) {
            delay(2400)
            pvFlashColor = null
        }
    }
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
        if (matchArtwork && art != null) {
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
    LaunchedEffect(artworkAccent, artworkSub, artworkThird, artworkBackground, localInCharge, music.trackTitle, music.trackArtist) {
        val trackKey = if (localInCharge) {
            musicPlayerManager.currentTitle + "|" + musicPlayerManager.currentArtist
        } else {
            music.trackTitle + "|" + music.trackArtist
        }
        sendPaletteToLauncher(context, artworkAccent, artworkSub, artworkThird, artworkBackground, trackKey)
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
    // 色フラッシュ中はフラッシュ色へなめらかに寄せたアクセント色を使う
    val effectiveAccent by animateColorAsState(
        targetValue = pvFlashColor ?: accentColor,
        animationSpec = tween(durationMillis = 800),
        label = "pvAccentFlash"
    )
    val effectiveSub by animateColorAsState(
        targetValue = pvFlashColor?.let { rotateHueColor(it, 55f) } ?: subColor,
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
    var isRackShown by remember { mutableStateOf(false) }

    // 下ダイヤルを押して拡大している間は、リピート/シャッフルボタンを隠す
    var isDialPressed by remember { mutableStateOf(false) }

    // 歌詞ブラウズ（画面上部を長押し→歌詞全文をラック式にステップスクロール→離すとその行へジャンプ）
    var isLyricsBrowsing by remember { mutableStateOf(false) }
    // 歌詞フルスクリーン（横画面）: PVモードではPVだけ、1行/複数行モードでは曲名などと一緒に表示
    var pvFullscreen by remember { mutableStateOf(false) }
    // 歌詞ページ内: PV表示モードとフルスクリーン（横画面）の状態。歌詞ページを閉じたら戻す
    var browsePvMode by remember { mutableStateOf(false) }
    var browseFullscreen by remember { mutableStateOf(false) }
    // カラオケモード（歌詞ページ内）: 入る前のボーカルキャンセル状態を覚えて、抜けるときに戻す
    var karaokeMode by remember { mutableStateOf(false) }
    var karaokePrevVocalCancel by remember { mutableStateOf(false) }
    var karaokeVcLevel by remember { mutableStateOf(repo.prefManager.getVocalCancelLevel()) }
    var karaokeKey by remember { mutableStateOf(repo.prefManager.getKeySemitones()) }
    LaunchedEffect(isLyricsBrowsing) {
        if (!isLyricsBrowsing) {
            browsePvMode = false
            browseFullscreen = false
            exitKaraokeMode()
        }
    }

    // アプリ内アップデート: 起動時に新ビルドを確認する（6時間に1回まで）
    var updateInfo by remember { mutableStateOf<UpdateChecker.LatestRelease?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showLyricSearch by remember { mutableStateOf(false) }
    var artworkViewerOpen by remember { mutableStateOf(false) }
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
    LaunchedEffect(pvFullscreen, browseFullscreen) {
        pvActivity?.requestedOrientation = if (pvFullscreen || browseFullscreen) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    // 曲ごとの歌詞タイミング補正（ミリ秒）と、その調整パネルの表示状態
    var lyricOffsetMs by remember { mutableStateOf(0L) }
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
    var lyricsLines by remember { mutableStateOf<List<LyricLine>?>(null) }
    var lyricsSongUri by remember { mutableStateOf<String?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsNotFound by remember { mutableStateOf(false) }
    // 歌詞が見つからなかった曲は、その曲の間だけ歌詞表示をオフにする（曲が変われば自動で再検索）
    var lyricsDisabledUri by remember { mutableStateOf<String?>(null) }
    var notFoundMsgVisible by remember { mutableStateOf(false) }
    // 歌詞の対訳（洋楽向け）: 歌詞ブラウズ内のボタンでON/OFFする
    var lyricTranslations by remember { mutableStateOf<List<String>?>(null) }
    var translationEnabled by remember { mutableStateOf(false) }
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
    fun exitKaraokeMode() {
        if (karaokeMode) {
            repo.prefManager.setVocalCancelEnabled(karaokePrevVocalCancel)
            karaokeMode = false
        }
    }
    fun toggleKaraokeMode() {
        if (karaokeMode) {
            exitKaraokeMode()
        } else {
            karaokePrevVocalCancel = repo.prefManager.isVocalCancelEnabled()
            karaokeVcLevel = repo.prefManager.getVocalCancelLevel()
            karaokeKey = repo.prefManager.getKeySemitones()
            if (isLocalPlayback) {
                repo.prefManager.setVocalCancelEnabled(true)
            } else {
                android.widget.Toast.makeText(context, "他アプリの再生中はボーカルキャンセルできません。再生中のアプリ側でカラオケにしてください", android.widget.Toast.LENGTH_LONG).show()
            }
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
    var karaokeUnderlay by remember { mutableStateOf(repo.prefManager.isKaraokeUnderlayEnabled()) }
    var karaokeHalo by remember { mutableFloatStateOf(repo.prefManager.getKaraokeUnderlayHalo()) }
    var pvEnabled by remember { mutableStateOf(repo.prefManager.isPvEnabled()) }
    var lyricsBoldUi by remember { mutableStateOf(repo.prefManager.isLyricsBold()) }
    var boldScopeUi by remember { mutableStateOf(repo.prefManager.getLyricsBoldScope()) }
    // 音質（DSP帯域拡張）: ホームの音質ボタン用
    var bandwidthExtEnabled by remember { mutableStateOf(repo.prefManager.isBandwidthExtensionEnabled()) }
    var bandwidthExtLevel by remember { mutableFloatStateOf(repo.prefManager.getBandwidthExtensionLevel()) }
    var discDropOnPv by remember { mutableStateOf(repo.prefManager.isDiscDropOnPvEnabled()) }
    var vocalCancelEnabled by remember { mutableStateOf(repo.prefManager.isVocalCancelEnabled()) }
    var vocalCancelLevel by remember { mutableFloatStateOf(repo.prefManager.getVocalCancelLevel()) }
    var cassetteEnabled by remember { mutableStateOf(repo.prefManager.isCassetteModeEnabled()) }
    var cassetteLevel by remember { mutableFloatStateOf(repo.prefManager.getCassetteLevel()) }
    var playbackSpeed by remember { mutableFloatStateOf(repo.prefManager.getPlaybackSpeed()) }
    var keySemitones by remember { mutableIntStateOf(repo.prefManager.getKeySemitones()) }
    var bitPerfectEnabled by remember { mutableStateOf(repo.prefManager.isBitPerfectEnabled()) }
    var showAudioQualityDialog by remember { mutableStateOf(false) }

    // ステータスバー歌詞オーバーレイ: 設定がONで権限があればサービスを起動しておく
LaunchedEffect(Unit) {
        if (repo.prefManager.isLyricsEnabled() && (repo.prefManager.isStatusBarLyricsEnabled() || repo.prefManager.isPvOverlayEnabled()) && android.provider.Settings.canDrawOverlays(context)) {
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
                if (repo.prefManager.isLyricsEnabled() && (repo.prefManager.isStatusBarLyricsEnabled() || repo.prefManager.isPvOverlayEnabled()) && android.provider.Settings.canDrawOverlays(context)) {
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

    // ページが切り替わるたびにアクセントカラー等を自動再読込
    LaunchedEffect(currentLauncherPage) {
        accentHex = repo.prefManager.getAccentColorHex()
        subHex = repo.prefManager.getSubColorHex()
        thirdHex = repo.prefManager.getThirdColorHex()
        matchArtwork = repo.prefManager.isMatchArtworkColor()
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

    var isEditingFolder by remember { mutableStateOf(false) }
    var editingFolderNameInput by remember { mutableStateOf("") }
    var editingSelectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }

    var isHideMode by remember { mutableStateOf(false) }
    var showPasscodeDialog by remember { mutableStateOf(false) }
    var isReadyToOpenHiddenList by remember { mutableStateOf(false) }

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

    val createNewFolderStr = "新規作成"
    val folderItemsWithNew = remember(folderList, createNewFolderStr) {
        folderList + Pair("NEW_FOLDER", createNewFolderStr)
    }
    val folderEntries = remember(folderItemsWithNew) {
        folderItemsWithNew.map { (fid, fname) ->
            when (fid) {
                "NEW_FOLDER" -> DiscEntry(id = fid, label = fname, icon = { WhitePlusIcon(size = 36.dp, color = Color.White) })
                else -> DiscEntry(id = fid, label = fname, icon = { WhiteFolderIcon(size = 36.dp, color = Color.White) })
            }
        }
    }

    val selectedFolderItemIndex = folderSelectedIndex

    val selectedFolderPair = remember(selectedFolderItemIndex, folderItemsWithNew) {
        if (selectedFolderItemIndex in folderItemsWithNew.indices) folderItemsWithNew[selectedFolderItemIndex] else null
    }

    val defaultFolderName = "フォルダ"
    val selectedFolderId = selectedFolderPair?.first
    val selectedFolderName = selectedFolderPair?.second ?: defaultFolderName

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
    var indexSelected by remember { mutableIntStateOf(0) }
    var isHoldingLeft by remember { mutableStateOf(false) }
    var isHoldingRight by remember { mutableStateOf(false) }
    val stepAngle = 360f / indexItems.size

    val animatedDisc1CenterX by animateFloatAsState(
        targetValue = when {
            isTransitioning -> -disc1RadiusDp
            isReadyToOpenHiddenList -> activeDisc1CenterX + 110f // 右の円等が開く際のオフセット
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

    val currentFontFamily = remember(fontChoice, customFontPath, useCustomFont) {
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
            targetValue = if (isLyricsBrowsing) 22f else 0f,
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
                currentAlbumArt = musicPlayerManager.currentAlbumArt,
                dynamicBackground = if (matchArtwork) artworkBackground else null,
                liquidEnabled = liquidBackground,
                liquidAccent = effectiveAccent,
                liquidSub = effectiveSub,
                liquidThird = effectiveThird,
                staticMode = isLyricsBrowsing || pvFullscreen,
                liquidSpeed = liquidSpeed,
                liquidAlphaMul = liquidAlpha,
                wallpaperBlurDp = wallpaperBlur
            )

            // 文字PV風レイヤー: 背景のすぐ上（他の要素の奥）に、行ごとに大きさ・傾き・位置を変えて大きく表示
            val pvPartsEntry = repo.prefManager.isPvPartsEntryEnabled()
            if (lyricsPvMode && showLyrics && lyricsMasterEnabled && currentLauncherPage == 1 && !isLyricsBrowsing) {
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
                            screenWidthDp = screenWidthDp,
                            translationEnabled = translationEnabled,
                            translations = activeTranslations,
                            pvTopDp = (195f + pvTopOffset).dp,
                            interludeTopDp = (175f + pvTopOffset).dp,
                            translationTopDp = 350.dp,
                            partsEntry = pvPartsEntry,
                            enFontFamily = lyricsEnFontFamily,
                            onAccentFlash = { pvFlashColor = it },
                            pvTilt3d = disc3d,
                            dopagaki = dopagakiMode,
                            tiltX = discTiltX,
                            tiltY = discTiltY,
                            onSeek = { ms -> if (isLocalPlayback) musicPlayerManager.seekTo(ms) else music.seekTo(ms) },
                            onNextTrack = {
                                if (isLocalPlayback) {
                                    val qi = musicPlayerManager.currentQueueIndex
                                    if (qi >= 0) musicPlayerManager.playAtQueuePosition(qi + 1)
                                }
                            },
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
                        dopagaki = dopagakiMode
                    )
                }
            }

            // --- メインコンテンツ描画 (0: 設定, 1: ホーム, 2: アプリ一覧, 3: フォルダ) ---
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = transitionAlpha }
            ) {
                when (currentLauncherPage) {
                    0 -> {
                        // --- 0: 設定画面 ---
                        SettingsScreen(
                            repo = repo,
                            onBack = {
                                changePageWithTransition(1)
                            },
                            onChanged = {
                                accentHex = repo.prefManager.getAccentColorHex()
                                customBackgroundPath = repo.prefManager.getCustomBackgroundPath()
                                backgroundUpdateKey = System.currentTimeMillis()
                                customFontPath = repo.prefManager.getCustomFontPath()
                                useCustomFont = repo.prefManager.isUseCustomFont()
                                fontChoice = repo.prefManager.getFontChoice()
                                liquidBackground = repo.prefManager.isLiquidBackgroundEnabled()
                                liquidSpeed = repo.prefManager.getLiquidSpeed()
                                liquidAlpha = repo.prefManager.getLiquidAlpha()
                                wallpaperBlur = repo.prefManager.getWallpaperBlurDp()
                                pvFontScale = repo.prefManager.getPvFontScale()
                                pvTopOffset = repo.prefManager.getPvTopOffsetDp()
                                pvTextColorMode = repo.prefManager.getPvTextColor()
                                pvRuby = repo.prefManager.isPvRubyEnabled()
                                pvInterludeArt = repo.prefManager.isPvInterludeArtEnabled()
                                lyricsMasterEnabled = repo.prefManager.isLyricsEnabled()
                                dopagakiMode = repo.prefManager.isDopagakiEnabled()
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
                1 -> {
                    // --- 1: ホーム画面 ---
                    var focusedTrackPreview by remember { mutableStateOf<AppInfo?>(null) }
                    val displayTitle = focusedTrackPreview?.label ?: (if (isLocalPlayback) musicPlayerManager.currentTitle else music.trackTitle).ifBlank { "楽曲未選択" }
                    val displayArtist = focusedTrackPreview?.artist ?: (if (isLocalPlayback) musicPlayerManager.currentArtist else music.trackArtist).ifBlank { "アーティスト名" }
                    val displayAlbum = focusedTrackPreview?.album ?: (if (isLocalPlayback) musicPlayerManager.currentAlbum else music.trackAlbum).ifBlank { "アルバム名" }

                    Column(
                        modifier = Modifier
                            .padding(start = 28.dp, top = topPaddingDp + 48.dp)
                            .zIndex(10f)
                            .fillMaxWidth()
                            .heightIn(min = 190.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            val headerArt = if (focusedTrackPreview != null) null else if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art
                            if (headerArt != null) {
                                Image(
                                    bitmap = headerArt.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { artworkViewerOpen = true }
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column {
                                if (focusedTrackPreview != null || musicPlayerManager.currentTitle.isNotBlank() || music.trackTitle.isNotBlank()) {
                                Text(
                                    text = displayTitle,
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.5.sp,
                                    textAlign = TextAlign.Start,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 76.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = displayArtist,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 14.sp,
                                    letterSpacing = 1.5.sp,
                                    textAlign = TextAlign.Start,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 76.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = displayAlbum,
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 12.sp,
                                    letterSpacing = 1.0.sp,
                                    textAlign = TextAlign.Start,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 76.dp)
                                )
                                if (focusedTrackPreview == null && !isLocalPlayback && music.sourceAppName.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "From ${music.sourceAppName}",
                                        color = Color.White.copy(alpha = 0.45f),
                                        fontSize = 11.sp,
                                        letterSpacing = 1.0.sp,
                                        textAlign = TextAlign.Start,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(end = 76.dp)
                                    )
                                }
                            }
                        }
                        }
                        if (showLyrics && lyricsDisplayMode == "line") { // 小さい歌詞行は「現在の行」モード専用
                            Spacer(modifier = Modifier.height(10.dp))
                            val lines = activeLyricsLines
                            when {
                                activeLyricsLoading -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(color = accentColor, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Text(
                                            text = "取得中…",
                                            color = Color.White.copy(alpha = 0.6f),
                                            fontSize = 12.sp,
                                            letterSpacing = 1.0.sp,
                                            textAlign = TextAlign.Start,
                                            style = LocalTextStyle.current.copy(fontFamily = lyricsFontFamily)
                                        )
                                    }
                                }
                                lines != null -> {
                                    // 同期歌詞の現在の1行を、行の切り替わりにフェードをかけて表示
                                    // 間奏（次の行まで間が空いている区間）では歌詞の代わりに音符マークを出す
                                    val posNow = activePositionMs + activeOffsetMs
                                    val currentLyricIndex = lines.indexOfLast { it.timeMs <= posNow }
                                    val curLine = lines.getOrNull(currentLyricIndex)
                                    val nextLine = lines.getOrNull(currentLyricIndex + 1)
                                    val inInterlude = when {
                                        curLine == null -> nextLine != null && (nextLine.timeMs - posNow) > 5000
                                        nextLine == null -> (posNow - curLine.timeMs) > 8000
                                        else -> (nextLine.timeMs - curLine.timeMs) > 15000 && (posNow - curLine.timeMs) > 5000 // 行間が長い間奏だけ。次の行が近づいたら前の行に戻る、をしない
                                    }
                                    Crossfade(
                                        targetState = if (inInterlude) -2 else currentLyricIndex,
                                        animationSpec = tween(durationMillis = 350),
                                        label = "lyricFade"
                                    ) { idx ->
                                        val fadeLineObj = if (idx >= 0) lines.getOrNull(idx) else null
                                        if (fadeLineObj != null && fadeLineObj.words.isNotEmpty()) {
                                            KaraokeLyricText(
                                                line = fadeLineObj,
                                                positionMs = activePositionMs + activeOffsetMs,
                                                sungColor = accentColor,
                                                baseColor = Color.White,
                                                fontSize = fitFontSizeSp(fadeLineObj.text, 15f, screenWidthDp - 116f).sp,
                                                fontWeight = homeLyricWeight,
                                                fontFamily = lyricsFontFamily,
                                                enFontFamily = lyricsEnFontFamily,
                                                letterSpacing = 2.0.sp,
                                                textAlign = TextAlign.Start,
                                                shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 16f)
                                            )
                                        } else {
                                            Text(
                                                text = when {
                                                    idx == -2 -> "♪"
                                                    idx >= 0 -> lines[idx].text
                                                    else -> ""
                                                },
                                                color = Color.White,
                                                fontSize = fitFontSizeSp(
                                                    when {
                                                        idx == -2 -> "♪"
                                                        idx >= 0 -> lines[idx].text
                                                        else -> ""
                                                    },
                                                    15f,
                                                    screenWidthDp - 116f
                                                ).sp,
                                                fontWeight = homeLyricWeight,
                                                letterSpacing = 2.0.sp,
                                                textAlign = TextAlign.Start,
                                                maxLines = 1,
                                                style = LocalTextStyle.current.copy(
                                                    fontFamily = lyricsFontFamily,
                                                    shadow = Shadow(color = Color.White.copy(alpha = 0.85f), blurRadius = 16f)
                                                )
                                            )
                                        }
                                    }
                                    if (translationEnabled && !inInterlude && currentLyricIndex >= 0) {
                                        val tr = activeTranslations?.getOrNull(currentLyricIndex)
                                        if (!tr.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = tr,
                                                color = Color.White.copy(alpha = 0.7f),
                                                fontSize = 11.sp,
                                                letterSpacing = 1.0.sp,
                                                textAlign = TextAlign.Start,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = LocalTextStyle.current.copy(fontFamily = lyricsFontFamily),
                                                modifier = Modifier.padding(end = 76.dp)
                                            )
                                        }
                                    }
                                }
                                lyricsNotFound && notFoundMsgVisible -> {
                                    Text(
                                        text = "歌詞が見つかりませんでした",
                                        color = Color.White.copy(alpha = 0.45f),
                                        fontSize = 12.sp,
                                        letterSpacing = 1.0.sp,
                                        textAlign = TextAlign.Start
                                    )
                                }
                            }
                        }
                    }

                    if (!isRackShown && !pvFullscreen) {
                        MusicSeekBarDisc(
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                                                if (disc3d) {
                                                                transformOrigin = TransformOrigin((animatedDisc2CenterX / screenWidthDp).coerceIn(-2f, 3f), (disc2CenterY / screenHeightDp).coerceIn(-2f, 3f))
                                                                rotationX = 27f + discTiltX.value
                                                                rotationY = discTiltY.value
                                                                cameraDistance = 6.5f * density
                                                            }
                            },
                            playerManager = musicPlayerManager,
                            externalPositionMs = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music.positionMs else null,
                            externalDurationMs = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music.durationMs else null,
                            externalIsPlaying = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music.isPlaying else null,
                            onExternalSeek = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music::seekTo else null,
                            onExternalToggle = if (!isLocalPlayback && music.trackTitle.isNotBlank()) music::togglePlayback else null,
                            focusedTrack = focusedTrackPreview,
                            discCenterXDp = animatedDisc2CenterX,
                            discCenterYDp = disc2CenterY,
                            discRadiusDp = disc2RadiusDp,
                            accentColor = accentColor,
                            accentGlow = accentGlow,
                            emptyState = musicPlayerManager.currentSongUri == null && music.trackTitle.isBlank()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(50f)
                            .graphicsLayer {
                                                                                                if (disc3d) {
                                                                transformOrigin = TransformOrigin((animatedDisc1CenterX / screenWidthDp).coerceIn(-2f, 3f), (disc1CenterY / screenHeightDp).coerceIn(-2f, 3f))
                                                                rotationX = 27f + discTiltX.value
                                                                rotationY = discTiltY.value
                                                                cameraDistance = 6.5f * density
                                                            }
                            }
                    ) {
                        MusicVinylWidget(
                            modifier = Modifier.fillMaxSize(),
                            discCenterXDp = animatedDisc1CenterX,
                            discCenterYDp = disc1CenterY,
                            discRadiusDp = disc1RadiusDp,
                            accentColor = accentColor,
                            subColor = subColor,
                            thirdColor = thirdColor,
                            rainbowGlow = dopagakiMode,
                            artworkTilt3d = disc3d,
                            spinFrozen = isLyricsBrowsing || pvFullscreen,
                            onRackVisibilityChanged = { isRackShown = it },
                            onThemeSettingsRequest = {
                                repo.prefManager.requestSettingsPath("lyrics,music_art,music_theme")
                                changePageWithTransition(0)
                            }
                        )
                    }


                }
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
                            if (isReadyToOpenHiddenList) {
                                Text(
                                    text = "非表示\nリストへ",
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                WhiteSearchIcon(size = 24.dp)
                            }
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
                    LaunchedEffect(librarySortMode, selectedAlbumFilter, selectedArtistFilter) {
                        trackDiscState.rawRotation = 0f
                        coroutineScope.launch { trackDiscState.rotationAnim.snapTo(0f) }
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
                                rainbowGlow = dopagakiMode,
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
                            onFocusChange = { folderSelectedIndex = it }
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

                    val discApps = if (isEditingFolder) {
                        allApps
                    } else {
                        allApps.filter { folderPackages.contains(it.packageName) }
                    }

                    val folderDiscItems = remember(discApps, isEditingFolder) { buildDiscItems(discApps, isEditingFolder, groupOf = { it.initialJapanese.ifBlank { "＃" } }) }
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
                                rainbowGlow = dopagakiMode,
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
                                            onAppClick(app.packageName, discApps)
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


        // 音楽アプリのホームに時計は置かない（2026-12-01 削除決定。時計はランチャー側の役割）

        // --- レイアウト編集モードのUI ---
        if (layoutEditMode && currentLauncherPage == 1) {
            BackHandler(enabled = true) { layoutEditMode = false }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = (195f + pvTopOffset).dp)
                    .offset(x = pvOffsetX.dp)
                    .zIndex(95f)
                    .size(width = 104.dp, height = 44.dp)
                    .background(accentColor.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = {
                                repo.prefManager.setPvOffsetX(pvOffsetX)
                                repo.prefManager.setPvTopOffsetDp(pvTopOffset)
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            pvOffsetX += dragAmount.x / density
                            pvTopOffset = (pvTopOffset + dragAmount.y / density).coerceIn(-120f, 300f)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("PV", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            // 円盤の位置ハンドル（左右どちらの円盤を掴んでも、上下にだけ一緒に動く）
            for ((discCx, discCy, discR) in listOf(
                Triple(animatedDisc1CenterX, disc1CenterY, disc1RadiusDp),
                Triple(animatedDisc2CenterX, disc2CenterY, disc2RadiusDp)
            )) {
                Box(
                    modifier = Modifier
                        .offset(x = (discCx - discR).dp, y = (discCy - discR).dp)
                        .size((discR * 2).dp)
                        .zIndex(93f)
                        .border(2.dp, accentColor.copy(alpha = 0.9f), CircleShape)
                        .background(Color.Black.copy(alpha = 0.15f), CircleShape)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { repo.prefManager.setDiscOffset(0f, discOffsetY) }
                            ) { change, dragAmount ->
                                change.consume()
                                discOffsetY = (discOffsetY + dragAmount.y / density).coerceIn(-250f, 250f)
                            }
                        }
                )
            }
            Box(
                modifier = Modifier
                    .offset(x = (animatedDisc1CenterX - 30f).dp, y = (disc1CenterY - disc1RadiusDp - 20f).dp)
                    .zIndex(94f)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(text = "円盤", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
                    .zIndex(96f)
                    .background(accentColor, RoundedCornerShape(999.dp))
                    .clickable { layoutEditMode = false }
                    .padding(horizontal = 22.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("完了", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "PVと円盤をドラッグで移動できます",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 110.dp)
                    .zIndex(96f)
            )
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
                            musicPlayerManager.cycleRepeatMode()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (accentGlow && musicPlayerManager.repeatMode != 0) {
                        LucideIcon(
                            icon = if (musicPlayerManager.repeatMode == 2) LucideRepeatOne else LucideRepeat,
                            size = 20.dp,
                            color = accentColor,
                            modifier = Modifier.blur(6.dp)
                        )
                    }
                    LucideIcon(
                        icon = if (musicPlayerManager.repeatMode == 2) LucideRepeatOne else LucideRepeat,
                        size = 20.dp,
                        color = if (musicPlayerManager.repeatMode != 0) accentColor else Color.White.copy(alpha = 0.55f)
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
                            musicPlayerManager.toggleShuffle()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (accentGlow && musicPlayerManager.shuffleEnabled) {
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
                        color = if (musicPlayerManager.shuffleEnabled) accentColor else Color.White.copy(alpha = 0.55f)
                    )
                }
            }
        }

        // 歌詞ボタン: 曲名と同じ高さ、画面右側。タップで歌詞全文表示（歌詞が無いときはタグ検索）、長押しで歌詞を再取得
        if (currentLauncherPage == 1 && !isRackShown && !isLyricsBrowsing && (musicPlayerManager.currentSongUri != null || music.trackTitle.isNotBlank())) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topPaddingDp + 48.dp, end = 22.dp)
                    .size(44.dp)
                    .zIndex(95f)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                val lines = activeLyricsLines
                                if (lines == null) {
                                    // 歌詞が取得できていないときは、タグを指定して手動検索できるようにする
                                    showLyricSearch = true
                                } else {
                                    lyricsBrowseStartIndex = lines.indexOfLast {
                                        it.timeMs <= activePositionMs + activeOffsetMs
                                    }.coerceAtLeast(0)
                                    isLyricsBrowsing = true
                                }
                            },
                            onLongPress = {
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
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (accentGlow) {
                    LucideIcon(
                        icon = LucideListMusic,
                        size = 24.dp,
                        color = accentColor,
                        modifier = Modifier.blur(6.dp)
                    )
                }
                LucideIcon(
                    icon = LucideListMusic,
                    size = 24.dp,
                    color = accentColor
                )
            }
        }

        // フルスクリーンボタン: 歌詞ボタンの下。押すと横画面で歌詞だけの画面になる
        if (currentLauncherPage == 1 && !isRackShown && !isLyricsBrowsing && (musicPlayerManager.currentSongUri != null || music.trackTitle.isNotBlank())) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topPaddingDp + 100.dp, end = 22.dp)
                    .size(44.dp)
                    .zIndex(95f)
                    .clickable { pvFullscreen = true },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(
                    icon = LucideMaximize,
                    size = 24.dp,
                    color = accentColor
                )
            }
        }

        // 音質ボタン: フルスクリーンボタンの下。帯域拡張（DSP）のON/OFFと強さをその場で切り替える
        if (currentLauncherPage == 1 && !isRackShown && !isLyricsBrowsing && (musicPlayerManager.currentSongUri != null || music.trackTitle.isNotBlank())) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topPaddingDp + 152.dp, end = 22.dp)
                    .size(44.dp)
                    .zIndex(95f)
                    .clickable { showAudioQualityDialog = true },
                contentAlignment = Alignment.Center
            ) {
                if (accentGlow && bandwidthExtEnabled) {
                    LucideIcon(
                        icon = LucideSparkles,
                        size = 24.dp,
                        color = accentColor,
                        modifier = Modifier.blur(6.dp)
                    )
                }
                LucideIcon(
                    icon = LucideSparkles,
                    size = 24.dp,
                    color = if (bandwidthExtEnabled) accentColor else Color.White.copy(alpha = 0.55f)
                )
            }
        }

        // カラオケモード中は、タブの場所に「全体の歌詞を表示」（標準リストへ戻る。横画面では出さない）
        if (isLyricsBrowsing && karaokeMode && !browseFullscreen) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPaddingDp + 30.dp)
                    .zIndex(300f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE6101728))
                    .pressScale()
                    .clickable { exitKaraokeMode() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "全体の歌詞を表示",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                )
            }
        }
        // 歌詞ページ内の表示切り替えタブ（複数行リスト ⇔ PV）
        if (isLyricsBrowsing && !karaokeMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPaddingDp + 30.dp)
                    .zIndex(300f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE6101728))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to "標準", true to "PV").forEach { (pv, label) ->
                    val selected = browsePvMode == pv
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) accentColor else Color.Transparent)
                            .clickable { exitKaraokeMode(); browsePvMode = pv }
                            .padding(horizontal = 22.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 歌詞ページ左下: カラオケモードのマイクボタン（タブと同じ高さ）
        if (isLyricsBrowsing) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = bottomPaddingDp + 22.dp)
                    .zIndex(300f)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(if (karaokeMode) accentColor else Color(0xE6101728))
                    .pressScale()
                    .clickable { toggleKaraokeMode() },
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(LucideMic, size = 24.dp, color = Color.White)
            }
        }

        // カラオケモード: テロップ表示（下部2行・ワイプ）
        if (isLyricsBrowsing && karaokeMode) {
            Box(modifier = Modifier.fillMaxSize().zIndex(290f)) {
                KaraokeTelopOverlay(
                    lines = activeLyricsLines ?: emptyList(),
                    positionMs = activePositionMs,
                    lyricOffsetMs = activeOffsetMs,
                    fontFamily = lyricsFontFamily,
                    enFontFamily = lyricsEnFontFamily,
                    lyricWeight = pagesLyricWeight,
                    accentColor = accentColor,
                    subColor = effectiveSub,
                    thirdColor = effectiveThird,
                    accentGlow = accentGlow,
                    karaokeUnderlay = karaokeUnderlay,
                    underlayHaloDp = karaokeHalo,
                    artwork = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art,
                    title = activeTitle,
                    artist = activeArtist,
                    topPaddingDp = topPaddingDp,
                    isFullscreen = browseFullscreen,
                    onToggleFullscreen = { browseFullscreen = !browseFullscreen },
                    onClose = { isLyricsBrowsing = false },
                    showControls = !browseFullscreen && isLocalPlayback,
                    vocalCancelLevel = karaokeVcLevel,
                    onVocalCancelLevelChange = { karaokeVcLevel = it; repo.prefManager.setVocalCancelLevel(it) },
                    keySemitones = karaokeKey,
                    onKeySemitonesChange = { karaokeKey = it; repo.prefManager.setKeySemitones(it) }
                )
            }
        }

        // 歌詞フルスクリーン（横画面）: PVモードならPVだけ、1行/複数行モードなら曲名・アーティストと一緒に歌詞を表示
        if ((pvFullscreen && currentLauncherPage == 1) || browsePvMode) {
            LyricsFullscreenOverlay(
                lines = activeLyricsLines,
                positionMs = activePositionMs,
                lyricOffsetMs = activeOffsetMs,
                displayMode = if (browsePvMode) "video" else lyricsDisplayMode,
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
                onClose = { if (browsePvMode) browsePvMode = false else pvFullscreen = false },
                dopagaki = dopagakiMode,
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
                                        var accumulatedDy = 0f
                                        var currentStepCount = if (isIndexWheel) {
                                            (-indexDiscState.rawRotation / stepAngle).roundToInt()
                                        } else {
                                            (-folderDiscState.rawRotation / folderStepAngle).roundToInt().coerceIn(0, folderItemsWithNew.size - 1)
                                        }
                                        val stepThreshold = 40f // スワイプの感度調整

                                        drag(down.id) { change ->
                                            change.consume()
                                            if (isIndexWheel) indexDiscState.isScrolling = true
                                            val pos = change.position
                                            if (currentLauncherPage == 2 && !isEditingFolder) {
                                                val shouldOpen = pos.x >= size.width * 0.78f
                                                if (shouldOpen != isReadyToOpenHiddenList) {
                                                    isReadyToOpenHiddenList = shouldOpen
                                                    if (shouldOpen) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                }
                                            }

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
                                                    if (folderItemsWithNew.isNotEmpty()) {
                                                        val minFolderRotation = -((folderItemsWithNew.size - 1) * folderStepAngle).coerceAtLeast(0f)
                                                        val maxFolderRotation = 0f
                                                        val clampedStep = currentStepCount.coerceIn(0, folderItemsWithNew.size - 1)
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
                                                    if (folderItemsWithNew.isNotEmpty()) {
                                                        val minFolderRotation = -((folderItemsWithNew.size - 1) * folderStepAngle).coerceAtLeast(0f)
                                                        val maxFolderRotation = 0f
                                                        val clampedStep = currentStepCount.coerceIn(0, folderItemsWithNew.size - 1)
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

                                        // 指を離した瞬間
                                        if (currentLauncherPage == 2 && !isEditingFolder) {
                                            if (isReadyToOpenHiddenList) {
                                                if (repo.prefManager.isUsePasscodeForHidden()) {
                                                    showPasscodeDialog = true
                                                } else {
                                                    isHideMode = true
                                                }
                                            }
                                            isReadyToOpenHiddenList = false
                                        }

                                        if (currentLauncherPage == 3 && folderItemsWithNew.isNotEmpty()) {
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
                    .padding(top = topPaddingDp + 48.dp)
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                if (isHideMode) {
                    Row(
                        modifier = Modifier
                            .width(320.dp)
                            .height(48.dp)
                            .background(Color(0x99101728), RoundedCornerShape(16.dp))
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
                            cursorBrush = SolidColor(Color(0xFF88C0FF)),
                            modifier = Modifier.weight(1f).onFocusChanged { if (it.isFocused) searchPanelOpen = true }
                        ) { innerTextField ->
                            Box(contentAlignment = Alignment.Center) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "曲を検索…",
                                        color = Color.Gray.copy(alpha = 0.7f),
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                innerTextField()
                            }
                        }

                        if (searchQuery.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(12.dp))
                            LucideIcon(
                                icon = LucideX,
                                size = 16.dp,
                                color = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .clickable { searchQuery = "" }
                                    .padding(4.dp)
                            )
                        }
                    }
                }
            }
        }

        // --- 検索の行き先パネル（ローカル / 外部サービス） ---
        if (currentLauncherPage == 2 && searchPanelOpen && !isHideMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topPaddingDp + 102.dp)
                    .zIndex(240f),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .background(Color(0xE6101728), RoundedCornerShape(16.dp))
                        .padding(vertical = 6.dp)
                ) {
                    val destinations = listOf(
                        "local" to "このデバイス内で検索",
                        "spotify" to "Spotifyで検索",
                        "ytmusic" to "YouTube Musicで検索",
                        "youtube" to "YouTubeで検索",
                        "apple" to "Apple Musicで検索",
                        "soundcloud" to "SoundCloudで検索",
                        "niconico" to "ニコニコ動画で検索"
                    )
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
                    .padding(top = topPaddingDp + 106.dp)
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    modifier = Modifier
                        .width(320.dp)
                        .height(48.dp)
                        .padding(horizontal = 16.dp),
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
                    .padding(top = topPaddingDp + 164.dp)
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
                    .padding(top = topPaddingDp + 164.dp)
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
                    .padding(top = topPaddingDp + 48.dp)
                    .zIndex(150f),
                contentAlignment = Alignment.TopCenter
            ) {
                if (selectedFolderId == "NEW_FOLDER") {
                    Row(
                        modifier = Modifier
                            .width(320.dp)
                            .height(48.dp)
                            .background(Color(0x99101728), RoundedCornerShape(16.dp))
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
                            cursorBrush = SolidColor(Color(0xFF88C0FF)),
                            modifier = Modifier.weight(1f)
                        ) { innerTextField ->
                            Box(contentAlignment = Alignment.Center) {
                                if (newFolderNameInput.isEmpty()) {
                                    Text(
                                        text = "新規フォルダ名を入力...",
                                        color = Color.Gray.copy(alpha = 0.7f),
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
                            .height(48.dp)
                            .background(Color(0x99101728), RoundedCornerShape(16.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isEditingFolder) {
                            // 編集モード中: 左半分 = 適用、右半分 = キャンセル
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable {
                                        val name = editingFolderNameInput.ifBlank { selectedFolderName }
                                        repo.prefManager.saveFolder(selectedFolderId, name, editingSelectedPackages.toList())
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

        // --- 画面上部 フォルダ名編集欄 (編集モード中) ---
        if (currentLauncherPage == 3 && isEditingFolder) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topPaddingDp + 102.dp)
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
                message = "左の円を長押ししたまま、画面の右端までグッとスワイプすると、パスコード認証を経て「非表示アプリリスト」を開くことができます。",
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
            BlurDialog(onDismissRequest = { showAudioQualityDialog = false }) {
                BlurDialogTitle(text = "音質")
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        bandwidthExtEnabled = !bandwidthExtEnabled
                        repo.prefManager.setBandwidthExtensionEnabled(bandwidthExtEnabled)
                        if (bandwidthExtEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("帯域拡張（DSP）", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        if (bandwidthExtEnabled) "ON" else "OFF",
                        color = if (bandwidthExtEnabled) accentColor else Color.White.copy(alpha = 0.5f),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                }
                Text("強さ", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Slider(
                    value = bandwidthExtLevel,
                    onValueChange = { v ->
                        bandwidthExtLevel = v
                        repo.prefManager.setBandwidthExtensionLevel(v)
                    },
                    valueRange = 0f..1f,
                    enabled = bandwidthExtEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        vocalCancelEnabled = !vocalCancelEnabled
                        repo.prefManager.setVocalCancelEnabled(vocalCancelEnabled)
                        if (vocalCancelEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ボーカルキャンセル", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        if (vocalCancelEnabled) "ON" else "OFF",
                        color = if (vocalCancelEnabled) accentColor else Color.White.copy(alpha = 0.5f),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                }
                Text("強さ", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Slider(
                    value = vocalCancelLevel,
                    onValueChange = { v ->
                        vocalCancelLevel = v
                        repo.prefManager.setVocalCancelLevel(v)
                    },
                    valueRange = 0f..1f,
                    enabled = vocalCancelEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        cassetteEnabled = !cassetteEnabled
                        repo.prefManager.setCassetteModeEnabled(cassetteEnabled)
                        if (cassetteEnabled && bitPerfectEnabled) { bitPerfectEnabled = false; repo.prefManager.setBitPerfectEnabled(false) }
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("カセットモード", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        if (cassetteEnabled) "ON" else "OFF",
                        color = if (cassetteEnabled) accentColor else Color.White.copy(alpha = 0.5f),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                }
                Text("劣化ぐあい", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Slider(
                    value = cassetteLevel,
                    onValueChange = { v ->
                        cassetteLevel = v
                        repo.prefManager.setCassetteLevel(v)
                    },
                    valueRange = 0f..1f,
                    enabled = cassetteEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )
                Text("再生速度", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Slider(
                        value = playbackSpeed,
                        onValueChange = { v ->
                            playbackSpeed = v
                            repo.prefManager.setPlaybackSpeed(v)
                            musicPlayerManager.applyPlaybackTuning()
                        },
                        valueRange = 0.5f..1.5f,
                        enabled = !bitPerfectEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(String.format("%.2f倍", playbackSpeed), color = Color.White, fontSize = 13.sp)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("キー", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        "−",
                        color = if (keySemitones > -6 && !bitPerfectEnabled) accentColor else Color.White.copy(alpha = 0.35f),
                        fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(enabled = !bitPerfectEnabled) {
                            if (keySemitones > -6) {
                                keySemitones -= 1
                                repo.prefManager.setKeySemitones(keySemitones)
                                musicPlayerManager.applyPlaybackTuning()
                            }
                        }.padding(horizontal = 14.dp)
                    )
                    Text(
                        when { keySemitones > 0 -> "+$keySemitones"; keySemitones < 0 -> "$keySemitones"; else -> "±0" },
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        "+",
                        color = if (keySemitones < 6 && !bitPerfectEnabled) accentColor else Color.White.copy(alpha = 0.35f),
                        fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(enabled = !bitPerfectEnabled) {
                            if (keySemitones < 6) {
                                keySemitones += 1
                                repo.prefManager.setKeySemitones(keySemitones)
                                musicPlayerManager.applyPlaybackTuning()
                            }
                        }.padding(horizontal = 14.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        bitPerfectEnabled = !bitPerfectEnabled
                        repo.prefManager.setBitPerfectEnabled(bitPerfectEnabled)
                        if (bitPerfectEnabled) {
                            bandwidthExtEnabled = false; repo.prefManager.setBandwidthExtensionEnabled(false)
                            vocalCancelEnabled = false; repo.prefManager.setVocalCancelEnabled(false)
                            cassetteEnabled = false; repo.prefManager.setCassetteModeEnabled(false)
                        }
                        musicPlayerManager.applyPlaybackTuning()
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ビットパーフェクト", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        if (bitPerfectEnabled) "ON" else "OFF",
                        color = if (bitPerfectEnabled) accentColor else Color.White.copy(alpha = 0.5f),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                }
                if (bitPerfectEnabled) {
                    val outRate = musicPlayerManager.exoPlayer.audioFormat?.sampleRate ?: 0
                    Text(
                        if (outRate > 0) "出力サンプルレート: ${outRate} Hz（DSP全バイパス中）" else "DSP全バイパス中",
                        color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp
                    )
                }
                BlurDialogButtonRow(
                    confirmText = "閉じる",
                    onConfirm = { showAudioQualityDialog = false },
                    confirmColor = accentColor
                )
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
                    // 歌詞ブラウズ中: 歌詞全文をラック表示のように上から下へ並べる
                    if (isLyricsBrowsing) {
                        val timingSaveLocal: ((String, (String) -> Unit) -> Unit)? = if (isLocalPlayback) {
                            { text: String, report: (String) -> Unit ->
                                val localPath = musicPlayerManager.queue.getOrNull(musicPlayerManager.currentQueueIndex)?.filePath ?: ""
                                report(if (LyricsManager.saveLocalLrcFile(localPath, text)) "OK" else "保存できませんでした")
                            }
                        } else null
                        LyricsBrowseOverlay(
                            lines = activeLyricsLines ?: emptyList(),
                            emptyMessage = when {
                                activeLyricsLines != null -> ""
                                activeLyricsLoading -> "取得中…"
                                else -> "歌詞なし"
                            },
                            startIndex = lyricsBrowseStartIndex,
                            positionMs = activePositionMs,
                            lyricOffsetMs = activeOffsetMs,
                            onOffsetChange = { newOffset ->
                                if (isLocalPlayback) {
                                    lyricOffsetMs = newOffset
                                    repo.prefManager.setLyricOffsetMs(activeTitle, activeArtist, newOffset)
                                } else {
                                    music.lyricOffsetMs = newOffset
                                    repo.prefManager.setLyricOffsetMs(music.trackTitle, music.trackArtist, newOffset)
                                }
                            },
                            fontFamily = lyricsFontFamily,
                            lyricWeight = pagesLyricWeight,
                            accentColor = accentColor,
                            subColor = effectiveSub,
                            thirdColor = effectiveThird,
                            accentGlow = accentGlow && !karaokeUnderlay,
                            topPaddingDp = topPaddingDp,
                            source = activeLyricsSource,
                            translationEnabled = translationEnabled,
                            translations = activeTranslations,
                            onToggleTranslation = {
                                translationEnabled = !translationEnabled
                                repo.prefManager.setLyricTranslationEnabled(translationEnabled)
                            },
                            reverseScroll = repo.prefManager.isReverseScroll(),
                            onSeek = { pos -> if (isLocalPlayback) musicPlayerManager.seekTo(pos) else music.seekTo(pos) },
                            onRefresh = {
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
                                isLyricsBrowsing = false
                            },
                            onOpenSearch = { showLyricSearch = true },
                            enFontFamily = lyricsEnFontFamily,
                            uiFontFamily = currentFontFamily,
                            onSaveEditedLyrics = { editedText ->
                                LyricsManager.saveEditedLyrics(context, activeTitle, activeArtist, activeAlbum, editedText)
                                if (isLocalPlayback) lyricsRefreshTick++ else music.refreshLyrics()
                            },
                            onPublishLyrics = { lrcText, report ->
                                coroutineScope.launch {
                                    val err = LyricsManager.publishToLrclib(
                                        activeTitle, activeArtist, activeAlbum,
                                        (activeDurationMs / 1000).toInt(), lrcText
                                    )
                                    report(if (err == null) "OK" else err)
                                }
                            },
                            isPlaying = if (isLocalPlayback) musicPlayerManager.isPlaying else music.isPlaying,
                            onPlayPause = { if (isLocalPlayback) musicPlayerManager.togglePlayPause() else music.togglePlayback() },
                            durationMs = activeDurationMs,
                            isLocal = isLocalPlayback,
                            playbackSpeed = repo.prefManager.getPlaybackSpeed(),
                            onSetSpeed = { repo.prefManager.setPlaybackSpeed(it) },
                            onSaveLocalLrc = timingSaveLocal,
                            artwork = if (isLocalPlayback) musicPlayerManager.currentAlbumArt else music.art,
                            trackTitle = activeTitle,
                            trackArtist = activeArtist,
                            isFullscreen = browseFullscreen,
                            onToggleFullscreen = { browseFullscreen = !browseFullscreen },
                            dopagaki = dopagakiMode,
                            onToggleDopagaki = {
                                dopagakiMode = !dopagakiMode
                                repo.prefManager.setDopagakiEnabled(dopagakiMode)
                            },
                            pvEnabled = pvEnabled,
                            onTogglePv = {
                                pvEnabled = !pvEnabled
                                repo.prefManager.setPvEnabled(pvEnabled)
                            },
                            homeLyricsEnabled = lyricsMasterEnabled,
                            onToggleHomeLyrics = {
                                lyricsMasterEnabled = !lyricsMasterEnabled
                                repo.prefManager.setLyricsEnabled(lyricsMasterEnabled)
                            },
                            karaokeUnderlay = karaokeUnderlay,
                            onToggleKaraokeUnderlay = {
                                karaokeUnderlay = !karaokeUnderlay
                                repo.prefManager.setKaraokeUnderlayEnabled(karaokeUnderlay)
                            },
                            boldEnabled = lyricsBoldUi,
                            onToggleBold = {
                                lyricsBoldUi = !lyricsBoldUi
                                repo.prefManager.setLyricsBold(lyricsBoldUi)
                            },
                            boldScope = boldScopeUi,
                            onBoldScopeChange = { s ->
                                boldScopeUi = s
                                repo.prefManager.setLyricsBoldScope(s)
                            },
                            underlayHaloDp = karaokeHalo,
                            onClose = { isLyricsBrowsing = false }
                        )
                    }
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
@Composable
fun NameYomiDialog(
    name: String,
    kindLabel: String,
    currentYomi: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var yomi by remember { mutableStateOf(currentYomi) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$kindLabel の読み仮名") },
        text = {
            Column {
                Text(name, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = yomi,
                    onValueChange = { yomi = it },
                    label = { Text("読み仮名（ひらがな）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "並び替えと頭文字の判定に使います。空にして保存すると登録を消します。",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(yomi) }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("キャンセル") }
        }
    )
}

// 複数行モードの歌詞表示（VerifyError 予防のため MainLauncherScreen から切り出したトップレベル関数）
@Composable
private fun MusicMultiLineLyrics(
    lines: List<LyricLine>,
    positionMs: Long,
    lyricOffsetMs: Long,
    translationEnabled: Boolean,
    translations: List<String>?,
    fontFamily: FontFamily?,
    enFontFamily: FontFamily? = null,
    lyricWeight: FontWeight,
    accentColor: Color,
    screenWidthDp: Float
) {
    val mPos = positionMs + lyricOffsetMs
    val mRaw = lines.indexOfLast { it.timeMs <= mPos }
    val mCur = lines.getOrNull(mRaw)
    val mNext = lines.getOrNull(mRaw + 1)
    val mInterlude = when {
        mCur == null -> true
        mNext == null -> (mPos - mCur.timeMs) > 8000
        else -> (mNext.timeMs - mCur.timeMs) > 15000 && (mPos - mCur.timeMs) > 5000
    }
    Crossfade(targetState = mRaw, animationSpec = tween(250), label = "multiLyrics") { rawIdx ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 215.dp)
        ) {
            val prevText = lines.getOrNull(rawIdx - 1)?.text
            val curText = lines.getOrNull(rawIdx)?.text
            val nextText = lines.getOrNull(rawIdx + 1)?.text
            if (prevText != null) {
                Text(prevText, color = Color.White.copy(alpha = 0.45f), fontSize = fitFontSizeSp(prevText, 18f, screenWidthDp - 48f).sp, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 0.dp))
                if (translationEnabled) {
                    val trP = translations?.getOrNull(rawIdx - 1)
                    if (!trP.isNullOrBlank()) {
                        Text(trP, color = Color.White.copy(alpha = 0.35f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily))
                    }
                }
            } else {
                Spacer(Modifier.height(24.dp))
            }
            Spacer(Modifier.height(16.dp))
            val curLineObj = lines.getOrNull(rawIdx)
            if (!mInterlude && curLineObj != null && curLineObj.words.isNotEmpty()) {
                KaraokeLyricText(
                    line = curLineObj,
                    positionMs = positionMs + lyricOffsetMs,
                    sungColor = accentColor,
                    baseColor = Color.White,
                    fontSize = fitFontSizeSp(curLineObj.text, 30f, screenWidthDp - 76f).sp,
                    fontWeight = lyricWeight,
                    fontFamily = fontFamily,
                    enFontFamily = enFontFamily,
                    letterSpacing = 3.sp,
                    shadow = Shadow(color = accentColor.copy(alpha = 0.8f), blurRadius = 16f),
                    modifier = Modifier.padding(start = 28.dp)
                )
            } else {
                Text(
                    text = if (mInterlude) "♪" else (curText ?: ""),
                    color = Color.White,
                    fontSize = fitFontSizeSp(if (mInterlude) "♪" else (curText ?: ""), 30f, screenWidthDp - 76f).sp,
                    fontWeight = lyricWeight,
                    letterSpacing = 3.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = LocalTextStyle.current.copy(fontFamily = fontFamily, shadow = Shadow(color = accentColor.copy(alpha = 0.8f), blurRadius = 16f)),
                    modifier = Modifier.padding(start = 28.dp)
                )
            }
            if (translationEnabled && !mInterlude) {
                val trC = translations?.getOrNull(rawIdx)
                if (!trC.isNullOrBlank()) {
                    Text(trC, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 28.dp, top = 4.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            if (nextText != null) {
                Text(nextText, color = Color.White.copy(alpha = 0.45f), fontSize = fitFontSizeSp(nextText, 18f, screenWidthDp - 104f).sp, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 56.dp))
                if (translationEnabled) {
                    val trN = translations?.getOrNull(rawIdx + 1)
                    if (!trN.isNullOrBlank()) {
                        Text(trN, color = Color.White.copy(alpha = 0.35f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = fontFamily), modifier = Modifier.padding(start = 56.dp))
                    }
                }
            }
        }
    }
}
