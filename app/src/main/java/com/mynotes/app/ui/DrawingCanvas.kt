package com.mynotes.app.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withSave
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate

/**
 * Flicker-free Jetpack Ink drawing surface supporting:
 * - Procedural textured custom brushes (fountain, calligraphy, ballpoint, pencil, brush)
 * - Paper templates & dark paper tints with explicit opaque background (prevents SurfaceView blink)
 * - Optional PDF page / imported image background layer for direct annotation
 * - Synchronous SnapshotStateList wet-to-dry buffer cleared via LaunchedEffect (zero 1-frame flash)
 * - Geometry-based stroke eraser & freehand lasso selection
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
    val identityMatrix = remember { Matrix() }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }
    val srcOverPaint = remember { Paint().apply { blendMode = BlendMode.SrcOver } }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }

    // Synchronous SnapshotStateList buffer scoped per page: prevents wet-to-dry 1-frame blink
    // without SideEffect invalidation loops or cross-page stroke leaks.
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
            // Mutate Compose SnapshotStateList synchronously on the same UI thread run loop
            // BEFORE InProgressStrokes clears its front buffer!
            pendingStrokes.addAll(newStrokes)
            currentOnStrokesFinished(newStrokes)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Explicit opaque backing prevents SurfaceView compositor flash on pen lift
            .background(pageColor.color)
    ) {
        // Layer 0: Paper template & page tint
        PaperBackground(
            template = if (backgroundBitmap != null) PageTemplate.PLAIN else pageTemplate,
            pageColor = pageColor,
            modifier = Modifier.fillMaxSize()
        )

        // Layer 0.5: Imported PDF page or image background
        if (backgroundBitmap != null && !backgroundBitmap.isRecycled) {
            val imageBitmap = remember(backgroundBitmap) { backgroundBitmap.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = "Document page",
                contentScale = ContentScale.Fit,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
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

            // Draw settled dry strokes
            for (i in strokes.indices) {
                drawSingleStroke(strokes[i])
            }
            // Draw any just-lifted pending strokes synchronously on the same frame
            for (i in pendingStrokes.indices) {
                val pending = pendingStrokes[i]
                if (strokes.none { it === pending }) {
                    drawSingleStroke(pending)
                }
            }

            // Highlight selected lasso strokes with a crisp dashed blue bounding box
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
                    val pad = 10.dp.toPx()
                    drawRect(
                        color = Color(0x142563EB),
                        topLeft = Offset(minX - pad, minY - pad),
                        size = Size((maxX - minX) + pad * 2, (maxY - minY) + pad * 2)
                    )
                    drawRect(
                        color = Color(0xFF2563EB),
                        topLeft = Offset(minX - pad, minY - pad),
                        size = Size((maxX - minX) + pad * 2, (maxY - minY) + pad * 2),
                        style = DrawStroke(width = 1.8.dp.toPx(), pathEffect = dashEffect)
                    )
                }
            }

            // Active freehand lasso path preview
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
                    style = DrawStroke(width = 2.dp.toPx(), pathEffect = dashEffect)
                )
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
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset -> currentOnLassoStart(offset) },
                                onDragEnd = { currentOnLassoFinish() },
                                onDragCancel = { currentOnLassoFinish() },
                                onDrag = { change, _ ->
                                    currentOnLassoExtend(change.position)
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
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentOnEraseStart()
                                    currentOnErase(offset.x, offset.y)
                                },
                                onDragEnd = { currentOnEraseEnd() },
                                onDragCancel = { currentOnEraseEnd() },
                                onDrag = { change, _ ->
                                    currentOnErase(change.position.x, change.position.y)
                                    change.consume()
                                }
                            )
                        }
                )
            }
            else -> {
                // Single wet-ink surface passing textureBitmapStore so textured brushes
                // look identical during AND after writing (zero visual pop on pen lift!).
                InProgressStrokes(
                    defaultBrush = currentBrush,
                    nextBrush = stableNextBrush,
                    textureBitmapStore = textureStore,
                    onStrokesFinished = stableOnStrokesFinished
                )
            }
        }
    }
}
