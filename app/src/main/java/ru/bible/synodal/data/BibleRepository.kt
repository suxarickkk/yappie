package ru.bible.synodal.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed interface InitResult {
    data object Ready : InitResult
    data object MissingBibleAsset : InitResult
    data class Error(val message: String) : InitResult
}

data class SearchResponse(
    val directReference: ParsedReference? = null,
    val directPreviewVerse: VerseEntity? = null,
    val results: List<VerseEntity> = emptyList()
)

class BibleRepository(private val context: Context) {

    companion object {
        private const val PARSER_PREFS = "bible_parser_meta"
        private const val KEY_PARSER_VERSION = "parser_version"
        private const val KEY_IMPORTED_MANUALLY = "imported_manually"
        private const val CURRENT_PARSER_VERSION = 3
    }

    private val database = BibleDatabase.getInstance(context)
    private val dao = database.bibleDao()
    private val crossRefDb = CrossRefDatabase(context)
    private val parser = Fb2Parser()
    val preferences = UserPreferences(context)

    val booksFlow: Flow<List<BookEntity>> = dao.getAllBooksFlow()
    val bookmarksFlow: Flow<List<BookmarkWithVerse>> = dao.getAllBookmarksFlow()
    val bookmarkKeysFlow: Flow<Set<Int>> = dao.getBookmarkKeysFlow().map { it.toSet() }
    val notesFlow: Flow<List<NoteWithVerse>> = dao.getAllNotesFlow()
    val noteKeysFlow: Flow<Set<Int>> = dao.getNoteKeysFlow().map { it.toSet() }
    val historyFlow: Flow<List<HistoryWithVerse>> = dao.getAllHistoryFlow()

    suspend fun getCrossRefStatus(): CrossRefStatus = withContext(Dispatchers.IO) {
        crossRefDb.getStatus()
    }

    suspend fun getCrossRefCounts(): Map<Int, Int> = withContext(Dispatchers.IO) {
        crossRefDb.getCountsSnapshot()
    }

    suspend fun ensureInitialized(
        onProgress: (percent: Int, bookName: String, versesCount: Int) -> Unit
    ): InitResult = withContext(Dispatchers.IO) {
        runCatching {
            crossRefDb.ensureOpen()
            val metaPrefs = context.getSharedPreferences(PARSER_PREFS, Context.MODE_PRIVATE)
            val savedVersion = metaPrefs.getInt(KEY_PARSER_VERSION, 1)
            val importedManually = metaPrefs.getBoolean(KEY_IMPORTED_MANUALLY, false)
            val assetList = context.assets.list("")?.toSet() ?: emptySet()
            val hasBundledAsset = "bible.fb2" in assetList
            val needReparseBundled = hasBundledAsset && !importedManually && savedVersion < CURRENT_PARSER_VERSION

            if (!needReparseBundled && dao.getVerseCount() > 0 && dao.getBookCount() > 0) {
                return@withContext InitResult.Ready
            }

            if (!hasBundledAsset) {
                if (dao.getVerseCount() > 0 && dao.getBookCount() > 0) {
                    return@withContext InitResult.Ready
                }
                return@withContext InitResult.MissingBibleAsset
            }

            val totalBytes = runCatching {
                context.assets.openFd("bible.fb2").use { it.length }
            }.getOrDefault(-1L)

            val parsed = context.assets.open("bible.fb2").use { stream ->
                parser.parse(stream, totalBytes, onProgress)
            }

            if (parsed.verses.isEmpty()) {
                return@withContext InitResult.Error(
                    "Не удалось найти стихи в файле bible.fb2. Проверьте, что это корректный FB2."
                )
            }

            dao.replaceBibleContent(parsed.books, parsed.verses)
            metaPrefs.edit()
                .putInt(KEY_PARSER_VERSION, CURRENT_PARSER_VERSION)
                .putBoolean(KEY_IMPORTED_MANUALLY, false)
                .apply()
            InitResult.Ready
        }.getOrElse { e ->
            InitResult.Error(e.message ?: "Ошибка инициализации базы данных")
        }
    }

