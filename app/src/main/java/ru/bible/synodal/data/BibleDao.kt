package ru.bible.synodal.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BibleDao {

    // === Книги ===
    @Query("SELECT * FROM books ORDER BY id ASC")
    fun getAllBooksFlow(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY id ASC")
    suspend fun getAllBooks(): List<BookEntity>

    @Query("SELECT COUNT(*) FROM books")
    suspend fun getBookCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(books: List<BookEntity>)

    @Query("DELETE FROM books")
    suspend fun clearBooks()

    // === Стихи ===
    @Query("SELECT * FROM verses ORDER BY id ASC")
    suspend fun getAllVerses(): List<VerseEntity>

    @Query("SELECT COUNT(*) FROM verses")
    suspend fun getVerseCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVerses(verses: List<VerseEntity>)

    @Query("DELETE FROM verses")
    suspend fun clearVerses()

    @Query("SELECT * FROM verses WHERE verseKey = :verseKey LIMIT 1")
    suspend fun getVerseByKey(verseKey: Int): VerseEntity?

    @Query("SELECT * FROM verses WHERE verseKey IN (:keys)")
    suspend fun getVersesByKeys(keys: List<Int>): List<VerseEntity>

    @Query("SELECT * FROM verses WHERE bookId = :bookId AND chapter = :chapter ORDER BY verse ASC")
    suspend fun getVersesForChapter(bookId: Int, chapter: Int): List<VerseEntity>

    @Query("SELECT DISTINCT chapter FROM verses WHERE bookId = :bookId ORDER BY chapter ASC")
    suspend fun getChaptersForBook(bookId: Int): List<Int>

    @Query("SELECT verse FROM verses WHERE bookId = :bookId AND chapter = :chapter ORDER BY verse ASC")
    suspend fun getVerseNumbersForChapter(bookId: Int, chapter: Int): List<Int>

    @Transaction
    suspend fun replaceBibleContent(books: List<BookEntity>, verses: List<VerseEntity>) {
        clearVerses()
        clearBooks()
        insertBooks(books)
        verses.chunked(1000).forEach { chunk ->
            insertVerses(chunk)
        }
    }

    // === Полнотекстовый поиск FTS4 ===
    @Query(
        """
        SELECT v.* FROM verses v
        INNER JOIN verses_fts ON v.id = verses_fts.rowid
        WHERE verses_fts MATCH :ftsQuery
        ORDER BY v.id ASC
        LIMIT :limit
        """
    )
    suspend fun searchFtsAll(ftsQuery: String, limit: Int = 250): List<VerseEntity>

    @Query(
        """
        SELECT v.* FROM verses v
        INNER JOIN verses_fts ON v.id = verses_fts.rowid
        INNER JOIN books b ON b.id = v.bookId
        WHERE verses_fts MATCH :ftsQuery AND b.testament = :testament
        ORDER BY v.id ASC
        LIMIT :limit
        """
    )
    suspend fun searchFtsByTestament(ftsQuery: String, testament: String, limit: Int = 250): List<VerseEntity>

    @Query(
        """
        SELECT v.* FROM verses v
        INNER JOIN verses_fts ON v.id = verses_fts.rowid
        WHERE verses_fts MATCH :ftsQuery AND v.bookId = :bookId
        ORDER BY v.id ASC
        LIMIT :limit
        """
    )
    suspend fun searchFtsByBook(ftsQuery: String, bookId: Int, limit: Int = 250): List<VerseEntity>

    // === Резервный поиск LIKE (для коротких строк или спецсимволов) ===
    @Query("SELECT * FROM verses WHERE searchText LIKE '%' || :query || '%' ORDER BY id ASC LIMIT :limit")
    suspend fun searchLikeAll(query: String, limit: Int = 250): List<VerseEntity>

    @Query(
        """
        SELECT v.* FROM verses v
        INNER JOIN books b ON b.id = v.bookId
        WHERE v.searchText LIKE '%' || :query || '%' AND b.testament = :testament
        ORDER BY v.id ASC
        LIMIT :limit
        """
    )
    suspend fun searchLikeByTestament(query: String, testament: String, limit: Int = 250): List<VerseEntity>

    @Query(
        """
        SELECT * FROM verses
        WHERE searchText LIKE '%' || :query || '%' AND bookId = :bookId
        ORDER BY id ASC
        LIMIT :limit
        """
    )
    suspend fun searchLikeByBook(query: String, bookId: Int, limit: Int = 250): List<VerseEntity>

    // === Закладки ===
    @Query(
        """
        SELECT b.verseKey AS verseKey, b.colorIndex AS colorIndex, b.tag AS tag,
               b.createdAt AS createdAt, COALESCE(v.text, '') AS text
        FROM bookmarks b
        LEFT JOIN verses v ON v.verseKey = b.verseKey
        ORDER BY b.createdAt DESC
        """
    )
    fun getAllBookmarksFlow(): Flow<List<BookmarkWithVerse>>

    @Query("SELECT verseKey FROM bookmarks")
    fun getBookmarkKeysFlow(): Flow<List<Int>>

    @Query("SELECT * FROM bookmarks WHERE verseKey = :verseKey LIMIT 1")
    suspend fun getBookmark(verseKey: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE verseKey = :verseKey")
    suspend fun deleteBookmark(verseKey: Int)

    // === Заметки ===
    @Query(
        """
        SELECT n.verseKey AS verseKey, n.text AS noteText, n.updatedAt AS updatedAt,
               COALESCE(v.text, '') AS verseText
        FROM notes n
        LEFT JOIN verses v ON v.verseKey = n.verseKey
        ORDER BY n.updatedAt DESC
        """
    )
    fun getAllNotesFlow(): Flow<List<NoteWithVerse>>

    @Query("SELECT verseKey FROM notes")
    fun getNoteKeysFlow(): Flow<List<Int>>

    @Query("SELECT * FROM notes WHERE verseKey = :verseKey LIMIT 1")
    suspend fun getNote(verseKey: Int): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE verseKey = :verseKey")
    suspend fun deleteNote(verseKey: Int)

    // === История переходов ===
    @Query(
        """
        SELECT h.id AS id, h.verseKey AS verseKey, h.source AS source,
               h.visitedAt AS visitedAt, COALESCE(v.text, '') AS text
        FROM history h
        LEFT JOIN verses v ON v.verseKey = h.verseKey
        ORDER BY h.visitedAt DESC
        LIMIT 200
        """
    )
    fun getAllHistoryFlow(): Flow<List<HistoryWithVerse>>

    @Insert
    suspend fun insertHistory(entry: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteHistoryItem(id: Long)

    @Query("DELETE FROM history")
    suspend fun clearHistory()
}
