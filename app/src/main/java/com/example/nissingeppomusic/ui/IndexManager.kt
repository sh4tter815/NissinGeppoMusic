package com.example.nissingeppomusic.ui

import com.example.nissingeppomusic.data.ArtistInfoManager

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
import androidx.compose.ui.graphics.ImageBitmap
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
import com.example.nissingeppomusic.data.AppPreferenceManager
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

// 索引まわり（頭文字・五十音ソート・読み判定）と名前読みダイアログ。MainLauncherScreen から分離。
private val INDEX_SKIP_PREFIX = setOf('「','」','『','』','【','】','〈','〉','《','》','(',')','（','）','[',']','［','］','{','}','｛','｝','"','\'','“','”','‘','’','«','»','‹','›')

/** 索引用の最初の意味ある文字（冒頭の空白と括弧・引用符を飛ばす。M395） */
fun firstIndexChar(label: String): Char? =
    label.dropWhile { it.isWhitespace() || it in INDEX_SKIP_PREFIX }.firstOrNull()

fun initialsOfLabel(label: String): Pair<String, String> {
    val firstChar = firstIndexChar(label) ?: return Pair("＃", "＃")
    val englishInitial = if (firstChar.isLetter() && firstChar.code < 128) {
        firstChar.uppercaseChar().toString()
    } else {
        "＃"
    }
    return Pair(japaneseGroupOf(firstChar), englishInitial)
}

/** カタカナをひらがなに寄せて小文字化する（五十音順ソート用）。MusicRepository.toHiragana と同じ変換 */
fun hiraganaSortKey(text: String): String {
    // 並び順も冒頭の括弧・引用符を飛ばした文字で決める（M395）
    val stripped = text.dropWhile { it.isWhitespace() || it in INDEX_SKIP_PREFIX }
    return stripped.lowercase().map { ch ->
        val code = ch.code
        if (code in 0x30A1..0x30FA) (code - 0x60).toChar() else ch
    }.joinToString("")
}

// M659: 文字単位索引（あいうえお）。濁点・小文字は清音に寄せる
val INDEX_ITEMS_KANA = listOf(
    "あ","い","う","え","お","か","き","く","け","こ","さ","し","す","せ","そ",
    "た","ち","つ","て","と","な","に","ぬ","ね","の","は","ひ","ふ","へ","ほ",
    "ま","み","む","め","も","や","ゆ","よ","ら","り","る","れ","ろ","わ","を","ん","＃"
) + ('A'..'Z').map { it.toString() }

fun kanaInitialOf(app: AppInfo): String {
    val src = if (app.customYomi.isNotBlank()) app.customYomi else app.label
    val ch = firstIndexChar(src) ?: return "＃"
    val hira = if (ch.code in 0x30A1..0x30FA) (ch.code - 0x60).toChar() else ch
    val base = when (hira) {
        'ぁ' -> 'あ'; 'ぃ' -> 'い'; 'ぅ' -> 'う'; 'ぇ' -> 'え'; 'ぉ' -> 'お'
        'が' -> 'か'; 'ぎ' -> 'き'; 'ぐ' -> 'く'; 'げ' -> 'け'; 'ご' -> 'こ'
        'ざ' -> 'さ'; 'じ' -> 'し'; 'ず' -> 'す'; 'ぜ' -> 'せ'; 'ぞ' -> 'そ'
        'だ' -> 'た'; 'ぢ' -> 'ち'; 'づ' -> 'つ'; 'で' -> 'て'; 'ど' -> 'と'; 'っ' -> 'つ'
        'ば', 'ぱ' -> 'は'; 'び', 'ぴ' -> 'ひ'; 'ぶ', 'ぷ' -> 'ふ'; 'べ', 'ぺ' -> 'へ'; 'ぼ', 'ぽ' -> 'ほ'
        'ゃ' -> 'や'; 'ゅ' -> 'ゆ'; 'ょ' -> 'よ'; 'ゎ' -> 'わ'
        else -> hira
    }
    return when {
        base.toString() in INDEX_ITEMS_KANA -> base.toString()
        ch.isLetter() && ch.code < 128 -> ch.uppercaseChar().toString()
        else -> app.initialJapanese.ifBlank { "＃" }
    }
}

