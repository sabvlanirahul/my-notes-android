package com.mynotes.app.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withSave
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate
import kotlin.math.abs

/**
 * Flicker-free Jetpack Ink drawing surface supporting:
 * - Velvety textured custom brushes (including Soft Pastel / Chalk & two-coat pencils)
 * - Gapless PDF page (FillWidth, TopCenter — 1:1 coordinate parity with PdfViewer)
 * - Pinch-to-zoom (1x–5x) & two-finger scroll/pan while writing (without losing ink)
 * - Optional stylus-only palm rejection mode (fingers pan/zoom, stylus draws)
 * - Two-finger swipe to switch PDF pages when at 100% zoom
 * - World-space accurate erasing & lasso selection at any zoom level
 * - Synchronous SnapshotStateList wet-to-dry buffer (zero blink on pen lift)
 */
@Composable
fun DrawingSurface(
    pageKey: String,
    strokes: List<Stroke>,
    currentBrush: Brush,
    textureStore: CustomBrushTextureStore,
    onGetNextBrush: () -> Brush,
    onStrokesFinished: (List<Stroke>) -> Unit,
    isEraserMode: Boolean,
    isLassoMode: Boolean,
    isReadOnly: Boolean,
    twoFingerScrollEnabled: Boolean,
    stylusOnlyMode: Boolean,
    isVerticalPdf: Boolean,
    zoom: Float,
    pan: Offset,
    onTransformChange: (Float, Offset) -> Unit,
    onTwoFingerSwipePage: ((Int) -> Unit)? = null,
    lassoPath: List<Offset>,
    selectedStrokeIndices: Set<Int>,
    onEraseStart: () -> Unit,
    onErase: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    onLassoStart: (Offset) -> Unit,
    onLassoExtend: (Offset) -> Unit,
    onLassoFinish: () -> Unit,
    onCanvasTapWhenPopoverOpen: (() -> Unit)? = null,
    backgroundBitmap: Bitmap? = null,
    pageTemplate: PageTemplate = PageTemplate.PLAIN,
    pageColor: PageColor = PageColor.WHITE,
    modifier: Modifier = Modifier
) {
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val worldToScreenMatrix = remember { Matrix() }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }
    val srcOverPaint = remember { Paint().apply { blendMode = BlendMode.SrcOver } }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    // Synchronous SnapshotStateList buffer scoped per page: zero 1-frame wet-to-dry blink
    val pendingStrokes = remember(pageKey) { mutableStateListOf<Stroke>() }

    LaunchedEffect(strokes, pageKey) {
        if (pendingStrokes.isNotEmpty()) {
            if (strokes.isEmpty()) {
                pendingStrokes.clear()
            } else {
                pendingStrokes.removeAll { pending -> strokes.any { it === pending } }
            }
        }
    }

    val safeZoom = zoom.coerceIn(1f, 5f)
    worldToScreenMatrix.reset()
    worldToScreenMatrix.postScale(safeZoom, safeZoom)
    worldToScreenMatrix.postTranslate(pan.x, pan.y)

    // Inverse transform mapping pointer (screen px) -> world/stroke space
    val pointerToWorldMatrix = remember(safeZoom, pan.x, pan.y) {
        ComposeMatrix().apply {
            scale(1f / safeZoom, 1f / safeZoom, 1f)
            translate(-pan.x, -pan.y, 0f)
        }
    }

    fun screenToWorld(offset: Offset): Offset =
        Offset((offset.x - pan.x) / safeZoom, (offset.y - pan.y) / safeZoom)

    fun clampPan(rawPan: Offset, targetZoom: Float): Offset {
        if (targetZoom <= 1.01f || viewportSize.width == 0 || viewportSize.height == 0) {
            return Offset.Zero
        }
        val extraW = viewportSize.width * (targetZoom - 1f)
        val extraH = viewportSize.height * (targetZoom - 1f)
        // Allow slight vertical breathing room for writing near the bottom of PDFs
        val verticalAllowance = if (backgroundBitmap != null) {
            val aspect = backgroundBitmap.width.toFloat() / backgroundBitmap.height.coerceAtLeast(1).toFloat()
            val contentH = (viewportSize.width / aspect.coerceAtLeast(0.38f)) * targetZoom
            (contentH - viewportSize.height).coerceAtLeast(extraH)
        } else {
            extraH
        }
        return Offset(
            x = rawPan.x.coerceIn(-extraW, 0f),
            y = rawPan.y.coerceIn(-verticalAllowance, 0f)
        )
    }

    val currentZoom by rememberUpdatedState(safeZoom)
    val currentPan by rememberUpdatedState(pan)
    val currentOnTransformChange by rememberUpdatedState(onTransformChange)
    val currentOnSwipePage by rememberUpdatedState(onTwoFingerSwipePage)
    val currentIsVerticalPdf by rememberUpdatedState(isVerticalPdf)
    val currentStylusOnly by rememberUpdatedState(stylusOnlyMode)
    val currentOnGetNextBrush by rememberUpdatedState(onGetNextBrush)
    val currentOnStrokesFinished by rememberUpdatedState(onStrokesFinished)
    val currentOnEraseStart by rememberUpdatedState(onEraseStart)
    val currentOnErase by rememberUpdatedState(onErase)
    val currentOnEraseEnd by rememberUpdatedState(onEraseEnd)
    val currentOnLassoStart by rememberUpdatedState(onLassoStart)
    val currentOnLassoExtend by rememberUpdatedState(onLassoExtend)
    val currentOnLassoFinish by rememberUpdatedState(onLassoFinish)
    val currentOnCanvasTapDismiss by rememberUpdatedState(onCanvasTapWhenPopoverOpen)

    val stableNextBrush = remember { { currentOnGetNextBrush() } }
    val stableOnStrokesFinished = remember(pageKey) {
        { newStrokes: List<Stroke> ->
            pendingStrokes.addAll(newStrokes)
            currentOnStrokesFinished(newStrokes)
        }
    }

    var swipeAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            // Explicit opaque backing prevents compositor flash on pen lift
            .background(if (backgroundBitmap != null) Color.White else pageColor.color)
            // Two-finger pinch-zoom & scroll/pan while writing (Initial pass intercepts before InProgressStrokes)
            .pointerInput(twoFingerScrollEnabled, stylusOnlyMode) {
                if (!twoFingerScrollEnabled && !stylusOnlyMode) return@pointerInput
                awaitPointerEventScope {
                    var flippedInGesture = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            swipeAccum = 0f
                            flippedInGesture = false
                            continue
                        }

                        val isTwoFinger = twoFingerScrollEnabled && pressed.size >= 2
                        val isStylusRejectFinger = stylusOnlyMode &&
                            pressed.size == 1 &&
                            pressed.first().type != PointerType.Stylus &&
                            pressed.first().type != PointerType.Eraser

                        if (isTwoFinger) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val oldZoom = currentZoom
                            val oldPan = currentPan

                            val nextZoom = (oldZoom * zoomChange).coerceIn(1f, 5f)
                            val effectiveScale = nextZoom / oldZoom
                            val nextPan = if (centroid != Offset.Unspecified) {
                                clampPan((oldPan - centroid) * effectiveScale + centroid + panChange, nextZoom)
                            } else {
                                clampPan(oldPan + panChange, nextZoom)
                            }

                            currentOnTransformChange(nextZoom, nextPan)

                            // When at 100% zoom on a multi-page PDF, a brisk 2-finger swipe flips pages!
                            if (nextZoom <= 1.02f && currentOnSwipePage != null && !flippedInGesture) {
                                val axisDelta = if (currentIsVerticalPdf) panChange.y else panChange.x
                                swipeAccum += axisDelta
                                if (abs(swipeAccum) > 130f) {
                                    flippedInGesture = true
                                    currentOnSwipePage?.invoke(if (swipeAccum < 0f) 1 else -1)
                                    swipeAccum = 0f
                                }
                            }
                            event.changes.forEach { it.consume() }
                        } else if (isStylusRejectFinger) {
                            val panChange = event.calculatePan()
                            if (currentZoom > 1.01f && panChange != Offset.Zero) {
                                currentOnTransformChange(currentZoom, clampPan(currentPan + panChange, currentZoom))
                            } else if (currentZoom <= 1.02f && currentOnSwipePage != null && !flippedInGesture) {
                                val axisDelta = if (currentIsVerticalPdf) panChange.y else panChange.x
                                swipeAccum += axisDelta
                                if (abs(swipeAccum) > 130f) {
                                    flippedInGesture = true
                                    currentOnSwipePage?.invoke(if (swipeAccum < 0f) 1 else -1)
                                    swipeAccum = 0f
                                }
                            }
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
    ) {
        // Layer 0: Paper template & page tint (transformed with zoom/pan)
        PaperBackground(
            template = if (backgroundBitmap != null) PageTemplate.PLAIN else pageTemplate,
            pageColor = pageColor,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = safeZoom
                    scaleY = safeZoom
                    translationX = pan.x
                    translationY = pan.y
                }
        )

        // Layer 0.5: Gapless imported PDF page or image background (FillWidth matches PdfViewer 1:1!)
        if (backgroundBitmap != null && !backgroundBitmap.isRecycled) {
            val imageBitmap = remember(backgroundBitmap) { backgroundBitmap.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = "Document page",
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = safeZoom
                        scaleY = safeZoom
                        translationX = pan.x
                        translationY = pan.y
                    }
            )
        }

        // Layer 1: Dry ink (+ synchronous pendingStrokes not yet reflected in ViewModel list)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val nativeCanvas = drawContext.canvas.nativeCanvas
            val bounds = drawContext.size.toRect()

            fun drawSingleStroke(stroke: Stroke) {
                val isHighlighter = NoteBrushes.isHighlighterFamily(stroke.brush.family)
                if (isHighlighter) {
                    val paint = if (pageColor.isDark) srcOverPaint else multiplyPaint
                    drawContext.canvas.withSaveLayer(bounds, paint) {
                        nativeCanvas.withSave {
                            renderer.draw(
                                canvas = this,
                                stroke = stroke,
                                strokeToScreenTransform = worldToScreenMatrix
                            )
                        }
                    }
                } else {
                    nativeCanvas.withSave {
                        renderer.draw(
                            canvas = this,
                            stroke = stroke,
                            strokeToScreenTransform = worldToScreenMatrix
                        )
                    }
                }
            }

            for (i in strokes.indices) {
                drawSingleStroke(strokes[i])
            }
            for (i in pendingStrokes.indices) {
                val pending = pendingStrokes[i]
                if (strokes.none { it === pending }) {
                    drawSingleStroke(pending)
                }
            }

            // World-space lasso selection box & active lasso loop transformed to screen
            if (selectedStrokeIndices.isNotEmpty() || lassoPath.size > 1) {
                withTransform({
                    translate(left = pan.x, top = pan.y)
                    scale(scaleX = safeZoom, scaleY = safeZoom, pivot = Offset.Zero)
                }) {
                    if (selectedStrokeIndices.isNotEmpty()) {
                        var minX = Float.POSITIVE_INFINITY
                        var minY = Float.POSITIVE_INFINITY
                        var maxX = Float.NEGATIVE_INFINITY
                        var maxY = Float.NEGATIVE_INFINITY
                        var found = false
                        selectedStrokeIndices.forEach { idx ->
                            val stroke = strokes.getOrNull(idx) ?: return@forEach
                            val box = stroke.shape.computeBoundingBox() ?: return@forEach
                            minX = minOf(minX, box.xMin)
                            minY = minOf(minY, box.yMin)
                            maxX = maxOf(maxX, box.xMax)
                            maxY = maxOf(maxY, box.yMax)
                            found = true
                        }
                        if (found) {
                            val pad = (10.dp.toPx()) / safeZoom
                            drawRect(
                                color = Color(0x142563EB),
                                topLeft = Offset(minX - pad, minY - pad),
                                size = Size((maxX - minX) + pad * 2, (maxY - minY) + pad * 2)
                            )
                            drawRect(
                                color = Color(0xFF2563EB),
                                topLeft = Offset(minX - pad, minY - pad),
                                size = Size((maxX - minX) + pad * 2, (maxY - minY) + pad * 2),
                                style = DrawStroke(width = (1.8.dp.toPx()) / safeZoom, pathEffect = dashEffect)
                            )
                        }
                    }

                    if (lassoPath.size > 1) {
                        val p = Path().apply {
                            moveTo(lassoPath.first().x, lassoPath.first().y)
                            for (i in 1 until lassoPath.size) {
                                lineTo(lassoPath[i].x, lassoPath[i].y)
                            }
                        }
                        drawPath(
                            path = p,
                            color = Color(0xFF2563EB),
                            style = DrawStroke(width = (2.dp.toPx()) / safeZoom, pathEffect = dashEffect)
                        )
                    }
                }
            }
        }

        // Layer 2: Input handling (popover dismiss / read-only / lasso / eraser / wet ink)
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
                        .pointerInput(safeZoom, pan) {
                            detectDragGestures(
                                onDragStart = { offset -> currentOnLassoStart(screenToWorld(offset)) },
                                onDragEnd = { currentOnLassoFinish() },
                                onDragCancel = { currentOnLassoFinish() },
                                onDrag = { change, _ ->
                                    currentOnLassoExtend(screenToWorld(change.position))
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
                        .pointerInput(safeZoom, pan) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val w = screenToWorld(offset)
                                    currentOnEraseStart()
                                    currentOnErase(w.x, w.y)
                                },
                                onDragEnd = { currentOnEraseEnd() },
                                onDragCancel = { currentOnEraseEnd() },
                                onDrag = { change, _ ->
                                    val w = screenToWorld(change.position)
                                    currentOnErase(w.x, w.y)
                                    change.consume()
                                }
                            )
                        }
                )
            }
            else -> {
                InProgressStrokes(
                    defaultBrush = currentBrush,
                    nextBrush = stableNextBrush,
                    pointerEventToWorldTransform = pointerToWorldMatrix,
                    textureBitmapStore = textureStore,
                    onStrokesFinished = stableOnStrokesFinished
                )
            }
        }
    }
}
