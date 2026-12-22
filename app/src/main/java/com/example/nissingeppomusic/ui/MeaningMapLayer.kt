package com.example.nissingeppomusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.LibraryDatabase
import com.example.nissingeppomusic.data.YomiEstimator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * 歌詞の意味マップ（M604）: キャッシュ済み歌詞からよく出る言葉を集め、
 * 多い言葉ほど大きく散らす。タップでその言葉が出る曲一覧、曲タップで再生。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeaningMapLayer(
    tracks: List<AppInfo>,
    onPlaySong: (String, List<AppInfo>) -> Unit
) {
    val context = LocalContext.current
    var wordSongs by remember { mutableStateOf<Map<String, List<AppInfo>>>(emptyMap()) }
    var readCount by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var selectedWord by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tracks) {
        if (tracks.isEmpty()) return@LaunchedEffect
        loading = true
        val (result, read) = withContext(Dispatchers.IO) {
            val records = try { LibraryDatabase(context).loadTracks() ?: emptyList() } catch (e: Exception) { emptyList() }
            val byTitleArtist = tracks.associateBy { it.label to it.artist }
            val dir = File(context.filesDir, "lyrics")
            // M649: 旧キー（MD5）名のキャッシュも拾う。LyricsManager.cacheKey と同じ作り方
            fun legacyFile(title: String, artist: String, album: String): File {
                val raw = "v5|$title|$artist|$album"
                val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
                return File(dir, digest.joinToString("") { "%02x".format(it) } + ".lrc")
            }
            val map = mutableMapOf<String, MutableList<AppInfo>>()
            var readSongs = 0
            for (rec in records) {
                val app = byTitleArtist[rec.title to rec.artist] ?: continue
                // M649: 同フォルダ .lrc → ID名キャッシュ → 旧キー名キャッシュ の順で探す
                val candidates = listOfNotNull(
                    if (rec.filePath.isNotEmpty() && !rec.filePath.startsWith("content://"))
                        File(rec.filePath.substringBeforeLast('.') + ".lrc") else null,
                    File(dir, "${rec.id}.lrc"),
                    legacyFile(rec.title, rec.artist, rec.album),
                    legacyFile(rec.title, rec.artist, "")
                )
                val file = candidates.firstOrNull { it.exists() } ?: continue
                val text = try { file.readText() } catch (e: Exception) { continue }
                readSongs++
                val words = mutableSetOf<String>()
                for (rawLine in text.lineSequence()) {
                    // M649: [mm:ss] と単語タイミング <mm:ss> の両方を外す
                    val line = rawLine.replace(Regex("\\[[^\\]]*]"), "").replace(Regex("<[^>]*>"), "").trim()
                    if (line.isEmpty() || line == "[untimed]") continue
                    val segs = YomiEstimator.bunsetsuSegments(line) ?: continue
                    for (seg in segs) {
                        var w = seg.trim().trim('、', '。', '！', '？', '!', '?', '「', '」', '(', ')', '（', '）')
                        // M649: 文節末尾の助詞を落として「世界は/世界が」を同じ言葉に寄せる
                        while (w.length >= 3 && w.last() in "はがをにへとものでや") w = w.dropLast(1)
                        if (w.length < 2) continue
                        if (YomiEstimator.chunkStrength(w) != 2) continue
                        words.add(w)
                    }
                }
                for (w in words) map.getOrPut(w) { mutableListOf() }.add(app)
            }
            val filtered = map.filterValues { it.size >= 2 }
                .entries.sortedByDescending { it.value.size }
                .take(60)
                .associate { it.key to it.value }
            filtered to readSongs
        }
        wordSongs = result
        readCount = read
        loading = false
    }

    val palette = listOf(
        Color(0xFFFF8FA3), Color(0xFF8FB8FF), Color(0xFF6FD3E7), Color(0xFFFFD166),
        Color(0xFF8FE3B0), Color(0xFFFFB27A), Color(0xFFB8A7FF), Color(0xFF7AE0D3)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        when {
            loading -> Text("歌詞を読み込み中…", color = Color.White, fontSize = 14.sp)
            wordSongs.isEmpty() -> Text("まだ歌詞が集まっていないよ（読めた歌詞 ${readCount}曲）", color = Color.White, fontSize = 14.sp)
            selectedWord != null -> {
                val songs = wordSongs[selectedWord] ?: emptyList()
                Column(
                    modifier = Modifier.fillMaxWidth().height(520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "「$selectedWord」が出る曲（${songs.size}）　← 戻る",
                        color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { selectedWord = null }.padding(vertical = 4.dp)
                    )
                    for (song in songs) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                .clickable { onPlaySong(song.packageName, songs) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column {
                                Text(song.label, color = Color.White, fontSize = 15.sp)
                                Text(song.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            else -> {
                val maxCount = wordSongs.values.maxOfOrNull { it.size } ?: 1
                FlowRow(
                    modifier = Modifier.fillMaxWidth().height(520.dp).verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    wordSongs.entries.forEachIndexed { i, (word, songs) ->
                        val frac = songs.size.toFloat() / maxCount
                        val color = palette[i % palette.size]
                        val shape = RoundedCornerShape(999.dp)
                        Box(
                            modifier = Modifier
                                .background(color.copy(alpha = 0.18f), shape)
                                .border(1.dp, color.copy(alpha = 0.85f), shape)
                                .clickable { selectedWord = word }
                                .padding(horizontal = (10 + frac * 8).dp, vertical = (5 + frac * 5).dp)
                        ) {
                            Text(
                                text = "$word ${songs.size}",
                                color = Color.White,
                                fontSize = (12 + frac * 9).sp,
                                fontWeight = if (frac > 0.5f) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}
