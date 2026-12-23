package com.example.nissingeppomusic.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.example.nissingeppomusic.ui.LyricEffectsData
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/** 歌詞の1行（同期歌詞用にタイムスタンプ付き） */
data class LyricLine(val timeMs: Long, val text: String, val words: List<LyricWord> = emptyList(), val chorus: Boolean = false)

/** 文字同期の1セグメント（Kugou の KRC 由来。通常は1文字。開始・終了は曲頭からの絶対時刻ms） */
data class LyricWord(val text: String, val startMs: Long, val endMs: Long)

/**
 * 同期歌詞の取得まわり。
 * 優先順位: 音源と同じ場所の .lrc ファイル → 端末内キャッシュ → LRCLIB（lrclib.net、無料・キー不要）
 * 取得できた同期歌詞は端末内にキャッシュして、次回からは通信しない。
 */
object LyricsManager {

    private val timestampRegex = Regex("""\[(\d+):(\d+)(?:\.(\d{1,3}))?\]""")
    // 拡張LRCの単語タグ <mm:ss.xx>
    private val wordTagRegex = Regex("""<(\d+):(\d+)(?:\.(\d{1,3}))?>""")

    private fun fracToMs(fracRaw: String): Long = when (fracRaw.length) {
        0 -> 0L
        1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
        2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
        else -> fracRaw.toLongOrNull() ?: 0L
    }

    /** LRC時刻表記 [mm:ss.xx]（センチ秒へ四捨五入） */
    fun formatLrcTime(ms: Long): String {
        val totalCs = (ms.coerceAtLeast(0L) + 5L) / 10L
        return "%02d:%02d.%02d".format(totalCs / 6000L, (totalCs / 100L) % 60L, totalCs % 100L)
    }

    /** 行同期だけのLRC文字列を作る（LRCLIB投稿など、通常形式が必要な場面用） */
    fun buildLineLrc(lines: List<LyricLine>): String =
        lines.joinToString("\n") { "[${formatLrcTime(it.timeMs)}]${it.text}" }

    /**
     * 単語タグ付きの拡張LRC文字列を作る（アプリ内・ローカル保存用）。
     * M664: 単語の終了が次の単語（無ければ次の行）の開始より前で切れている場合
     * （歌い切り）は、空の終了タグ <終了時刻> を単語の直後に書く。
     * 読み戻し時はこの空タグを直前の単語の終了として解釈する。
     */
    fun buildEnhancedLrc(lines: List<LyricLine>): String =
        lines.mapIndexed { li, line ->
            // M669: バックコーラス行は <chorus> マーカー付き。単語の終了補完は同トラック
            // （メイン／コーラス）の次の行までとし、重なっている相手トラックで切らない
            val mark = if (line.chorus) CHORUS_MARKER else ""
            if (line.words.isEmpty()) "[${formatLrcTime(line.timeMs)}]$mark${line.text}"
            else "[${formatLrcTime(line.timeMs)}]$mark" + line.words.mapIndexed { wi, w ->
                val nextStart = line.words.getOrNull(wi + 1)?.startMs
                    ?: lines.drop(li + 1).firstOrNull { it.chorus == line.chorus }?.timeMs
                // 最終行（同トラックの次が無い）も終了を残す。無いと読み戻しで+3秒に化ける
                val endTag = if (w.endMs > w.startMs && (nextStart == null || w.endMs < nextStart))
                    "<${formatLrcTime(w.endMs)}>" else ""
                "<${formatLrcTime(w.startMs)}>${w.text}$endTag"
            }.joinToString("")
        }.joinToString("\n")

    /**
     * M669: バックコーラス分離の保存形式。
     * 本家ファイルにはコーラス行を「[時刻]<chorus>本文」として置く（タイミングは持たない
     * 無視タグ扱い。時刻は行開始の目安で、サブファイルが無ければそのまま行同期として出る）。
     * コーラス行の単語タイミングはサブファイル（.chorus）に拡張LRCで保存し、
     * 読み込み時にマーカーを見たらサブ側の時刻・単語を参照する。
     */
    const val CHORUS_MARKER = "<chorus>"

    /** 本家ファイル用: コーラス行はマーカーのみ（単語タグなし）、メイン行は拡張LRCのまま */
    fun buildMainLrc(lines: List<LyricLine>): String {
        // メイン行はメインだけの並びで拡張LRC化する（単語の終了タグ判定を
        // 重なっているコーラス行の開始で切らないため）
        val mainEnhanced = buildEnhancedLrc(lines.filter { !it.chorus }).lines()
        var mi = 0
        return lines.map { line ->
            if (line.chorus) "[${formatLrcTime(line.timeMs)}]$CHORUS_MARKER${line.text}"
            else mainEnhanced.getOrElse(mi++) { "[${formatLrcTime(line.timeMs)}]${line.text}" }
        }.joinToString("\n")
    }

    /** サブファイル用: コーラス行だけの拡張LRC。コーラスが無ければ null（サブファイルは消す） */
    fun buildChorusSubLrc(lines: List<LyricLine>): String? {
        val chorusLines = lines.filter { it.chorus }
        if (chorusLines.isEmpty()) return null
        return buildEnhancedLrc(chorusLines.map { it.copy(chorus = false) })
    }

    /**
     * 本家（マーカー付き）とサブ（コーラス行のタイミング）を合流させる。
     * 本家の n 番目のコーラス行へ、サブの n 番目の行の時刻・単語を当てる。
     * サブが無い／足りない行は本家の時刻のまま（行同期として表示される）。
     */
    fun mergeChorusSub(main: List<LyricLine>, sub: List<LyricLine>): List<LyricLine> {
        if (sub.isEmpty() || main.none { it.chorus }) return main
        var ci = 0
        val merged = main.map { line ->
            if (!line.chorus) line
            else {
                val s = sub.getOrNull(ci++)
                if (s == null) line else line.copy(timeMs = s.timeMs, words = s.words)
            }
        }
        return merged.sortedBy { it.timeMs }
    }

    /** 音源ファイルに対応する同名 .lrc ファイル（存在すれば）。無ければ null */
    fun localLrcFile(filePath: String?): File? {
        if (filePath.isNullOrBlank() || !filePath.startsWith("/")) return null
        val f = File(filePath.substringBeforeLast('.') + ".lrc")
        return if (f.exists()) f else null
    }

    /** 音源ファイルと同じ場所へ .lrc として保存する。成否を返す */
    fun saveLocalLrcFile(audioFilePath: String, lrcText: String, chorusSubText: String? = null): Boolean {
        if (audioFilePath.isBlank() || !audioFilePath.startsWith("/")) return false
        return try {
            val lrcFile = File(audioFilePath.substringBeforeLast('.') + ".lrc")
            lrcFile.writeText(lrcText, Charsets.UTF_8)
            // M669: コーラスのタイミングは同名 .lrc.chorus のサブファイルへ。無ければ古いサブを消す
            val subFile = File(lrcFile.absolutePath + ".chorus")
            if (chorusSubText.isNullOrBlank()) subFile.delete() else subFile.writeText(chorusSubText, Charsets.UTF_8)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 簡体字・繁体字を日本の漢字（新字体）に寄せる変換表。正本は配信データ（LyricEffectsData）で、未取得時は内蔵デフォルトを使う */
    private val kanjiConvertMap: Map<Char, Char> get() = LyricEffectsData.kanjiMap

    /** 簡体字・繁体字を日本の漢字に変換する */
    /**
     * 歌詞本文（クレジット行を除く）に簡体字・繁体字（日本の漢字への変換対象）が含まれているか。
     * Kugou の歌詞は中国語版や簡体字混じりのことがあるため、優先判定に使う
     */
    private fun bodyHasSimplified(text: String): Boolean {
        return text.lines().any { line ->
            !isCreditLine(line) && line.any { ch -> kanjiConvertMap.containsKey(ch) }
        }
    }

    private fun toJapaneseKanji(text: String): String {
        if (text.none { kanjiConvertMap.containsKey(it) }) return text
        val sb = StringBuilder(text.length)
        for (ch in text) sb.append(kanjiConvertMap[ch] ?: ch)
        return sb.toString()
    }


    /** LRC形式テキストをパースする。タイムスタンプのない行は無視する */
    // インスト曲のダミー歌詞や「歌詞なし」通知の断片（簡体字・繁体字・日本語表記のゆれをまとめて拾う）
    private val PLACEHOLDER_LYRIC_MARKERS: List<String> get() = LyricEffectsData.placeholderMarkers

    fun parseLrc(lrcText: String): List<LyricLine> {
        val raw = mutableListOf<LyricLine>()
        for (rawLine in lrcText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val matches = timestampRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val strippedRaw = line.replace(timestampRegex, "")
            // M669: <chorus> マーカーはバックコーラス行（タイミングはサブファイル参照）
            val isChorusLine = strippedRaw.trimStart().startsWith(CHORUS_MARKER)
            val stripped = if (isChorusLine) strippedRaw.trimStart().removePrefix(CHORUS_MARKER) else strippedRaw
            // 単語タグ <mm:ss.xx> があれば単語同期として読む
            val wMatches = wordTagRegex.findAll(stripped).toList()
            val lineWords = mutableListOf<LyricWord>()
            val rawText: String
            if (wMatches.isEmpty()) {
                rawText = stripped.trim()
            } else {
                val sb = StringBuilder()
                for (wi in wMatches.indices) {
                    val wm = wMatches[wi]
                    val segStart = wm.range.last + 1
                    val segEnd = if (wi + 1 < wMatches.size) wMatches[wi + 1].range.first else stripped.length
                    if (segStart > segEnd) continue
                    val segText = stripped.substring(segStart, segEnd)
                    val wMin = wm.groupValues[1].toLongOrNull() ?: continue
                    val wSec = wm.groupValues[2].toLongOrNull() ?: continue
                    val wStart = wMin * 60_000L + wSec * 1_000L + fracToMs(wm.groupValues[3])
                    if (segText.isEmpty()) {
                        // M664: 空タグは直前の単語の終了（歌い切り）。次まで補完で伸ばさない
                        val lastIdx = lineWords.lastIndex
                        if (lastIdx >= 0 && wStart > lineWords[lastIdx].startMs) {
                            lineWords[lastIdx] = lineWords[lastIdx].copy(endMs = wStart)
                        }
                        continue
                    }
                    lineWords.add(LyricWord(segText, wStart, wStart))
                    sb.append(segText)
                }
                rawText = sb.toString().trim()
                if (lineWords.isEmpty()) continue
            }
            if (rawText.isEmpty()) continue
            // 中国ソースがインスト曲に付けるダミー行（「纯音乐，请欣赏」＝純音楽、ご鑑賞ください）は歌詞ではないので除外する
            if (PLACEHOLDER_LYRIC_MARKERS.any { rawText.contains(it) }) continue
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: continue
                val sec = m.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = m.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> (fracRaw.toLongOrNull() ?: 0L)
                }
                raw.add(LyricLine(min * 60_000L + sec * 1_000L + fracMs, rawText, lineWords, isChorusLine))
            }
        }
        // 簡体字・繁体字の手直しは「日本語の歌詞」のときだけ行う（かなを含む行があるかで判定する。中国語の歌詞は原文のまま使う）。
        // クレジット行（作词：〜等）も、ラベル部分が簡体字のまま残らないよう一緒に変換する
        val hasKana = raw.any { line -> line.text.any { it in '\u3040'..'\u30FF' } }
        val result = if (hasKana) {
            raw.map { line -> LyricLine(line.timeMs, toJapaneseKanji(line.text), line.words.map { it.copy(text = toJapaneseKanji(it.text)) }, line.chorus) }
        } else raw
        val sorted = result.sortedBy { it.timeMs }
        // 単語の終了時刻を、次の単語（無ければ次の行）の開始で埋める
        val withEnds = sorted.mapIndexed { li, line ->
            if (line.words.isEmpty()) line
            else {
                // M669: 終了補完は同トラックの次の行まで（重なるコーラス／メインで切らない）
                val nextLineStart = sorted.drop(li + 1).firstOrNull { it.chorus == line.chorus }?.timeMs
                val ws = line.words.mapIndexed { wi, w ->
                    // M664: 空の終了タグで明示された終了（endMs > startMs）は補完で上書きしない
                    if (w.endMs > w.startMs) w
                    else {
                        val e = line.words.getOrNull(wi + 1)?.startMs ?: nextLineStart ?: (w.startMs + 3000L)
                        w.copy(endMs = if (e > w.startMs) e else w.startMs + 1L)
                    }
                }
                LyricLine(line.timeMs, line.text, ws, line.chorus)
            }
        }
        // クレジット行（作詞・作曲・制作人など）は歌詞ではないので、パース時点で取り除く（M438。
        // 表示側の冒頭スキップだけでは、途中・最後尾のクレジットや判定をすり抜けた表記が歌詞として出てしまうため）
        return splitLongLines(stripCreditLines(withEnds))
    }

    /** 冒頭のクレジットブロックを取り除く（M438）
     *  曲名行・歌手名行はキーワードに当たらないので、最初のクレジット行より前は丸ごと落とす。
     *  クレジットに挟まれた短い行（歌手名行など）と、「作詞：」のように値が空の行に続く
     *  名前だけの行（2行に分かれたクレジット）も一緒に落とす。
     *  対象は冒頭だけ: 最初のクレジットが30秒より後にある曲は、途中・最後尾のクレジットとして残す */
    private val creditLabelOnlyRegex = Regex("""^(作詞|作曲|編曲|作词|编曲|詞|曲|作詞・作曲|作詞作曲|词|Lyrics|Composer|Arranger|Music)[：:・/／、\s]*$""")

    // 直近のパースで取り除いた冒頭クレジットから読み取った関係者（M489）
    @Volatile
    private var lastStrippedCredits: List<TrackCredit> = emptyList()

