package com.mynotes.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mynotes.app.ui.icons.NoteIcons
import kotlin.math.roundToInt

/**
 * Samsung Notes–inspired floating pen settings popover anchored beneath the top toolbar.
 */
@Composable
fun FloatingPenPopover(
    uiState: NotesUiState,
    onSelectPenStyle: (PenStyle) -> Unit,
    onThicknessChange: (Int) -> Unit,
    onOpacityChange: (Int) -> Unit,
    onSelectTexture: (StrokeTexture) -> Unit,
    onSelectColor: (Color) -> Unit,
    onOpenColorPicker: () -> Unit,
    onToggleFavorite: () -> Unit,
    onApplyFavorite: (FavoritePenPreset) -> Unit,
    onSelectPalettePage: (Int) -> Unit,
    onClearStrokes: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.width(308.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFFFAFAFC),
        shadowElevation = 14.dp,
        border = BorderStroke(1.dp, Color(0x18000000))
    ) {
        if (uiState.isEraserMode) {
            EraserPopoverContent(
                eraserThickness = uiState.eraserThickness,
                canClear = uiState.strokes.isNotEmpty(),
                onThicknessChange = onThicknessChange,
                onClearAll = onClearStrokes,
                onClose = onClose
            )
        } else {
            var selectedCategory by remember(uiState.activePenStyle) {
                mutableStateOf(uiState.activePenStyle.category)
            }
            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                // Header row: Star favorite + Active style title & hint (left), Collapse & Close (right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isCurrentPenFavorited) NoteIcons.StarFilled else NoteIcons.StarOutline,
                                contentDescription = "Favorite pen preset",
                                tint = if (uiState.isCurrentPenFavorited) Color(0xFFF59E0B) else Color(0xFF374151),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Column(modifier = Modifier.padding(start = 4.dp)) {
                            Text(
                                text = if (uiState.activeTool == DrawingTool.HIGHLIGHTER) {
                                    "Highlighter"
                                } else {
                                    uiState.activePenStyle.label
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF1F2937),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (uiState.activeTool == DrawingTool.HIGHLIGHTER) {
                                    "Flat chisel multiply"
                                } else {
                                    uiState.activePenStyle.subtitle
                                },
                                fontSize = 10.sp,
                                color = Color(0xFF6B7280),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = NoteIcons.Collapse,
                                contentDescription = "Collapse",
                                tint = Color(0xFF374151),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFECEEF2))
                                .clickable(onClick = onClose),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = NoteIcons.Close,
                                contentDescription = "Close",
                                tint = Color(0xFF374151),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                // Samsung Notes–style Pen / Pencil & Art tabs + horizontally scrollable shelf
                if (uiState.activeTool != DrawingTool.HIGHLIGHTER) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFECEEF2))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PenCategory.entries.forEach { category ->
                            val isTabSelected = category == selectedCategory
                            val count = PenStyle.entries.count { it.category == category }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isTabSelected) Color.White else Color.Transparent)
                                    .clickable { selectedCategory = category },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${category.label} ($count)",
                                    fontSize = 11.sp,
                                    fontWeight = if (isTabSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isTabSelected) Color(0xFF111827) else Color(0xFF6B7280),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    val shelfStyles = PenStyle.entries.filter { it.category == selectedCategory }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(114.dp)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        shelfStyles.forEach { style ->
                            val isSelected = style == uiState.activePenStyle
                            val tint = if (isSelected) uiState.selectedColor else style.defaultColor
                            IllustratedPenItem(
                                style = style,
                                accentColor = tint,
                                selected = isSelected,
                                onClick = { onSelectPenStyle(style) }
                            )
                        }
                    }
                    HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Live Stroke Preview reflecting active pen style, thickness, opacity & color
                LiveStrokePreview(
                    isHighlighter = uiState.activeTool == DrawingTool.HIGHLIGHTER,
                    penStyle = uiState.activePenStyle,
                    color = uiState.currentColor,
                    thickness = uiState.currentThickness,
                    opacityPct = uiState.currentOpacity,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Thickness Slider (-  [• • 30 • •]  +)
                NumberedStepSlider(
                    value = uiState.currentThickness,
                    valueRange = 1..100,
                    trackColor = Color(0xFFE9EBEE),
                    activeColor = Color.Transparent,
                    thumbColor = Color.White,
                    thumbTextColor = Color(0xFF1F2937),
                    showCheckerboard = false,
                    showDots = true,
                    onValueChange = onThicknessChange,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Opacity Slider (-  [checkerboard -> color (74)]  +)
                NumberedStepSlider(
                    value = uiState.currentOpacity,
                    valueRange = 10..100,
                    trackColor = Color.Transparent,
                    activeColor = uiState.currentColor,
                    thumbColor = uiState.currentColor,
                    thumbTextColor = if (uiState.currentColor.luminance() > 0.55f) Color(0xFF111827) else Color.White,
                    showCheckerboard = true,
                    showDots = false,
                    onValueChange = onOpacityChange,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                // 2 Stroke Texture Preview Pills (Solid vs Soft/Textured)
                if (uiState.activeTool != DrawingTool.HIGHLIGHTER) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StrokeTexturePill(
                            texture = StrokeTexture.SOLID,
                            penStyle = uiState.activePenStyle,
                            inkColor = uiState.currentColor,
                            selected = uiState.strokeTexture == StrokeTexture.SOLID,
                            onClick = { onSelectTexture(StrokeTexture.SOLID) },
                            modifier = Modifier.weight(1f)
                        )
                        StrokeTexturePill(
                            texture = StrokeTexture.SOFT,
                            penStyle = uiState.activePenStyle,
                            inkColor = uiState.currentColor,
                            selected = uiState.strokeTexture == StrokeTexture.SOFT,
                            onClick = { onSelectTexture(StrokeTexture.SOFT) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Swatches Row (or Favorites page on dot index == 3)
                if (uiState.activePalettePage == PenPalettePages.size) {
                    FavoritePensRow(
                        favorites = uiState.favoritePens,
                        onApply = onApplyFavorite,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    val palette = PenPalettePages[uiState.activePalettePage.coerceIn(0, PenPalettePages.lastIndex)]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        palette.forEach { color ->
                            val isSelected = color == uiState.currentColor
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (color == Color.White) 1.dp else 0.5.dp,
                                        color = if (isSelected) Color.Black.copy(alpha = 0.25f) else Color(0x28000000),
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectColor(color) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = NoteIcons.Check,
                                        contentDescription = "Selected",
                                        tint = if (color.luminance() > 0.6f) Color(0xFF111827) else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        // Rainbow Color Wheel Button
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenColorPicker)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        listOf(
                                            Color(0xFFFF3B30),
                                            Color(0xFFFFCC00),
                                            Color(0xFF34C759),
                                            Color(0xFF00C7BE),
                                            Color(0xFF007AFF),
                                            Color(0xFFAF52DE),
                                            Color(0xFFFF2D55),
                                            Color(0xFFFF3B30)
                                        )
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Pagination dots (3 palette pages + 1 favorites page)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val totalPages = PenPalettePages.size + 1
                    for (idx in 0 until totalPages) {
                        val selected = idx == uiState.activePalettePage
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (selected) 7.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color(0xFF4B5563) else Color(0xFFD1D5DB))
                                .clickable { onSelectPalettePage(idx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EraserPopoverContent(
    eraserThickness: Int,
    canClear: Boolean,
    onThicknessChange: (Int) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Stroke eraser", fontWeight = FontWeight.SemiBold, color = Color(0xFF1F2937))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFECEEF2))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(NoteIcons.Close, "Close", tint = Color(0xFF374151), modifier = Modifier.size(15.dp))
            }
        }
        NumberedStepSlider(
            value = eraserThickness,
            valueRange = 10..100,
            trackColor = Color(0xFFE9EBEE),
            activeColor = Color.Transparent,
            thumbColor = Color.White,
            thumbTextColor = Color(0xFF1F2937),
            showCheckerboard = false,
            showDots = true,
            onValueChange = onThicknessChange
        )
        TextButton(
            onClick = onClearAll,
            enabled = canClear,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(NoteIcons.Trash, null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Erase entire page")
        }
    }
}

@Composable
private fun IllustratedPenItem(
    style: PenStyle,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val liftY by animateDpAsState(
        targetValue = if (selected) 0.dp else 11.dp,
        label = "penLift"
    )
    val shortLabel = when (style) {
        PenStyle.FOUNTAIN -> "Fountain"
        PenStyle.CALLIGRAPHY -> "Callig."
        PenStyle.BALLPOINT -> "Ballpt"
        PenStyle.GEL -> "Gel"
        PenStyle.FINELINER -> "Fine"
        PenStyle.MARKER -> "Marker"
        PenStyle.DASHED -> "Dashed"
        PenStyle.PENCIL -> "Pencil"
        PenStyle.PASTEL -> "Pastel"
        PenStyle.SKETCH_PENCIL -> "2B"
        PenStyle.CRAYON -> "Crayon"
        PenStyle.CHARCOAL -> "Charcoal"
        PenStyle.BRUSH -> "Brush"
        PenStyle.WATERCOLOR -> "Water"
        PenStyle.NEON -> "Neon"
    }
    Column(
        modifier = Modifier
            .width(46.dp)
            .height(108.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        Canvas(
            modifier = Modifier
                .width(44.dp)
                .height(86.dp)
                .offset(y = liftY)
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f

            // Active curly ink squiggle drawn above the selected pen/pencil tip
            if (selected) {
                val loop = Path().apply {
                    moveTo(cx, h * 0.25f)
                    cubicTo(cx + 2f, h * 0.14f, cx + 13f, h * 0.12f, cx + 12f, h * 0.18f)
                    cubicTo(cx + 11f, h * 0.23f, cx + 5f, h * 0.21f, cx + 7f, h * 0.15f)
                    cubicTo(cx + 9f, h * 0.08f, cx + 17f, h * 0.10f, cx + 19f, h * 0.14f)
                }
                when (style) {
                    PenStyle.DASHED -> drawPath(
                        path = loop,
                        color = accentColor,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                        )
                    )
                    PenStyle.NEON -> {
                        drawPath(
                            path = loop,
                            color = accentColor.copy(alpha = 0.34f),
                            style = Stroke(width = 5.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = loop,
                            color = accentColor,
                            style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    PenStyle.PASTEL, PenStyle.PENCIL -> {
                        drawPath(
                            path = loop,
                            color = accentColor.copy(alpha = 0.28f),
                            style = Stroke(width = 5.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = loop,
                            color = accentColor.copy(alpha = 0.92f),
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    else -> drawPath(
                        path = loop,
                        color = accentColor,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            when (style) {
                PenStyle.FOUNTAIN -> {
                    drawRect(Color(0xFFF3F4F6), topLeft = Offset(cx - 8f, h * 0.56f), size = Size(16f, h * 0.44f))
                    drawRect(accentColor, topLeft = Offset(cx - 8f, h * 0.56f), size = Size(16f, h * 0.14f))
                    val nib = Path().apply {
                        moveTo(cx, h * 0.28f)
                        lineTo(cx - 8f, h * 0.56f)
                        lineTo(cx + 8f, h * 0.56f)
                        close()
                    }
                    drawPath(nib, color = Color(0xFFE2E8F0))
                    drawLine(Color(0xFF64748B), Offset(cx, h * 0.28f), Offset(cx, h * 0.47f), strokeWidth = 1.6f)
                }

                PenStyle.CALLIGRAPHY -> {
                    drawRect(Color(0xFFF3F4F6), topLeft = Offset(cx - 9f, h * 0.55f), size = Size(18f, h * 0.45f))
                    drawRect(accentColor, topLeft = Offset(cx - 9f, h * 0.55f), size = Size(18f, h * 0.13f))
                    val nib = Path().apply {
                        moveTo(cx - 3.5f, h * 0.27f)
                        lineTo(cx + 3.5f, h * 0.27f)
                        lineTo(cx + 9f, h * 0.55f)
                        lineTo(cx - 9f, h * 0.55f)
                        close()
                    }
                    drawPath(nib, color = Color(0xFFCBD5E1))
                    drawCircle(Color(0xFF475569), radius = 2.4f, center = Offset(cx, h * 0.45f))
                    drawLine(Color(0xFF475569), Offset(cx, h * 0.27f), Offset(cx, h * 0.45f), strokeWidth = 1.5f)
                }

                PenStyle.BALLPOINT -> {
                    drawRect(Color(0xFFF8FAFC), topLeft = Offset(cx - 9f, h * 0.55f), size = Size(18f, h * 0.45f))
                    drawRect(accentColor, topLeft = Offset(cx - 9f, h * 0.55f), size = Size(18f, h * 0.12f))
                    val cone = Path().apply {
                        moveTo(cx - 3f, h * 0.34f)
                        lineTo(cx + 3f, h * 0.34f)
                        lineTo(cx + 9f, h * 0.55f)
                        lineTo(cx - 9f, h * 0.55f)
                        close()
                    }
                    drawPath(cone, color = Color(0xFFE5E7EB))
                    val tip = Path().apply {
                        moveTo(cx, h * 0.24f)
                        lineTo(cx - 3f, h * 0.34f)
                        lineTo(cx + 3f, h * 0.34f)
                        close()
                    }
                    drawPath(tip, color = accentColor)
                }

                PenStyle.GEL -> {
                    // Glossy translucent gel barrel with ink tube inside
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.22f),
                        topLeft = Offset(cx - 9f, h * 0.52f),
                        size = Size(18f, h * 0.48f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRect(accentColor, topLeft = Offset(cx - 3f, h * 0.52f), size = Size(6f, h * 0.48f))
                    drawRect(Color.White.copy(alpha = 0.65f), topLeft = Offset(cx - 6.5f, h * 0.54f), size = Size(2.2f, h * 0.42f))
                    val grip = Path().apply {
                        moveTo(cx - 4f, h * 0.33f)
                        lineTo(cx + 4f, h * 0.33f)
                        lineTo(cx + 9f, h * 0.52f)
                        lineTo(cx - 9f, h * 0.52f)
                        close()
                    }
                    drawPath(grip, color = Color(0xFFE2E8F0))
                    drawCircle(color = accentColor, radius = 4.2f, center = Offset(cx, h * 0.29f))
                }

                PenStyle.FINELINER -> {
                    // Slim matte technical liner with needle metal collar
                    drawRect(Color(0xFF334155), topLeft = Offset(cx - 6.5f, h * 0.54f), size = Size(13f, h * 0.46f))
                    drawRect(accentColor, topLeft = Offset(cx - 6.5f, h * 0.54f), size = Size(13f, h * 0.14f))
                    drawRect(Color(0xFFCBD5E1), topLeft = Offset(cx - 3.5f, h * 0.38f), size = Size(7f, h * 0.16f))
                    drawRect(Color(0xFF94A3B8), topLeft = Offset(cx - 1.5f, h * 0.26f), size = Size(3f, h * 0.12f))
                    drawCircle(accentColor, radius = 1.6f, center = Offset(cx, h * 0.25f))
                }

                PenStyle.MARKER -> {
                    // Bold broad felt-tip chisel marker
                    drawRect(Color(0xFFF3F4F6), topLeft = Offset(cx - 11.5f, h * 0.58f), size = Size(23f, h * 0.42f))
                    drawRect(accentColor, topLeft = Offset(cx - 11.5f, h * 0.50f), size = Size(23f, h * 0.16f))
                    val felt = Path().apply {
                        moveTo(cx - 6f, h * 0.31f)
                        lineTo(cx + 6f, h * 0.25f)
                        lineTo(cx + 7.5f, h * 0.50f)
                        lineTo(cx - 7.5f, h * 0.50f)
                        close()
                    }
                    drawPath(felt, color = accentColor)
                }

                PenStyle.DASHED -> {
                    drawRect(Color(0xFFF3F4F6), topLeft = Offset(cx - 8.5f, h * 0.56f), size = Size(17f, h * 0.44f))
                    // Dashed stripes along barrel
                    drawLine(
                        color = accentColor,
                        start = Offset(cx - 8.5f, h * 0.64f),
                        end = Offset(cx + 8.5f, h * 0.64f),
                        strokeWidth = 3.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.5f, 3.5f))
                    )
                    drawLine(
                        color = accentColor.copy(alpha = 0.6f),
                        start = Offset(cx - 8.5f, h * 0.74f),
                        end = Offset(cx + 8.5f, h * 0.74f),
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.5f, 3.5f))
                    )
                    val cone = Path().apply {
                        moveTo(cx, h * 0.27f)
                        lineTo(cx - 8.5f, h * 0.56f)
                        lineTo(cx + 8.5f, h * 0.56f)
                        close()
                    }
                    drawPath(cone, color = Color(0xFFE5E7EB))
                    drawCircle(accentColor, radius = 3.2f, center = Offset(cx, h * 0.27f))
                }

                PenStyle.PENCIL -> {
                    drawRect(accentColor, topLeft = Offset(cx - 10f, h * 0.48f), size = Size(20f, h * 0.52f))
                    drawRect(accentColor.copy(alpha = 0.72f), topLeft = Offset(cx - 3.5f, h * 0.48f), size = Size(7f, h * 0.52f))
                    val wood = Path().apply {
                        moveTo(cx, h * 0.24f)
                        lineTo(cx - 10f, h * 0.48f)
                        lineTo(cx + 10f, h * 0.48f)
                        close()
                    }
                    drawPath(wood, color = Color(0xFFEAD7BF))
                    val lead = Path().apply {
                        moveTo(cx, h * 0.24f)
                        lineTo(cx - 4f, h * 0.33f)
                        lineTo(cx + 4f, h * 0.33f)
                        close()
                    }
                    drawPath(lead, color = accentColor)
                }

                PenStyle.PASTEL -> {
                    // Velvety soft pastel chalk stick with feathered translucent glow
                    drawCircle(color = accentColor.copy(alpha = 0.22f), radius = 15f, center = Offset(cx, h * 0.34f))
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.88f),
                        topLeft = Offset(cx - 11f, h * 0.44f),
                        size = Size(22f, h * 0.56f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRect(Color.White.copy(alpha = 0.72f), topLeft = Offset(cx - 11f, h * 0.62f), size = Size(22f, h * 0.16f))
                    val tip = Path().apply {
                        moveTo(cx - 8f, h * 0.30f)
                        cubicTo(cx - 3f, h * 0.24f, cx + 3f, h * 0.24f, cx + 8f, h * 0.30f)
                        lineTo(cx + 11f, h * 0.45f)
                        lineTo(cx - 11f, h * 0.45f)
                        close()
                    }
                    drawPath(
                        tip,
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.48f), accentColor.copy(alpha = 0.92f))
                        )
                    )
                }

                PenStyle.SKETCH_PENCIL -> {
                    // Wide dark artist 2B shading pencil with thick flat chisel lead
                    drawRect(Color(0xFF334155), topLeft = Offset(cx - 11.5f, h * 0.50f), size = Size(23f, h * 0.50f))
                    drawRect(Color(0xFF475569), topLeft = Offset(cx - 4f, h * 0.50f), size = Size(8f, h * 0.50f))
                    drawRect(accentColor, topLeft = Offset(cx - 11.5f, h * 0.60f), size = Size(23f, h * 0.08f))
                    val wood = Path().apply {
                        moveTo(cx - 4.5f, h * 0.28f)
                        lineTo(cx + 4.5f, h * 0.25f)
                        lineTo(cx + 11.5f, h * 0.50f)
                        lineTo(cx - 11.5f, h * 0.50f)
                        close()
                    }
                    drawPath(wood, color = Color(0xFFDCC2A0))
                    val flatLead = Path().apply {
                        moveTo(cx - 4.5f, h * 0.28f)
                        lineTo(cx + 4.5f, h * 0.25f)
                        lineTo(cx + 6.5f, h * 0.36f)
                        lineTo(cx - 6.5f, h * 0.36f)
                        close()
                    }
                    drawPath(flatLead, color = accentColor)
                }

                PenStyle.CRAYON -> {
                    // Chubby paper-wrapped wax crayon
                    drawRect(accentColor, topLeft = Offset(cx - 11.5f, h * 0.50f), size = Size(23f, h * 0.50f))
                    // Paper wrapper band
                    drawRect(Color(0xFFFFF7ED), topLeft = Offset(cx - 11.5f, h * 0.58f), size = Size(23f, h * 0.28f))
                    drawLine(Color(0xFF1F2937).copy(alpha = 0.65f), Offset(cx - 11.5f, h * 0.64f), Offset(cx + 11.5f, h * 0.64f), strokeWidth = 2.2f)
                    drawLine(Color(0xFF1F2937).copy(alpha = 0.65f), Offset(cx - 11.5f, h * 0.80f), Offset(cx + 11.5f, h * 0.80f), strokeWidth = 2.2f)
                    val cone = Path().apply {
                        moveTo(cx - 3.5f, h * 0.28f)
                        lineTo(cx + 3.5f, h * 0.28f)
                        lineTo(cx + 11f, h * 0.50f)
                        lineTo(cx - 11f, h * 0.50f)
                        close()
                    }
                    drawPath(cone, color = accentColor.copy(alpha = 0.90f))
                }

                PenStyle.CHARCOAL -> {
                    // Raw dusty matte charcoal stick with rough beveled top
                    val stick = Path().apply {
                        moveTo(cx - 9f, h * 0.33f)
                        lineTo(cx + 9f, h * 0.27f)
                        lineTo(cx + 10.5f, h * 1.0f)
                        lineTo(cx - 10.5f, h * 1.0f)
                        close()
                    }
                    drawPath(
                        stick,
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.72f), accentColor)
                        )
                    )
                    // Paper sleeve grip
                    drawRect(Color(0xFFF3F4F6), topLeft = Offset(cx - 10.5f, h * 0.66f), size = Size(21f, h * 0.34f))
                    drawLine(Color(0x66FFFFFF), Offset(cx - 6f, h * 0.36f), Offset(cx - 4f, h * 0.60f), strokeWidth = 2.2f)
                }

                PenStyle.BRUSH -> {
                    drawRect(Color(0xFFF3F4F6), topLeft = Offset(cx - 9.5f, h * 0.62f), size = Size(19f, h * 0.38f))
                    drawRect(accentColor, topLeft = Offset(cx - 9.5f, h * 0.54f), size = Size(19f, h * 0.12f))
                    val bristles = Path().apply {
                        moveTo(cx, h * 0.25f)
                        cubicTo(cx + 10f, h * 0.39f, cx + 9.5f, h * 0.50f, cx + 8.5f, h * 0.55f)
                        lineTo(cx - 8.5f, h * 0.55f)
                        cubicTo(cx - 9.5f, h * 0.50f, cx - 10f, h * 0.39f, cx, h * 0.25f)
                        close()
                    }
                    drawPath(
                        bristles,
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.72f), accentColor)
                        )
                    )
                }

                PenStyle.WATERCOLOR -> {
                    // Wide soft translucent wash brush with metallic ferrule
                    drawRect(Color(0xFFE0F2FE), topLeft = Offset(cx - 9.5f, h * 0.64f), size = Size(19f, h * 0.36f))
                    drawRect(Color(0xFF94A3B8), topLeft = Offset(cx - 9.5f, h * 0.52f), size = Size(19f, h * 0.12f))
                    drawCircle(color = accentColor.copy(alpha = 0.20f), radius = 14f, center = Offset(cx, h * 0.36f))
                    val tuft = Path().apply {
                        moveTo(cx, h * 0.24f)
                        cubicTo(cx + 12f, h * 0.34f, cx + 12f, h * 0.46f, cx + 8.5f, h * 0.52f)
                        lineTo(cx - 8.5f, h * 0.52f)
                        cubicTo(cx - 12f, h * 0.46f, cx - 12f, h * 0.34f, cx, h * 0.24f)
                        close()
                    }
                    drawPath(
                        tuft,
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.42f), accentColor.copy(alpha = 0.90f))
                        )
                    )
                }

                PenStyle.NEON -> {
                    // Sleek dark body with glowing aura bulb tip
                    drawRect(Color(0xFF1F2937), topLeft = Offset(cx - 8.5f, h * 0.54f), size = Size(17f, h * 0.46f))
                    drawRect(accentColor, topLeft = Offset(cx - 8.5f, h * 0.60f), size = Size(17f, h * 0.08f))
                    drawCircle(color = accentColor.copy(alpha = 0.28f), radius = 14f, center = Offset(cx, h * 0.35f))
                    val glowTip = Path().apply {
                        moveTo(cx, h * 0.25f)
                        lineTo(cx - 6.5f, h * 0.54f)
                        lineTo(cx + 6.5f, h * 0.54f)
                        close()
                    }
                    drawPath(glowTip, color = accentColor)
                    drawCircle(color = Color.White, radius = 3.0f, center = Offset(cx, h * 0.31f))
                }
            }
        }
        Text(
            text = shortLabel,
            fontSize = 8.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accentColor else Color(0xFF6B7280),
            maxLines = 1,
            modifier = Modifier.padding(bottom = 3.dp)
        )
    }
}

