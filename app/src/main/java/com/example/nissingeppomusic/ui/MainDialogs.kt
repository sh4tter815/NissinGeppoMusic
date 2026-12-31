package com.example.nissingeppomusic.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.data.BgCrop
import com.example.nissingeppomusic.data.ArtistInfoManager
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.data.MusicRepository
import com.example.nissingeppomusic.data.ThumbnailManager
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.BlurDialogButtonRow
import com.example.nissingeppomusic.ui.components.BlurDialogTitle
import com.example.nissingeppomusic.ui.components.LucideDisc
import com.example.nissingeppomusic.ui.components.LucideImage
import com.example.nissingeppomusic.ui.components.LucideDraw
import com.example.nissingeppomusic.ui.components.LucideFolder
import com.example.nissingeppomusic.ui.components.LucideHeart
import com.example.nissingeppomusic.ui.components.LucideListMusic
import com.example.nissingeppomusic.ui.components.LucideUser
import com.example.nissingeppomusic.ui.components.LucideTrash
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideMusic
import com.example.nissingeppomusic.ui.components.LucidePlay
import com.example.nissingeppomusic.ui.components.LucideX
import com.example.nissingeppomusic.ui.components.pressScale
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * MainLauncherScreen から切り出したダイアログ群（M188）。
 * 動作は変えず、Main のメソッドサイズを下げるための分割。
 */

