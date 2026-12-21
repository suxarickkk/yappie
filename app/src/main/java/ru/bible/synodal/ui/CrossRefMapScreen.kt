package ru.bible.synodal.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.bible.synodal.data.ArcGraphData
import ru.bible.synodal.data.BibleBooks
import ru.bible.synodal.data.CrossRefItem
import ru.bible.synodal.ui.theme.BiblePalette
import java.util.Locale
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private enum class ArcFilterMode(val title: String) {
    ALL("Все"),
    OT_NT("ВЗ ↔ НЗ"),
    OT_OT("ВЗ ↔ ВЗ"),
    NT_NT("НЗ ↔ НЗ")
}

private data class CosmicStar(
    val xFrac: Float,
    val yFrac: Float,
    val radiusPx: Float,
    val alpha: Float
)

private data class ArcFlight(
    val fromNormX: Float,
    val toNormX: Float,
    val targetKey: Int,
    val color: Color
)

private data class SelectedNodeInfo(
    val verseKey: Int,
    val normX: Float,
    val verseText: String,
    val refs: List<CrossRefItem>,
    val isLoading: Boolean
)

private data class CachedViewportLayer(
    val bitmap: ImageBitmap,
    val zoom: Float,
    val panX: Float,
    val panY: Float,
    val filterMode: ArcFilterMode,
    val bookFilter: Int?,
    val threshold: Float,
    val totalMatchingCount: Int
)

private val MAJOR_BOOK_LABELS = setOf(
    1, 2, 5, 9, 13, 21, 22, 23, 28, 29, 33, 34, 46,
    51, 52, 53, 54, 55, 63, 64, 66, 76, 77
)

