package com.mynotes.app.ui

import android.graphics.Matrix
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal const val PALM_REJECT_COOLDOWN_MS = 450L

/**
 * Single shared transform mapping page/document coordinates <-> screen pixels.
 *   screen = page * zoom + pan
 *   page   = (screen - pan) / zoom
 */
data class PageTransform(
    val zoom: Float = 1f,
    val pan: Offset = Offset.Zero
) {
    fun pageToScreen(page: Offset): Offset =
        Offset(page.x * zoom + pan.x, page.y * zoom + pan.y)

    fun screenToPage(screen: Offset): Offset =
        Offset((screen.x - pan.x) / zoom, (screen.y - pan.y) / zoom)

    /** Forward matrix for CanvasStrokeRenderer (sharp vector re-rasterization at any zoom). */
    fun toAndroidPageToScreen(): Matrix = Matrix().apply {
        postScale(zoom, zoom)
        postTranslate(pan.x, pan.y)
    }

    /**
     * Exact inverse matrix mapping pointer screen px -> page/world coordinates.
     * Built by inverting the exact forward ComposeMatrix (T * S) so wet & dry ink align 1:1.
     */
    fun toComposeScreenToPage(): ComposeMatrix = ComposeMatrix().apply {
        translate(pan.x, pan.y, 0f)
        scale(zoom, zoom, 1f)
        invert()
    }
}

internal fun drawDryStroke(
    canvas: androidx.compose.ui.graphics.Canvas,
    nativeCanvas: android.graphics.Canvas,
    bounds: androidx.compose.ui.geometry.Rect,
    renderer: CanvasStrokeRenderer,
    stroke: Stroke,
    pageToScreen: Matrix,
    isDarkPaper: Boolean,
    multiplyPaint: Paint,
    srcOverPaint: Paint
) {
    if (NoteBrushes.isHighlighterFamily(stroke.brush.family)) {
        val paint = if (isDarkPaper) srcOverPaint else multiplyPaint
        canvas.withSaveLayer(bounds, paint) {
            nativeCanvas.withSave {
                nativeCanvas.concat(pageToScreen)
                renderer.draw(
                    canvas = this,
                    stroke = stroke,
                    strokeToScreenTransform = pageToScreen
                )
            }
        }
    } else {
        nativeCanvas.withSave {
            nativeCanvas.concat(pageToScreen)
            renderer.draw(
                canvas = this,
                stroke = stroke,
                strokeToScreenTransform = pageToScreen
            )
        }
    }
}

/**
 * Unbounded Infinite Canvas surface with:
 * - One shared PageTransform (0.25x–5.0x zoom, unlimited 4-direction pan)
 * - Crisp screen-DPI tiled paper template & page color
 * - Sharp vector/mesh dry strokes redrawn directly with strokeToScreenTransform
 * - Live wet strokes saved in page coordinates via inverse transform
 * - Samsung Notes input: 1 finger pans with smooth fling (unless finger draw is enabled),
 *   2 fingers zoom & pan, stylus only writes, palm touches rejected while pen is near/writing.
 */
