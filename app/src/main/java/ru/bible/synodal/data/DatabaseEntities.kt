package ru.bible.synodal.data

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val shortName: String,
    val testament: String,
    val isCanonical: Boolean,
    val chapterCount: Int,
    val verseCount: Int,
    val firstVerseKey: Int
)

@Entity(
    tableName = "verses",
    indices = [
        Index(value = ["bookId", "chapter", "verse"]),
        Index(value = ["verseKey"], unique = true)
    ]
)
data class VerseEntity(
    @PrimaryKey val id: Int,
    val verseKey: Int,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val text: String,
    val searchText: String,
    val isPoetry: Boolean = false
)

@Fts4(
    contentEntity = VerseEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61
)
@Entity(tableName = "verses_fts")
data class VerseFtsEntity(
    val searchText: String
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val verseKey: Int,
    val colorIndex: Int = 0,
    val tag: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val verseKey: Int,
    val text: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val verseKey: Int,
    val source: String,
    val visitedAt: Long = System.currentTimeMillis()
)

data class CrossRefEdge(
    val fromKey: Int,
    val toKey: Int,
    val weight: Int
)

data class CrossRefItem(
    val targetKey: Int,
    val weight: Int,
    val reference: String,
    val preview: String
)

data class CrossRefStatus(
    val isDemo: Boolean = true,
    val totalRefs: Int = 0,
    val totalVerses: Int = 0,
    val sourceName: String = "Встроенный демонстрационный набор",
    val psalmScheme: String = "synodal_lxx",
    val builtAt: String = ""
)

data class BookmarkWithVerse(
    val verseKey: Int,
    val colorIndex: Int,
    val tag: String,
    val createdAt: Long,
    val text: String
)

data class NoteWithVerse(
    val verseKey: Int,
    val noteText: String,
    val updatedAt: Long,
    val verseText: String
)

data class HistoryWithVerse(
    val id: Long,
    val verseKey: Int,
    val source: String,
    val visitedAt: Long,
    val text: String
)

data class ArcGraphData(
    val fromKeys: IntArray,
    val toKeys: IntArray,
    val weights: IntArray,
    val keyToNormX: Map<Int, Float>,
    val bookStartX: FloatArray,
    val bookEndX: FloatArray,
    val maxWeight: Int,
    val isDemo: Boolean
)
