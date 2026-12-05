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
import androidx.compose.runtime.Composable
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
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.BlurDialogButtonRow
import com.example.nissingeppomusic.ui.components.BlurDialogTitle
import com.example.nissingeppomusic.ui.components.LucideFolder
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

/** アートワーク拡大表示ダイアログ */
@Composable
fun ArtworkViewerDialog(artwork: Bitmap, onDismiss: () -> Unit) {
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
