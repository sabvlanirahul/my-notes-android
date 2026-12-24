package com.mynotes.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object NoteIcons {
    val ImportFile: ImageVector by lazy {
        strokeIcon("ImportFile") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                verticalLineTo(14f)
                moveTo(8f, 10f)
                lineTo(12f, 14f)
                lineTo(16f, 10f)
                moveTo(4f, 16f)
                verticalLineTo(19f)
                curveTo(4f, 20.1f, 4.9f, 21f, 6f, 21f)
                horizontalLineTo(18f)
                curveTo(19.1f, 21f, 20f, 20.1f, 20f, 19f)
                verticalLineTo(16f)
            }
        }
    }

    val ImageIcon: ImageVector by lazy {
        strokeIcon("ImageIcon") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 4f)
                horizontalLineTo(19f)
                curveTo(20.1f, 4f, 21f, 4.9f, 21f, 6f)
                verticalLineTo(18f)
                curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f)
                horizontalLineTo(5f)
                curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f)
                verticalLineTo(6f)
                curveTo(3f, 4.9f, 3.9f, 4f, 5f, 4f)
                close()
                moveTo(21f, 15.5f)
                lineTo(16.2f, 11f)
                lineTo(6.5f, 20f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(8.5f, 9f)
                arcToRelative(1.4f, 1.4f, 0f, true, true, 0.01f, 0f)
                close()
            }
        }
    }

    val Next: ImageVector by lazy {
        strokeIcon("Next") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 18f)
                lineTo(15f, 12f)
                lineTo(9f, 6f)
            }
        }
    }

    val ColorPen: ImageVector by lazy {
        strokeIcon("ColorPen") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 20f)
                horizontalLineTo(20f)
                moveTo(16.5f, 3.5f)
                curveTo(17.3f, 2.7f, 18.7f, 2.7f, 19.5f, 3.5f)
                curveTo(20.3f, 4.3f, 20.3f, 5.7f, 19.5f, 6.5f)
                lineTo(8f, 18f)
                lineTo(4f, 19f)
                lineTo(5f, 15f)
                close()
                moveTo(14f, 6f)
                lineTo(17f, 9f)
            }
        }
    }

    val Keyboard: ImageVector by lazy {
        strokeIcon("Keyboard") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 7f)
                horizontalLineTo(21f)
                verticalLineTo(17f)
                horizontalLineTo(3f)
                close()
                moveTo(6.5f, 10f)
                horizontalLineTo(7.5f)
                moveTo(10.5f, 10f)
                horizontalLineTo(11.5f)
                moveTo(14.5f, 10f)
                horizontalLineTo(15.5f)
                moveTo(17.5f, 10f)
                horizontalLineTo(18.0f)
                moveTo(7.5f, 14f)
                horizontalLineTo(16.5f)
            }
        }
    }

    val Lasso: ImageVector by lazy {
        strokeIcon("Lasso") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 14f)
                curveTo(4f, 12.5f, 4f, 9f, 6.5f, 8f)
                moveTo(9f, 6.2f)
                curveTo(11.5f, 4.8f, 15f, 5.2f, 16.8f, 7.2f)
                moveTo(18.5f, 9.8f)
                curveTo(19.8f, 12.5f, 18.2f, 15.8f, 15.2f, 16.4f)
                moveTo(12.2f, 16.6f)
                curveTo(10f, 16.8f, 8.2f, 16f, 7.2f, 15.2f)
                moveTo(6f, 16.8f)
                lineTo(4.8f, 19.6f)
                moveTo(6f, 16.8f)
                horizontalLineTo(8.5f)
            }
        }
    }

    val Fullscreen: ImageVector by lazy {
        strokeIcon("Fullscreen") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 9f)
                verticalLineTo(4f)
                horizontalLineTo(9f)
                moveTo(15f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(9f)
                moveTo(20f, 15f)
                verticalLineTo(20f)
                horizontalLineTo(15f)
                moveTo(9f, 20f)
                horizontalLineTo(4f)
                verticalLineTo(15f)
            }
        }
    }

    val BookRead: ImageVector by lazy {
        strokeIcon("BookRead") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 6f)
                curveTo(10f, 4.8f, 7f, 4.5f, 4f, 5.2f)
                verticalLineTo(18.5f)
                curveTo(7f, 17.8f, 10f, 18.2f, 12f, 19.5f)
                curveTo(14f, 18.2f, 17f, 17.8f, 20f, 18.5f)
                verticalLineTo(5.2f)
                curveTo(17f, 4.5f, 14f, 4.8f, 12f, 6f)
                close()
                moveTo(12f, 6f)
                verticalLineTo(19.5f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 11f)
                horizontalLineTo(18f)
                verticalLineTo(20f)
                horizontalLineTo(6f)
                close()
                moveTo(8.5f, 11f)
                verticalLineTo(7.5f)
                curveTo(8.5f, 5.5f, 10f, 4f, 12f, 4f)
                curveTo(14f, 4f, 15.5f, 5.5f, 15.5f, 7.5f)
                verticalLineTo(11f)
            }
        }
    }

    val ToolGrid: ImageVector by lazy {
        strokeIcon("ToolGrid") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 5f)
                horizontalLineTo(10f)
                verticalLineTo(10f)
                horizontalLineTo(5f)
                close()
                moveTo(14f, 5f)
                horizontalLineTo(19f)
                verticalLineTo(10f)
                horizontalLineTo(14f)
                close()
                moveTo(5f, 14f)
                horizontalLineTo(10f)
                verticalLineTo(19f)
                horizontalLineTo(5f)
                close()
                moveTo(16.5f, 14f)
                curveTo(17.9f, 14f, 19f, 15.1f, 19f, 16.5f)
                curveTo(19f, 17.9f, 17.9f, 19f, 16.5f, 19f)
                curveTo(15.1f, 19f, 14f, 17.9f, 14f, 16.5f)
                curveTo(14f, 15.1f, 15.1f, 14f, 16.5f, 14f)
                close()
            }
        }
    }

    val StarOutline: ImageVector by lazy {
        strokeIcon("StarOutline") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                lineTo(14.6f, 8.8f)
                lineTo(20.5f, 9.6f)
                lineTo(16.2f, 13.7f)
                lineTo(17.2f, 19.5f)
                lineTo(12f, 16.7f)
                lineTo(6.8f, 19.5f)
                lineTo(7.8f, 13.7f)
                lineTo(3.5f, 9.6f)
                lineTo(9.4f, 8.8f)
                close()
            }
        }
    }

    val StarFilled: ImageVector by lazy {
        strokeIcon("StarFilled") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3.5f)
                lineTo(14.6f, 8.8f)
                lineTo(20.5f, 9.6f)
                lineTo(16.2f, 13.7f)
                lineTo(17.2f, 19.5f)
                lineTo(12f, 16.7f)
                lineTo(6.8f, 19.5f)
                lineTo(7.8f, 13.7f)
                lineTo(3.5f, 9.6f)
                lineTo(9.4f, 8.8f)
                close()
            }
        }
    }

    val Collapse: ImageVector by lazy {
        strokeIcon("Collapse") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 14f)
                horizontalLineTo(10f)
                verticalLineTo(20f)
                moveTo(3.5f, 20.5f)
                lineTo(10f, 14f)
                moveTo(20f, 10f)
                horizontalLineTo(14f)
                verticalLineTo(4f)
                moveTo(20.5f, 3.5f)
                lineTo(14f, 10f)
            }
        }
    }

    val Minus: ImageVector by lazy {
        strokeIcon("Minus") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        strokeIcon("MoreVert") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 5f)
                arcToRelative(1.6f, 1.6f, 0f, true, true, 0.01f, 0f)
                close()
                moveTo(12f, 10.4f)
                arcToRelative(1.6f, 1.6f, 0f, true, true, 0.01f, 0f)
                close()
                moveTo(12f, 15.8f)
                arcToRelative(1.6f, 1.6f, 0f, true, true, 0.01f, 0f)
                close()
            }
        }
    }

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
            path(fill = SolidColor(Color.Black)) {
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

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12.5f)
                lineTo(10f, 17.5f)
                lineTo(19f, 7.5f)
            }
        }
    }

    val ViewVertical: ImageVector by lazy {
        strokeIcon("ViewVertical") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 3.5f)
                horizontalLineTo(18f)
                verticalLineTo(10f)
                horizontalLineTo(6f)
                close()
                moveTo(6f, 14f)
                horizontalLineTo(18f)
                verticalLineTo(20.5f)
                horizontalLineTo(6f)
                close()
            }
        }
    }

    val ViewHorizontal: ImageVector by lazy {
        strokeIcon("ViewHorizontal") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 5.5f)
                horizontalLineTo(10.5f)
                verticalLineTo(18.5f)
                horizontalLineTo(3.5f)
                close()
                moveTo(13.5f, 5.5f)
                horizontalLineTo(20.5f)
                verticalLineTo(18.5f)
                horizontalLineTo(13.5f)
                close()
            }
        }
    }

    val ArrowUp: ImageVector by lazy {
        strokeIcon("ArrowUp") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 14.5f)
                lineTo(12f, 8.5f)
                lineTo(18f, 14.5f)
            }
        }
    }

    val ArrowDown: ImageVector by lazy {
        strokeIcon("ArrowDown") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9.5f)
                lineTo(12f, 15.5f)
                lineTo(18f, 9.5f)
            }
        }
    }

    val ScrollPages: ImageVector by lazy {
        strokeIcon("ScrollPages") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7f, 4f)
                horizontalLineTo(17f)
                verticalLineTo(9f)
                horizontalLineTo(7f)
                close()
                moveTo(7f, 11.5f)
                horizontalLineTo(17f)
                verticalLineTo(16.5f)
                horizontalLineTo(7f)
                close()
                moveTo(12f, 18.5f)
                verticalLineTo(21.5f)
                moveTo(9.5f, 19.5f)
                lineTo(12f, 21.5f)
                lineTo(14.5f, 19.5f)
            }
        }
    }

    val ZoomIn: ImageVector by lazy {
        strokeIcon("ZoomIn") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 4f)
                curveTo(14.87f, 4f, 18f, 7.13f, 18f, 11f)
                curveTo(18f, 14.87f, 14.87f, 18f, 11f, 18f)
                curveTo(7.13f, 18f, 4f, 14.87f, 4f, 11f)
                curveTo(4f, 7.13f, 7.13f, 4f, 11f, 4f)
                moveTo(20f, 20f)
                lineTo(16f, 16f)
                moveTo(11f, 8f)
                verticalLineTo(14f)
                moveTo(8f, 11f)
                horizontalLineTo(14f)
            }
        }
    }

    val ZoomOut: ImageVector by lazy {
        strokeIcon("ZoomOut") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 4f)
                curveTo(14.87f, 4f, 18f, 7.13f, 18f, 11f)
                curveTo(18f, 14.87f, 14.87f, 18f, 11f, 18f)
                curveTo(7.13f, 18f, 4f, 14.87f, 4f, 11f)
                curveTo(4f, 7.13f, 7.13f, 4f, 11f, 4f)
                moveTo(20f, 20f)
                lineTo(16f, 16f)
                moveTo(8f, 11f)
                horizontalLineTo(14f)
            }
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                verticalLineTo(14.5f)
                moveTo(8f, 7.5f)
                lineTo(12f, 3.5f)
                lineTo(16f, 7.5f)
                moveTo(5f, 13f)
                verticalLineTo(19.5f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 9f)
                horizontalLineTo(19.5f)
                verticalLineTo(20f)
                horizontalLineTo(9f)
                close()
                moveTo(15f, 9f)
                verticalLineTo(4.5f)
                horizontalLineTo(4.5f)
                verticalLineTo(15f)
                horizontalLineTo(9f)
            }
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
                curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
                curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
                curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
                moveTo(12f, 11f)
                verticalLineTo(16f)
                moveTo(12f, 7.8f)
                verticalLineTo(8.1f)
            }
        }
    }

    val TouchFinger: ImageVector by lazy {
        strokeIcon("TouchFinger") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 11f)
                verticalLineTo(5.5f)
                curveTo(12f, 4.4f, 12.9f, 3.5f, 14f, 3.5f)
                curveTo(15.1f, 3.5f, 16f, 4.4f, 16f, 5.5f)
                verticalLineTo(12f)
                moveTo(16f, 10.5f)
                curveTo(16.9f, 10.5f, 17.8f, 11.1f, 18.2f, 12f)
                lineTo(19.6f, 15.2f)
                curveTo(20.1f, 16.4f, 19.8f, 17.9f, 18.9f, 18.9f)
                lineTo(17.5f, 20.5f)
                horizontalLineTo(9.5f)
                lineTo(6.5f, 16.5f)
                curveTo(5.8f, 15.6f, 5.9f, 14.3f, 6.7f, 13.6f)
                curveTo(7.5f, 12.9f, 8.7f, 13f, 9.4f, 13.8f)
                lineTo(10.5f, 15f)
                verticalLineTo(11f)
            }
        }
    }

    val Infinity: ImageVector by lazy {
        strokeIcon("Infinity") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18.2f, 8.4f)
                curveTo(20.2f, 8.4f, 21.8f, 10f, 21.8f, 12f)
                curveTo(21.8f, 14f, 20.2f, 15.6f, 18.2f, 15.6f)
                curveTo(15.6f, 15.6f, 13.8f, 13.4f, 12f, 12f)
                curveTo(10.2f, 10.6f, 8.4f, 8.4f, 5.8f, 8.4f)
                curveTo(3.8f, 8.4f, 2.2f, 10f, 2.2f, 12f)
                curveTo(2.2f, 14f, 3.8f, 15.6f, 5.8f, 15.6f)
                curveTo(8.4f, 15.6f, 10.2f, 13.4f, 12f, 12f)
                curveTo(13.8f, 10.6f, 15.6f, 8.4f, 18.2f, 8.4f)
                close()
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
