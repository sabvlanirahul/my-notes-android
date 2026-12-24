package com.mynotes.app.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withSave
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Gapless, smooth-scrolling Vertical PDF browser with exact per-page aspect ratios
 * (zero wasted letterbox or inter-page spacing!), neighbor pre-warming, pinch/double-tap
 * zoom (1x–5x), and live dry-ink annotations aligned 1:1 with DrawingSurface.
 */
@Composable
fun VerticalPdfScrollViewer(
    fileName: String,
    pageCount: Int,
    pageAspectRatios: List<Float>,
    initialPage: Int,
    isSmoothScroll: Boolean,
    zoom: Float,
    pan: Offset,
    onTransformChange: (Float, Offset) -> Unit,
    jumpToPageRequest: Pair<Int, Long>?,
    textureStore: CustomBrushTextureStore,
    loadPageBitmap: suspend (Int) -> Bitmap?,
    strokesForPage: (Int) -> List<Stroke>,
    onVisiblePageChanged: (Int) -> Unit,
    onTapPageToDraw: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeInitial = initialPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeInitial)
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val scope = rememberCoroutineScope()
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val flingBehavior = if (isSmoothScroll) {
        ScrollableDefaults.flingBehavior()
    } else {
        rememberSnapFlingBehavior(lazyListState = listState)
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { visibleIdx ->
                onVisiblePageChanged(visibleIdx)
                // Pre-warm neighboring pages so continuous scrolling never flashes blank
                for (delta in -1..2) {
                    val target = visibleIdx + delta
                    if (target in 0 until pageCount) {
                        scope.launch { loadPageBitmap(target) }
                    }
                }
            }
    }

    LaunchedEffect(jumpToPageRequest) {
        val req = jumpToPageRequest ?: return@LaunchedEffect
        val target = req.first.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        if (isSmoothScroll) {
            listState.animateScrollToItem(target)
        } else {
            listState.scrollToItem(target)
        }
    }

    val safeZoom = zoom.coerceIn(1f, 5f)
    val currentZoom by rememberUpdatedState(safeZoom)
    val currentPan by rememberUpdatedState(pan)
    val currentOnTransformChange by rememberUpdatedState(onTransformChange)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color.White)
            .onSizeChanged { viewportSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        if (currentZoom > 1.2f) {
                            currentOnTransformChange(1f, Offset.Zero)
                        } else {
                            val nextZoom = 2.2f
                            val maxX = viewportSize.width * (nextZoom - 1f)
                            val newX = (-(tapOffset.x * (nextZoom - 1f))).coerceIn(-maxX, 0f)
                            currentOnTransformChange(nextZoom, Offset(newX, 0f))
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val oldZoom = currentZoom
                            val nextZoom = (oldZoom * zoomChange).coerceIn(1f, 5f)
                            val maxX = viewportSize.width * (nextZoom - 1f)
                            val scaledX = if (centroid != Offset.Unspecified) {
                                (currentPan.x - centroid.x) * (nextZoom / oldZoom) + centroid.x + panChange.x
                            } else {
                                currentPan.x + panChange.x
                            }
                            currentOnTransformChange(nextZoom, Offset(scaledX.coerceIn(-maxX, 0f), 0f))
                            // Feed vertical pinch/drag into continuous LazyColumn scrolling smoothly
                            if (panChange.y != 0f) {
                                listState.dispatchRawDelta(-panChange.y / nextZoom)
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pressed.size == 1 && currentZoom > 1.02f) {
                            val panChange = event.calculatePan()
                            if (panChange.x != 0f) {
                                val maxX = viewportSize.width * (currentZoom - 1f)
                                val nextX = (currentPan.x + panChange.x).coerceIn(-maxX, 0f)
                                currentOnTransformChange(currentZoom, Offset(nextX, 0f))
                            }
                            if (panChange.y != 0f) {
                                listState.dispatchRawDelta(-panChange.y / currentZoom)
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(0.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp), // ZERO gap between pages!
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = safeZoom
                    scaleY = safeZoom
                    translationX = pan.x
                    translationY = 0f
                }
        ) {
            items(count = pageCount, key = { "$fileName#$it" }) { pageIdx ->
                val aspectRatio = pageAspectRatios.getOrElse(pageIdx) { 0.707f }.coerceIn(0.38f, 2.6f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .background(Color.White)
                        .clickable { onTapPageToDraw(pageIdx) }
                ) {
                    PdfPreviewPageItem(
                        fileName = fileName,
                        pageIndex = pageIdx,
                        pageCount = pageCount,
                        renderer = renderer,
                        loadPageBitmap = loadPageBitmap,
                        strokes = strokesForPage(pageIdx)
                    )
                }
            }
        }
    }
}

/**
 * Gapless Horizontal swipe PDF browser with exact per-page aspect ratio, neighbor
 * pre-warming, smooth or instant page transitions, and pinch/double-tap zoom (1x–5x).
 */
