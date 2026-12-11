package com.example.nissingeppomusic.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.ArtistInfoManager
import com.example.nissingeppomusic.data.ThumbnailManager
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideImage
import com.example.nissingeppomusic.ui.components.LucidePencil
import com.example.nissingeppomusic.ui.components.LucideUser
import com.example.nissingeppomusic.ui.components.LucideX
import com.example.nissingeppomusic.ui.components.pressScale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * アーティスト画像の先行取得（M289）: ライブラリ読み込み後に一度だけ、
 * 全アーティスト分の画像を裏で取得してディスクキャッシュへ貯める。
 */
@Composable
fun ArtistInfoPrefetchEffect(allApps: List<AppInfo>, context: Context, onPrefetchDone: () -> Unit = {}) {
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(allApps) {
        if (allApps.isEmpty() || done) return@LaunchedEffect
        done = true
        // M333: 分割後のアーティスト名で先行取得する（Feat. の相手側の画像も貯まる）
        ArtistInfoManager.prefetchArtistImages(
            context,
            allApps.flatMap { splitArtists(it.artist) },
            onBatchDone = onPrefetchDone
        )
    }
}

/**
 * アーティスト／アルバム情報のポップアップ（M289）:
 * 画像・名前・説明全文（スクロール可）をぼかしダイアログで出す。
 */
@Composable
fun ArtistInfoPopup(
    image: Bitmap?,
    title: String,
    subtitle: String,
    description: String?,
    onDismiss: () -> Unit,
    artistName: String? = null,
    descSource: String? = null,
    browseFocus: BrowseFocusState? = null,
    onJumpToArtist: ((String) -> Unit)? = null,
    trackTitle: String? = null,
    trackArtist: String? = null
) {
    val popupContext = LocalContext.current
    val popupScope = rememberCoroutineScope()
    // 手動で画像を選び直したら、その場で表示も差し替える（M340）
    var imageOverride by remember { mutableStateOf<Bitmap?>(null) }
    var overrideSet by remember { mutableStateOf(false) }
    val shownImage = if (overrideSet) imageOverride else image
    var pickerOpen by remember { mutableStateOf(false) }
    // 説明文を候補から選び直したら、その場で表示も差し替える（M488）
    var descPickerOpen by remember { mutableStateOf(false) }
    var descOverride by remember { mutableStateOf<String?>(null) }
    var descSourceOverride by remember { mutableStateOf<String?>(null) }
    val shownDescription = descOverride ?: description
    val shownDescSource = if (descOverride != null) descSourceOverride else descSource
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            LucideIcon(
                icon = LucideX,
                size = 20.dp,
                color = Color.White,
                modifier = Modifier
                    .pressScale()
                    .clickable { onDismiss() }
            )
        }
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp
            )
        }
        if (shownImage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Image(
                bitmap = shownImage.asImageBitmap(),
                contentDescription = null,
                // 全体が収まるように出す（M486。Cropだと縦長画像の頭や足が切れる）
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        if (artistName != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f))
                    .pressScale()
                    .clickable { pickerOpen = true }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LucideIcon(LucideImage, size = 15.dp, color = Color.White.copy(alpha = 0.9f))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "画像を変更",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.5.sp
                    )
                }
            }
        }
        if (artistName != null && onJumpToArtist != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f))
                    .clickable { onJumpToArtist(artistName); onDismiss() }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LucideIcon(LucideUser, size = 15.dp, color = Color.White.copy(alpha = 0.9f))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "このアーティストへジャンプ",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.5.sp
                    )
                }
            }
        }
        if (artistName != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f))
                    .pressScale()
                    .clickable { descPickerOpen = true }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LucideIcon(LucidePencil, size = 15.dp, color = Color.White.copy(alpha = 0.9f))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "説明を変更",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.5.sp
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        val scrollState = rememberScrollState()
        if (description.isNullOrBlank() && browseFocus?.infoLoading == true) {
            // キャッシュが無くて取得中は、ぐるぐる＋「取得中」を出す（M354）
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "取得中",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp
                )
            }
        } else if (!shownDescription.isNullOrBlank()) {
            // キャッシュ由来の情報なら、最後の行に小さく取得日時を添える（M355）
            val cacheNote = if (browseFocus?.infoFromCache == true) {
                browseFocus?.infoFetchedAt?.let { formatCacheNote(it) }
            } else null
            if (cacheNote != null) {
                val annotated = buildAnnotatedString {
                    append(shownDescription)
                    append("\n")
                    withStyle(SpanStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f))) {
                        append(cacheNote)
                    }
                }
                Text(
                    text = annotated,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(scrollState)
                )
            } else {
                Text(
                    text = shownDescription ?: "",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(scrollState)
                )
            }
        } else {
            Text(
                text = "情報を取得できませんでした",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 14.sp,
                lineHeight = 22.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(scrollState)
            )
        }
        if (!shownDescription.isNullOrBlank() && shownDescSource != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "（${shownDescSource}から引用）",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.sp
            )
        }
    }
    if (descPickerOpen && artistName != null) {
        ArtistDescPickerDialog(
            artistName = artistName,
            onDismiss = { descPickerOpen = false },
            onApplied = { text, source ->
                descOverride = text
                descSourceOverride = source
                descPickerOpen = false
            },
            onAutoReset = { descPickerOpen = false }
        )
    }
    if (pickerOpen && artistName != null) {
        ArtistImagePickerDialog(
            artistName = artistName,
            onDismiss = { pickerOpen = false },
            onPickedBytes = { bytes ->
                popupScope.launch {
                    val ok = ArtistInfoManager.setArtistImageBytes(popupContext, artistName, bytes)
                    if (ok) {
                        imageOverride = ArtistInfoManager.cachedArtistImage(popupContext, artistName)
                        overrideSet = true
                        browseFocus?.let { it.artistInfoVersion++ }
                    }
                    pickerOpen = false
                }
            },
            onPicked = { url ->
                popupScope.launch {
                    val ok = ArtistInfoManager.setArtistImage(popupContext, artistName, url)
                    if (ok) {
                        imageOverride = if (url == null) null else ArtistInfoManager.cachedArtistImage(popupContext, artistName)
                        overrideSet = true
                        browseFocus?.let { it.artistInfoVersion++ }
                    }
                    pickerOpen = false
                }
            }
        )
    }
}

