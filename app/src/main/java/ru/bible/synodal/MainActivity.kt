package ru.bible.synodal

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.bible.synodal.data.BibleBooks
import ru.bible.synodal.ui.AppLoadState
import ru.bible.synodal.ui.AppTab
import ru.bible.synodal.ui.CrossRefMapScreen
import ru.bible.synodal.ui.MainViewModel
import ru.bible.synodal.ui.MoreScreen
import ru.bible.synodal.ui.ReaderScreen
import ru.bible.synodal.ui.SearchScreen
import ru.bible.synodal.ui.TocScreen
import ru.bible.synodal.ui.theme.BiblePalette
import ru.bible.synodal.ui.theme.BibleTheme
import ru.bible.synodal.ui.theme.LocalBiblePalette

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            BibleTheme(mode = settings.themeMode) {
                val palette = LocalBiblePalette.current

                // Автоматическая подстройка системной статус-панели под тему
                DisposableEffect(palette.isDark) {
                    val style = if (palette.isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    onDispose {}
                }

                // Настройка «не гасить экран при чтении»
                DisposableEffect(settings.keepScreenOn) {
                    if (settings.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    onDispose {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                BibleAppRoot(viewModel = viewModel, palette = palette)
            }
        }
    }
}

@Composable
private fun BibleAppRoot(
    viewModel: MainViewModel,
    palette: BiblePalette
) {
    val loadState by viewModel.loadState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val editingNoteKey by viewModel.editingNoteVerseKey.collectAsStateWithLifecycle()
    val editingNoteInitial by viewModel.editingNoteInitialText.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    val fb2Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFb2(uri)
        }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    when (val state = loadState) {
        is AppLoadState.Loading -> {
            LoadingBibleScreen(state = state, palette = palette)
        }
        is AppLoadState.MissingBible -> {
            MissingBibleScreen(
                palette = palette,
                onPickFile = { fb2Picker.launch(arrayOf("*/*")) }
            )
        }
        is AppLoadState.Error -> {
            ErrorBibleScreen(
                message = state.message,
                palette = palette,
                onRetry = { viewModel.initializeBible() },
                onPickFile = { fb2Picker.launch(arrayOf("*/*")) }
            )
        }
        is AppLoadState.Ready -> {
            Scaffold(
                containerColor = palette.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    val isMapTab = selectedTab == AppTab.MAP
                    NavigationBar(
                        containerColor = if (isMapTab) Color(0xFF06080F) else palette.bottomBarBg,
                        tonalElevation = 0.dp
                    ) {
                        val tabs = listOf(
                            AppTab.READ to Icons.Rounded.MenuBook,
                            AppTab.MAP to Icons.Rounded.Hub,
                            AppTab.TOC to Icons.Rounded.List,
                            AppTab.SEARCH to Icons.Rounded.Search,
                            AppTab.MORE to Icons.Rounded.MoreHoriz
                        )
                        tabs.forEach { (tab, icon) ->
                            val selected = tab == selectedTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = if (isMapTab) Color(0xFF6CD3FF) else palette.accent,
                                    selectedTextColor = if (isMapTab) Color(0xFF6CD3FF) else palette.accent,
                                    indicatorColor = if (isMapTab) Color(0xFF142136) else palette.surfaceVariant,
                                    unselectedIconColor = if (isMapTab) Color(0xFF7D8AA8) else palette.textSecondary,
                                    unselectedTextColor = if (isMapTab) Color(0xFF7D8AA8) else palette.textSecondary
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        AppTab.READ -> ReaderScreen(
                            viewModel = viewModel,
                            palette = palette,
                            onOpenToc = { viewModel.selectTab(AppTab.TOC) }
                        )
                        AppTab.MAP -> CrossRefMapScreen(
                            viewModel = viewModel,
                            palette = palette,
                            onJumpToVerse = { key -> viewModel.jumpToVerse(key, "Карта связей") }
                        )
                        AppTab.TOC -> TocScreen(
                            viewModel = viewModel,
                            palette = palette,
                            onJumpToVerse = { key -> viewModel.jumpToVerse(key, "Оглавление") }
                        )
                        AppTab.SEARCH -> SearchScreen(
                            viewModel = viewModel,
                            palette = palette,
                            onJumpToVerse = { key -> viewModel.jumpToVerse(key, "Поиск") }
                        )
                        AppTab.MORE -> MoreScreen(
                            viewModel = viewModel,
                            palette = palette,
                            onImportFb2Click = { fb2Picker.launch(arrayOf("*/*")) },
                            onJumpToVerse = { key, source -> viewModel.jumpToVerse(key, source) }
                        )
                    }
                }
            }
        }
    }

    // Общий диалог создания / редактирования заметки
    val noteKey = editingNoteKey
    if (noteKey != null) {
        NoteEditorDialog(
            verseKey = noteKey,
            initialText = editingNoteInitial,
            palette = palette,
            onDismiss = { viewModel.closeNoteEditor() },
            onSave = { text -> viewModel.saveNote(noteKey, text) }
        )
    }
}

@Composable
private fun LoadingBibleScreen(
    state: AppLoadState.Loading,
    palette: BiblePalette
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Библия",
                    color = palette.accent,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Первичная индексация текста для мгновенного поиска и оффлайн-чтения",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                LinearProgressIndicator(
                    progress = { (state.percent / 100f).coerceIn(0f, 1f) },
                    color = palette.accent,
                    trackColor = palette.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.bookName,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${state.percent}%",
                        color = palette.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (state.versesCount > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Распознано стихов: ${state.versesCount}",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MissingBibleScreen(
    palette: BiblePalette,
    onPickFile: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Нужен файл bible.fb2",
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Встроенный файл app/src/main/assets/bible.fb2 не найден в этой сборке. Вы можете выбрать файл Библии (.fb2) прямо с телефона.",
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onPickFile,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Выбрать .fb2 с телефона")
                }
            }
        }
    }
}

@Composable
private fun ErrorBibleScreen(
    message: String,
    palette: BiblePalette,
    onRetry: () -> Unit,
    onPickFile: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Не удалось загрузить текст",
                    color = palette.danger,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Button(onClick = onRetry) { Text("Повторить") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onPickFile) { Text("Выбрать другой .fb2") }
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    verseKey: Int,
    initialText: String,
    palette: BiblePalette,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember(verseKey, initialText) { mutableStateOf(initialText) }
    val ref = BibleBooks.formatRef(verseKey, short = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = {
            Text("Заметка: $ref", fontWeight = FontWeight.SemiBold)
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Запишите мысль или комментарий…") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            Row {
                if (initialText.isNotBlank()) {
                    TextButton(onClick = { onSave("") }) {
                        Text("Удалить", color = palette.danger)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }
            }
        }
    )
}
