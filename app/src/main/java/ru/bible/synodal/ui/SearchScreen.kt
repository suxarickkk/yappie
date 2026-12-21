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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.bible.synodal.data.BibleBooks
import ru.bible.synodal.data.Testament
import ru.bible.synodal.ui.theme.BiblePalette
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onJumpToVerse: (Int) -> Unit
) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val testamentFilter by viewModel.searchTestamentFilter.collectAsStateWithLifecycle()
    val bookIdFilter by viewModel.searchBookIdFilter.collectAsStateWithLifecycle()
    val searchResponse by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()

    var showBookPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Шапка поиска
        Surface(color = palette.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Поиск",
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    placeholder = { Text("Слово, фраза или ссылка (напр. Ин 3:16)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.accent
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Очистить",
                                    tint = palette.textSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                // Фильтры по Завету и книге
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = testamentFilter == null && bookIdFilter == null,
                        onClick = {
                            viewModel.onSearchTestamentFilterChanged(null)
                            viewModel.onSearchBookFilterChanged(null)
                        },
                        label = { Text("Все книги", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = palette.surfaceElevated,
                            selectedContainerColor = palette.refBadgeBg,
                            selectedLabelColor = palette.accent
                        ),
                        border = null
                    )
                    FilterChip(
                        selected = testamentFilter == Testament.OT.code && bookIdFilter == null,
                        onClick = {
                            viewModel.onSearchBookFilterChanged(null)
                            viewModel.onSearchTestamentFilterChanged(Testament.OT.code)
                        },
                        label = { Text("Ветхий Завет", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = palette.surfaceElevated,
                            selectedContainerColor = palette.refBadgeBg,
                            selectedLabelColor = palette.accent
                        ),
                        border = null
                    )
                    FilterChip(
                        selected = testamentFilter == Testament.NT.code && bookIdFilter == null,
                        onClick = {
                            viewModel.onSearchBookFilterChanged(null)
                            viewModel.onSearchTestamentFilterChanged(Testament.NT.code)
                        },
                        label = { Text("Новый Завет", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = palette.surfaceElevated,
                            selectedContainerColor = palette.refBadgeBg,
                            selectedLabelColor = palette.accent
                        ),
                        border = null
                    )
                    val bookChipLabel = bookIdFilter?.let { BibleBooks.getById(it)?.shortName } ?: "Выбрать книгу"
                    FilterChip(
                        selected = bookIdFilter != null,
                        onClick = { showBookPicker = true },
                        label = { Text(bookChipLabel, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = palette.surfaceElevated,
                            selectedContainerColor = palette.refBadgeBg,
                            selectedLabelColor = palette.accentSecondary
                        ),
                        border = null
                    )
                }
            }
        }
        HorizontalDivider(color = palette.divider)

        when {
            query.trim().isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.textSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Ищите по всем 77 книгам Библии",
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Примеры: «любовь», «пастырь», «Ин 3:16», «Пс 22», «Мф 5», «Быт 1:1».\nБуквы «е» и «ё» считаются одинаковыми.",
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Карточка быстрого перехода по прямой ссылке (например "Ин 3:16")
                    val direct = searchResponse.directReference
                    if (direct != null) {
                        item(key = "direct_ref") {
                            val targetKey = searchResponse.directPreviewVerse?.verseKey
                                ?: BibleBooks.makeVerseKey(direct.bookId, direct.chapter, direct.verse ?: 1)
                            val label = if (direct.verse != null) {
                                BibleBooks.formatRef(targetKey, short = false)
                            } else {
                                BibleBooks.formatBookChapter(direct.bookId, direct.chapter, short = false)
                            }
                            Surface(
                                color = palette.refBadgeBg,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, palette.accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                    .clickable { onJumpToVerse(targetKey) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Быстрый переход: $label",
                                            color = palette.accent,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val preview = searchResponse.directPreviewVerse?.text?.replace('\n', ' ')
                                        if (!preview.isNullOrEmpty()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = preview,
                                                color = palette.textPrimary,
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowForward,
                                        contentDescription = "Перейти",
                                        tint = palette.accent
                                    )
                                }
                            }
                        }
                    }

                    if (searchResponse.results.isEmpty() && direct == null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Ничего не найдено по запросу «$query».",
                                    color = palette.textSecondary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    } else if (searchResponse.results.isNotEmpty()) {
                        item {
                            Text(
                                text = "Найдено стихов: ${searchResponse.results.size}" +
                                    if (searchResponse.results.size >= 250) " (показаны первые 250)" else "",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        items(searchResponse.results, key = { it.verseKey }) { verse ->
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(0.6.dp, palette.divider, RoundedCornerShape(12.dp))
                                    .clickable { onJumpToVerse(verse.verseKey) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = BibleBooks.formatRef(verse.verseKey, short = false),
                                        color = palette.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = highlightSnippet(
                                            text = verse.text.replace('\n', ' '),
                                            query = query,
                                            palette = palette
                                        ),
                                        color = palette.textPrimary,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Выбор книги для фильтра поиска
    if (showBookPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { showBookPicker = false },
            sheetState = sheetState,
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp)
            ) {
                Text(
                    text = "Поиск по книге",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.onSearchBookFilterChanged(null)
                                    showBookPicker = false
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Все книги",
                                color = if (bookIdFilter == null) palette.accent else palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        }
                        HorizontalDivider(color = palette.divider)
                    }
                    items(books, key = { it.id }) { book ->
                        val isSel = bookIdFilter == book.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.onSearchBookFilterChanged(book.id)
                                    showBookPicker = false
                                }
                                .padding(horizontal = 10.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = book.name,
                                color = if (isSel) palette.accent else palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                text = book.shortName,
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun highlightSnippet(
    text: String,
    query: String,
    palette: BiblePalette
): AnnotatedString {
    val ruLocale = Locale("ru")
    val normText = text.lowercase(ruLocale).replace('ё', 'е')
    if (normText.length != text.length) return AnnotatedString(text)

    val tokens = query.lowercase(ruLocale)
        .replace('ё', 'е')
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 2 }
        .distinct()

    if (tokens.isEmpty()) return AnnotatedString(text)

    return buildAnnotatedString {
        append(text)
        for (token in tokens) {
            var startIdx = 0
            while (startIdx < normText.length) {
                val found = normText.indexOf(token, startIdx)
                if (found == -1) break
                val end = (found + token.length).coerceAtMost(text.length)
                addStyle(
                    style = SpanStyle(
                        background = palette.searchHighlightBg,
                        color = palette.searchHighlightText,
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = found,
                    end = end
                )
                startIdx = found + token.length
            }
        }
    }
}