/** 候補サムネイルの読み込み（M340。UI 側の簡易ローダ） */
private fun loadCandidateThumb(urlString: String): Bitmap? = try {
    val conn = URL(urlString).openConnection() as HttpURLConnection
    conn.requestMethod = "GET"
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    conn.setRequestProperty("User-Agent", "NissinGeppoMusic")
    if (conn.responseCode != 200) {
        conn.disconnect()
        null
    } else {
        val bytes = conn.inputStream.use { it.readBytes() }
        conn.disconnect()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 288 || bounds.outHeight / sample > 288) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
} catch (e: Exception) {
    null
}

/** 候補ピッカーの検索欄（M477）: 小さなラベル＋入力欄 */
@Composable
private fun PickerSearchField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(Color(0xFF88C0FF)),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** 候補ピッカーの検索ボタン（M477） */
@Composable
private fun PickerSearchButton(onSearch: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .pressScale()
            .clickable { onSearch() }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "この条件で検索", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
    }
}

/**
 * アーティスト画像の候補ピッカー（M340）: Deezer の検索結果から選ぶ。
 * 「画像を使わない」を選ぶと自動画像を外して曲のアートワーク表示に戻る。
 */
/**
 * 説明文の候補ピッカー（M488）: VocaDB／初音ミクWiki／Wikipediaの説明を並べ、
 * タップでそのアーティストの説明として保存する（手動の印が付き、自動取得で上書きされなくなる）
 */
