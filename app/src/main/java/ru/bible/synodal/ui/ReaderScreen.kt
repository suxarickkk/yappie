package ru.bible.synodal.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import ru.bible.synodal.data.BibleBooks
import ru.bible.synodal.data.CrossRefItem
import ru.bible.synodal.data.ReaderFontFamily
import ru.bible.synodal.data.VerseEntity
import ru.bible.synodal.ui.theme.BiblePalette
import ru.bible.synodal.ui.theme.BookmarkColors
import kotlin.math.abs

@OptIn(FlowPreview::class, ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onOpenToc: () -> Unit
) {
    val rows by viewModel.readerRows.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentPos by viewModel.currentPosition.collectAsStateWithLifecycle()
    val scrollRequest by viewModel.pendingScrollRequest.collectAsStateWithLifecycle()
    val highlightKey by viewModel.activeHighlightKey.collectAsStateWithLifecycle()
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val refChain by viewModel.activeRefChain.collectAsStateWithLifecycle()
    val bookmarkKeys by viewModel.bookmarkKeys.collectAsStateWithLifecycle()
    val noteKeys by viewModel.noteKeys.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var menuVerse by remember { mutableStateOf<Pair<VerseEntity, Int>?>(null) }
    var bookmarkPickerVerseKey by remember { mutableStateOf<Int?>(null) }

    // Выполнение отложенного перехода (восстановление позиции, поиск, оглавление, карта, возврат)
    LaunchedEffect(scrollRequest, rows.size) {
        val req = scrollRequest ?: return@LaunchedEffect
        if (rows.isEmpty()) return@LaunchedEffect
        val safeIndex = req.rowIndex.coerceIn(0, rows.lastIndex)
        val distance = abs(listState.firstVisibleItemIndex - safeIndex)
        if (req.animate && distance in 1..60) {
            listState.animateScrollToItem(safeIndex, req.scrollOffset)
        } else {
            listState.scrollToItem(safeIndex, req.scrollOffset)
        }
        viewModel.consumeScrollRequest(req.token)
    }

    // Автосохранение позиции при скролле (с дебаунсом 450 мс)
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }
            .distinctUntilChanged()
            .debounce(450L)
            .collect { (index, offset) ->
                viewModel.onScrollPositionChanged(index, offset)
            }
    }

    // Гарантированное сохранение позиции при сворачивании приложения
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.persistCurrentPositionNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fontFamily = if (settings.fontFamily == ReaderFontFamily.SERIF) {
        FontFamily.Serif
    } else {
        FontFamily.SansSerif
    }

    val currentBookTitle = remember(currentPos.bookId, currentPos.chapter) {
        BibleBooks.formatBookChapter(currentPos.bookId, currentPos.chapter, short = false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Аккуратная верхняя полоса текущей книги и главы (нажатие открывает Оглавление)
            Surface(
                color = palette.surface,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenToc() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentBookTitle,
                            color = palette.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val bookInfo = BibleBooks.getById(currentPos.bookId)
                        Text(
                            text = buildString {
                                append(bookInfo?.testament?.titleRu ?: "Библия")
                                if (bookInfo != null && !bookInfo.isCanonical) append(" • неканоническая")
                                append(" • стих ${currentPos.verse}")
                            },
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    Surface(
                        color = palette.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Сменить",
                            color = palette.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = palette.divider, thickness = 0.8.dp)

            // Бесконечная лента всех 77 книг
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
            ) {
                items(
                    items = rows,
                    key = { it.stableKey },
                    contentType = { row ->
                        when (row) {
                            is ReaderRow.BookBanner -> 0
                            is ReaderRow.ChapterBanner -> 1
                            is ReaderRow.VerseRow -> 2
                        }
                    }
                ) { row ->
                    when (row) {
                        is ReaderRow.BookBanner -> {
                            BookBannerItem(row = row, palette = palette, fontFamily = fontFamily)
                        }
                        is ReaderRow.ChapterBanner -> {
                            ChapterBannerItem(row = row, palette = palette, fontFamily = fontFamily)
                        }
                        is ReaderRow.VerseRow -> {
                            val v = row.verse
                            VerseRowItem(
                                verse = v,
                                refCount = row.refCount,
                                isHighlightedJump = highlightKey == v.verseKey,
                                isBookmarked = v.verseKey in bookmarkKeys,
                                hasNote = v.verseKey in noteKeys,
                                highlightEnabled = settings.highlightCrossRefs,
                                highlightIntensity = settings.highlightIntensity,
                                fontSizeSp = settings.fontSizeSp,
                                lineHeightMult = settings.lineHeightMultiplier,
                                fontFamily = fontFamily,
                                palette = palette,
                                onTap = {
                                    if (row.refCount > 0) {
                                        viewModel.openCrossRefSheet(v.verseKey, v.text)
                                    }
                                },
                                onLongTap = {
                                    menuVerse = v to row.refCount
                                }
                            )
                        }
                    }
                }
            }
        }

        // Плавающая кнопка пошагового возврата ("Назад к <Книга Гл:Ст>")
        val topBack = backStack.lastOrNull()
        AnimatedVisibility(
            visible = topBack != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
        ) {
            if (topBack != null) {
                val depthSuffix = if (backStack.size > 1) " (${backStack.size})" else ""
                ExtendedFloatingActionButton(
                    onClick = { viewModel.jumpBackStep() },
                    containerColor = palette.surfaceElevated,
                    contentColor = palette.accent,
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад"
                        )
                    },
                    text = {
                        Text(
                            text = "Назад к ${topBack.label}$depthSuffix",
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
    }

    // === Карточка снизу с цепочкой перекрёстных ссылок (А → Б → В) ===
    if (refChain.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeRefSheet() },
            sheetState = sheetState,
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            CrossRefChainSheetContent(
                chain = refChain,
                bookmarkKeys = bookmarkKeys,
                palette = palette,
                fontFamily = fontFamily,
                onBack = { viewModel.popRefChainStep() },
                onSelectChainIndex = { viewModel.jumpToChainIndex(it) },
                onClose = { viewModel.closeRefSheet() },
                onOpenTargetInChain = { targetKey -> viewModel.pushRefChainStep(targetKey) },
                onJumpToText = { targetKey ->
                    viewModel.jumpToVerse(targetKey, "Перекрёстная ссылка")
                },
                onToggleBookmark = { targetKey -> viewModel.toggleBookmark(targetKey) }
            )
        }
    }

    // === Меню по долгому тапу на любой стих ===
    val selectedForMenu = menuVerse
    if (selectedForMenu != null) {
        val (verse, refCount) = selectedForMenu
        val refLabel = BibleBooks.formatRef(verse.verseKey, short = true)
        val isBookmarked = verse.verseKey in bookmarkKeys
        val hasNote = verse.verseKey in noteKeys
        val menuSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { menuVerse = null },
            sheetState = menuSheetState,
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = refLabel,
                    color = palette.accent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = verse.text.replace('\n', ' '),
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider)
                Spacer(Modifier.height(6.dp))

                ActionSheetRow(
                    icon = Icons.Rounded.ContentCopy,
                    title = "Копировать стих",
                    palette = palette
                ) {
                    clipboard.setText(AnnotatedString("$refLabel — ${verse.text}"))
                    viewModel.showToast("Скопировано: $refLabel")
                    menuVerse = null
                }

                ActionSheetRow(
                    icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    title = if (isBookmarked) "Убрать закладку" else "Добавить в закладки (выбрать цвет)",
                    palette = palette
                ) {
                    val key = verse.verseKey
                    menuVerse = null
                    if (isBookmarked) {
                        viewModel.removeBookmark(key)
                    } else {
                        bookmarkPickerVerseKey = key
                    }
                }

                ActionSheetRow(
                    icon = Icons.Rounded.EditNote,
                    title = if (hasNote) "Редактировать заметку" else "Создать заметку к стиху",
                    palette = palette
                ) {
                    val key = verse.verseKey
                    menuVerse = null
                    viewModel.openNoteEditor(key)
                }

                if (refCount > 0) {
                    ActionSheetRow(
                        icon = Icons.Rounded.Link,
                        title = "Открыть перекрёстные ссылки ($refCount)",
                        palette = palette
                    ) {
                        val key = verse.verseKey
                        val txt = verse.text
                        menuVerse = null
                        viewModel.openCrossRefSheet(key, txt)
                    }
                }
            }
        }
    }

    // === Компактный выбор цвета и тега при добавлении закладки ===
    val bmKey = bookmarkPickerVerseKey
    if (bmKey != null) {
        BookmarkColorSheet(
            reference = BibleBooks.formatRef(bmKey, short = true),
            palette = palette,
            onDismiss = { bookmarkPickerVerseKey = null },
            onSave = { colorIdx, tag ->
                viewModel.saveBookmark(bmKey, colorIdx, tag)
                bookmarkPickerVerseKey = null
            }
        )
    }
}

