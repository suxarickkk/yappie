package ru.bible.synodal.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.bible.synodal.data.AppThemeMode
import ru.bible.synodal.data.ArcGraphData
import ru.bible.synodal.data.BibleBooks
import ru.bible.synodal.data.BibleRepository
import ru.bible.synodal.data.BookEntity
import ru.bible.synodal.data.BookInfo
import ru.bible.synodal.data.BookmarkWithVerse
import ru.bible.synodal.data.CrossRefItem
import ru.bible.synodal.data.CrossRefStatus
import ru.bible.synodal.data.HistoryWithVerse
import ru.bible.synodal.data.InitResult
import ru.bible.synodal.data.NoteWithVerse
import ru.bible.synodal.data.ReaderFontFamily
import ru.bible.synodal.data.ReaderSettings
import ru.bible.synodal.data.ReadingPosition
import ru.bible.synodal.data.SearchResponse
import ru.bible.synodal.data.VerseEntity

enum class AppTab(val label: String) {
    READ("Чтение"),
    MAP("Карта"),
    TOC("Оглавление"),
    SEARCH("Поиск"),
    MORE("Ещё")
}

sealed interface AppLoadState {
    data class Loading(
        val percent: Int = 0,
        val bookName: String = "Подготовка текста…",
        val versesCount: Int = 0
    ) : AppLoadState

    data object Ready : AppLoadState
    data object MissingBible : AppLoadState
    data class Error(val message: String) : AppLoadState
}

sealed interface ReaderRow {
    val stableKey: String

    data class BookBanner(val book: BookInfo) : ReaderRow {
        override val stableKey: String = "book_${book.id}"
    }

    data class ChapterBanner(
        val bookId: Int,
        val bookName: String,
        val chapter: Int
    ) : ReaderRow {
        override val stableKey: String = "ch_${bookId}_$chapter"
    }

    data class VerseRow(
        val verse: VerseEntity,
        val refCount: Int
    ) : ReaderRow {
        override val stableKey: String = "v_${verse.verseKey}"
    }
}

data class JumpBackEntry(
    val verseKey: Int,
    val scrollOffset: Int,
    val label: String
)

data class ScrollRequest(
    val rowIndex: Int,
    val scrollOffset: Int,
    val highlightVerseKey: Int?,
    val animate: Boolean,
    val token: Long
)