private const val MAX_ZOOM = 25f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrossRefMapScreen(
    viewModel: MainViewModel,
    palette: BiblePalette,
    onJumpToVerse: (Int) -> Unit
) {
    val arcData by viewModel.arcGraphData.collectAsStateWithLifecycle()
    val isLoading by viewModel.isArcLoading.collectAsStateWithLifecycle()
    val status by viewModel.crossRefStatus.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.ensureArcDataLoaded()
    }

    val stars = remember {
        val rnd = Random(42L)
        List(140) {
            CosmicStar(
                xFrac = rnd.nextFloat(),
                yFrac = rnd.nextFloat(),
                radiusPx = 0.7f + rnd.nextFloat() * 1.9f,
                alpha = 0.14f + rnd.nextFloat() * 0.55f
            )
        }
    }

    var filterMode by remember { mutableStateOf(ArcFilterMode.ALL) }
    var selectedBookId by remember { mutableStateOf<Int?>(null) }
    var densityThreshold by remember { mutableFloatStateOf(0.25f) }
    var showThresholdSlider by remember { mutableStateOf(false) }
    var showBookPicker by remember { mutableStateOf(false) }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    var cachedLayer by remember { mutableStateOf<CachedViewportLayer?>(null) }
    var isRenderingLayer by remember { mutableStateOf(false) }

    var selectedNode by remember { mutableStateOf<SelectedNodeInfo?>(null) }
    var activeFlight by remember { mutableStateOf<ArcFlight?>(null) }
    val flightProgress = remember { Animatable(0f) }

    LaunchedEffect(arcData, filterMode, selectedBookId, densityThreshold, canvasSize, zoom, panX, panY) {
        val data = arcData ?: return@LaunchedEffect
        if (canvasSize.width < 50 || canvasSize.height < 50) return@LaunchedEffect
        if (cachedLayer != null) {
            delay(100L)
        }
        isRenderingLayer = true
        val built = withContext(Dispatchers.Default) {
            buildViewportVectorLayer(
                data = data,
                screenW = canvasSize.width,
                screenH = canvasSize.height,
                zoom = zoom,
                panX = panX,
                panY = panY,
                filterMode = filterMode,
                bookFilter = selectedBookId,
                threshold = densityThreshold
            )
        }
        cachedLayer = built
        isRenderingLayer = false
    }

    LaunchedEffect(activeFlight) {
        val flight = activeFlight ?: return@LaunchedEffect
        flightProgress.snapTo(0f)
        flightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 880, easing = FastOutSlowInEasing)
        )
        delay(120L)
        activeFlight = null
        selectedNode = null
        onJumpToVerse(flight.targetKey)
    }

    fun clampPan(newZoom: Float, rx: Float, ry: Float): Pair<Float, Float> {
        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        if (w <= 0f || h <= 0f || newZoom <= 1.001f) return 0f to 0f
        val maxPanX = (w * (newZoom - 1f)) * 0.54f
        val maxPanY = (h * (newZoom - 1f)) * 0.42f
        return rx.coerceIn(-maxPanX, maxPanX) to ry.coerceIn(-maxPanY, maxPanY)
    }

    fun resetView() {
        zoom = 1f
        panX = 0f
        panY = 0f
    }

    fun selectVerseAtScreenX(tapScreenX: Float) {
        val data = arcData ?: return
        val w = canvasSize.width.toFloat()
        if (w <= 0f) return
        val worldX = (tapScreenX - w * 0.5f - panX) / zoom + w * 0.5f
        val padX = w * 0.03f
        val usableW = (w - 2f * padX).coerceAtLeast(1f)
        val normTap = ((worldX - padX) / usableW).coerceIn(0f, 1f)

        val picked = findNearestActiveVerse(
            data = data,
            targetNormX = normTap,
            filterMode = filterMode,
            bookFilter = selectedBookId,
            threshold = densityThreshold
        ) ?: return

        val verseKey = picked.first
        val normX = picked.second
        selectedNode = SelectedNodeInfo(
            verseKey = verseKey,
            normX = normX,
            verseText = "Загрузка стиха…",
            refs = emptyList(),
            isLoading = true
        )

        scope.launch {
            val verse = viewModel.getVerseTextByKey(verseKey)
            val refs = viewModel.getCrossRefsPreview(verseKey, limit = 60)
            if (selectedNode?.verseKey == verseKey) {
                selectedNode = SelectedNodeInfo(
                    verseKey = verseKey,
                    normX = normX,
                    verseText = verse?.text?.replace('\n', ' ')
                        ?: "Текст стиха отсутствует в текущем файле FB2",
                    refs = refs,
                    isLoading = false
                )
            }
        }
    }

    val latestZoom by rememberUpdatedState(zoom)
    val latestPanX by rememberUpdatedState(panX)
    val latestPanY by rememberUpdatedState(panY)
    val latestSize by rememberUpdatedState(canvasSize)
    val latestData by rememberUpdatedState(arcData)
    val latestFlight by rememberUpdatedState(activeFlight)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF05060B),
                        Color(0xFF080B14),
                        Color(0xFF0B0E17)
                    )
                )
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                        if (latestFlight != null) return@detectTransformGestures
                        val w = latestSize.width.toFloat()
                        val h = latestSize.height.toFloat()
                        val oldZoom = latestZoom
                        val newZoom = (oldZoom * gestureZoom).coerceIn(1f, MAX_ZOOM)
                        val ratio = newZoom / oldZoom
                        val cx = w * 0.5f
                        val cy = h * 0.5f
                        val rawPanX = (latestPanX + cx - centroid.x) * ratio + centroid.x - cx + pan.x
                        val rawPanY = (latestPanY + cy - centroid.y) * ratio + centroid.y - cy + pan.y
                        val (clampedX, clampedY) = clampPan(newZoom, rawPanX, rawPanY)
                        zoom = newZoom
                        panX = clampedX
                        panY = clampedY
                    }
                }
                .pointerInput(filterMode, selectedBookId, densityThreshold, arcData) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (latestFlight != null) return@detectTapGestures
                            val w = latestSize.width.toFloat()
                            val h = latestSize.height.toFloat()
                            val targetZoom = when {
                                latestZoom < 2.4f -> 4.0f
                                latestZoom < 7.0f -> 10.0f
                                latestZoom < 16.0f -> 20.0f
                                else -> 1f
                            }
                            if (targetZoom == 1f) {
                                resetView()
                            } else {
                                val ratio = targetZoom / latestZoom
                                val cx = w * 0.5f
                                val cy = h * 0.5f
                                val rawX = (latestPanX + cx - tap.x) * ratio + tap.x - cx
                                val rawY = (latestPanY + cy - tap.y) * ratio + tap.y - cy
                                val (clampedX, clampedY) = clampPan(targetZoom, rawX, rawY)
                                zoom = targetZoom
                                panX = clampedX
                                panY = clampedY
                            }
                        },
                        onTap = { tap ->
                            if (latestFlight != null || latestData == null) return@detectTapGestures
                            selectVerseAtScreenX(tap.x)
                        }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val padX = w * 0.03f
            val usableW = (w - 2f * padX).coerceAtLeast(1f)
            val horizonY = h * 0.50f
            val maxArcHeight = (h * 0.42f).coerceAtLeast(80f)

            fun toScreenX(normX: Float): Float {
                val worldX = padX + normX * usableW
                return (worldX - w * 0.5f) * zoom + w * 0.5f + panX
            }

            fun toScreenY(worldY: Float): Float {
                return (worldY - h * 0.5f) * zoom + h * 0.5f + panY
            }

            val screenHorizonY = toScreenY(horizonY)

            for (st in stars) {
                drawCircle(
                    color = Color(0xFFD6E4FF).copy(alpha = st.alpha),
                    radius = st.radiusPx,
                    center = Offset(st.xFrac * w, st.yFrac * h)
                )
            }

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF1F4C8A).copy(alpha = 0.16f),
                        Color(0xFF56C2F5).copy(alpha = 0.14f),
                        Color(0xFF4F2B7A).copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    startY = screenHorizonY - h * 0.14f,
                    endY = screenHorizonY + h * 0.14f
                ),
                topLeft = Offset(0f, screenHorizonY - h * 0.14f),
                size = Size(w, h * 0.28f)
            )

            val isDimmed = selectedNode != null || activeFlight != null

            val layer = cachedLayer
            val layerExactMatch = layer != null &&
                layer.filterMode == filterMode &&
                layer.bookFilter == selectedBookId &&
                abs(layer.threshold - densityThreshold) < 0.001f &&
                abs(layer.zoom - zoom) < 0.004f &&
                abs(layer.panX - panX) < 1.5f &&
                abs(layer.panY - panY) < 1.5f

            if (layerExactMatch && layer != null) {
                drawImage(
                    image = layer.bitmap,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    alpha = if (isDimmed) 0.22f else 1f
                )
            } else {
                val data = arcData
                if (data != null) {
                    drawLiveVectorPreview(
                        data = data,
                        w = w,
                        h = h,
                        screenHorizonY = screenHorizonY,
                        maxArcHeight = maxArcHeight * min(zoom, 8f),
                        filterMode = filterMode,
                        bookFilter = selectedBookId,
                        threshold = densityThreshold,
                        dimFactor = if (isDimmed) 0.22f else 1f,
                        toScreenX = ::toScreenX
                    )
                }
            }

            drawLine(
                color = Color(0xFF7EC8FF).copy(alpha = if (isDimmed) 0.35f else 0.78f),
                start = Offset(toScreenX(0f).coerceAtLeast(0f), screenHorizonY),
                end = Offset(toScreenX(1f).coerceAtMost(w), screenHorizonY),
                strokeWidth = 1.6f
            )

            val data = arcData
            if (data != null) {
                val ntX = toScreenX(data.bookStartX[51])
                if (ntX in -10f..(w + 10f)) {
                    drawLine(
                        color = Color(0xFFFFD87A).copy(alpha = 0.88f),
                        start = Offset(ntX, screenHorizonY - 12f),
                        end = Offset(ntX, screenHorizonY + 12f),
                        strokeWidth = 2.4f
                    )
                }

                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(if (isDimmed) 105 else 215, 200, 219, 245)
                    textSize = (10f * density).coerceIn(22f, 34f)
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(100, 145, 180, 225)
                    strokeWidth = 1.3f
                }
                var lastLabelRight = -999f
                val native = drawContext.canvas.nativeCanvas
                for (b in 1..77) {
                    val bStart = toScreenX(data.bookStartX[b])
                    val bEnd = toScreenX(data.bookEndX[b])
                    if (bEnd < -30f || bStart > w + 30f) continue
                    val bookWidthPx = bEnd - bStart
                    if (bookWidthPx >= 6f) {
                        native.drawLine(bStart, screenHorizonY - 5f, bStart, screenHorizonY + 5f, tickPaint)
                    }
                    val shouldLabel = (zoom >= 2.6f && bookWidthPx > 24f) ||
                        (b in MAJOR_BOOK_LABELS && bookWidthPx > 14f) ||
                        (selectedBookId == b)
                    if (shouldLabel) {
                        val center = (bStart + bEnd) * 0.5f
                        val label = BibleBooks.getById(b)?.shortName ?: continue
                        val halfTextW = labelPaint.measureText(label) * 0.5f
                        if (center - halfTextW > lastLabelRight + 8f) {
                            native.drawText(label, center, screenHorizonY + 34f, labelPaint)
                            lastLabelRight = center + halfTextW
                        }
                    }
                }
            }

            val node = selectedNode
            if (node != null && data != null) {
                val n = data.fromKeys.size
                var drawn = 0
                for (i in 0 until n) {
                    val fk = data.fromKeys[i]
                    val tk = data.toKeys[i]
                    if (fk != node.verseKey && tk != node.verseKey) continue
                    val otherKey = if (fk == node.verseKey) tk else fk
                    val nx1 = resolveNormX(data, node.verseKey)
                    val nx2 = resolveNormX(data, otherKey)
                    val sx1 = toScreenX(nx1)
                    val sx2 = toScreenX(nx2)
                    val c = arcSpectrumColor(abs(nx2 - nx1))
                    drawCrispVectorArc(
                        sx1 = sx1,
                        sx2 = sx2,
                        screenW = w,
                        horizonY = screenHorizonY,
                        maxVerticalR = maxArcHeight * min(zoom, 8f),
                        color = c.copy(alpha = 0.24f),
                        strokeWidth = 7f
                    )
                    drawCrispVectorArc(
                        sx1 = sx1,
                        sx2 = sx2,
                        screenW = w,
                        horizonY = screenHorizonY,
                        maxVerticalR = maxArcHeight * min(zoom, 8f),
                        color = c.copy(alpha = 0.96f),
                        strokeWidth = 2.4f
                    )
                    if (sx2 in -20f..(w + 20f)) {
                        drawCircle(color = c, radius = 4.5f, center = Offset(sx2, screenHorizonY))
                    }
                    drawn++
                    if (drawn >= 90) break
                }

                val nodeX = toScreenX(node.normX)
                drawCircle(
                    color = Color.White.copy(alpha = 0.24f),
                    radius = 16f,
                    center = Offset(nodeX, screenHorizonY)
                )
                drawCircle(
                    color = Color(0xFFFFF0A8),
                    radius = 6f,
                    center = Offset(nodeX, screenHorizonY)
                )
            }

            val flight = activeFlight
            if (flight != null) {
                val p = flightProgress.value
                val sxStart = toScreenX(flight.fromNormX)
                val sxEnd = toScreenX(flight.toNormX)
                val leftX = min(sxStart, sxEnd)
                val rightX = max(sxStart, sxEnd)
                val cx = (leftX + rightX) * 0.5f
                val r = ((rightX - leftX) * 0.5f).coerceAtLeast(18f)
                val ry = min(r, maxArcHeight * min(zoom, 8f))
                val leftToRight = sxStart <= sxEnd

                drawCrispVectorArc(
                    sx1 = sxStart,
                    sx2 = sxEnd,
                    screenW = w,
                    horizonY = screenHorizonY,
                    maxVerticalR = maxArcHeight * min(zoom, 8f),
                    color = flight.color.copy(alpha = 0.30f),
                    strokeWidth = 3f
                )

                val cometPath = Path()
                val segs = 40
                var started = false
                for (s in 0..segs) {
                    val tp = p * (s.toFloat() / segs)
                    val th = if (leftToRight) PI * (1.0 - tp) else PI * tp
                    val px = cx + r * cos(th).toFloat()
                    val py = screenHorizonY + ry * sin(th).toFloat()
                    if (!started) {
                        cometPath.moveTo(px, py)
                        started = true
                    } else {
                        cometPath.lineTo(px, py)
                    }
                }
                drawPath(
                    path = cometPath,
                    color = flight.color,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )

                val theta = if (leftToRight) PI * (1.0 - p) else PI * p
                val cometX = cx + r * cos(theta).toFloat()
                val cometY = screenHorizonY + ry * sin(theta).toFloat()
                drawCircle(
                    color = flight.color.copy(alpha = 0.35f),
                    radius = 22f,
                    center = Offset(cometX, cometY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 7f,
                    center = Offset(cometX, cometY)
                )

                if (p > 0.85f) {
                    val ripple = (p - 0.85f) / 0.15f
                    drawCircle(
                        color = flight.color.copy(alpha = 1f - ripple),
                        radius = 8f + ripple * 36f,
                        center = Offset(sxEnd, screenHorizonY),
                        style = Stroke(width = 3f)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 10.dp, start = 12.dp, end = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Карта связей",
                        color = Color(0xFFECF2FF),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val subtitle = buildString {
                        if (status.isDemo) append("Демо: ")
                        append("${status.totalRefs} связей")
                        if (zoom > 1.05f) append(" • ×${String.format(Locale.US, "%.1f", zoom)}")
                        if (cachedLayer != null && !status.isDemo) {
                            append(" • в кадре ${cachedLayer?.totalMatchingCount ?: 0}")
                        }
                    }
                    Text(
                        text = subtitle,
                        color = Color(0xFF8FA4CC),
                        fontSize = 11.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (zoom > 1.08f) {
                        IconButton(onClick = { resetView() }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomOutMap,
                                contentDescription = "Сбросить масштаб",
                                tint = Color(0xFF7EC8FF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { showThresholdSlider = !showThresholdSlider },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = "Порог плотности",
                            tint = if (showThresholdSlider) Color(0xFF7EC8FF) else Color(0xFF9FB2D6),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArcFilterMode.entries.forEach { mode ->
                    val selected = filterMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            filterMode = mode
                            selectedNode = null
                        },
                        label = { Text(mode.title, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color(0x99121A2B),
                            labelColor = Color(0xFFB5C5E6),
                            selectedContainerColor = Color(0xFF1D3B5E),
                            selectedLabelColor = Color(0xFF7ED8FF)
                        ),
                        border = null
                    )
                }

                val bookLabel = selectedBookId?.let { BibleBooks.getById(it)?.shortName } ?: "Все книги"
                FilterChip(
                    selected = selectedBookId != null,
                    onClick = { showBookPicker = true },
                    label = { Text(bookLabel, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0x99121A2B),
                        labelColor = Color(0xFFB5C5E6),
                        selectedContainerColor = Color(0xFF392356),
                        selectedLabelColor = Color(0xFFDFB6FF)
                    ),
                    border = null
                )
            }

            AnimatedVisibility(visible = showThresholdSlider) {
                Surface(
                    color = Color(0xCC0F1626),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Порог плотности (фильтр по весу)",
                                color = Color(0xFFC9D6F0),
                                fontSize = 12.sp
                            )
                            Text(
                                text = "${(densityThreshold * 100).roundToInt()}%",
                                color = Color(0xFF7EC8FF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = densityThreshold,
                            onValueChange = { densityThreshold = it },
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF6CD3FF),
                                activeTrackColor = Color(0xFF6CD3FF),
                                inactiveTrackColor = Color(0xFF28344E)
                            )
                        )
                    }
                }
            }
        }

        if (isLoading || (isRenderingLayer && cachedLayer == null)) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFF6CD3FF))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Построение векторной карты…",
                        color = Color(0xFFB7C7E8),
                        fontSize = 13.sp
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = selectedNode == null && activeFlight == null && cachedLayer != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp, start = 16.dp, end = 16.dp)
        ) {
            Surface(color = Color(0xB30E1525), shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF6CD3FF),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Нажмите на шкалу • Щипок — векторный зум до 25× • Двойной тап",
                        color = Color(0xFFC2D2F2),
                        fontSize = 11.sp
                    )
                }
            }
        }

        val node = selectedNode
        AnimatedVisibility(
            visible = node != null && activeFlight == null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        ) {
            if (node != null) {
                val data = arcData
                Surface(
                    color = Color(0xEE101728),
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 285.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = BibleBooks.formatRef(node.verseKey, short = false),
                                color = Color(0xFF7AD4FF),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${node.refs.size} связей",
                                color = Color(0xFFD5A6FF),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            IconButton(
                                onClick = { selectedNode = null },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Закрыть",
                                    tint = Color(0xFF9FB2D6),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Text(
                            text = node.verseText,
                            color = Color(0xFFE0E8FA),
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Нажмите на связь для перелёта по дуге:",
                                color = Color(0xFF8EA3C9),
                                fontSize = 11.sp
                            )
                            Button(
                                onClick = {
                                    selectedNode = null
                                    onJumpToVerse(node.verseKey)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F4E73)),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Открыть", fontSize = 11.sp)
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (node.isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF6CD3FF),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(node.refs, key = { it.targetKey }) { item ->
                                    val targetNormX = data?.let { resolveNormX(it, item.targetKey) } ?: 0.5f
                                    val edgeColor = arcSpectrumColor(abs(targetNormX - node.normX))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF182238))
                                            .clickable {
                                                activeFlight = ArcFlight(
                                                    fromNormX = node.normX,
                                                    toNormX = targetNormX,
                                                    targetKey = item.targetKey,
                                                    color = edgeColor
                                                )
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 4.dp, height = 28.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(edgeColor)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.reference}  •  вес ${item.weight}",
                                                color = edgeColor,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = item.preview,
                                                color = Color(0xFFC0CEE8),
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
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
        }
    }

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
                    text = "Фильтр по книге",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedBookId = null
                                    selectedNode = null
                                    showBookPicker = false
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Все 77 книг",
                                color = if (selectedBookId == null) palette.accent else palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        }
                        HorizontalDivider(color = palette.divider)
                    }
                    items(BibleBooks.all, key = { it.id }) { book ->
                        val isSel = selectedBookId == book.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedBookId = book.id
                                    selectedNode = null
                                    showBookPicker = false
                                }
                                .padding(horizontal = 10.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = book.name + if (!book.isCanonical) " *" else "",
                                color = if (isSel) palette.accent else palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                text = book.testament.code,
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

private fun DrawScope.drawLiveVectorPreview(
    data: ArcGraphData,
    w: Float,
    h: Float,
    screenHorizonY: Float,
    maxArcHeight: Float,
    filterMode: ArcFilterMode,
    bookFilter: Int?,
    threshold: Float,
    dimFactor: Float,
    toScreenX: (Float) -> Float
) {
    val n = data.fromKeys.size
    val minWeight = computeMinWeight(data.maxWeight, threshold)
    val maxLiveArcs = if (data.isDemo) n else 1_600
    var drawn = 0

    val binCount = 180
    val bins = FloatArray(binCount)
    for (i in 0 until n) {
        val weight = data.weights[i]
        if (weight < minWeight) break
        val fk = data.fromKeys[i]
        val tk = data.toKeys[i]
        if (!matchesArcFilter(fk, tk, filterMode, bookFilter)) continue
        val nx1 = resolveNormX(data, fk)
        val nx2 = resolveNormX(data, tk)
        val sx1 = toScreenX(nx1)
        val sx2 = toScreenX(nx2)
        if (sx1 in -20f..(w + 20f)) {
            val b = ((sx1 / w) * (binCount - 1)).roundToInt().coerceIn(0, binCount - 1)
            bins[b] += 1f
        }
        if (sx2 in -20f..(w + 20f)) {
            val b = ((sx2 / w) * (binCount - 1)).roundToInt().coerceIn(0, binCount - 1)
            bins[b] += 1f
        }
        if (drawn < maxLiveArcs && max(sx1, sx2) >= -20f && min(sx1, sx2) <= w + 20f) {
            val radius = abs(sx2 - sx1) * 0.5f
            if (radius >= 1.2f) {
                val c = arcSpectrumColor(abs(nx2 - nx1))
                val alpha = (if (data.isDemo) 0.72f else 0.24f) * dimFactor
                drawCrispVectorArc(
                    sx1 = sx1,
                    sx2 = sx2,
                    screenW = w,
                    horizonY = screenHorizonY,
                    maxVerticalR = maxArcHeight,
                    color = c.copy(alpha = alpha),
                    strokeWidth = if (data.isDemo) 2.5f else 1.25f
                )
                drawn++
            }
        }
    }

    var maxBin = 1f
    for (v in bins) if (v > maxBin) maxBin = v
    val histH = (h * 0.30f).coerceAtLeast(40f)
    val barW = max(1.6f, w / binCount * 0.9f)
    for (b in 0 until binCount) {
        val raw = bins[b]
        if (raw <= 0f) continue
        val normH = sqrt(raw / maxBin)
        val x = (b.toFloat() / (binCount - 1)) * w
        val c = lerp(Color(0xFF7B6CFF), Color(0xFF66E6FF), normH * 0.78f)
        drawLine(
            color = c.copy(alpha = (0.42f + 0.45f * normH) * dimFactor),
            start = Offset(x, screenHorizonY),
            end = Offset(x, screenHorizonY - normH * histH),
            strokeWidth = barW,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCrispVectorArc(
    sx1: Float,
    sx2: Float,
    screenW: Float,
    horizonY: Float,
    maxVerticalR: Float,
    color: Color,
    strokeWidth: Float
) {
    val left = min(sx1, sx2)
    val right = max(sx1, sx2)
    if (right < -20f || left > screenW + 20f) return
    val r = (right - left) * 0.5f
    if (r < 0.8f) return
    val ry = min(r, maxVerticalR)

    if (r <= screenW * 2.2f) {
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(left, horizonY - ry),
            size = Size(r * 2f, ry * 2f),
            style = Stroke(width = strokeWidth)
        )
    } else {
        val cx = (left + right) * 0.5f
        val xStart = max(left, -16f)
        val xEnd = min(right, screenW + 16f)
        val path = Path()
        val steps = 32
        for (s in 0..steps) {
            val x = xStart + (xEnd - xStart) * (s.toFloat() / steps)
            val dx = ((x - cx) / r).coerceIn(-1f, 1f)
            val y = horizonY + ry * sqrt((1f - dx * dx).coerceAtLeast(0f))
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth))
    }
}

private fun buildViewportVectorLayer(
    data: ArcGraphData,
    screenW: Int,
    screenH: Int,
    zoom: Float,
    panX: Float,
    panY: Float,
    filterMode: ArcFilterMode,
    bookFilter: Int?,
    threshold: Float
): CachedViewportLayer {
    val scaleFactor = min(1f, min(1920f / screenW.toFloat(), 2400f / screenH.toFloat()))
    val bmpW = (screenW * scaleFactor).roundToInt().coerceAtLeast(100)
    val bmpH = (screenH * scaleFactor).roundToInt().coerceAtLeast(100)

    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val w = screenW.toFloat()
    val h = screenH.toFloat()
    val padX = w * 0.03f
    val usableW = (w - 2f * padX).coerceAtLeast(1f)
    val horizonY = h * 0.50f
    val maxArcHeight = (h * 0.42f).coerceAtLeast(80f) * min(zoom, 8f) * scaleFactor
    val screenHorizonY = ((horizonY - h * 0.5f) * zoom + h * 0.5f + panY) * scaleFactor
    val maxHistHeight = (h * 0.34f).coerceAtLeast(45f) * scaleFactor

    fun toBmpX(normX: Float): Float {
        val worldX = padX + normX * usableW
        return ((worldX - w * 0.5f) * zoom + w * 0.5f + panX) * scaleFactor
    }

    val minWeight = computeMinWeight(data.maxWeight, threshold)
    val n = data.fromKeys.size
    val drawCap = if (data.isDemo) n else 22_000

    val binCount = (bmpW / 2.2f).roundToInt().coerceIn(220, 620)
    val bins = FloatArray(binCount)
    val binIsNt = BooleanArray(binCount)
    var totalMatching = 0
    var visibleCount = 0

    val ntBoundaryNorm = data.bookStartX[51]
    for (i in 0 until n) {
        val weight = data.weights[i]
        if (weight < minWeight) break
        val fk = data.fromKeys[i]
        val tk = data.toKeys[i]
        if (!matchesArcFilter(fk, tk, filterMode, bookFilter)) continue
        totalMatching++
        val nx1 = resolveNormX(data, fk)
        val nx2 = resolveNormX(data, tk)
        val x1 = toBmpX(nx1)
        val x2 = toBmpX(nx2)
        if (max(x1, x2) < -20f || min(x1, x2) > bmpW + 20f) continue
        visibleCount++
        val inc = if (data.isDemo) 1f else 0.55f + 0.45f * sqrt(weight.toFloat() / max(1, data.maxWeight))
        if (x1 in 0f..bmpW.toFloat()) {
            val b1 = ((x1 / bmpW) * (binCount - 1)).roundToInt().coerceIn(0, binCount - 1)
            bins[b1] += inc
            if (nx1 >= ntBoundaryNorm) binIsNt[b1] = true
        }
        if (x2 in 0f..bmpW.toFloat()) {
            val b2 = ((x2 / bmpW) * (binCount - 1)).roundToInt().coerceIn(0, binCount - 1)
            bins[b2] += inc
            if (nx2 >= ntBoundaryNorm) binIsNt[b2] = true
        }
    }

    val baseAlpha = when {
        data.isDemo -> 200
        visibleCount < 500 -> 130
        visibleCount < 2_000 -> 78
        visibleCount < 7_000 -> 46
        visibleCount < 15_000 -> 30
        else -> 22
    }
    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = when {
            data.isDemo -> 2.8f * scaleFactor
            zoom >= 5f -> 1.6f * scaleFactor
            else -> 1.25f * scaleFactor
        }
    }
    val rect = RectF()
    val segPath = AndroidPath()
    var drawn = 0
    for (i in 0 until n) {
        val weight = data.weights[i]
        if (weight < minWeight) break
        if (drawn >= drawCap) break
        val fk = data.fromKeys[i]
        val tk = data.toKeys[i]
        if (!matchesArcFilter(fk, tk, filterMode, bookFilter)) continue

        val nx1 = resolveNormX(data, fk)
        val nx2 = resolveNormX(data, tk)
        val px1 = toBmpX(nx1)
        val px2 = toBmpX(nx2)
        val left = min(px1, px2)
        val right = max(px1, px2)
        if (right < -20f || left > bmpW + 20f) continue
        val r = (right - left) * 0.5f
        if (r < 0.8f) continue
        val ry = min(r, maxArcHeight)

        val c = arcSpectrumColor(abs(nx2 - nx1))
        val boost = 0.6f + 0.8f * sqrt(weight.toFloat() / max(1, data.maxWeight))
        val alpha = (baseAlpha * boost).roundToInt().coerceIn(14, 240)
        arcPaint.color = android.graphics.Color.argb(
            alpha,
            (c.red * 255f).roundToInt(),
            (c.green * 255f).roundToInt(),
            (c.blue * 255f).roundToInt()
        )

        if (r <= bmpW * 2.2f) {
            rect.set(left, screenHorizonY - ry, right, screenHorizonY + ry)
            canvas.drawArc(rect, 0f, 180f, false, arcPaint)
        } else {
            val cx = (left + right) * 0.5f
            val xStart = max(left, -16f)
            val xEnd = min(right, bmpW + 16f)
            segPath.reset()
            val steps = 36
            for (s in 0..steps) {
                val x = xStart + (xEnd - xStart) * (s.toFloat() / steps)
                val dx = ((x - cx) / r).coerceIn(-1f, 1f)
                val y = screenHorizonY + ry * sqrt((1f - dx * dx).coerceAtLeast(0f))
                if (s == 0) segPath.moveTo(x, y) else segPath.lineTo(x, y)
            }
            canvas.drawPath(segPath, arcPaint)
        }
        drawn++
    }

    var maxBin = 1f
    for (v in bins) if (v > maxBin) maxBin = v
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = max(1.3f, bmpW.toFloat() / binCount * 1.1f)
        strokeCap = Paint.Cap.ROUND
    }
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = max(3.2f, bmpW.toFloat() / binCount * 2.2f)
        strokeCap = Paint.Cap.ROUND
    }
    for (b in 0 until binCount) {
        val raw = bins[b]
        if (raw <= 0f) continue
        val normH = sqrt(raw / maxBin)
        val hPx = normH * maxHistHeight
        val x = (b.toFloat() / (binCount - 1)) * bmpW
        val coreColor = if (binIsNt[b]) {
            lerp(Color(0xFF42C5FF), Color(0xFFFFD8A8), normH * 0.7f)
        } else {
            lerp(Color(0xFF7B6CFF), Color(0xFF66E6FF), normH * 0.75f)
        }
        glowPaint.color = coreColor.copy(alpha = 0.24f * normH + 0.08f).toArgb()
        barPaint.color = coreColor.copy(alpha = 0.58f + 0.40f * normH).toArgb()
        canvas.drawLine(x, screenHorizonY, x, screenHorizonY - hPx, glowPaint)
        canvas.drawLine(x, screenHorizonY, x, screenHorizonY - hPx, barPaint)
    }

    return CachedViewportLayer(
        bitmap = bitmap.asImageBitmap(),
        zoom = zoom,
        panX = panX,
        panY = panY,
        filterMode = filterMode,
        bookFilter = bookFilter,
        threshold = threshold,
        totalMatchingCount = totalMatching
    )
}