    suspend fun importFb2FromUri(
        uri: Uri,
        onProgress: (percent: Int, bookName: String, versesCount: Int) -> Unit
    ): InitResult = withContext(Dispatchers.IO) {
        runCatching {
            val size = queryUriSize(uri)
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext InitResult.Error("Не удалось открыть выбранный файл")

            val parsed = input.use { stream ->
                parser.parse(stream, size, onProgress)
            }
            if (parsed.verses.isEmpty()) {
                return@withContext InitResult.Error(
                    "В выбранном файле не удалось распознать стихи Библии."
                )
            }

            dao.replaceBibleContent(parsed.books, parsed.verses)
            context.getSharedPreferences(PARSER_PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_PARSER_VERSION, CURRENT_PARSER_VERSION)
                .putBoolean(KEY_IMPORTED_MANUALLY, true)
                .apply()
            crossRefDb.ensureOpen()
            InitResult.Ready
        }.getOrElse { e ->
            InitResult.Error("Ошибка импорта FB2: ${e.message ?: "неизвестный сбой"}")
        }
    }

    private fun queryUriSize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    suspend fun loadAllVerses(): List<VerseEntity> = withContext(Dispatchers.IO) {
        dao.getAllVerses()
    }

    suspend fun loadAllBooks(): List<BookEntity> = withContext(Dispatchers.IO) {
        dao.getAllBooks()
    }

    suspend fun getVerseByKey(verseKey: Int): VerseEntity? = withContext(Dispatchers.IO) {
        dao.getVerseByKey(verseKey)
    }

    suspend fun getVersesByKeys(keys: List<Int>): Map<Int, VerseEntity> = withContext(Dispatchers.IO) {
        if (keys.isEmpty()) return@withContext emptyMap()
        val result = HashMap<Int, VerseEntity>(keys.size)
        keys.distinct().chunked(500).forEach { chunk ->
            dao.getVersesByKeys(chunk).forEach { v ->
                result[v.verseKey] = v
            }
        }
        result
    }

    suspend fun getChaptersForBook(bookId: Int): List<Int> = withContext(Dispatchers.IO) {
        dao.getChaptersForBook(bookId)
    }

    suspend fun getVerseNumbersForChapter(bookId: Int, chapter: Int): List<Int> =
        withContext(Dispatchers.IO) {
            dao.getVerseNumbersForChapter(bookId, chapter)
        }

    suspend fun getCrossRefsForVerse(verseKey: Int, limit: Int = 100): List<CrossRefItem> =
        withContext(Dispatchers.IO) {
            val edges = crossRefDb.getRefsForVerse(verseKey, limit)
            if (edges.isEmpty()) return@withContext emptyList()
            val targetKeys = edges.map { it.toKey }
            val previews = getVersesByKeys(targetKeys)
            edges.map { edge ->
                val v = previews[edge.toKey]
                val preview = v?.text?.replace('\n', ' ')?.let {
                    if (it.length > 130) it.take(127) + "…" else it
                } ?: "Текст стиха отсутствует в текущем файле FB2"
                CrossRefItem(
                    targetKey = edge.toKey,
                    weight = edge.weight,
                    reference = BibleBooks.formatRef(edge.toKey, short = true),
                    preview = preview
                )
            }
        }

    suspend fun loadArcGraphData(verses: List<VerseEntity>): ArcGraphData =
        withContext(Dispatchers.IO) {
            val (fromArr, toArr, wArr) = crossRefDb.loadEdgesCompact()
            val status = crossRefDb.getStatus()

            val bookStartX = FloatArray(78)
            val bookEndX = FloatArray(78)
            val keyToNormX = HashMap<Int, Float>(verses.size.coerceAtLeast(16))

            if (verses.isNotEmpty()) {
                val total = verses.size.toFloat()
                val bookFirstIdx = IntArray(78) { -1 }
                val bookLastIdx = IntArray(78) { -1 }
                for (i in verses.indices) {
                    val v = verses[i]
                    val normX = (i + 0.5f) / total
                    keyToNormX[v.verseKey] = normX
                    if (v.bookId in 1..77) {
                        if (bookFirstIdx[v.bookId] == -1) bookFirstIdx[v.bookId] = i
                        bookLastIdx[v.bookId] = i
                    }
                }
                for (b in 1..77) {
                    if (bookFirstIdx[b] != -1) {
                        bookStartX[b] = bookFirstIdx[b] / total
                        bookEndX[b] = (bookLastIdx[b] + 1) / total
                    } else {
                        val fallbackStart = (b - 1) / 77f
                        bookStartX[b] = fallbackStart
                        bookEndX[b] = b / 77f
                    }
                }
            } else {
                for (b in 1..77) {
                    bookStartX[b] = (b - 1) / 77f
                    bookEndX[b] = b / 77f
                }
            }

            var maxW = 1
            for (w in wArr) {
                if (w > maxW) maxW = w
            }

            ArcGraphData(
                fromKeys = fromArr,
                toKeys = toArr,
                weights = wArr,
                keyToNormX = keyToNormX,
                bookStartX = bookStartX,
                bookEndX = bookEndX,
                maxWeight = maxW,
                isDemo = status.isDemo
            )
        }