// 外部から開かれたファイルをコピーする（同名があれば連番を付ける。成功したら File、失敗は null）
suspend fun copyExternalFile(context: Context, uri: Uri, destDir: File, fileName: String): File? = withContext(Dispatchers.IO) {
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

/** エクスプローラー等から開かれた音声ファイルの扱いを選ぶダイアログ */
@Composable
fun ExternalFileOpenDialog(
    uri: Uri,
    fileName: String,
    accentColor: Color,
    fontFamily: FontFamily,
    musicPlayerManager: MusicPlayerManager,
    onDismiss: () -> Unit,
    onLibraryRefreshed: () -> Unit,
    onPickLibraryDir: (Uri, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extUri = uri
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LucideIcon(icon = LucidePlay, size = 18.dp, color = accentColor)
            Spacer(Modifier.width(8.dp))
            BlurDialogTitle("ファイルを開く")
            Spacer(Modifier.weight(1f))
            LucideIcon(
                icon = LucideX,
                size = 20.dp,
                color = Color.White,
                modifier = Modifier.pressScale().clickable { onDismiss() }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(fileName, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(accentColor.copy(alpha = 0.16f))
                .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                .pressScale()
                .clickable {
                    onDismiss()
                    scope.launch {
                        val copied = copyExternalFile(context, extUri, File(context.cacheDir, "external_open"), fileName.ifBlank { "audio" })
                        if (copied != null) {
                            musicPlayerManager.playSong(Uri.fromFile(copied).toString(), copied.nameWithoutExtension, "", "", null, copied.absolutePath)
                        } else {
                            android.widget.Toast.makeText(context, "ファイルを開けませんでした", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LucideIcon(icon = LucidePlay, size = 18.dp, color = Color.White)
                Spacer(Modifier.width(10.dp))
                Text("そのまま再生", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(accentColor.copy(alpha = 0.16f))
                .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                .pressScale()
                .clickable {
                    onDismiss()
                    scope.launch {
                        val musicDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC)
                        val copied = if (musicDir != null) copyExternalFile(context, extUri, musicDir, fileName.ifBlank { "audio" }) else null
                        if (copied != null) {
                            android.media.MediaScannerConnection.scanFile(context, arrayOf(copied.absolutePath), null) { _, _ ->
                                onLibraryRefreshed()
                            }
                            // コピーしたら自動で差分更新を実行する
                            onLibraryRefreshed()
                            android.widget.Toast.makeText(context, "ライブラリに追加しました", android.widget.Toast.LENGTH_SHORT).show()
                            musicPlayerManager.playSong(Uri.fromFile(copied).toString(), copied.nameWithoutExtension, "", "", null, copied.absolutePath)
                        } else {
                            android.widget.Toast.makeText(context, "ライブラリに追加できませんでした", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LucideIcon(icon = LucideMusic, size = 18.dp, color = Color.White)
                Spacer(Modifier.width(10.dp))
                Text("Musicフォルダにコピーして再生", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(accentColor.copy(alpha = 0.16f))
                .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                .pressScale()
                .clickable {
                    onPickLibraryDir(extUri, fileName)
                }
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LucideIcon(icon = LucideFolder, size = 18.dp, color = Color.White)
                Spacer(Modifier.width(10.dp))
                Text("コピー先を指定して再生", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** フォルダ削除の確認ダイアログ */
@Composable
fun FolderDeleteDialog(
    folderName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    // M326: 他のポップアップと同じ BlurDialog＋アイコン＋文字に統一
    BlurDialog(onDismissRequest = onDismiss) {
        BlurDialogTitle(text = "フォルダの削除", icon = LucideTrash, onClose = onDismiss)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "「$folderName」を削除してもよろしいですか？（フォルダ内のアプリ自体はアンインストールされません）",
            color = Color.LightGray,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        BlurDialogButtonRow(
            confirmText = "削除",
            onConfirm = onConfirm,
            confirmColor = Color(0xFFFF5252),
            confirmIcon = LucideTrash,
            dismissText = "キャンセル",
            onDismiss = onDismiss
        )
    }
}

/**
 * アートワーク拡大表示（シンプル版）: 曲に紐づかないセッション（他アプリの再生など）用。
 * 画像をタップで閉じる（M188 の元の形。M429fix で復活）
 */
@Composable
fun ArtworkViewerDialog(
    artwork: Bitmap,
    onDismiss: () -> Unit
) {
    BlurDialog(onDismissRequest = onDismiss) {
        Image(
            bitmap = artwork.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .align(Alignment.CenterHorizontally)
                .clickable { onDismiss() }
        )
    }
}

/**
 * ヘッダーの画像ビューア（M429）: ジャケットと背景画像（MVサムネ）を切り替えて拡大表示し、
 * それぞれ下の「変更」ボタンから差し替えられる。ジャケットの変更は端末の画像から選び、
 * 背景画像の変更は候補ピッカー（ThumbPickerDialog）を開く
 */
@Composable
fun ArtworkViewerDialog(
    track: AppInfo,
    artwork: Bitmap?,
    onDismiss: () -> Unit,
    onArtworkChanged: () -> Unit
) {
    val viewerContext = LocalContext.current
    val viewerScope = rememberCoroutineScope()
    // タブ（M450）: 0=ジャケット / 1=背景画像 / 2=アーティスト（アーティスト情報を統合）
    var tabIndex by remember { mutableStateOf(0) }
    val showingBg = tabIndex == 1
    val showingArtist = tabIndex == 2
    var jacket by remember { mutableStateOf(artwork) }
    var bgImage by remember { mutableStateOf<Bitmap?>(null) }
    var hasCustom by remember { mutableStateOf(false) }
    var bgPickerOpen by remember { mutableStateOf(false) }
    var bgCropOpen by remember { mutableStateOf(false) }
    var jacketPickerOpen by remember { mutableStateOf(false) }
    var artistPickerOpen by remember { mutableStateOf(false) }
    var artistInfo by remember { mutableStateOf<ArtistInfoManager.Info?>(null) }
    val mainArtist = remember(track.artist) { splitArtists(track.artist).firstOrNull() ?: "" }
    LaunchedEffect(track.packageName) {
        bgImage = withContext(Dispatchers.IO) { ThumbnailManager.loadCached(viewerContext, track.label, track.artist) }
        hasCustom = withContext(Dispatchers.IO) { MusicRepository(viewerContext).hasCustomArtwork(track.filePath, track.packageName) }
        artistInfo = if (mainArtist.isNotBlank()) {
            withContext(Dispatchers.IO) { ArtistInfoManager.cachedArtistInfo(viewerContext, mainArtist) }
        } else {
            null
        }
    }
    val jacketPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewerScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    MusicRepository(viewerContext).saveCustomArtwork(track.filePath, track.packageName, uri)
                }
                if (ok) {
                    jacket = withContext(Dispatchers.IO) {
                        MusicRepository(viewerContext).loadArtworkForTrack(track.filePath, track.packageName)
                    } ?: jacket
                    hasCustom = true
                    onArtworkChanged()
                }
            }
        }
    }
    // 変更ボタンは、タグ編集のような横長の分かりやすいボタンに統一する（M450）
    val wideChangeButton: @androidx.compose.runtime.Composable (String, () -> Unit) -> Unit = { label, onClick ->
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f))
                .pressScale()
                .clickable { onClick() }.padding(vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(label, color = Color.White.copy(alpha = 0.92f), fontSize = 13.5.sp)
        }
    }
    BlurDialog(onDismissRequest = onDismiss) {
        // タブは歌詞ページの切り替えバーと同じ、背景なし・区切り線だけの様式（M464）
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            listOf(Triple(0, "ジャケット", LucideDisc), Triple(1, "背景画像", LucideImage), Triple(2, "アーティスト", LucideUser)).forEachIndexed { idx, (tab, label, tabIcon) ->
                if (idx > 0) {
                    Box(modifier = Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.25f)))
                }
                val selected = tabIndex == tab
                val tint = if (selected) Color.White else Color.White.copy(alpha = 0.55f)
                Row(
                    modifier = Modifier
                        .pressScale()
                        .clickable { tabIndex = tab }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LucideIcon(icon = tabIcon, size = 16.dp, color = tint)
                    // M695: 選択中のタブだけ文字を出す
                    AnimatedVisibility(
                        visible = selected,
                        enter = expandHorizontally() + fadeIn(),
                        exit = shrinkHorizontally() + fadeOut()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        if (showingArtist) {
            // アーティスト情報（M450で統合）: キャッシュ済みの画像・説明を出す
            val info = artistInfo
            if (info?.image != null) {
                Image(
                    bitmap = info.image.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter, // M536: 立ち絵は顔が上にあるので上寄せ
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .align(Alignment.CenterHorizontally)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("アーティスト画像がありません", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(mainArtist, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (!info?.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
                    Text(info.description, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                }
                if (!info.descSource.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("出典: ${info.descSource}", color = Color.White.copy(alpha = 0.45f), fontSize = 11.sp)
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text("アーティスト情報はまだ取得されていません", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            }
        } else {
            val shownImage = if (showingBg) bgImage else jacket
            if (shownImage != null) {
                Image(
                    bitmap = shownImage.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (showingBg) 16f / 9f else 1f)
                        .clip(RoundedCornerShape(16.dp))
                        .align(Alignment.CenterHorizontally)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().aspectRatio(if (showingBg) 16f / 9f else 1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (showingBg) "背景画像はまだ取得されていません" else "ジャケットがありません",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        when {
            showingArtist -> wideChangeButton("アーティスト画像を変更") { if (mainArtist.isNotBlank()) artistPickerOpen = true }
            showingBg -> {
                wideChangeButton("背景画像を変更") { bgPickerOpen = true }
                if (bgImage != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    wideChangeButton("切り取り範囲を編集") { bgCropOpen = true }
                }
            }
            else -> wideChangeButton("ジャケットを変更") { jacketPickerOpen = true }
        }
        if (!showingBg && !showingArtist && hasCustom) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "自動取得に戻す",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                modifier = Modifier
                    .pressScale()
                    .clickable {
                        viewerScope.launch {
                            withContext(Dispatchers.IO) {
                                MusicRepository(viewerContext).deleteCustomArtwork(track.filePath, track.packageName)
                            }
                            jacket = withContext(Dispatchers.IO) {
                                MusicRepository(viewerContext).loadArtworkForTrack(track.filePath, track.packageName)
                            }
                            hasCustom = false
                            onArtworkChanged()
                        }
                    }
                    .padding(vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "閉じる",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 13.5.sp,
            modifier = Modifier
                .fillMaxWidth()
                .pressScale()
                .clickable { onDismiss() }
                .padding(vertical = 6.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
    if (bgCropOpen && bgImage != null) {
        BgCropEditorDialog(
            track = track,
            image = bgImage!!,
            onDismiss = { bgCropOpen = false },
            onSaved = {
                bgCropOpen = false
                onArtworkChanged()
            }
        )
    }
    if (bgPickerOpen) {
        ThumbPickerDialog(
            trackTitle = track.label,
            trackArtist = track.artist,
            onDismiss = { bgPickerOpen = false },
            onApplied = {
                bgPickerOpen = false
                viewerScope.launch {
                    bgImage = withContext(Dispatchers.IO) { ThumbnailManager.loadCached(viewerContext, track.label, track.artist) }
                }
            }
        )
    }
    if (artistPickerOpen && mainArtist.isNotBlank()) {
        ArtistImagePickerDialog(
            artistName = mainArtist,
            onDismiss = { artistPickerOpen = false },
            onPicked = { url ->
                viewerScope.launch {
                    val ok = ArtistInfoManager.setArtistImage(viewerContext, mainArtist, url)
                    if (ok) {
                        artistInfo = withContext(Dispatchers.IO) { ArtistInfoManager.cachedArtistInfo(viewerContext, mainArtist) }
                    }
                    artistPickerOpen = false
                }
            },
            onPickedBytes = { bytes ->
                viewerScope.launch {
                    val ok = ArtistInfoManager.setArtistImageBytes(viewerContext, mainArtist, bytes)
                    if (ok) {
                        artistInfo = withContext(Dispatchers.IO) { ArtistInfoManager.cachedArtistInfo(viewerContext, mainArtist) }
                    }
                    artistPickerOpen = false
                }
            }
        )
    }
    if (jacketPickerOpen) {
        ArtworkPickerDialog(
            trackTitle = track.label,
            trackArtist = track.artist,
            filePath = track.filePath,
            uriString = track.packageName,
            onDismiss = { jacketPickerOpen = false },
            onPickFromDevice = {
                jacketPickerOpen = false
                jacketPicker.launch(arrayOf("image/*"))
            },
            onApplied = {
                jacketPickerOpen = false
                viewerScope.launch {
                    jacket = withContext(Dispatchers.IO) {
                        MusicRepository(viewerContext).loadArtworkForTrack(track.filePath, track.packageName)
                    } ?: jacket
                    hasCustom = true
                    onArtworkChanged()
                }
            }
        )
    }
}

/**
 * 新規フォルダ作成ダイアログ（M274）: ぼかし背景のポップアップで名前を入力して作成する。
 * ヘッダー埋め込みの入力欄は廃止し、作成してもそのフォルダへは自動で移動しない
 */
@Composable
fun NewFolderDialog(
    name: String,
    onNameChange: (String) -> Unit,
    accentColor: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusRequester = androidx.compose.runtime.remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BlurDialog(onDismissRequest = onDismiss) {
        BlurDialogTitle(text = "新規フォルダ", icon = LucideFolder, onClose = onDismiss)
        Spacer(modifier = Modifier.height(14.dp))
        BasicTextField(
            value = name,
            onValueChange = onNameChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
            cursorBrush = SolidColor(accentColor),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) { innerTextField ->
            Box {
                if (name.isEmpty()) {
                    Text(text = "フォルダ名", color = Color.White.copy(alpha = 0.45f), fontSize = 15.sp)
                }
                innerTextField()
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        BlurDialogButtonRow(
            confirmText = "作成",
            onConfirm = onConfirm,
            confirmColor = accentColor,
            dismissText = "キャンセル",
            onDismiss = onDismiss
        )
    }
}

/**
 * お気に入りから再生する時の範囲選択（M435）: 選んだ曲の後に、
 * 次の曲をどう自動再生するか（キューに入れる曲の範囲）を選ばせる
 */
@Composable
fun FavoritePlayScopeDialog(
    song: AppInfo,
    onSelect: (FavoritePlayScope) -> Unit,
    onDismiss: () -> Unit
) {
    BlurDialog(onDismissRequest = onDismiss) {
        BlurDialogTitle("次の曲はどう再生しますか", icon = LucidePlay, onClose = onDismiss)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "「${song.label}」から再生します",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        FavoritePlayScopeRow(LucideHeart, "お気に入りだけで再生") { onSelect(FavoritePlayScope.FAVORITES) }
        FavoritePlayScopeRow(LucideListMusic, "すべての曲で再生") { onSelect(FavoritePlayScope.ALL) }
        FavoritePlayScopeRow(LucideUser, "同じアーティストだけで再生") { onSelect(FavoritePlayScope.ARTIST) }
        FavoritePlayScopeRow(LucideDisc, "同じアルバムだけで再生") { onSelect(FavoritePlayScope.ALBUM) }
    }
}

@Composable
private fun FavoritePlayScopeRow(icon: LucideDraw, label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .pressScale()
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        LucideIcon(icon = icon, size = 20.dp, color = Color.White)
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = label, color = Color.White, fontSize = 15.sp)
    }
}

/**
 * 背景画像の切り取り範囲エディタ（M593）: 曲ごとに中心位置（-1..1）と拡大率を保存する。
 * プレビューは縦長（画面比の目安）で、ドラッグで位置、ピンチ／スライダーで拡大する。
 */
@Composable
private fun BgCropEditorDialog(
    track: AppInfo,
    image: Bitmap,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val prefManager = remember { AppPreferenceManager(context) }
    val initial = remember { prefManager.getBgCrop(track.label, track.artist) }
    var focusX by remember { mutableFloatStateOf(initial?.focusX ?: 0f) }
    var focusY by remember { mutableFloatStateOf(initial?.focusY ?: 0f) }
    var zoom by remember { mutableFloatStateOf(initial?.zoom ?: 1f) }
    // M669: 縦（切り取り）／横（全体表示）の選択。既存データは縦扱い
    var fitWhole by remember { mutableStateOf(initial?.fitWhole ?: false) }
    BlurDialog(onDismissRequest = onDismiss) {
        Text("背景の切り取り範囲", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(if (fitWhole) "横向きで全体を表示します（切り抜きません）" else "ドラッグで位置、ピンチ／スライダーで拡大", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        Spacer(modifier = Modifier.height(10.dp))
        // M669: 縦／横の切り替え
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "縦（切り取り）", true to "横（全体表示）").forEach { (fit, label) ->
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(999.dp))
                        .background(if (fitWhole == fit) Color.White else Color.White.copy(alpha = 0.12f))
                        .pressScale().clickable { fitWhole = fit }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (fitWhole == fit) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.62f)
                .clip(RoundedCornerShape(16.dp))
                .pointerInput(fitWhole) {
                    if (!fitWhole) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            focusX = (focusX - pan.x / size.width * 2f / zoom).coerceIn(-1f, 1f)
                            focusY = (focusY - pan.y / size.height * 2f / zoom).coerceIn(-1f, 1f)
                            zoom = (zoom * gestureZoom).coerceIn(1f, 3f)
                        }
                    }
                }
        ) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = null,
                contentScale = if (fitWhole) ContentScale.Fit else ContentScale.Crop,
                alignment = if (fitWhole) Alignment.Center else androidx.compose.ui.BiasAlignment(focusX, focusY),
                modifier = Modifier.fillMaxWidth().aspectRatio(0.62f).graphicsLayer {
                    val z = if (fitWhole) 1f else zoom
                    scaleX = z
                    scaleY = z
                }
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("拡大", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            Slider(
                value = zoom,
                enabled = !fitWhole,
                onValueChange = { zoom = it },
                valueRange = 1f..3f,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White.copy(alpha = 0.8f),
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                )
            )
            Text("${(zoom * 100).toInt()}%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "リセット",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.5.sp,
                modifier = Modifier.pressScale().clickable {
                    focusX = 0f
                    focusY = 0f
                    zoom = 1f
                    fitWhole = false
                }.padding(vertical = 6.dp, horizontal = 4.dp)
            )
            Text(
                "キャンセル",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.5.sp,
                modifier = Modifier.pressScale().clickable { onDismiss() }.padding(vertical = 6.dp, horizontal = 4.dp)
            )
            Text(
                "保存",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.pressScale().clickable {
                    prefManager.setBgCrop(
                        track.label, track.artist,
                        if (!fitWhole && focusX == 0f && focusY == 0f && zoom == 1f) null
                        else BgCrop(focusX, focusY, zoom, fitWhole)
                    )
                    onSaved()
                }.padding(vertical = 6.dp, horizontal = 4.dp)
            )
        }
    }
}
