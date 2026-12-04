package com.example.nissingeppomusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppPreferenceManager

@Composable
fun AppOptionDialog(
    app: AppInfo,
    onDismiss: () -> Unit,
    onToggleFavorite: (AppInfo) -> Unit,
    onSetYomi: (AppInfo, String) -> Unit,
    onAddAlias: (AppInfo, String) -> Unit,
    onRemoveAlias: (AppInfo, String) -> Unit,
    onToggleHide: (AppInfo) -> Unit,
    playlists: List<Pair<String, String>> = emptyList(),
    containingPlaylistIds: Set<String> = emptySet(),
    onTogglePlaylist: (AppInfo, String) -> Unit = { _, _ -> },
    onCreatePlaylist: (AppInfo, String) -> Unit = { _, _ -> },
    onNavigateToAlbum: (AppInfo) -> Unit = {},
    onNavigateToArtist: (AppInfo) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showYomiInputDialog by remember { mutableStateOf(false) }
    var showAliasDialog by remember { mutableStateOf(false) }
    var yomiInputText by remember { mutableStateOf(app.customYomi) }
    var aliasInputText by remember { mutableStateOf("") }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistNameInput by remember { mutableStateOf("") }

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
        BlurDialog(onDismissRequest = { showYomiInputDialog = false }) {
            BlurDialogTitle("よみがな登録", fontFamily = fontFamily, fontWeight = fontWeight)
            Spacer(modifier = Modifier.height(10.dp))
                Column {
                    Text(
                        text = "「${app.label}」のよみがな（ひらがな・カタカナ等）を入力してください。",
                        color = Color.LightGray,
                        fontSize = 14.sp,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = yomiInputText,
                        onValueChange = { yomiInputText = it },
                        singleLine = true,
                        placeholder = { Text("例: らいん", color = Color.Gray, fontFamily = fontFamily, fontWeight = fontWeight) },
                        textStyle = textStyle,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.Gray
                        )
                    )
                }
            BlurDialogButtonRow(
                confirmText = "保存",
                onConfirm = {
                    onSetYomi(app, yomiInputText)
                    showYomiInputDialog = false
                    onDismiss()
                },
                dismissText = "キャンセル",
                onDismiss = { showYomiInputDialog = false },
                fontFamily = fontFamily,
                fontWeight = fontWeight
            )
        }
    } else if (showAliasDialog) {
        BlurDialog(onDismissRequest = { showAliasDialog = false }) {
            BlurDialogTitle("検索可能な別名を追加する", fontFamily = fontFamily, fontWeight = fontWeight)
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
            BlurDialogTitle("新規プレイリストを作成", fontFamily = fontFamily, fontWeight = fontWeight)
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
    } else {
        val trackPath = app.filePath.ifBlank { app.packageName }
        val categoriesAll = listOf(
            OptionEntry(
                kind = "favorite",
                label = "お気に入り",
                valueText = if (app.isFavorite) "登録中" else null,
                actions = listOf(
                    if (app.isFavorite) {
                        OptionAction("favorite", "解除する") { onToggleFavorite(app); onDismiss() }
                    } else {
                        OptionAction("favorite", "登録する") { onToggleFavorite(app); onDismiss() }
                    }
                )
            ),
            OptionEntry(
                kind = "playlist",
                label = "プレイリスト",
                valueText = if (containingPlaylistIds.isEmpty()) null else "${containingPlaylistIds.size}件に追加中",
                actions = buildList {
                    add(OptionAction("plus", "新規プレイリストを作成") { showNewPlaylistDialog = true })
                    playlists.forEach { (fid, fname) ->
                        val inside = fid in containingPlaylistIds
                        add(OptionAction("playlist", fname, valueText = if (inside) "追加中（タップで外す）" else null) {
                            onTogglePlaylist(app, fid)
                        })
                    }
                }
            ),
            OptionEntry(
                kind = "yomi",
                label = "よみがな",
                valueText = app.customYomi.ifBlank { "未登録" },
                actions = buildList {
                    add(OptionAction("yomi", if (app.customYomi.isNotBlank()) "変更する" else "登録する") { showYomiInputDialog = true })
                    if (app.customYomi.isNotBlank()) {
                        add(OptionAction("trash", "削除する", danger = true) { onSetYomi(app, ""); onDismiss() })
                    }
                }
            ),
            OptionEntry(
                kind = "alias",
                label = "別名",
                valueText = if (app.searchAliases.isEmpty()) "未登録" else "${app.searchAliases.size}件",
                actions = buildList {
                    add(OptionAction("plus", "追加する") { showAliasDialog = true })
                    app.searchAliases.forEach { alias ->
                        add(OptionAction("trash", alias, valueText = "削除", danger = true) { onRemoveAlias(app, alias) })
                    }
                }
            ),
            OptionEntry(
                kind = "hide",
                label = "非表示",
                valueText = if (app.isHidden) "非表示中" else null,
                actions = listOf(
                    if (app.isHidden) {
                        OptionAction("hide", "解除する") { onToggleHide(app); onDismiss() }
                    } else {
                        OptionAction("hide", "非表示にする", danger = true) { onToggleHide(app); onDismiss() }
                    }
                )
            ),
            OptionEntry(
                kind = "path",
                label = "楽曲パス",
                valueText = trackPath.substringAfterLast('/').ifBlank { null },
                actions = listOf(
                    OptionAction("info", "コピーする", valueText = "タップでパスをコピー") {
                        clipboardManager.setText(AnnotatedString(trackPath))
                        android.widget.Toast.makeText(context, "楽曲パスをコピーしました", android.widget.Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                )
            ),
            OptionEntry(
                kind = "move",
                label = "移動",
                valueText = null,
                actions = buildList {
                    if (app.album.isNotBlank()) {
                        add(OptionAction("album", "アルバムへ移動", valueText = app.album) { onNavigateToAlbum(app) })
                    }
                    if (app.artist.isNotBlank()) {
                        add(OptionAction("artist", "アーティストへ移動", valueText = app.artist) { onNavigateToArtist(app) })
                    }
                }
            ),
            OptionEntry(
                kind = "close",
                label = "閉じる",
                valueText = null,
                actions = listOf(
                    OptionAction("close", "閉じる") { onDismiss() }
                )
            )
        )
        val categories = categoriesAll.filter { it.kind != "move" || it.actions.isNotEmpty() }
        var focusIdx by remember { mutableIntStateOf(0) }
        val categoryDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 30f)
        val actionDiscState = rememberDiscCarouselState(initialIndex = 0, stepAngle = 30f)
        var leftHeld by remember { mutableStateOf(false) }
        val density = LocalDensity.current.density
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            DialogBlurBehind()
            val hasTagArea = app.filePath.isNotBlank()
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .height(480.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 18.dp, end = 20.dp)
                ) {
                    val bmp = app.iconBitmap
                    if (bmp != null) {
                        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column {
                        Text(text = app.label, color = Color.White, fontSize = 19.sp, fontFamily = fontFamily, fontWeight = fontWeight)
                        Text(
                            text = listOf(app.artist, app.album).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { app.packageName },
                            fontSize = 11.sp,
                            color = Color.Gray,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .pressScale()
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        DiscGlyph("x", Color.White.copy(alpha = 0.85f))
                    }
                }
                if (hasTagArea) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 74.dp)
                            .height(88.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // M236: タグ情報は2列グリッド（ラベル上・値下）で表示する
                        tagInfo.chunked(2).forEach { rowItems ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                rowItems.forEach { (label, value) ->
                                    Column(modifier = Modifier.weight(1f)) {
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
                                            fontWeight = fontWeight
                                        )
                                    }
                                }
                                if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxSize().padding(top = if (hasTagArea) 168.dp else 76.dp)) {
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
                        modifier = Modifier.fillMaxSize(),
                        state = categoryDiscState,
                        gesturesEnabled = false,
                        stepAngle = 30f,
                        discCenterXDp = -80f,
                        focusedLabelOnly = true,
                        verticalRestLabel = true,
                        fadeLabelsOnScroll = false,
                        holdExpand = true,
                        holdActive = leftHeld,
                        onFocusChange = { focusIdx = it }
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
                        modifier = Modifier.fillMaxSize(),
                        state = actionDiscState,
                        stepAngle = 30f,
                        contentKey = focusIdx,
                        tapToApply = true,
                        accentSelectedLabel = true,
                        fadeLabelsOnScroll = false,
                        onEntryClick = { idx -> focusedActions.getOrNull(idx)?.run?.invoke() }
                    )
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
                                discCenterYPx = (if (hasTagArea) 156f else 202f) * density,
                                onItemTap = { idx -> categoryDiscState.animateToIndex(idx); focusIdx = idx }
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }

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
                val cx = w * 0.5f
                val cy = h * 0.52f
                val rO = w * 0.40f
                val rI = w * 0.17f
                val path = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) rO else rI
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val x = cx + (r * kotlin.math.cos(a)).toFloat()
                    val y = cy + (r * kotlin.math.sin(a)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color = accent, style = Stroke(width = sw, cap = StrokeCap.Round))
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
    "move" -> "external-link"
    "album" -> "disc"
    "artist" -> "music"
    "favorite" -> "star"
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
    val run: () -> Unit
)

private class OptionEntry(
    val kind: String,
    val label: String,
    val valueText: String?,
    val actions: List<OptionAction>
)
