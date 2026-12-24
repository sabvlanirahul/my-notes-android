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

@Composable
fun PaperBackground(
    template: PageTemplate,
    pageColor: PageColor,
    modifier: Modifier = Modifier,
    spacing: Dp = 28.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(pageColor.color)
    ) {
        val stepPx = spacing.toPx().coerceAtLeast(8f)
        when (template) {
            PageTemplate.PLAIN -> Unit
            PageTemplate.LINED -> {
                var y = stepPx
                while (y < size.height) {
                    drawLine(
                        color = pageColor.lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    y += stepPx
                }
            }
            PageTemplate.GRID -> {
                val strokeW = 0.9.dp.toPx()
                var x = stepPx
                while (x < size.width) {
                    drawLine(
                        color = pageColor.lineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = strokeW
                    )
                    x += stepPx
                }
                var y = stepPx
                while (y < size.height) {
                    drawLine(
                        color = pageColor.lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = strokeW
                    )
                    y += stepPx
                }
            }
            PageTemplate.DOTTED -> {
                val radius = 1.4.dp.toPx()
                var y = stepPx
                while (y < size.height) {
                    var x = stepPx
                    while (x < size.width) {
                        drawCircle(
                            color = pageColor.dotColor,
                            radius = radius,
                            center = Offset(x, y)
                        )
                        x += stepPx
                    }
                    y += stepPx
                }
            }
        }
    }
}
