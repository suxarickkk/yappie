package ru.bible.synodal.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
import kotlin.math.acos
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
    val color: Color,
    val startZoom: Float,
    val startPanX: Float,
    val startPanY: Float,
    val midZoom: Float
)

private data class SelectedNodeInfo(
    val verseKey: Int,
    val normX: Float,
    val verseText: String,
    val refs: List<CrossRefItem>,
    val isLoading: Boolean
)

private class PreparedArcCoords(
    val count: Int,
    val fromKeys: IntArray,
    val toKeys: IntArray,
    val weights: IntArray,
    val book1: ByteArray,
    val book2: ByteArray,
    val x1: FloatArray,
    val x2: FloatArray,
    val minX: FloatArray,
    val maxX: FloatArray,
    val rgb: IntArray,
    val bucket: ByteArray,
    val boost: FloatArray,
    val bookStartX: FloatArray,
    val bookEndX: FloatArray,
    val maxWeight: Int,
    val isDemo: Boolean
)

private class GestureSubset(
    val indices: IntArray,
    val overviewBins: FloatArray,
    val overviewBinColors: IntArray,
    val totalMatching: Int,
    val minWeight: Int
)

private data class CachedViewportLayer(
    val bitmap: ImageBitmap,
    val zoom: Float,
    val panX: Float,
    val panY: Float,
    val filterMode: ArcFilterMode,
    val bookFilter: Int?,
    val threshold: Float
)

private class LineBucketBatch(floatsPerBucket: Int) {
    val buffers: Array<FloatArray> = Array(BUCKET_COUNT) { FloatArray(floatsPerBucket) }
    val counts: IntArray = IntArray(BUCKET_COUNT)

    fun reset() {
        counts.fill(0)
    }

    fun emitArc(
        bucketIdx: Int,
        left: Float,
        right: Float,
        horizonY: Float,
        ry: Float,
        screenW: Float,
        screenH: Float,
        segs: Int,
        canvas: AndroidCanvas,
        paint: Paint,
        bucketColor: Int
    ) {
        if (right < -16f || left > screenW + 16f) return
        val r = (right - left) * 0.5f
        if (r < 0.8f || horizonY > screenH + 20f || horizonY + ry < -20f) return

        val cx = (left + right) * 0.5f
        val xs = max(left, -16f)
        val xe = min(right, screenW + 16f)
        val invR = 1f / r
        val dxl = ((xs - cx) * invR).coerceIn(-1f, 1f)
        val dxr = ((xe - cx) * invR).coerceIn(-1f, 1f)

        val maxAbsDx = max(abs(dxl), abs(dxr))
        val minY = horizonY + ry * sqrt((1f - maxAbsDx * maxAbsDx).coerceAtLeast(0f))
        if (minY > screenH + 20f) return

        var count = counts[bucketIdx]
        val needed = segs * 4
        val buf = buffers[bucketIdx]
        if (count + needed > buf.size) {
            paint.color = bucketColor
            canvas.drawLines(buf, 0, count, paint)
            count = 0
        }

        val thS = acos(dxl)
        val thE = acos(dxr)
        val step = (thE - thS) / segs
        val cosD = cos(step)
        val sinD = sin(step)
        var c = cos(thS)
        var s = sin(thS)
        var px = cx + r * c
        var py = horizonY + ry * s

        for (k in 0 until segs) {
            val nc = c * cosD - s * sinD
            val ns = s * cosD + c * sinD
            c = nc
            s = ns
            val nx = cx + r * c
            val ny = horizonY + ry * s
            buf[count] = px
            buf[count + 1] = py
            buf[count + 2] = nx
            buf[count + 3] = ny
            count += 4
            px = nx
            py = ny
        }
        counts[bucketIdx] = count
    }

    fun flushAll(canvas: AndroidCanvas, paint: Paint, colors: IntArray) {
        for (b in 0 until BUCKET_COUNT) {
            val cnt = counts[b]
            if (cnt > 0) {
                paint.color = colors[b]
                canvas.drawLines(buffers[b], 0, cnt, paint)
                counts[b] = 0
            }
        }
    }
}

private val MAJOR_BOOK_LABELS = setOf(
    1, 2, 5, 9, 13, 21, 22, 23, 28, 29, 33, 34, 46,
    51, 52, 53, 54, 55, 63, 64, 66, 76, 77
)

private const val MAX_ZOOM = 30f
private const val FLIGHT_DURATION_MS = 970 // +10% медленнее прежних 880 мс
private const val LIVE_HIST_BINS = 3_600   // плотная гистограмма даже на зуме 30×
private const val GESTURE_INDEX_CAP = 6_000
private const val BUCKET_COUNT = 16
private const val HIST_HEIGHT_FRAC = 0.25f

