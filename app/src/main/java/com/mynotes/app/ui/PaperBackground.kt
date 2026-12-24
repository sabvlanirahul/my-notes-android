package com.mynotes.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate

/**
 * Renders crisp paper templates (Plain / Lined / Grid / Dotted) directly at native
 * screen DPI. Supports zoomed pages and unbounded 4-direction infinite canvas tiling.
 */
@Composable
fun PaperBackground(
    template: PageTemplate,
    pageColor: PageColor,
    modifier: Modifier = Modifier,
    spacing: Dp = 28.dp,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
    zoom: Float = 1f,
    infiniteTiling: Boolean = false
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(pageColor.color)
    ) {
        if (template == PageTemplate.PLAIN) return@Canvas
        val safeZoom = zoom.coerceIn(0.2f, 6f)
        val stepPx = (spacing.toPx() * safeZoom).coerceAtLeast(10f)
        val lineW = (1.dp.toPx() * safeZoom.coerceIn(0.55f, 1.8f))

        fun positiveMod(value: Float, mod: Float): Float {
            val r = value % mod
            return if (r < 0f) r + mod else r
        }

        val startX = if (infiniteTiling) positiveMod(offsetX, stepPx) else (offsetX + stepPx)
        val startY = if (infiniteTiling) positiveMod(offsetY, stepPx) else (offsetY + stepPx)

        when (template) {
            PageTemplate.PLAIN -> Unit
            PageTemplate.LINED -> {
                var y = startY
                while (y < size.height + stepPx) {
                    if (y >= -lineW) {
                        drawLine(
                            color = pageColor.lineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = lineW
                        )
                    }
                    y += stepPx
                }
            }
            PageTemplate.GRID -> {
                var x = startX
                while (x < size.width + stepPx) {
                    if (x >= -lineW) {
                        drawLine(
                            color = pageColor.lineColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = lineW * 0.9f
                        )
                    }
                    x += stepPx
                }
                var y = startY
                while (y < size.height + stepPx) {
                    if (y >= -lineW) {
                        drawLine(
                            color = pageColor.lineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = lineW * 0.9f
                        )
                    }
                    y += stepPx
                }
            }
            PageTemplate.DOTTED -> {
                val radius = (1.4.dp.toPx() * safeZoom.coerceIn(0.6f, 2.2f))
                var y = startY
                while (y < size.height + stepPx) {
                    if (y >= -radius) {
                        var x = startX
                        while (x < size.width + stepPx) {
                            if (x >= -radius) {
                                drawCircle(
                                    color = pageColor.dotColor,
                                    radius = radius,
                                    center = Offset(x, y)
                                )
                            }
                            x += stepPx
                        }
                    }
                    y += stepPx
                }
            }
        }
    }
}