@Composable
fun HorizontalPdfPagerViewer(
    fileName: String,
    pageCount: Int,
    pageAspectRatios: List<Float>,
    initialPage: Int,
    isSmoothScroll: Boolean,
    zoom: Float,
    pan: Offset,
    onTransformChange: (Float, Offset) -> Unit,
    jumpToPageRequest: Pair<Int, Long>?,
    textureStore: CustomBrushTextureStore,
    loadPageBitmap: suspend (Int) -> Bitmap?,
    strokesForPage: (Int) -> List<Stroke>,
    onVisiblePageChanged: (Int) -> Unit,
    onTapPageToDraw: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeInitial = initialPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { pageCount.coerceAtLeast(1) })
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val scope = rememberCoroutineScope()
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { idx ->
                onVisiblePageChanged(idx)
                for (delta in -1..2) {
                    val target = idx + delta
                    if (target in 0 until pageCount) {
                        scope.launch { loadPageBitmap(target) }
                    }
                }
            }
    }

    LaunchedEffect(jumpToPageRequest) {
        val req = jumpToPageRequest ?: return@LaunchedEffect
        val target = req.first.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        if (isSmoothScroll) {
            pagerState.animateScrollToPage(target)
        } else {
            pagerState.scrollToPage(target)
        }
    }

    val safeZoom = zoom.coerceIn(1f, 5f)
    val currentZoom by rememberUpdatedState(safeZoom)
    val currentPan by rememberUpdatedState(pan)
    val currentOnTransformChange by rememberUpdatedState(onTransformChange)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color.White)
            .onSizeChanged { viewportSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        if (currentZoom > 1.2f) {
                            currentOnTransformChange(1f, Offset.Zero)
                        } else {
                            val nextZoom = 2.2f
                            val maxX = viewportSize.width * (nextZoom - 1f)
                            val maxY = viewportSize.height * (nextZoom - 1f)
                            val newX = (-(tapOffset.x * (nextZoom - 1f))).coerceIn(-maxX, 0f)
                            val newY = (-(tapOffset.y * (nextZoom - 1f))).coerceIn(-maxY, 0f)
                            currentOnTransformChange(nextZoom, Offset(newX, newY))
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val oldZoom = currentZoom
                            val nextZoom = (oldZoom * zoomChange).coerceIn(1f, 5f)
                            val eff = nextZoom / oldZoom
                            val maxX = viewportSize.width * (nextZoom - 1f)
                            val maxY = viewportSize.height * (nextZoom - 1f)
                            val raw = if (centroid != Offset.Unspecified) {
                                (currentPan - centroid) * eff + centroid + panChange
                            } else {
                                currentPan + panChange
                            }
                            currentOnTransformChange(
                                nextZoom,
                                Offset(raw.x.coerceIn(-maxX, 0f), raw.y.coerceIn(-maxY, 0f))
                            )
                            event.changes.forEach { it.consume() }
                        } else if (pressed.size == 1 && currentZoom > 1.02f) {
                            val panChange = event.calculatePan()
                            if (panChange != Offset.Zero) {
                                val maxX = viewportSize.width * (currentZoom - 1f)
                                val maxY = viewportSize.height * (currentZoom - 1f)
                                currentOnTransformChange(
                                    currentZoom,
                                    Offset(
                                        (currentPan.x + panChange.x).coerceIn(-maxX, 0f),
                                        (currentPan.y + panChange.y).coerceIn(-maxY, 0f)
                                    )
                                )
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 0.dp,
            userScrollEnabled = safeZoom <= 1.02f,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = safeZoom
                    scaleY = safeZoom
                    translationX = pan.x
                    translationY = pan.y
                }
        ) { pageIdx ->
            val aspectRatio = pageAspectRatios.getOrElse(pageIdx) { 0.707f }.coerceIn(0.38f, 2.6f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .clickable { onTapPageToDraw(pageIdx) },
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .background(Color.White)
                ) {
                    PdfPreviewPageItem(
                        fileName = fileName,
                        pageIndex = pageIdx,
                        pageCount = pageCount,
                        renderer = renderer,
                        loadPageBitmap = loadPageBitmap,
                        strokes = strokesForPage(pageIdx)
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfPreviewPageItem(
    fileName: String,
    pageIndex: Int,
    pageCount: Int,
    renderer: CanvasStrokeRenderer,
    loadPageBitmap: suspend (Int) -> Bitmap?,
    strokes: List<Stroke>
) {
    var bitmap by remember(fileName, pageIndex) { mutableStateOf<Bitmap?>(null) }
    val identityMatrix = remember { Matrix() }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }

    LaunchedEffect(fileName, pageIndex) {
        bitmap = loadPageBitmap(pageIndex)
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            val img = remember(bmp) { bmp.asImageBitmap() }
            Image(
                bitmap = img,
                contentDescription = "PDF page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                strokeWidth = 2.4.dp
            )
        }

        if (strokes.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val nativeCanvas = drawContext.canvas.nativeCanvas
                val bounds = drawContext.size.toRect()
                for (i in strokes.indices) {
                    val stroke = strokes[i]
                    if (NoteBrushes.isHighlighterFamily(stroke.brush.family)) {
                        drawContext.canvas.withSaveLayer(bounds, multiplyPaint) {
                            nativeCanvas.withSave {
                                renderer.draw(
                                    canvas = this,
                                    stroke = stroke,
                                    strokeToScreenTransform = identityMatrix
                                )
                            }
                        }
                    } else {
                        nativeCanvas.withSave {
                            renderer.draw(
                                canvas = this,
                                stroke = stroke,
                                strokeToScreenTransform = identityMatrix
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0x88111827),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            Text(
                text = "${pageIndex + 1} / $pageCount",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}