private fun findNearestActiveVerse(
    data: ArcGraphData,
    targetNormX: Float,
    filterMode: ArcFilterMode,
    bookFilter: Int?,
    threshold: Float
): Pair<Int, Float>? {
    val n = data.fromKeys.size
    if (n == 0) return null
    val minW = computeMinWeight(data.maxWeight, threshold)
    var bestKey = -1
    var bestNormX = 0f
    var bestDist = Float.MAX_VALUE

    for (i in 0 until n) {
        if (data.weights[i] < minW && !data.isDemo) break
        val fk = data.fromKeys[i]
        val tk = data.toKeys[i]
        if (!matchesArcFilter(fk, tk, filterMode, bookFilter)) continue

        val x1 = resolveNormX(data, fk)
        val d1 = abs(x1 - targetNormX)
        if (d1 < bestDist) {
            bestDist = d1
            bestKey = fk
            bestNormX = x1
        }

        val x2 = resolveNormX(data, tk)
        val d2 = abs(x2 - targetNormX)
        if (d2 < bestDist) {
            bestDist = d2
            bestKey = tk
            bestNormX = x2
        }
    }

    return if (bestKey != -1) bestKey to bestNormX else null
}

private fun computeMinWeight(maxWeight: Int, threshold: Float): Int {
    if (threshold <= 0.02f || maxWeight <= 2) return 1
    val scaled = (threshold * threshold * maxWeight * 0.35f).roundToInt()
    return scaled.coerceAtLeast(1)
}