@Composable
fun InfiniteCanvasSurface(
    noteId: String,
    strokes: List<Stroke>,
    currentBrush: Brush,
    textureStore: CustomBrushTextureStore,
    onGetNextBrush: () -> Brush,
    onStrokesFinished: (List<Stroke>) -> Unit,
    isEraserMode: Boolean,
    isLassoMode: Boolean,
    isReadOnly: Boolean,
    fingerDrawingEnabled: Boolean,
    zoom: Float,
    pan: Offset,
    onTransformChange: (Float, Offset) -> Unit,
    onPenWritingChange: (Boolean) -> Unit,
    lassoPath: List<Offset>,
    selectedStrokeIndices: Set<Int>,
    onEraseStart: () -> Unit,
    onErase: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    onLassoStart: (Offset) -> Unit,
    onLassoExtend: (Offset) -> Unit,
    onLassoFinish: () -> Unit,
    onCanvasTapWhenPopoverOpen: (() -> Unit)? = null,
    pageTemplate: PageTemplate = PageTemplate.PLAIN,
    pageColor: PageColor = PageColor.WHITE,
    modifier: Modifier = Modifier
) {
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }
    val srcOverPaint = remember { Paint().apply { blendMode = BlendMode.SrcOver } }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }
    val decaySpec = rememberSplineBasedDecay<Offset>()
    val scope = rememberCoroutineScope()

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var lastStylusActiveMs by remember { mutableLongStateOf(0L) }
    var flingJob by remember { mutableStateOf<Job?>(null) }

    val safeZoom = zoom.coerceIn(0.25f, 5f)
    val transform = PageTransform(zoom = safeZoom, pan = pan)
    // Keep InProgressStrokes in 1:1 screen pixels and convert finished strokes with scalar math
    val identityMatrix = remember { ComposeMatrix() }
    val wetBrush = remember(currentBrush, safeZoom) {
        NoteBrushes.scaleBrushForZoom(currentBrush, safeZoom)
    }

    // Synchronous wet-to-dry buffer prevents 1-frame blink on pen lift
    val pendingStrokes = remember(noteId) { mutableStateListOf<Stroke>() }
    LaunchedEffect(strokes, noteId) {
        if (pendingStrokes.isNotEmpty()) {
            if (strokes.isEmpty()) pendingStrokes.clear()
            else pendingStrokes.removeAll { pending -> strokes.any { it === pending } }
        }
    }

    var lastStrokeDownTransform by remember(noteId) { mutableStateOf<PageTransform?>(null) }

    val currentTransform by rememberUpdatedState(transform)
    val currentFingerDraw by rememberUpdatedState(fingerDrawingEnabled)
    val currentOnTransformChange by rememberUpdatedState(onTransformChange)
    val currentOnPenWriting by rememberUpdatedState(onPenWritingChange)
    val currentOnGetNextBrush by rememberUpdatedState(onGetNextBrush)
    val currentOnStrokesFinished by rememberUpdatedState(onStrokesFinished)
    val currentOnEraseStart by rememberUpdatedState(onEraseStart)
    val currentOnErase by rememberUpdatedState(onErase)
    val currentOnEraseEnd by rememberUpdatedState(onEraseEnd)
    val currentOnLassoStart by rememberUpdatedState(onLassoStart)
    val currentOnLassoExtend by rememberUpdatedState(onLassoExtend)
    val currentOnLassoFinish by rememberUpdatedState(onLassoFinish)
    val currentOnCanvasTapDismiss by rememberUpdatedState(onCanvasTapWhenPopoverOpen)

    val stableNextBrush = remember {
        {
            val tf = currentTransform
            NoteBrushes.scaleBrushForZoom(
                brush = currentOnGetNextBrush(),
                zoom = tf.zoom,
                panX = tf.pan.x,
                panY = tf.pan.y
            )
        }
    }
    val stableOnStrokesFinished = remember(noteId) {
        { screenStrokes: List<Stroke> ->
            val tf = lastStrokeDownTransform ?: currentTransform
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
                pendingStrokes.addAll(pageStrokes)
                currentOnStrokesFinished(pageStrokes)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(pageColor.color)
            .onSizeChanged { viewportSize = it }
            .pointerInput(noteId) {
                awaitPointerEventScope {
                    val velocityTracker = VelocityTracker()
                    var wasPenDown = false
                    var prevPressedCount = 0
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val now = SystemClock.uptimeMillis()

                        // Track stylus hover AND active strokes for palm rejection
                        val hasStylusEvent = event.changes.any {
                            it.type == PointerType.Stylus || it.type == PointerType.Eraser
                        }
                        if (hasStylusEvent) {
                            lastStylusActiveMs = now
                        }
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
                                val velocity = velocityTracker.calculateVelocity()
                                velocityTracker.resetTracking()
                                val speedSq = velocity.x * velocity.x + velocity.y * velocity.y
                                if (speedSq > 200f * 200f && !stylusDown && now - lastStylusActiveMs > PALM_REJECT_COOLDOWN_MS) {
                                    flingJob?.cancel()
                                    val startPan = currentTransform.pan
                                    val fixedZoom = currentTransform.zoom
                                    flingJob = scope.launch {
                                        val anim = Animatable(startPan, Offset.VectorConverter)
                                        anim.animateDecay(Offset(velocity.x, velocity.y), decaySpec) {
                                            currentOnTransformChange(fixedZoom, value)
                                        }
                                    }
                                }
                            }
                            continue
                        }

                        // Cancel any active fling as soon as user touches the canvas
                        flingJob?.cancel()

                        // Palm rejection: ignore Touch pointers while stylus is down, hovering, or just lifted
                        val isPalmActive = stylusDown ||
                            hasStylusEvent ||
                            (now - lastStylusActiveMs < PALM_REJECT_COOLDOWN_MS)

                        if (justStartedStylus || (isFreshDown && pressedCount == 1 && pressed.first().type == PointerType.Touch && currentFingerDraw && !isPalmActive)) {
                            lastStrokeDownTransform = currentTransform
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
                            val oldZoom = currentTransform.zoom
                            val oldPan = currentTransform.pan
                            val nextZoom = (oldZoom * zoomChange).coerceIn(0.25f, 5f)
                            val effScale = nextZoom / oldZoom
                            val nextPan = if (centroid != Offset.Unspecified) {
                                (oldPan - centroid) * effScale + centroid + panChange
                            } else {
                                oldPan + panChange
                            }
                            currentOnTransformChange(nextZoom, nextPan)
                            velocityTracker.resetTracking()
                            event.changes.forEach { it.consume() }
                        } else if (pressed.size == 1) {
                            val p = pressed.first()
                            if (p.type == PointerType.Touch && isPalmActive) {
                                p.consume()
                            } else if (p.type == PointerType.Touch && !currentFingerDraw) {
                                val panChange = event.calculatePan()
                                if (panChange != Offset.Zero) {
                                    currentOnTransformChange(currentTransform.zoom, currentTransform.pan + panChange)
                                    velocityTracker.addPosition(p.uptimeMillis, p.position)
                                }
                                p.consume()
                            }
                        }
                    }
                }
            }
    ) {
        // Layer 0: Crisp screen-DPI infinitely tiled paper template & page color
        PaperBackground(
            template = pageTemplate,
            pageColor = pageColor,
            offsetX = transform.pan.x,
            offsetY = transform.pan.y,
            zoom = transform.zoom,
            infiniteTiling = true,
            modifier = Modifier.fillMaxSize()
        )

        // Layer 1: Dry strokes + pending wet-to-dry buffer rendered with shared PageTransform
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read transform directly inside draw lambda so Compose ALWAYS invalidates on zoom/pan!
            val z = transform.zoom
            val p = transform.pan
            val pageToScreen = Matrix().apply {
                postScale(z, z)
                postTranslate(p.x, p.y)
            }
            val nativeCanvas = drawContext.canvas.nativeCanvas
            val bounds = drawContext.size.toRect()

            for (i in strokes.indices) {
                drawDryStroke(
                    canvas = drawContext.canvas,
                    nativeCanvas = nativeCanvas,
                    bounds = bounds,
                    renderer = renderer,
                    stroke = strokes[i],
                    pageToScreen = pageToScreen,
                    isDarkPaper = pageColor.isDark,
                    multiplyPaint = multiplyPaint,
                    srcOverPaint = srcOverPaint
                )
            }
            for (i in pendingStrokes.indices) {
                val pending = pendingStrokes[i]
                if (strokes.none { it === pending }) {
                    drawDryStroke(
                        canvas = drawContext.canvas,
                        nativeCanvas = nativeCanvas,
                        bounds = bounds,
                        renderer = renderer,
                        stroke = pending,
                        pageToScreen = pageToScreen,
                        isDarkPaper = pageColor.isDark,
                        multiplyPaint = multiplyPaint,
                        srcOverPaint = srcOverPaint
                    )
                }
            }

            if (selectedStrokeIndices.isNotEmpty() || lassoPath.size > 1) {
                withTransform({
                    translate(left = p.x, top = p.y)
                    scale(scaleX = z, scaleY = z, pivot = Offset.Zero)
                }) {
                    if (selectedStrokeIndices.isNotEmpty()) {
                        var minX = Float.POSITIVE_INFINITY
                        var minY = Float.POSITIVE_INFINITY
                        var maxX = Float.NEGATIVE_INFINITY
                        var maxY = Float.NEGATIVE_INFINITY
                        var found = false
                        selectedStrokeIndices.forEach { idx ->
                            val s = strokes.getOrNull(idx) ?: return@forEach
                            val box = s.shape.computeBoundingBox() ?: return@forEach
                            minX = minOf(minX, box.xMin)
                            minY = minOf(minY, box.yMin)
                            maxX = maxOf(maxX, box.xMax)
                            maxY = maxOf(maxY, box.yMax)
                            found = true
                        }
                        if (found) {
                            val pad = (10.dp.toPx()) / z
                            drawRect(
                                color = Color(0x142563EB),
                                topLeft = Offset(minX - pad, minY - pad),
                                size = Size((maxX - minX) + pad * 2, (maxY - minY) + pad * 2)
                            )
                            drawRect(
                                color = Color(0xFF2563EB),
                                topLeft = Offset(minX - pad, minY - pad),
                                size = Size((maxX - minX) + pad * 2, (maxY - minY) + pad * 2),
                                style = DrawStroke(width = (1.8.dp.toPx()) / z, pathEffect = dashEffect)
                            )
                        }
                    }

                    if (lassoPath.size > 1) {
                        val path = Path().apply {
                            moveTo(lassoPath.first().x, lassoPath.first().y)
                            for (i in 1 until lassoPath.size) {
                                lineTo(lassoPath[i].x, lassoPath[i].y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = Color(0xFF2563EB),
                            style = DrawStroke(width = (2.dp.toPx()) / z, pathEffect = dashEffect)
                        )
                    }
                }
            }
        }

        // Layer 2: Input handling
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
                                onDragStart = { currentOnLassoStart(currentTransform.screenToPage(it)) },
                                onDragEnd = { currentOnLassoFinish() },
                                onDragCancel = { currentOnLassoFinish() },
                                onDrag = { change, _ ->
                                    currentOnLassoExtend(currentTransform.screenToPage(change.position))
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
                                    val w = currentTransform.screenToPage(offset)
                                    currentOnEraseStart()
                                    currentOnErase(w.x, w.y)
                                },
                                onDragEnd = { currentOnEraseEnd() },
                                onDragCancel = { currentOnEraseEnd() },
                                onDrag = { change, _ ->
                                    val w = currentTransform.screenToPage(change.position)
                                    currentOnErase(w.x, w.y)
                                    change.consume()
                                }
                            )
                        }
                )
            }
            else -> {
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