@Composable
private fun LiveStrokePreview(
    isHighlighter: Boolean,
    penStyle: PenStyle,
    color: Color,
    thickness: Int,
    opacityPct: Int,
    modifier: Modifier = Modifier
) {
    val alpha = (opacityPct / 100f).coerceIn(0.1f, 1f)
    val effectiveColor = color.copy(alpha = if (isHighlighter) alpha.coerceAtMost(0.42f) else alpha)

    Surface(
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF3F4F6),
        border = BorderStroke(1.dp, Color(0x14000000))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 6.dp)
        ) {
            val h = size.height
            val w = size.width
            val midY = h / 2f
            val basePx = when {
                isHighlighter -> (8f + thickness * 0.20f).dp.toPx()
                penStyle == PenStyle.FOUNTAIN -> (1.6f + thickness * 0.14f).dp.toPx()
                penStyle == PenStyle.BALLPOINT -> (1.2f + thickness * 0.09f).dp.toPx()
                penStyle == PenStyle.FINELINER -> (1.0f + thickness * 0.06f).dp.toPx()
                else -> (2.0f + thickness * 0.16f).dp.toPx()
            }.coerceIn(1.5f, h * 0.86f)

            val steps = 42
            fun sampleY(t: Float): Float =
                midY - kotlin.math.sin(t * kotlin.math.PI.toFloat() * 2f) * (h * 0.24f)

            when {
                isHighlighter -> {
                    val p = Path().apply {
                        moveTo(0f, sampleY(0f))
                        for (i in 1..steps) {
                            val t = i.toFloat() / steps
                            lineTo(w * t, sampleY(t))
                        }
                    }
                    drawPath(
                        path = p,
                        color = effectiveColor,
                        style = Stroke(width = basePx, cap = StrokeCap.Butt, join = StrokeJoin.Round)
                    )
                }
                penStyle == PenStyle.FOUNTAIN -> {
                    // Variable-width tapered S-curve preview showing thin entry, pressure swell & tapered exit
                    for (i in 0 until steps) {
                        val t0 = i.toFloat() / steps
                        val t1 = (i + 1).toFloat() / steps
                        val tMid = (t0 + t1) * 0.5f
                        val startTaper = (tMid / 0.16f).coerceIn(0.28f, 1f)
                        val endTaper = ((1f - tMid) / 0.20f).coerceIn(0.22f, 1f)
                        val swell = 0.78f + 0.36f * kotlin.math.sin(tMid * kotlin.math.PI.toFloat())
                        val segW = (basePx * startTaper * endTaper * swell).coerceAtLeast(1.2f)
                        drawLine(
                            color = effectiveColor,
                            start = Offset(w * t0, sampleY(t0)),
                            end = Offset(w * t1, sampleY(t1)),
                            strokeWidth = segW,
                            cap = StrokeCap.Round
                        )
                    }
                }
                penStyle == PenStyle.PENCIL || penStyle == PenStyle.PASTEL || penStyle == PenStyle.SKETCH_PENCIL || penStyle == PenStyle.CHARCOAL -> {
                    val haloPath = Path().apply {
                        moveTo(0f, sampleY(0f))
                        for (i in 1..steps) {
                            val t = i.toFloat() / steps
                            lineTo(w * t, sampleY(t))
                        }
                    }
                    drawPath(
                        path = haloPath,
                        color = effectiveColor.copy(alpha = (effectiveColor.alpha * 0.24f)),
                        style = Stroke(width = basePx * 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = haloPath,
                        color = effectiveColor.copy(alpha = (effectiveColor.alpha * 0.72f)),
                        style = Stroke(
                            width = basePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 2f, 4f, 2f))
                        )
                    )
                }
                penStyle == PenStyle.DASHED -> {
                    val p = Path().apply {
                        moveTo(0f, sampleY(0f))
                        for (i in 1..steps) {
                            val t = i.toFloat() / steps
                            lineTo(w * t, sampleY(t))
                        }
                    }
                    drawPath(
                        path = p,
                        color = effectiveColor,
                        style = Stroke(
                            width = basePx,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f))
                        )
                    )
                }
                penStyle == PenStyle.NEON -> {
                    val p = Path().apply {
                        moveTo(0f, sampleY(0f))
                        for (i in 1..steps) {
                            val t = i.toFloat() / steps
                            lineTo(w * t, sampleY(t))
                        }
                    }
                    drawPath(
                        path = p,
                        color = effectiveColor.copy(alpha = 0.28f),
                        style = Stroke(width = basePx * 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = p,
                        color = effectiveColor,
                        style = Stroke(width = basePx * 0.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                else -> {
                    val p = Path().apply {
                        moveTo(0f, sampleY(0f))
                        for (i in 1..steps) {
                            val t = i.toFloat() / steps
                            lineTo(w * t, sampleY(t))
                        }
                    }
                    drawPath(
                        path = p,
                        color = effectiveColor,
                        style = Stroke(width = basePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberedStepSlider(
    value: Int,
    valueRange: IntRange,
    trackColor: Color,
    activeColor: Color,
    thumbColor: Color,
    thumbTextColor: Color,
    showCheckerboard: Boolean,
    showDots: Boolean,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val fraction = ((value - valueRange.first).toFloat() / (valueRange.last - valueRange.first).coerceAtLeast(1))
        .coerceIn(0f, 1f)

    fun updateFromX(x: Float) {
        val ratio = (x / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val next = (valueRange.first + ratio * (valueRange.last - valueRange.first)).roundToInt()
        onValueChange(next)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = { onValueChange((value - 2).coerceIn(valueRange)) },
            modifier = Modifier.size(30.dp)
        ) {
            Icon(NoteIcons.Minus, "Decrease", tint = Color(0xFF1F2937), modifier = Modifier.size(18.dp))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat() }
                .pointerInput(valueRange) {
                    detectTapGestures { offset -> updateFromX(offset.x) }
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures { change, _ ->
                        updateFromX(change.position.x)
                        change.consume()
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Track canvas (dotted pill OR checkerboard -> color gradient pill)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(50))
            ) {
                if (showCheckerboard) {
                    val cell = size.height / 2f
                    val cols = (size.width / cell).toInt() + 1
                    for (r in 0..1) {
                        for (c in 0 until cols) {
                            drawRect(
                                color = if ((r + c) % 2 == 0) Color(0xFFE5E7EB) else Color.White,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(activeColor.copy(alpha = 0f), activeColor)
                        ),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                } else {
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                    if (showDots) {
                        val count = 10
                        for (i in 1 until count) {
                            val dx = (size.width / count) * i
                            drawCircle(
                                color = Color(0xFFBFC4CC),
                                radius = 2.dp.toPx(),
                                center = Offset(dx, size.height / 2f)
                            )
                        }
                    }
                }
            }

            // Circular numeric thumb
            val thumbSize = 30.dp
            Box(
                modifier = Modifier
                    .offset(x = with(androidx.compose.ui.platform.LocalDensity.current) {
                        ((trackWidthPx - thumbSize.toPx()).coerceAtLeast(0f) * fraction).toDp()
                    })
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(thumbColor)
                    .border(
                        width = if (showCheckerboard) 1.5.dp else 1.dp,
                        color = if (showCheckerboard) Color.White else Color(0xFFE0E2E7),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = value.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = thumbTextColor
                )
            }
        }

        IconButton(
            onClick = { onValueChange((value + 2).coerceIn(valueRange)) },
            modifier = Modifier.size(30.dp)
        ) {
            Icon(NoteIcons.Plus, "Increase", tint = Color(0xFF1F2937), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun StrokeTexturePill(
    texture: StrokeTexture,
    penStyle: PenStyle,
    inkColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) Color(0xFFE5E7EB) else Color(0xFFF3F4F6),
        border = if (selected) BorderStroke(1.2.dp, Color(0xFF9CA3AF)) else null
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            val y = size.height / 2f
            val dash = if (penStyle == PenStyle.DASHED) {
                PathEffect.dashPathEffect(floatArrayOf(12f, 9f))
            } else null

            if (penStyle == PenStyle.NEON) {
                drawLine(
                    color = inkColor.copy(alpha = 0.28f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 11.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = inkColor,
                    start = Offset(2f, y),
                    end = Offset(size.width - 2f, y),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            } else if (texture == StrokeTexture.SOLID) {
                drawLine(
                    color = Color(0xFF1F2937),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = dash
                )
            } else {
                drawLine(
                    color = inkColor.copy(alpha = 0.26f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 8.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = dash
                )
                drawLine(
                    color = Color(0xFF374151).copy(alpha = 0.65f),
                    start = Offset(2f, y),
                    end = Offset(size.width - 2f, y),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 3f, 2f, 3f))
                )
            }
        }
    }
}

@Composable
private fun FavoritePensRow(
    favorites: List<FavoritePenPreset>,
    onApply: (FavoritePenPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    if (favorites.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(26.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Tap ☆ above to save favorite pens",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6B7280)
            )
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            favorites.take(7).forEach { preset ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(preset.color.copy(alpha = preset.opacity / 100f))
                        .border(1.5.dp, Color(0x33000000), CircleShape)
                        .clickable { onApply(preset) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.penStyle.label.first().toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (preset.color.luminance() > 0.55f) Color(0xFF111827) else Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun CustomColorPickerDialog(
    initialColor: Color,
    onPick: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    val hsv = remember(initialColor) {
        FloatArray(3).also {
            android.graphics.Color.colorToHSV(
                android.graphics.Color.argb(
                    255,
                    (initialColor.red * 255).roundToInt(),
                    (initialColor.green * 255).roundToInt(),
                    (initialColor.blue * 255).roundToInt()
                ),
                it
            )
        }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1].coerceAtLeast(0.4f)) }
    var value by remember { mutableFloatStateOf(hsv[2].coerceAtLeast(0.4f)) }
    val preview = Color.hsv(hue, sat, value)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick ink color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(preview)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                )
                Column {
                    Text("Hue", style = MaterialTheme.typography.labelSmall)
                    Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                }
                Column {
                    Text("Saturation", style = MaterialTheme.typography.labelSmall)
                    Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                }
                Column {
                    Text("Brightness", style = MaterialTheme.typography.labelSmall)
                    Slider(value = value, onValueChange = { value = it }, valueRange = 0.05f..1f)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(preview); onDismiss() }) {
                Text("Use color")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
