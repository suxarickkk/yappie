package ru.bible.synodal.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.bibleDataStore: DataStore<Preferences> by preferencesDataStore(name = "bible_prefs")

enum class AppThemeMode(val titleRu: String) {
    DARK("Тёмная"),
    OLED("OLED чёрная"),
    LIGHT("Светлая"),
    SEPIA("Сепия")
}

enum class ReaderFontFamily(val titleRu: String) {
    SERIF("С засечками"),
    SANS("Без засечек")
}

data class ReaderSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.48f,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val highlightCrossRefs: Boolean = true,
    val highlightIntensity: Float = 0.65f,
    val keepScreenOn: Boolean = false
)

data class ReadingPosition(
    val bookId: Int = 1,
    val chapter: Int = 1,
    val verse: Int = 1,
    val scrollOffset: Int = 0
) {
    val verseKey: Int get() = BibleBooks.makeVerseKey(bookId, chapter, verse)
}

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val FONT_SIZE = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT = floatPreferencesKey("line_height_mult")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val HIGHLIGHT_REFS = booleanPreferencesKey("highlight_cross_refs")
        val HIGHLIGHT_INTENSITY = floatPreferencesKey("highlight_intensity")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")

        val POS_BOOK = intPreferencesKey("pos_book_id")
        val POS_CHAPTER = intPreferencesKey("pos_chapter")
        val POS_VERSE = intPreferencesKey("pos_verse")
        val POS_OFFSET = intPreferencesKey("pos_scroll_offset")
    }

    val settingsFlow: Flow<ReaderSettings> = context.bibleDataStore.data.map { prefs ->
        ReaderSettings(
            themeMode = prefs[Keys.THEME]?.let { name ->
                AppThemeMode.entries.firstOrNull { it.name == name }
            } ?: AppThemeMode.DARK,
            fontSizeSp = (prefs[Keys.FONT_SIZE] ?: 18f).coerceIn(13f, 30f),
            lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT] ?: 1.48f).coerceIn(1.15f, 2.0f),
            fontFamily = prefs[Keys.FONT_FAMILY]?.let { name ->
                ReaderFontFamily.entries.firstOrNull { it.name == name }
            } ?: ReaderFontFamily.SERIF,
            highlightCrossRefs = prefs[Keys.HIGHLIGHT_REFS] ?: true,
            highlightIntensity = (prefs[Keys.HIGHLIGHT_INTENSITY] ?: 0.65f).coerceIn(0.15f, 1.0f),
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false
        )
    }

    suspend fun getLastPosition(): ReadingPosition {
        val prefs = context.bibleDataStore.data.first()
        return ReadingPosition(
            bookId = prefs[Keys.POS_BOOK] ?: 1,
            chapter = prefs[Keys.POS_CHAPTER] ?: 1,
            verse = prefs[Keys.POS_VERSE] ?: 1,
            scrollOffset = prefs[Keys.POS_OFFSET] ?: 0
        )
    }

    suspend fun savePosition(position: ReadingPosition) {
        context.bibleDataStore.edit { prefs ->
            prefs[Keys.POS_BOOK] = position.bookId
            prefs[Keys.POS_CHAPTER] = position.chapter
            prefs[Keys.POS_VERSE] = position.verse
            prefs[Keys.POS_OFFSET] = position.scrollOffset
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.bibleDataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setFontSize(sizeSp: Float) {
        context.bibleDataStore.edit { it[Keys.FONT_SIZE] = sizeSp.coerceIn(13f, 30f) }
    }

    suspend fun setLineHeight(multiplier: Float) {
        context.bibleDataStore.edit { it[Keys.LINE_HEIGHT] = multiplier.coerceIn(1.15f, 2.0f) }
    }

    suspend fun setFontFamily(family: ReaderFontFamily) {
        context.bibleDataStore.edit { it[Keys.FONT_FAMILY] = family.name }
    }

    suspend fun setHighlightCrossRefs(enabled: Boolean) {
        context.bibleDataStore.edit { it[Keys.HIGHLIGHT_REFS] = enabled }
    }

    suspend fun setHighlightIntensity(value: Float) {
        context.bibleDataStore.edit { it[Keys.HIGHLIGHT_INTENSITY] = value.coerceIn(0.15f, 1.0f) }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.bibleDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }
}