    /** クレジット行から（役割リスト, 名前リスト）を読み取る（M489）。読み取れなければ空 */
    private fun parseCreditLine(t: String): Pair<List<String>, List<String>> {
        val en = Regex(
            """^(compos(?:ed|er)|arrang(?:ed|er)|produc(?:ed|er)|written|lyrics?|music|vocals?|mastering)\s*(?:by)?\s*[:：]?\s*(.*)$""",
            RegexOption.IGNORE_CASE
        ).find(t)
        if (en != null) {
            val label = en.groupValues[1].lowercase()
            val roles = when {
                label.startsWith("compos") || label == "music" -> listOf(TrackCreditRoles.COMPOSE)
                label.startsWith("lyric") -> listOf(TrackCreditRoles.LYRICS)
                label.startsWith("vocal") -> listOf(TrackCreditRoles.VOCAL)
                label.startsWith("mastering") -> listOf(TrackCreditRoles.MASTERING)
                // Written by は作詞作曲の両方として扱う
                label == "written" -> listOf(TrackCreditRoles.LYRICS, TrackCreditRoles.COMPOSE)
                else -> listOf(TrackCreditRoles.OTHER)
            }
            val rest = en.groupValues[2].trim()
            return roles to if (rest.isBlank()) emptyList() else splitCreditNames(rest)
        }
        val jp = Regex(
            """^(作詞|作曲|編曲|歌唱|唄|歌|マスタリング|制作|プロデュース|作词|编曲|演唱|詞|曲)(?:・(作詞|作曲|編曲|歌唱|唄|歌|マスタリング|制作|プロデュース|作词|编曲|演唱|詞|曲))?\s*[:：]\s*(.*)$"""
        ).find(t)
        if (jp != null) {
            fun roleOf(label: String): String = when (label) {
                "作詞", "作词", "詞" -> TrackCreditRoles.LYRICS
                "作曲", "曲" -> TrackCreditRoles.COMPOSE
                "歌唱", "唄", "歌", "演唱" -> TrackCreditRoles.VOCAL
                "マスタリング" -> TrackCreditRoles.MASTERING
                else -> TrackCreditRoles.OTHER
            }
            val roles = listOfNotNull(
                roleOf(jp.groupValues[1]),
                jp.groupValues[2].takeIf { it.isNotBlank() }?.let { roleOf(it) }
            ).distinct()
            val rest = jp.groupValues[3].trim()
            return roles to if (rest.isBlank()) emptyList() else splitCreditNames(rest)
        }
        return emptyList<String>() to emptyList()
    }

    /** クレジットの名前並びを個々の名前に割る（M489） */
    private fun splitCreditNames(text: String): List<String> =
        text.split('/', '／', ',', '、')
            .map { it.trim().trim(':', '：', ' ', '　') }
            .filter { it.isNotBlank() && it.length <= 40 && !it.contains('。') }

    private fun stripCreditLines(lines: List<LyricLine>): List<LyricLine> {
        lastStrippedCredits = emptyList()
        val first = lines.take(7).indexOfFirst { isCreditLine(it.text) }
        if (first < 0 || lines[first].timeMs > 30000L) return lines
        var i = first
        var expectNameLine = false
        // 関係者の抽出（M489）: ラベルだけの行は役割を控えておき、続く名前行に付ける
        var pendingRoles: List<String> = emptyList()
        var pendingNames = mutableListOf<String>()
        var lastWasLoneName = false
        val extracted = mutableListOf<TrackCredit>()
        fun flushPending() {
            for (role in pendingRoles) for (n in pendingNames) extracted += TrackCredit(role, n)
            pendingRoles = emptyList()
            pendingNames = mutableListOf()
            lastWasLoneName = false
        }
        fun addNames(roles: List<String>, names: List<String>, loneLine: Boolean) {
            if (roles.isEmpty() || names.isEmpty()) return
            if (pendingRoles.isNotEmpty() && pendingRoles != roles) flushPending()
            if (pendingRoles.isEmpty()) pendingRoles = roles
            if (loneLine && names.size == 1 && pendingNames.isEmpty()) {
                pendingNames += names[0]
                lastWasLoneName = true
            } else if (lastWasLoneName && pendingNames.size == 1) {
                // 「Pharrell」＋「Williams/Nile Rodgers/…」のように名前が2行に割れた場合はつなぐ
                pendingNames[0] = pendingNames[0] + " " + names[0]
                pendingNames += names.drop(1)
                lastWasLoneName = false
            } else {
                pendingNames += names
                lastWasLoneName = false
            }
        }
        while (i < lines.size) {
            val t = lines[i].text.trim()
            if (isCreditLine(t)) {
                val (roles, names) = parseCreditLine(t)
                if (names.isNotEmpty()) {
                    addNames(roles, names, loneLine = false)
                } else if (roles.isNotEmpty()) {
                    flushPending()
                    pendingRoles = roles
                }
                expectNameLine = t.endsWith("：") || t.endsWith(":") || creditLabelOnlyRegex.matches(t) ||
                    (roles.isNotEmpty() && names.isEmpty())
                i++
                continue
            }
            if (expectNameLine && t.length <= 24 && !t.contains('。') && !t.contains('、')) {
                addNames(pendingRoles, splitCreditNames(t), loneLine = true)
                expectNameLine = false
                i++
                continue
            }
            // 名前リストの続き（M489）: スラッシュ区切りの名前並びはブロック内なら名前の続きとして落とす
            if (pendingRoles.isNotEmpty() && t.contains('/') && t.length <= 64 && !t.contains('。')) {
                addNames(pendingRoles, splitCreditNames(t), loneLine = false)
                i++
                continue
            }
            // ラベルだけの行（M489）: 「Pharrell :」のような名前＋コロンの行もブロック内なら落とす
            if (pendingRoles.isNotEmpty() && t.length <= 24 && (t.endsWith(":") || t.endsWith("："))) {
                i++
                continue
            }
            // クレジットに挟まれた短い行（歌手名行など）: 次の行がクレジットなら一緒に落とす
            if (t.length <= 24 && !t.contains('。') && !t.contains('、') &&
                i + 1 < lines.size && isCreditLine(lines[i + 1].text)
            ) {
                i++
                continue
            }
            break
        }
        flushPending()
        lastStrippedCredits = extracted.distinct()
        return lines.drop(i)
    }

    /** KRC形式（文字単位の同期情報つき）をパースする。1行 = [開始ms,長さms]<オフセット,長さ,0>文字… の形式 */
    private val krcLineRegex = Regex("""^\[(\d+),(\d+)\](.*)$""")
    private val krcWordRegex = Regex("""<(\d+),(\d+),\d+>([^<]*)""")

    fun parseKrc(krcText: String): List<LyricLine> {
        val raw = mutableListOf<LyricLine>()
        for (rawLine in krcText.lineSequence()) {
            val line = rawLine.trim()
            val m = krcLineRegex.find(line) ?: continue
            val lineStart = m.groupValues[1].toLongOrNull() ?: continue
            val body = m.groupValues[3]
            val words = mutableListOf<LyricWord>()
            val sb = StringBuilder()
            for (wm in krcWordRegex.findAll(body)) {
                val off = wm.groupValues[1].toLongOrNull() ?: continue
                val dur = wm.groupValues[2].toLongOrNull() ?: continue
                val ch = wm.groupValues[3]
                if (ch.isEmpty()) continue
                words.add(LyricWord(ch, lineStart + off, lineStart + off + dur))
                sb.append(ch)
            }
            // 文字位置と words をずらさないため、行テキストは trim しない（空白もセグメントとして数える）
            val text = sb.toString()
            if (words.isEmpty() || text.isBlank()) continue
            if (PLACEHOLDER_LYRIC_MARKERS.any { text.contains(it) }) continue
            raw.add(LyricLine(lineStart, text, words))
        }
        // 日本語の歌詞のときだけ簡体字・繁体字を日本の漢字にそろえる（クレジット行も含む。中国語の歌詞は原文のまま使う）
        val hasKana = raw.any { line -> line.text.any { it in '\u3040'..'\u30FF' } }
        val result = if (hasKana) {
            raw.map { line ->
                LyricLine(
                    line.timeMs,
                    toJapaneseKanji(line.text),
                    line.words.map { w -> LyricWord(toJapaneseKanji(w.text), w.startMs, w.endMs) }
                )
            }
        } else raw
        // クレジット行はパース時点で取り除く（M438。parseLrc と同じ）
        return splitLongLines(stripCreditLines(result.sortedBy { it.timeMs }))
    }