@Composable
fun ArtistDescPickerDialog(
    artistName: String,
    onDismiss: () -> Unit,
    onApplied: (String, String) -> Unit,
    onAutoReset: () -> Unit
) {
    val pickerContext = LocalContext.current
    val pickerScope = rememberCoroutineScope()
    var candidates by remember { mutableStateOf<List<ArtistInfoManager.DescCandidate>?>(null) }
    var applying by remember { mutableStateOf(false) }
    LaunchedEffect(artistName) {
        candidates = try {
            ArtistInfoManager.fetchArtistDescriptionCandidates(pickerContext, artistName)
        } catch (e: Exception) {
            emptyList()
        }
    }
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                text = "説明を選ぶ",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            LucideIcon(
                icon = LucideX,
                size = 20.dp,
                color = Color.White,
                modifier = Modifier.pressScale().clickable { onDismiss() }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = artistName,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 12.5.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        val list = candidates
        if (list == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "候補を取得中…",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 13.5.sp
                )
            }
        } else if (list.isEmpty()) {
            Text(
                text = "候補が見つかりませんでした",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 13.5.sp
            )
        } else {
            Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                list.forEach { cand ->
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .pressScale()
                            .clickable(enabled = !applying) {
                                applying = true
                                pickerScope.launch {
                                    val saved = try {
                                        ArtistInfoManager.setArtistDescriptionManually(pickerContext, artistName, cand.text, cand.source)
                                    } catch (e: Exception) {
                                        null
                                    }
                                    if (saved != null) onApplied(saved, cand.source) else applying = false
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = cand.source,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = cand.text,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f))
                .pressScale()
                .clickable {
                    ArtistInfoManager.clearArtistDescriptionManual(pickerContext, artistName)
                    onAutoReset()
                }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "おまかせ（自動で選ぶ）に戻す",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun ArtistImagePickerDialog(
    artistName: String,
    onDismiss: () -> Unit,
    onPicked: (String?) -> Unit,
    onPickedBytes: (ByteArray) -> Unit
) {
    val dialogContext = LocalContext.current
    val dialogScope = rememberCoroutineScope()
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            dialogScope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    try {
                        dialogContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } catch (e: Exception) {
                        null
                    }
                }
                if (bytes != null) onPickedBytes(bytes)
            }
        }
    }
    var candidates by remember { mutableStateOf<List<ArtistInfoManager.ImageCandidate>?>(null) }
    var thumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var fetchDone by remember { mutableStateOf(false) }
    // 検索欄（M477）: 初期値は対象アーティスト名。書き換えて検索すると候補を取り直す
    var queryName by remember { mutableStateOf(artistName) }
    var searchSeq by remember { mutableStateOf(0) }
    LaunchedEffect(searchSeq) {
        candidates = null
        thumbs = emptyMap()
        fetchDone = false
        val list = ArtistInfoManager.fetchImageCandidates(queryName, dialogContext) { partial ->
            candidates = partial
        }
        candidates = list
        fetchDone = true
        for (c in list) {
            val bmp = withContext(Dispatchers.IO) { loadCandidateThumb(c.imageUrl) }
            if (bmp != null) thumbs = thumbs + (c.imageUrl to bmp)
        }
    }
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                text = "画像の候補",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            LucideIcon(
                icon = LucideX,
                size = 20.dp,
                color = Color.White,
                modifier = Modifier
                    .pressScale()
                    .clickable { onDismiss() }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        PickerSearchField("アーティスト名", queryName) { queryName = it }
        Spacer(modifier = Modifier.height(10.dp))
        PickerSearchButton { searchSeq++ }
        Spacer(modifier = Modifier.height(12.dp))
        val list = candidates
        if (list == null) {
            Text(
                text = "候補を取得中…",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp
            )
        } else if (list.isEmpty()) {
            Text(
                text = "候補が見つかりませんでした",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
            ) {
                items(list) { cand ->
                    Column(
                        modifier = Modifier
                            .padding(4.dp)
                            .pressScale()
                            .clickable { onPicked(cand.imageUrl) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            val bmp = thumbs[cand.imageUrl]
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter, // M536: 立ち絵は上寄せ
                                    modifier = Modifier.fillMaxWidth().height(84.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = cand.name,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (list != null && !fetchDone) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "残りの候補を取得中…",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "画像を使わない",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 13.sp,
            modifier = Modifier
                .pressScale()
                .clickable { onPicked(null) }
                .padding(vertical = 4.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "端末の画像を選ぶ",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 13.sp,
            modifier = Modifier
                .pressScale()
                .clickable { fileLauncher.launch(arrayOf("image/*")) }
                .padding(vertical = 4.dp)
        )
    }
}

/**
 * 背景画像（MVサムネ）の候補ピッカー（M414）: YouTube（MusicBrainz経由・高画質）とニコニコの候補から選ぶ。
 * 選ぶとその画像がこの曲のサムネイルとして保存され、背景にも即反映される（thumbRevision 経由）。
 */
@Composable
fun ThumbPickerDialog(
    trackTitle: String,
    trackArtist: String,
    onDismiss: () -> Unit,
    onApplied: () -> Unit
) {
    val dialogContext = LocalContext.current
    val dialogScope = rememberCoroutineScope()
    var candidates by remember { mutableStateOf<List<ThumbnailManager.ThumbCandidate>?>(null) }
    var thumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var current by remember { mutableStateOf<Bitmap?>(null) }
    var applying by remember { mutableStateOf(false) }
    var thumbState by remember { mutableStateOf(-1) }
    var fetchDone by remember { mutableStateOf(false) }
    // 検索欄（M477）: 初期値はこの曲の曲名・アーティスト名。候補の検索条件だけを変え、
    // 適用先は常にこの曲のまま
    var queryTitle by remember { mutableStateOf(trackTitle) }
    var queryArtist by remember { mutableStateOf(trackArtist) }
    var searchSeq by remember { mutableStateOf(0) }
    LaunchedEffect(searchSeq) {
        candidates = null
        thumbs = emptyMap()
        fetchDone = false
        thumbState = withContext(Dispatchers.IO) { ThumbnailManager.thumbStateOf(dialogContext, trackTitle, trackArtist) }
        current = withContext(Dispatchers.IO) { ThumbnailManager.loadCached(dialogContext, trackTitle, trackArtist) }
        val list = withContext(Dispatchers.IO) {
            ThumbnailManager.findThumbCandidates(queryTitle, queryArtist) { partial ->
                candidates = partial
            }
        }
        candidates = list
        fetchDone = true
        for (c in list) {
            val bmp = withContext(Dispatchers.IO) { loadCandidateThumb(c.thumbUrl) }
            if (bmp != null) thumbs = thumbs + (c.videoId to bmp)
        }
    }
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                text = "背景画像の候補",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            LucideIcon(
                icon = LucideX,
                size = 20.dp,
                color = Color.White,
                modifier = Modifier
                    .pressScale()
                    .clickable { onDismiss() }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = trackTitle,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(12.dp))
        PickerSearchField("曲名", queryTitle) { queryTitle = it }
        Spacer(modifier = Modifier.height(8.dp))
        PickerSearchField("アーティスト名", queryArtist) { queryArtist = it }
        Spacer(modifier = Modifier.height(10.dp))
        PickerSearchButton { searchSeq++ }
        if (current != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "現在の背景",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Image(
                bitmap = current!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
        if (thumbState == 3) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "アートワークで代用中です（候補を選ぶとサムネに戻ります）",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp
            )
        } else if (current != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "アートワークに戻す",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                modifier = Modifier
                    .pressScale()
                    .clickable {
                        if (!applying) {
                            applying = true
                            dialogScope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    ThumbnailManager.useArtworkInstead(dialogContext, trackTitle, trackArtist)
                                }
                                if (ok) onApplied() else applying = false
                            }
                        }
                    }
                    .padding(vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        val list = candidates
        if (applying) {
            Text(
                text = "適用中…",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp
            )
        } else if (list == null) {
            Text(
                text = "候補を取得中…",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp
            )
        } else if (list.isEmpty()) {
            Text(
                text = "候補が見つかりませんでした",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(list) { cand ->
                    Column(
                        modifier = Modifier
                            .padding(4.dp)
                            .pressScale()
                            .clickable {
                                if (!applying) {
                                    applying = true
                                    dialogScope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            ThumbnailManager.applyThumbCandidate(dialogContext, trackTitle, trackArtist, cand)
                                        }
                                        if (ok) onApplied() else applying = false
                                    }
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            val bmp = thumbs[cand.videoId]
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(84.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (cand.videoTitle.isNotBlank()) cand.source + "：" + cand.videoTitle else cand.source,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (list != null && !applying && !fetchDone) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "残りの候補を取得中…",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
    }
}

/**
 * ジャケットの候補ピッカー（M510）: iTunes と MusicBrainz（Cover Art Archive）から
 * アルバム画像の候補を探して選ばせる。読み込み中はスピナーを出す。
 * 端末の画像から選ぶ従来の方法もここから入れる
 */
@Composable
fun ArtworkPickerDialog(
    trackTitle: String,
    trackArtist: String,
    filePath: String,
    uriString: String,
    onDismiss: () -> Unit,
    onPickFromDevice: () -> Unit,
    onApplied: () -> Unit
) {
    val dialogContext = LocalContext.current
    val dialogScope = rememberCoroutineScope()
    var candidates by remember { mutableStateOf<List<ThumbnailManager.ArtworkCandidate>?>(null) }
    var thumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var applying by remember { mutableStateOf(false) }
    var fetchDone by remember { mutableStateOf(false) }
    var queryTitle by remember { mutableStateOf(trackTitle) }
    var queryArtist by remember { mutableStateOf(trackArtist) }
    var searchSeq by remember { mutableStateOf(0) }
    LaunchedEffect(searchSeq) {
        candidates = null
        thumbs = emptyMap()
        fetchDone = false
        val list = withContext(Dispatchers.IO) {
            ThumbnailManager.findArtworkCandidates(queryTitle, queryArtist) { partial ->
                candidates = partial
            }
        }
        candidates = list
        fetchDone = true
        for (c in list) {
            val bmp = withContext(Dispatchers.IO) { loadCandidateThumb(c.imageUrl.replace("front-1200", "front-500")) }
            if (bmp != null) thumbs = thumbs + (c.imageUrl to bmp)
        }
    }
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                text = "ジャケットの候補",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            LucideIcon(
                icon = LucideX,
                size = 20.dp,
                color = Color.White,
                modifier = Modifier
                    .pressScale()
                    .clickable { onDismiss() }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = trackTitle,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(12.dp))
        PickerSearchField("曲名", queryTitle) { queryTitle = it }
        Spacer(modifier = Modifier.height(8.dp))
        PickerSearchField("アーティスト名", queryArtist) { queryArtist = it }
        Spacer(modifier = Modifier.height(10.dp))
        PickerSearchButton { searchSeq++ }
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f))
                .pressScale()
                .clickable { onPickFromDevice() }.padding(vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("端末の画像から選ぶ", color = Color.White.copy(alpha = 0.92f), fontSize = 13.5.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))
        val list = candidates
        when {
            applying -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "適用中…",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp
                )
            }
            list == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "候補を取得中…",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp
                )
            }
            list.isEmpty() -> Text(
                text = "候補が見つかりませんでした",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(list) { cand ->
                    Column(
                        modifier = Modifier
                            .padding(4.dp)
                            .pressScale()
                            .clickable {
                                if (!applying) {
                                    applying = true
                                    dialogScope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            ThumbnailManager.applyArtworkCandidate(dialogContext, filePath, uriString, cand)
                                        }
                                        if (ok) onApplied() else applying = false
                                    }
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            val bmp = thumbs[cand.imageUrl]
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (cand.label.isNotBlank()) cand.source + "：" + cand.label else cand.source,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (list != null && !applying && !fetchDone) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "残りの候補を取得中…",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }
        }
    }
}

/** キャッシュ注記（例: （2026年12月6日14時05分時点の情報））（M355） */
private fun formatCacheNote(fetchedAt: Long): String {
    val f = java.text.SimpleDateFormat("yyyy年M月d日H時mm分", java.util.Locale.JAPAN)
    return "（" + f.format(java.util.Date(fetchedAt)) + "時点の情報）"
}

/**
 * 複数アーティストの候補選択（M363）: 画像＋名前（＋（）内の別名）のリストから、
 * どちらの情報を見るか選ばせる。
 */
@Composable
fun ArtistChooserDialog(
    groups: List<Pair<String, List<String>>>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val chooserContext = LocalContext.current
    val images = remember(groups) {
        groups.associate { it.first to ArtistInfoManager.cachedArtistImage(chooserContext, it.first) }
    }
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                text = "アーティストを選ぶ",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            LucideIcon(
                icon = LucideX,
                size = 20.dp,
                color = Color.White,
                modifier = Modifier
                    .pressScale()
                    .clickable { onDismiss() }
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        groups.forEach { (main, aliases) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale()
                    .clickable { onSelect(main) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bmp = images[main]
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter, // M536: 立ち絵は上寄せ
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        LucideIcon(icon = LucideUser, size = 24.dp, color = Color.White.copy(alpha = 0.6f))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = main,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (aliases.isNotEmpty()) {
                        Text(
                            text = aliases.joinToString("・"),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
