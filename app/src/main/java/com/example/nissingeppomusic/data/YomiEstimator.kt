package com.example.nissingeppomusic.data

import com.atilika.kuromoji.ipadic.Tokenizer

/**
 * Kuromoji（IPADIC辞書）で名前の読み仮名を推定する（M405）。
 * 辞書の読みが無いトークンは、かな・英数字だけならそのまま使い、漢字が残る場合は推定失敗（null）にする。
 * トークナイザの初期化（辞書読み込み）は重いので、初回だけ遅延初期化して使い回す
 */
object YomiEstimator {

    @Volatile
    private var tokenizer: Tokenizer? = null

    private fun tokenizer(): Tokenizer {
        tokenizer?.let { return it }
        return synchronized(this) {
            tokenizer ?: Tokenizer().also { tokenizer = it }
        }
    }

    /** 名前の読み仮名を推定する（ひらがな。長音・中点は残す）。推定できなければ null */
    fun estimateYomi(name: String): String? {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return null
        val tokens = try {
            tokenizer().tokenize(cleaned)
        } catch (e: Exception) {
            return null
        }
        if (tokens.isEmpty()) return null
        val sb = StringBuilder()
        for (token in tokens) {
            val reading = token.reading?.takeIf { it.isNotBlank() && it != "*" }
            if (reading != null) {
                sb.append(reading)
            } else {
                val surface = token.surface
                // 読みが無いトークンは、かな・英数字だけならそのまま使う。それ以外（漢字など）があれば推定失敗
                val usable = surface.isNotEmpty() && surface.all {
                    it in 'ぁ'..'ヶ' || it in 'ァ'..'ヶ' || it == 'ー' || it == '・' ||
                        it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9'
                }
                if (!usable) return null
                sb.append(surface)
            }
        }
        var yomi = sb.toString().map { ch -> if (ch in 'ァ'..'ヶ') (ch.code - 0x60).toChar() else ch }.joinToString("")
        yomi = yomi.replace(" ", "").replace("　", "")
        if (yomi.isEmpty()) return null
        // 漢字が残っていたら失敗扱い（中途半端な読みを登録しない）
        if (yomi.any { it in '\u4E00'..'\u9FFF' }) return null
        return yomi
    }

    // M558: 文節分割のキャッシュ（PV表示で毎フレーム呼ばれるため）
    private val segmentCache = object : LinkedHashMap<String, List<String>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>) = size > 256
    }

    /**
     * Kuromojiで文節っぽい塊に分ける（M558）。助詞・助動詞・接尾・記号は前の塊に付け、
     * 接頭詞は次の塊に付ける。失敗したら null（呼び出し側の従来分割に任せる）。
     */
    fun bunsetsuSegments(text: String): List<String>? {
        if (text.isEmpty()) return null
        synchronized(segmentCache) { segmentCache[text]?.let { return it } }
        val tokens = try {
            tokenizer().tokenize(text)
        } catch (e: Exception) {
            return null
        }
        if (tokens.isEmpty()) return null
        val out = mutableListOf<String>()
        var pendingPrefix = ""
        for (token in tokens) {
            val surface = token.surface
            if (surface.isEmpty()) continue
            val pos1 = token.partOfSpeechLevel1 ?: ""
            val pos2 = token.partOfSpeechLevel2 ?: ""
            when {
                pos1 == "接頭詞" -> pendingPrefix += surface
                (pos1 == "助詞" || pos1 == "助動詞" || pos1 == "記号" || pos2 == "接尾") && out.isNotEmpty() && pendingPrefix.isEmpty() ->
                    out[out.lastIndex] = out.last() + surface
                else -> {
                    out.add(pendingPrefix + surface)
                    pendingPrefix = ""
                }
            }
        }
        if (pendingPrefix.isNotEmpty()) {
            if (out.isNotEmpty()) out[out.lastIndex] = out.last() + pendingPrefix else out.add(pendingPrefix)
        }
        if (out.isEmpty() || out.joinToString("") != text) return null
        synchronized(segmentCache) { segmentCache[text] = out }
        return out
    }

    // M559: 塊の品詞の強さキャッシュ
    private val strengthCache = object : LinkedHashMap<String, Int>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int>) = size > 512
    }

    /**
     * 塊（文節）の品詞の強さ（M559）。2=名詞・動詞・形容詞・副詞が頭（大きく派手に）、
     * 0=助詞・助動詞・記号だけ（控えめに）、1=それ以外。
     */
    fun chunkStrength(chunk: String): Int {
        if (chunk.isEmpty()) return 1
        synchronized(strengthCache) { strengthCache[chunk]?.let { return it } }
        val tokens = try {
            tokenizer().tokenize(chunk)
        } catch (e: Exception) {
            return 1
        }
        var result = 1
        val head = tokens.firstOrNull { (it.partOfSpeechLevel1 ?: "") !in listOf("接頭詞", "記号") }
        if (head != null) {
            result = when (head.partOfSpeechLevel1) {
                "名詞", "動詞", "形容詞", "副詞" -> 2
                "助詞", "助動詞" -> 0
                else -> 1
            }
        } else if (tokens.isNotEmpty()) {
            result = 0
        }
        synchronized(strengthCache) { strengthCache[chunk] = result }
        return result
    }
}
