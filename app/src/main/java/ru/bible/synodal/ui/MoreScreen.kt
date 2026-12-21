package ru.bible.synodal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.bible.synodal.data.AppThemeMode
import ru.bible.synodal.data.BibleBooks
import ru.bible.synodal.data.BookmarkWithVerse
import ru.bible.synodal.data.ReaderFontFamily
import ru.bible.synodal.ui.theme.BiblePalette
import ru.bible.synodal.ui.theme.BookmarkColors
import ru.bible.synodal.ui.theme.paletteFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MoreSection(val title: String, val icon: ImageVector) {
    BOOKMARKS("Закладки", Icons.Rounded.Bookmark),
    NOTES("Заметки", Icons.Rounded.EditNote),
    HISTORY("История", Icons.Rounded.History),
    SETTINGS("Настройки", Icons.Rounded.Settings)
}

@Composable
fun MoreScreen(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onImportFb2Click: () -> Unit,
    onJumpToVerse: (verseKey: Int, source: String) -> Unit
) {
    var section by remember { mutableStateOf(MoreSection.BOOKMARKS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Surface(color = palette.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Ещё",
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoreSection.entries.forEach { sec ->
                        val selected = sec == section
                        FilterChip(
                            selected = selected,
                            onClick = { section = sec },
                            leadingIcon = {
                                Icon(
                                    imageVector = sec.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(sec.title, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.surfaceElevated,
                                labelColor = palette.textSecondary,
                                iconColor = palette.textSecondary,
                                selectedContainerColor = palette.refBadgeBg,
                                selectedLabelColor = palette.accent,
                                selectedLeadingIconColor = palette.accent
                            ),
                            border = null
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = palette.divider)

        when (section) {
            MoreSection.BOOKMARKS -> BookmarksSection(viewModel, palette, onJumpToVerse)
            MoreSection.NOTES -> NotesSection(viewModel, palette, onJumpToVerse)
            MoreSection.HISTORY -> HistorySection(viewModel, palette, onJumpToVerse)
            MoreSection.SETTINGS -> SettingsSection(viewModel, palette, onImportFb2Click)
        }
    }
}

@Composable
private fun BookmarksSection(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onJumpToVerse: (Int, String) -> Unit
) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    var filterColorIdx by remember { mutableStateOf<Int?>(null) }
    var editingBookmark by remember { mutableStateOf<BookmarkWithVerse?>(null) }

    val filtered = remember(bookmarks, filterColorIdx) {
        val fc = filterColorIdx
        if (fc == null) bookmarks else bookmarks.filter { it.colorIndex == fc }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (bookmarks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = filterColorIdx == null,
                    onClick = { filterColorIdx = null },
                    label = { Text("Все (${bookmarks.size})", fontSize = 11.sp) },
                    border = null
                )
                BookmarkColors.forEachIndexed { idx, (name, color) ->
                    val selected = filterColorIdx == idx
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selected) 2.6.dp else 0.dp,
                                color = if (selected) palette.textPrimary else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { filterColorIdx = if (selected) null else idx }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptySectionPlaceholder(
                icon = Icons.Rounded.Bookmark,
                title = "Закладок пока нет",
                subtitle = "Сделайте долгое нажатие на любой стих во время чтения и выберите «Добавить в закладки».",
                palette = palette
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.verseKey }) { bm ->
                    val color = BookmarkColors.getOrElse(bm.colorIndex) { BookmarkColors.first() }.second
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.6.dp, palette.divider, RoundedCornerShape(12.dp))
                            .clickable { onJumpToVerse(bm.verseKey, "Закладка") }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(color)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = BibleBooks.formatRef(bm.verseKey, short = false),
                                        color = palette.accent,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (bm.tag.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            color = color.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = bm.tag,
                                                color = palette.textPrimary,
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = bm.text.replace('\n', ' '),
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { editingBookmark = bm },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Изменить",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.removeBookmark(bm.verseKey) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Удалить",
                                    tint = palette.danger,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val bmToEdit = editingBookmark
    if (bmToEdit != null) {
        var colorIdx by remember(bmToEdit.verseKey) { mutableIntStateOf(bmToEdit.colorIndex) }
        var tag by remember(bmToEdit.verseKey) { mutableStateOf(bmToEdit.tag) }
        AlertDialog(
            onDismissRequest = { editingBookmark = null },
            containerColor = palette.surface,
            title = { Text("Изменить закладку", color = palette.textPrimary) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BookmarkColors.forEachIndexed { idx, (_, c) ->
                            val sel = idx == colorIdx
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (sel) 2.6.dp else 0.dp,
                                        color = if (sel) palette.textPrimary else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { colorIdx = idx }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = tag,
                        onValueChange = { tag = it },
                        label = { Text("Тег") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveBookmark(bmToEdit.verseKey, colorIdx, tag)
                        editingBookmark = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editingBookmark = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun NotesSection(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onJumpToVerse: (Int, String) -> Unit
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var filterQuery by remember { mutableStateOf("") }

    val filtered = remember(notes, filterQuery) {
        val q = BibleBooks.normalizeForSearch(filterQuery)
        if (q.isEmpty()) notes else notes.filter { n ->
            BibleBooks.normalizeForSearch(n.noteText).contains(q) ||
                BibleBooks.normalizeForSearch(BibleBooks.formatRef(n.verseKey, short = false)).contains(q) ||
                BibleBooks.normalizeForSearch(n.verseText).contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (notes.isNotEmpty()) {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("Поиск по заметкам…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (filterQuery.isNotEmpty()) {
                        IconButton(onClick = { filterQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        if (filtered.isEmpty()) {
            EmptySectionPlaceholder(
                icon = Icons.Rounded.EditNote,
                title = if (notes.isEmpty()) "Заметок пока нет" else "Заметки не найдены",
                subtitle = if (notes.isEmpty()) {
                    "Удерживайте палец на любом стихе при чтении и выберите «Создать заметку к стиху»."
                } else {
                    "Попробуйте другой поисковый запрос."
                },
                palette = palette
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.verseKey }) { note ->
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.6.dp, palette.divider, RoundedCornerShape(12.dp))
                            .clickable { onJumpToVerse(note.verseKey, "Заметка") }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = BibleBooks.formatRef(note.verseKey, short = false),
                                    color = palette.accentSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.openNoteEditor(note.verseKey) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Редактировать",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteNote(note.verseKey) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Удалить",
                                        tint = palette.danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = note.noteText,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = note.verseText.replace('\n', ' '),
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySection(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onJumpToVerse: (Int, String) -> Unit
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val formatter = remember { SimpleDateFormat("d MMM, HH:mm", Locale("ru")) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Переходов: ${history.size}",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
                TextButton(onClick = { confirmClear = true }) {
                    Icon(
                        imageVector = Icons.Rounded.ClearAll,
                        contentDescription = null,
                        tint = palette.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Очистить", color = palette.danger, fontSize = 12.sp)
                }
            }
        }

        if (history.isEmpty()) {
            EmptySectionPlaceholder(
                icon = Icons.Rounded.History,
                title = "История пуста",
                subtitle = "Здесь будут сохраняться ваши переходы из оглавления, поиска, перекрёстных ссылок и карты связей.",
                palette = palette
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(history, key = { it.id }) { item ->
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.6.dp, palette.divider, RoundedCornerShape(12.dp))
                            .clickable { onJumpToVerse(item.verseKey, "История") }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = BibleBooks.formatRef(item.verseKey, short = false),
                                        color = palette.accent,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Surface(
                                        color = palette.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = item.source,
                                            color = palette.textSecondary,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = item.text.replace('\n', ' '),
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatter.format(Date(item.visitedAt)),
                                    color = palette.textSecondary.copy(alpha = 0.75f),
                                    fontSize = 10.5.sp
                                )
                            }
                            IconButton(
                                onClick = { viewModel.deleteHistoryItem(item.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Удалить",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = palette.surface,
            title = { Text("Очистить историю?", color = palette.textPrimary) },
            text = { Text("Все записи о переходах будут удалены.", color = palette.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearHistory()
                        confirmClear = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.danger)
                ) { Text("Очистить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onImportFb2Click: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val status by viewModel.crossRefStatus.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()

    val previewFamily = if (settings.fontFamily == ReaderFontFamily.SERIF) {
        FontFamily.Serif
    } else {
        FontFamily.SansSerif
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // === Темы ===
        SettingsCard(title = "Тема оформления", palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppThemeMode.entries.forEach { mode ->
                    val modePalette = paletteFor(mode)
                    val selected = settings.themeMode == mode
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(modePalette.background)
                            .border(
                                width = if (selected) 2.2.dp else 1.dp,
                                color = if (selected) palette.accent else palette.divider,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { viewModel.setThemeMode(mode) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Аа",
                            color = modePalette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = mode.titleRu,
                            color = modePalette.textSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // === Типографика с живым предпросмотром ===
        SettingsCard(title = "Шрифт и чтение", palette = palette) {
            Surface(
                color = palette.background,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.7.dp, palette.divider, RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = "1 В начале сотворил Бог небо и землю.",
                    color = palette.textPrimary,
                    fontSize = settings.fontSizeSp.sp,
                    lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                    fontFamily = previewFamily,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Размер шрифта", color = palette.textPrimary, fontSize = 14.sp)
                Text("${settings.fontSizeSp.toInt()} sp", color = palette.accent, fontSize = 14.sp)
            }
            Slider(
                value = settings.fontSizeSp,
                onValueChange = { viewModel.setFontSize(it) },
                valueRange = 13f..30f,
                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Межстрочный интервал", color = palette.textPrimary, fontSize = 14.sp)
                Text(
                    String.format(Locale.US, "%.2f×", settings.lineHeightMultiplier),
                    color = palette.accent,
                    fontSize = 14.sp
                )
            }
            Slider(
                value = settings.lineHeightMultiplier,
                onValueChange = { viewModel.setLineHeight(it) },
                valueRange = 1.15f..2.0f,
                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReaderFontFamily.entries.forEach { family ->
                    val selected = settings.fontFamily == family
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setFontFamily(family) },
                        label = {
                            Text(
                                text = family.titleRu,
                                fontFamily = if (family == ReaderFontFamily.SERIF) FontFamily.Serif else FontFamily.SansSerif
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = palette.surfaceElevated,
                            selectedContainerColor = palette.refBadgeBg,
                            selectedLabelColor = palette.accent
                        ),
                        border = null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // === Подсветка ссылок и экран ===
        SettingsCard(title = "Подсветка и экран", palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Выделять стихи со ссылками", color = palette.textPrimary, fontSize = 14.sp)
                    Text(
                        "Цветная полоска, подсветка и число связей",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = settings.highlightCrossRefs,
                    onCheckedChange = { viewModel.setHighlightCrossRefs(it) }
                )
            }

            if (settings.highlightCrossRefs) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Яркость выделения", color = palette.textSecondary, fontSize = 13.sp)
                    Text("${(settings.highlightIntensity * 100).toInt()}%", color = palette.accent, fontSize = 13.sp)
                }
                Slider(
                    value = settings.highlightIntensity,
                    onValueChange = { viewModel.setHighlightIntensity(it) },
                    valueRange = 0.15f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                )
            }

            HorizontalDivider(color = palette.divider, modifier = Modifier.padding(vertical = 8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Не гасить экран при чтении", color = palette.textPrimary, fontSize = 14.sp)
                    Text("Дисплей остаётся включённым", color = palette.textSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = settings.keepScreenOn,
                    onCheckedChange = { viewModel.setKeepScreenOn(it) }
                )
            }
        }

        // === Статистика базы и импорт FB2 ===
        SettingsCard(title = "База текста и ссылок", palette = palette) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Storage,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (status.isDemo) "Демо-набор перекрёстных ссылок" else "Подключена внешняя база ссылок",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(8.dp))
            StatLine("Загружено книг:", "${books.size}", palette)
            StatLine("Перекрёстных связей:", "${status.totalRefs}", palette)
            StatLine("Стихов со ссылками:", "${status.totalVerses}", palette)
            StatLine("Источник ссылок:", status.sourceName, palette)
            StatLine(
                "Схема Псалмов:",
                if (status.psalmScheme == "synodal_lxx") "Синодальная (LXX)" else "Без пересчёта",
                palette
            )
            if (status.builtAt.isNotBlank()) {
                StatLine("Собрано:", status.builtAt, palette)
            }
            if (status.isDemo) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Чтобы загрузить 185 000+ связей, положите TSV/CSV файл в папку data/ репозитория и пересоберите APK через GitHub Actions.",
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onImportFb2Click,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Импортировать другой .fb2 с телефона")
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsCard(
    title: String,
    palette: BiblePalette,
    content: @Composable () -> Unit
) {
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.6.dp, palette.divider, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                color = palette.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, palette: BiblePalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = palette.textSecondary, fontSize = 12.5.sp)
        Text(
            text = value,
            color = palette.textPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun EmptySectionPlaceholder(
    icon: ImageVector,
    title: String,
    subtitle: String,
    palette: BiblePalette
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}
