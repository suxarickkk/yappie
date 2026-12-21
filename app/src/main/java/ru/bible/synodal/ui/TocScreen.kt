package ru.bible.synodal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.bible.synodal.data.BibleBooks
import ru.bible.synodal.data.BookEntity
import ru.bible.synodal.data.Testament
import ru.bible.synodal.ui.theme.BiblePalette

private enum class TocSection(val title: String) {
    OT_CANON("ВЗ (канон.)"),
    OT_NONCANON("Неканон."),
    NT("Новый Завет")
}

@Composable
fun TocScreen(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onJumpToVerse: (Int) -> Unit
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val currentPos by viewModel.currentPosition.collectAsStateWithLifecycle()

    var section by remember { mutableStateOf(TocSection.OT_CANON) }
    var selectedBook by remember { mutableStateOf<BookEntity?>(null) }
    var selectedChapter by remember { mutableStateOf<Int?>(null) }

    var chapters by remember { mutableStateOf<List<Int>>(emptyList()) }
    var verseNumbers by remember { mutableStateOf<List<Int>>(emptyList()) }
    var isLoadingSub by remember { mutableStateOf(false) }

    LaunchedEffect(selectedBook) {
        val b = selectedBook ?: return@LaunchedEffect
        isLoadingSub = true
        chapters = viewModel.getChaptersForBook(b.id)
        isLoadingSub = false
    }

    LaunchedEffect(selectedBook, selectedChapter) {
        val b = selectedBook ?: return@LaunchedEffect
        val ch = selectedChapter ?: return@LaunchedEffect
        isLoadingSub = true
        verseNumbers = viewModel.getVerseNumbersForChapter(b.id, ch)
        isLoadingSub = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Шапка с навигацией назад (Стихи -> Главы -> Книги)
        Surface(color = palette.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedBook != null) {
                    IconButton(
                        onClick = {
                            if (selectedChapter != null) {
                                selectedChapter = null
                            } else {
                                selectedBook = null
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tint = palette.accent
                        )
                    }
                } else {
                    Spacer(Modifier.width(6.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    val title = when {
                        selectedBook != null && selectedChapter != null ->
                            "${selectedBook!!.name} • Глава $selectedChapter"
                        selectedBook != null -> selectedBook!!.name
                        else -> "Оглавление"
                    }
                    val subtitle = when {
                        selectedBook != null && selectedChapter != null -> "Выберите стих"
                        selectedBook != null -> "Выберите главу (${selectedBook!!.chapterCount})"
                        else -> "Всего книг в файле: ${books.size}"
                    }
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
        HorizontalDivider(color = palette.divider)

        val curBook = selectedBook
        val curChapter = selectedChapter

        when {
            curBook == null -> {
                // === Уровень 1: Выбор раздела и книги ===
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TocSection.entries.forEach { sec ->
                        val selected = sec == section
                        FilterChip(
                            selected = selected,
                            onClick = { section = sec },
                            label = { Text(sec.title, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.surfaceElevated,
                                labelColor = palette.textSecondary,
                                selectedContainerColor = palette.refBadgeBg,
                                selectedLabelColor = palette.accent
                            ),
                            border = null
                        )
                    }
                }

                val filteredBooks = remember(books, section) {
                    books.filter { b ->
                        when (section) {
                            TocSection.OT_CANON -> b.testament == Testament.OT.code && b.isCanonical
                            TocSection.OT_NONCANON -> b.testament == Testament.OT.code && !b.isCanonical
                            TocSection.NT -> b.testament == Testament.NT.code
                        }
                    }
                }

                if (filteredBooks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (section == TocSection.OT_NONCANON) {
                                "В загруженном файле FB2 не найдены неканонические книги. Можно импортировать полный 77-книжный Синодальный перевод в разделе «Ещё → Настройки»."
                            } else {
                                "Список книг пуст."
                            },
                            color = palette.textSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredBooks, key = { it.id }) { book ->
                            val isCurrent = currentPos.bookId == book.id
                            Surface(
                                color = if (isCurrent) palette.refBadgeBg.copy(alpha = 0.55f) else palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (isCurrent) 1.dp else 0.6.dp,
                                        color = if (isCurrent) palette.accent.copy(alpha = 0.5f) else palette.divider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        selectedBook = book
                                        selectedChapter = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = palette.surfaceVariant,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = book.shortName,
                                            color = if (isCurrent) palette.accent else palette.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = book.name,
                                            color = palette.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Глав: ${book.chapterCount} • Стихов: ${book.verseCount}",
                                            color = palette.textSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            curChapter == null -> {
                // === Уровень 2: Сетка глав выбранной книги ===
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Нажмите на номер главы:",
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                        OutlinedButton(
                            onClick = { onJumpToVerse(curBook.firstVerseKey) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("В начало книги", fontSize = 12.sp)
                        }
                    }

                    if (isLoadingSub) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 58.dp),
                            contentPadding = PaddingValues(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(chapters, key = { it }) { ch ->
                                val isCurrentCh = currentPos.bookId == curBook.id && currentPos.chapter == ch
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1.1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCurrentCh) palette.refBadgeBg else palette.surface)
                                        .border(
                                            width = if (isCurrentCh) 1.4.dp else 0.7.dp,
                                            color = if (isCurrentCh) palette.accent else palette.divider,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { selectedChapter = ch },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = ch.toString(),
                                        color = if (isCurrentCh) palette.accent else palette.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = if (isCurrentCh) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // === Уровень 3: Сетка стихов выбранной главы ===
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Стихи главы $curChapter:",
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                        OutlinedButton(
                            onClick = {
                                val firstV = verseNumbers.firstOrNull() ?: 1
                                onJumpToVerse(BibleBooks.makeVerseKey(curBook.id, curChapter, firstV))
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("Открыть с 1-го стиха", fontSize = 12.sp)
                        }
                    }

                    if (isLoadingSub) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 54.dp),
                            contentPadding = PaddingValues(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(verseNumbers, key = { it }) { vNum ->
                                val isCurVerse = currentPos.bookId == curBook.id &&
                                    currentPos.chapter == curChapter &&
                                    currentPos.verse == vNum
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1.1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCurVerse) palette.refBadgeBg else palette.surface)
                                        .border(
                                            width = if (isCurVerse) 1.4.dp else 0.7.dp,
                                            color = if (isCurVerse) palette.accent else palette.divider,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            onJumpToVerse(
                                                BibleBooks.makeVerseKey(curBook.id, curChapter, vNum)
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = vNum.toString(),
                                        color = if (isCurVerse) palette.accent else palette.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = if (isCurVerse) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
