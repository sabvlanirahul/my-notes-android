package com.mynotes.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object NoteIcons {
    val Pen: ImageVector by lazy {
        strokeIcon("Pen") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 20f)
                horizontalLineTo(21f)
                moveTo(16.5f, 3.5f)
                curveTo(17.33f, 2.67f, 18.67f, 2.67f, 19.5f, 3.5f)
                curveTo(20.33f, 4.33f, 20.33f, 5.67f, 19.5f, 6.5f)
                lineTo(7f, 19f)
                lineTo(3f, 20f)
                lineTo(4f, 16f)
                close()
            }
        }
    }

    val Marker: ImageVector by lazy {
        strokeIcon("Marker") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 12f)
                lineTo(17f, 4f)
                lineTo(20f, 7f)
                lineTo(12f, 15f)
                close()
                moveTo(9f, 12f)
                lineTo(6f, 15f)
                lineTo(5f, 19f)
                lineTo(9f, 18f)
                lineTo(12f, 15f)
                moveTo(4f, 21f)
                horizontalLineTo(19f)
            }
        }
    }

    val Highlighter: ImageVector by lazy {
        strokeIcon("Highlighter") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 11f)
                lineTo(4f, 16f)
                verticalLineTo(20f)
                horizontalLineTo(8f)
                lineTo(13f, 15f)
                moveTo(20.5f, 7.5f)
                lineTo(16.5f, 3.5f)
                lineTo(8.5f, 11.5f)
                lineTo(12.5f, 15.5f)
                close()
            }
        }
    }

    val Eraser: ImageVector by lazy {
        strokeIcon("Eraser") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 20f)
                horizontalLineTo(7f)
                lineTo(3.5f, 16.5f)
                curveTo(2.7f, 15.7f, 2.7f, 14.3f, 3.5f, 13.5f)
                lineTo(12.5f, 4.5f)
                curveTo(13.3f, 3.7f, 14.7f, 3.7f, 15.5f, 4.5f)
                lineTo(19.5f, 8.5f)
                curveTo(20.3f, 9.3f, 20.3f, 10.7f, 19.5f, 11.5f)
                lineTo(11f, 20f)
                moveTo(6.5f, 13.5f)
                lineTo(10.5f, 17.5f)
            }
        }
    }

    val Undo: ImageVector by lazy {
        strokeIcon("Undo") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 8f)
                verticalLineTo(14f)
                horizontalLineTo(10f)
                moveTo(4f, 13f)
                curveTo(5.6f, 8.8f, 9.4f, 6f, 13.8f, 6f)
                curveTo(17.9f, 6f, 21f, 9.1f, 21f, 13.2f)
                curveTo(21f, 15.3f, 20.2f, 17.2f, 18.8f, 18.5f)
            }
        }
    }

    val Redo: ImageVector by lazy {
        strokeIcon("Redo") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 8f)
                verticalLineTo(14f)
                horizontalLineTo(14f)
                moveTo(20f, 13f)
                curveTo(18.4f, 8.8f, 14.6f, 6f, 10.2f, 6f)
                curveTo(6.1f, 6f, 3f, 9.1f, 3f, 13.2f)
                curveTo(3f, 15.3f, 3.8f, 17.2f, 5.2f, 18.5f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                moveTo(9f, 7f)
                verticalLineTo(4.5f)
                horizontalLineTo(15f)
                verticalLineTo(7f)
                moveTo(18f, 7f)
                lineTo(17f, 19.5f)
                horizontalLineTo(7f)
                lineTo(6f, 7f)
                moveTo(10f, 11f)
                verticalLineTo(16f)
                moveTo(14f, 11f)
                verticalLineTo(16f)
            }
        }
    }

    private fun strokeIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }
}
