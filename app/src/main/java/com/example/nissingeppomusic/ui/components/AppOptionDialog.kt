package com.example.nissingeppomusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import kotlin.math.cos
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.ArtistInfoManager
import com.example.nissingeppomusic.data.TrackCredit
import com.example.nissingeppomusic.data.TrackCreditRoles
import com.example.nissingeppomusic.data.TagValues
import com.example.nissingeppomusic.data.TagWriter
import com.example.nissingeppomusic.ui.splitArtists
import com.example.nissingeppomusic.data.NetworkGate
import com.example.nissingeppomusic.data.VocaDbManager
import com.example.nissingeppomusic.data.SettingsTreeData
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.ui.SongHeaderInfo
import com.example.nissingeppomusic.ui.SongInfoHeader
import com.example.nissingeppomusic.ui.TrackYomiDialog
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withContext

@Composable
fun AppOptionDialog(
    app: AppInfo,
    onDismiss: () -> Unit,
    onToggleFavorite: (AppInfo) -> Unit,
    onSetYomi: (AppInfo, String) -> Unit,
    onAddAlias: (AppInfo, String) -> Unit,
    onRemoveAlias: (AppInfo, String) -> Unit,
    onToggleHide: (AppInfo) -> Unit,
    onRemoveFromLibrary: (AppInfo) -> Unit = {},
    playlists: List<Pair<String, String>> = emptyList(),
    containingPlaylistIds: Set<String> = emptySet(),
    onTogglePlaylist: (AppInfo, String) -> Unit = { _, _ -> },
    onCreatePlaylist: (AppInfo, String) -> Unit = { _, _ -> },
    onNavigateToAlbum: (AppInfo) -> Unit = {},
    onNavigateToArtist: (AppInfo) -> Unit = {},
    // 読み仮名の登録・変更を呼び出し側の連続登録ダイアログで開く（M433）。null の時は従来どおり内部ダイアログ
    onOpenYomiEditor: ((AppInfo) -> Unit)? = null,
    // 次に再生（M435。キューを作り直さず直後に差し込む）
    onPlayNext: (AppInfo) -> Unit = {},
    // 苦手の登録・解除（M435）
    onToggleNigate: (AppInfo) -> Unit = {},
    // タグ編集の保存後にライブラリを読み直す（M437）
    onTagsEdited: (AppInfo) -> Unit = {},
    // 関係者クレジットの保存（M454）
    onSaveCredits: (AppInfo, List<TrackCredit>) -> Unit = { _, _ -> },
    onShowArtistInfo: (String) -> Unit = {},
    status: com.example.nissingeppomusic.ui.SongHeaderStatus = com.example.nissingeppomusic.ui.SongHeaderStatus.SELECTED
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    var showYomiInputDialog by remember { mutableStateOf(false) }
    var showAliasDialog by remember { mutableStateOf(false) }
    var aliasInputText by remember { mutableStateOf("") }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }
    var newPlaylistNameInput by remember { mutableStateOf("") }
    // タグ編集（M437）
    var showTagEditDialog by remember { mutableStateOf(false) }
    var tagTitleInput by remember { mutableStateOf(app.label) }
    var tagArtistInput by remember { mutableStateOf(app.artist) }
    var tagAlbumInput by remember { mutableStateOf(app.album) }
    var pendingTagSave by remember { mutableStateOf<TagValues?>(null) }
    // 関係者クレジット（M454）
    var showCreditEditDialog by remember { mutableStateOf(false) }
    var showAllTagsDialog by remember { mutableStateOf(false) }
    var creditsState by remember(app.packageName) { mutableStateOf(app.credits) }
    var creditVocalInput by remember { mutableStateOf("") }
    var creditLyricsInput by remember { mutableStateOf("") }
    var creditComposeInput by remember { mutableStateOf("") }
    var creditMasteringInput by remember { mutableStateOf("") }
    var creditOtherInput by remember { mutableStateOf("") }
    var creditFetching by remember { mutableStateOf(false) }
    // VocaDB からクレジットを取り直して入力欄へ足す（M462）。手動で消した分の復活用
    val fetchVocadbCredits: () -> Unit = {
        if (!creditFetching) {
            creditFetching = true
            scope.launch {
                try {
                    if (NetworkGate.confirmIfNeeded(context)) {
                        val meta = withContext(Dispatchers.IO) {
                            try {
                                VocaDbManager.fetchSongMeta(app.label, app.artist)
                            } catch (e: Exception) {
                                null
                            }
                        }
                        if (meta == null || meta.credits.isEmpty()) {
                            android.widget.Toast.makeText(context, "VocaDBでクレジットが見つかりませんでした", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            fun merged(current: String, role: String): String {
                                val cur = current.split('、', '・', '，', ',', '\n').map { it.trim() }.filter { it.isNotBlank() }
                                val add = meta.credits.filter { it.role == role }.map { it.name }.filter { it !in cur }
                                return (cur + add).joinToString("、")
                            }
                            creditVocalInput = merged(creditVocalInput, TrackCreditRoles.VOCAL)
                            creditLyricsInput = merged(creditLyricsInput, TrackCreditRoles.LYRICS)
                            creditComposeInput = merged(creditComposeInput, TrackCreditRoles.COMPOSE)
                            creditMasteringInput = merged(creditMasteringInput, TrackCreditRoles.MASTERING)
                            creditOtherInput = merged(creditOtherInput, TrackCreditRoles.OTHER)
                            android.widget.Toast.makeText(context, "VocaDBから取り込みました", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                } finally {
                    creditFetching = false
                }
            }
        }
    }
    // 他アプリ所有ファイルへの書き込み許可（MediaStore）を取るランチャー。許可後に一時ファイル経由で書き戻す
    val writeRequestLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val pending = pendingTagSave
        pendingTagSave = null
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                scope.launch {
                    val ok = TagWriter.writeTagsViaStore(context, Uri.parse(app.packageName), app.filePath, pending)
                    if (ok) {
                        android.widget.Toast.makeText(context, "タグを保存しました", android.widget.Toast.LENGTH_SHORT).show()
                        TagWriter.rescan(context, app.filePath) { onTagsEdited(app) }
                        onDismiss()
                    } else {
                        android.widget.Toast.makeText(context, "タグの保存に失敗しました", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                android.widget.Toast.makeText(context, "書き込みが許可されませんでした", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 楽曲ファイルのタグ情報（作曲者・リリース年など）。ローカルファイルのときだけ読み込む
    var tagInfo by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(app.filePath) {
        val path = app.filePath
        if (path.isNotBlank()) {
            tagInfo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val mmr = android.media.MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(path)
                        fun m(key: Int): String = mmr.extractMetadata(key)?.trim().orEmpty()
                        val items = mutableListOf<Pair<String, String>>()
                        val author = m(android.media.MediaMetadataRetriever.METADATA_KEY_AUTHOR)
                        if (author.isNotBlank() && author != app.artist) items += "著者" to author
                        val composer = m(android.media.MediaMetadataRetriever.METADATA_KEY_COMPOSER)
                        if (composer.isNotBlank()) items += "作曲者" to composer
                        val writer = m(android.media.MediaMetadataRetriever.METADATA_KEY_WRITER)
                        if (writer.isNotBlank()) items += "作詞者" to writer
                        val albumArtist = m(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                        if (albumArtist.isNotBlank() && albumArtist != app.artist) items += "アルバムアーティスト" to albumArtist
                        val genre = m(android.media.MediaMetadataRetriever.METADATA_KEY_GENRE)
                        if (genre.isNotBlank()) items += "ジャンル" to genre
                        var year = m(android.media.MediaMetadataRetriever.METADATA_KEY_YEAR)
                        if (year.isBlank()) {
                            val date = m(android.media.MediaMetadataRetriever.METADATA_KEY_DATE)
                            if (date.length >= 4 && date.take(4).all { it.isDigit() }) year = date.take(4)
                        }
                        if (year.isNotBlank()) items += "リリース年" to year
                        val trackNo = m(android.media.MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                        if (trackNo.isNotBlank()) items += "トラック" to trackNo
                        val discNo = m(android.media.MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                        if (discNo.isNotBlank() && discNo != "1" && !discNo.startsWith("1/")) items += "ディスク" to discNo
                        val mime = m(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                        if (mime.isNotBlank()) {
                            val fmt = when (mime.lowercase()) {
                                "audio/flac" -> "FLAC"
                                "audio/mpeg" -> "MP3"
                                "audio/mp4", "audio/aac" -> "AAC"
                                "audio/x-wav", "audio/wav" -> "WAV"
                                "audio/ogg" -> "OGG"
                                else -> mime.substringAfter('/').uppercase()
                            }
                            items += "形式" to fmt
                        }
                        val bitrate = m(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE).toIntOrNull()
                        if (bitrate != null && bitrate > 0) items += "ビットレート" to "${bitrate / 1000} kbps"
                        val durMs = m(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION).toLongOrNull()
                        if (durMs != null && durMs > 0) {
                            val sec = durMs / 1000
                            items += "再生時間" to "%d:%02d".format(sec / 60, sec % 60)
                        }
                        // サンプルレートとチャンネル数（MediaExtractor でトラック情報から読む）
                        runCatching {
                            val ex = android.media.MediaExtractor()
                            try {
                                ex.setDataSource(path)
                                for (i in 0 until ex.trackCount) {
                                    val fmt = ex.getTrackFormat(i)
                                    val mimeT = fmt.getString(android.media.MediaFormat.KEY_MIME) ?: ""
                                    if (mimeT.startsWith("audio")) {
                                        if (fmt.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) {
                                            val sr = fmt.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
                                            items += "サンプルレート" to if (sr % 1000 == 0) "${sr / 1000} kHz" else "%.1f kHz".format(sr / 1000.0)
                                        }
                                        if (fmt.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) {
                                            val ch = fmt.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)
                                            items += "チャンネル" to if (ch == 1) "モノラル" else if (ch == 2) "ステレオ" else "${ch}ch"
                                        }
                                        break
                                    }
                                }
                            } finally {
                                ex.release()
                            }
                        }
                        val fileSize = java.io.File(path).length()
                        if (fileSize > 0) {
                            items += "ファイルサイズ" to if (fileSize >= 1024 * 1024) "%.1f MB".format(fileSize / 1048576.0) else "${fileSize / 1024} KB"
                        }
                        items
                    } finally {
                        mmr.release()
                    }
                }.getOrDefault(emptyList())
            }
        }
    }

    val fontFamily = LocalLauncherFontFamily.current
    val fontWeight = LocalLauncherFontWeight.current
    val textStyle = TextStyle(fontFamily = fontFamily, fontWeight = fontWeight)

    if (showYomiInputDialog) {
        TrackYomiDialog(
            app = app,
            currentYomi = app.customYomi,
            status = status,
            onSave = { yomi ->
                onSetYomi(app, yomi)
                showYomiInputDialog = false
                onDismiss()
            },
            onDismiss = { showYomiInputDialog = false }
        )
    } else if (showAliasDialog) {
        BlurDialog(onDismissRequest = { showAliasDialog = false }) {
            BlurDialogTitle("検索可能な別名を追加する", fontFamily = fontFamily, fontWeight = fontWeight, icon = LucideTag, onClose = { showAliasDialog = false })
            Spacer(modifier = Modifier.height(10.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "「${app.label}」を検索する際に追加でヒットさせるキーワード（例: 計算機、電卓など）を何個でも追加登録できます。",
                        color = Color.LightGray,
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = aliasInputText,
                        onValueChange = { aliasInputText = it },
                        singleLine = true,
                        placeholder = { Text("例: 計算機", color = Color.Gray, fontFamily = fontFamily, fontWeight = fontWeight) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = textStyle,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.Gray
                        )
                    )

                    if (app.searchAliases.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "登録済みの別名:",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                        ) {
                            items(app.searchAliases) { alias ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "・ $alias",
                                        color = Color.LightGray,
                                        fontSize = 14.sp,
                                        fontFamily = fontFamily,
                                        fontWeight = fontWeight
                                    )
                                    Text(
                                        text = "削除",
                                        color = Color(0xFFFF8888),
                                        fontSize = 13.sp,
                                        fontFamily = fontFamily,
                                        fontWeight = fontWeight,
                                        modifier = Modifier.pressScale().clickable {
                                            onRemoveAlias(app, alias)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            BlurDialogButtonRow(
                confirmText = "追加",
                onConfirm = {
                    if (aliasInputText.isNotBlank()) {
                        onAddAlias(app, aliasInputText)
                        aliasInputText = ""
                    }
                },
                dismissText = "完了",
                onDismiss = { showAliasDialog = false; onDismiss() },
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
        }
    } else if (showNewPlaylistDialog) {
        BlurDialog(onDismissRequest = { showNewPlaylistDialog = false }) {
            BlurDialogTitle("新規プレイリストを作成", fontFamily = fontFamily, fontWeight = fontWeight, icon = LucideListMusic, onClose = { showNewPlaylistDialog = false })
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "「${app.label}」を入れる新しいプレイリストを作ります。",
                color = Color.LightGray,
                fontSize = 14.sp,
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = newPlaylistNameInput,
                onValueChange = { newPlaylistNameInput = it },
                singleLine = true,
                placeholder = { Text("プレイリスト名", color = Color.Gray, fontFamily = fontFamily, fontWeight = fontWeight) },
                textStyle = textStyle,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.Gray
                )
            )
            BlurDialogButtonRow(
                confirmText = "作成",
                onConfirm = {
                    if (newPlaylistNameInput.isNotBlank()) {
                        onCreatePlaylist(app, newPlaylistNameInput)
                        newPlaylistNameInput = ""
                    }
                    showNewPlaylistDialog = false
                    onDismiss()
                },
                dismissText = "キャンセル",
                onDismiss = { showNewPlaylistDialog = false },
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
        }
    } else if (showTagEditDialog) {
        BlurDialog(onDismissRequest = { showTagEditDialog = false }) {
            BlurDialogTitle("タグを編集", fontFamily = fontFamily, fontWeight = fontWeight, icon = LucidePencil, onClose = { showTagEditDialog = false })
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "保存すると、音声ファイル自体に書き込まれます。空欄にした項目はタグが削除されます。",
                color = Color.LightGray,
                fontSize = 13.sp,
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "曲名", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontFamily = fontFamily, fontWeight = fontWeight)
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = tagTitleInput,
                onValueChange = { tagTitleInput = it },
                singleLine = true,
                textStyle = textStyle,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.Gray
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = "アーティスト名", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontFamily = fontFamily, fontWeight = fontWeight)
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = tagArtistInput,
                onValueChange = { tagArtistInput = it },
                singleLine = true,
                textStyle = textStyle,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.Gray
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = "アルバム名", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontFamily = fontFamily, fontWeight = fontWeight)
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = tagAlbumInput,
                onValueChange = { tagAlbumInput = it },
                singleLine = true,
                textStyle = textStyle,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.Gray
                ),
                modifier = Modifier.fillMaxWidth()
            )
            BlurDialogButtonRow(
                confirmText = "保存",
                onConfirm = {
                    val values = TagValues(tagTitleInput.trim(), tagArtistInput.trim(), tagAlbumInput.trim())
                    showTagEditDialog = false
                    if (TagWriter.canWriteDirectly(app.filePath)) {
                        scope.launch {
                            val ok = TagWriter.writeTagsToFile(java.io.File(app.filePath), values)
                            if (ok) {
                                android.widget.Toast.makeText(context, "タグを保存しました", android.widget.Toast.LENGTH_SHORT).show()
                                TagWriter.rescan(context, app.filePath) { onTagsEdited(app) }
                                onDismiss()
                            } else {
                                android.widget.Toast.makeText(context, "タグの保存に失敗しました", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                        // 他アプリ所有のファイルは MediaStore の書き込み許可を取ってから書き戻す
                        pendingTagSave = values
                        try {
                            val sender = MediaStore.createWriteRequest(context.contentResolver, listOf(Uri.parse(app.packageName))).intentSender
                            writeRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        } catch (e: Exception) {
                            pendingTagSave = null
                            android.widget.Toast.makeText(context, "タグの保存に失敗しました", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                dismissText = "キャンセル",
                onDismiss = { showTagEditDialog = false },
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
        }
    } else if (showAllTagsDialog) {
        BlurDialog(onDismissRequest = { showAllTagsDialog = false }) {
            BlurDialogTitle("ファイル情報", fontFamily = fontFamily, fontWeight = fontWeight, icon = LucideFileText, onClose = { showAllTagsDialog = false })
            Spacer(modifier = Modifier.height(10.dp))
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                tagInfo.forEach { (label, value) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        LucideIcon(tagIconFor(label), size = 15.dp, color = Color.White.copy(alpha = 0.55f))
                        Spacer(Modifier.width(9.dp))
                        Text(text = label, color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, fontFamily = fontFamily, fontWeight = fontWeight, modifier = Modifier.width(96.dp))
                        Text(text = value, color = Color.White.copy(alpha = 0.92f), fontSize = 12.5.sp, fontFamily = fontFamily, fontWeight = fontWeight)
                    }
                }
            }
            BlurDialogButtonRow(
                confirmText = "閉じる",
                onConfirm = { showAllTagsDialog = false },
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
        }
    } else if (showCreditEditDialog) {
        BlurDialog(onDismissRequest = { showCreditEditDialog = false }) {
            BlurDialogTitle("関係者を編集", fontFamily = fontFamily, fontWeight = fontWeight, icon = LucideUser, onClose = { showCreditEditDialog = false })
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "アーティストとは別に登録できます。複数の名前は「、」で区切ってください。",
                color = Color.LightGray,
                fontSize = 13.sp,
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                CreditField("歌唱", creditVocalInput, { creditVocalInput = it }, textStyle)
                CreditField("作詞", creditLyricsInput, { creditLyricsInput = it }, textStyle)
                CreditField("作曲", creditComposeInput, { creditComposeInput = it }, textStyle)
                CreditField("マスタリング", creditMasteringInput, { creditMasteringInput = it }, textStyle)
                CreditField("その他", creditOtherInput, { creditOtherInput = it }, textStyle)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f))
                    .clickable(enabled = !creditFetching) { fetchVocadbCredits() }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (creditFetching) "VocaDBから取得中…" else "VocaDBから自動取得",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 13.5.sp,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight
                )
            }
            BlurDialogButtonRow(
                confirmText = "保存",
                onConfirm = {
                    val newCredits = mutableListOf<TrackCredit>()
                    listOf(
                        TrackCreditRoles.VOCAL to creditVocalInput,
                        TrackCreditRoles.LYRICS to creditLyricsInput,
                        TrackCreditRoles.COMPOSE to creditComposeInput,
                        TrackCreditRoles.MASTERING to creditMasteringInput,
                        TrackCreditRoles.OTHER to creditOtherInput
                    ).forEach { (role, raw) ->
                        raw.split('、', '・', '，', ',', '\n').map { it.trim() }.filter { it.isNotBlank() }.distinct()
                            .forEach { n -> newCredits.add(TrackCredit(role, n)) }
                    }
                    creditsState = newCredits
                    onSaveCredits(app, newCredits)
                    showCreditEditDialog = false
                },
                dismissText = "キャンセル",
                onDismiss = { showCreditEditDialog = false },
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
        }
    } else if (showRemoveConfirmDialog) {
        BlurDialog(onDismissRequest = { showRemoveConfirmDialog = false }) {
            BlurDialogTitle("ライブラリから削除", fontFamily = fontFamily, fontWeight = fontWeight, icon = LucideTrash, onClose = { showRemoveConfirmDialog = false })
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "「${app.label}」をライブラリから削除しますか？\n登録とキャッシュ（アートワーク・サムネイル・歌詞）が消えます。音声ファイル自体は削除されません。",
                color = Color.LightGray,
                fontSize = 14.sp,
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
            BlurDialogButtonRow(
                confirmText = "削除する",
                onConfirm = {
                    showRemoveConfirmDialog = false
                    onRemoveFromLibrary(app)
                    onDismiss()
                },
                dismissText = "キャンセル",
                onDismiss = { showRemoveConfirmDialog = false },
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
        }
    } else {
        val trackPath = app.filePath.ifBlank { app.packageName }
        var favState by remember { mutableStateOf(app.isFavorite) }
        var actionFocusIdx by remember { mutableIntStateOf(0) }
        var descFromAction by remember { mutableStateOf(false) }
        // カテゴリ構成は settings_tree.json の longPressOptions が正（M435。設定更新でビルドなしに差し替わる）。
        // 動作はここの対応表が持ち、JSON は並び・ラベル・説明だけを持つ。定義が無い古いJSONでは組み込みの既定構成を使う
        val optionDefs = remember { SettingsTreeData.load(context).longPressOptions.ifEmpty { SettingsTreeData.DEFAULT_LONG_PRESS_OPTIONS } }
        fun buildOptionActions(tokens: List<String>): List<OptionAction> = buildList {
            for (token in tokens) {
                when (token) {
                    "playnext" -> if (app.filePath.isNotBlank()) {
                        add(OptionAction("playnext", "次に再生", desc = "キューを作り直さず、再生中の曲の次に追加します") { onPlayNext(app); onDismiss() })
                    }
                    "album" -> if (app.album.isNotBlank()) {
                        add(OptionAction("album", "アルバムへ移動", valueText = app.album, desc = "アルバムの曲一覧へ移動します") { onNavigateToAlbum(app) })
                    }
                    "artist" -> if (app.artist.isNotBlank()) {
                        add(OptionAction("artist", "アーティストへ移動", valueText = app.artist, desc = "アーティストの曲一覧へ移動します") { onNavigateToArtist(app) })
                    }
                    "nigate" -> if (app.filePath.isNotBlank()) {
                        if (app.isNigate) {
                            add(OptionAction("nigate", "苦手を解除する", desc = "自動でキューに入るように戻します") { onToggleNigate(app); onDismiss() })
                        } else {
                            add(OptionAction("nigate", "苦手として登録", desc = "曲一覧には残りますが、自動でキューに入らなくなります（自分で選んだ時は再生されます）") { onToggleNigate(app); onDismiss() })
                        }
                    }
                    "playlistNew" -> add(OptionAction("plus", "新規プレイリストを作成", desc = "新しいプレイリストを作って、この曲を追加します") { showNewPlaylistDialog = true })
                    "playlistItems" -> playlists.forEach { (fid, fname) ->
                        val inside = fid in containingPlaylistIds
                        add(OptionAction("playlist", fname, valueText = if (inside) "追加中（タップで外す）" else null, desc = if (inside) "タップでこのプレイリストから外します" else "タップでこのプレイリストに追加します") {
                            onTogglePlaylist(app, fid)
                        })
                    }
                    "yomi" -> add(OptionAction("yomi", if (app.customYomi.isNotBlank()) "読み仮名を変更する" else "読み仮名を登録する", valueText = app.customYomi.ifBlank { null }, desc = "よみがなを入力して登録します") {
                        if (onOpenYomiEditor != null) {
                            onOpenYomiEditor(app)
                            onDismiss()
                        } else {
                            showYomiInputDialog = true
                        }
                    })
                    "yomiDelete" -> if (app.customYomi.isNotBlank()) {
                        add(OptionAction("trash", "読み仮名を削除する", danger = true, desc = "登録したよみがなを削除します") { onSetYomi(app, ""); onDismiss() })
                    }
                    "aliasAdd" -> add(OptionAction("plus", "別名を追加する", desc = "検索でヒットさせる別名を登録します") { showAliasDialog = true })
                    "aliasItems" -> app.searchAliases.forEach { alias ->
                        add(OptionAction("trash", alias, valueText = "削除", danger = true, desc = "この別名を削除します") { onRemoveAlias(app, alias) })
                    }
                    "hide" -> add(
                        if (app.isHidden) {
                            OptionAction("hide", "解除する", desc = "曲一覧に再び表示します") { onToggleHide(app); onDismiss() }
                        } else {
                            OptionAction("hide", "非表示にする", danger = true, desc = "曲一覧から隠します") { onToggleHide(app); onDismiss() }
                        }
                    )
                    "remove" -> add(OptionAction("trash", "削除する", danger = true, desc = "確認画面を開きます") { showRemoveConfirmDialog = true })
                    "pathCopy" -> add(OptionAction("info", "コピーする", valueText = "タップでパスをコピー", desc = "楽曲のファイルパスをコピーします") {
                        clipboardManager.setText(AnnotatedString(trackPath))
                        android.widget.Toast.makeText(context, "楽曲パスをコピーしました", android.widget.Toast.LENGTH_SHORT).show()
                        onDismiss()
                    })
                    "close" -> add(OptionAction("close", "閉じる", desc = "この画面を閉じます") { onDismiss() })
                }
            }
        }
        val categoriesAll = optionDefs.map { def ->
            OptionEntry(
                kind = def.kind,
                label = def.label,
                desc = def.desc,
                valueText = when (def.kind) {
                    "playlist" -> if (containingPlaylistIds.isEmpty()) null else "${containingPlaylistIds.size}件に追加中"
                    "hide" -> if (app.isHidden) "非表示中" else null
                    "path" -> trackPath.substringAfterLast('/').ifBlank { null }
                    else -> null
                },
                actions = buildOptionActions(def.actions)
            )
        }
        val categories = categoriesAll.filter { it.actions.isNotEmpty() }
        // ポップアップの形（M441）: 円形=disc / リスト式=list。上の曲情報・タグ欄はどちらの形でも共通
        val uiStylePopup = remember { AppPreferenceManager(context).getUiStylePopup() }
        var focusIdx by remember { mutableIntStateOf(0) }
        val categoryDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 30f)
        val actionDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 30f)
        var leftHeld by remember { mutableStateOf(false) }
        val density = LocalDensity.current.density
        // M496: 円盤3Dが有効ならポップアップの円盤にも同じ傾きを付ける（M499: 40度へ）
        val disc3dOn = remember { AppPreferenceManager(context).isDisc3dEnabled() }
        val discTiltModifier = if (disc3dOn) Modifier.graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 0.5f)
            rotationX = 40f
            cameraDistance = 6.5f * density
        } else Modifier
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            DialogBlurBehind()
            val hasTagArea = app.filePath.isNotBlank()
            // ヘッダーの下端（M454: クレジット欄の有無で変わる）
            val headerContentTop = if (creditsState.isNotEmpty()) 276.dp else 210.dp
            // M315: 内容を上寄せにする（従来は画面中央配置でヘッダーが下がって見えた）
            Box(
                modifier = Modifier.fillMaxSize().padding(top = 48.dp),
                contentAlignment = Alignment.TopCenter
            ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .height(600.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                SongInfoHeader(
                    info = SongHeaderInfo(
                        key = app.packageName,
                        artwork = app.albumArt,
                        title = app.label,
                        artist = app.artist,
                        album = app.album
                    ),
                    isFavorite = favState,
                    onInfoClick = { splitArtists(app.artist).firstOrNull()?.let { onShowArtistInfo(it) } },
                    onArtworkClick = { splitArtists(app.artist).firstOrNull()?.let { onShowArtistInfo(it) } },
                    accentGlow = true,
                    status = status,
                    onFavoriteClick = { favState = !favState; onToggleFavorite(app) },
                    onCloseClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 18.dp)
                )
                if (hasTagArea) {
                    // 主要タグ（M454）: ジャンル・形式・リリース年・ビットレートだけを1行で出す
                    val mainTagLabels = listOf("ジャンル", "形式", "リリース年", "ビットレート")
                    val mainTags = mainTagLabels.mapNotNull { l -> tagInfo.firstOrNull { it.first == l } }
                    if (mainTags.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 102.dp, start = 20.dp, end = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            mainTags.forEach { (label, value) ->
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    LucideIcon(tagIconFor(label), size = 14.dp, color = Color.White.copy(alpha = 0.55f))
                                    Spacer(Modifier.width(7.dp))
                                    Column {
                                        Text(
                                            text = label,
                                            color = Color.White.copy(alpha = 0.45f),
                                            fontSize = 10.sp,
                                            fontFamily = fontFamily,
                                            fontWeight = fontWeight
                                        )
                                        Text(
                                            text = value,
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 11.5.sp,
                                            fontFamily = fontFamily,
                                            fontWeight = fontWeight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            repeat(4 - mainTags.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                    }
                    // 主要タグ以外の項目があるときは「さらに表示」から全項目ポップアップへ（M454）
                    if (tagInfo.size > mainTags.size) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(top = 144.dp, end = 20.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = "さらに表示",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.5.sp,
                                fontFamily = fontFamily,
                                fontWeight = fontWeight,
                                modifier = Modifier.pressScale().clickable { showAllTagsDialog = true }
                            )
                        }
                    }
                    // クレジット欄（M454）: 登録された関係者をアーティストアイコン＋役割＋名前で並べる
                    if (creditsState.isNotEmpty()) {
                        val creditScrollState = rememberScrollState()
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 166.dp, start = 20.dp, end = 20.dp).height(62.dp).verticalScroll(creditScrollState),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            creditsState.sortedWith(compareBy({ TrackCreditRoles.orderOf(it.role) }, { it.name })).chunked(2).forEach { rowCredits ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    rowCredits.forEach { cr ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            CreditRow(name = cr.name, roleLabel = TrackCreditRoles.labelOf(cr.role), onClick = { onShowArtistInfo(cr.name) })
                                        }
                                    }
                                    if (rowCredits.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    // ボタン行（M454）: タグを編集 / 関係者を編集
                    Row(
                        // M537: 円盤のタップ判定より手前に置き、ボタンへのタップを円盤に拾わせない
                        modifier = Modifier.zIndex(2f).fillMaxWidth().padding(top = if (creditsState.isNotEmpty()) 234.dp else 168.dp, start = 20.dp, end = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f)).pressScale().clickable { showTagEditDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LucideIcon(LucidePencil, size = 15.dp, color = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(text = "タグを編集", color = Color.White, fontSize = 13.sp, fontFamily = fontFamily, fontWeight = fontWeight)
                            }
                        }
                        Box(
                            modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f)).pressScale().clickable {
                                creditVocalInput = creditsState.filter { it.role == TrackCreditRoles.VOCAL }.joinToString("、") { it.name }
                                creditLyricsInput = creditsState.filter { it.role == TrackCreditRoles.LYRICS }.joinToString("、") { it.name }
                                creditComposeInput = creditsState.filter { it.role == TrackCreditRoles.COMPOSE }.joinToString("、") { it.name }
                                creditMasteringInput = creditsState.filter { it.role == TrackCreditRoles.MASTERING }.joinToString("、") { it.name }
                                creditOtherInput = creditsState.filter { it.role == TrackCreditRoles.OTHER }.joinToString("、") { it.name }
                                showCreditEditDialog = true
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LucideIcon(LucideUser, size = 15.dp, color = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(text = "関係者を編集", color = Color.White, fontSize = 13.sp, fontFamily = fontFamily, fontWeight = fontWeight)
                            }
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxSize().padding(top = if (hasTagArea) headerContentTop else 100.dp)) {
                    if (uiStylePopup == "list") {
                        // リスト式（M441）: カテゴリはチップで切り替え、項目は説明付きの行で並べる
                        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                            // カテゴリタブ（M474）: 丸チップをやめ、歌詞ページの切り替えバーや
                            // 画像ビューアと同じ「背景なし・縦の区切り線だけ＋アイコン」の様式に統一
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                categories.forEachIndexed { idx, cat ->
                                    if (idx > 0) {
                                        Box(modifier = Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.25f)))
                                    }
                                    val selected = idx == focusIdx
                                    val tint = if (selected) Color.White else Color.White.copy(alpha = 0.55f)
                                    val tabIcon = when (cat.kind) {
                                        "basic" -> LucidePlay
                                        "playlist" -> LucideListMusic
                                        "library" -> LucideDisc
                                        else -> LucideMenu
                                    }
                                    Row(
                                        modifier = Modifier
                                            .pressScale()
                                            .clickable { focusIdx = idx }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LucideIcon(icon = tabIcon, size = 16.dp, color = tint)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = cat.label,
                                            color = tint,
                                            fontSize = 13.sp,
                                            fontFamily = fontFamily,
                                            fontWeight = fontWeight
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                val listActions = categories.getOrNull(focusIdx)?.actions ?: emptyList()
                                listActions.forEach { act ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(alpha = 0.07f))
                                            .pressScale()
                                            .clickable { act.run() }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        DiscGlyph(optionGlyph(act.kind), if (act.danger) Color(0xFFEF5350) else Color(0xFF88C0FF))
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = act.label,
                                                color = if (act.danger) Color(0xFFEF9A9A) else Color.White,
                                                fontSize = 15.sp,
                                                fontFamily = fontFamily,
                                                fontWeight = fontWeight
                                            )
                                            val sub = (act.valueText ?: "").ifBlank { act.desc }
                                            if (sub.isNotBlank()) {
                                                Text(
                                                    text = sub,
                                                    color = Color.White.copy(alpha = 0.6f),
                                                    fontSize = 11.5.sp,
                                                    fontFamily = fontFamily,
                                                    fontWeight = fontWeight
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                    } else {
                    DiscWheel(
                        entries = categories.map { cat ->
                            DiscEntry(
                                id = cat.kind,
                                label = cat.label,
                                valueText = cat.valueText,
                                icon = { DiscGlyph(optionGlyph(cat.kind), Color(0xFF88C0FF)) }
                            )
                        },
                        side = DiscSide.LEFT,
                        accentColor = Color(0xFF88C0FF),
                        modifier = Modifier.fillMaxSize().then(discTiltModifier),
                        state = categoryDiscState,
                        tiltBaseX = if (disc3dOn) 40f else 0f,
                        gesturesEnabled = false,
                        stepAngle = 30f,
                        discCenterXDp = -80f,
                        centerOffsetYDp = 10f,
                        focusedLabelOnly = true,
                        verticalRestLabel = true,
                        fadeLabelsOnScroll = false,
                        holdExpand = true,
                        holdActive = leftHeld,
                        onFocusChange = { focusIdx = it; actionFocusIdx = 0; descFromAction = false }
                    )
                    val focusedActions = categories.getOrNull(focusIdx)?.actions ?: emptyList()
                    DiscWheel(
                        entries = focusedActions.map { act ->
                            DiscEntry(
                                id = act.kind + ":" + act.label,
                                label = act.label,
                                valueText = act.valueText,
                                icon = { DiscGlyph(optionGlyph(act.kind), if (act.danger) Color(0xFFEF5350) else Color(0xFF88C0FF)) }
                            )
                        },
                        side = DiscSide.RIGHT,
                        accentColor = Color(0xFF88C0FF),
                        modifier = Modifier.fillMaxSize().then(discTiltModifier),
                        state = actionDiscState,
                        tiltBaseX = if (disc3dOn) 40f else 0f,
                        stepAngle = 30f,
                        centerOffsetYDp = 10f,
                        contentKey = focusIdx,
                        tapToApply = true,
                        accentSelectedLabel = true,
                        fadeLabelsOnScroll = false,
                        onFocusChange = { actionFocusIdx = it; descFromAction = true },
                        onEntryClick = { idx -> focusedActions.getOrNull(idx)?.run?.invoke() }
                    )
                    // ハイライト中の項目の説明（設定・フォルダページと同じ見せ方、M281）
                    val descEntry = categories.getOrNull(focusIdx)
                    val descAction = descEntry?.actions?.getOrNull(actionFocusIdx)
                    val showActionDesc = descFromAction && descAction != null
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DiscInfoChip(
                            label = if (showActionDesc) descAction!!.label else (descEntry?.label ?: ""),
                            accentColor = Color(0xFF88C0FF)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (showActionDesc) descAction!!.desc else (descEntry?.desc ?: ""),
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 90.dp)
                        )
                    }
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            DiscTouchHalf(
                                state = categoryDiscState,
                                isRight = false,
                                radiusPx = 165f * density,
                                isReverseScroll = { AppPreferenceManager(context).isReverseScroll() },
                                modifier = Modifier.fillMaxSize(),
                                onHoldingChanged = { leftHeld = it },
                                discCenterXPx = -80f * density,
                                // M537: 見た目の円盤中心（傾きの支点=操作エリア中央から、中心オフセット10dpが潰れた分）に合わせる
                                discCenterYPx = ((600f - headerContentTop.value) / 2f + 10f * cos(Math.toRadians(40.0)).toFloat()) * density,
                                tiltBaseX = if (disc3dOn) 40f else 0f,
                                tapMaxDistFactor = 1.18f,
                                onItemTap = { idx -> categoryDiscState.animateToIndex(idx); focusIdx = idx; actionFocusIdx = 0; descFromAction = false }
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                    }
                }
            }
            }
        }
    }

}

// タグ情報の項目ラベルに対応するアイコン（M350）
private fun tagIconFor(label: String): LucideDraw = when (label) {
    "著者" -> LucideUser
    "作曲者" -> LucideMusic
    "作詞者" -> LucidePencil
    "アルバムアーティスト" -> LucideUser
    "ジャンル" -> LucideTag
    "リリース年" -> LucideCalendar
    "トラック" -> LucideListOrdered
    "ディスク" -> LucideDisc
    "形式" -> LucideFileText
    "ビットレート" -> LucideGauge
    "再生時間" -> LucideTimer
    "サンプルレート" -> LucideAudioWaveform
    "チャンネル" -> LucideVolume2
    "ファイルサイズ" -> LucideBinary
    else -> LucideTag
}

@Composable
private fun DialogOptionItem(
    kind: String,
    text: String,
    subtitle: String,
    danger: Boolean = false,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    fontWeight: androidx.compose.ui.text.font.FontWeight,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xFF1E283D),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OptionKindIcon(kind = kind, danger = danger)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = text,
                    color = if (danger) Color(0xFFFFB4B4) else Color.White,
                    fontSize = 15.5.sp,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight
                )
                Text(
                    text = subtitle,
                    color = Color.Gray,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
                    fontWeight = fontWeight
                )
            }
        }
    }
}

// 長押しメニューの小さな線画アイコン（設定画面のカテゴリアイコンと同じタッチ）
@Composable
private fun OptionKindIcon(kind: String, danger: Boolean) {
    val accent = if (danger) Color(0xFFFF9E9E) else Color(0xFF88C0FF)
    Canvas(modifier = Modifier.size(30.dp)) {
        val w = size.width
        val h = size.height
        val sw = w * 0.055f
        when (kind) {
            "favorite" -> {
                // Lucide "heart"
                drawPath(
                    lucidePath("M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5", w / 24f),
                    color = accent,
                    style = Stroke(width = sw * 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            "yomi" -> {
                // 鉛筆: 斜めの軸と三角の芯先、下線
                drawLine(accent, Offset(w * 0.30f, h * 0.74f), Offset(w * 0.68f, h * 0.36f), strokeWidth = sw * 1.5f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.68f, h * 0.36f), Offset(w * 0.76f, h * 0.24f), strokeWidth = sw * 1.5f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.38f, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.16f, h * 0.88f), Offset(w * 0.84f, h * 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "playlist" -> {
                // リスト: 左に点、右に線3本
                drawCircle(color = accent, radius = w * 0.045f, center = Offset(w * 0.20f, h * 0.30f))
                drawCircle(color = accent, radius = w * 0.045f, center = Offset(w * 0.20f, h * 0.52f))
                drawCircle(color = accent, radius = w * 0.045f, center = Offset(w * 0.20f, h * 0.74f))
                drawLine(accent, Offset(w * 0.34f, h * 0.30f), Offset(w * 0.86f, h * 0.30f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.34f, h * 0.52f), Offset(w * 0.86f, h * 0.52f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.34f, h * 0.74f), Offset(w * 0.86f, h * 0.74f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
            }
            "alias" -> {
                drawCircle(color = accent, radius = w * 0.24f, center = Offset(w * 0.42f, h * 0.42f), style = Stroke(width = sw))
                drawLine(accent, Offset(w * 0.60f, h * 0.60f), Offset(w * 0.82f, h * 0.82f), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
            }
            "hide" -> {
                val path = Path()
                path.moveTo(w * 0.08f, h * 0.52f)
                path.cubicTo(w * 0.30f, h * 0.08f, w * 0.70f, h * 0.08f, w * 0.92f, h * 0.52f)
                path.cubicTo(w * 0.70f, h * 0.96f, w * 0.30f, h * 0.96f, w * 0.08f, h * 0.52f)
                drawPath(path, color = accent, style = Stroke(width = sw, cap = StrokeCap.Round))
                drawCircle(color = accent, radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.52f), style = Stroke(width = sw))
                drawLine(accent, Offset(w * 0.18f, h * 0.86f), Offset(w * 0.82f, h * 0.18f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
            }
            "close" -> {
                drawLine(accent, Offset(w * 0.26f, h * 0.26f), Offset(w * 0.74f, h * 0.74f), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.74f, h * 0.26f), Offset(w * 0.26f, h * 0.74f), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
            }
            "plus" -> {
                drawLine(accent, Offset(w * 0.5f, h * 0.24f), Offset(w * 0.5f, h * 0.76f), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.24f, h * 0.5f), Offset(w * 0.76f, h * 0.5f), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
            }
            "trash" -> {
                drawLine(accent, Offset(w * 0.20f, h * 0.30f), Offset(w * 0.80f, h * 0.30f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.38f, h * 0.30f), Offset(w * 0.42f, h * 0.78f), strokeWidth = sw * 1.2f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.62f, h * 0.30f), Offset(w * 0.58f, h * 0.78f), strokeWidth = sw * 1.2f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.42f, h * 0.78f), Offset(w * 0.58f, h * 0.78f), strokeWidth = sw * 1.2f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.40f, h * 0.22f), Offset(w * 0.60f, h * 0.22f), strokeWidth = sw * 1.2f, cap = StrokeCap.Round)
            }
            "basic" -> {
                // 基本操作: 円に再生三角
                drawCircle(color = accent, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = sw))
                val tri = Path()
                tri.moveTo(w * 0.42f, h * 0.34f)
                tri.lineTo(w * 0.42f, h * 0.66f)
                tri.lineTo(w * 0.68f, h * 0.5f)
                tri.close()
                drawPath(tri, color = accent)
            }
            "playnext" -> {
                // 次に再生: 三角と右のバー（スキップ記号）
                val tri = Path()
                tri.moveTo(w * 0.22f, h * 0.26f)
                tri.lineTo(w * 0.22f, h * 0.74f)
                tri.lineTo(w * 0.60f, h * 0.5f)
                tri.close()
                drawPath(tri, color = accent, style = Stroke(width = sw * 1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(accent, Offset(w * 0.76f, h * 0.26f), Offset(w * 0.76f, h * 0.74f), strokeWidth = sw * 1.5f, cap = StrokeCap.Round)
            }
            "library" -> {
                // ライブラリ: 本の背表紙
                drawRect(color = accent, topLeft = Offset(w * 0.26f, h * 0.16f), size = Size(w * 0.48f, h * 0.68f), style = Stroke(width = sw))
                drawLine(accent, Offset(w * 0.40f, h * 0.16f), Offset(w * 0.40f, h * 0.84f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "nigate" -> {
                // 苦手: ハートに斜線
                drawPath(
                    lucidePath("M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5", w / 24f),
                    color = accent,
                    style = Stroke(width = sw * 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawLine(accent, Offset(w * 0.18f, h * 0.84f), Offset(w * 0.82f, h * 0.16f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
            }
            "open" -> {
                drawLine(accent, Offset(w * 0.30f, h * 0.30f), Offset(w * 0.30f, h * 0.74f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.30f, h * 0.74f), Offset(w * 0.74f, h * 0.74f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.74f, h * 0.74f), Offset(w * 0.74f, h * 0.52f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.46f, h * 0.54f), Offset(w * 0.76f, h * 0.24f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.58f, h * 0.24f), Offset(w * 0.76f, h * 0.24f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.76f, h * 0.42f), strokeWidth = sw * 1.3f, cap = StrokeCap.Round)
            }
            else -> {
                // info: 円と「i」
                drawCircle(color = accent, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = sw))
                drawCircle(color = accent, radius = w * 0.045f, center = Offset(w * 0.5f, h * 0.33f))
                drawLine(accent, Offset(w * 0.5f, h * 0.47f), Offset(w * 0.5f, h * 0.70f), strokeWidth = sw * 1.4f, cap = StrokeCap.Round)
            }
        }
    }
}

/** ポップアップの項目種別 → Lucideグリフ名 */
private fun optionGlyph(kind: String): String = when (kind) {
    "basic" -> "play"
    "library" -> "layout-grid"
    "playnext" -> "skip-forward"
    "nigate" -> "nigate"
    "move" -> "external-link"
    "album" -> "disc"
    "artist" -> "music"
    "favorite" -> "heart"
    "playlist" -> "music"
    "yomi" -> "languages"
    "alias" -> "tag"
    "hide" -> "eye-off"
    "path" -> "info"
    "info" -> "info"
    "close" -> "x"
    "plus" -> "plus"
    "trash" -> "trash"
    "open" -> "external-link"
    else -> "cursor"
}

private class OptionAction(
    val kind: String,
    val label: String,
    val valueText: String? = null,
    val danger: Boolean = false,
    val desc: String = "",
    val run: () -> Unit
)

private class OptionEntry(
    val kind: String,
    val label: String,
    val desc: String = "",
    val valueText: String?,
    val actions: List<OptionAction>
)

/** クレジット欄の1行（M454）: アーティストアイコン＋役割＋名前 */
@Composable
private fun CreditRow(name: String, roleLabel: String, onClick: () -> Unit = {}) {
    val context = LocalContext.current
    val fontFamily = LocalLauncherFontFamily.current
    val fontWeight = LocalLauncherFontWeight.current
    // 画像の差し替え（版数の変化）でも読み直す（M487）: 情報ポップアップで新しい画像が
    // 取得・適用されても、開きっぱなしの詳細側のアイコンが古いまま残るのを防ぐ
    val imageVersion = ArtistInfoManager.artistImageVersion
    var icon by remember(name, imageVersion) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(name, imageVersion) {
        icon = withContext(Dispatchers.IO) {
            try { ArtistInfoManager.cachedArtistImage(context, name)?.asImageBitmap() } catch (e: Exception) { null }
        }
    }
    Row(modifier = Modifier.clickable { onClick() }, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = icon
            if (bmp != null) {
                Image(bitmap = bmp, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter) // M536: 立ち絵は顔が上にあるので上寄せで切り抜く
            } else {
                LucideIcon(LucideUser, size = 13.dp, color = Color.White.copy(alpha = 0.6f))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(text = roleLabel, color = Color.White.copy(alpha = 0.5f), fontSize = 9.5.sp, fontFamily = fontFamily, fontWeight = fontWeight)
            Text(text = name, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontFamily = fontFamily, fontWeight = fontWeight, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** 関係者編集の入力欄1つ（M454。タグ編集と同じ見た目） */
@Composable
private fun CreditField(label: String, value: String, onValueChange: (String) -> Unit, textStyle: androidx.compose.ui.text.TextStyle) {
    Text(text = label, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontFamily = textStyle.fontFamily, fontWeight = textStyle.fontWeight)
    Spacer(modifier = Modifier.height(4.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Color.Gray
        ),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(10.dp))
}