    suspend fun search(
        rawQuery: String,
        testamentFilter: String?,
        bookIdFilter: Int?
    ): SearchResponse = withContext(Dispatchers.IO) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return@withContext SearchResponse()

        val directRef = BibleBooks.parseDirectReference(trimmed)
        val directVerse = if (directRef != null) {
            val targetKey = BibleBooks.makeVerseKey(
                directRef.bookId,
                directRef.chapter,
                directRef.verse ?: 1
            )
            dao.getVerseByKey(targetKey)
                ?: dao.getVersesForChapter(directRef.bookId, directRef.chapter).firstOrNull()
        } else {
            null
        }

        val norm = BibleBooks.normalizeForSearch(trimmed)
        val tokens = norm.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 }

        val textResults: List<VerseEntity> = if (tokens.isNotEmpty()) {
            val ftsQuery = tokens.joinToString(" ") { "$it*" }
            val ftsRes = runCatching {
                when {
                    bookIdFilter != null -> dao.searchFtsByBook(ftsQuery, bookIdFilter)
                    testamentFilter != null -> dao.searchFtsByTestament(ftsQuery, testamentFilter)
                    else -> dao.searchFtsAll(ftsQuery)
                }
            }.getOrNull()

            if (!ftsRes.isNullOrEmpty()) {
                ftsRes
            } else {
                searchWithLike(norm, testamentFilter, bookIdFilter)
            }
        } else {
            searchWithLike(norm, testamentFilter, bookIdFilter)
        }

        SearchResponse(
            directReference = directRef,
            directPreviewVerse = directVerse,
            results = textResults
        )
    }

    private suspend fun searchWithLike(
        norm: String,
        testamentFilter: String?,
        bookIdFilter: Int?
    ): List<VerseEntity> = when {
        bookIdFilter != null -> dao.searchLikeByBook(norm, bookIdFilter)
        testamentFilter != null -> dao.searchLikeByTestament(norm, testamentFilter)
        else -> dao.searchLikeAll(norm)
    }

    // === Закладки ===
    suspend fun toggleBookmark(verseKey: Int, colorIndex: Int = 0, tag: String = ""): Boolean =
        withContext(Dispatchers.IO) {
            val existing = dao.getBookmark(verseKey)
            if (existing != null) {
                dao.deleteBookmark(verseKey)
                false
            } else {
                dao.upsertBookmark(BookmarkEntity(verseKey = verseKey, colorIndex = colorIndex, tag = tag))
                true
            }
        }

    suspend fun saveBookmark(verseKey: Int, colorIndex: Int, tag: String) =
        withContext(Dispatchers.IO) {
            dao.upsertBookmark(BookmarkEntity(verseKey = verseKey, colorIndex = colorIndex, tag = tag))
        }

    suspend fun removeBookmark(verseKey: Int) = withContext(Dispatchers.IO) {
        dao.deleteBookmark(verseKey)
    }

    // === Заметки ===
    suspend fun getNote(verseKey: Int): NoteEntity? = withContext(Dispatchers.IO) {
        dao.getNote(verseKey)
    }

    suspend fun saveNote(verseKey: Int, text: String) = withContext(Dispatchers.IO) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            dao.deleteNote(verseKey)
        } else {
            dao.upsertNote(NoteEntity(verseKey = verseKey, text = cleaned))
        }
    }

    suspend fun deleteNote(verseKey: Int) = withContext(Dispatchers.IO) {
        dao.deleteNote(verseKey)
    }

    // === История ===
    suspend fun addHistory(verseKey: Int, source: String) = withContext(Dispatchers.IO) {
        dao.insertHistory(HistoryEntity(verseKey = verseKey, source = source))
    }

    suspend fun deleteHistoryItem(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteHistoryItem(id)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dao.clearHistory()
    }
}
