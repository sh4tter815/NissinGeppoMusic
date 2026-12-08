package com.example.nissingeppomusic.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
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
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.data.MusicRepository
import com.example.nissingeppomusic.data.ThumbnailManager
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.BlurDialogButtonRow
import com.example.nissingeppomusic.ui.components.BlurDialogTitle
import com.example.nissingeppomusic.ui.components.LucideDisc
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
    var showingBg by remember { mutableStateOf(false) }
    var jacket by remember { mutableStateOf(artwork) }
    var bgImage by remember { mutableStateOf<Bitmap?>(null) }
    var hasCustom by remember { mutableStateOf(false) }
    var bgPickerOpen by remember { mutableStateOf(false) }
    LaunchedEffect(track.packageName) {
        bgImage = withContext(Dispatchers.IO) { ThumbnailManager.loadCached(viewerContext, track.label, track.artist) }
        hasCustom = withContext(Dispatchers.IO) { MusicRepository(viewerContext).hasCustomArtwork(track.filePath, track.packageName) }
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
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            listOf(false to "ジャケット", true to "背景画像").forEach { (isBg, label) ->
                val selected = showingBg == isBg
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                        .border(1.dp, Color.White.copy(alpha = if (selected) 0.5f else 0.25f), RoundedCornerShape(999.dp))
                        .pressScale()
                        .clickable { showingBg = isBg }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(label, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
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
        Spacer(modifier = Modifier.height(14.dp))
        if (!showingBg) {
            BlurDialogButtonRow(
                confirmText = "変更",
                onConfirm = { jacketPicker.launch(arrayOf("image/*")) },
                dismissText = "閉じる",
                onDismiss = onDismiss
            )
            if (hasCustom) {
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
        } else {
            BlurDialogButtonRow(
                confirmText = "変更",
                onConfirm = { bgPickerOpen = true },
                dismissText = "閉じる",
                onDismiss = onDismiss
            )
        }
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