    /** KRC の暗号化（先頭4バイト "krc1" ＋ 16バイト周期XOR ＋ zlib）を復号してテキストに戻す。失敗したら null */
    private fun decodeKrc(contentB64: String): String? {
        val raw = try {
            android.util.Base64.decode(contentB64, android.util.Base64.DEFAULT)
        } catch (e: Exception) {
            return null
        }
        if (raw.size < 5 || String(raw, 0, 4, Charsets.US_ASCII) != "krc1") return null
        val key = intArrayOf(0x40, 0x47, 0x61, 0x77, 0x5e, 0x32, 0x74, 0x47, 0x51, 0x36, 0x31, 0x2d, 0xce, 0xd2, 0x6e, 0x69)
        val xored = ByteArray(raw.size - 4) { i -> (raw[i + 4].toInt() xor key[i % 16]).toByte() }
        return try {
            java.util.zip.InflaterInputStream(java.io.ByteArrayInputStream(xored)).use { it.readBytes() }
                .toString(Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    /** 行の幅見積もり（半角は 0.55、全角は 1.0 として数える） */
    private fun lyricEmWidth(s: String): Float =
        s.fold(0f) { acc, ch -> acc + if (ch.code < 0x300) 0.55f else 1.0f }

    /**
     * 長すぎる行を、意味の切れ目で複数行に分割する（幅24を超える行が対象。再帰的に処理）。
     * 分割点は「スペース ＞ 句読点の直後 ＞ 助詞の直後 ＞ 中央」の優先順で、中央付近から選ぶ。
     * 文字同期がある行は単語境界で割り、後半の開始時刻は実時刻を使う
     */
    private fun splitLongLines(lines: List<LyricLine>): List<LyricLine> {
        if (lines.isEmpty()) return lines
        val out = mutableListOf<LyricLine>()
        for (i in lines.indices) {
            out.addAll(splitOneLine(lines[i], lines.getOrNull(i + 1)?.timeMs))
        }
        return out
    }

    private fun splitOneLine(line: LyricLine, nextStartMs: Long?): List<LyricLine> {
        val text = line.text
        if (text.length < 10 || lyricEmWidth(text) <= 24f) return listOf(line)
        val mid = text.length / 2
        val rangeStart = (text.length * 0.3f).toInt()
        val rangeEnd = (text.length * 0.7f).toInt()
        var best = -1
        var bestScore = Int.MAX_VALUE
        for (i in rangeStart..rangeEnd) {
            if (i <= 0 || i >= text.length) continue
            val prev = text[i - 1]
            val priority = when {
                prev == ' ' || prev == '　' -> 0
                prev in "、。，．・：:；;！!？?）)】」』" -> 1
                prev in "はがをにへとやのもで" -> 2
                else -> continue
            }
            val score = priority * 1000 + kotlin.math.abs(i - mid)
            if (score < bestScore) {
                bestScore = score
                best = i
            }
        }
        var splitIdx = if (best >= 0) best else mid
        // 英単語の途中では割らない（手前のスペースまで戻す）
        if (splitIdx in 1 until text.length &&
            text[splitIdx - 1] != ' ' && text[splitIdx] != ' ' &&
            text[splitIdx - 1].code < 0x300 && text[splitIdx].code < 0x300
        ) {
            val back = text.lastIndexOf(' ', splitIdx - 1)
            if (back >= rangeStart) splitIdx = back + 1
        }
        if (splitIdx <= 0 || splitIdx >= text.length) return listOf(line)
        if (line.words.isNotEmpty()) {
            var acc = 0
            var wi = 0
            while (wi < line.words.size && acc + line.words[wi].text.length <= splitIdx) {
                acc += line.words[wi].text.length
                wi++
            }
            if (wi <= 0 || wi >= line.words.size) return listOf(line)
            val g1 = line.words.subList(0, wi).dropLastWhile { it.text.isBlank() }
            val g2 = line.words.subList(wi, line.words.size).dropWhile { it.text.isBlank() }
            if (g1.isEmpty() || g2.isEmpty()) return listOf(line)
            val l1 = LyricLine(line.timeMs, g1.joinToString("") { it.text }, g1, line.chorus)
            val l2 = LyricLine(g2.first().startMs, g2.joinToString("") { it.text }, g2, line.chorus)
            return splitOneLine(l1, l2.timeMs) + splitOneLine(l2, nextStartMs)
        }
        val t1 = text.substring(0, splitIdx).trimEnd()
        val t2 = text.substring(splitIdx).trimStart()
        if (t1.isEmpty() || t2.isEmpty()) return listOf(line)
        val endMs = nextStartMs ?: (line.timeMs + 4000L)
        val span = (endMs - line.timeMs).coerceAtLeast(0L)
        val t2Start = line.timeMs + (span * splitIdx / text.length).coerceIn(0L, span)
        val l1 = LyricLine(line.timeMs, t1, chorus = line.chorus)
        val l2 = LyricLine(t2Start, t2, chorus = line.chorus)
        return splitOneLine(l1, t2Start) + splitOneLine(l2, nextStartMs)
    }

    /** 行リストを行単位の LRC テキストに変換する（通常キャッシュ保存用。文字タイミングは .krc 側に残す） */
    private fun linesToLrc(lines: List<LyricLine>): String {
        val sb = StringBuilder()
        for (line in lines) {
            val totalSec = line.timeMs / 1000
            val mm = (totalSec / 60).toString().padStart(2, '0')
            val ss = (totalSec % 60).toString().padStart(2, '0')
            val cs = ((line.timeMs % 1000) / 10).toString().padStart(2, '0')
            sb.append("[$mm:$ss.$cs]").append(line.text).append("\n")
        }
        return sb.toString()
    }

    /** 文字同期（KRC）のキャッシュを、通常キャッシュと並べて保存する */
    fun saveKrcCache(context: Context, title: String, artist: String, album: String, krcText: String) {
        try {
            File(cacheFile(context, title, artist, album).absolutePath + ".krc").writeText(krcText, Charsets.UTF_8)
        } catch (e: Exception) {
            // 保存失敗は無視する
        }
    }

    private fun cacheKey(title: String, artist: String, album: String): String {
        // v5: 照合ロジックを厳しくしたため、旧ロジックで保存された誤った歌詞キャッシュを使わない
        val raw = "v5|$title|$artist|$album"
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** テキストに日本語（ひらがな・カタカナ・漢字）が含まれるか */
    private fun containsJapanese(text: String): Boolean =
        text.any { it in '\u3040'..'\u30FF' || it in '\u4E00'..'\u9FFF' }

    /** 曲名照合用の正規化: 括弧内（ver.表記や feat. 等）を落とし、空白と中点を除いて小文字化する */
    private fun normalizeTitleForMatch(raw: String): String =
        raw.lowercase()
            .replace(Regex("""\(.*?\)|（.*?）|\[.*?\]|【.*?】"""), "")
            .replace(Regex("""\s+"""), "")
            .replace("・", "")
            .trim()

    /** 候補の曲名が目的の曲名と一致するか（正規化後に完全一致のみ。包含は誤判定が多いため使わない） */
    private fun titleMatches(candidate: String, target: String): Boolean {
        val a = normalizeTitleForMatch(candidate)
        val b = normalizeTitleForMatch(target)
        if (a.isBlank() || b.isBlank()) return false
        return a == b
    }

    /** 候補のアーティスト名が目的のアーティストと一致するか（正規化したうえで前方一致のみ） */
    private fun artistNameMatches(candidateArtist: String, artist: String): Boolean {
        if (candidateArtist.isBlank() || artist.isBlank()) return false
        fun norm(v: String) = v.lowercase().replace(Regex("""[\s・、,，/]"""), "")
        val c = norm(candidateArtist)
        val a = norm(artist)
        if (c.isBlank() || a.isBlank()) return false
        // "A feat. B" のような後付け表記は前方一致で吸収する（どちらかが前方一致すれば一致とみなす）
        return c.startsWith(a) || a.startsWith(c)
    }

    /** 検索用に feat. 表記を落とす（M481）: 括弧内の feat. は括弧ごと、
     *  括弧の外の feat. は以降を落とす。タイトルとアーティスト名の両方に使う。
     *  照合側は従来どおり前方一致などで吸収するので、落とすのは検索クエリだけ */
    private fun stripFeatForSearch(text: String): String {
        var t = text
        t = t.replace(Regex("""(?i)[（(][^）)]*feat[^）)]*[）)]"""), " ")
        t = t.replace(Regex("""(?i)\s+(feat\.?|ft\.|featuring)\s+.*$"""), "")
        return t.replace(Regex("""\s+"""), " ").trim()
    }

    fun lyricsCacheSizeBytes(context: Context): Long {
        val dir = File(context.filesDir, "lyrics")
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearLyricsCache(context: Context) {
        val dir = File(context.filesDir, "lyrics")
        if (dir.exists()) dir.deleteRecursively()
    }

    /** 上限（MB、0=無制限）を超えていたら古い順に歌詞キャッシュを消す */
    fun enforceLyricsCacheLimit(context: Context) {
        val limitMb = AppPreferenceManager(context).getLyricsCacheLimitMb()
        if (limitMb <= 0f) return
        val dir = File(context.filesDir, "lyrics")
        if (!dir.exists()) return
        val limitBytes = (limitMb * 1024 * 1024).toLong()
        val files = dir.walkTopDown().filter { it.isFile }.toList()
        var total = files.sumOf { it.length() }
        if (total <= limitBytes) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= limitBytes) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    // (曲名, アーティスト名, アルバム名) → 楽曲ID の解決メモ（M400。DB引きは1回だけにする）
    private val trackIdCache = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** 楽曲IDを引く（歌詞キャッシュのファイル名のID化用）。引けない曲は null */
    internal fun resolveTrackId(context: Context, title: String, artist: String, album: String): Long? {
        val key = cacheKey(title, artist, album)
        trackIdCache[key]?.let { return it }
        val id = try {
            LibraryDatabase(context).findTrackId(title, artist, album)
        } catch (e: Exception) {
            null
        }
        if (id != null) {
            if (trackIdCache.size > 4096) trackIdCache.clear()
            trackIdCache[key] = id
        }
        return id
    }

    private fun cacheFile(context: Context, title: String, artist: String, album: String): File {
        val dir = File(context.filesDir, "lyrics")
        if (!dir.exists()) dir.mkdirs()
        // M400: 楽曲IDが引ける曲はIDのファイル名にする。旧キーのファイルが残っていれば
        // サイドカー（.krc／.nokrc／.miss）ごと付け替える（移行）
        val id = resolveTrackId(context, title, artist, album)
        if (id != null) {
            val idFile = File(dir, "$id.lrc")
            if (!idFile.exists()) {
                val legacy = File(dir, cacheKey(title, artist, album) + ".lrc")
                if (legacy.exists()) {
                    try {
                        if (legacy.renameTo(idFile)) {
                            for (ext in listOf(".krc", ".nokrc", ".miss", ".chorus")) {
                                val side = File(legacy.absolutePath + ext)
                                if (side.exists()) {
                                    try {
                                        side.renameTo(File(idFile.absolutePath + ext))
                                    } catch (e: Exception) {
                                        // サイドカーの付け替え失敗は無視する
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        // 付け替え失敗時は旧ファイルのまま使う
                        return legacy
                    }
                }
            }
            return idFile
        }
        return File(dir, cacheKey(title, artist, album) + ".lrc")
    }

    /** 指定した曲の歌詞キャッシュを削除する（誤った歌詞を掴んだときの再取得用） */
    fun invalidateCache(context: Context, title: String, artist: String, album: String) {
        try {
            cacheFile(context, title, artist, album).delete()
        } catch (e: Exception) {
            // 削除失敗は無視する
        }
        try {
            File(cacheFile(context, title, artist, album).absolutePath + ".krc").delete()
        } catch (e: Exception) {
            // 削除失敗は無視する
        }
        try {
            File(cacheFile(context, title, artist, album).absolutePath + ".nokrc").delete()
        } catch (e: Exception) {
            // 削除失敗は無視する
        }
        try {
            File(cacheFile(context, title, artist, album).absolutePath + ".chorus").delete()
        } catch (e: Exception) {
            // 削除失敗は無視する
        }
    }

    /**
     * JSONの文字列フィールドを安全に取り出す。
     * Androidの optString は、値が JSON null のときに文字列 "null" を返してしまうことがある。
     * そのためインスト曲（syncedLyrics が null）でも歌詞があるように見えてしまい、
     * タグ検索で実在しない候補が並んでいた。opt() で実物の型を見て、文字列のときだけ返す。
     */
    private fun JSONObject.optLyricsString(name: String): String? =
        (opt(name) as? String)?.takeIf { it.isNotBlank() }

    private fun httpGetJson(urlString: String): JSONObject? {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", "NissinGeppoMusic (personal launcher)")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                JSONObject(body)
            }
        } catch (e: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun httpGetJsonArray(urlString: String): org.json.JSONArray? {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", "NissinGeppoMusic (personal launcher)")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                org.json.JSONArray(body)
            }
        } catch (e: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /** ヘッダー付きでテキストを取得する（NetEase / Kugou 用） */
    private fun httpGetText(urlString: String, userAgent: String, referer: String? = null): String? {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", userAgent)
            if (!referer.isNullOrBlank()) {
                connection.setRequestProperty("Referer", referer)
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } catch (e: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /**
     * 同期歌詞を取得する。見つからなければ null。
     * filePath が実ファイルパスのときは、同フォルダの同名 .lrc も探す。
     */
    /** 直近の getSyncedLyrics がどのソースから歌詞を取ったか */
    @Volatile
    var lastFetchSource: String = ""

    /** 直近の fetchKugouKrc が、アーティスト名の一致する候補から取得したかどうか */
    @Volatile
    var lastKugouKrcArtistMatched: Boolean = false

    /** 歌詞の冒頭クレジットから読み取った関係者をDBへ登録する（M489。手動で消した分を復活させないよう1曲1回だけ） */
    private fun registerLyricCredits(
        context: Context,
        title: String,
        artist: String,
        album: String,
        filePath: String?,
        credits: List<TrackCredit>
    ) {
        try {
            val db = LibraryDatabase(context.applicationContext)
            val trackId = (filePath?.let { db.findTrackIdByPath(it) })
                ?: resolveTrackId(context, title, artist, album) ?: return
            val done = (db.getMetaValue("lyric_credits_done_v1") ?: "")
                .split(',').mapNotNull { it.trim().toLongOrNull() }.toMutableSet()
            if (trackId in done) return
            db.addCreditsIgnore(trackId, credits)
            done.add(trackId)
            db.setMetaValue("lyric_credits_done_v1", done.joinToString(","))
        } catch (e: Exception) {
            // 登録できなくても歌詞表示は続ける
        }
    }

    suspend fun getSyncedLyrics(
        context: Context,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        filePath: String?
    ): List<LyricLine>? {
        val result = getSyncedLyricsInternal(context, title, artist, album, durationMs, filePath)
        // 冒頭クレジットから読み取った関係者を登録する（M489。1曲につき1回だけ）
        val strippedCredits = lastStrippedCredits
        if (result != null && strippedCredits.isNotEmpty()) {
            registerLyricCredits(context, title, artist, album, filePath, strippedCredits)
        }
        // Kugou の歌詞は全体に約0.5秒遅れているので、未調整（オフセット0）の曲は
        // 最初から +0.5秒（歌詞を早める）を既定として保存する（M475）。
        // 手動で調整済みの曲（0以外）は尊重する。先行キャッシュ経由の取得でも
        // 効くよう、再生側ではなく取得側のここに寄せる
        if (result != null && lastFetchSource == "Kugou") {
            try {
                val pm = AppPreferenceManager(context)
                if (pm.getLyricOffsetMs(title, artist) == 0L) pm.setLyricOffsetMs(title, artist, 500L)
            } catch (_: Exception) {}
        }
        return result
    }

    private suspend fun getSyncedLyricsInternal(
        context: Context,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        filePath: String?
    ): List<LyricLine>? = withContext(Dispatchers.IO) {
        lastFetchSource = ""
        // 1) 音源と同じ場所の .lrc ファイル（M327: 無視指定されたファイルは飛ばす）
        val lrcFile = localLrcFile(filePath)
        if (lrcFile != null && !AppPreferenceManager(context).isLocalLrcIgnored(lrcFile.absolutePath)) {
            val parsed = try {
                val main = parseLrc(lrcFile.readText(Charsets.UTF_8))
                // M669: <chorus> マーカーがあればサブファイル（.lrc.chorus）のタイミングを参照する
                val subFile = File(lrcFile.absolutePath + ".chorus")
                if (main.any { it.chorus } && subFile.exists()) {
                    mergeChorusSub(main, parseLrc(subFile.readText(Charsets.UTF_8)))
                } else main
            } catch (e: Exception) {
                emptyList()
            }
            if (parsed.isNotEmpty()) {
                lastFetchSource = "ローカルファイル"
                return@withContext parsed
            }
        }

        // 1.5) 「歌詞なし（インスト）」指定がある曲は、歌詞なしとして即座に返す
        if (isInstrumentalOverride(context, title, artist, album)) {
            lastFetchSource = "インスト（歌詞なし）"
            return@withContext emptyList()
        }

        // モバイルデータ制限（M348）: 制限中はネットワークへ出ず、キャッシュだけで返す
        val netAllowed = NetworkGate.allowAuto(context)

        // 2) 端末内キャッシュ
        val cache = cacheFile(context, title, artist, album)
        if (cache.exists()) {
            val cacheText = try {
                cache.readText(Charsets.UTF_8)
            } catch (e: Exception) {
                ""
            }
            var parsed = try {
                val main = parseLrc(cacheText)
                // M669: <chorus> マーカーがあればサブファイル（キャッシュ+.chorus）を参照する
                val subFile = File(cache.absolutePath + ".chorus")
                if (main.any { it.chorus } && subFile.exists()) {
                    mergeChorusSub(main, parseLrc(subFile.readText(Charsets.UTF_8)))
                } else main
            } catch (e: Exception) {
                emptyList()
            }
            // 同期なし歌詞のキャッシュ（M491）: [untimed] マーカー付きの平文なら時刻なし行として読む
            if (parsed.isEmpty() && cacheText.lineSequence().firstOrNull()?.trim() == "[untimed]") {
                parsed = buildUntimedLines(cacheText)
            }
            if (parsed.isNotEmpty()) {
                lastFetchSource = "キャッシュ"
                // 文字同期（KRC）のキャッシュがあれば、文字タイミング付きの行で返す
                val krcFile = File(cache.absolutePath + ".krc")
                if (krcFile.exists()) {
                    val krcParsed = try {
                        parseKrc(krcFile.readText(Charsets.UTF_8))
                    } catch (e: Exception) {
                        emptyList()
                    }
                    if (krcParsed.isNotEmpty()) return@withContext krcParsed
                }
                // 文字同期なしのキャッシュ（LRCLIB由来など）の場合は、Kugouに文字同期（KRC）が
                // ないか確認し、あればそちらへ差し替える。無いことを確認したら
                // .nokrc マーカーを残すが、印を永久に信じると、確認に失敗した時や
                // 後からKRCが用意された時に一生差し替わらなくなる（M482）。
                // 印が24時間より古ければ確認し直す
                val noKrcFile = File(cache.absolutePath + ".nokrc")
                val noKrcFresh = noKrcFile.exists() &&
                    System.currentTimeMillis() - noKrcFile.lastModified() < 24L * 60 * 60 * 1000
                // 手動で選んだ歌詞（M422の .manual）は自動の文字同期差し替えの対象にしない（M427）。
                // ここで差し替えると、候補から選んだ行同期バージョンが次回読み込みで別バージョンに化ける
                if (netAllowed && !noKrcFresh && title.isNotBlank() && !isManualLyrics(context, title, artist, album)) {
                    val qTitle = title.replace(Regex("""^\\s*\\d{1,3}\\s*[.．、:：_\\-]\\s*"""), "").ifBlank { title }
                    val krcText = try {
                        fetchKugouKrc(stripFeatForSearch(qTitle).ifBlank { qTitle }, stripFeatForSearch(artist).ifBlank { artist }, durationMs)
                    } catch (e: Exception) {
                        null
                    }
                    if (!krcText.isNullOrBlank()) {
                        val krcParsed2 = try {
                            parseKrc(krcText)
                        } catch (e: Exception) {
                            emptyList()
                        }
                        if (krcParsed2.isNotEmpty() && krcParsed2.any { it.words.isNotEmpty() } && lastKugouKrcArtistMatched) {
                            try {
                                cache.writeText(linesToLrc(krcParsed2), Charsets.UTF_8)
                                File(cache.absolutePath + ".krc").writeText(krcText, Charsets.UTF_8)
                                noKrcFile.delete()
                            } catch (e: Exception) {
                                // キャッシュ保存失敗は無視する
                            }
                            lastFetchSource = "Kugou"
                            return@withContext krcParsed2
                        }
                    }
                    try {
                        noKrcFile.writeText("1", Charsets.UTF_8)
                    } catch (e: Exception) {
                        // マーカー保存失敗は無視する
                    }
                }
                return@withContext parsed
            }
        }

        if (title.isBlank()) return@withContext null
        if (!netAllowed) return@withContext null

        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")

        // 検索用タイトル: 先頭のトラック番号（"11. " など）を落とす。
        // データベース側の曲名には番号が付いていないため、そのままだと照合で不利になる。
        // 表示やキャッシュのキーは元のタイトルのままにする
        val queryTitle = stripFeatForSearch(title.replace(Regex("""^\\s*\\d{1,3}\\s*[.．、:：_\\-]\\s*"""), "")).ifBlank { title }
        // 検索用アーティスト名（M481）: 「A feat. B」は A だけで検索する。照合には元の名前を使う
        val queryArtist = stripFeatForSearch(artist).ifBlank { artist }

        // 2.5) Kugouに文字同期（KRC）がある場合は、LRCLIBより優先する。
        // ただしアーティストが一致していないKRCは即採用せず保留し、LRCLIBにアーティスト一致の
        // 歌詞（行同期）があればそちらを優先する（同名曲の別アーティスト版を掴まないため）
        var pendingKrc: Pair<String, List<LyricLine>>? = null
        var pendingStrict = false
        val kugouKrcFirst = try {
            fetchKugouKrc(queryTitle, queryArtist, durationMs)
        } catch (e: Exception) {
            null
        }
        if (!kugouKrcFirst.isNullOrBlank()) {
            val parsedKrcFirst = try {
                parseKrc(kugouKrcFirst)
            } catch (e: Exception) {
                emptyList()
            }
            if (parsedKrcFirst.isNotEmpty() && parsedKrcFirst.any { it.words.isNotEmpty() }) {
                // アーティストが一致していれば、本文に簡体字が混ざっていても即採用する（M453）
                if (lastKugouKrcArtistMatched) {
                    try {
                        cache.writeText(linesToLrc(parsedKrcFirst), Charsets.UTF_8)
                        File(cache.absolutePath + ".krc").writeText(kugouKrcFirst, Charsets.UTF_8)
                    } catch (e: Exception) {
                        // キャッシュ保存失敗は無視する
                    }
                    lastFetchSource = "Kugou"
                    return@withContext parsedKrcFirst
                } else {
                    pendingKrc = kugouKrcFirst to parsedKrcFirst
                    // ここへ来るのはアーティスト不一致のときだけ（M453）
                    pendingStrict = true
                }
            }
        }

        // 3) LRCLIB /api/get（タイトル・アーティスト・アルバム・長さで照合）
        val durationSec = if (durationMs > 0) durationMs / 1000 else 0
        val getUrl = "https://lrclib.net/api/get?track_name=${enc(queryTitle)}&artist_name=${enc(queryArtist)}" +
            "&album_name=${enc(album)}&duration=$durationSec"
        val getJson = httpGetJson(getUrl)
        val wantJapanese = containsJapanese(title) || containsJapanese(artist)
        val synced = getJson?.optLyricsString("syncedLyrics")
        // /api/get の照合結果も、アーティストが前方一致しないものは採用しない（M412）
        val getArtist = getJson?.optString("artistName", "") ?: ""
        val getArtistOk = artist.isBlank() || getArtist.isBlank() || artistNameMatches(getArtist, artist)
        // 日本語の曲なのに日本語を含まない歌詞（ローマ字・翻訳など）は別バージョンとみなして採用しない
        if (synced != null && getArtistOk && (!wantJapanese || containsJapanese(synced))) {
            val parsed = parseLrc(synced)
            if (parsed.isNotEmpty()) {
                try {
                    cache.writeText(synced, Charsets.UTF_8)
                } catch (e: Exception) {
                    // キャッシュ保存失敗は無視する
                }
                lastFetchSource = "LRCLIB"
                return@withContext parsed
            }
        }

        // 4) LRCLIB /api/search フォールバック（候補の中で曲の長さが一番近いものを選ぶ）
        val searchUrl = "https://lrclib.net/api/search?track_name=${enc(queryTitle)}&artist_name=${enc(queryArtist)}"
        var bestText: String? = null
        var bestDiffSec = Long.MAX_VALUE
        var bestArtistText: String? = null
        var bestArtistDiffSec = Long.MAX_VALUE
        fun consider(results: org.json.JSONArray?, requireCloseDuration: Boolean) {
            if (results == null) return
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val candidate = item.optLyricsString("syncedLyrics") ?: continue
                // 候補の曲名自体が目的の曲と一致することも確認する（検索の曖昧さで別曲が混ざるため）
                if (!titleMatches(item.optString("trackName", ""), queryTitle)) continue
                if (wantJapanese && !containsJapanese(candidate)) continue
                val candDurSec = item.optLong("duration", 0L)
                // 長さが大きく違う候補（別バージョン・別録音）は採用しない
                if (durationSec > 0 && candDurSec > 0 && kotlin.math.abs(candDurSec - durationSec) > 10) continue
                val diff = if (durationSec > 0 && candDurSec > 0) {
                    kotlin.math.abs(candDurSec - durationSec)
                } else {
                    Long.MAX_VALUE - 1
                }
                // 曲名だけで引いた場合は、長さが近い候補だけを採用する（別曲の歌詞を掴まないため）
                if (requireCloseDuration && durationSec > 0 && diff > 4) continue
                if (bestText == null || diff < bestDiffSec) {
                    bestText = candidate
                    bestDiffSec = diff
                }
                // 同名曲が複数ある場合は、アーティスト名が一致する候補を優先する
                if (artistNameMatches(item.optString("artistName", ""), artist)) {
                    if (bestArtistText == null || diff < bestArtistDiffSec) {
                        bestArtistText = candidate
                        bestArtistDiffSec = diff
                    }
                }
            }
        }
        consider(httpGetJsonArray(searchUrl), requireCloseDuration = false)
        if (bestText == null) {
            // アーティスト名の表記ゆれ（日本語／ローマ字など）で空振りした場合は曲名だけで引き直す
            val titleOnlyUrl = "https://lrclib.net/api/search?track_name=${enc(queryTitle)}"
            consider(httpGetJsonArray(titleOnlyUrl), requireCloseDuration = true)
        }
        // 自動適用はアーティスト前方一致の候補だけ（M412）。アーティスト指定がある曲では、
        // 一致候補が無ければ何も付けない（別アーティストの歌詞を掴まないため）
        val chosen = if (artist.isNotBlank()) bestArtistText else (bestArtistText ?: bestText)
        if (chosen != null) {
            val parsed = parseLrc(chosen)
            if (parsed.isNotEmpty()) {
                try {
                    cache.writeText(chosen, Charsets.UTF_8)
                } catch (e: Exception) {
                    // キャッシュ保存失敗は無視する
                }
                lastFetchSource = "LRCLIB"
                return@withContext parsed
            }
        }

        // 保留していたKRC: LRCLIBにアーティスト一致の歌詞が無かったので、ここで採用する。
        // ただしアーティスト不一致のKRCは自動適用しない（M412）
        val pk = pendingKrc
        if (pk != null && (artist.isBlank() || lastKugouKrcArtistMatched)) {
            val (krcText, krcLines) = pk
            try {
                cache.writeText(linesToLrc(krcLines), Charsets.UTF_8)
                File(cache.absolutePath + ".krc").writeText(krcText, Charsets.UTF_8)
            } catch (e: Exception) {
                // キャッシュ保存失敗は無視する
            }
            lastFetchSource = "Kugou"
            return@withContext krcLines
        }

        // 5) Kugou（酷狗）: さらにマニアックな曲の候補（KRCは 2.5 で試し済みなので、ここではLRCのみ）
        val kugouLrc = try {
            fetchKugouLrc(queryTitle, queryArtist, durationMs)
        } catch (e: Exception) {
            null
        }
        if (!kugouLrc.isNullOrBlank()) {
            val parsed = parseLrc(kugouLrc)
            if (parsed.isNotEmpty()) {
                try {
                    cache.writeText(kugouLrc, Charsets.UTF_8)
                } catch (e: Exception) {
                    // キャッシュ保存失敗は無視する
                }
                lastFetchSource = "Kugou"
                return@withContext parsed
            }
        }

        // 6) NetEase（网易云）: 中国系サービスで、ボカロ曲の同期歌詞が比較的厚い
        val neteaseLrc = try {
            fetchNetEaseLrc(queryTitle, queryArtist, durationMs)
        } catch (e: Exception) {
            null
        }
        if (!neteaseLrc.isNullOrBlank()) {
            val parsed = parseLrc(neteaseLrc)
            if (parsed.isNotEmpty()) {
                // NetEaseは別曲の歌詞が誤って紐付いていることがあるため、結果をキャッシュしない
                // （次回再生時にKugou等を先に試し直す）
                lastFetchSource = "NetEase"
                return@withContext parsed
            }
        }

        // 7) VocaDB: 同期歌詞は無いが、ボカロ曲の原文歌詞が揃っている（M425）。
        // タイミングは付けず「同期なし」として返す（M491）。均等割り付けの時刻だと
        // 行同期と見分けがつかず、一定速度で進むように見えるため。表示側は手動スクロールになる
        val vocaText = try {
            VocaDbManager.fetchOriginalLyrics(queryTitle, queryArtist)
        } catch (e: Exception) {
            null
        }
        if (!vocaText.isNullOrBlank()) {
            val untimed = buildUntimedLines(vocaText)
            if (untimed.isNotEmpty()) {
                try {
                    cache.writeText("[untimed]\n" + vocaText, Charsets.UTF_8)
                } catch (e: Exception) {
                    // キャッシュ保存失敗は無視する
                }
                lastFetchSource = "VocaDB"
                return@withContext untimed
            }
        }

        null
    }

    /** 同期情報のない歌詞テキストを行リストにする（M491: 時刻は -1 = 同期なし。クレジット行は除く） */
    private fun buildUntimedLines(plainText: String): List<LyricLine> {
        val raw = plainText.lines().map { it.trim() }
            .filter { it.isNotEmpty() && it != "[untimed]" }
            .map { LyricLine(-1L, it) }
        if (raw.isEmpty()) return emptyList()
        return stripCreditLines(raw)
    }

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"

    /** NetEase の非公式Web APIから同期歌詞（LRCテキスト）を取得する。見つからなければ null */
    private fun fetchNetEaseLrc(title: String, artist: String, durationMs: Long): String? {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        val keyword = if (artist.isBlank()) title else "$title $artist"
        val searchUrl = "https://music.163.com/api/search/get/web?csrf_token=&type=1" +
            "&s=${enc(keyword)}&limit=8&offset=0"
        val searchText = httpGetText(searchUrl, desktopUa, "https://music.163.com/") ?: return null
        val songs = try {
            JSONObject(searchText).optJSONObject("result")?.optJSONArray("songs")
        } catch (e: Exception) {
            null
        } ?: return null

        // 曲名が一致する候補だけを対象に、長さが近い順に最大3件まで試す。
        // 以前は「長さが近いだけ」で選び、無ければ先頭の結果を無条件に使っていたため、
        // 同じアーティストの別曲の歌詞を掴む事故が起きていた
        val wantJapanese = containsJapanese(title) || containsJapanese(artist)
        val matched = mutableListOf<Triple<Long, Long, Boolean>>()
        for (i in 0 until songs.length()) {
            val song = songs.optJSONObject(i) ?: continue
            val id = song.optLong("id", -1L)
            if (id <= 0) continue
            if (!titleMatches(song.optString("name", ""), title)) continue
            val songDurMs = song.optLong("duration", 0L)
            val diff = if (durationMs > 0 && songDurMs > 0) {
                kotlin.math.abs(songDurMs - durationMs)
            } else {
                Long.MAX_VALUE - 1
            }
            val artistsArr = song.optJSONArray("artists")
            val artistNames = StringBuilder()
            if (artistsArr != null) {
                for (j in 0 until artistsArr.length()) {
                    val an = artistsArr.optJSONObject(j)?.optString("name", "") ?: ""
                    if (an.isNotBlank()) {
                        if (artistNames.isNotEmpty()) artistNames.append("、")
                        artistNames.append(an)
                    }
                }
            }
            matched.add(Triple(id, diff, artistNameMatches(artistNames.toString(), artist)))
        }
        // アーティストが一致する候補の中で、長さが近い順に試す。
        // 自動適用はアーティスト前方一致が必須（M412）: 一致候補が無ければ見送る
        val artistMatchedSongs = matched.filter { it.third }
        if (artist.isNotBlank() && artistMatchedSongs.isEmpty()) return null
        val songPool = if (artistMatchedSongs.isNotEmpty()) artistMatchedSongs else matched
        val orderedMatched = songPool.sortedBy { it.second }

        for ((id, _, _) in orderedMatched.take(3)) {
            val lyricUrl = "https://music.163.com/api/song/lyric?id=$id&lv=1&tv=1&rv=1"
            val lyricText = httpGetText(lyricUrl, desktopUa, "https://music.163.com/") ?: continue
            val lrc = try {
                JSONObject(lyricText).optJSONObject("lrc")?.optString("lyric", "")
            } catch (e: Exception) {
                null
            }
            if (!lrc.isNullOrBlank() && parseLrc(lrc).isNotEmpty() &&
                (!wantJapanese || containsJapanese(lrc))
            ) return lrc
        }
        return null
    }

    /** Kugou の非公式APIから同期歌詞（LRCテキスト）を取得する。見つからなければ null */
    private fun fetchKugouLrc(title: String, artist: String, durationMs: Long): String? {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        val wantJapanese = containsJapanese(title) || containsJapanese(artist)
        fun searchInfos(keyword: String): org.json.JSONArray? {
            val url = "http://mobilecdn.kugou.com/api/v3/search/song?format=json" +
                "&keyword=${enc(keyword)}&page=1&pagesize=30&showtype=1"
            val text = httpGetText(url, desktopUa) ?: return null
            return try {
                JSONObject(text).optJSONObject("data")?.optJSONArray("info")
            } catch (e: Exception) {
                null
            }
        }
        // 曲名が一致する候補だけを集める（別曲の歌詞を掴まないため）
        fun collectHashes(infos: org.json.JSONArray?): MutableList<Triple<String, Long, Boolean>> {
            val list = mutableListOf<Triple<String, Long, Boolean>>()
            if (infos == null) return list
            for (i in 0 until infos.length()) {
                val info = infos.optJSONObject(i) ?: continue
                val hash = info.optString("hash", "")
                if (hash.isBlank()) continue
                val songName = info.optString("songname", "")
                    .ifBlank { info.optString("filename", "").substringAfterLast(" - ") }
                if (!titleMatches(songName, title)) continue
                val singer = info.optString("singername", "")
                list.add(Triple(hash, info.optLong("duration", 0L), artistNameMatches(singer, artist)))
            }
            return list
        }
        // まず曲名だけで検索する。アーティスト名（特に feat. 表記）を混ぜると検索が汚染され、
        // 目的の曲が結果から消えることが実測で分かったため
        var hashes = collectHashes(searchInfos(title))
        // "You" のような超メジャーな曲名では、曲名だけの検索の上位に目的のアーティストが
        // 入ってこないことがある。アーティスト一致の候補が1件も無い場合に限り、
        // アーティスト付き検索も回して候補を補う（重複はハッシュで除く）
        if (artist.isNotBlank() && hashes.none { it.third }) {
            val extra = collectHashes(searchInfos("$title $artist"))
            val seen = hashes.map { it.first }.toHashSet()
            for (e in extra) if (seen.add(e.first)) hashes.add(e)
        }
        if (hashes.isEmpty()) return null
        // 同名曲が大量にある場合に別アーティストの版を掴まないよう、アーティストが一致する候補だけを使う。
        // 自動適用はアーティスト前方一致が必須（M412）: 一致候補が無ければ見送る
        val artistPool = hashes.filter { it.third }
        if (artist.isNotBlank() && artistPool.isEmpty()) return null
        var pool = if (artistPool.isNotEmpty()) artistPool else hashes
        // 長さが大きく違う候補（別バージョン・別曲）は除外する。ただし全滅する場合は元の候補に戻す
        if (durationMs > 0) {
            val gated = pool.filter { it.second <= 0 || kotlin.math.abs(it.second * 1000 - durationMs) <= 15_000 }
            if (gated.isNotEmpty()) pool = gated
        }
        val ordered = if (durationMs > 0) {
            pool.sortedBy { kotlin.math.abs(it.second * 1000 - durationMs) }
        } else {
            pool
        }

        for ((hash, durSec, _) in ordered.take(3)) {
            val durMs = if (durSec > 0) durSec * 1000 else durationMs
            val candUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc" +
                "&keyword=${enc(title)}&duration=$durMs&hash=$hash"
            val candText = httpGetText(candUrl, desktopUa) ?: continue
            val candidates = try {
                JSONObject(candText).optJSONArray("candidates")
            } catch (e: Exception) {
                null
            } ?: continue
            if (candidates.length() == 0) continue
            // 歌詞候補も曲名が一致するものを優先する（無ければ先頭）
            var first = candidates.optJSONObject(0) ?: continue
            for (j in 0 until candidates.length()) {
                val cand = candidates.optJSONObject(j) ?: continue
                if (titleMatches(cand.optString("song", ""), title)) {
                    first = cand
                    break
                }
            }
            val candId = first.optString("id", "")
            val accessKey = first.optString("accesskey", "")
            if (candId.isBlank() || accessKey.isBlank()) continue
            val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$candId" +
                "&accesskey=$accessKey&fmt=lrc&charset=utf8"
            val dlText = httpGetText(dlUrl, desktopUa) ?: continue
            val contentB64 = try {
                JSONObject(dlText).optString("content", "")
            } catch (e: Exception) {
                null
            }
            if (contentB64.isNullOrBlank()) continue
            val lrc = try {
                String(android.util.Base64.decode(contentB64, android.util.Base64.DEFAULT), Charsets.UTF_8)
            } catch (e: Exception) {
                null
            }
            if (!lrc.isNullOrBlank() && parseLrc(lrc).isNotEmpty() &&
                (!wantJapanese || containsJapanese(lrc))
            ) return lrc
        }
        return null
    }

    /** Kugou の非公式APIから文字同期つき歌詞（KRCテキスト）を復号して取得する。見つからなければ null */
    private fun fetchKugouKrc(title: String, artist: String, durationMs: Long): String? {
        lastKugouKrcArtistMatched = false
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        val wantJapanese = containsJapanese(title) || containsJapanese(artist)
        fun searchInfos(keyword: String): org.json.JSONArray? {
            val url = "http://mobilecdn.kugou.com/api/v3/search/song?format=json" +
                "&keyword=${enc(keyword)}&page=1&pagesize=30&showtype=1"
            val text = httpGetText(url, desktopUa) ?: return null
            return try {
                JSONObject(text).optJSONObject("data")?.optJSONArray("info")
            } catch (e: Exception) {
                null
            }
        }
        // 曲名が一致する候補だけを集める（別曲の歌詞を掴まないため）
        fun collectHashes(infos: org.json.JSONArray?): MutableList<Triple<String, Long, Boolean>> {
            val list = mutableListOf<Triple<String, Long, Boolean>>()
            if (infos == null) return list
            for (i in 0 until infos.length()) {
                val info = infos.optJSONObject(i) ?: continue
                val hash = info.optString("hash", "")
                if (hash.isBlank()) continue
                val songName = info.optString("songname", "")
                    .ifBlank { info.optString("filename", "").substringAfterLast(" - ") }
                if (!titleMatches(songName, title)) continue
                val singer = info.optString("singername", "")
                list.add(Triple(hash, info.optLong("duration", 0L), artistNameMatches(singer, artist)))
            }
            return list
        }
        // まず曲名だけで検索する。アーティスト名（特に feat. 表記）を混ぜると検索が汚染され、
        // 目的の曲が結果から消えることが実測で分かったため
        var hashes = collectHashes(searchInfos(title))
        // "You" のような超メジャーな曲名では、曲名だけの検索の上位に目的のアーティストが
        // 入ってこないことがある。アーティスト一致の候補が1件も無い場合に限り、
        // アーティスト付き検索も回して候補を補う（重複はハッシュで除く）
        if (artist.isNotBlank() && hashes.none { it.third }) {
            val extra = collectHashes(searchInfos("$title $artist"))
            val seen = hashes.map { it.first }.toHashSet()
            for (e in extra) if (seen.add(e.first)) hashes.add(e)
        }
        if (hashes.isEmpty()) return null
        // 同名曲が大量にある場合に別アーティストの版を掴まないよう、アーティストが一致する候補だけを使う。
        // 自動適用はアーティスト前方一致が必須（M412）: 一致候補が無ければ見送る
        val artistPool = hashes.filter { it.third }
        if (artist.isNotBlank() && artistPool.isEmpty()) return null
        var pool = if (artistPool.isNotEmpty()) artistPool else hashes
        // 長さが大きく違う候補（別バージョン・別曲）は除外する。ただし全滅する場合は元の候補に戻す
        if (durationMs > 0) {
            val gated = pool.filter { it.second <= 0 || kotlin.math.abs(it.second * 1000 - durationMs) <= 15_000 }
            if (gated.isNotEmpty()) pool = gated
        }
        val ordered = if (durationMs > 0) {
            pool.sortedBy { kotlin.math.abs(it.second * 1000 - durationMs) }
        } else {
            pool
        }

        for ((hash, durSec, artistMatched) in ordered.take(3)) {
            val durMs = if (durSec > 0) durSec * 1000 else durationMs
            val candUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc" +
                "&keyword=${enc(title)}&duration=$durMs&hash=$hash"
            val candText = httpGetText(candUrl, desktopUa) ?: continue
            val candidates = try {
                JSONObject(candText).optJSONArray("candidates")
            } catch (e: Exception) {
                null
            } ?: continue
            if (candidates.length() == 0) continue
            // 歌詞候補も曲名が一致するものを優先する（無ければ先頭）
            var first = candidates.optJSONObject(0) ?: continue
            for (j in 0 until candidates.length()) {
                val cand = candidates.optJSONObject(j) ?: continue
                if (titleMatches(cand.optString("song", ""), title)) {
                    first = cand
                    break
                }
            }
            val candId = first.optString("id", "")
            val accessKey = first.optString("accesskey", "")
            if (candId.isBlank() || accessKey.isBlank()) continue
            val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$candId" +
                "&accesskey=$accessKey&fmt=krc&charset=utf8"
            val dlText = httpGetText(dlUrl, desktopUa) ?: continue
            val contentB64 = try {
                JSONObject(dlText).optString("content", "")
            } catch (e: Exception) {
                null
            }
            if (contentB64.isNullOrBlank()) continue
            val krc = decodeKrc(contentB64) ?: continue
            if (parseKrc(krc).isNotEmpty() &&
                (!wantJapanese || containsJapanese(krc))
            ) {
                lastKugouKrcArtistMatched = artistMatched
                return krc
            }
        }
        return null
    }

    // ===== タグ指定検索（手動で候補から選んで適用する用） =====

    data class LyricCandidate(
        val source: String,
        val title: String,
        val artist: String,
        val durationSec: Int,
        val syncedLyrics: String?,
        val kugouHash: String?,
        val instrumental: Boolean = false,
        /** 文字単位の同期（カラオケ）がある候補か。Kugou候補は検索時にKRCの実在を確認して埋める */
        val wordSync: Boolean = false
    )

    /** 曲名・アーティスト名で歌詞候補を検索する（LRCLIBとKugouの両方を当たる） */
    /**
     * 先行キャッシュ用（M349）。ローカル歌詞・インスト指定・端末キャッシュのどれかがあれば
     * 取得済みとして true を返す。無ければ取得を試みる。
     * 見つからなかった曲は .miss マーカーに記録し、30日間は再検索を抑える。
     * force=true（全体更新）ではマーカーを無視し、キャッシュがある曲も取り直す（ただし手動設定した歌詞は除く。M422）。
     * 取り直しは新しい取得が成功した時だけ差し替え、失敗したら元のキャッシュに戻す。
     */
    /** 先行キャッシュで実際に取得が要るか（prefetchLyrics の早期リターン条件の写し。M369） */
    fun lyricsNeedsFetch(context: Context, title: String, artist: String, album: String, filePath: String?, force: Boolean = false): Boolean {
        if (title.isBlank()) return false
        if (localLrcFile(filePath) != null) return false
        if (isInstrumentalOverride(context, title, artist, album)) return false
        if (isManualLyrics(context, title, artist, album)) return false // 手動設定した歌詞は全体更新でも取り直さない（M422）
        val cache = cacheFile(context, title, artist, album)
        if (cache.exists() && !force) return false
        if (!force) {
            val trackId = resolveTrackId(context, title, artist, album)
            if (trackId != null) {
                // M400: 未発見の記録はDB（lyricsState／lyricsMissAt）で管理する
                val st = try {
                    LibraryDatabase(context).readFetchState(trackId)
                } catch (e: Exception) {
                    null
                }
                if (st != null && st.second.first == 2 && System.currentTimeMillis() - st.second.second < 30L * 24 * 60 * 60 * 1000) return false
            } else {
                val missFile = File(cache.absolutePath + ".miss")
                if (missFile.exists() && System.currentTimeMillis() - missFile.lastModified() < 30L * 24 * 60 * 60 * 1000) return false
            }
        }
        return true
    }

    suspend fun prefetchLyrics(
        context: Context,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        filePath: String?,
        force: Boolean = false
    ): Boolean {
        if (title.isBlank()) return false
        if (localLrcFile(filePath) != null) return true
        if (isInstrumentalOverride(context, title, artist, album)) return true
        if (isManualLyrics(context, title, artist, album)) return true // 手動設定した歌詞は全体更新でも取り直さない（M422）
        val cache = cacheFile(context, title, artist, album)
        val missFile = File(cache.absolutePath + ".miss")
        if (cache.exists() && !force) return true
        val trackId = resolveTrackId(context, title, artist, album)
        if (!force) {
            if (trackId != null) {
                // M400: 未発見の記録はDBで管理する（ファイルのマーカーは使わない）
                val st = try {
                    LibraryDatabase(context).readFetchState(trackId)
                } catch (e: Exception) {
                    null
                }
                if (st != null && st.second.first == 2 && System.currentTimeMillis() - st.second.second < 30L * 24 * 60 * 60 * 1000) return false
            } else if (missFile.exists()) {
                val age = System.currentTimeMillis() - missFile.lastModified()
                if (age < 30L * 24 * 60 * 60 * 1000) return false
            }
        }
        // 全体更新: 既存キャッシュを退避し、成功した時だけ差し替える
        val bakFile = File(cache.absolutePath + ".warmbak")
        val krcFile = File(cache.absolutePath + ".krc")
        val krcBakFile = File(cache.absolutePath + ".krc.warmbak")
        var backedUp = false
        if (force && cache.exists()) {
            try {
                if (cache.renameTo(bakFile)) {
                    if (krcFile.exists()) krcFile.renameTo(krcBakFile)
                    backedUp = true
                }
            } catch (e: Exception) {
                backedUp = false
            }
        }
        val result = try {
            getSyncedLyrics(context, title, artist, album, durationMs, filePath)
        } catch (e: Exception) {
            null
        }
        return if (result != null) {
            try { bakFile.delete(); krcBakFile.delete() } catch (e: Exception) { }
            try { missFile.delete() } catch (e: Exception) { }
            if (trackId != null) {
                try {
                    LibraryDatabase(context).updateLyricsState(trackId, 1, 0L)
                } catch (e: Exception) {
                    // 状態が書けなくても取得結果自体は有効
                }
            }
            true
        } else {
            if (backedUp) {
                // 失敗したら元のキャッシュに戻す
                try {
                    if (!cache.exists() && bakFile.exists()) bakFile.renameTo(cache)
                    if (!krcFile.exists() && krcBakFile.exists()) krcBakFile.renameTo(krcFile)
                } catch (e: Exception) { }
            } else if (NetworkGate.allowAuto(context)) {
                // 実際に検索して見つからなかった時だけ未発見を記録する（制限で止められただけの時は残さない）
                if (trackId != null) {
                    try {
                        LibraryDatabase(context).updateLyricsState(trackId, 2, System.currentTimeMillis())
                    } catch (e: Exception) {
                        // 状態が書けなくても次回また試すだけ
                    }
                    try { missFile.delete() } catch (e: Exception) { }
                } else {
                    try { missFile.writeText("1") } catch (e: Exception) { }
                }
            }
            cache.exists()
        }
    }

    suspend fun searchCandidates(title: String, artist: String, context: Context): List<LyricCandidate> =
        withContext(Dispatchers.IO) {
            // 手動検索はモバイルデータ制限の確認対象（M348）
            if (!NetworkGate.confirmIfNeeded(context)) return@withContext emptyList()
            val results = mutableListOf<LyricCandidate>()
            fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
            try {
                val url = "https://lrclib.net/api/search?track_name=${enc(title)}&artist_name=${enc(artist)}"
                val arr = httpGetJsonArray(url)
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val synced = item.optLyricsString("syncedLyrics")
                        // インスト曲（歌詞なし）として登録されているものも候補に出す。
                        // 選ぶと「この曲は歌詞なし」という指定として適用される
                        val isInst = item.optBoolean("instrumental", false) && synced == null
                        if (synced == null && !isInst) continue
                        results.add(
                            LyricCandidate(
                                source = "LRCLIB",
                                title = item.optString("trackName", ""),
                                artist = item.optString("artistName", ""),
                                durationSec = item.optInt("duration", 0),
                                syncedLyrics = synced,
                                kugouHash = null,
                                instrumental = isInst
                            )
                        )
                        if (results.size >= 15) break
                    }
                }
            } catch (e: Exception) {
                // 片方のソースが失敗しても、もう片方の結果は返す
            }
            try {
                val keyword = if (artist.isBlank()) title else "$title $artist"
                val url = "http://mobilecdn.kugou.com/api/v3/search/song?format=json" +
                    "&keyword=${enc(keyword)}&page=1&pagesize=20&showtype=1"
                val text = httpGetText(url, desktopUa)
                val infos = try {
                    JSONObject(text ?: "").optJSONObject("data")?.optJSONArray("info")
                } catch (e: Exception) {
                    null
                }
                if (infos != null) {
                    var added = 0
                    for (i in 0 until infos.length()) {
                        val info = infos.optJSONObject(i) ?: continue
                        val hash = info.optString("hash", "")
                        if (hash.isBlank()) continue
                        val songName = info.optString("songname", "")
                            .ifBlank { info.optString("filename", "").substringAfterLast(" - ") }
                        // 曲名が一致しないヒット（アルバム名などで引っかかった無関係な曲）は候補に出さない
                        if (!titleMatches(songName, title)) continue
                        // Kugou の曲カタログにあっても歌詞が登録されていない曲は、タップしても取得できないので候補に出さない
                        val durMs = info.optInt("duration", 0) * 1000L
                        val candUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc" +
                            "&keyword=${enc(songName)}&duration=$durMs&hash=$hash"
                        val candText = httpGetText(candUrl, desktopUa) ?: continue
                        val candArr = try {
                            JSONObject(candText).optJSONArray("candidates")
                        } catch (e: Exception) {
                            null
                        }
                        if (candArr == null || candArr.length() == 0) continue
                        // チップ表示用に、文字同期（KRC）があるかも先に確認しておく
                        val hasWordSync = kugouCandidateHasWordSync(candArr, songName)
                        results.add(
                            LyricCandidate(
                                source = "Kugou",
                                title = songName,
                                artist = info.optString("singername", ""),
                                durationSec = info.optInt("duration", 0),
                                syncedLyrics = null,
                                kugouHash = hash,
                                wordSync = hasWordSync
                            )
                        )
                        added++
                        if (added >= 15) break
                    }
                }
            } catch (e: Exception) {
                // 同上
            }
            results
        }

    /**
     * Kugouの歌詞候補リストに、文字同期つき（KRC）の歌詞があるかを確認する。
     * 候補チップ表示用。ダウンロードまで試して、実際に文字タイミングが取れたときだけ true
     */
    private fun kugouCandidateHasWordSync(candidates: org.json.JSONArray, songTitle: String): Boolean {
        return try {
            fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
            var first = candidates.optJSONObject(0) ?: return false
            for (j in 0 until candidates.length()) {
                val cand = candidates.optJSONObject(j) ?: continue
                if (titleMatches(cand.optString("song", ""), songTitle)) {
                    first = cand
                    break
                }
            }
            val candId = first.optString("id", "")
            val accessKey = first.optString("accesskey", "")
            if (candId.isBlank() || accessKey.isBlank()) return false
            val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$candId" +
                "&accesskey=$accessKey&fmt=krc&charset=utf8"
            val dlText = httpGetText(dlUrl, desktopUa) ?: return false
            val contentB64 = try {
                JSONObject(dlText).optString("content", "")
            } catch (e: Exception) {
                ""
            }
            if (contentB64.isBlank()) return false
            val krc = decodeKrc(contentB64) ?: return false
            val parsed = try {
                parseKrc(krc)
            } catch (e: Exception) {
                emptyList()
            }
            parsed.isNotEmpty() && parsed.any { it.words.isNotEmpty() }
        } catch (e: Exception) {
            false
        }
    }

    /** 候補の歌詞本文（LRC）を取得する */
    suspend fun fetchCandidateLrc(candidate: LyricCandidate, context: Context): String? = withContext(Dispatchers.IO) {
        if (candidate.source == "LRCLIB") {
            return@withContext candidate.syncedLyrics?.takeIf { parseLrc(it).isNotEmpty() }
        }
        if (!NetworkGate.confirmIfNeeded(context)) return@withContext null
        val hash = candidate.kugouHash ?: return@withContext null
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        val durMs = if (candidate.durationSec > 0) candidate.durationSec * 1000L else 0L
        val candUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc" +
            "&keyword=${enc(candidate.title)}&duration=$durMs&hash=$hash"
        val candText = httpGetText(candUrl, desktopUa) ?: return@withContext null
        val candidates = try {
            JSONObject(candText).optJSONArray("candidates")
        } catch (e: Exception) {
            null
        } ?: return@withContext null
        if (candidates.length() == 0) return@withContext null
        var first = candidates.optJSONObject(0) ?: return@withContext null
        for (j in 0 until candidates.length()) {
            val cand = candidates.optJSONObject(j) ?: continue
            if (titleMatches(cand.optString("song", ""), candidate.title)) {
                first = cand
                break
            }
        }
        val candId = first.optString("id", "")
        val accessKey = first.optString("accesskey", "")
        if (candId.isBlank() || accessKey.isBlank()) return@withContext null
        val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$candId" +
            "&accesskey=$accessKey&fmt=lrc&charset=utf8"
        val dlText = httpGetText(dlUrl, desktopUa) ?: return@withContext null
        val contentB64 = try {
            JSONObject(dlText).optString("content", "")
        } catch (e: Exception) {
            ""
        }
        if (contentB64.isBlank()) return@withContext null
        val lrc = try {
            String(android.util.Base64.decode(contentB64, android.util.Base64.DEFAULT), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
        lrc?.takeIf { parseLrc(it).isNotEmpty() }
    }

    /** タグ検索の候補（Kugou）から文字同期つき歌詞（KRCテキスト）を復号して取得する。無ければ null */
    suspend fun fetchCandidateKrc(candidate: LyricCandidate, context: Context): String? = withContext(Dispatchers.IO) {
        if (candidate.source != "Kugou") return@withContext null
        if (!NetworkGate.confirmIfNeeded(context)) return@withContext null
        val hash = candidate.kugouHash ?: return@withContext null
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        val durMs = if (candidate.durationSec > 0) candidate.durationSec * 1000L else 0L
        val candUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc" +
            "&keyword=${enc(candidate.title)}&duration=$durMs&hash=$hash"
        val candText = httpGetText(candUrl, desktopUa) ?: return@withContext null
        val candidates = try {
            JSONObject(candText).optJSONArray("candidates")
        } catch (e: Exception) {
            null
        } ?: return@withContext null
        if (candidates.length() == 0) return@withContext null
        var first = candidates.optJSONObject(0) ?: return@withContext null
        for (j in 0 until candidates.length()) {
            val cand = candidates.optJSONObject(j) ?: continue
            if (titleMatches(cand.optString("song", ""), candidate.title)) {
                first = cand
                break
            }
        }
        val candId = first.optString("id", "")
        val accessKey = first.optString("accesskey", "")
        if (candId.isBlank() || accessKey.isBlank()) return@withContext null
        val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$candId" +
            "&accesskey=$accessKey&fmt=krc&charset=utf8"
        val dlText = httpGetText(dlUrl, desktopUa) ?: return@withContext null
        val contentB64 = try {
            JSONObject(dlText).optString("content", "")
        } catch (e: Exception) {
            ""
        }
        if (contentB64.isBlank()) return@withContext null
        val krc = decodeKrc(contentB64) ?: return@withContext null
        krc.takeIf { parseKrc(it).isNotEmpty() }
    }

    /** 手動で選んだ歌詞を、その曲のキャッシュとして保存する（次回から自動でこれが出る） */
    fun saveLyricsOverride(context: Context, title: String, artist: String, album: String, lrcText: String) {
        // 歌詞を適用したら「歌詞なし」指定は外す
        try { instrumentalFile(context, title, artist, album).delete() } catch (e: Exception) { }
        // 文字同期キャッシュも一旦消す（KRC候補を選んだ場合は、この後で保存し直される）
        try { File(cacheFile(context, title, artist, album).absolutePath + ".krc").delete() } catch (e: Exception) { }
        // M669: 古いコーラス用サブファイルも消す（編集保存時はこの後で書き直される）
        try { File(cacheFile(context, title, artist, album).absolutePath + ".chorus").delete() } catch (e: Exception) { }
        try {
            cacheFile(context, title, artist, album).writeText(lrcText, Charsets.UTF_8)
        } catch (e: Exception) {
            // 保存に失敗しても、表示への適用は呼び出し側で行う
        }
        // 手動設定の印（M422）: 全体更新（14日ごとの取り直し）でも上書きしないためのマーカー
        try { File(cacheFile(context, title, artist, album).absolutePath + ".manual").writeText("1") } catch (e: Exception) { }
    }

    /**
     * 編集した歌詞を LRCLIB へ投稿する（公開データベースへの書き込み）。
     * スパム防止の計算パズル（SHA-256 の Proof of Work）を解いてから POST する。
     * 戻り値: null = 成功、それ以外はエラーメッセージ。
     */
    suspend fun publishToLrclib(title: String, artist: String, album: String, durationSec: Int, syncedLyrics: String): String? {
        if (durationSec <= 0) return "曲の長さが分からないため投稿できません"
        return withContext(Dispatchers.IO) {
            try {
                val ua = "NissinGeppoMusic/1.2 (https://github.com/sh4tter815/NissinGeppoMusic)"
                // 1) チャレンジ取得
                val chConn = (URL("https://lrclib.net/api/request-challenge").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("User-Agent", ua)
                    connectTimeout = 15000
                    readTimeout = 15000
                }
                chConn.outputStream.use { it.write(ByteArray(0)) }
                if (chConn.responseCode != 200) return@withContext "チャレンジ取得に失敗しました (${chConn.responseCode})"
                val chJson = JSONObject(chConn.inputStream.bufferedReader().readText())
                val prefix = chJson.getString("prefix")
                val target = hexToBytes(chJson.getString("target")) ?: return@withContext "チャレンジの形式が不正です"
                // 2) Proof of Work: SHA-256(prefix + nonce) が target 未満になる nonce を探す（最大約4分）
                val md = MessageDigest.getInstance("SHA-256")
                var nonce = 0L
                var solved: String? = null
                val deadline = System.currentTimeMillis() + 240_000L
                while (System.currentTimeMillis() < deadline) {
                    val hash = md.digest((prefix + nonce).toByteArray(Charsets.UTF_8))
                    if (isLessThanUnsigned(hash, target)) {
                        solved = nonce.toString()
                        break
                    }
                    nonce++
                }
                val solvedNonce = solved ?: return@withContext "計算が時間切れになりました。もう一度お試しください"
                // 3) 投稿
                val plain = syncedLyrics.lines()
                    .map { it.replace(Regex("^\\[[^\\]]*\\]"), "").trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
                val bodyJson = JSONObject()
                    .put("trackName", title)
                    .put("artistName", artist)
                    .put("albumName", album)
                    .put("duration", durationSec)
                    .put("plainLyrics", plain)
                    .put("syncedLyrics", syncedLyrics)
                // 単語タイミングがある場合は Lyricsfile（YAML）も併送する。
                // lyricsfile があるとサーバ側ではそちらが優先され、単語同期つきのレコードになる
                buildLyricsfile(title, artist, album, durationSec, syncedLyrics, plain)?.let { bodyJson.put("lyricsfile", it) }
                val body = bodyJson.toString()
                val conn = (URL("https://lrclib.net/api/publish").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("X-Publish-Token", "$prefix:$solvedNonce")
                    setRequestProperty("User-Agent", ua)
                    connectTimeout = 15000
                    readTimeout = 30000
                }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code == 201) null else "投稿に失敗しました ($code)"
            } catch (e: Exception) {
                "投稿に失敗しました (${e.javaClass.simpleName})"
            }
        }
    }

    /** YAML のシングルクォート文字列にする（内部の ' は '' に重ねる） */
    private fun yamlQuote(s: String): String = "'" + s.replace("'", "''") + "'"

    /**
     * 拡張LRC（単語タグつき）から Lyricsfile（YAML）を組み立てる。
     * 単語タイミングを含む行が1つも無ければ null（従来どおり行LRCだけで投稿する）。
     * 時刻はすべてミリ秒で、単語の end_ms は次の単語（無ければ行の終わり）で埋める
     */
    private fun buildLyricsfile(title: String, artist: String, album: String, durationSec: Int, syncedLyrics: String, plain: String): String? {
        val lineTag = Regex("""^\[(\d+):(\d{2})\.(\d{1,3})\]\s?(.*)$""")
        val wordTag = Regex("""<(\d+):(\d{2})\.(\d{1,3})>""")
        data class Wd(val text: String, val start: Long)
        data class Ln(val text: String, val start: Long, val words: List<Wd>)
        val lines = mutableListOf<Ln>()
        for (raw in syncedLyrics.lines()) {
            val m = lineTag.find(raw.trim()) ?: continue
            val start = m.groupValues[1].toLong() * 60_000L + m.groupValues[2].toLong() * 1_000L + fracToMs(m.groupValues[3])
            val rest = m.groupValues[4]
            val wms = wordTag.findAll(rest).toList()
            if (wms.isEmpty()) {
                val t = rest.trim()
                if (t.isNotEmpty()) lines.add(Ln(t, start, emptyList()))
            } else {
                val words = mutableListOf<Wd>()
                val sb = StringBuilder()
                for (wi in wms.indices) {
                    val wm = wms[wi]
                    val segStart = wm.range.last + 1
                    val segEnd = if (wi + 1 < wms.size) wms[wi + 1].range.first else rest.length
                    if (segStart > segEnd) continue
                    val seg = rest.substring(segStart, segEnd)
                    if (seg.isEmpty()) continue
                    val ws = wm.groupValues[1].toLong() * 60_000L + wm.groupValues[2].toLong() * 1_000L + fracToMs(wm.groupValues[3])
                    words.add(Wd(seg, ws))
                    sb.append(seg)
                }
                val t = sb.toString().trim()
                if (t.isNotEmpty() && words.isNotEmpty()) lines.add(Ln(t, start, words))
            }
        }
        if (lines.none { it.words.isNotEmpty() }) return null
        val durationMs = durationSec * 1000L
        val sb = StringBuilder()
        sb.append("version: '1.0'\n")
        sb.append("metadata:\n")
        sb.append("  title: ").append(yamlQuote(title)).append('\n')
        sb.append("  artist: ").append(yamlQuote(artist)).append('\n')
        if (album.isNotBlank()) sb.append("  album: ").append(yamlQuote(album)).append('\n')
        sb.append("  duration_ms: ").append(durationMs).append('\n')
        sb.append("  instrumental: false\n")
        sb.append("lines:\n")
        for (li in lines.indices) {
            val line = lines[li]
            val lineEnd = lines.getOrNull(li + 1)?.start ?: durationMs
            sb.append("  - text: ").append(yamlQuote(line.text)).append('\n')
            sb.append("    start_ms: ").append(line.start).append('\n')
            sb.append("    end_ms: ").append(lineEnd.coerceAtLeast(line.start)).append('\n')
            if (line.words.isNotEmpty()) {
                sb.append("    words:\n")
                for (wi in line.words.indices) {
                    val w = line.words[wi]
                    val wEnd = line.words.getOrNull(wi + 1)?.start ?: lineEnd
                    sb.append("      - text: ").append(yamlQuote(w.text)).append('\n')
                    sb.append("        start_ms: ").append(w.start).append('\n')
                    sb.append("        end_ms: ").append(wEnd.coerceAtLeast(w.start)).append('\n')
                }
            }
        }
        if (plain.isNotBlank()) {
            sb.append("plain: |\n")
            for (pl in plain.lines()) sb.append("  ").append(pl).append('\n')
        }
        return sb.toString()
    }

    /** 歌詞を Lyricsfile 形式（YAML）へ書き出す（M168）。行同期のみの歌詞でも書き出せる */
    fun buildLyricsfileExport(title: String, artist: String, album: String, durationSec: Int, lrcText: String): String? {
        val lines = parseLrc(lrcText)
        if (lines.isEmpty()) return null
        val durationMs = durationSec * 1000L
        val sb = StringBuilder()
        sb.append("version: '1.0'\n")
        sb.append("metadata:\n")
        sb.append("  title: ").append(yamlQuote(title)).append('\n')
        sb.append("  artist: ").append(yamlQuote(artist)).append('\n')
        if (album.isNotBlank()) sb.append("  album: ").append(yamlQuote(album)).append('\n')
        if (durationMs > 0L) sb.append("  duration_ms: ").append(durationMs).append('\n')
        sb.append("  instrumental: false\n")
        sb.append("lines:\n")
        for (li in lines.indices) {
            val line = lines[li]
            val lineEnd = lines.getOrNull(li + 1)?.timeMs ?: if (durationMs > line.timeMs) durationMs else line.timeMs
            sb.append("  - text: ").append(yamlQuote(line.text)).append('\n')
            sb.append("    start_ms: ").append(line.timeMs).append('\n')
            sb.append("    end_ms: ").append(lineEnd.coerceAtLeast(line.timeMs)).append('\n')
            if (line.words.isNotEmpty()) {
                sb.append("    words:\n")
                for (wi in line.words.indices) {
                    val w = line.words[wi]
                    val wEnd = line.words.getOrNull(wi + 1)?.startMs ?: lineEnd
                    sb.append("      - text: ").append(yamlQuote(w.text)).append('\n')
                    sb.append("        start_ms: ").append(w.startMs).append('\n')
                    sb.append("        end_ms: ").append(wEnd.coerceAtLeast(w.startMs)).append('\n')
                }
            }
        }
        return sb.toString()
    }

    private fun yamlUnquote(raw: String): String {
        val v = raw.trim()
        if (v.length >= 2 && v.first() == '\'' && v.last() == '\'') {
            return v.substring(1, v.length - 1).replace("''", "'")
        }
        if (v.length >= 2 && v.first() == '"' && v.last() == '"') {
            val inner = v.substring(1, v.length - 1)
            val sb = StringBuilder()
            var i = 0
            while (i < inner.length) {
                val c = inner[i]
                if (c == '\\' && i + 1 < inner.length) {
                    when (inner[i + 1]) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        else -> sb.append(inner[i + 1])
                    }
                    i += 2
                } else {
                    sb.append(c)
                    i++
                }
            }
            return sb.toString()
        }
        return v
    }

    /** Lyricsfile 形式（YAML）を読み、拡張LRC文字列へ変換する（M168）。読めなければ null */
    fun parseLyricsfileToLrc(yamlText: String): String? {
        data class YWord(var text: String = "", var start: Long = -1L, var end: Long = -1L)
        data class YLine(var text: String = "", var start: Long = -1L, var end: Long = -1L, val words: MutableList<YWord> = mutableListOf())
        val out = mutableListOf<YLine>()
        var inLines = false
        var cur: YLine? = null
        var curWord: YWord? = null
        for (rawLine in yamlText.lines()) {
            val line = rawLine.trimEnd()
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val indent = line.length - line.trimStart().length
            if (indent == 0) {
                inLines = trimmed.startsWith("lines:")
                if (!inLines) {
                    cur = null
                    curWord = null
                }
                continue
            }
            if (!inLines) continue
            when {
                trimmed.startsWith("- text:") -> {
                    val value = yamlUnquote(trimmed.removePrefix("- text:"))
                    if (indent >= 6) {
                        val w = YWord(text = value)
                        cur?.words?.add(w)
                        curWord = w
                    } else {
                        val l = YLine(text = value)
                        out.add(l)
                        cur = l
                        curWord = null
                    }
                }
                trimmed.startsWith("start_ms:") -> {
                    val v = trimmed.removePrefix("start_ms:").trim().toLongOrNull() ?: -1L
                    if (indent >= 8) curWord?.start = v else cur?.start = v
                }
                trimmed.startsWith("end_ms:") -> {
                    val v = trimmed.removePrefix("end_ms:").trim().toLongOrNull() ?: -1L
                    if (indent >= 8) curWord?.end = v else cur?.end = v
                }
            }
        }
        val valid = out.filter { it.text.isNotBlank() && it.start >= 0L }
        if (valid.isEmpty()) return null
        val lyricLines = valid.map { yl ->
            val ws = yl.words.filter { it.text.isNotEmpty() && it.start >= 0L }
            // 単語の連結が行テキストと一致しない場合は単語同期を捨てる（仕様の必須条件）
            val useWords = ws.isNotEmpty() && ws.joinToString("") { it.text } == yl.text
            LyricLine(
                timeMs = yl.start,
                text = yl.text,
                words = if (useWords) ws.map { LyricWord(it.text, it.start, if (it.end >= it.start) it.end else it.start) } else emptyList()
            )
        }.sortedBy { it.timeMs }
        return buildEnhancedLrc(lyricLines)
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val v = hex.substring(i * 2, i * 2 + 2).toIntOrNull(16) ?: return null
            out[i] = v.toByte()
        }
        return out
    }

    private fun isLessThanUnsigned(a: ByteArray, b: ByteArray): Boolean {
        val n = minOf(a.size, b.size)
        for (i in 0 until n) {
            val av = a[i].toInt() and 0xFF
            val bv = b[i].toInt() and 0xFF
            if (av != bv) return av < bv
        }
        return a.size < b.size
    }

    /** 手編集した歌詞をキャッシュへ保存する（対訳キャッシュは行対応がずれるので消す） */
    fun saveEditedLyrics(context: Context, title: String, artist: String, album: String, lrcText: String, chorusSubText: String? = null) {
        saveLyricsOverride(context, title, artist, album, lrcText)
        // M669: コーラスのタイミングはサブファイルへ（saveLyricsOverride が古いサブを消した後に書く）
        if (!chorusSubText.isNullOrBlank()) {
            try { File(cacheFile(context, title, artist, album).absolutePath + ".chorus").writeText(chorusSubText, Charsets.UTF_8) } catch (e: Exception) { }
        }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".ja5").delete() } catch (e: Exception) { }
    }

    /** キャッシュ済み（またはインスト指定済み）かどうかだけを軽く判定する（M173 の事前取得用） */
    fun hasLyricsCache(context: Context, title: String, artist: String, album: String): Boolean {
        return try {
            cacheFile(context, title, artist, album).exists() || instrumentalFile(context, title, artist, album).exists()
        } catch (e: Exception) {
            false
        }
    }

    /** インスト曲（歌詞なし）指定を保存するマーカー */
    private fun instrumentalFile(context: Context, title: String, artist: String, album: String): File {
        val dir = File(context.filesDir, "lyrics")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, cacheKey(title, artist, album) + ".inst")
    }

    /** この曲に「歌詞なし（インスト）」指定が付いているか */
    fun isInstrumentalOverride(context: Context, title: String, artist: String, album: String): Boolean =
        instrumentalFile(context, title, artist, album).exists()

    /** 「歌詞なし（インスト）」として適用する。以後、この曲では歌詞を表示しない */
    fun saveInstrumentalOverride(context: Context, title: String, artist: String, album: String) {
        try {
            instrumentalFile(context, title, artist, album).writeText("instrumental", Charsets.UTF_8)
        } catch (e: Exception) {
            // 保存に失敗しても、表示への適用は呼び出し側で行う
        }
    }

    /**
     * スマートフォルダ用: 歌詞の有無・ルビ（括弧読み仮名）の有無・歌詞中の漢字の有無を、
     * 端末内のデータ（同フォルダ .lrc とキャッシュ）だけで判定する。ネットワークには出ない。
     * インスト指定の曲は null（どちらのフォルダにも入れない）。
     * 戻り値: Triple(歌詞あり, ルビあり, 歌詞に漢字あり)
     */
    fun lyricsPresenceForFile(context: Context, filePath: String, title: String, artist: String, album: String): Triple<Boolean, Boolean, Boolean>? {
        if (isInstrumentalOverride(context, title, artist, album)) return null
        var text: String? = null
        if (filePath.isNotEmpty() && !filePath.startsWith("content://")) {
            try {
                val f = File(filePath.substringBeforeLast('.') + ".lrc")
                if (f.exists()) text = f.readText(Charsets.UTF_8)
            } catch (e: Exception) { }
        }
        if (text == null) {
            try {
                val f = cacheFile(context, title, artist, album)
                if (f.exists()) text = f.readText(Charsets.UTF_8)
            } catch (e: Exception) { }
        }
        val t = text ?: return Triple(false, false, false)
        val plain = t.replace(Regex("\\[[^\\]]*\\]"), "").replace(Regex("<[^>]*>"), "")
        val hasRuby = Regex("[（(][ぁ-ゟァ-ヶー・]+[）)]").containsMatchIn(plain)
        val hasKanji = plain.any { it in '\u4E00'..'\u9FFF' }
        return Triple(true, hasRuby, hasKanji)
    }

    /** この曲に歌詞の指定（手動適用した歌詞キャッシュ、または歌詞なし指定）があるか */
    fun hasLyricsOverride(context: Context, title: String, artist: String, album: String): Boolean =
        cacheFile(context, title, artist, album).exists() || isInstrumentalOverride(context, title, artist, album)

    /** 手動で設定した歌詞かどうか（M422の上書き防止マーカーで判定） */
    fun isManualLyrics(context: Context, title: String, artist: String, album: String): Boolean =
        File(cacheFile(context, title, artist, album).absolutePath + ".manual").exists()

    /** 歌詞を外して「歌詞なし」にする。以後、この曲では自動取得も走らない */
    fun removeLyricsToNone(context: Context, title: String, artist: String, album: String) {
        try { cacheFile(context, title, artist, album).delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".manual").delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".ja5").delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".nokrc").delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".krc").delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".chorus").delete() } catch (e: Exception) { }
        saveInstrumentalOverride(context, title, artist, album)
    }

