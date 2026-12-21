package ru.bible.synodal.data

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.Charset

data class ParsedBible(
    val books: List<BookEntity>,
    val verses: List<VerseEntity>
)

class Fb2Parser {

    private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
        @Volatile
        var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            val b = super.read()
            if (b != -1) bytesRead++
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = super.read(b, off, len)
            if (count > 0) bytesRead += count
            return count
        }

        override fun skip(n: Long): Long {
            val s = super.skip(n)
            if (s > 0) bytesRead += s
            return s
        }
    }

    private data class RawVerse(
        val bookId: Int,
        val chapter: Int,
        val verse: Int,
        val text: String,
        val isPoetry: Boolean
    )

    private data class SectionFrame(
        val bookIdBefore: Int?,
        val chapterBefore: Int
    )

    private val ENCODING_REGEX = Regex("""encoding\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val CHAPTER_PREFIX_REGEX = Regex(
        """^\s*(?:глава|гл\.?|псалом|пс\.?|песнь|часть|раздел)\s+(\d{1,3})\b\.?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val PURE_NUMBER_REGEX = Regex("""^\s*(\d{1,3})\.?\s*$""")
    private val VERSE_MARKER_TAG_REGEX = Regex("""^\s*\[?(\d{1,3})[\].):]?\s*$""")
    private val LEADING_VERSE_PUNCT_REGEX = Regex(
        """^\s*(?:\[(\d{1,3})\]|(\d{1,3})[.)])\s*([\s\S]+)$"""
    )
    private val LEADING_VERSE_SPACE_REGEX = Regex(
        """^\s*(\d{1,3})[\s\u00A0]+([\s\S]+)$"""
    )
    private val INLINE_TOKEN_REGEX = Regex("""\u0001(\d{1,3})\u0002""")
    private val MULTI_SPACE_REGEX = Regex("""[ \t\r\u00A0]+""")
    private val BOOK_HINT_WORDS = listOf(
        "книга", "послание", "евангелие", "деяния", "откровение", "апокалипсис",
        "бытие", "исход", "левит", "числа", "второзаконие", "навин", "судей",
        "руфь", "царств", "паралипоменон", "ездр", "нееми", "товит", "иудиф",
        "есфир", "иов", "псалтир", "псалтыр", "псалмов", "притч", "екклесиаст",
        "экклесиаст", "песнь песн", "премудрост", "сирах", "исаи", "иереми",
        "плач", "варух", "иезекиил", "даниил", "оси", "иоил", "амос", "авди",
        "ион", "михе", "наум", "аввакум", "софони", "агге", "захари", "малахи",
        "маккавейск", "матфе", "марка", "луки", "иоанна", "иакова", "петра",
        "иуды", "римлянам", "коринфянам", "галатам", "ефесянам", "филиппийцам",
        "колоссянам", "фессалоникийцам", "солунянам", "тимофею", "титу", "филимону",
        "евреям"
    )

    private val MARKER_OPEN = '\u0001'
    private val MARKER_CLOSE = '\u0002'

    fun parse(
        inputStream: InputStream,
        totalBytes: Long,
        onProgress: (percent: Int, currentBook: String, versesParsed: Int) -> Unit
    ): ParsedBible {
        val counting = CountingInputStream(inputStream)
        val buffered = BufferedInputStream(counting, 64 * 1024)
        val charset = detectCharset(buffered)

        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val parser = factory.newPullParser()
        parser.setInput(InputStreamReader(buffered, charset))

        val collected = ArrayList<RawVerse>(36_000)
        val sectionStack = ArrayDeque<SectionFrame>()

        var inBody = false
        var skipBodyDepth = 0
        var inDescription = false
        var inTitle = false
        var inSubtitle = false
        var inPoem = false
        var inNoteLinkDepth = 0
        var inParagraph = false
        var paragraphIsPoetry = false

        var currentBookId: Int? = null
        var currentBookName: String = "Загрузка…"
        var currentChapter: Int = 0
        var currentVerse: Int = 0

        val titleBuf = StringBuilder()
        val subtitleBuf = StringBuilder()
        val paraBuf = StringBuilder()
        val inlineStack = ArrayDeque<StringBuilder>()
        val inlineTagNames = ArrayDeque<String>()

        var lastReportedPercent = -1
        var lastReportedVerses = 0

        fun reportProgress(force: Boolean = false) {
            val pct = if (totalBytes > 0L) {
                ((counting.bytesRead * 98L) / totalBytes).toInt().coerceIn(0, 98)
            } else {
                (collected.size / 370).coerceIn(0, 98)
            }
            if (force || pct > lastReportedPercent || collected.size - lastReportedVerses >= 500) {
                lastReportedPercent = pct
                lastReportedVerses = collected.size
                onProgress(pct, currentBookName, collected.size)
            }
        }

        fun appendVerse(verseNum: Int, rawText: String, isPoetry: Boolean) {
            val bookId = currentBookId ?: return
            if (currentChapter <= 0) currentChapter = 1
            val cleaned = cleanText(rawText)
            if (cleaned.isEmpty() || verseNum <= 0 || verseNum >= 1000) return
            if (cleaned == "*" || cleaned == "***" || cleaned == "—") return
            collected.add(RawVerse(bookId, currentChapter, verseNum, cleaned, isPoetry))
            currentVerse = verseNum
            reportProgress()
        }

        fun handleHeaderText(raw: String, isSubtitle: Boolean) {
            val text = cleanText(raw)
            if (text.isEmpty()) return
            if (BibleBooks.isSectionGroupHeader(text)) return

            val lower = text.lowercase()
            val hasBookHint = BOOK_HINT_WORDS.any { lower.contains(it) } &&
                !lower.startsWith("псалом ")

            if (!isSubtitle && hasBookHint) {
                val book = BibleBooks.findBookByTitle(text)
                if (book != null) {
                    currentBookId = book.id
                    currentBookName = book.name
                    currentChapter = if (book.isSingleChapter) 1 else 0
                    currentVerse = 0
                    reportProgress(force = true)
                    return
                }
            }

            val chNum = extractChapterNumber(text)
            if (chNum != null && currentBookId != null) {
                currentChapter = chNum
                currentVerse = 0
                return
            }

            if (!isSubtitle) {
                val book = BibleBooks.findBookByTitle(text)
                if (book != null) {
                    currentBookId = book.id
                    currentBookName = book.name
                    currentChapter = if (book.isSingleChapter) 1 else 0
                    currentVerse = 0
                    reportProgress(force = true)
                }
            }
        }

        fun processParagraph(rawBuffer: String, isPoetry: Boolean) {
            if (currentBookId == null) return
            val trimmed = rawBuffer.trim()
            if (trimmed.isEmpty()) return

            // Проверяем, содержит ли абзац встроенные маркеры стихов (<sup>/<strong>/<v>)
            val markers = INLINE_TOKEN_REGEX.findAll(trimmed).toList()
            if (markers.isNotEmpty()) {
                val beforeFirst = cleanText(trimmed.substring(0, markers.first().range.first))
                if (beforeFirst.isNotEmpty() && currentVerse > 0 && currentChapter > 0) {
                    appendVerse(currentVerse, beforeFirst, isPoetry)
                }
                for (i in markers.indices) {
                    val m = markers[i]
                    val vNum = m.groupValues[1].toIntOrNull() ?: continue
                    val end = if (i + 1 < markers.size) markers[i + 1].range.first else trimmed.length
                    val body = cleanText(trimmed.substring(m.range.last + 1, end))
                    if (body.isNotEmpty()) {
                        appendVerse(vNum, body, isPoetry)
                    } else {
                        currentVerse = vNum
                    }
                }
                return
            }

            val plain = cleanText(trimmed)
            if (plain.isEmpty()) return

            // Случай: внутри книги строка оказалась названием главы ("Глава 2", "Псалом 22")
            if (plain.length <= 25) {
                val ch = extractChapterNumber(plain)
                if (ch != null && (ch == currentChapter + 1 || currentChapter == 0 || plain.lowercase().contains("глава") || plain.lowercase().contains("псалом"))) {
                    currentChapter = ch
                    currentVerse = 0
                    return
                }
            }

            // Случай: номер стиха с точкой/скобкой: "1. В начале..." или "[1] В начале..."
            val punctMatch = LEADING_VERSE_PUNCT_REGEX.matchEntire(plain)
            if (punctMatch != null) {
                val vNum = (punctMatch.groupValues[1].ifEmpty { punctMatch.groupValues[2] }).toIntOrNull()
                val body = punctMatch.groupValues[3]
                if (vNum != null && vNum in 1..250 && isPlausibleVerseNumber(vNum, currentVerse)) {
                    appendVerse(vNum, body, isPoetry)
                    return
                }
            }

            // Случай: номер стиха через пробел: "1 В начале..."
            val spaceMatch = LEADING_VERSE_SPACE_REGEX.matchEntire(plain)
            if (spaceMatch != null) {
                val vNum = spaceMatch.groupValues[1].toIntOrNull()
                val body = spaceMatch.groupValues[2]
                if (vNum != null && vNum in 1..250 && isPlausibleVerseNumber(vNum, currentVerse)) {
                    appendVerse(vNum, body, isPoetry)
                    return
                }
            }

            // Продолжение предыдущего стиха (например, следующая строка <poem>/<stanza>)
            if (currentVerse > 0 && currentChapter > 0) {
                appendVerse(currentVerse, plain, isPoetry)
            }
        }

        fun appendInlineText(text: String) {
            if (inlineStack.isNotEmpty()) {
                inlineStack.last().append(text)
            } else if (inTitle) {
                titleBuf.append(text)
            } else if (inSubtitle) {
                subtitleBuf.append(text)
            } else if (inParagraph) {
                paraBuf.append(text)
            }
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase() ?: ""
                    when (tag) {
                        "description" -> inDescription = true
                        "body" -> {
                            val nameAttr = parser.getAttributeValue(null, "name")?.lowercase() ?: ""
                            if (nameAttr == "notes" || nameAttr == "comments") {
                                skipBodyDepth++
                            } else {
                                inBody = true
                            }
                        }
                        "section" -> {
                            if (inBody && skipBodyDepth == 0 && !inDescription) {
                                sectionStack.addLast(SectionFrame(currentBookId, currentChapter))
                            }
                        }
                        "title" -> {
                            if (inBody && skipBodyDepth == 0 && !inDescription) {
                                inTitle = true
                                titleBuf.setLength(0)
                            }
                        }
                        "subtitle" -> {
                            if (inBody && skipBodyDepth == 0 && !inDescription) {
                                inSubtitle = true
                                subtitleBuf.setLength(0)
                            }
                        }
                        "poem" -> {
                            if (inBody && skipBodyDepth == 0) inPoem = true
                        }
                        "a" -> {
                            if (inBody && skipBodyDepth == 0) {
                                val typeAttr = parser.getAttributeValue(null, "type")?.lowercase() ?: ""
                                val href = (0 until parser.attributeCount)
                                    .firstOrNull { parser.getAttributeName(it)?.lowercase()?.endsWith("href") == true }
                                    ?.let { parser.getAttributeValue(it) } ?: ""
                                if (typeAttr == "note" || href.startsWith("#n")) {
                                    inNoteLinkDepth++
                                }
                            }
                        }
                        "p" -> {
                            if (inBody && skipBodyDepth == 0 && !inDescription) {
                                if (inTitle) {
                                    if (titleBuf.isNotEmpty()) titleBuf.append(' ')
                                } else if (!inSubtitle) {
                                    inParagraph = true
                                    paragraphIsPoetry = inPoem
                                    paraBuf.setLength(0)
                                    inlineStack.clear()
                                    inlineTagNames.clear()
                                }
                            }
                        }
                        "v" -> {
                            if (inBody && skipBodyDepth == 0 && !inDescription) {
                                if (inParagraph) {
                                    // Встроенный тег <v>1</v> внутри <p>
                                    inlineTagNames.addLast("v")
                                    inlineStack.addLast(StringBuilder())
                                } else {
                                    // Строка стиха внутри <poem>/<stanza>
                                    inParagraph = true
                                    paragraphIsPoetry = true
                                    paraBuf.setLength(0)
                                    inlineStack.clear()
                                    inlineTagNames.clear()
                                }
                            }
                        }
                        "sup", "strong", "emphasis" -> {
                            if (inParagraph && inNoteLinkDepth == 0 && !inTitle && !inSubtitle) {
                                inlineTagNames.addLast(tag)
                                inlineStack.addLast(StringBuilder())
                            }
                        }
                        "empty-line" -> {
                            if (inTitle) titleBuf.append(' ')
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    if (inBody && skipBodyDepth == 0 && !inDescription && inNoteLinkDepth == 0) {
                        val txt = parser.text ?: ""
                        if (txt.isNotEmpty()) appendInlineText(txt)
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase() ?: ""
                    when (tag) {
                        "description" -> inDescription = false
                        "body" -> {
                            if (skipBodyDepth > 0) {
                                skipBodyDepth--
                            } else {
                                inBody = false
                            }
                        }
                        "a" -> {
                            if (inNoteLinkDepth > 0) inNoteLinkDepth--
                        }
                        "title" -> {
                            if (inTitle) {
                                inTitle = false
                                handleHeaderText(titleBuf.toString(), isSubtitle = false)
                                titleBuf.setLength(0)
                            }
                        }
                        "subtitle" -> {
                            if (inSubtitle) {
                                inSubtitle = false
                                handleHeaderText(subtitleBuf.toString(), isSubtitle = true)
                                subtitleBuf.setLength(0)
                            }
                        }
                        "poem" -> inPoem = false
                        "sup", "strong", "emphasis" -> {
                            if (inlineTagNames.isNotEmpty() && inlineTagNames.last() == tag) {
                                inlineTagNames.removeLast()
                                val content = inlineStack.removeLast().toString()
                                val m = VERSE_MARKER_TAG_REGEX.matchEntire(content)
                                val vNum = m?.groupValues?.get(1)?.toIntOrNull()
                                val target = if (inlineStack.isNotEmpty()) inlineStack.last() else paraBuf
                                if (vNum != null && vNum in 1..250 && isPlausibleInlineMarker(vNum, currentVerse, tag)) {
                                    target.append(MARKER_OPEN).append(vNum).append(MARKER_CLOSE).append(' ')
                                } else {
                                    target.append(content)
                                }
                            }
                        }
                        "v" -> {
                            if (inlineTagNames.isNotEmpty() && inlineTagNames.last() == "v") {
                                inlineTagNames.removeLast()
                                val content = inlineStack.removeLast().toString()
                                val m = VERSE_MARKER_TAG_REGEX.matchEntire(content)
                                val vNum = m?.groupValues?.get(1)?.toIntOrNull()
                                val target = if (inlineStack.isNotEmpty()) inlineStack.last() else paraBuf
                                if (vNum != null && vNum in 1..250) {
                                    target.append(MARKER_OPEN).append(vNum).append(MARKER_CLOSE).append(' ')
                                } else {
                                    target.append(content)
                                }
                            } else if (inParagraph) {
                                inParagraph = false
                                processParagraph(paraBuf.toString(), isPoetry = true)
                                paraBuf.setLength(0)
                            }
                        }
                        "p" -> {
                            if (inTitle) {
                                titleBuf.append(' ')
                            } else if (inParagraph) {
                                inParagraph = false
                                // Сбрасываем незакрытые inline-буферы на случай кривого XML
                                while (inlineStack.isNotEmpty()) {
                                    paraBuf.append(inlineStack.removeFirst())
                                }
                                inlineTagNames.clear()
                                processParagraph(paraBuf.toString(), isPoetry = paragraphIsPoetry)
                                paraBuf.setLength(0)
                            }
                        }
                        "section" -> {
                            if (sectionStack.isNotEmpty()) {
                                sectionStack.removeLast()
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }

        // Объединяем многострочные стихи (например <poem>/<stanza>) и сортируем строго по канону
        onProgress(99, "Сохранение в базу…", collected.size)
        val merged = LinkedHashMap<Int, RawVerse>(collected.size)
        for (rv in collected) {
            val key = BibleBooks.makeVerseKey(rv.bookId, rv.chapter, rv.verse)
            val prev = merged[key]
            if (prev == null) {
                merged[key] = rv
            } else {
                val sep = if (rv.isPoetry || prev.isPoetry) "\n" else " "
                merged[key] = prev.copy(
                    text = prev.text + sep + rv.text,
                    isPoetry = prev.isPoetry || rv.isPoetry
                )
            }
        }

        val sortedKeys = merged.keys.sorted()
        val verses = ArrayList<VerseEntity>(sortedKeys.size)
        val bookChapters = HashMap<Int, MutableSet<Int>>()
        val bookVerseCounts = HashMap<Int, Int>()
        val bookFirstKey = HashMap<Int, Int>()

        for ((index, key) in sortedKeys.withIndex()) {
            val rv = merged[key] ?: continue
            verses.add(
                VerseEntity(
                    id = index + 1,
                    verseKey = key,
                    bookId = rv.bookId,
                    chapter = rv.chapter,
                    verse = rv.verse,
                    text = rv.text,
                    searchText = BibleBooks.normalizeForSearch(rv.text),
                    isPoetry = rv.isPoetry
                )
            )
            bookChapters.getOrPut(rv.bookId) { HashSet() }.add(rv.chapter)
            bookVerseCounts[rv.bookId] = (bookVerseCounts[rv.bookId] ?: 0) + 1
            bookFirstKey.putIfAbsent(rv.bookId, key)
        }

        val books = BibleBooks.all.mapNotNull { info ->
            val vCount = bookVerseCounts[info.id] ?: 0
            if (vCount == 0) return@mapNotNull null
            BookEntity(
                id = info.id,
                name = info.name,
                shortName = info.shortName,
                testament = info.testament.code,
                isCanonical = info.isCanonical,
                chapterCount = bookChapters[info.id]?.size ?: 0,
                verseCount = vCount,
                firstVerseKey = bookFirstKey[info.id] ?: BibleBooks.makeVerseKey(info.id, 1, 1)
            )
        }

        onProgress(100, "Готово", verses.size)
        return ParsedBible(books = books, verses = verses)
    }

    private fun isPlausibleVerseNumber(candidate: Int, currentVerse: Int): Boolean {
        if (currentVerse == 0) return candidate in 1..3
        return candidate in currentVerse..(currentVerse + 5) || candidate == 1
    }

    private fun isPlausibleInlineMarker(candidate: Int, currentVerse: Int, tag: String): Boolean {
        if (tag == "sup" || tag == "v") return true
        return isPlausibleVerseNumber(candidate, currentVerse)
    }

    private fun extractChapterNumber(text: String): Int? {
        CHAPTER_PREFIX_REGEX.matchEntire(text)?.let {
            return it.groupValues[1].toIntOrNull()?.takeIf { n -> n in 1..200 }
        }
        PURE_NUMBER_REGEX.matchEntire(text)?.let {
            return it.groupValues[1].toIntOrNull()?.takeIf { n -> n in 1..200 }
        }
        return parseRomanNumeral(text.trim().trimEnd('.'))?.takeIf { it in 1..150 }
    }

    private fun parseRomanNumeral(raw: String): Int? {
        if (raw.isEmpty() || raw.length > 9) return null
        val upper = raw.uppercase()
        if (!upper.all { it in "IVXLCD" }) return null
        val values = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500)
        var total = 0
        var prev = 0
        for (i in upper.length - 1 downTo 0) {
            val v = values[upper[i]] ?: return null
            if (v < prev) total -= v else total += v
            prev = v
        }
        return total.takeIf { it > 0 }
    }

    private fun cleanText(raw: String): String =
        raw.replace(MARKER_OPEN.toString(), "")
            .replace(MARKER_CLOSE.toString(), "")
            .replace('\n', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

    /** Автоопределение кодировки FB2: BOM + заголовок <?xml ... encoding="..."?> (UTF-8 / windows-1251). */
    private fun detectCharset(stream: BufferedInputStream): Charset {
        val header = ByteArray(512)
        stream.mark(header.size)
        val read = stream.read(header)
        stream.reset()
        if (read <= 0) return Charsets.UTF_8

        // Проверка BOM
        if (read >= 3 &&
            header[0] == 0xEF.toByte() &&
            header[1] == 0xBB.toByte() &&
            header[2] == 0xBF.toByte()
        ) {
            return Charsets.UTF_8
        }
        if (read >= 2 && header[0] == 0xFF.toByte() && header[1] == 0xFE.toByte()) {
            return Charsets.UTF_16LE
        }
        if (read >= 2 && header[0] == 0xFE.toByte() && header[1] == 0xFF.toByte()) {
            return Charsets.UTF_16BE
        }

        val asciiHead = String(header, 0, read, Charsets.ISO_8859_1)
        val encName = ENCODING_REGEX.find(asciiHead)?.groupValues?.get(1)?.trim()?.lowercase()
        val resolved = when (encName) {
            null, "", "utf-8", "utf8" -> "UTF-8"
            "windows-1251", "cp1251", "win-1251", "win1251", "x-cp1251" -> "windows-1251"
            "koi8-r", "koi8r" -> "KOI8-R"
            "iso-8859-5" -> "ISO-8859-5"
            "utf-16" -> "UTF-16"
            "utf-16le" -> "UTF-16LE"
            "utf-16be" -> "UTF-16BE"
            else -> encName
        }
        return runCatching { Charset.forName(resolved) }.getOrDefault(Charsets.UTF_8)
    }
}
