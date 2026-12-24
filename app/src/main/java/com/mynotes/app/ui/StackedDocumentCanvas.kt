package com.mynotes.app.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix as ComposeMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Unified, virtualized stacked-page drawing & scrolling engine used for BOTH:
 * 1) Samsung Notes–style multi-page stacked notes (with subtle page gaps + auto-add blank page)
 * 2) High-performance continuous vertical PDF scrolling (handles 100+ pages lazily!)
 *
 * Guarantees ONE shared PageTransform across page paper, PDF images, saved dry strokes,
 * live wet strokes, eraser, and lasso. Strokes are ALWAYS saved in page-local coordinates.
 */
@Composable
fun StackedDocumentCanvas(
    docId: String,
    pageCount: Int,
    pageAspectRatios: List<Float>,
    initialPageIndex: Int,
    isPdf: Boolean,
    pdfFileName: String?,
    imageBackgroundBitmap: Bitmap?,
    pageTemplate: PageTemplate,
    pageColor: PageColor,
    isPenTestNote: Boolean,
    currentBrush: Brush,
    textureStore: CustomBrushTextureStore,
    getCachedPdfBitmap: (pageIndex: Int, preferredWidthPx: Int) -> Bitmap?,
    loadPdfBitmap: suspend (pageIndex: Int, targetWidthPx: Int) -> Bitmap?,
    strokesForPage: (Int) -> List<Stroke>,
    strokeVersionToken: Int,
    onGetNextBrush: () -> Brush,
    onStrokesFinishedOnPage: (pageIndex: Int, strokes: List<Stroke>) -> Unit,
    onVisiblePageChanged: (Int) -> Unit,
    isEraserMode: Boolean,
    isLassoMode: Boolean,
    isReadOnly: Boolean,
    fingerDrawingEnabled: Boolean,
    zoom: Float,
    pan: Offset,
    onTransformChange: (Float, Offset) -> Unit,
    onPenWritingChange: (Boolean) -> Unit,
    jumpToPageRequest: Pair<Int, Long>?,
    isSmoothScroll: Boolean,
    lassoPath: List<Offset>,
    lassoPageIndex: Int,
    selectedStrokeIndices: Set<Int>,
    selectedPageIndex: Int,
    onEraseStart: (Int) -> Unit,
    onEraseOnPage: (Int, Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    onLassoStart: (Int, Offset) -> Unit,
    onLassoExtend: (Offset) -> Unit,
    onLassoFinish: () -> Unit,
    onCanvasTapWhenPopoverOpen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val density = LocalDensity.current
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }
    val srcOverPaint = remember { Paint().apply { blendMode = BlendMode.SrcOver } }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }
    val decaySpec = rememberSplineBasedDecay<Offset>()
    val scope = rememberCoroutineScope()

    val pageGapPx = with(density) { if (isPdf) 0f else 12.dp.toPx() }
    val lineStepBasePx = with(density) { 28.dp.toPx() }
    val dotBaseRadiusPx = with(density) { 1.4.dp.toPx() }
    val lineBaseWidthPx = with(density) { 1.dp.toPx() }
    val deskColor = remember(isPdf, pageColor) {
        when {
            isPdf -> Color(0xFFE5E7EB)
            pageColor.isDark -> Color(0xFF0A0D14)
            else -> Color(0xFFEAECEF)
        }
    }

    val labelPaint = remember(pageColor) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = if (pageColor.isDark) android.graphics.Color.rgb(203, 213, 225)
            else android.graphics.Color.rgb(71, 85, 105)
            textSize = 26f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
    }
    val subLabelPaint = remember(pageColor) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = if (pageColor.isDark) android.graphics.Color.rgb(148, 163, 184)
            else android.graphics.Color.rgb(100, 116, 139)
            textSize = 21f
        }
    }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var lastStylusActiveMs by remember { mutableLongStateOf(0L) }
    var flingJob by remember { mutableStateOf<Job?>(null) }
    var jumpJob by remember { mutableStateOf<Job?>(null) }
    var isFastScrolling by remember { mutableStateOf(false) }
    var isScrollingIndicatorVisible by remember { mutableStateOf(false) }
    var hideIndicatorJob by remember { mutableStateOf<Job?>(null) }
    var activePageOverlay by remember(docId) { mutableIntStateOf(initialPageIndex.coerceIn(0, safePageCount - 1)) }
    var appliedInitialJump by remember(docId) { mutableStateOf(false) }

    val safeZoom = zoom.coerceIn(1f, 5f)
    val pageWidth = viewportSize.width.toFloat().coerceAtLeast(1f)

    // Precompute prefix sums for O(log N) visibility & hit-testing even on 100+ page PDFs!
    val (pageTops, pageHeights, totalDocHeight) = remember(safePageCount, pageAspectRatios, pageWidth, pageGapPx, imageBackgroundBitmap, isPdf) {
        val tops = FloatArray(safePageCount)
        val heights = FloatArray(safePageCount)
        var cursorY = 0f
        val imgRatio = if (!isPdf && imageBackgroundBitmap != null && !imageBackgroundBitmap.isRecycled) {
            (imageBackgroundBitmap.width.toFloat() / imageBackgroundBitmap.height.coerceAtLeast(1).toFloat())
                .coerceIn(0.38f, 2.6f)
        } else null
        for (i in 0 until safePageCount) {
            val ratio = imgRatio ?: pageAspectRatios.getOrElse(i) { 0.707f }.coerceIn(0.38f, 2.6f)
            val h = pageWidth / ratio
            tops[i] = cursorY
            heights[i] = h
            cursorY += h + if (i < safePageCount - 1) pageGapPx else 0f
        }
        Triple(tops, heights, cursorY.coerceAtLeast(1f))
    }

    fun findPageAtDocY(docY: Float): Int {
        var lo = 0
        var hi = safePageCount - 1
        var result = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (pageTops[mid] <= docY) {
                result = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return result.coerceIn(0, safePageCount - 1)
    }

    fun clampPan(rawPan: Offset, targetZoom: Float): Offset {
        if (viewportSize.width <= 0 || viewportSize.height <= 0) return Offset.Zero
        val maxPanX = 0f
        val minPanX = -(pageWidth * (targetZoom - 1f)).coerceAtLeast(0f)
        val contentH = totalDocHeight * targetZoom
        val minPanY = -(contentH - viewportSize.height.toFloat()).coerceAtLeast(0f)
        return Offset(
            x = if (targetZoom <= 1.01f) 0f else rawPan.x.coerceIn(minPanX, maxPanX),
            y = rawPan.y.coerceIn(minPanY, 0f)
        )
    }

    val clampedPan = clampPan(pan, safeZoom)
    val docTransform = PageTransform(zoom = safeZoom, pan = clampedPan)
    // Keep InProgressStrokes in 1:1 screen pixels and convert finished strokes with scalar math
    val identityMatrix = remember { ComposeMatrix() }
    val wetBrush = remember(currentBrush, safeZoom) {
        NoteBrushes.scaleBrushForZoom(currentBrush, safeZoom)
    }

    // Apply saved lastPageIndex once viewport dimensions are known (reopens PDF at last page viewed!)
    LaunchedEffect(docId, viewportSize.width, viewportSize.height, pageTops.size) {
        if (!appliedInitialJump && viewportSize.width > 0 && viewportSize.height > 0) {
            appliedInitialJump = true
            val targetIdx = initialPageIndex.coerceIn(0, safePageCount - 1)
            if (targetIdx > 0) {
                val targetPan = clampPan(Offset(0f, -pageTops[targetIdx] * safeZoom), safeZoom)
                onTransformChange(safeZoom, targetPan)
            }
        }
    }

    fun showScrollBadgeBriefly() {
        isScrollingIndicatorVisible = true
        hideIndicatorJob?.cancel()
        hideIndicatorJob = scope.launch {
            delay(1300L)
            if (!isFastScrolling) {
                isScrollingIndicatorVisible = false
            }
        }
    }

    // Handle external jump requests (up/down arrows, jump-to-page dialog, fast-scroll)
    LaunchedEffect(jumpToPageRequest) {
        val req = jumpToPageRequest ?: return@LaunchedEffect
        if (viewportSize.width <= 0 || viewportSize.height <= 0) return@LaunchedEffect
        val targetIdx = req.first.coerceIn(0, safePageCount - 1)
        val targetPan = clampPan(Offset(clampedPan.x, -pageTops[targetIdx] * safeZoom), safeZoom)
        flingJob?.cancel()
        jumpJob?.cancel()
        showScrollBadgeBriefly()
        if (isSmoothScroll && !isFastScrolling) {
            val startPan = clampedPan
            jumpJob = scope.launch {
                val anim = Animatable(startPan.y)
                anim.animateTo(targetPan.y) {
                    onTransformChange(safeZoom, clampPan(Offset(clampedPan.x, value), safeZoom))
                }
            }
        } else {
            onTransformChange(safeZoom, targetPan)
        }
    }

    // Compute visible page range in O(log N)
    val viewportH = viewportSize.height.toFloat().coerceAtLeast(1f)
    val visibleTopDocY = (-clampedPan.y / safeZoom).coerceAtLeast(0f)
    val visibleBottomDocY = ((-clampedPan.y + viewportH) / safeZoom).coerceAtLeast(0f)
    val firstVisiblePage = findPageAtDocY(visibleTopDocY)
    val lastVisiblePage = findPageAtDocY(visibleBottomDocY)
    val primaryVisiblePage = findPageAtDocY(visibleTopDocY + (viewportH / safeZoom) * 0.25f)

    LaunchedEffect(primaryVisiblePage) {
        activePageOverlay = primaryVisiblePage
        onVisiblePageChanged(primaryVisiblePage)
    }

    // Lazy PDF bitmap state map + settled hi-res sharpness boost when zoomed
    val pdfBitmaps = remember(docId, pdfFileName) { mutableStateMapOf<Int, Bitmap>() }
    var settledTargetWidth by remember { mutableIntStateOf(1440) }
    LaunchedEffect(safeZoom, viewportSize.width) {
        if (!isPdf || viewportSize.width <= 0) return@LaunchedEffect
        val desired = (viewportSize.width * safeZoom).toInt().coerceIn(1080, 2600)
        if (safeZoom <= 1.15f) {
            settledTargetWidth = desired.coerceAtMost(1440)
        } else {
            delay(260L)
            settledTargetWidth = desired
        }
    }

    LaunchedEffect(pdfFileName, firstVisiblePage, lastVisiblePage, settledTargetWidth, isFastScrolling) {
        if (!isPdf || pdfFileName == null || viewportSize.width <= 0) return@LaunchedEffect
        val targetRange = if (isFastScrolling) {
            firstVisiblePage..lastVisiblePage
        } else {
            (firstVisiblePage - 1).coerceAtLeast(0)..(lastVisiblePage + 2).coerceAtMost(safePageCount - 1)
        }
        // Evict distant bitmaps from the Compose map so 100+ page PDFs stay feather-light
        val keysToRemove = pdfBitmaps.keys.filter { it < firstVisiblePage - 4 || it > lastVisiblePage + 4 }
        keysToRemove.forEach { pdfBitmaps.remove(it) }

        for (p in targetRange) {
            getCachedPdfBitmap(p, settledTargetWidth)?.let { cached ->
                if (!cached.isRecycled) pdfBitmaps[p] = cached
            }
        }
        for (p in targetRange) {
            val loaded = loadPdfBitmap(p, settledTargetWidth)
            if (loaded != null && !loaded.isRecycled) {
                pdfBitmaps[p] = loaded
            }
        }
    }

    // Synchronous wet-to-dry buffer keyed per page (zero 1-frame blink on pen lift!)
    val pendingByPage = remember(docId) { mutableStateListOf<Pair<Int, Stroke>>() }
    LaunchedEffect(strokeVersionToken, docId) {
        if (pendingByPage.isNotEmpty()) {
            pendingByPage.removeAll { (p, stroke) ->
                val saved = strokesForPage(p)
                saved.any { it === stroke }
            }
        }
    }

    var lastStrokeDownTransform by remember(docId) { mutableStateOf<PageTransform?>(null) }
    var lastStrokeDownPageTop by remember(docId) { mutableStateOf(0f) }

    val currentZoom by rememberUpdatedState(safeZoom)
    val currentPan by rememberUpdatedState(clampedPan)
    val currentPageTops by rememberUpdatedState(pageTops)
    val currentPageHeights by rememberUpdatedState(pageHeights)
    val currentTotalH by rememberUpdatedState(totalDocHeight)
    val currentViewportSize by rememberUpdatedState(viewportSize)
    val currentFingerDraw by rememberUpdatedState(fingerDrawingEnabled)
    val currentOnTransformChange by rememberUpdatedState(onTransformChange)
    val currentOnPenWriting by rememberUpdatedState(onPenWritingChange)
    val currentOnGetNextBrush by rememberUpdatedState(onGetNextBrush)
    val currentOnStrokesFinishedOnPage by rememberUpdatedState(onStrokesFinishedOnPage)
    val currentOnEraseStart by rememberUpdatedState(onEraseStart)
    val currentOnEraseOnPage by rememberUpdatedState(onEraseOnPage)
    val currentOnEraseEnd by rememberUpdatedState(onEraseEnd)
    val currentOnLassoStart by rememberUpdatedState(onLassoStart)
    val currentOnLassoExtend by rememberUpdatedState(onLassoExtend)
    val currentOnLassoFinish by rememberUpdatedState(onLassoFinish)
    val currentOnCanvasTapDismiss by rememberUpdatedState(onCanvasTapWhenPopoverOpen)

    fun docToPage(docPt: Offset): Pair<Int, Offset> {
        val tops = currentPageTops
        var lo = 0
        var hi = tops.lastIndex
        var page = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (tops[mid] <= docPt.y) {
                page = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return page to Offset(docPt.x, docPt.y - tops[page])
    }

    fun clampWithLatest(rawPan: Offset, targetZoom: Float): Offset {
        val vp = currentViewportSize
        if (vp.width <= 0 || vp.height <= 0) return Offset.Zero
        val minPanX = -(vp.width * (targetZoom - 1f)).coerceAtLeast(0f)
        val minPanY = -(currentTotalH * targetZoom - vp.height.toFloat()).coerceAtLeast(0f)
        return Offset(
            x = if (targetZoom <= 1.01f) 0f else rawPan.x.coerceIn(minPanX, 0f),
            y = rawPan.y.coerceIn(minPanY, 0f)
        )
    }

    val stableNextBrush = remember {
        {
            val tf = lastStrokeDownTransform ?: PageTransform(currentZoom, currentPan)
            NoteBrushes.scaleBrushForZoom(
                brush = currentOnGetNextBrush(),
                zoom = tf.zoom,
                panX = tf.pan.x,
                panY = tf.pan.y,
                pageTopDocY = lastStrokeDownPageTop
            )
        }
    }
    val stableOnStrokesFinished = remember(docId) {
        { screenStrokes: List<Stroke> ->
            val tops = currentPageTops
            val tf = lastStrokeDownTransform ?: PageTransform(currentZoom, currentPan)
            val grouped = mutableMapOf<Int, MutableList<Stroke>>()
            for (s in screenStrokes) {
                if (s.inputs.size == 0) continue
                val rawCenterY = NoteBrushes.strokeCenterY(s)
                val docCenterY = (rawCenterY - tf.pan.y) / tf.zoom
                val targetPage = docToPage(Offset(0f, docCenterY)).first
                val localStroke = NoteBrushes.transformScreenStrokeToPage(
                    stroke = s,
                    zoom = tf.zoom,
                    panX = tf.pan.x,
                    panY = tf.pan.y,
                    pageTopDocY = tops[targetPage]
                ) ?: continue
                pendingByPage.add(targetPage to localStroke)
                grouped.getOrPut(targetPage) { mutableListOf() }.add(localStroke)
            }
            grouped.forEach { (pageIdx, list) ->
                currentOnStrokesFinishedOnPage(pageIdx, list)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(deskColor)
            .onSizeChanged { viewportSize = it }
            // Unified gesture controller: Stylus writes (never scrolls!), Palm rejected,
            // 1 finger scrolls with smooth spline fling, 2 fingers zoom & pan around centroid.
            .pointerInput(docId) {
                awaitPointerEventScope {
                    val velocityTracker = VelocityTracker()
                    var wasPenDown = false
                    var prevPressedCount = 0
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val now = SystemClock.uptimeMillis()

                        val hasStylusEvent = event.changes.any {
                            it.type == PointerType.Stylus || it.type == PointerType.Eraser
                        }
                        if (hasStylusEvent) lastStylusActiveMs = now

                        val stylusDown = event.changes.any {
                            it.pressed && (it.type == PointerType.Stylus || it.type == PointerType.Eraser)
                        }
                        val justStartedStylus = stylusDown && !wasPenDown
                        if (stylusDown != wasPenDown) {
                            wasPenDown = stylusDown
                            currentOnPenWriting(stylusDown)
                        }

                        val pressed = event.changes.filter { it.pressed }
                        val pressedCount = pressed.size
                        val isFreshDown = prevPressedCount == 0 && pressedCount > 0
                        prevPressedCount = pressedCount

                        if (pressed.isEmpty()) {
                            if (event.type == PointerEventType.Release && !currentFingerDraw) {
                                val vel = velocityTracker.calculateVelocity()
                                velocityTracker.resetTracking()
                                val speedSq = vel.x * vel.x + vel.y * vel.y
                                if (speedSq > 220f * 220f && !stylusDown && now - lastStylusActiveMs > PALM_REJECT_COOLDOWN_MS) {
                                    flingJob?.cancel()
                                    val startPan = currentPan
                                    val fixedZoom = currentZoom
                                    flingJob = scope.launch {
                                        val anim = Animatable(startPan, Offset.VectorConverter)
                                        anim.animateDecay(Offset(vel.x, vel.y), decaySpec) {
                                            val clamped = clampWithLatest(value, fixedZoom)
                                            currentOnTransformChange(fixedZoom, clamped)
                                            showScrollBadgeBriefly()
                                        }
                                    }
                                }
                            }
                            continue
                        }

                        flingJob?.cancel()
                        jumpJob?.cancel()

                        val isPalmActive = stylusDown ||
                            hasStylusEvent ||
                            (now - lastStylusActiveMs < PALM_REJECT_COOLDOWN_MS)

                        if (justStartedStylus || (isFreshDown && pressedCount == 1 && pressed.first().type == PointerType.Touch && currentFingerDraw && !isPalmActive)) {
                            lastStrokeDownTransform = PageTransform(currentZoom, currentPan)
                            val downPos = if (justStartedStylus) {
                                event.changes.firstOrNull {
                                    it.pressed && (it.type == PointerType.Stylus || it.type == PointerType.Eraser)
                                }?.position
                            } else {
                                pressed.firstOrNull()?.position
                            }
                            val downDocY = if (downPos != null) {
                                (downPos.y - currentPan.y) / currentZoom
                            } else {
                                -currentPan.y / currentZoom
                            }
                            val downPageIdx = docToPage(Offset(0f, downDocY)).first
                            lastStrokeDownPageTop = currentPageTops.getOrElse(downPageIdx) { 0f }
                        }

                        if (stylusDown) {
                            // Never let a resting palm trigger pinch-zoom/pan while writing with stylus
                            event.changes.filter { it.type == PointerType.Touch }.forEach { it.consume() }
                            continue
                        }

                        if (isPalmActive) {
                            event.changes.filter { it.type == PointerType.Touch }.forEach { it.consume() }
                            continue
                        }

                        if (pressed.size >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val oldZoom = currentZoom
                            val oldPan = currentPan
                            val nextZoom = (oldZoom * zoomChange).coerceIn(1f, 5f)
                            val effScale = nextZoom / oldZoom
                            val rawPan = if (centroid != Offset.Unspecified) {
                                (oldPan - centroid) * effScale + centroid + panChange
                            } else {
                                oldPan + panChange
                            }
                            currentOnTransformChange(nextZoom, clampWithLatest(rawPan, nextZoom))
                            showScrollBadgeBriefly()
                            velocityTracker.resetTracking()
                            event.changes.forEach { it.consume() }
                        } else if (pressed.size == 1) {
                            val p = pressed.first()
                            if (p.type == PointerType.Touch && isPalmActive) {
                                p.consume()
                            } else if (p.type == PointerType.Touch && !currentFingerDraw) {
                                val panChange = event.calculatePan()
                                if (panChange != Offset.Zero) {
                                    currentOnTransformChange(currentZoom, clampWithLatest(currentPan + panChange, currentZoom))
                                    showScrollBadgeBriefly()
                                    velocityTracker.addPosition(p.uptimeMillis, p.position)
                                }
                                p.consume()
                            }
                        }
                    }
                }
            }
    ) {
        // Layer 1: Virtualized pages + crisp paper/PDF backgrounds + razor-sharp vector dry ink
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read strokeVersionToken inside draw scope so dry ink ALWAYS invalidates on edit/undo/redo
            val ver = strokeVersionToken
            if (ver < 0) return@Canvas
            val z = docTransform.zoom
            val p = docTransform.pan
            val vpW = size.width
            val vpH = size.height
            if (vpW <= 1f || vpH <= 1f) return@Canvas
            val nativeCanvas = drawContext.canvas.nativeCanvas
            val bounds = drawContext.size.toRect()

            val scaledStep = (lineStepBasePx * z).coerceAtLeast(10f)
            val scaledLineW = (lineBaseWidthPx * z.coerceIn(0.6f, 1.8f))
            val scaledDotR = (dotBaseRadiusPx * z.coerceIn(0.6f, 2.2f))

            for (pageIdx in firstVisiblePage..lastVisiblePage) {
                if (pageIdx !in 0 until safePageCount) continue
                val topY = pageTops[pageIdx]
                val h = pageHeights[pageIdx]
                val screenLeft = p.x
                val screenTop = topY * z + p.y
                val screenW = pageWidth * z
                val screenH = h * z
                val screenRight = screenLeft + screenW
                val screenBottom = screenTop + screenH

                // Skip pages wholly offscreen
                if (screenBottom < -4f || screenTop > vpH + 4f) continue

                // Subtle shadow/border around stacked note pages (zero gap on PDFs)
                if (!isPdf) {
                    drawRect(
                        color = Color(0x14000000),
                        topLeft = Offset(screenLeft, screenTop + 2.dp.toPx()),
                        size = Size(screenW, screenH)
                    )
                }

                // Page base fill
                drawRect(
                    color = if (isPdf) Color.White else pageColor.color,
                    topLeft = Offset(screenLeft, screenTop),
                    size = Size(screenW, screenH)
                )

                clipRect(
                    left = screenLeft,
                    top = screenTop,
                    right = screenRight,
                    bottom = screenBottom
                ) {
                    // Background content: PDF bitmap / image bitmap / crisp zoomed paper lines
                    if (isPdf) {
                        val bmp = pdfBitmaps[pageIdx]
                        if (bmp != null && !bmp.isRecycled) {
                            val dst = android.graphics.RectF(screenLeft, screenTop, screenRight, screenBottom)
                            nativeCanvas.drawBitmap(bmp, null, dst, AndroidPaint(AndroidPaint.FILTER_BITMAP_FLAG))
                        } else {
                            // Subtle placeholder line while page rasterizes asynchronously
                            drawLine(
                                color = Color(0xFFE5E7EB),
                                start = Offset(screenLeft + screenW * 0.1f, screenTop + screenH * 0.45f),
                                end = Offset(screenLeft + screenW * 0.9f, screenTop + screenH * 0.45f),
                                strokeWidth = 3.dp.toPx()
                            )
                        }
                    } else if (imageBackgroundBitmap != null && !imageBackgroundBitmap.isRecycled && pageIdx == 0) {
                        val dst = android.graphics.RectF(screenLeft, screenTop, screenRight, screenBottom)
                        nativeCanvas.drawBitmap(imageBackgroundBitmap, null, dst, AndroidPaint(AndroidPaint.FILTER_BITMAP_FLAG))
                    } else {
                        when (pageTemplate) {
                            PageTemplate.PLAIN -> Unit
                            PageTemplate.LINED -> {
                                var y = screenTop + scaledStep
                                while (y < screenBottom) {
                                    if (y >= 0f && y <= vpH) {
                                        drawLine(pageColor.lineColor, Offset(screenLeft, y), Offset(screenRight, y), scaledLineW)
                                    }
                                    y += scaledStep
                                }
                            }
                            PageTemplate.GRID -> {
                                var x = screenLeft + scaledStep
                                while (x < screenRight) {
                                    drawLine(pageColor.lineColor, Offset(x, screenTop), Offset(x, screenBottom), scaledLineW * 0.9f)
                                    x += scaledStep
                                }
                                var y = screenTop + scaledStep
                                while (y < screenBottom) {
                                    if (y >= 0f && y <= vpH) {
                                        drawLine(pageColor.lineColor, Offset(screenLeft, y), Offset(screenRight, y), scaledLineW * 0.9f)
                                    }
                                    y += scaledStep
                                }
                            }
                            PageTemplate.DOTTED -> {
                                var y = screenTop + scaledStep
                                while (y < screenBottom) {
                                    if (y >= -scaledDotR && y <= vpH + scaledDotR) {
                                        var x = screenLeft + scaledStep
                                        while (x < screenRight) {
                                            drawCircle(pageColor.dotColor, scaledDotR, Offset(x, y))
                                            x += scaledStep
                                        }
                                    }
                                    y += scaledStep
                                }
                            }
                        }
                    }

                    // Shared transform for this page's dry strokes & test labels
                    val pageMatrix = Matrix().apply {
                        postScale(z, z)
                        postTranslate(screenLeft, screenTop)
                    }

                    // Optional crisp labels when viewing the Pen Style Test Page
                    if (isPenTestNote && !isPdf) {
                        nativeCanvas.save()
                        nativeCanvas.concat(pageMatrix)
                        if (pageIdx == 0) {
                            nativeCanvas.drawText("Pen Style Test Page — write below or zoom to inspect nibs", pageWidth * 0.08f, h * 0.042f, labelPaint)
                            nativeCanvas.drawText("Page 1: Core styles & Pens  ·  Scroll down for Pencils & Art", pageWidth * 0.08f, h * 0.060f, subLabelPaint)
                        } else if (pageIdx == 1) {
                            nativeCanvas.drawText("Page 2: Pencils, Pastels & Art Brushes", pageWidth * 0.08f, h * 0.048f, labelPaint)
                        }
                        NoteBrushes.penTestSpecs().filter { it.pageIndex == pageIdx }.forEach { spec ->
                            val labelY = h * (spec.yFraction - 0.025f)
                            nativeCanvas.drawText(spec.label, pageWidth * 0.08f, labelY, subLabelPaint)
                        }
                        nativeCanvas.restore()
                    }

                    // Dry strokes saved in page-local coordinates (re-rasterized crisply at screen DPI!)
                    val savedStrokes = strokesForPage(pageIdx)
                    for (i in savedStrokes.indices) {
                        drawDryStroke(
                            canvas = drawContext.canvas,
                            nativeCanvas = nativeCanvas,
                            bounds = bounds,
                            renderer = renderer,
                            stroke = savedStrokes[i],
                            pageToScreen = pageMatrix,
                            isDarkPaper = !isPdf && pageColor.isDark,
                            multiplyPaint = multiplyPaint,
                            srcOverPaint = srcOverPaint
                        )
                    }

                    // Pending strokes drawn synchronously until ViewModel emits them (zero blink!)
                    for (i in pendingByPage.indices) {
                        val (pIdx, pending) = pendingByPage[i]
                        if (pIdx == pageIdx && savedStrokes.none { it === pending }) {
                            drawDryStroke(
                                canvas = drawContext.canvas,
                                nativeCanvas = nativeCanvas,
                                bounds = bounds,
                                renderer = renderer,
                                stroke = pending,
                                pageToScreen = pageMatrix,
                                isDarkPaper = !isPdf && pageColor.isDark,
                                multiplyPaint = multiplyPaint,
                                srcOverPaint = srcOverPaint
                            )
                        }
                    }

                    // Lasso selection box & active loop in page-local coordinates
                    if ((selectedPageIndex == pageIdx && selectedStrokeIndices.isNotEmpty()) ||
                        (lassoPageIndex == pageIdx && lassoPath.size > 1)
                    ) {
                        withTransform({
                            translate(left = screenLeft, top = screenTop)
                            scale(scaleX = z, scaleY = z, pivot = Offset.Zero)
                        }) {
                            if (selectedPageIndex == pageIdx && selectedStrokeIndices.isNotEmpty()) {
                                var minX = Float.POSITIVE_INFINITY
                                var minY = Float.POSITIVE_INFINITY
                                var maxX = Float.NEGATIVE_INFINITY
                                var maxY = Float.NEGATIVE_INFINITY
                                var found = false
                                selectedStrokeIndices.forEach { idx ->
                                    val s = savedStrokes.getOrNull(idx) ?: return@forEach
                                    val box = s.shape.computeBoundingBox() ?: return@forEach
                                    minX = minOf(minX, box.xMin)
                                    minY = minOf(minY, box.yMin)
                                    maxX = maxOf(maxX, box.xMax)
                                    maxY = maxOf(maxY, box.yMax)
                                    found = true
                                }
                                if (found) {
                                    val pad = 10.dp.toPx() / z
                                    drawRect(
                                        color = Color(0x142563EB),
                                        topLeft = Offset(minX - pad, minY - pad),
                                        size = Size((maxX - minX) + pad * 2, (maxY - minY) + pad * 2)
                                    )
                                    drawRect(
                                        color = Color(0xFF2563EB),
                                        topLeft = Offset(minX - pad, minY - pad),
                                        size = Size((maxX - minX) + pad * 2, (maxY - minY) + pad * 2),
                                        style = DrawStroke(width = 1.8.dp.toPx() / z, pathEffect = dashEffect)
                                    )
                                }
                            }
                            if (lassoPageIndex == pageIdx && lassoPath.size > 1) {
                                val path = Path().apply {
                                    moveTo(lassoPath.first().x, lassoPath.first().y)
                                    for (i in 1 until lassoPath.size) {
                                        lineTo(lassoPath[i].x, lassoPath[i].y)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0xFF2563EB),
                                    style = DrawStroke(width = 2.dp.toPx() / z, pathEffect = dashEffect)
                                )
                            }
                        }
                    }
                }

                // Hairline divider separating zero-gap PDF pages subtly
                if (isPdf && pageIdx < safePageCount - 1) {
                    drawLine(
                        color = Color(0x1F000000),
                        start = Offset(screenLeft, screenBottom),
                        end = Offset(screenRight, screenBottom),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
        }

        // Layer 2: One single low-latency wet-ink / eraser / lasso input overlay
        when {
            onCanvasTapWhenPopoverOpen != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { currentOnCanvasTapDismiss?.invoke() }
                        }
                )
            }
            isReadOnly -> Unit
            isLassoMode -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(docId) {
                            detectDragGestures(
                                onDragStart = { screenPt ->
                                    val docPt = PageTransform(currentZoom, currentPan).screenToPage(screenPt)
                                    val (pageIdx, localPt) = docToPage(docPt)
                                    currentOnLassoStart(pageIdx, localPt)
                                },
                                onDragEnd = { currentOnLassoFinish() },
                                onDragCancel = { currentOnLassoFinish() },
                                onDrag = { change, _ ->
                                    val docPt = PageTransform(currentZoom, currentPan).screenToPage(change.position)
                                    val (_, localPt) = docToPage(docPt)
                                    currentOnLassoExtend(localPt)
                                    change.consume()
                                }
                            )
                        }
                )
            }
            isEraserMode -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(docId) {
                            detectDragGestures(
                                onDragStart = { screenPt ->
                                    val docPt = PageTransform(currentZoom, currentPan).screenToPage(screenPt)
                                    val (pageIdx, localPt) = docToPage(docPt)
                                    currentOnEraseStart(pageIdx)
                                    currentOnEraseOnPage(pageIdx, localPt.x, localPt.y)
                                },
                                onDragEnd = { currentOnEraseEnd() },
                                onDragCancel = { currentOnEraseEnd() },
                                onDrag = { change, _ ->
                                    val docPt = PageTransform(currentZoom, currentPan).screenToPage(change.position)
                                    val (pageIdx, localPt) = docToPage(docPt)
                                    currentOnEraseOnPage(pageIdx, localPt.x, localPt.y)
                                    change.consume()
                                }
                            )
                        }
                )
            }
            else -> {
                if (viewportSize.width > 0 && viewportSize.height > 0) {
                    InProgressStrokes(
                        defaultBrush = wetBrush,
                        nextBrush = stableNextBrush,
                        pointerEventToWorldTransform = identityMatrix,
                        textureBitmapStore = textureStore,
                        onStrokesFinished = stableOnStrokesFinished
                    )
                }
            }
        }

        // Layer 3: Subtle floating page indicator on stacked notes while scrolling
        if (!isPdf && safePageCount > 1) {
            AnimatedVisibility(
                visible = isScrollingIndicatorVisible || isFastScrolling,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xD9111827),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = "${activePageOverlay + 1} / $safePageCount",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Layer 4: Draggable fast-scroll handle on the right edge (great for 100+ page PDFs & long notes!)
        if (safePageCount > 1 && viewportSize.height > 120) {
            val maxScroll = (totalDocHeight * safeZoom - viewportH).coerceAtLeast(1f)
            val progress = (-clampedPan.y / maxScroll).coerceIn(0f, 1f)
            VerticalFastScrollBar(
                progress = progress,
                currentPageOneBased = activePageOverlay + 1,
                totalPages = safePageCount,
                visible = isPdf || isScrollingIndicatorVisible || isFastScrolling,
                onDragActiveChange = { dragging ->
                    isFastScrolling = dragging
                    if (dragging) {
                        flingJob?.cancel()
                        jumpJob?.cancel()
                        isScrollingIndicatorVisible = true
                    } else {
                        showScrollBadgeBriefly()
                    }
                },
                onProgressChange = { frac ->
                    val targetY = -frac.coerceIn(0f, 1f) * maxScroll
                    onTransformChange(safeZoom, clampPan(Offset(clampedPan.x, targetY), safeZoom))
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 18.dp, horizontal = 2.dp)
            )
        }
    }
}

