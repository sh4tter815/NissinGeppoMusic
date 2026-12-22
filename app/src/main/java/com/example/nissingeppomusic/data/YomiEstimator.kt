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
    // M634: 漢字だけの行が日本語の熟語として読めるか（読めれば翻訳不要）
    fun isJapaneseKanjiLine(text: String): Boolean {
        val s = text.replace(" ", "").replace("　", "").trim()
        if (s.isEmpty() || !s.all { it in '\u4E00'..'\u9FFF' }) return false
        val tokens = try { tokenizer().tokenize(s) } catch (e: Exception) { return false }
        // M656: 空白入り住所等も日本語判定。読みのある熟語が2つ以上あれば日本語
        return tokens.isNotEmpty() && tokens.all { it.reading != null } &&
            tokens.count { it.surface.length >= 2 } >= 2
    }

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
        // M598: 意図的なスペースは意味の区切り。形態素解析より優先し、スペースをまたぐ塊を作らない
        if (text.any { it == ' ' || it == '\u3000' }) {
            val parts = mutableListOf<String>()
            var cur = StringBuilder()
            for (ch in text) {
                cur.append(ch)
                if (ch == ' ' || ch == '\u3000') {
                    parts.add(cur.toString())
                    cur = StringBuilder()
                }
            }
            if (cur.isNotEmpty()) parts.add(cur.toString())
            val out = mutableListOf<String>()
            for (part in parts) {
                val core = part.trimEnd(' ', '\u3000')
                val trail = part.substring(core.length)
                if (core.isEmpty()) {
                    if (out.isNotEmpty()) out[out.lastIndex] = out.last() + part else out.add(part)
                } else {
                    val segs = bunsetsuSegments(core)
                    if (segs == null) out.add(part) else {
                        out.addAll(segs)
                        if (trail.isNotEmpty()) out[out.lastIndex] = out.last() + trail
                    }
                }
            }
            if (out.isEmpty() || out.joinToString("") != text) return null
            synchronized(segmentCache) { segmentCache[text] = out }
            return out
        }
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

    // M560: ふりがな用セグメントのキャッシュ
    private val rubyCache = object : LinkedHashMap<String, List<Triple<Int, Int, String>>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Triple<Int, Int, String>>>) = size > 256
    }

    /**
     * ふりがなを振る範囲（開始index, 終了index排他, 読みひらがな）のリスト（M560）。
     * 漢字を含むトークンだけ対象にし、送り仮名（表層と読みの共通する前後の仮名）は範囲から外す。
     */
    // M561: ユーザーが修正した読み（表層→読み）。表示側が起動時に読み込んで入れる
    @Volatile
    var rubyOverrides: Map<String, String> = emptyMap()

    fun applyRubyOverrides(map: Map<String, String>) {
        rubyOverrides = map
        synchronized(rubyCache) { rubyCache.clear() }
    }

    // M565: 上書きキー。前後の文字を含む文脈キーで、同じ漢字の読み違い（已己巳己など）を分けられる
    fun rubyOverrideKey(text: String, start: Int, end: Int): String {
        val prev = if (start > 0) text[start - 1].toString() else "^"
        val next = if (end < text.length) text[end].toString() else "$"
        return prev + "|" + text.substring(start, end) + "|" + next
    }

    // M569: 熟字訓・特別な読みの辞書（形態素解析が苦手なもの）。ユーザーの修正が優先
    private val specialReadings = mapOf(
        "唐揚げ" to "からあげ", "梅雨" to "つゆ", "台詞" to "せりふ", "祝詞" to "のりと", "探し物" to "さがしもの", "捜し物" to "さがしもの", "忘れ物" to "わすれもの", "落とし物" to "おとしもの", "拾い物" to "ひろいもの", "買い物" to "かいもの", "食べ物" to "たべもの", "飲み物" to "のみもの", "着物" to "きもの", "履物" to "はきもの", "魔物" to "まもの", "化け物" to "ばけもの", "贈り物" to "おくりもの", "宝物" to "たからもの", "置物" to "おきもの", "編み物" to "あみもの", "縫い物" to "ぬいもの", "洗い物" to "あらいもの", "干し物" to "ほしもの", "出し物" to "だしもの", "あの娘" to "あのこ", "その娘" to "そのこ", "この娘" to "このこ", "どの娘" to "どのこ", "娘さん" to "むすめさん", "お嬢さん" to "おじょうさん", "嬢ちゃん" to "じょうちゃん", "取り憑く" to "とりつく", "取憑く" to "とりつく", "憑く" to "つく", "憑依" to "ひょうい", "憑き物" to "つきもの", "仄暗い" to "ほのぐらい", "仄か" to "ほのか", "仄明かり" to "ほのあかり", "仄白い" to "ほのじろい", "仄赤い" to "ほのあかい", "仄めく" to "ほのめく", "憂鬱" to "ゆううつ", "躊躇" to "ためらい", "躊躇い" to "ためらい", "彷徨う" to "さまよう", "彷徨" to "さまよい", "躑躅" to "つつじ", "菖蒲" to "あやめ", "杜若" to "かきつばた", "撫子" to "なでしこ", "勿忘草" to "わすれなぐさ", "秋桜" to "こすもす", "彼岸花" to "ひがんばな", "曼珠沙華" to "まんじゅしゃげ", "曼荼羅" to "まんだら", "菩薩" to "ぼさつ", "阿修羅" to "あしゅら", "夜叉" to "やしゃ", "羅刹" to "らせつ", "餓鬼" to "がき", "閻魔" to "えんま", "地蔵" to "じぞう", "観音" to "かんのん", "如来" to "にょらい", "釈迦" to "しゃか", "弥勒" to "みろく", "文殊" to "もんじゅ", "普賢" to "ふげん", "毘沙門天" to "びしゃもんてん", "弁財天" to "べんざいてん", "大黒天" to "だいこくてん", "恵比寿" to "えびす", "布袋" to "ほてい", "髑髏" to "どくろ", "骸骨" to "がいこつ", "脊髄" to "せきずい", "骨髄" to "こつずい", "血潮" to "ちしお", "血飛沫" to "ちしぶき", "霹靂" to "へきれき", "稲妻" to "いなずま", "疾風" to "はやて", "竜巻" to "たつまき", "旋風" to "つむじかぜ", "木枯らし" to "こがらし", "微風" to "そよかぜ", "嚔" to "くしゃみ", "嚏" to "くしゃみ", "神楽" to "かぐら", "巫女" to "みこ", "御神輿" to "おみこし", "祭囃子" to "まつりばやし", "囃子" to "はやし", "言葉" to "ことば", "物語" to "ものがたり", "昔話" to "むかしばなし", "御伽噺" to "おとぎばなし", "嘘吐き" to "うそつき", "噂話" to "うわさばなし", "亡骸" to "なきがら", "屍" to "しかばね", "黄泉" to "よみ", "常世" to "とこよ", "彼方" to "かなた", "彼奴" to "あいつ", "此奴" to "こいつ", "其奴" to "そいつ", "明日" to "あした",
        "昨日" to "きのう", "一人" to "ひとり", "二人" to "ふたり",
        "時計" to "とけい", "眼鏡" to "めがね", "景色" to "けしき", "団扇" to "うちわ",
        "扇子" to "せんす", "土産" to "みやげ", "迷子" to "まいご", "博士" to "はかせ",
        "浴衣" to "ゆかた", "雪崩" to "なだれ", "吹雪" to "ふぶき", "海老" to "えび",
        "雲雀" to "ひばり", "啄木鳥" to "きつつき", "山葵" to "わさび", "葡萄" to "ぶどう",
        "蜜柑" to "みかん", "林檎" to "りんご", "西瓜" to "すいか", "南瓜" to "かぼちゃ",
        "胡瓜" to "きゅうり", "茄子" to "なす", "桔梗" to "ききょう", "紫陽花" to "あじさい",
        "向日葵" to "ひまわり", "蒲公英" to "たんぽぽ", "薔薇" to "ばら", "風邪" to "かぜ",
        "欠伸" to "あくび", "欠片" to "かけら", "部屋" to "へや", "上手" to "うまい",
        "下手" to "へた", "下手くそ" to "へたくそ", "今朝" to "けさ", "今夜" to "こんや",
        "今年" to "ことし", "去年" to "きょねん", "一昨日" to "おととい", "明後日" to "あさって",
        "何故" to "なぜ", "何処" to "どこ", "何時" to "いつ", "貴方" to "あなた", "彼女" to "かのじょ", "雷" to "かみなり"
    )

    // M657: 日本語・中国語まざり曲向けに、行単位でなく漢字の塊単位で拼音／ふりがなを分ける。
    // 簡体字特有の字（日本語の漢字と字形が違うものだけ）
    private val simplifiedOnly = "这爱们时个对开关现进远运还过谢请让认识说话语读谁么没为与万东车马龙见长门问间闻阳阴队阶际陆陈随难离岛广应庆欢乐风云电书听买卖妈".toSet()

    // 中国語の決まり文句（日本語として読むと誤るものだけ。中国・北京など日本語でも普通の語は入れない）
    private val chinesePhrases = listOf("你好", "谢谢", "謝謝", "对不起", "没关系", "我爱你", "我想你", "早上好", "晚安", "再见", "好好大家", "大家好", "再見", "多少錢", "多少钱", "小姐")

    /** 漢字の塊が日本語の熟語として読めるか */
    private fun isJapaneseKanjiChunk(chunk: String): Boolean {
        if (chunk.length == 1) return true // 1文字は日本語読みを優先（簡体字・決まり文句は呼び出し側で先に判定）
        val tokens = try { tokenizer().tokenize(chunk) } catch (e: Exception) { return false }
        return tokens.isNotEmpty() && tokens.all { !it.reading.isNullOrBlank() && it.reading != "*" } &&
            tokens.any { it.surface.length >= 2 }
    }

    /**
     * 中国語と判定した漢字の塊だけに拼音（声調記号付き）を付ける（M635→M657で塊単位化）。
     * 判定: 簡体字特有の字を含む／中国語の決まり文句を含む／（仮名の無い行で）日本語熟語として読めない。
     * 仮名のある行では未知語の日本語（固有名詞など）を誤って拼音にしないよう、簡体字・決まり文句のときだけ拼音にする。
     */
    private fun pinyinSegments(text: String): List<Triple<Int, Int, String>> {
        val lineHasKana = text.any { it in '\u3040'..'\u30FF' }
        // 漢字の連続（塊）を集める。々は日本語の印なので塊に入れない
        val chunks = mutableListOf<Pair<Int, Int>>()
        var i = 0
        while (i < text.length) {
            if (text[i] in '\u4E00'..'\u9FFF') {
                var j = i
                while (j < text.length && text[j] in '\u4E00'..'\u9FFF') j++
                chunks.add(i to j)
                i = j
            } else i++
        }
        val chineseRanges = chunks.filter { (a, b) ->
            val chunk = text.substring(a, b)
            // M660: 円・年月日など日本語の単位を含む塊は日本語（万は簡体字扱いだが一万三千円は日本語）
            !chunk.any { it in "円年月日時分秒歳才" } && (chunk.any { it in simplifiedOnly } ||
                chinesePhrases.any { chunk.contains(it) } ||
                (!lineHasKana && chunk.length >= 2 && !isJapaneseKanjiChunk(chunk)))
        }
        if (chineseRanges.isEmpty()) return emptyList()
        val fmt = net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat().apply {
            toneType = net.sourceforge.pinyin4j.format.HanyuPinyinToneType.WITH_TONE_MARK
            vCharType = net.sourceforge.pinyin4j.format.HanyuPinyinVCharType.WITH_U_UNICODE
            caseType = net.sourceforge.pinyin4j.format.HanyuPinyinCaseType.LOWERCASE
        }
        val out = mutableListOf<Triple<Int, Int, String>>()
        for ((a, b) in chineseRanges) {
            for (k in a until b) {
                val py = try {
                    net.sourceforge.pinyin4j.PinyinHelper.toHanyuPinyinStringArray(text[k], fmt)?.firstOrNull()
                } catch (e: Exception) { null }
                if (!py.isNullOrBlank()) out.add(Triple(k, k + 1, py))
            }
        }
        return out
    }

    fun rubySegments(text: String): List<Triple<Int, Int, String>> {
        if (text.none { it in '\u4E00'..'\u9FFF' || it == '々' }) return emptyList()
        // M657: 中国語の塊は拼音、それ以外はふりがな。同じ行に混ざっても両方出す
        val pinyin = pinyinSegments(text)
        if (pinyin.isEmpty()) return furiganaSegments(text, null)
        val mask = BooleanArray(text.length)
        for (seg in pinyin) for (k in seg.first until seg.second) if (k in mask.indices) mask[k] = true
        return (pinyin + furiganaSegments(text, mask)).sortedBy { it.first }
    }

    /** ふりがな本体（M560〜）。exclude の範囲（拼音の塊）には付けない */
    private fun furiganaSegments(text: String, exclude: BooleanArray?): List<Triple<Int, Int, String>> {
        if (exclude == null) synchronized(rubyCache) { rubyCache[text]?.let { return it } }
        val tokens = try {
            tokenizer().tokenize(text)
        } catch (e: Exception) {
            return emptyList()
        }
        if (tokens.joinToString("") { it.surface } != text) return emptyList()
        fun toHira(s: String) = s.map { ch -> if (ch in 'ァ'..'ヶ') (ch.code - 0x60).toChar() else ch }.joinToString("")
        val out = mutableListOf<Triple<Int, Int, String>>()
        val dictCovered = exclude?.copyOf() ?: BooleanArray(text.length)
        for ((word, reading) in specialReadings.entries.sortedByDescending { it.key.length }) {
            var idx = text.indexOf(word)
            while (idx >= 0) {
                val end = idx + word.length
                if ((idx until end).none { dictCovered[it] }) {
                    for (i in idx until end) dictCovered[i] = true
                    var wStart = idx
                    var wEnd = end
                    var r = reading
                    // M582: あの娘（こ）のように先頭の仮名もルビ範囲から外す
                    while (wStart < wEnd && r.isNotEmpty() && text[wStart] == r.first()) {
                        wStart++; r = r.drop(1)
                    }
                    while (wEnd > wStart && r.isNotEmpty() && text[wEnd - 1] == r.last()) {
                        wEnd--; r = r.dropLast(1)
                    }
                    val key = rubyOverrideKey(text, wStart, wEnd)
                    val dictOverride = rubyOverrides[key] ?: rubyOverrides[word]
                    if (dictOverride != null) {
                        out.add(Triple(wStart, wEnd, dictOverride))
                    } else {
                        // M582: 探し物（さがしもの）も探（さが）し物（もの）に分ける
                        val surfacePart = text.substring(wStart, wEnd)
                        val runs = mutableListOf<Pair<Int, Int>>()
                        var ri = 0
                        while (ri < surfacePart.length) {
                            if (surfacePart[ri] in '\u4E00'..'\u9FFF' || surfacePart[ri] == '々') {
                                var rj = ri
                                while (rj < surfacePart.length && (surfacePart[rj] in '\u4E00'..'\u9FFF' || surfacePart[rj] == '々')) rj++
                                runs.add(ri to rj)
                                ri = rj
                            } else ri++
                        }
                        var splitOk = runs.size >= 2
                        val pieces = mutableListOf<Triple<Int, Int, String>>()
                        var rPos = 0
                        if (splitOk) {
                            for ((idx2, run) in runs.withIndex()) {
                                if (idx2 == runs.lastIndex) {
                                    val rest = r.substring(rPos)
                                    if (rest.isEmpty()) { splitOk = false; break }
                                    pieces.add(Triple(wStart + run.first, wStart + run.second, rest))
                                } else {
                                    val kanaBetween = toHira(surfacePart.substring(run.second, runs[idx2 + 1].first))
                                    val found = r.indexOf(kanaBetween, rPos)
                                    if (found <= rPos) { splitOk = false; break }
                                    pieces.add(Triple(wStart + run.first, wStart + run.second, r.substring(rPos, found)))
                                    rPos = found + kanaBetween.length
                                }
                            }
                        }
                        if (splitOk && pieces.size == runs.size) out.addAll(pieces)
                        else out.add(Triple(wStart, wEnd, r))
                    }
                }
                idx = text.indexOf(word, idx + 1)
            }
        }
        var pos = 0
        for (token in tokens) {
            val surface = token.surface
            val start = pos
            pos += surface.length
            if ((start until pos).any { it in dictCovered.indices && dictCovered[it] }) continue
            if (surface.none { it in '\u4E00'..'\u9FFF' || it == '々' }) continue
            val readingRaw = token.reading?.takeIf { it.isNotBlank() && it != "*" }
            if (readingRaw == null) {
                // M565: 読みが無い未知語は、漢字1文字ずつ引き直してルビを付ける
                for (ci in surface.indices) {
                    val ch = surface[ci]
                    if (ch !in '\u4E00'..'\u9FFF' && ch != '々') continue
                    val single = try {
                        tokenizer().tokenize(ch.toString()).firstOrNull()?.reading
                            ?.takeIf { it.isNotBlank() && it != "*" }
                    } catch (e: Exception) {
                        null
                    } ?: continue
                    val s = start + ci
                    val key = rubyOverrideKey(text, s, s + 1)
                    out.add(Triple(s, s + 1, rubyOverrides[key] ?: rubyOverrides[ch.toString()] ?: toHira(single)))
                }
                continue
            }
            var reading = toHira(readingRaw)
            var s0 = 0
            var s1 = surface.length
            // 先頭の共通仮名を外す
            while (s0 < s1 && reading.isNotEmpty() && toHira(surface[s0].toString()) == reading[0].toString()) {
                s0++; reading = reading.drop(1)
            }
            // 末尾の共通仮名（送り仮名）を外す
            // M580: カタカナ部分（段ボール等）も送り仮名と同じくルビ範囲から外す
            while (s1 > s0 && reading.isNotEmpty() && toHira(surface[s1 - 1].toString()) == reading.last().toString()) {
                s1--; reading = reading.dropLast(1)
            }
            if (reading.isEmpty() || s1 <= s0) continue
            if (surface.substring(s0, s1).none { it in '\u4E00'..'\u9FFF' || it == '々' }) continue
            val surfacePart = surface.substring(s0, s1)
            val ctxKey = rubyOverrideKey(text, start + s0, start + s1)
            val override = rubyOverrides[ctxKey] ?: rubyOverrides[surfacePart]
            if (override != null) {
                out.add(Triple(start + s0, start + s1, override))
            } else {
                // M580: 当て字（あてじ）のように漢字の間に仮名がある語は、仮名で割って
                // 当（あ）て字（じ）の形に分ける
                val runs = mutableListOf<Pair<Int, Int>>() // surfacePart内の漢字ラン
                var ri = 0
                while (ri < surfacePart.length) {
                    if (surfacePart[ri] in '\u4E00'..'\u9FFF' || surfacePart[ri] == '々') {
                        var rj = ri
                        while (rj < surfacePart.length && (surfacePart[rj] in '\u4E00'..'\u9FFF' || surfacePart[rj] == '々')) rj++
                        runs.add(ri to rj)
                        ri = rj
                    } else ri++
                }
                var splitOk = runs.size >= 2
                val pieces = mutableListOf<Triple<Int, Int, String>>()
                var rPos = 0
                if (splitOk) {
                    for ((idx, run) in runs.withIndex()) {
                        if (idx == runs.lastIndex) {
                            val rest = reading.substring(rPos)
                            if (rest.isEmpty()) { splitOk = false; break }
                            pieces.add(Triple(start + s0 + run.first, start + s0 + run.second, rest))
                        } else {
                            val kanaBetween = toHira(surfacePart.substring(run.second, runs[idx + 1].first))
                            val found = reading.indexOf(kanaBetween, rPos)
                            if (found <= rPos) { splitOk = false; break }
                            pieces.add(Triple(start + s0 + run.first, start + s0 + run.second, reading.substring(rPos, found)))
                            rPos = found + kanaBetween.length
                        }
                    }
                }
                if (splitOk && pieces.size == runs.size) out.addAll(pieces)
                else out.add(Triple(start + s0, start + s1, reading))
            }
        }
        // M565: どのセグメントにも入らなかった漢字（已など）も、1文字ずつ引き直して付ける
        val covered = exclude?.copyOf() ?: BooleanArray(text.length)
        for (seg in out) for (i in seg.first until seg.second) if (i in covered.indices) covered[i] = true
        for (i in text.indices) {
            val ch = text[i]
            if (covered[i] || (ch !in '\u4E00'..'\u9FFF' && ch != '々')) continue
            val single = try {
                tokenizer().tokenize(ch.toString()).firstOrNull()?.reading
                    ?.takeIf { it.isNotBlank() && it != "*" }
            } catch (e: Exception) {
                null
            }
            val key = rubyOverrideKey(text, i, i + 1)
            // 読みが引けなくてもセグメントには入れる（長押し修正で自分で付けられるように）
            val reading = rubyOverrides[key] ?: rubyOverrides[ch.toString()] ?: single?.let { toHira(it) } ?: ""
            out.add(Triple(i, i + 1, reading))
        }
        // M569: 角は単体（次が漢字でない）なら「かど」
        for (i in out.indices) {
            val seg = out[i]
            if (text.substring(seg.first, seg.second) == "角" && seg.third == "かく") {
                val next = text.getOrNull(seg.second)
                val prev = text.getOrNull(seg.first - 1)
                val nextKanji = next != null && (next in '\u4E00'..'\u9FFF' || next == '々')
                val prevKanji = prev != null && (prev in '\u4E00'..'\u9FFF' || prev == '々')
                if (!nextKanji && !prevKanji) {
                    val key = rubyOverrideKey(text, seg.first, seg.second)
                    if (rubyOverrides[key] == null && rubyOverrides["角"] == null) {
                        out[i] = Triple(seg.first, seg.second, "かど")
                    }
                }
            }
        }
        out.sortBy { it.first }
        if (exclude == null) synchronized(rubyCache) { rubyCache[text] = out }
        return out
    }
}