@Composable
private fun BookBannerItem(
    row: ReaderRow.BookBanner,
    palette: BiblePalette,
    fontFamily: FontFamily
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 10.dp, start = 16.dp, end = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.bookBannerBg)
            .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = buildString {
                append(row.book.testament.titleRu.uppercase())
                if (!row.book.isCanonical) append(" • НЕКАНОНИЧЕСКАЯ")
            },
            color = palette.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.1.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = row.book.name,
            color = palette.bookBannerText,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily
        )
    }
}

@Composable
private fun ChapterBannerItem(
    row: ReaderRow.ChapterBanner,
    palette: BiblePalette,
    fontFamily: FontFamily
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Глава ${row.chapter}",
            color = palette.accent,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily
        )
        Spacer(Modifier.width(12.dp))
        HorizontalDivider(color = palette.divider, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VerseRowItem(
    verse: VerseEntity,
    refCount: Int,
    isHighlightedJump: Boolean,
    isBookmarked: Boolean,
    hasNote: Boolean,
    highlightEnabled: Boolean,
    highlightIntensity: Float,
    fontSizeSp: Float,
    lineHeightMult: Float,
    fontFamily: FontFamily,
    palette: BiblePalette,
    onTap: () -> Unit,
    onLongTap: () -> Unit
) {
    val hasRefs = refCount > 0 && highlightEnabled
    val bgColor = when {
        isHighlightedJump -> palette.jumpHighlight
        hasRefs -> palette.refBackgroundTint.copy(alpha = 0.045f + 0.075f * highlightIntensity)
        else -> Color.Transparent
    }
    val barColor = if (hasRefs) {
        palette.refBarColor.copy(alpha = 0.35f + 0.6f * highlightIntensity)
    } else {
        Color.Transparent
    }

    val startPadding = if (verse.isPoetry) 26.dp else 14.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(bgColor)
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongTap
            )
            .padding(end = 14.dp)
    ) {
        // Левая цветовая полоска для стихов с перекрёстными ссылками
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .fillMaxHeight()
                .background(barColor)
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = startPadding, top = 4.5.dp, bottom = 4.5.dp),
            verticalAlignment = Alignment.Top
        ) {
            val verseAnnotated = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = if (hasRefs) palette.accent else palette.verseNumber,
                        fontWeight = if (hasRefs) FontWeight.Bold else FontWeight.Medium,
                        fontSize = (fontSizeSp * 0.72f).coerceAtLeast(11f).sp
                    )
                ) {
                    append("${verse.verse} ")
                }
                withStyle(
                    SpanStyle(
                        color = palette.textPrimary,
                        fontSize = fontSizeSp.sp,
                        fontFamily = fontFamily
                    )
                ) {
                    append(verse.text)
                }
            }

            Text(
                text = verseAnnotated,
                lineHeight = (fontSizeSp * lineHeightMult).sp,
                modifier = Modifier.weight(1f)
            )

            // Компактные индикаторы справа (ссылки, закладка, заметка)
            if ((hasRefs) || isBookmarked || hasNote) {
                Column(
                    modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (hasRefs) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.refBadgeBg.copy(alpha = 0.55f + 0.45f * highlightIntensity))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = refCount.toString(),
                                color = palette.refBadgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (isBookmarked || hasNote) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (isBookmarked) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = "Закладка",
                                    tint = Color(0xFFE5B84B),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (hasNote) {
                                Icon(
                                    imageVector = Icons.Rounded.EditNote,
                                    contentDescription = "Заметка",
                                    tint = palette.accentSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrossRefChainSheetContent(
    chain: List<RefChainStep>,
    bookmarkKeys: Set<Int>,
    palette: BiblePalette,
    fontFamily: FontFamily,
    onBack: () -> Unit,
    onSelectChainIndex: (Int) -> Unit,
    onClose: () -> Unit,
    onOpenTargetInChain: (Int) -> Unit,
    onJumpToText: (Int) -> Unit,
    onToggleBookmark: (Int) -> Unit
) {
    val current = chain.last()
    val isBookmarked = current.verseKey in bookmarkKeys

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 540.dp)
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        // Шапка: кнопка пошагового возврата внутри карточки + закрытие
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (chain.size > 1) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад в цепочке",
                        tint = palette.accent
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = current.reference,
                color = palette.accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onToggleBookmark(current.verseKey) }, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "Закладка",
                    tint = if (isBookmarked) Color(0xFFE5B84B) else palette.textSecondary
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    tint = palette.textSecondary
                )
            }
        }

        // Цепочка переходов А → Б → В
        if (chain.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                chain.forEachIndexed { idx, step ->
                    val isLast = idx == chain.lastIndex
                    Surface(
                        color = if (isLast) palette.refBadgeBg else palette.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable(enabled = !isLast) { onSelectChainIndex(idx) }
                    ) {
                        Text(
                            text = step.reference,
                            color = if (isLast) palette.refBadgeText else palette.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (!isLast) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Текст текущего стиха + кнопка «Перейти к тексту»
        Surface(
            color = palette.surfaceElevated,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = current.verseText,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontFamily = fontFamily,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { onJumpToText(current.verseKey) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Перейти к тексту", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = if (current.isLoading) "Загрузка связей…" else "Перекрёстные ссылки (${current.refs.size})",
            color = palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))

        when {
            current.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.5.dp)
                }
            }
            current.refs.isEmpty() -> {
                Text(
                    text = "Для этого стиха в загруженной базе нет перекрёстных ссылок.",
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(current.refs, key = { it.targetKey }) { item ->
                        CrossRefListCard(
                            item = item,
                            palette = palette,
                            onClick = { onOpenTargetInChain(item.targetKey) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CrossRefListCard(
    item: CrossRefItem,
    palette: BiblePalette,
    onClick: () -> Unit
) {
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.reference,
                    color = palette.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    color = palette.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "вес ${item.weight}",
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = item.preview,
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    palette: BiblePalette,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 15.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookmarkColorSheet(
    reference: String,
    palette: BiblePalette,
    onDismiss: () -> Unit,
    onSave: (colorIndex: Int, tag: String) -> Unit
) {
    var selectedColor by remember { mutableIntStateOf(0) }
    var tag by remember { mutableStateOf("") }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Закладка: $reference",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Spacer(Modifier.height(14.dp))
            Text("Цвет метки", color = palette.textSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BookmarkColors.forEachIndexed { idx, (name, color) ->
                    val selected = idx == selectedColor
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) palette.textPrimary else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { selectedColor = idx }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = tag,
                onValueChange = { tag = it },
                label = { Text("Тег (необязательно, например: Утешение)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Отмена") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { onSave(selectedColor, tag) }) {
                    Text("Сохранить")
                }
            }
        }
    }
}
