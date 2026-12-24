package com.mynotes.app.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Single-page PDF viewer (HorizontalPager) with direct low-latency pen writing,
 * one shared PageTransform (1x–5x zoom & pan), finger swipe between pages at 1x
 * (or pan when zoomed), palm rejection, lazy loading, and zoom-settled sharp rendering.
 */
@Composable
fun SinglePagePdfViewer(
    docId: String,
    pdfFileName: String,
    pageCount: Int,
    pageAspectRatios: List<Float>,
    initialPageIndex: Int,
    isSmoothScroll: Boolean,
    zoom: Float,
    pan: Offset,
    onTransformChange: (Float, Offset) -> Unit,
    jumpToPageRequest: Pair<Int, Long>?,
    currentBrush: Brush,
    textureStore: CustomBrushTextureStore,
    getCachedPdfBitmap: (Int, Int) -> Bitmap?,
    loadPdfBitmap: suspend (Int, Int) -> Bitmap?,
    strokesForPage: (Int) -> List<Stroke>,
    strokeVersionToken: Int,
    onGetNextBrush: () -> Brush,
    onStrokesFinishedOnPage: (Int, List<Stroke>) -> Unit,
    onVisiblePageChanged: (Int) -> Unit,
    onPenWritingChange: (Boolean) -> Unit,
    isEraserMode: Boolean,
    isLassoMode: Boolean,
    isReadOnly: Boolean,
    fingerDrawingEnabled: Boolean,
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
    val safeInitial = initialPageIndex.coerceIn(0, safePageCount - 1)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { safePageCount })
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }
    val srcOverPaint = remember { Paint().apply { blendMode = BlendMode.SrcOver } }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var lastStylusActiveMs by remember { mutableLongStateOf(0L) }
    var settledWidth by remember { mutableIntStateOf(1440) }

    val safeZoom = zoom.coerceIn(1f, 5f)
    val currentPage = pagerState.currentPage.coerceIn(0, safePageCount - 1)

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { idx -> onVisiblePageChanged(idx) }
    }

    LaunchedEffect(jumpToPageRequest) {
        val req = jumpToPageRequest ?: return@LaunchedEffect
        val target = req.first.coerceIn(0, safePageCount - 1)
        if (isSmoothScroll) pagerState.animateScrollToPage(target)
        else pagerState.scrollToPage(target)
    }

    LaunchedEffect(safeZoom, viewportSize.width) {
        if (viewportSize.width <= 0) return@LaunchedEffect
        val desired = (viewportSize.width * safeZoom).toInt().coerceIn(1080, 2600)
        if (safeZoom <= 1.15f) {
            settledWidth = desired.coerceAtMost(1440)
        } else {
            delay(260L)
            settledWidth = desired
        }
    }

    fun clampPan(rawPan: Offset, targetZoom: Float, pageIdx: Int): Offset {
        if (viewportSize.width <= 0 || viewportSize.height <= 0 || targetZoom <= 1.01f) {
            return Offset.Zero
        }
        val ratio = pageAspectRatios.getOrElse(pageIdx) { 0.707f }.coerceIn(0.38f, 2.6f)
        val pageH = viewportSize.width.toFloat() / ratio
        val minPanX = -(viewportSize.width * (targetZoom - 1f)).coerceAtLeast(0f)
        val minPanY = -(pageH * targetZoom - viewportSize.height.toFloat()).coerceAtLeast(0f)
        return Offset(
            x = rawPan.x.coerceIn(minPanX, 0f),
            y = rawPan.y.coerceIn(minPanY, 0f)
        )
    }

    val clampedPan = clampPan(pan, safeZoom, currentPage)
    val transform = PageTransform(zoom = safeZoom, pan = clampedPan)
    // Keep InProgressStrokes in 1:1 screen pixels and convert finished strokes with scalar math
    val identityMatrix = remember { ComposeMatrix() }
    val wetBrush = remember(currentBrush, safeZoom) {
        NoteBrushes.scaleBrushForZoom(currentBrush, safeZoom)
    }

    val pendingByPage = remember(docId) { mutableStateListOf<Pair<Int, Stroke>>() }
    LaunchedEffect(strokeVersionToken, docId) {
        if (pendingByPage.isNotEmpty()) {
            pendingByPage.removeAll { (p, stroke) ->
                strokesForPage(p).any { it === stroke }
            }
        }
    }

    var lastStrokeDownTransform by remember(docId) { mutableStateOf<PageTransform?>(null) }
    var lastStrokeDownPage by remember(docId) { mutableStateOf<Int?>(null) }

    val currentZoom by rememberUpdatedState(safeZoom)
    val currentPan by rememberUpdatedState(clampedPan)
    val currentActivePage by rememberUpdatedState(currentPage)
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

    val stableNextBrush = remember {
        {
            NoteBrushes.scaleBrushForZoom(
                brush = currentOnGetNextBrush(),
                zoom = currentZoom,
                panX = currentPan.x,
                panY = currentPan.y
            )
        }
    }
    val stableOnStrokesFinished = remember(docId) {
        { screenStrokes: List<Stroke> ->
            val pIdx = (lastStrokeDownPage ?: currentActivePage).coerceIn(0, safePageCount - 1)
            val tf = lastStrokeDownTransform ?: PageTransform(currentZoom, currentPan)
            val pageStrokes = screenStrokes.mapNotNull { raw ->
                NoteBrushes.transformScreenStrokeToPage(
                    stroke = raw,
                    zoom = tf.zoom,
                    panX = tf.pan.x,
                    panY = tf.pan.y,
                    pageTopDocY = 0f
                )
            }
            if (pageStrokes.isNotEmpty()) {
                pageStrokes.forEach { pendingByPage.add(pIdx to it) }
                currentOnStrokesFinishedOnPage(pIdx, pageStrokes)
            }
        }
    }

    // Two-finger zoom/pan & palm rejection on outer container; finger swipes pager when at 1x zoom
    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color(0xFFE5E7EB))
            .onSizeChanged { viewportSize = it }
            .pointerInput(docId) {
                awaitPointerEventScope {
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

                        if (pressed.isEmpty()) continue

                        val isPalmActive = stylusDown ||
                            hasStylusEvent ||
                            (now - lastStylusActiveMs < PALM_REJECT_COOLDOWN_MS)

                        if (justStartedStylus || (isFreshDown && pressedCount == 1 && pressed.first().type == PointerType.Touch && currentFingerDraw && !isPalmActive)) {
                            lastStrokeDownTransform = PageTransform(currentZoom, currentPan)
                            lastStrokeDownPage = currentActivePage
                        }

                        if (stylusDown) {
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
                            currentOnTransformChange(nextZoom, clampPan(rawPan, nextZoom, currentActivePage))
                            event.changes.forEach { it.consume() }
                        } else if (pressed.size == 1) {
                            val p = pressed.first()
                            if (p.type == PointerType.Touch && currentZoom > 1.02f && !currentFingerDraw) {
                                val panChange = event.calculatePan()
                                if (panChange != Offset.Zero) {
                                    currentOnTransformChange(currentZoom, clampPan(currentPan + panChange, currentZoom, currentActivePage))
                                    p.consume()
                                }
                            }
                        }
                    }
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 0.dp,
            userScrollEnabled = !fingerDrawingEnabled && safeZoom <= 1.02f,
            modifier = Modifier.fillMaxSize()
        ) { pageIdx ->
            var pageBitmap by remember(pdfFileName, pageIdx) {
                mutableStateOf(getCachedPdfBitmap(pageIdx, settledWidth))
            }
            LaunchedEffect(pdfFileName, pageIdx, settledWidth) {
                val bmp = loadPdfBitmap(pageIdx, settledWidth)
                if (bmp != null && !bmp.isRecycled) pageBitmap = bmp
            }
            val ratio = pageAspectRatios.getOrElse(pageIdx) { 0.707f }.coerceIn(0.38f, 2.6f)

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ver = strokeVersionToken
                    if (ver < 0) return@Canvas
                    val savedStrokes = strokesForPage(pageIdx)
                    val z = if (pageIdx == currentPage) transform.zoom else 1f
                    val p = if (pageIdx == currentPage) transform.pan else Offset.Zero
                    val pageW = size.width
                    val pageH = pageW / ratio
                    val screenLeft = p.x
                    val screenTop = p.y
                    val screenRight = screenLeft + pageW * z
                    val screenBottom = screenTop + pageH * z

                    drawRect(
                        color = Color.White,
                        topLeft = Offset(screenLeft, screenTop),
                        size = Size(pageW * z, pageH * z)
                    )

                    val nativeCanvas = drawContext.canvas.nativeCanvas
                    val bounds = drawContext.size.toRect()

                    clipRect(left = screenLeft, top = screenTop, right = screenRight, bottom = screenBottom) {
                        val bmp = pageBitmap
                        if (bmp != null && !bmp.isRecycled) {
                            val dst = android.graphics.RectF(screenLeft, screenTop, screenRight, screenBottom)
                            nativeCanvas.drawBitmap(bmp, null, dst, AndroidPaint(AndroidPaint.FILTER_BITMAP_FLAG))
                        }

                        val pageMatrix = Matrix().apply {
                            postScale(z, z)
                            postTranslate(screenLeft, screenTop)
                        }

                        for (i in savedStrokes.indices) {
                            drawDryStroke(
                                canvas = drawContext.canvas,
                                nativeCanvas = nativeCanvas,
                                bounds = bounds,
                                renderer = renderer,
                                stroke = savedStrokes[i],
                                pageToScreen = pageMatrix,
                                isDarkPaper = false,
                                multiplyPaint = multiplyPaint,
                                srcOverPaint = srcOverPaint
                            )
                        }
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
                                    isDarkPaper = false,
                                    multiplyPaint = multiplyPaint,
                                    srcOverPaint = srcOverPaint
                                )
                            }
                        }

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
                }
            }
        }

        // Single wet-ink / eraser / lasso overlay targeting the active PDF page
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
                                    val w = PageTransform(currentZoom, currentPan).screenToPage(screenPt)
                                    currentOnLassoStart(currentActivePage, w)
                                },
                                onDragEnd = { currentOnLassoFinish() },
                                onDragCancel = { currentOnLassoFinish() },
                                onDrag = { change, _ ->
                                    val w = PageTransform(currentZoom, currentPan).screenToPage(change.position)
                                    currentOnLassoExtend(w)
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
                                    val w = PageTransform(currentZoom, currentPan).screenToPage(screenPt)
                                    val pIdx = currentActivePage
                                    currentOnEraseStart(pIdx)
                                    currentOnEraseOnPage(pIdx, w.x, w.y)
                                },
                                onDragEnd = { currentOnEraseEnd() },
                                onDragCancel = { currentOnEraseEnd() },
                                onDrag = { change, _ ->
                                    val w = PageTransform(currentZoom, currentPan).screenToPage(change.position)
                                    currentOnEraseOnPage(currentActivePage, w.x, w.y)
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
    }
}
