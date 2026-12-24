package com.mynotes.app.ui

import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.graphics.withSave
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate

/**
 * Flicker-free Jetpack Ink drawing surface layered over customizable paper templates & tints.
 */
@Composable
fun DrawingSurface(
    strokes: List<Stroke>,
    currentBrush: Brush,
    onGetNextBrush: () -> Brush,
    onStrokesFinished: (List<Stroke>) -> Unit,
    isEraserMode: Boolean,
    onEraseStart: () -> Unit,
    onErase: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    pageTemplate: PageTemplate = PageTemplate.PLAIN,
    pageColor: PageColor = PageColor.WHITE,
    modifier: Modifier = Modifier
) {
    val renderer = remember { CanvasStrokeRenderer.create() }
    val identityMatrix = remember { Matrix() }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }
    val screenPaint = remember { Paint().apply { blendMode = BlendMode.SrcOver } }
    val highlighterFamily = remember { StockBrushes.highlighter() }

    var pendingStrokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }
    SideEffect {
        if (pendingStrokes.isNotEmpty()) {
            pendingStrokes = if (strokes.isEmpty()) {
                emptyList()
            } else {
                pendingStrokes.filter { pending -> strokes.none { it === pending } }
            }
        }
    }

    val strokesToDraw = remember(strokes, pendingStrokes) {
        if (pendingStrokes.isEmpty()) {
            strokes
        } else {
            strokes + pendingStrokes.filter { pending -> strokes.none { it === pending } }
        }
    }

    val currentOnEraseStart by rememberUpdatedState(onEraseStart)
    val currentOnErase by rememberUpdatedState(onErase)
    val currentOnEraseEnd by rememberUpdatedState(onEraseEnd)

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 0: Paper template & page tint
        PaperBackground(
            template = pageTemplate,
            pageColor = pageColor,
            modifier = Modifier.fillMaxSize()
        )

        // Layer 1: Dry ink
        Canvas(modifier = Modifier.fillMaxSize()) {
            val nativeCanvas = drawContext.canvas.nativeCanvas
            val bounds = drawContext.size.toRect()
            strokesToDraw.forEach { stroke ->
                val isHighlighter = stroke.brush.family == highlighterFamily
                if (isHighlighter) {
                    val paint = if (pageColor.isDark) screenPaint else multiplyPaint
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
        }

        // Layer 2: Eraser drag handler OR ultra-low-latency wet ink
        if (isEraserMode) {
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
        } else {
            InProgressStrokes(
                defaultBrush = currentBrush,
                nextBrush = onGetNextBrush,
                onStrokesFinished = { newStrokes ->
                    pendingStrokes = pendingStrokes + newStrokes
                    onStrokesFinished(newStrokes)
                }
            )
        }
    }
}