data class RefChainStep(
    val verseKey: Int,
    val reference: String,
    val verseText: String,
    val refs: List<CrossRefItem>,
    val isLoading: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val repository = BibleRepository(application.applicationContext)

    private val _loadState = MutableStateFlow<AppLoadState>(AppLoadState.Loading())
    val loadState: StateFlow<AppLoadState> = _loadState.asStateFlow()

    private val _selectedTab = MutableStateFlow(AppTab.READ)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    val settings: StateFlow<ReaderSettings> = repository.preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ReaderSettings())

    val books: StateFlow<List<BookEntity>> = repository.booksFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bookmarks: StateFlow<List<BookmarkWithVerse>> = repository.bookmarksFlow
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val bookmarkKeys: StateFlow<Set<Int>> = repository.bookmarkKeysFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val notes: StateFlow<List<NoteWithVerse>> = repository.notesFlow
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val noteKeys: StateFlow<Set<Int>> = repository.noteKeysFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val history: StateFlow<List<HistoryWithVerse>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _readerRows = MutableStateFlow<List<ReaderRow>>(emptyList())
    val readerRows: StateFlow<List<ReaderRow>> = _readerRows.asStateFlow()

    private val _crossRefCounts = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val crossRefCounts: StateFlow<Map<Int, Int>> = _crossRefCounts.asStateFlow()

    private val _crossRefStatus = MutableStateFlow(CrossRefStatus())
    val crossRefStatus: StateFlow<CrossRefStatus> = _crossRefStatus.asStateFlow()

    private val _currentPosition = MutableStateFlow(ReadingPosition())
    val currentPosition: StateFlow<ReadingPosition> = _currentPosition.asStateFlow()

    private val _backStack = MutableStateFlow<List<JumpBackEntry>>(emptyList())
    val backStack: StateFlow<List<JumpBackEntry>> = _backStack.asStateFlow()

    private val _pendingScrollRequest = MutableStateFlow<ScrollRequest?>(null)
    val pendingScrollRequest: StateFlow<ScrollRequest?> = _pendingScrollRequest.asStateFlow()

    private val _activeHighlightKey = MutableStateFlow<Int?>(null)
    val activeHighlightKey: StateFlow<Int?> = _activeHighlightKey.asStateFlow()

    private val _activeRefChain = MutableStateFlow<List<RefChainStep>>(emptyList())
    val activeRefChain: StateFlow<List<RefChainStep>> = _activeRefChain.asStateFlow()

    private val _arcGraphData = MutableStateFlow<ArcGraphData?>(null)
    val arcGraphData: StateFlow<ArcGraphData?> = _arcGraphData.asStateFlow()

    private val _isArcLoading = MutableStateFlow(false)
    val isArcLoading: StateFlow<Boolean> = _isArcLoading.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _editingNoteVerseKey = MutableStateFlow<Int?>(null)
    val editingNoteVerseKey: StateFlow<Int?> = _editingNoteVerseKey.asStateFlow()

    private val _editingNoteInitialText = MutableStateFlow("")
    val editingNoteInitialText: StateFlow<String> = _editingNoteInitialText.asStateFlow()

    // Состояние поиска (живёт во ViewModel, чтобы не сбрасывалось при переключении вкладок)
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchTestamentFilter = MutableStateFlow<String?>(null)
    val searchTestamentFilter: StateFlow<String?> = _searchTestamentFilter.asStateFlow()

    private val _searchBookIdFilter = MutableStateFlow<Int?>(null)
    val searchBookIdFilter: StateFlow<Int?> = _searchBookIdFilter.asStateFlow()

    private val _searchResults = MutableStateFlow(SearchResponse())
    val searchResults: StateFlow<SearchResponse> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    // Внутренние индексы для мгновенного перехода O(1)
    private var allVersesCache: List<VerseEntity> = emptyList()
    private var verseKeyToRowIndex: Map<Int, Int> = emptyMap()
    private var bookFirstRowIndex: Map<Int, Int> = emptyMap()
    private var chapterFirstRowIndex: Map<Pair<Int, Int>, Int> = emptyMap()
    private var initialRestoreDone = false
    private var scrollToken = 0L
    private var highlightJob: Job? = null
    private var searchJob: Job? = null

    init {
        initializeBible()
    }

    fun initializeBible() {
        viewModelScope.launch {
            _loadState.value = AppLoadState.Loading(0, "Открытие базы…", 0)
            val result = repository.ensureInitialized { pct, book, count ->
                _loadState.value = AppLoadState.Loading(pct, book, count)
            }
            handleInitResult(result)
        }
    }

    fun importFb2(uri: Uri) {
        viewModelScope.launch {
            _loadState.value = AppLoadState.Loading(0, "Чтение выбранного FB2…", 0)
            val result = repository.importFb2FromUri(uri) { pct, book, count ->
                _loadState.value = AppLoadState.Loading(pct, book, count)
            }
            if (result is InitResult.Ready) {
                _arcGraphData.value = null
                _backStack.value = emptyList()
                _activeRefChain.value = emptyList()
                initialRestoreDone = false
                handleInitResult(result, resetPositionToStart = true)
                showToast("Файл FB2 успешно импортирован")
            } else {
                handleInitResult(result)
            }
        }
    }

    private suspend fun handleInitResult(result: InitResult, resetPositionToStart: Boolean = false) {
        when (result) {
            is InitResult.MissingBibleAsset -> {
                _crossRefStatus.value = repository.getCrossRefStatus()
                _loadState.value = AppLoadState.MissingBible
            }
            is InitResult.Error -> {
                _loadState.value = AppLoadState.Error(result.message)
            }
            is InitResult.Ready -> {
                _loadState.value = AppLoadState.Loading(99, "Построение ленты чтения…", 0)
                val status = repository.getCrossRefStatus()
                val counts = repository.getCrossRefCounts()
                val verses = repository.loadAllVerses()
                allVersesCache = verses

                val built = withContext(Dispatchers.Default) {
                    buildReaderRows(verses, counts)
                }
                verseKeyToRowIndex = built.verseIndexMap
                bookFirstRowIndex = built.bookIndexMap
                chapterFirstRowIndex = built.chapterIndexMap
                _crossRefStatus.value = status
                _crossRefCounts.value = counts
                _readerRows.value = built.rows

                val savedPos = if (resetPositionToStart && verses.isNotEmpty()) {
                    val first = verses.first()
                    ReadingPosition(first.bookId, first.chapter, first.verse, 0).also {
                        repository.preferences.savePosition(it)
                    }
                } else {
                    repository.preferences.getLastPosition()
                }

                val targetIndex = findBestRowIndex(savedPos.verseKey)
                _currentPosition.value = savedPos
                _pendingScrollRequest.value = ScrollRequest(
                    rowIndex = targetIndex,
                    scrollOffset = if (resetPositionToStart) 0 else savedPos.scrollOffset,
                    highlightVerseKey = null,
                    animate = false,
                    token = ++scrollToken
                )
                _loadState.value = AppLoadState.Ready
                if (_selectedTab.value == AppTab.MAP) {
                    ensureArcDataLoaded()
                }
            }
        }
    }

    private data class BuiltRows(
        val rows: List<ReaderRow>,
        val verseIndexMap: Map<Int, Int>,
        val bookIndexMap: Map<Int, Int>,
        val chapterIndexMap: Map<Pair<Int, Int>, Int>
    )

    private fun buildReaderRows(verses: List<VerseEntity>, counts: Map<Int, Int>): BuiltRows {
        val rows = ArrayList<ReaderRow>(verses.size + 1400)
        val vMap = HashMap<Int, Int>(verses.size)
        val bMap = HashMap<Int, Int>(80)
        val cMap = HashMap<Pair<Int, Int>, Int>(1400)

        var lastBookId = -1
        var lastChapter = -1
        for (v in verses) {
            if (v.bookId != lastBookId) {
                lastBookId = v.bookId
                lastChapter = -1
                val info = BibleBooks.getById(v.bookId)
                if (info != null) {
                    bMap[v.bookId] = rows.size
                    rows.add(ReaderRow.BookBanner(info))
                }
            }
            if (v.chapter != lastChapter) {
                lastChapter = v.chapter
                val bookName = BibleBooks.getById(v.bookId)?.name ?: "Книга ${v.bookId}"
                cMap[v.bookId to v.chapter] = rows.size
                rows.add(ReaderRow.ChapterBanner(v.bookId, bookName, v.chapter))
            }
            vMap[v.verseKey] = rows.size
            rows.add(ReaderRow.VerseRow(v, counts[v.verseKey] ?: 0))
        }
        return BuiltRows(rows, vMap, bMap, cMap)
    }

    private fun findBestRowIndex(verseKey: Int): Int {
        verseKeyToRowIndex[verseKey]?.let { return it }
        val bookId = BibleBooks.keyBookId(verseKey)
        val ch = BibleBooks.keyChapter(verseKey)
        chapterFirstRowIndex[bookId to ch]?.let { return it }
        bookFirstRowIndex[bookId]?.let { return it }
        return 0
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
        if (tab == AppTab.MAP) {
            ensureArcDataLoaded()
        }
    }

    fun ensureArcDataLoaded() {
        if (_arcGraphData.value != null || _isArcLoading.value) return
        if (allVersesCache.isEmpty()) return
        viewModelScope.launch {
            _isArcLoading.value = true
            val data = repository.loadArcGraphData(allVersesCache)
            _arcGraphData.value = data
            _isArcLoading.value = false
        }
    }

    fun consumeScrollRequest(token: Long) {
        if (_pendingScrollRequest.value?.token == token) {
            _pendingScrollRequest.value = null
            initialRestoreDone = true
        }
    }

    fun onScrollPositionChanged(firstVisibleIndex: Int, scrollOffset: Int) {
        if (!initialRestoreDone) return
        val rows = _readerRows.value
        if (rows.isEmpty() || firstVisibleIndex !in rows.indices) return
        val pos = resolvePositionAt(rows, firstVisibleIndex, scrollOffset) ?: return
        _currentPosition.value = pos
        viewModelScope.launch {
            repository.preferences.savePosition(pos)
        }
    }

    fun persistCurrentPositionNow() {
        if (!initialRestoreDone) return
        val pos = _currentPosition.value
        viewModelScope.launch {
            repository.preferences.savePosition(pos)
        }
    }

    private fun resolvePositionAt(
        rows: List<ReaderRow>,
        index: Int,
        scrollOffset: Int
    ): ReadingPosition? {
        for (i in index until minOf(rows.size, index + 6)) {
            when (val r = rows[i]) {
                is ReaderRow.VerseRow -> return ReadingPosition(
                    bookId = r.verse.bookId,
                    chapter = r.verse.chapter,
                    verse = r.verse.verse,
                    scrollOffset = if (i == index) scrollOffset else 0
                )
                is ReaderRow.ChapterBanner -> return ReadingPosition(
                    bookId = r.bookId,
                    chapter = r.chapter,
                    verse = 1,
                    scrollOffset = 0
                )
                is ReaderRow.BookBanner -> Unit
            }
        }
        return null
    }

    /** Переход к нужному стиху с сохранением точки старта в пошаговый стек «Назад» и историю. */
    fun jumpToVerse(
        verseKey: Int,
        source: String,
        recordBackStack: Boolean = true,
        recordHistory: Boolean = true
    ) {
        val current = _currentPosition.value
        if (recordBackStack && current.verseKey != verseKey && _readerRows.value.isNotEmpty()) {
            val label = BibleBooks.formatRef(current.verseKey, short = true)
            _backStack.update { stack ->
                val trimmed = if (stack.size >= 40) stack.drop(1) else stack
                trimmed + JumpBackEntry(current.verseKey, current.scrollOffset, label)
            }
        }

        if (recordHistory) {
            viewModelScope.launch {
                repository.addHistory(verseKey, source)
            }
        }

        val targetIndex = findBestRowIndex(verseKey)
        _selectedTab.value = AppTab.READ
        _activeRefChain.value = emptyList()
        _pendingScrollRequest.value = ScrollRequest(
            rowIndex = targetIndex,
            scrollOffset = 0,
            highlightVerseKey = verseKey,
            animate = true,
            token = ++scrollToken
        )
        triggerHighlight(verseKey)
    }

    fun jumpBackStep() {
        val stack = _backStack.value
        if (stack.isEmpty()) return
        val last = stack.last()
        _backStack.value = stack.dropLast(1)
        val targetIndex = findBestRowIndex(last.verseKey)
        _selectedTab.value = AppTab.READ
        _pendingScrollRequest.value = ScrollRequest(
            rowIndex = targetIndex,
            scrollOffset = last.scrollOffset,
            highlightVerseKey = last.verseKey,
            animate = true,
            token = ++scrollToken
        )
        triggerHighlight(last.verseKey)
    }

    private fun triggerHighlight(verseKey: Int) {
        highlightJob?.cancel()
        _activeHighlightKey.value = verseKey
        highlightJob = viewModelScope.launch {
            delay(2800L)
            if (_activeHighlightKey.value == verseKey) {
                _activeHighlightKey.value = null
            }
        }
    }

    // === Карточка цепочек перекрёстных ссылок (А -> Б -> В) ===
    fun openCrossRefSheet(verseKey: Int, initialText: String? = null) {
        val refLabel = BibleBooks.formatRef(verseKey, short = true)
        _activeRefChain.value = listOf(
            RefChainStep(
                verseKey = verseKey,
                reference = refLabel,
                verseText = initialText ?: "Загрузка текста…",
                refs = emptyList(),
                isLoading = true
            )
        )
        loadChainStepData(verseKey)
    }

    fun pushRefChainStep(targetVerseKey: Int) {
        // Если пользователь нажал на уже открытый текущий стих — ничего не дублируем
        if (_activeRefChain.value.lastOrNull()?.verseKey == targetVerseKey) return
        val refLabel = BibleBooks.formatRef(targetVerseKey, short = true)
        val placeholder = RefChainStep(
            verseKey = targetVerseKey,
            reference = refLabel,
            verseText = "Загрузка текста…",
            refs = emptyList(),
            isLoading = true
        )
        _activeRefChain.update { it + placeholder }
        loadChainStepData(targetVerseKey)
    }

    fun popRefChainStep() {
        _activeRefChain.update { chain ->
            if (chain.size > 1) chain.dropLast(1) else emptyList()
        }
    }

    fun jumpToChainIndex(index: Int) {
        _activeRefChain.update { chain ->
            if (index in chain.indices) chain.take(index + 1) else chain
        }
    }

    fun closeRefSheet() {
        _activeRefChain.value = emptyList()
    }

    private fun loadChainStepData(verseKey: Int) {
        viewModelScope.launch {
            val verse = repository.getVerseByKey(verseKey)
            val refs = repository.getCrossRefsForVerse(verseKey)
            val text = verse?.text ?: "Стих отсутствует в загруженном файле FB2"
            _activeRefChain.update { chain ->
                chain.map { step ->
                    if (step.verseKey == verseKey && step.isLoading) {
                        step.copy(verseText = text, refs = refs, isLoading = false)
                    } else {
                        step
                    }
                }
            }
        }
    }

    // === Закладки ===
    fun toggleBookmark(verseKey: Int, colorIndex: Int = 0, tag: String = "") {
        viewModelScope.launch {
            val added = repository.toggleBookmark(verseKey, colorIndex, tag)
            showToast(if (added) "Добавлено в закладки" else "Закладка удалена")
        }
    }

    fun saveBookmark(verseKey: Int, colorIndex: Int, tag: String) {
        viewModelScope.launch {
            repository.saveBookmark(verseKey, colorIndex, tag.trim())
            showToast("Закладка сохранена")
        }
    }

    fun removeBookmark(verseKey: Int) {
        viewModelScope.launch {
            repository.removeBookmark(verseKey)
            showToast("Закладка удалена")
        }
    }

    // === Заметки ===
    fun openNoteEditor(verseKey: Int) {
        viewModelScope.launch {
            val existing = repository.getNote(verseKey)
            _editingNoteInitialText.value = existing?.text ?: ""
            _editingNoteVerseKey.value = verseKey
        }
    }

    fun closeNoteEditor() {
        _editingNoteVerseKey.value = null
        _editingNoteInitialText.value = ""
    }

    fun saveNote(verseKey: Int, text: String) {
        viewModelScope.launch {
            repository.saveNote(verseKey, text)
            _editingNoteVerseKey.value = null
            _editingNoteInitialText.value = ""
            showToast(if (text.trim().isEmpty()) "Заметка удалена" else "Заметка сохранена")
        }
    }

    fun deleteNote(verseKey: Int) {
        viewModelScope.launch {
            repository.deleteNote(verseKey)
            showToast("Заметка удалена")
        }
    }

    // === История ===
    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            showToast("История переходов очищена")
        }
    }

    // === Поиск ===
    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        runSearchDebounced()
    }

    fun onSearchTestamentFilterChanged(testament: String?) {
        _searchTestamentFilter.value = testament
        if (testament != null) {
            val bookId = _searchBookIdFilter.value
            if (bookId != null && BibleBooks.getById(bookId)?.testament?.code != testament) {
                _searchBookIdFilter.value = null
            }
        }
        runSearchDebounced(immediate = true)
    }

    fun onSearchBookFilterChanged(bookId: Int?) {
        _searchBookIdFilter.value = bookId
        if (bookId != null) {
            _searchTestamentFilter.value = BibleBooks.getById(bookId)?.testament?.code
        }
        runSearchDebounced(immediate = true)
    }

    private fun runSearchDebounced(immediate: Boolean = false) {
        searchJob?.cancel()
        val q = _searchQuery.value
        val t = _searchTestamentFilter.value
        val b = _searchBookIdFilter.value
        if (q.trim().isEmpty()) {
            _searchResults.value = SearchResponse()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            if (!immediate) delay(220L)
            _isSearching.value = true
            val res = repository.search(q, t, b)
            _searchResults.value = res
            _isSearching.value = false
        }
    }

    // === Вспомогательные запросы для Оглавления и Карты связей ===
    suspend fun getChaptersForBook(bookId: Int): List<Int> =
        repository.getChaptersForBook(bookId)

    suspend fun getVerseNumbersForChapter(bookId: Int, chapter: Int): List<Int> =
        repository.getVerseNumbersForChapter(bookId, chapter)

    suspend fun getVerseTextByKey(verseKey: Int): VerseEntity? =
        repository.getVerseByKey(verseKey)

    suspend fun getCrossRefsPreview(verseKey: Int, limit: Int = 20): List<CrossRefItem> =
        repository.getCrossRefsForVerse(verseKey, limit)

    // === Настройки ===
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.preferences.setThemeMode(mode) }
    }

    fun setFontSize(sp: Float) {
        viewModelScope.launch { repository.preferences.setFontSize(sp) }
    }

    fun setLineHeight(mult: Float) {
        viewModelScope.launch { repository.preferences.setLineHeight(mult) }
    }

    fun setFontFamily(family: ReaderFontFamily) {
        viewModelScope.launch { repository.preferences.setFontFamily(family) }
    }

    fun setHighlightCrossRefs(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setHighlightCrossRefs(enabled) }
    }

    fun setHighlightIntensity(value: Float) {
        viewModelScope.launch { repository.preferences.setHighlightIntensity(value) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setKeepScreenOn(enabled) }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