fun japaneseGroupOf(ch: Char): String {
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

@Composable
fun NameYomiDialog(
    name: String,
    kindLabel: String,
    currentYomi: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    confirmText: String = "保存",
    estimated: Boolean = false,
    // M434: 連続登録で「今は決めずに次へ」するためのスキップ。null の時はボタンを出さない
    onSkip: (() -> Unit)? = null
) {
    // 対象が切り替わったら入力欄を作り直す（M403: 連続登録で前の入力が残らないように）
    var yomi by remember(name, currentYomi) { mutableStateOf(currentYomi) }
    // M243: 他のポップアップと同じ「ぼかし背景＋白文字」に統一
    BlurDialog(onDismissRequest = onDismiss) {
        BlurDialogTitle("$kindLabel の読み仮名", icon = LucideLanguages, onClose = onDismiss)
        Spacer(Modifier.height(12.dp))
        Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        if (estimated) {
            Spacer(Modifier.height(6.dp))
            Text("この読み仮名は自動推定です。確認して保存すると確定します。", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LucideIcon(if (kindLabel == "アルバム") LucideDisc else LucideUser, size = 16.dp, color = Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.width(4.dp))
            Text(kindLabel, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            OutlinedTextField(
                value = yomi,
                onValueChange = { yomi = it },
                singleLine = true,
                placeholder = { Text("読み仮名（ひらがな）", color = Color.Gray) },
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.Gray,
                    cursorColor = Color.White
                ),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "並び替えと頭文字の判定に使います。空にして保存すると登録を消します。",
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.6f)
        )
        Spacer(Modifier.height(8.dp))
        BlurDialogButtonRow(
            confirmText = confirmText,
            onConfirm = { onSave(yomi) },
            dismissText = "キャンセル",
            onDismiss = onDismiss,
            middleText = if (onSkip != null) "スキップ" else null,
            onMiddle = onSkip
        )
    }
}

/**
 * 曲名の読み仮名登録ダイアログ（M403）。曲の長押しオプションと、読み仮名なしフォルダの
 * 曲タップの両方から使う共通部品。先頭に曲情報ヘッダー（ホーム／ライブラリと同じもの）を出す
 */
@Composable
fun TrackYomiDialog(
    app: AppInfo,
    currentYomi: String,
    accentColor: Color = Color(0xFFE53935),
    status: SongHeaderStatus = SongHeaderStatus.NONE,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    confirmText: String = "保存",
    estimated: Boolean = false,
    // M434: 連続登録で「今は決めずに次へ」するためのスキップ。null の時はボタンを出さない
    onSkip: (() -> Unit)? = null
) {
    // 対象が切り替わったら入力欄を作り直す（M403: 連続登録で前の入力が残らないように）
    var yomi by remember(app.packageName, currentYomi) { mutableStateOf(currentYomi) }
    BlurDialog(onDismissRequest = onDismiss) {
        BlurDialogTitle("曲名 の読み仮名", icon = LucideLanguages, onClose = onDismiss)
        Spacer(Modifier.height(12.dp))
        SongInfoHeader(
            info = SongHeaderInfo(
                key = app.packageName,
                artwork = app.albumArt,
                title = app.label,
                artist = app.artist,
                album = app.album
            ),
            isFavorite = app.isFavorite,
            accentGlow = true,
            status = status,
            accentColor = accentColor,
            showButtons = false,
            onFavoriteClick = {}
        )
        if (estimated) {
            Spacer(Modifier.height(8.dp))
            Text("この読み仮名は自動推定です。確認して保存すると確定します。", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LucideIcon(LucideMusic, size = 16.dp, color = Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.width(4.dp))
            Text("曲名", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            OutlinedTextField(
                value = yomi,
                onValueChange = { yomi = it },
                singleLine = true,
                placeholder = { Text("読み仮名（ひらがな）", color = Color.Gray) },
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.Gray,
                    cursorColor = Color.White
                ),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "並び替えと頭文字の判定に使います。空にして保存すると登録を消します。",
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.6f)
        )
        Spacer(Modifier.height(8.dp))
        BlurDialogButtonRow(
            confirmText = confirmText,
            onConfirm = { onSave(yomi) },
            dismissText = "キャンセル",
            onDismiss = onDismiss,
            middleText = if (onSkip != null) "スキップ" else null,
            onMiddle = onSkip
        )
    }
}

/**
 * ライブラリの並び替え状態ホルダー（M242fix）。
 * MergeScreen の最大ラムダの捕捉を増やさないため、並び替え関連の状態をここに集約する。
 */
class LibrarySortState(mode: String, descending: Boolean) {
    var mode by mutableStateOf(mode)
    var descending by mutableStateOf(descending)
    /** アルバム内の並び: false=トラック順（既定） / true=曲名の五十音順＋索引 */
    var albumByTitle by mutableStateOf(false)
    // 絞り込みを閉じた時に戻る項目（"artist::名前" / "album::名前"。M341。監視不要なので素の var）
    var pendingDiscRestore: String? = null
    var prevArtistFilter: String? = null
    var prevAlbumFilter: String? = null
    // M365: 重い処理中の読み込み表示と、絞り込みを閉じる要求（先に表示を出してから実行する）
    var busyVisible by mutableStateOf(false)
    var filterClearKind: String? = null
    var filterClearCount by mutableStateOf(0)
}

private val ARTIST_SPLIT_REGEX = Regex(
    """\s*[・、,，]\s*|\s+(?:&|×|/|x|\+|＋)\s+|\s*\b(?:featuring\s+|feat\.?\s*|ft\.?\s*)""",
    RegexOption.IGNORE_CASE
)

/**
 * アーティスト名を共演表記で分割する（M333）。
 * 「うたたP Feat. 初音ミク」→ [うたたP, 初音ミク] のように、
 * feat系・「・」「、」「,」「，」・「 & 」「 × 」「 / 」「 x 」で割って、それぞれを独立したアーティストとして扱う（M338 でカンマと x、M370 で + と ＋ を追加。空白なしの + は割らない）。
 * 「じん（自然の敵P）」のような（）の別名表記は、本体名と別名の両方に登録する（M339）。
 * 曲情報の表示名は変えず、アーティスト一覧のグループ化と絞り込みだけに使う。
 */
private val ARTIST_PAREN_REGEX = Regex("""[（(]([^（）()]*)[）)]""")

// 例外: そのまま区切りで割ると意味が変わる組み合わせ（M370）
// 「鏡音リン・レン」を普通に割ると「鏡音リン」と「レン」になってしまうため、「鏡音レン」として扱う
private val ARTIST_SPLIT_EXCEPTIONS = mapOf(
    "鏡音リン・レン" to listOf("鏡音リン", "鏡音レン")
)

// 分割結果のメモ（M376）: 同じ表記は二度計算しない（分割は正規表現で重い）
private val splitArtistsCache = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

fun splitArtists(artist: String): List<String> {
    splitArtistsCache[artist]?.let { return it }
    val raw = splitArtistsUncached(artist)
    // 変種名（初音ミク Append／初音ミク Dark 等）は基底名へ寄せて同一アーティストとして扱う（M410）
    val result = raw.map { baseArtistName(it) }.filter { it.isNotBlank() }.distinct().ifEmpty { raw }
    if (splitArtistsCache.size > 8192) splitArtistsCache.clear()
    splitArtistsCache[artist] = result
    return result
}

/** アーティスト名末尾の変種サフィックス（Append／Dark／Sweet 等）を落として基底名を返す（M410） */
private val ARTIST_VARIANT_WORDS = setOf("append", "dark", "sweet", "solid", "soft", "vivid", "light", "power", "whisper")

fun baseArtistName(name: String): String {
    var n = name.trim().replace('　', ' ')
    // 末尾の（）書きが変種だけの表記なら落とす
    while (true) {
        val m = Regex("""\s*[（(]([^（）()]*)[）)]\s*$""").find(n) ?: break
        val parts = m.groupValues[1].trim().split(' ', '・', '/', '、', ',').filter { it.isNotBlank() }
        if (parts.isNotEmpty() && parts.all { it.lowercase() in ARTIST_VARIANT_WORDS }) {
            n = n.substring(0, m.range.first).trim()
        } else break
    }
    // 末尾の変種トークンを落とす（空白区切り・直付けの両方。直付けは直前が小文字英字なら単語の一部とみて落とさない）
    while (true) {
        val tokens = n.split(' ').filter { it.isNotBlank() }
        if (tokens.size >= 2 && tokens.last().lowercase() in ARTIST_VARIANT_WORDS) {
            n = tokens.dropLast(1).joinToString(" ")
            continue
        }
        val lower = n.lowercase()
        val hit = ARTIST_VARIANT_WORDS.firstOrNull { w ->
            lower.endsWith(w) && n.length > w.length && n[n.length - w.length - 1] !in 'a'..'z'
        }
        if (hit != null) {
            n = n.dropLast(hit.length).trim()
            continue
        }
        break
    }
    return if (n.isBlank()) name.trim() else n
}

/** 名前全体が変種表記だけ（Dark 等）かどうか。（）内の別名がこれだけの場合はアーティストとして登録しない */
private fun isVariantOnlyName(name: String): Boolean {
    val parts = name.split(' ', '　', '・', '/', '、', ',').filter { it.isNotBlank() }
    return parts.isNotEmpty() && parts.all { it.lowercase() in ARTIST_VARIANT_WORDS }
}

private fun splitArtistsUncached(artist: String): List<String> {
    if (artist.isBlank()) return emptyList()
    // M339: まず（）の別名を取り出してから本体を区切りで割る（（）の中の区切りで壊さないため）
    val aliases = ARTIST_PAREN_REGEX.findAll(artist).map { it.groupValues[1] }.toList()
    val basePart = ARTIST_PAREN_REGEX.replace(artist, " ")
    val out = mutableListOf<String>()
    val exception = ARTIST_SPLIT_EXCEPTIONS[basePart.trim()]
    if (exception != null) {
        out.addAll(exception)
    } else {
        out.addAll(basePart.split(ARTIST_SPLIT_REGEX).map { it.trim() }.filter { it.isNotBlank() })
    }
    for (alias in aliases) {
        // （）内側も区切りで割って登録する。ただし変種だけの表記（（Dark）等）はアーティストとして登録しない（M410）
        out.addAll(alias.split(ARTIST_SPLIT_REGEX).map { it.trim() }.filter { it.isNotBlank() && !isVariantOnlyName(it) })
    }
    return if (out.isEmpty()) listOf(artist.trim()) else out.distinct()
}

private val FEAT_MARKER_REGEX = Regex("""\b(?:featuring|feat|ft)\.?\s*""", RegexOption.IGNORE_CASE)

/**
 * アーティスト表記の feat. 以降に書かれた名前だけを取り出す（M462）。
 * 例: "wowaka feat. 初音ミク" → ["初音ミク"]。feat が無ければ空。
 * メイン側に既にいる名前は除く
 */
fun featArtistNames(artist: String): List<String> {
    val m = FEAT_MARKER_REGEX.find(artist) ?: return emptyList()
    val tail = artist.substring(m.range.last + 1)
    if (tail.isBlank()) return emptyList()
    val mainNames = splitArtists(artist.substring(0, m.range.first))
    return splitArtists(tail).filter { it !in mainNames }
}

/**
 * アーティストを「本人（メイン名＋（）内の別名）」の組で返す（M363）。
 * 例: "wowaka （現実逃避P） Feat. 初音ミク" → [("wowaka", ["現実逃避P"]), ("初音ミク", [])]
 * 情報ポップアップの候補選択に使う。分割の規則は splitArtists と同じ。
 */
fun splitArtistGroups(artist: String): List<Pair<String, List<String>>> {
    if (artist.isBlank()) return emptyList()
    // 例外表にあれば、その分け方をそのまま使う（M370）
    ARTIST_SPLIT_EXCEPTIONS[artist.trim()]?.let { names -> return names.map { it to emptyList() } }
    // （）内をプレースホルダに置き換えてから本体を割り、（）が属していた区画へ別名として戻す
    val aliasByKey = mutableMapOf<String, String>()
    var n = 0
    val marked = ARTIST_PAREN_REGEX.replace(artist) { m ->
        val key = "\u0001" + (n++) + "\u0002"
        aliasByKey[key] = m.groupValues[1]
        key
    }
    val groups = mutableListOf<Pair<String, List<String>>>()
    for (segment in marked.split(ARTIST_SPLIT_REGEX)) {
        var main = segment
        val segAliases = mutableListOf<String>()
        for ((key, aliasText) in aliasByKey) {
            if (main.contains(key)) {
                segAliases.addAll(aliasText.split(ARTIST_SPLIT_REGEX).map { it.trim() }.filter { it.isNotBlank() })
                main = main.replace(key, " ")
            }
        }
        val mainName = main.trim()
        if (mainName.isNotBlank()) {
            groups.add(mainName to segAliases)
        } else {
            // 区画自体が（）だけだった場合は、別名をそれぞれ本人として扱う
            segAliases.forEach { groups.add(it to emptyList()) }
        }
    }
    return groups.distinctBy { it.first }
}

/**
 * ライブラリの並び替え・絞り込み（M198 で Main から集約）。
 * 並び替えモード／アルバム・アーティスト絞り込み／検索／非表示モードに応じて表示対象を作る。
 * 読み仮名マップは必要な分岐でのみ prefs から読む（Main にあった呼び出しをそのまま移した）。
 */
// アーティスト分類のキャッシュ（M376）: 曲一覧の実体が同じ間は使い回す
private var artistGroupingSource: List<AppInfo>? = null
private var artistGroupingCache: Map<String, List<AppInfo>>? = null

// アーティスト画像の ImageBitmap 包装キャッシュ（M377）: 再計算のたびに包み直すと項目が
// 「別物」になり、フォーカス処理が再実行され続けるため、同じ Bitmap には同じ包装を返す
private val artistIconBitmapCache = HashMap<String, Pair<Bitmap, ImageBitmap>>()

private fun artistIconBitmap(name: String, bmp: Bitmap): ImageBitmap {
    val hit = artistIconBitmapCache[name]
    if (hit != null && hit.first === bmp) return hit.second
    val wrapped = bmp.asImageBitmap()
    if (artistIconBitmapCache.size > 512) artistIconBitmapCache.clear()
    artistIconBitmapCache[name] = bmp to wrapped
    return wrapped
}

private fun artistGrouping(allApps: List<AppInfo>): Map<String, List<AppInfo>> {
    val cached = artistGroupingCache
    if (cached != null && artistGroupingSource === allApps) return cached
    val built = allApps.filter { !it.isHidden }
        .flatMap { track -> (splitArtists(track.artist) + track.credits.map { it.name }).distinct().map { name -> name to track } }
        .groupBy({ it.first }, { it.second })
    artistGroupingSource = allApps
    artistGroupingCache = built
    return built
}

private data class DisplayedAppsCacheEntry(
    val allApps: List<AppInfo>,
    val yomiMap: Map<String, String>,
    val playCounts: Map<String, Int>,
    val lastPlayedMap: Map<String, Long>,
    val artistStamp: Long,
    val result: List<AppInfo>
)

// 一覧の組み立て結果のキャッシュ（M379）: 材料（曲一覧・読み仮名・再生履歴・アーティスト画像）が
// 変わらない間は組み立て済みの結果をそのまま返し、スクロール中に再計算しない。
// 材料が変わったら、その一覧だけ1回だけ組み立て直して再びキャッシュする
private val displayedAppsCache = HashMap<String, DisplayedAppsCacheEntry>()

// 索引まわりの計算（M385: ラベル・存在集合・頭文字集合は全部ここ。MergeScreen は保持だけ）
private fun dayStartMs(t: Long): Long {
    val c = java.util.Calendar.getInstance()
    c.timeInMillis = t
    c.set(java.util.Calendar.HOUR_OF_DAY, 0)
    c.set(java.util.Calendar.MINUTE, 0)
    c.set(java.util.Calendar.SECOND, 0)
    c.set(java.util.Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

private fun dateLabelOf(ts: Long, todayStart: Long, unknownLabel: String): String {
    if (ts <= 0L) return unknownLabel
    val days = Math.round((todayStart - dayStartMs(ts)).toDouble() / 86400000.0).toInt().coerceAtLeast(0)
    return when {
        days <= 0 -> "今日"
        days == 1 -> "昨日"
        days in 2..6 -> "${days}日前"
        days in 7..29 -> "1週間以上前"
        else -> "1か月以上前"
    }
}

val RECENT_INDEX_ORDER = listOf("今日", "昨日", "2日前", "3日前", "4日前", "5日前", "6日前", "1週間以上前", "1か月以上前", "未再生")

class RecentIndexData(
    val labelOf: Map<String, String>,
    val presentLabels: Set<String>
)

fun computeRecentIndexData(allApps: List<AppInfo>, lastPlayedMap: Map<String, Long>): RecentIndexData {
    val todayStart = dayStartMs(System.currentTimeMillis())
    val labelOf = HashMap<String, String>()
    for (app in allApps) {
        labelOf[app.packageName] = dateLabelOf(lastPlayedMap[app.filePath] ?: 0L, todayStart, "未再生")
    }
    val presentLabels = buildSet {
        for (app in allApps) {
            if (app.isHidden) continue
            add(labelOf[app.packageName] ?: "未再生")
        }
    }
    return RecentIndexData(labelOf, presentLabels)
}

// 再生数モードの★段（再生数の五分位）
fun computeUsageTierMap(allApps: List<AppInfo>, playCounts: Map<String, Int>): Map<String, Int> {
    val used = allApps.filter { (playCounts[it.filePath] ?: 0) > 0 }
        .sortedByDescending { playCounts[it.filePath] ?: 0 }
    val n = used.size
    val map = HashMap<String, Int>()
    if (n > 0) {
        used.forEachIndexed { rank, app ->
            map[app.packageName] = 5 - minOf(4, (rank * 5) / n)
        }
    }
    return map
}

// 索引ダイヤルに出す頭文字の存在集合
fun computePresentInitials(allApps: List<AppInfo>): Set<String> {
    return buildSet {
        for (app in allApps) {
            if (app.isHidden) continue
            add(app.initialJapanese.ifBlank { "＃" })
            if (app.initialEnglish.isNotBlank()) add(app.initialEnglish)
        }
    }
}

// 追加日モードの索引データ（M382: 計算はここに置き、MergeScreen には持たせない）
val ADDED_INDEX_ORDER = listOf("今日", "昨日", "2日前", "3日前", "4日前", "5日前", "6日前", "1週間以上前", "1か月以上前", "不明")

class AddedIndexData(
    val labelOf: Map<String, String>,
    val presentLabels: Set<String>
)

fun computeAddedIndexData(allApps: List<AppInfo>): AddedIndexData {
    val todayStart = dayStartMs(System.currentTimeMillis())
    val labelOf = HashMap<String, String>()
    for (app in allApps) {
        labelOf[app.packageName] = dateLabelOf(app.dateAdded, todayStart, "不明")
    }
    val presentLabels = buildSet {
        for (app in allApps) {
            if (app.isHidden) continue
            add(labelOf[app.packageName] ?: "不明")
        }
    }
    return AddedIndexData(labelOf, presentLabels)
}

private fun artistEntriesStamp(context: Context?, names: Set<String>, yomiMap: Map<String, String>): Long {
    var h = yomiMap.hashCode().toLong()
    if (context != null) {
        for (name in names) {
            h = h * 31 + ArtistInfoManager.artistImageStamp(context, name)
        }
    }
    return h
}

fun computeDisplayedAppsBase(
    searchQuery: String,
    allApps: List<AppInfo>,
    isHideMode: Boolean,
    librarySortMode: String,
    selectedAlbumFilter: String?,
    selectedArtistFilter: String?,
    playCounts: Map<String, Int>,
    lastPlayedMap: Map<String, Long>,
    prefs: AppPreferenceManager,
    albumSortByTitle: Boolean = false,
    context: Context? = null
): List<AppInfo> {
    val yomiMap = prefs.getYomiMap()
    val key = "$isHideMode|$librarySortMode|$selectedAlbumFilter|$selectedArtistFilter|$albumSortByTitle|$searchQuery"
    val stamp = if (librarySortMode == "artist" && !isHideMode && searchQuery.isBlank()) {
        artistEntriesStamp(context, artistGrouping(allApps).keys, yomiMap)
    } else {
        0L
    }
    synchronized(displayedAppsCache) {
        val e = displayedAppsCache[key]
        if (e != null && e.allApps === allApps && e.yomiMap == yomiMap && e.playCounts == playCounts &&
            e.lastPlayedMap == lastPlayedMap && e.artistStamp == stamp
        ) {
            return e.result
        }
    }
    val result = computeDisplayedAppsBaseUncached(
        searchQuery, allApps, isHideMode, librarySortMode, selectedAlbumFilter, selectedArtistFilter,
        playCounts, lastPlayedMap, prefs, albumSortByTitle, context
    )
    synchronized(displayedAppsCache) {
        if (displayedAppsCache.size > 48) displayedAppsCache.clear()
        displayedAppsCache[key] = DisplayedAppsCacheEntry(allApps, yomiMap, playCounts, lastPlayedMap, stamp, result)
    }
    return result
}

private fun computeDisplayedAppsBaseUncached(
    searchQuery: String,
    allApps: List<AppInfo>,
    isHideMode: Boolean,
    librarySortMode: String,
    selectedAlbumFilter: String?,
    selectedArtistFilter: String?,
    playCounts: Map<String, Int>,
    lastPlayedMap: Map<String, Long>,
    prefs: AppPreferenceManager,
    albumSortByTitle: Boolean = false,
    context: Context? = null
): List<AppInfo> {
    return when {
    isHideMode -> allApps.filter { it.isHidden }
    selectedAlbumFilter != null -> {
        val albumTracks = allApps.filter { it.album == selectedAlbumFilter && !it.isHidden }
        if (albumSortByTitle) {
            // アルバム内を曲名の五十音順に並べ、頭文字も曲名基準に付け替える（索引で割り振れるように）
            albumTracks
                .map { track ->
                    val (jp, en) = initialsOfLabel(if (track.customYomi.isNotBlank()) track.customYomi else track.label)
                    if (track.initialJapanese == jp && track.initialEnglish == en) track
                    else track.copy(initialJapanese = jp, initialEnglish = en)
                }
                .sortedWith(compareBy(
                    { val i = INDEX_ITEMS.indexOf(it.initialJapanese); if (i < 0) INDEX_ITEMS.size else i },
                    { hiraganaSortKey(if (it.customYomi.isNotBlank()) it.customYomi else it.label) },
                    { it.label.lowercase() }
                ))
        } else {
            // 既定は「トラック順」（アルバム本来の曲順。番号ラベル付き）
            albumTracks
                .sortedWith(compareBy({ if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }, { it.label }))
                .mapIndexed { index, track -> track.copy(label = "${index + 1}. ${track.label}") }
        }
    }
    selectedArtistFilter != null -> {
        // アーティストの全曲をアルバムに関係なく五十音順に並べ、曲名の頭文字でインデックスする
        allApps
            .filter { track -> !track.isHidden && (splitArtists(track.artist).contains(selectedArtistFilter) || track.credits.any { it.name == selectedArtistFilter }) }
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
        // 検索は並び替えモードに関係なく全部を対象にし、曲→アーティスト→アルバムの
        // インデックス順に並べる（M465。M459のモード別検索を置き換え、曲名優先）
        val yomiMap = prefs.getYomiMap()
        val initialOrder = compareBy<AppInfo>(
            { val i = INDEX_ITEMS.indexOf(it.initialJapanese); if (i < 0) INDEX_ITEMS.size else i },
            { hiraganaSortKey(if (it.customYomi.isNotBlank()) it.customYomi else it.label) },
            { it.label.lowercase() }
        )
        val artistItems = artistGrouping(allApps).entries
            .filter { (name, _) ->
                name.contains(searchQuery, ignoreCase = true) ||
                        (yomiMap["artist::$name"] ?: "").contains(searchQuery, ignoreCase = true)
            }
            .map { (name, artistTracks) ->
                val first = artistTracks.first()
                val artistYomi = yomiMap["artist::$name"] ?: ""
                val (jp, en) = initialsOfLabel(if (artistYomi.isNotBlank()) artistYomi else name)
                val infoArt = context?.let { ArtistInfoManager.cachedArtistImage(it, name) }
                first.copy(
                    label = name,
                    packageName = "artist::" + name,
                    initialJapanese = jp,
                    initialEnglish = en,
                    customYomi = artistYomi,
                    albumArt = infoArt ?: first.albumArt,
                    iconBitmap = infoArt?.let { artistIconBitmap(name, it) } ?: first.iconBitmap
                )
            }
            .sortedWith(initialOrder)
        val albumItems = allApps.filter { !it.isHidden }
            .groupBy { it.album }
            .values
            .filter { albumTracks ->
                val album = albumTracks.first().album
                album.isNotBlank() && (album.contains(searchQuery, ignoreCase = true) ||
                        (yomiMap["album::$album"] ?: "").contains(searchQuery, ignoreCase = true))
            }
            .map { albumTracks ->
                val first = albumTracks.first()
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
            .sortedWith(initialOrder)
        val trackItems = allApps.filter {
            (it.label.contains(searchQuery, ignoreCase = true) ||
                    it.artist.contains(searchQuery, ignoreCase = true) ||
                    it.album.contains(searchQuery, ignoreCase = true) ||
                    it.customYomi.contains(searchQuery, ignoreCase = true) ||
                    it.initialJapanese.contains(searchQuery, ignoreCase = true) ||
                    it.searchAliases.any { alias -> alias.contains(searchQuery, ignoreCase = true) }) && !it.isHidden
        }
        trackItems + artistItems + albumItems
    }
    librarySortMode == "album" -> {
        val yomiMap = prefs.getYomiMap()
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
        val yomiMap = prefs.getYomiMap()
        // M333: 共演表記（Feat. など）は分割し、曲を各アーティストに登録する
        // M376: 分割＋分類は全曲走査が重いので、曲一覧が変わらない間は分類結果を使い回す
        artistGrouping(allApps)
            .entries
            .map { (name, artistTracks) ->
                val first = artistTracks.first()
                // アーティスト名の読み仮名が登録されていれば、頭文字と並びは読み優先
                val artistYomi = yomiMap["artist::" + name] ?: ""
                val (jp, en) = initialsOfLabel(if (artistYomi.isNotBlank()) artistYomi else name)
                // M334: 取得済みのアーティスト画像があれば、円盤のアイコンに使う
                val infoArt = context?.let { ArtistInfoManager.cachedArtistImage(it, name) }
                first.copy(
                    label = name,
                    packageName = "artist::" + name,
                    initialJapanese = jp,
                    initialEnglish = en,
                    customYomi = artistYomi,
                    albumArt = infoArt ?: first.albumArt,
                    iconBitmap = infoArt?.let { artistIconBitmap(name, it) } ?: first.iconBitmap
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
            .sortedWith(compareByDescending<AppInfo> { playCounts[it.filePath] ?: 0 }.thenBy { it.label.lowercase() })
    }
    librarySortMode == "recent" -> {
        allApps.filter { !it.isHidden }
            .sortedWith(compareByDescending<AppInfo> { lastPlayedMap[it.filePath] ?: 0L }.thenBy { it.label.lowercase() })
    }
    librarySortMode == "added" -> {
        // 端末に取り込んだ日時が新しい順（M381）。日時が無い曲は末尾
        allApps.filter { !it.isHidden }
            .sortedWith(compareByDescending<AppInfo> { it.dateAdded }.thenBy { it.label.lowercase() })
    }
    else -> allApps.filter { !it.isHidden }
}
}

/**
 * 索引ダイヤルの選択位置の保持（M190 を M198 で集約）。
 * 初期値は前回選択した文字から復元し、選択が変わるたびに保存する。
 */
@Composable
fun rememberIndexSelected(
    prefs: AppPreferenceManager,
    indexItems: List<String>
): MutableIntState {
    val state = remember {
        mutableIntStateOf(prefs.getAppListIndexChar()?.let { c -> indexItems.indexOf(c) }?.takeIf { it >= 0 } ?: 0)
    }
    val selectedChar = if (state.value in indexItems.indices) indexItems[state.value] else null
    LaunchedEffect(selectedChar) {
        selectedChar?.let { prefs.saveAppListIndexChar(it) }
    }
    return state
}
