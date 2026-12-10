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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import android.view.View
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
import androidx.compose.ui.hapticfeedback.HapticFeedback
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
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * ライブラリページ（2）とフォルダページ（3）のタッチ操作パネル〜上部レイヤー（M196 で Main から切り出し）。
 * Main の巨大ラムダの Method too large 対策で、コードはそのまま移し、動作は変えていない。
 * 書き換える状態は MutableState ごと受け取り、この中では Main と同じ名前で委譲して使う。
 */
@Composable
fun LibraryFolderLayer(
    accentColor: Color,
    topPaddingDp: Dp,
    bottomPaddingDp: Dp,
    headerTopDp: Dp,
    currentLauncherPage: Int,
    isTransitioning: Boolean,
    repo: AppRepository,
    coroutineScope: CoroutineScope,
    haptic: HapticFeedback,
    keyboardController: SoftwareKeyboardController?,
    view: View,
    folderDiscState: DiscCarouselState,
    indexDiscState: DiscCarouselState,
    folderNavEntries: List<FolderNavEntry>,
    folderStepAngle: Float,
    stepAngle: Float,
    foldersMap: Map<String, Pair<String, List<String>>>,
    selectedFolderId: String?,
    selectedFolderName: String,
    searchDestSel: Set<String>,
    refreshApps: () -> Unit,
    onFolderEntryActivate: (String) -> Unit,
    onFolderBack: () -> Unit,
    folderBackEnabled: Boolean,
    folderDiscCenterXDp: Float,
    folderDiscCenterYDp: Float,
    folderChipLabel: String?,
    folderDescText: String,
    changePageWithTransition: (Int) -> Unit,
    openExternalSearch: (String) -> Unit,
    // 「設定を検索」: クエリを引き継いで設定画面へ（M304）
    onSearchInSettings: (String) -> Unit = {},
    searchQueryState: MutableState<String>,
    searchPanelOpenState: MutableState<Boolean>,
    librarySortState: LibrarySortState,
    selectedAlbumFilterState: MutableState<String?>,
    selectedArtistFilterState: MutableState<String?>,
    isSearchActiveState: MutableState<Boolean>,
    searchDestJumpKeyState: MutableState<Int>,
    showDeleteFolderDialogState: MutableState<Boolean>,
    showPlaylistReorderDialogState: MutableState<Boolean>,
    isEditingFolderState: MutableState<Boolean>,
    editingFolderNameInputState: MutableState<String>,
    editingSelectedPackagesState: MutableState<Set<String>>,
    isHideModeState: MutableState<Boolean>,
    showPasscodeDialogState: MutableState<Boolean>,
    indexTapCountState: MutableIntState,
    lastIndexTapMsState: MutableLongState,
    newFolderNameInputState: MutableState<String>,
    isHoldingFolderWheelState: MutableState<Boolean>,
    isHoldingLeftState: MutableState<Boolean>,
    // リスト式のときは左のリスト自身がタップを受けるため、左半分のジェスチャを無効化する（M518）
    libraryListStyle: Boolean = false,
    folderListStyle: Boolean = false,
) {
    var searchQuery by searchQueryState
    var searchPanelOpen by searchPanelOpenState
    var selectedAlbumFilter by selectedAlbumFilterState
    var selectedArtistFilter by selectedArtistFilterState
    var isSearchActive by isSearchActiveState
    var searchDestJumpKey by searchDestJumpKeyState
    var showDeleteFolderDialog by showDeleteFolderDialogState
    var showPlaylistReorderDialog by showPlaylistReorderDialogState
    var isEditingFolder by isEditingFolderState
    var editingFolderNameInput by editingFolderNameInputState
    var editingSelectedPackages by editingSelectedPackagesState
    var isHideMode by isHideModeState
    var showPasscodeDialog by showPasscodeDialogState
    var indexTapCount by indexTapCountState
    var lastIndexTapMs by lastIndexTapMsState
    var newFolderNameInput by newFolderNameInputState
    var isHoldingFolderWheel by isHoldingFolderWheelState
    var isHoldingLeft by isHoldingLeftState

    // フォルダ階層の戻る（M200/M201）: 端末の戻る操作でも階層を戻れるようにする
    BackHandler(enabled = currentLauncherPage == 3 && folderBackEnabled) {
        onFolderBack()
    }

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
                    // M244: indexDiscState は索引の文字数が変わると作り直されるため、キーに含めて
                    // ジェスチャ側も新しい状態インスタンスを掴み直す（古い状態を回し続けて索引操作が死ぬのを防ぐ）
                    .pointerInput(currentLauncherPage, isEditingFolder, folderNavEntries, indexDiscState) {
                        awaitPointerEventScope {
                            try {
                                while (true) {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    // リスト式（M518／M519）: 左のリストがタップを受けるので、このジェスチャは
                                    // 一切消費せず、指が離れるまで素通しで待つ（drag() は内部で消費するため使わない）
                                    if ((currentLauncherPage == 2 && libraryListStyle) ||
                                        (currentLauncherPage == 3 && !isEditingFolder && folderListStyle)
                                    ) {
                                        var allUp = false
                                        while (!allUp) {
                                            val ev = awaitPointerEvent()
                                            allUp = ev.changes.none { it.pressed }
                                        }
                                        continue
                                    }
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
                                        if (isIndexWheel) indexDiscState.isScrolling = true else folderDiscState.isScrolling = true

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

                                    // フォルダ項目のタップ（M206）: 左円の clickable はこのドラッグ検出に
                                    // タップを食われて発火しないため、タップ位置から項目を求める
                                    // （DiscTouchHalf と同じ角度計算）。フォーカス中の項目なら決定し、
                                    // それ以外はその項目へ移動するだけ（設定の円と同じ挙動）
                                    if (currentLauncherPage == 3 && !isEditingFolder && folderNavEntries.isNotEmpty()) {
                                        val heldMs = System.currentTimeMillis() - downTimeMs
                                        if (maxDist < 14f && heldMs < 300L) {
                                            val centerYDp = folderDiscCenterYDp - (topPaddingDp.value + 60f)
                                            val dxDp = down.position.x / density - folderDiscCenterXDp
                                            val dyDp = down.position.y / density - centerYDp
                                            val distDp = sqrt(dxDp * dxDp + dyDp * dyDp)
                                            var tappedIndex: Int? = null
                                            if (distDp >= 165f * 0.55f && distDp <= 165f * 1.65f) {
                                                val tapDeg = Math.toDegrees(atan2(dyDp.toDouble(), dxDp.toDouble())).toFloat()
                                                val rot = folderDiscState.rotationAnim.value
                                                var bestDiff = Float.MAX_VALUE
                                                for (i in folderNavEntries.indices) {
                                                    var diff = (tapDeg - (i * folderStepAngle + rot)) % 360f
                                                    if (diff > 180f) diff -= 360f
                                                    if (diff < -180f) diff += 360f
                                                    val ad = abs(diff)
                                                    if (ad <= folderStepAngle * 0.5f && ad < bestDiff) {
                                                        bestDiff = ad
                                                        tappedIndex = i
                                                    }
                                                }
                                            }
                                            val ti = tappedIndex
                                            if (ti != null) {
                                                folderDiscState.pulseTap(ti)
                                                if (ti == currentStepCount.coerceIn(0, folderNavEntries.size - 1)) {
                                                    folderNavEntries.getOrNull(ti)?.id?.let { onFolderEntryActivate(it) }
                                                } else {
                                                    val targetRotation = (-ti * folderStepAngle).coerceIn(-((folderNavEntries.size - 1) * folderStepAngle).coerceAtLeast(0f), 0f)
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

    // --- 非表示リストを閉じるボタン（検索欄は M218 でヘッダー側へ移設） ---
    if (currentLauncherPage == 2 && isHideMode) {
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
            }
        }
    }

    // --- 検索の行き先パネル（M304: 共通部品 SearchDestinationPanel。フォルダページでも出す＝旧M302） ---
    if ((currentLauncherPage == 2 || currentLauncherPage == 3) && searchPanelOpen && searchQuery.isNotEmpty() && !isHideMode) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topPaddingDp + 112.dp)
                .zIndex(240f),
            contentAlignment = Alignment.TopCenter
        ) {
            SearchDestinationPanel(
                accentColor = accentColor,
                destinations = listOf(
                    SearchDestination("local", "このデバイス内で検索"),
                    SearchDestination("settings", "アプリ内設定を検索")
                ) + searchExternalDestinations(searchDestSel),
                onSelect = { kind ->
                    when (kind) {
                        "settings" -> {
                            searchPanelOpen = false
                            onSearchInSettings(searchQuery)
                        }
                        "local" -> searchPanelOpen = false
                        else -> {
                            openExternalSearch(kind)
                            searchPanelOpen = false
                        }
                    }
                },
                onOpenDestSettings = {
                    searchPanelOpen = false
                    searchDestJumpKey++
                    changePageWithTransition(0)
                }
            )
        }
    }

    // --- 一覧ページ: 並び替えバー（左=並び順ドロップダウン、右=昇順/降順） ---
    var sortMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(currentLauncherPage) { sortMenuOpen = false }
    if (currentLauncherPage == 2 && !isHideMode) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(150f),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.padding(top = headerTopDp + 66.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Row(
                modifier = Modifier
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
                            // M381: 巡回はやめ、タップでドロップダウンを開閉する
                            sortMenuOpen = !sortMenuOpen
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        when {
                            selectedAlbumFilter != null && !librarySortState.albumByTitle -> LucideIcon(LucideListOrdered, 16.dp, Color.White.copy(alpha = 0.85f))
                            selectedAlbumFilter != null -> LucideIcon(LucideListMusic, 16.dp, Color.White.copy(alpha = 0.85f))
                            librarySortState.mode == "artist" -> LucideIcon(LucideMic, 16.dp, Color.White.copy(alpha = 0.85f))
                            librarySortState.mode == "album" -> Box(modifier = Modifier.size(19.dp)) { DiscGlyph("disc", Color.White.copy(alpha = 0.85f)) }
                            librarySortState.mode == "added" -> LucideIcon(LucideCalendar, 16.dp, Color.White.copy(alpha = 0.85f))
                            librarySortState.mode == "usage" -> LucideIcon(LucidePlay, 16.dp, Color.White.copy(alpha = 0.85f))
                            librarySortState.mode == "recent" -> LucideIcon(LucideTimer, 16.dp, Color.White.copy(alpha = 0.85f))
                            else -> LucideIcon(LucideListMusic, 16.dp, Color.White.copy(alpha = 0.85f))
                        }
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = when {
                                selectedAlbumFilter != null && !librarySortState.albumByTitle -> "トラック順"
                                selectedAlbumFilter != null -> "曲名"
                                librarySortState.mode == "artist" -> "アーティスト"
                                librarySortState.mode == "album" -> "アルバム"
                                librarySortState.mode == "added" -> "追加日"
                                librarySortState.mode == "usage" -> "再生数順"
                                librarySortState.mode == "recent" -> "最近再生順"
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
                            librarySortState.descending = !librarySortState.descending
                            repo.prefManager.setLibrarySortDescending(librarySortState.descending)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LucideIcon(if (librarySortState.descending) LucideArrowDown else LucideArrowUp, 16.dp, accentColor)
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = if (librarySortState.descending) "降順" else "昇順",
                            color = accentColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            // 並び順ドロップダウン（M381）: バーの真下にスライドして出現し、タップで即ジャンプ
            AnimatedVisibility(
                visible = sortMenuOpen,
                enter = slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it / 2 }) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(vertical = 6.dp)
                ) {
                    val itemIcon: @Composable (String, Color) -> Unit = { mode, c ->
                        when (mode) {
                            "artist" -> LucideIcon(LucideMic, 18.dp, c)
                            "album" -> Box(modifier = Modifier.size(21.dp)) { DiscGlyph("disc", c) }
                            "added" -> LucideIcon(LucideCalendar, 18.dp, c)
                            "usage" -> LucideIcon(LucidePlay, 18.dp, c)
                            "recent" -> LucideIcon(LucideTimer, 18.dp, c)
                            "track" -> LucideIcon(LucideListOrdered, 18.dp, c)
                            else -> LucideIcon(LucideListMusic, 18.dp, c)
                        }
                    }
                    if (selectedAlbumFilter != null) {
                        // アルバム内は「トラック順／曲名」の2択（M242 の切替をドロップダウン化）
                        SortMenuRow(
                            icon = { itemIcon("track", if (!librarySortState.albumByTitle) accentColor else Color.White.copy(alpha = 0.85f)) },
                            label = "トラック順",
                            selected = !librarySortState.albumByTitle,
                            accentColor = accentColor
                        ) {
                            librarySortState.albumByTitle = false
                            sortMenuOpen = false
                        }
                        SortMenuRow(
                            icon = { itemIcon("title", if (librarySortState.albumByTitle) accentColor else Color.White.copy(alpha = 0.85f)) },
                            label = "曲名",
                            selected = librarySortState.albumByTitle,
                            accentColor = accentColor
                        ) {
                            librarySortState.albumByTitle = true
                            sortMenuOpen = false
                        }
                    } else {
                        for ((mode, label) in listOf(
                            "title" to "曲名",
                            "artist" to "アーティスト",
                            "album" to "アルバム",
                            "added" to "追加日",
                            "usage" to "再生数順",
                            "recent" to "最近再生順"
                        )) {
                            val sel = librarySortState.mode == mode
                            SortMenuRow(
                                icon = { itemIcon(mode, if (sel) accentColor else Color.White.copy(alpha = 0.85f)) },
                                label = label,
                                selected = sel,
                                accentColor = accentColor
                            ) {
                                if (mode != librarySortState.mode) {
                                    librarySortState.mode = mode
                                    selectedAlbumFilter = null
                                    selectedArtistFilter = null
                                    repo.prefManager.setLibrarySortMode(mode)
                                    AppRepository.invalidateCache()
                                    refreshApps()
                                }
                                sortMenuOpen = false
                            }
                        }
                    }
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
                    modifier = Modifier.clickable { librarySortState.filterClearKind = "album"; librarySortState.filterClearCount++ }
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
                    modifier = Modifier.clickable { librarySortState.filterClearKind = "artist"; librarySortState.filterClearCount++ }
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
            if (folderChipLabel != null && selectedFolderId == null) {
                // 現在の階層を示すチップ（M206、設定と同じ DiscInfoChip。タップで1つ戻る）
                DiscInfoChip(
                    label = "‹ $folderChipLabel",
                    accentColor = accentColor,
                    onClick = { onFolderBack() }
                )
            } else if (selectedFolderId == "NEW_FOLDER") {
                // 新規作成はポップアップ（M274）で行うため、ヘッダーの入力欄は廃止。ここは空けておく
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

    // --- 説明エリア（M206、設定と同じ体裁）: フォーカス中の項目の説明を上部バー/チップの下に出す ---
    if (currentLauncherPage == 3 && folderDescText.isNotBlank()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(150f)
                .padding(top = headerTopDp + 66.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Text(
                text = folderDescText,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(330.dp)
            )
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
    // フォルダ階層内（検索・編集中でないとき）は階層戻るの BackHandler を優先する（M206）
    BackHandler(enabled = (currentLauncherPage != 1 || isSearchActive || isEditingFolder) && !(currentLauncherPage == 3 && folderBackEnabled && !isSearchActive && !isEditingFolder)) {
        if (isEditingFolder) {
            isEditingFolder = false
        } else if (searchPanelOpen) {
            searchPanelOpen = false
            searchQuery = ""
            keyboardController?.hide()
        } else if (isSearchActive) {
            isSearchActive = false
            searchQuery = ""
            keyboardController?.hide()
        } else if (currentLauncherPage != 1) {
            changePageWithTransition(1)
        }
    }
}

/** ソートドロップダウンの1行（M381） */
@Composable
private fun SortMenuRow(
    icon: @Composable () -> Unit,
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .pressScale(0.98f)
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            color = if (selected) accentColor else Color.White.copy(alpha = 0.85f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