/** Draggable right-edge fast-scroll thumb with live "9 / 107" callout bubble while dragging. */
@Composable
fun VerticalFastScrollBar(
    progress: Float,
    currentPageOneBased: Int,
    totalPages: Int,
    visible: Boolean,
    onDragActiveChange: (Boolean) -> Unit,
    onProgressChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    val thumbHeightDp = 48.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
    val usablePx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
    val thumbTopPx = (progress.coerceIn(0f, 1f) * usablePx).roundToInt()

    AnimatedVisibility(
        visible = visible || isDragging,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .width(if (isDragging) 118.dp else 32.dp)
                .fillMaxHeight()
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(totalPages) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            onDragActiveChange(true)
                            onProgressChange((offset.y / trackHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f))
                        },
                        onDragEnd = {
                            isDragging = false
                            onDragActiveChange(false)
                        },
                        onDragCancel = {
                            isDragging = false
                            onDragActiveChange(false)
                        },
                        onVerticalDrag = { change, _ ->
                            onProgressChange((change.position.y / trackHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f))
                            change.consume()
                        }
                    )
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, thumbTopPx) }
            ) {
                if (isDragging) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xEC111827),
                        shadowElevation = 6.dp,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "$currentPageOneBased / $totalPages",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(end = 3.dp)
                        .width(if (isDragging) 8.dp else 5.dp)
                        .height(thumbHeightDp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isDragging) Color(0xFF2563EB) else Color(0x88374151))
                )
            }
        }
    }
}