private fun matchesArcFilter(
    fromKey: Int,
    toKey: Int,
    mode: ArcFilterMode,
    bookFilter: Int?
): Boolean {
    val b1 = BibleBooks.keyBookId(fromKey)
    val b2 = BibleBooks.keyBookId(toKey)
    if (bookFilter != null && b1 != bookFilter && b2 != bookFilter) return false
    val ot1 = b1 <= 50
    val ot2 = b2 <= 50
    return when (mode) {
        ArcFilterMode.ALL -> true
        ArcFilterMode.OT_NT -> ot1 != ot2
        ArcFilterMode.OT_OT -> ot1 && ot2
        ArcFilterMode.NT_NT -> !ot1 && !ot2
    }
}

private fun resolveNormX(data: ArcGraphData, verseKey: Int): Float {
    data.keyToNormX[verseKey]?.let { return it }
    val b = BibleBooks.keyBookId(verseKey).coerceIn(1, 77)
    val ch = BibleBooks.keyChapter(verseKey).coerceIn(1, 150)
    val start = data.bookStartX[b]
    val end = data.bookEndX[b]
    val frac = ((ch - 1f) / 150f).coerceIn(0f, 1f)
    return start + (end - start) * frac
}

private fun arcSpectrumColor(normalizedDistance: Float): Color {
    val d = normalizedDistance.coerceIn(0f, 1f)
    return when {
        d < 0.25f -> lerp(Color(0xFFFF6EC7), Color(0xFFB366FF), d / 0.25f)
        d < 0.55f -> lerp(Color(0xFFB366FF), Color(0xFF538DFF), (d - 0.25f) / 0.30f)
        d < 0.80f -> lerp(Color(0xFF538DFF), Color(0xFF28D6E8), (d - 0.55f) / 0.25f)
        else -> lerp(Color(0xFF28D6E8), Color(0xFF69F6E2), (d - 0.80f) / 0.20f)
    }
}
