package com.mynotes.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object NoteIcons {
    val Checklist: ImageVector by lazy {
        strokeIcon("Checklist") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 3f)
                horizontalLineTo(19f)
                curveTo(20.1f, 3f, 21f, 3.9f, 21f, 5f)
                verticalLineTo(19f)
                curveTo(21f, 20.1f, 20.1f, 21f, 19f, 21f)
                horizontalLineTo(5f)
                curveTo(3.9f, 21f, 3f, 20.1f, 3f, 19f)
                verticalLineTo(5f)
                curveTo(3f, 3.9f, 3.9f, 3f, 5f, 3f)
                close()
                moveTo(8f, 12.2f)
                lineTo(10.8f, 15f)
                lineTo(16.2f, 9.2f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        strokeIcon("Palette") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                curveTo(7.03f, 3f, 3f, 7.03f, 3f, 12f)
                curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
                curveTo(13.1f, 21f, 14f, 20.1f, 14f, 19f)
                curveTo(14f, 18.4f, 13.75f, 17.85f, 13.35f, 17.45f)
                curveTo(12.95f, 17.05f, 12.75f, 16.5f, 12.75f, 15.9f)
                curveTo(12.75f, 14.85f, 13.6f, 14f, 14.65f, 14f)
                horizontalLineTo(17f)
                curveTo(19.2f, 14f, 21f, 12.2f, 21f, 10f)
                curveTo(21f, 6.13f, 16.97f, 3f, 12f, 3f)
                close()
            }
            path(
                fill = SolidColor(Color.Black)
            ) {
                moveTo(7.5f, 11.5f)
                arcToRelative(1.2f, 1.2f, 0f, true, true, 0.01f, 0f)
                close()
                moveTo(10.5f, 7.8f)
                arcToRelative(1.2f, 1.2f, 0f, true, true, 0.01f, 0f)
                close()
                moveTo(15f, 8.2f)
                arcToRelative(1.2f, 1.2f, 0f, true, true, 0.01f, 0f)
                close()
            }
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(15f, 18f)
                lineTo(9f, 12f)
                lineTo(15f, 6f)
            }
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 4f)
                curveTo(14.87f, 4f, 18f, 7.13f, 18f, 11f)
                curveTo(18f, 14.87f, 14.87f, 18f, 11f, 18f)
                curveTo(7.13f, 18f, 4f, 14.87f, 4f, 11f)
                curveTo(4f, 7.13f, 7.13f, 4f, 11f, 4f)
                moveTo(20f, 20f)
                lineTo(16.2f, 16.2f)
            }
        }
    }

    val Pin: ImageVector by lazy {
        strokeIcon("Pin") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 17f)
                verticalLineTo(22f)
                moveTo(9f, 4f)
                horizontalLineTo(15f)
                lineTo(14f, 10.5f)
                lineTo(18f, 14.5f)
                verticalLineTo(16.5f)
                horizontalLineTo(6f)
                verticalLineTo(14.5f)
                lineTo(10f, 10.5f)
                close()
            }
        }
    }

    val TextTool: ImageVector by lazy {
        strokeIcon("TextTool") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 6f)
                horizontalLineTo(19f)
                moveTo(12f, 6f)
                verticalLineTo(19f)
                moveTo(9f, 19f)
                horizontalLineTo(15f)
            }
        }
    }

    val NoteDoc: ImageVector by lazy {
        strokeIcon("NoteDoc") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14f, 3f)
                horizontalLineTo(7f)
                curveTo(5.9f, 3f, 5f, 3.9f, 5f, 5f)
                verticalLineTo(19f)
                curveTo(5f, 20.1f, 5.9f, 21f, 7f, 21f)
                horizontalLineTo(17f)
                curveTo(18.1f, 21f, 19f, 20.1f, 19f, 19f)
                verticalLineTo(8f)
                close()
                moveTo(14f, 3f)
                verticalLineTo(8f)
                horizontalLineTo(19f)
                moveTo(9f, 13f)
                horizontalLineTo(15f)
                moveTo(9f, 17f)
                horizontalLineTo(13f)
            }
        }
    }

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