    /** 歌詞の指定をすべて解除して、自動取得に戻す */
    fun clearLyricsOverride(context: Context, title: String, artist: String, album: String) {
        try { cacheFile(context, title, artist, album).delete() } catch (e: Exception) { }
        try { instrumentalFile(context, title, artist, album).delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".manual").delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".ja5").delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".nokrc").delete() } catch (e: Exception) { }
        try { File(cacheFile(context, title, artist, album).absolutePath + ".chorus").delete() } catch (e: Exception) { }
    }

    /** 歌詞キャッシュと付随ファイルをすべて消す（M423: ライブラリ削除に伴う掃除） */
    fun deleteLyricsCacheFiles(context: Context, title: String, artist: String, album: String) {
        val base = cacheFile(context, title, artist, album)
        for (suffix in listOf("", ".krc", ".nokrc", ".ja5", ".miss", ".manual", ".warmbak", ".krc.warmbak", ".chorus")) {
            try { File(base.absolutePath + suffix).delete() } catch (e: Exception) { }
        }
    }

    /** 歌詞の各行を日本語へ翻訳する（日本語を含む行は空文字＝訳なし）。結果はキャッシュする */
    // 冒頭のクレジット行（作詞・作曲など）は人名が誤訳されるので翻訳対象にしない
    // 英語のクレジット表記（M489）: 「Composed by :」「Arranged by 〜」「Lyrics: 〜」など
    private val enCreditRegex = Regex(
        """^(compos(?:ed|er)|arrang(?:ed|er)|produc(?:ed|er)|written|lyrics?|music|vocals?|mastering)\s*(by\b|[:：]|$)""",
        RegexOption.IGNORE_CASE
    )

    // 短いラベル＋コロンのクレジット（M490）: 「歌：VY1」「曲：VY1」のような形。
    // キーワード一致では拾えず、冒頭に残って歌詞として出てしまっていた
    private val labelCreditRegex = Regex("""^(歌唱|作詞|作曲|編曲|演唱|作词|编曲|歌|唄|詞|曲)[：:]""")

    private fun isCreditLine(text: String): Boolean {
        val t = text.trim()
        return LyricEffectsData.creditKeywords.any { t.contains(it) } ||
            enCreditRegex.containsMatchIn(t) || labelCreditRegex.containsMatchIn(t)
    }

    /** 文のまとまり（次の行が小文字で始まる間は同じ文）の行indexグループを返す */
    private fun translationGroups(lines: List<LyricLine>): List<List<Int>> {
        val translatable = lines.map { l ->
            l.text.isNotBlank() && !l.text.any { it in '\u3040'..'\u30FF' } && !isCreditLine(l.text) &&
                !YomiEstimator.isJapaneseKanjiLine(l.text) // M634: 漢字熟語だけの日本語行は翻訳しない
        }
        fun endsSentence(t: String): Boolean {
            val s = t.trim().trimEnd('"', '”', '’', '\'', ')', '）')
            return s.isNotEmpty() && (s.last() == '.' || s.last() == '!' || s.last() == '?' || s.last() == '…')
        }
        val groups = mutableListOf<List<Int>>()
        var curGroup = mutableListOf<Int>()
        for (i in lines.indices) {
            if (!translatable[i]) {
                if (curGroup.isNotEmpty()) { groups.add(curGroup); curGroup = mutableListOf() }
                continue
            }
            if (curGroup.isNotEmpty()) {
                val nextLower = lines[i].text.trim().firstOrNull()?.isLowerCase() == true
                if (endsSentence(lines[curGroup.last()].text) || !nextLower) {
                    groups.add(curGroup); curGroup = mutableListOf()
                }
            }
            curGroup.add(i)
        }
        if (curGroup.isNotEmpty()) groups.add(curGroup)
        return groups
    }

    /**
     * 対訳を返す。訳は文のまとまり単位で作り、既定では先頭の行にだけ付ける。
     * fillChunkLines=true の時は、まとまりの全行に同じ訳を付ける（PV表示用）。
     */
    suspend fun translateToJapanese(
        context: Context,
        title: String,
        artist: String,
        album: String,
        lines: List<LyricLine>,
        fillChunkLines: Boolean = false,
        placeAtGroupEnd: Boolean = false
    ): List<String> {
        val head = translateToJapaneseHead(context, title, artist, album, lines)
        if (!fillChunkLines) {
            if (!placeAtGroupEnd) return head
            // まとまりの訳は末尾の行へ移す（全体歌詞で、文が終わる行の下に訳を出すため）
            val moved = head.toMutableList()
            for (g in translationGroups(lines)) {
                if (g.size > 1) {
                    val t = head.getOrNull(g.first()) ?: ""
                    if (t.isNotEmpty()) {
                        moved[g.first()] = ""
                        moved[g.last()] = t
                    }
                }
            }
            return moved
        }
        val filled = head.toMutableList()
        for (g in translationGroups(lines)) {
            val t = head.getOrNull(g.first()) ?: ""
            if (t.isNotEmpty()) for (i in g) filled[i] = t
        }
        return filled
    }

    private val CREDIT_LINE_WORDS = listOf(
        "詞：", "詞:", "曲：", "曲:", "編曲", "作詞", "作曲", "歌唱", "演唱",
        "制作人", "製作人", "制作：", "製作：", "ボーカル"
    )
    private val CREDIT_LINE_REGEX = Regex("""(?i)^(lyrics|music|composer|arranger|vocal|vocals|written by|produced by|composed by|arranged by|performed by|lyrics by|music by)\b""")

    /** クレジット表記の行か（曲名だけの行・「曲名 - アーティスト」の行・「詞：」「制作人：」などの行） */
    private fun isCreditLine(text: String, title: String, artist: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        val tt = title.trim()
        if (tt.isNotEmpty()) {
            if (t.equals(tt, ignoreCase = true)) return true
            if (t.equals("$tt - ${artist.trim()}", ignoreCase = true)) return true
            if (t.startsWith(tt) && t.drop(tt.length).trimStart().startsWith("-")) return true
        }
        val compact = t.replace(" ", "").replace("　", "")
        if (CREDIT_LINE_WORDS.any { compact.contains(it) }) return true
        return CREDIT_LINE_REGEX.containsMatchIn(t)
    }

    private suspend fun translateToJapaneseHead(
        context: Context,
        title: String,
        artist: String,
        album: String,
        lines: List<LyricLine>
    ): List<String> = withContext(Dispatchers.IO) {
        val cache = File(cacheFile(context, title, artist, album).absolutePath + ".ja5")
        if (cache.exists()) {
            try {
                val cached = cache.readText(Charsets.UTF_8).split("\n")
                if (cached.size == lines.size) {
                    // 全部空のキャッシュは、過去に翻訳が失敗した時の名残かもしれない。
                    // 翻訳できる行がある曲では信用せず、翻訳し直す（M480）
                    if (cached.any { it.isNotEmpty() } || translationGroups(lines).isEmpty()) return@withContext cached
                }
            } catch (e: Exception) {
                // キャッシュが読めなければ翻訳し直す
            }
        }
        if (!NetworkGate.allowAuto(context)) return@withContext MutableList(lines.size) { "" }
        val result = MutableList(lines.size) { "" }
        // 文が次の行へ続く間は、ひとまとまりで翻訳する（まとまりの訳は先頭の行にだけ付ける）
        val groups = translationGroups(lines)
        if (groups.isEmpty()) return@withContext result
        // クレジット表記（曲名だけの行・「詞：」「制作人：」などの行）は翻訳しない（M296）
        val creditIdx = lines.indices.filter { isCreditLine(lines[it].text, title, artist) }.toSet()
        // 翻訳単位 = まとまり（先頭行のindex to スペースでつないだ原文）。クレジット行は単位から除き、訳は実歌詞の先頭行に付ける
        val targets = groups.mapNotNull { g ->
            val real = g.filter { it !in creditIdx }
            if (real.isEmpty()) null else real.first() to real.joinToString(" ") { lines[it].text.trim() }
        }
        var idx = 0
        while (idx < targets.size) {
            val chunk = mutableListOf<Pair<Int, String>>()
            var len = 0
            while (idx < targets.size && len < 1200) {
                val t = targets[idx]
                chunk.add(t)
                len += t.second.length + 1
                idx++
            }
            val joined = chunk.joinToString("\n") { it.second }
            val translated = translateTextGoogle(joined)
            val parts = translated?.split("\n")
            if (parts != null && parts.size == chunk.size) {
                chunk.forEachIndexed { k, (lineIdx, src) ->
                    val tr = parts[k].trim()
                    result[lineIdx] = if (tr == src.trim()) "" else tr
                }
            } else {
                // 数がずれた場合は1単位ずつ翻訳し直す
                for ((lineIdx, text) in chunk) {
                    val one = translateTextGoogle(text)
                    if (one != null) {
                        val tr = one.trim()
                        result[lineIdx] = if (tr == text.trim()) "" else tr
                    }
                }
            }
        }
        // 1行でも訳が取れた時だけキャッシュする。全部空は通信失敗などの可能性が高く、
        // 保存してしまうとその曲が二度と翻訳されなくなる（M480）
        if (result.any { it.isNotEmpty() }) {
            try {
                cache.writeText(result.joinToString("\n"), Charsets.UTF_8)
            } catch (e: Exception) {
                // キャッシュ保存失敗は無視する
            }
        }
        result
    }

    /** 短いテキストを日本語に翻訳する（M486: アーティスト説明文用に公開） */
    fun translatePlainText(text: String): String? = translateTextGoogle(text)

    /** Google翻訳の非公式エンドポイントでテキストを日本語に翻訳する */
    private fun translateTextGoogle(text: String): String? {
        return try {
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=ja&dt=t&q=" +
                URLEncoder.encode(text, "UTF-8")
            val body = httpGetText(url, desktopUa) ?: return null
            val root = org.json.JSONArray(body)
            val segments = root.optJSONArray(0) ?: return null
            val sb = StringBuilder()
            for (i in 0 until segments.length()) {
                sb.append(segments.optJSONArray(i)?.optString(0, "") ?: "")
            }
            sb.toString()
        } catch (e: Exception) {
            null
        }
    }

    /** 取得結果（M386）: lines が null のときは未発見。source は表示用の取得元 */
    class LyricsFetchOutcome(val lines: List<LyricLine>?, val source: String)

    /**
     * 再生中の曲の歌詞取得（M386: MergeScreen の効果から切り出し）。
     * 選曲直後は「前の曲の長さ」が残っていて誤照合の原因になるため、この曲の長さが
     * 確定するまで最大2秒だけ待ってから取得する。
     */
    suspend fun fetchCurrentSongLyrics(
        context: Context,
        player: MusicPlayerManager,
        songUri: String,
        song: AppInfo?
    ): LyricsFetchOutcome {
        var waitedMs = 0
        while (waitedMs < 2000 && !(player.durationSongUri == songUri && player.duration > 0L)) {
            delay(100)
            waitedMs += 100
        }
        val fetchDurationMs = if (player.durationSongUri == songUri) player.duration else 0L
        val result = getSyncedLyrics(
            context = context,
            title = player.currentTitle,
            artist = player.currentArtist,
            album = player.currentAlbum,
            durationMs = fetchDurationMs,
            filePath = song?.filePath
        )
        return LyricsFetchOutcome(result, if (result != null) lastFetchSource else "")
    }
}