private val BUCKET_BASE_RGB: IntArray = IntArray(BUCKET_COUNT) { idx ->
    val d = (idx + 0.5f) / BUCKET_COUNT
    arcSpectrumColor(d).toArgb() and 0x00FFFFFF
}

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
    val densityPx = LocalDensity.current.density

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

    val reusablePath = remember { Path() }
    val liveBatch = remember { LineBucketBatch(floatsPerBucket = 4_096) }
    val liveBucketColors = remember { IntArray(BUCKET_COUNT) }
    val liveArcPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    val liveRayPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    val labelPaint = remember(densityPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (10f * densityPx).coerceIn(22f, 34f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }
    val labelBgPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(190, 5, 8, 16)
            style = Paint.Style.FILL
        }
    }
    val labelBgRect = remember { RectF() }
    val tickPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(105, 145, 180, 225)
            strokeWidth = 1.3f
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

    var prepared by remember { mutableStateOf<PreparedArcCoords?>(null) }
    var gestureSubset by remember { mutableStateOf<GestureSubset?>(null) }
    var cachedLayer by remember { mutableStateOf<CachedViewportLayer?>(null) }
    val layerFade = remember { Animatable(1f) }

    var selectedNode by remember { mutableStateOf<SelectedNodeInfo?>(null) }
    var activeFlight by remember { mutableStateOf<ArcFlight?>(null) }
    val flightProgress = remember { Animatable(0f) }

    LaunchedEffect(arcData) {
        val data = arcData ?: return@LaunchedEffect
        prepared = withContext(Dispatchers.Default) {
            prepareArcCoords(data)
        }
    }

    LaunchedEffect(prepared, filterMode, selectedBookId, densityThreshold) {
        val p = prepared ?: return@LaunchedEffect
        gestureSubset = withContext(Dispatchers.Default) {
            buildGestureSubset(p, filterMode, selectedBookId, densityThreshold)
        }
    }

    // Не пересобираем тяжёлый слой во время полёта камеры за точкой — 0 фризов!
    LaunchedEffect(prepared, gestureSubset, filterMode, selectedBookId, densityThreshold, canvasSize, zoom, panX, panY, activeFlight) {
        if (activeFlight != null) return@LaunchedEffect
        val p = prepared ?: return@LaunchedEffect
        val subset = gestureSubset ?: return@LaunchedEffect
        if (canvasSize.width < 50 || canvasSize.height < 50) return@LaunchedEffect
        if (cachedLayer != null) {
            delay(150L)
        }
        val built = withContext(Dispatchers.Default) {
            val ctx = currentCoroutineContext()
            buildViewportVectorLayer(
                prepared = p,
                minWeight = subset.minWeight,
                screenW = canvasSize.width,
                screenH = canvasSize.height,
                zoom = zoom,
                panX = panX,
                panY = panY,
                filterMode = filterMode,
                bookFilter = selectedBookId,
                threshold = densityThreshold,
                isCancelled = { !ctx.isActive }
            )
        }
        if (built != null) {
            cachedLayer = built
            layerFade.snapTo(0f)
            layerFade.animateTo(1f, tween(durationMillis = 130, easing = LinearEasing))
        }
    }

    LaunchedEffect(activeFlight) {
        val flight = activeFlight ?: return@LaunchedEffect
        flightProgress.snapTo(0f)
        flightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = FLIGHT_DURATION_MS, easing = LinearEasing)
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
        val p = prepared ?: return
        val subset = gestureSubset ?: return
        val w = canvasSize.width.toFloat()
        if (w <= 0f) return
        val worldX = (tapScreenX - w * 0.5f - panX) / zoom + w * 0.5f
        val padX = w * 0.03f
        val usableW = (w - 2f * padX).coerceAtLeast(1f)
        val normTap = ((worldX - padX) / usableW).coerceIn(0f, 1f)

        val picked = findNearestActiveVerseFast(
            p = p,
            targetNormX = normTap,
            filterMode = filterMode,
            bookFilter = selectedBookId,
            minWeight = subset.minWeight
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
    val latestPrepared by rememberUpdatedState(prepared)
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
                .pointerInput(filterMode, selectedBookId, densityThreshold, prepared) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (latestFlight != null) return@detectTapGestures
                            val w = latestSize.width.toFloat()
                            val h = latestSize.height.toFloat()
                            val targetZoom = when {
                                latestZoom < 2.4f -> 4.0f
                                latestZoom < 7.0f -> 10.0f
                                latestZoom < 16.0f -> 20.0f
                                latestZoom < 26.0f -> 30.0f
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
                            if (latestFlight != null || latestPrepared == null) return@detectTapGestures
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

            // Эффективная камера: в покое берётся zoom/pan, во время полёта — плавно следит за точкой!
            val flight = activeFlight
            val rawProg = if (flight != null) flightProgress.value else 0f
            val easedProg = rawProg * rawProg * (3f - 2f * rawProg)

            val effZoom: Float
            val effPanX: Float
            val effPanY: Float
            val cometNormX: Float
            val cometTheta: Double

            if (flight != null) {
                val leftNorm = min(flight.fromNormX, flight.toNormX)
                val rightNorm = max(flight.fromNormX, flight.toNormX)
                val cxNorm = (leftNorm + rightNorm) * 0.5f
                val rNorm = (rightNorm - leftNorm) * 0.5f
                val leftToRight = flight.fromNormX <= flight.toNormX
                cometTheta = if (leftToRight) PI * (1.0 - easedProg) else PI * easedProg
                cometNormX = cxNorm + rNorm * cos(cometTheta).toFloat()

                // Плавное панорамное отдаление в середине перелёта (без рывка!)
                val dip = sin(PI * rawProg).toFloat()
                effZoom = (flight.startZoom + (flight.midZoom - flight.startZoom) * dip).coerceIn(1f, MAX_ZOOM)

                val cometWorldX = padX + cometNormX * usableW
                val desiredPanX = (w * 0.5f - cometWorldX) * effZoom
                val followBlend = (rawProg / 0.22f).coerceIn(0f, 1f)
                val smoothBlend = followBlend * followBlend * (3f - 2f * followBlend)
                effPanX = flight.startPanX + (desiredPanX - flight.startPanX) * smoothBlend

                // Мягкое вертикальное сопровождение купола дуги
                val rWorld = (rightNorm - leftNorm) * usableW * 0.5f
                val ryWorld = min(rWorld, maxArcHeight)
                val cometArcDrop = ryWorld * sin(cometTheta).toFloat() * effZoom * 0.22f
                val desiredPanY = (-cometArcDrop).coerceIn(-h * 0.30f, h * 0.16f)
                effPanY = flight.startPanY + (desiredPanY - flight.startPanY) * smoothBlend
            } else {
                effZoom = zoom
                effPanX = panX
                effPanY = panY
                cometNormX = 0f
                cometTheta = 0.0
            }

            val verticalFactor = min(effZoom, 4.5f)
            val maxV = maxArcHeight * verticalFactor

            fun toScreenX(normX: Float): Float {
                val worldX = padX + normX * usableW
                return (worldX - w * 0.5f) * effZoom + w * 0.5f + effPanX
            }

            fun toScreenY(worldY: Float): Float {
                return (worldY - h * 0.5f) * effZoom + h * 0.5f + effPanY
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

            val isDimmed = selectedNode != null || flight != null
            val p = prepared
            val subset = gestureSubset
            val layer = cachedLayer
            val native = drawContext.canvas.nativeCanvas

            val layerExactMatch = flight == null && layer != null &&
                layer.filterMode == filterMode &&
                layer.bookFilter == selectedBookId &&
                abs(layer.threshold - densityThreshold) < 0.001f &&
                abs(layer.zoom - effZoom) < 0.004f &&
                abs(layer.panX - effPanX) < 1.5f &&
                abs(layer.panY - effPanY) < 1.5f

            val fadeAlpha = if (layerExactMatch) layerFade.value else 0f

            // Живой плотный вектор показываем в движении и под плавным растворением готового слоя
            if ((fadeAlpha < 0.99f) && p != null && subset != null) {
                drawBatchedLiveVectorPreview(
                    canvas = native,
                    p = p,
                    subset = subset,
                    batch = liveBatch,
                    bucketColors = liveBucketColors,
                    arcPaint = liveArcPaint,
                    rayPaint = liveRayPaint,
                    w = w,
                    h = h,
                    padX = padX,
                    usableW = usableW,
                    zoom = effZoom,
                    panX = effPanX,
                    screenHorizonY = screenHorizonY,
                    maxV = maxV,
                    dimFactor = if (isDimmed) 0.22f else 1f,
                    toScreenX = ::toScreenX
                )
            }

            if (layerExactMatch && layer != null && fadeAlpha > 0.01f) {
                drawImage(
                    image = layer.bitmap,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    alpha = fadeAlpha * (if (isDimmed) 0.22f else 1f)
                )
            }

            if (screenHorizonY in -20f..(h + 20f)) {
                drawLine(
                    color = Color(0xFF7EC8FF).copy(alpha = if (isDimmed) 0.35f else 0.78f),
                    start = Offset(toScreenX(0f).coerceAtLeast(0f), screenHorizonY),
                    end = Offset(toScreenX(1f).coerceAtMost(w), screenHorizonY),
                    strokeWidth = 1.6f
                )
            }

            if (p != null && screenHorizonY in -40f..(h + 40f)) {
                val ntX = toScreenX(p.bookStartX[51])
                if (ntX in -10f..(w + 10f)) {
                    drawLine(
                        color = Color(0xFFFFD87A).copy(alpha = 0.88f),
                        start = Offset(ntX, screenHorizonY - 12f),
                        end = Offset(ntX, screenHorizonY + 12f),
                        strokeWidth = 2.4f
                    )
                }

                labelPaint.color = AndroidColor.argb(if (isDimmed) 130 else 230, 212, 228, 250)
                val baseline = screenHorizonY + 16f * densityPx
                val textHalfH = labelPaint.textSize * 0.82f
                var lastLabelRight = -999f
                for (b in 1..77) {
                    val bStart = toScreenX(p.bookStartX[b])
                    val bEnd = toScreenX(p.bookEndX[b])
                    if (bEnd < -30f || bStart > w + 30f) continue
                    val bookWidthPx = bEnd - bStart
                    if (bookWidthPx >= 6f) {
                        native.drawLine(bStart, screenHorizonY - 5f, bStart, screenHorizonY + 5f, tickPaint)
                    }
                    val shouldLabel = (effZoom >= 2.6f && bookWidthPx > 24f) ||
                        (b in MAJOR_BOOK_LABELS && bookWidthPx > 14f) ||
                        (selectedBookId == b)
                    if (shouldLabel) {
                        val center = (bStart + bEnd) * 0.5f
                        val label = BibleBooks.getById(b)?.shortName ?: continue
                        val halfTextW = labelPaint.measureText(label) * 0.5f
                        if (center - halfTextW > lastLabelRight + 10f) {
                            labelBgRect.set(
                                center - halfTextW - 7f,
                                baseline - textHalfH,
                                center + halfTextW + 7f,
                                baseline + 6f
                            )
                            native.drawRoundRect(labelBgRect, 8f, 8f, labelBgPaint)
                            native.drawText(label, center, baseline, labelPaint)
                            lastLabelRight = center + halfTextW + 7f
                        }
                    }
                }
            }

            // Подсветка выбранного узла (скрываем остальные, пока точка летит)
            val node = selectedNode
            if (node != null && p != null && flight == null) {
                var drawn = 0
                for (i in 0 until p.count) {
                    val fk = p.fromKeys[i]
                    val tk = p.toKeys[i]
                    if (fk != node.verseKey && tk != node.verseKey) continue
                    val sx1 = toScreenX(p.x1[i])
                    val sx2 = toScreenX(p.x2[i])
                    val rgb = p.rgb[i]
                    val glowCol = Color((64 shl 24) or (rgb and 0x00FFFFFF))
                    val mainCol = Color((245 shl 24) or (rgb and 0x00FFFFFF))
                    drawHighlightArc(sx1, sx2, w, h, screenHorizonY, maxV, glowCol, 7f, reusablePath)
                    drawHighlightArc(sx1, sx2, w, h, screenHorizonY, maxV, mainCol, 2.4f, reusablePath)
                    val endX = if (fk == node.verseKey) sx2 else sx1
                    if (endX in -20f..(w + 20f) && screenHorizonY in -20f..(h + 20f)) {
                        drawCircle(color = mainCol, radius = 4.5f, center = Offset(endX, screenHorizonY))
                    }
                    drawn++
                    if (drawn >= 90) break
                }

                val nodeX = toScreenX(node.normX)
                if (screenHorizonY in -30f..(h + 30f)) {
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
            }

            // Анимация перелёта: камера плавно сопровождает светящуюся точку вдоль дуги
            if (flight != null) {
                val sxStart = toScreenX(flight.fromNormX)
                val sxEnd = toScreenX(flight.toNormX)
                val leftX = min(sxStart, sxEnd)
                val rightX = max(sxStart, sxEnd)
                val cx = (leftX + rightX) * 0.5f
                val r = ((rightX - leftX) * 0.5f).coerceAtLeast(18f)
                val ry = min(r, maxV)
                val leftToRight = sxStart <= sxEnd

                drawHighlightArc(
                    sxStart, sxEnd, w, h, screenHorizonY, maxV,
                    flight.color.copy(alpha = 0.34f), 3.2f, reusablePath
                )

                // Яркий светящийся след дуги до текущей позиции кометы
                reusablePath.reset()
                val segs = 32
                for (s in 0..segs) {
                    val tp = easedProg * (s.toFloat() / segs)
                    val th = if (leftToRight) PI * (1.0 - tp) else PI * tp
                    val px = cx + r * cos(th).toFloat()
                    val py = screenHorizonY + ry * sin(th).toFloat()
                    if (s == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
                }
                drawPath(
                    path = reusablePath,
                    color = flight.color.copy(alpha = 0.36f),
                    style = Stroke(width = 11f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = reusablePath,
                    color = flight.color,
                    style = Stroke(width = 4.6f, cap = StrokeCap.Round)
                )

                val cometX = cx + r * cos(cometTheta).toFloat()
                val cometY = screenHorizonY + ry * sin(cometTheta).toFloat()
                drawCircle(
                    color = flight.color.copy(alpha = 0.32f),
                    radius = 28f,
                    center = Offset(cometX, cometY)
                )
                drawCircle(
                    color = flight.color.copy(alpha = 0.72f),
                    radius = 13f,
                    center = Offset(cometX, cometY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 6.5f,
                    center = Offset(cometX, cometY)
                )

                if (rawProg > 0.85f) {
                    val ripple = (rawProg - 0.85f) / 0.15f
                    drawCircle(
                        color = flight.color.copy(alpha = 1f - ripple),
                        radius = 10f + ripple * 40f,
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
                        val matchCount = gestureSubset?.totalMatching
                        if (matchCount != null && !status.isDemo) {
                            append(" • фильтр: $matchCount")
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

                val bookLabel = selectedBookId?.let { BibleBooks.getById(it)?.shortName } ?: "Книги"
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

        if (isLoading || prepared == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFF6CD3FF))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Подготовка векторной карты…",
                        color = Color(0xFFB7C7E8),
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Подсказка скрывается при зуме > 1.4×, чтобы не перекрывать радугу
        AnimatedVisibility(
            visible = selectedNode == null && activeFlight == null && prepared != null && zoom <= 1.4f,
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
                        text = "Нажмите на шкалу • Щипок — зум до 30× • Двойной тап",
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
                                                val span = abs(targetNormX - node.normX)
                                                val midZ = when {
                                                    span > 0.45f -> min(zoom, 2.2f)
                                                    span > 0.18f -> min(zoom, 4.0f)
                                                    else -> min(zoom, 10.0f)
                                                }
                                                activeFlight = ArcFlight(
                                                    fromNormX = node.normX,
                                                    toNormX = targetNormX,
                                                    targetKey = item.targetKey,
                                                    color = edgeColor,
                                                    startZoom = zoom,
                                                    startPanX = panX,
                                                    startPanY = panY,
                                                    midZoom = midZ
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

private fun prepareArcCoords(data: ArcGraphData): PreparedArcCoords {
    val n = data.fromKeys.size
    val book1 = ByteArray(n)
    val book2 = ByteArray(n)
    val x1 = FloatArray(n)
    val x2 = FloatArray(n)
    val minX = FloatArray(n)
    val maxX = FloatArray(n)
    val rgb = IntArray(n)
    val bucket = ByteArray(n)
    val boost = FloatArray(n)
    val invMaxW = 1f / max(1, data.maxWeight).toFloat()

    for (i in 0 until n) {
        val fk = data.fromKeys[i]
        val tk = data.toKeys[i]
        book1[i] = BibleBooks.keyBookId(fk).coerceIn(1, 77).toByte()
        book2[i] = BibleBooks.keyBookId(tk).coerceIn(1, 77).toByte()
        val nx1 = resolveNormX(data, fk)
        val nx2 = resolveNormX(data, tk)
        x1[i] = nx1
        x2[i] = nx2
        minX[i] = if (nx1 < nx2) nx1 else nx2
        maxX[i] = if (nx1 > nx2) nx1 else nx2
        val span = abs(nx2 - nx1).coerceIn(0f, 1f)
        rgb[i] = arcSpectrumColor(span).toArgb() and 0x00FFFFFF
        bucket[i] = (span * (BUCKET_COUNT - 1)).toInt().coerceIn(0, BUCKET_COUNT - 1).toByte()
        boost[i] = 0.6f + 0.8f * sqrt(data.weights[i].toFloat() * invMaxW)
    }

    return PreparedArcCoords(
        count = n,
        fromKeys = data.fromKeys,
        toKeys = data.toKeys,
        weights = data.weights,
        book1 = book1,
        book2 = book2,
        x1 = x1,
        x2 = x2,
        minX = minX,
        maxX = maxX,
        rgb = rgb,
        bucket = bucket,
        boost = boost,
        bookStartX = data.bookStartX,
        bookEndX = data.bookEndX,
        maxWeight = data.maxWeight,
        isDemo = data.isDemo
    )
}

private fun buildGestureSubset(
    p: PreparedArcCoords,
    mode: ArcFilterMode,
    bookFilter: Int?,
    threshold: Float
): GestureSubset {
    val minW = computeMinWeight(p.maxWeight, threshold)
    val tempIdx = IntArray(min(p.count, GESTURE_INDEX_CAP))
    val bins = FloatArray(LIVE_HIST_BINS)
    val binIsNt = BooleanArray(LIVE_HIST_BINS)
    val ntBoundary = p.bookStartX[51]
    var subsetCount = 0
    var totalMatching = 0

    for (i in 0 until p.count) {
        if (p.weights[i] < minW && !p.isDemo) break
        if (!matchesFilterFast(p.book1[i].toInt(), p.book2[i].toInt(), mode, bookFilter)) continue
        totalMatching++
        if (subsetCount < tempIdx.size) {
            tempIdx[subsetCount++] = i
        }
        val nx1 = p.x1[i]
        val nx2 = p.x2[i]
        val inc = if (p.isDemo) 1f else p.boost[i]
        val b1 = (nx1 * (LIVE_HIST_BINS - 1)).roundToInt().coerceIn(0, LIVE_HIST_BINS - 1)
        val b2 = (nx2 * (LIVE_HIST_BINS - 1)).roundToInt().coerceIn(0, LIVE_HIST_BINS - 1)
        bins[b1] += inc
        bins[b2] += inc
        if (nx1 >= ntBoundary) binIsNt[b1] = true
        if (nx2 >= ntBoundary) binIsNt[b2] = true
    }

    var maxBin = 1f
    for (v in bins) if (v > maxBin) maxBin = v
    val invMax = 1f / maxBin
    val binColors = IntArray(LIVE_HIST_BINS)
    for (b in bins.indices) {
        val nh = sqrt(bins[b] * invMax)
        bins[b] = nh
        val col = if (binIsNt[b]) {
            lerp(Color(0xFF42C5FF), Color(0xFFFFD8A8), nh * 0.7f)
        } else {
            lerp(Color(0xFF7B6CFF), Color(0xFF66E6FF), nh * 0.75f)
        }
        binColors[b] = col.toArgb() and 0x00FFFFFF
    }

    val indices = if (subsetCount == tempIdx.size) tempIdx else tempIdx.copyOf(subsetCount)
    return GestureSubset(indices, bins, binColors, totalMatching, minW)
}

/** Пакетный рендер жестов и перелёта: плотная гистограмма без "редких палок" + 16 вызовов drawLines. */
private fun drawBatchedLiveVectorPreview(
    canvas: AndroidCanvas,
    p: PreparedArcCoords,
    subset: GestureSubset,
    batch: LineBucketBatch,
    bucketColors: IntArray,
    arcPaint: Paint,
    rayPaint: Paint,
    w: Float,
    h: Float,
    padX: Float,
    usableW: Float,
    zoom: Float,
    panX: Float,
    screenHorizonY: Float,
    maxV: Float,
    dimFactor: Float,
    toScreenX: (Float) -> Float
) {
    batch.reset()
    val alphaInt = ((if (p.isDemo) 185f else if (zoom >= 10f) 102f else 72f) * dimFactor)
        .roundToInt().coerceIn(18, 235)
    for (b in 0 until BUCKET_COUNT) {
        bucketColors[b] = (alphaInt shl 24) or BUCKET_BASE_RGB[b]
    }
    arcPaint.strokeWidth = if (p.isDemo) 2.4f else 1.25f

    val liveCap = when {
        p.isDemo -> subset.indices.size
        zoom >= 10f -> 380
        zoom >= 4f -> 480
        else -> 620
    }
    val segCap = if (zoom >= 10f) 10 else 12
    val indices = subset.indices
    var drawn = 0

    for (k in indices.indices) {
        val i = indices[k]
        val left = toScreenX(p.minX[i])
        val right = toScreenX(p.maxX[i])
        if (right < -16f || left > w + 16f || right - left < 2f) continue
        val r = (right - left) * 0.5f
        val ry = min(r, maxV)
        val spanVisible = (min(right, w) - max(left, 0f)).coerceAtLeast(10f)
        val segs = (spanVisible / 85f).roundToInt().coerceIn(5, segCap)
        val bIdx = p.bucket[i].toInt()
        batch.emitArc(bIdx, left, right, screenHorizonY, ry, w, h, segs, canvas, arcPaint, bucketColors[bIdx])
        drawn++
        if (drawn >= liveCap) break
    }
    batch.flushAll(canvas, arcPaint, bucketColors)

    // Отрисовываем только видимый отрезок из 3 600 бинов -> густой красивый график даже на 30×!
    if (screenHorizonY > -20f && screenHorizonY < h + 260f) {
        val invUsableZoom = 1f / (usableW * zoom).coerceAtLeast(1f)
        val viewMinNorm = ((-w * 0.5f - panX) / zoom + w * 0.5f - padX) * invUsableZoom * zoom
        val viewMaxNorm = ((w * 0.5f - panX) / zoom + w * 0.5f - padX) * invUsableZoom * zoom
        val bStart = (viewMinNorm * (LIVE_HIST_BINS - 1)).toInt().coerceIn(0, LIVE_HIST_BINS - 1)
        val bEnd = (viewMaxNorm * (LIVE_HIST_BINS - 1)).toInt().coerceIn(0, LIVE_HIST_BINS - 1)
        val visibleCount = (bEnd - bStart + 1).coerceAtLeast(1)
        val step = max(1, visibleCount / 360)

        val histH = (h * HIST_HEIGHT_FRAC).coerceAtLeast(40f)
        rayPaint.strokeWidth = max(1.4f, (w / max(1f, visibleCount.toFloat() / step)) * 0.72f).coerceAtMost(4.5f)
        val bins = subset.overviewBins
        val colors = subset.overviewBinColors
        var b = bStart
        while (b <= bEnd) {
            var peakH = bins[b]
            var peakIdx = b
            val grpEnd = min(bEnd, b + step - 1)
            var g = b + 1
            while (g <= grpEnd) {
                if (bins[g] > peakH) {
                    peakH = bins[g]
                    peakIdx = g
                }
                g++
            }
            if (peakH > 0.01f) {
                val x = toScreenX(peakIdx.toFloat() / (LIVE_HIST_BINS - 1))
                val rAlpha = ((0.44f + 0.44f * peakH) * dimFactor * 255f).roundToInt().coerceIn(14, 235)
                rayPaint.color = (rAlpha shl 24) or colors[peakIdx]
                canvas.drawLine(x, screenHorizonY, x, screenHorizonY - peakH * histH, rayPaint)
            }
            b += step
        }
    }
}

private fun DrawScope.drawHighlightArc(
    sx1: Float,
    sx2: Float,
    screenW: Float,
    screenH: Float,
    horizonY: Float,
    maxVerticalR: Float,
    color: Color,
    strokeWidth: Float,
    reusablePath: Path
) {
    val left = min(sx1, sx2)
    val right = max(sx1, sx2)
    if (right < -20f || left > screenW + 20f) return
    val r = (right - left) * 0.5f
    if (r < 0.8f || horizonY > screenH + 20f) return
    val ry = min(r, maxVerticalR)
    if (horizonY + ry < -20f) return

    if (r <= screenW * 2.0f) {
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
        val xs = max(left, -16f)
        val xe = min(right, screenW + 16f)
        val thS = acos(((xs - cx) / r).coerceIn(-1f, 1f))
        val thE = acos(((xe - cx) / r).coerceIn(-1f, 1f))
        reusablePath.reset()
        val steps = 18
        for (s in 0..steps) {
            val th = thS + (thE - thS) * (s.toFloat() / steps)
            val x = cx + r * cos(th)
            val y = horizonY + ry * sin(th)
            if (s == 0) reusablePath.moveTo(x, y) else reusablePath.lineTo(x, y)
        }
        drawPath(path = reusablePath, color = color, style = Stroke(width = strokeWidth))
    }
}

private fun buildViewportVectorLayer(
    prepared: PreparedArcCoords,
    minWeight: Int,
    screenW: Int,
    screenH: Int,
    zoom: Float,
    panX: Float,
    panY: Float,
    filterMode: ArcFilterMode,
    bookFilter: Int?,
    threshold: Float,
    isCancelled: () -> Boolean
): CachedViewportLayer? {
    val scaleFactor = min(1f, min(1600f / screenW.toFloat(), 2100f / screenH.toFloat()))
    val bmpW = (screenW * scaleFactor).roundToInt().coerceAtLeast(100)
    val bmpH = (screenH * scaleFactor).roundToInt().coerceAtLeast(100)
    val bmpWf = bmpW.toFloat()
    val bmpHf = bmpH.toFloat()

    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val w = screenW.toFloat()
    val h = screenH.toFloat()
    val padX = w * 0.03f
    val usableW = (w - 2f * padX).coerceAtLeast(1f)
    val horizonY = h * 0.50f
    val maxV = (h * 0.42f).coerceAtLeast(80f) * min(zoom, 4.5f) * scaleFactor
    val screenHorizonY = ((horizonY - h * 0.5f) * zoom + h * 0.5f + panY) * scaleFactor
    val maxHistHeight = (h * HIST_HEIGHT_FRAC).coerceAtLeast(45f) * scaleFactor
    val halfW = w * 0.5f
    val bmpScale = usableW * zoom * scaleFactor
    val bmpOrigin = ((padX - halfW) * zoom + halfW + panX) * scaleFactor

    val drawCap = when {
        prepared.isDemo -> prepared.count
        zoom >= 10f -> 6_500
        zoom >= 4f -> 10_000
        else -> 16_000
    }
    val segCap = if (zoom >= 10f) 10 else 12
    val binCount = (bmpW / 2.6f).roundToInt().coerceIn(220, 480)
    val bins = FloatArray(binCount)
    val binIsNt = BooleanArray(binCount)
    val ntBoundary = prepared.bookStartX[51]
    val binScale = (binCount - 1) / bmpWf

    val baseAlpha = when {
        prepared.isDemo -> 195f
        zoom >= 10f -> 76f
        zoom >= 4f -> 52f
        else -> 32f
    }
    val bucketColors = IntArray(BUCKET_COUNT) { idx ->
        (baseAlpha.toInt().coerceIn(18, 235) shl 24) or BUCKET_BASE_RGB[idx]
    }
    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = when {
            prepared.isDemo -> 2.8f * scaleFactor
            zoom >= 6f -> 1.45f * scaleFactor
            else -> 1.2f * scaleFactor
        }
    }
    val batch = LineBucketBatch(floatsPerBucket = 16_384)
    var drawn = 0

    for (i in 0 until prepared.count) {
        if ((i and 255) == 0 && isCancelled()) {
            bitmap.recycle()
            return null
        }
        if (prepared.weights[i] < minWeight && !prepared.isDemo) break
        if (!matchesFilterFast(prepared.book1[i].toInt(), prepared.book2[i].toInt(), filterMode, bookFilter)) continue

        val nx1 = prepared.minX[i]
        val nx2 = prepared.maxX[i]
        val left = bmpOrigin + nx1 * bmpScale
        val right = bmpOrigin + nx2 * bmpScale
        if (right < -16f || left > bmpWf + 16f) continue

        val inc = prepared.boost[i]
        if (left >= 0f && left <= bmpWf) {
            val b1 = (left * binScale).toInt().coerceIn(0, binCount - 1)
            bins[b1] += inc
            if (nx1 >= ntBoundary) binIsNt[b1] = true
        }
        if (right >= 0f && right <= bmpWf) {
            val b2 = (right * binScale).toInt().coerceIn(0, binCount - 1)
            bins[b2] += inc
            if (nx2 >= ntBoundary) binIsNt[b2] = true
        }

        if (drawn >= drawCap) continue
        val r = (right - left) * 0.5f
        if (r < 0.8f) continue
        val ry = min(r, maxV)
        val spanVisible = (min(right, bmpWf) - max(left, 0f)).coerceAtLeast(10f)
        val segs = (spanVisible / 80f).roundToInt().coerceIn(5, segCap)
        val bIdx = prepared.bucket[i].toInt()
        batch.emitArc(bIdx, left, right, screenHorizonY, ry, bmpWf, bmpHf, segs, canvas, arcPaint, bucketColors[bIdx])
        drawn++
    }
    if (isCancelled()) {
        bitmap.recycle()
        return null
    }
    batch.flushAll(canvas, arcPaint, bucketColors)

    if (screenHorizonY > -20f && screenHorizonY < bmpHf + maxHistHeight + 20f) {
        var maxBin = 1f
        for (v in bins) if (v > maxBin) maxBin = v
        val invMaxBin = 1f / maxBin
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = max(1.3f, bmpWf / binCount * 0.95f)
            strokeCap = Paint.Cap.ROUND
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = max(3.0f, bmpWf / binCount * 2.0f)
            strokeCap = Paint.Cap.ROUND
        }
        for (b in 0 until binCount) {
            val raw = bins[b]
            if (raw <= 0f) continue
            val normH = sqrt(raw * invMaxBin)
            val hPx = normH * maxHistHeight
            val x = (b.toFloat() / (binCount - 1)) * bmpWf
            val coreColor = if (binIsNt[b]) {
                lerp(Color(0xFF42C5FF), Color(0xFFFFD8A8), normH * 0.7f)
            } else {
                lerp(Color(0xFF7B6CFF), Color(0xFF66E6FF), normH * 0.75f)
            }
            glowPaint.color = coreColor.copy(alpha = 0.22f * normH + 0.06f).toArgb()
            barPaint.color = coreColor.copy(alpha = 0.56f + 0.40f * normH).toArgb()
            canvas.drawLine(x, screenHorizonY, x, screenHorizonY - hPx, glowPaint)
            canvas.drawLine(x, screenHorizonY, x, screenHorizonY - hPx, barPaint)
        }
    }

    return CachedViewportLayer(
        bitmap = bitmap.asImageBitmap(),
        zoom = zoom,
        panX = panX,
        panY = panY,
        filterMode = filterMode,
        bookFilter = bookFilter,
        threshold = threshold
    )
}

private fun findNearestActiveVerseFast(
    p: PreparedArcCoords,
    targetNormX: Float,
    filterMode: ArcFilterMode,
    bookFilter: Int?,
    minWeight: Int
): Pair<Int, Float>? {
    if (p.count == 0) return null
    var bestKey = -1
    var bestNormX = 0f
    var bestDist = Float.MAX_VALUE

    for (i in 0 until p.count) {
        if (p.weights[i] < minWeight && !p.isDemo) break
        if (!matchesFilterFast(p.book1[i].toInt(), p.book2[i].toInt(), filterMode, bookFilter)) continue

        val d1 = abs(p.x1[i] - targetNormX)
        if (d1 < bestDist) {
            bestDist = d1
            bestKey = p.fromKeys[i]
            bestNormX = p.x1[i]
        }

        val d2 = abs(p.x2[i] - targetNormX)
        if (d2 < bestDist) {
            bestDist = d2
            bestKey = p.toKeys[i]
            bestNormX = p.x2[i]
        }
    }

    return if (bestKey != -1) bestKey to bestNormX else null
}

private fun computeMinWeight(maxWeight: Int, threshold: Float): Int {
    if (threshold <= 0.02f || maxWeight <= 2) return 1
    val scaled = (threshold * threshold * maxWeight * 0.35f).roundToInt()
    return scaled.coerceAtLeast(1)
}

private fun matchesFilterFast(
    b1: Int,
    b2: Int,
    mode: ArcFilterMode,
    bookFilter: Int?
): Boolean {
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
