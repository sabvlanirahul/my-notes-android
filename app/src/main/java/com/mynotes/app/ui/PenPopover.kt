package com.mynotes.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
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
            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                // Header row: Star favorite (left), Collapse & Close (right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                        Text(
                            text = if (uiState.activeTool == DrawingTool.HIGHLIGHTER) {
                                "Highlighter"
                            } else {
                                uiState.activePenStyle.label
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF374151),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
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

                // 5 Illustrated Pens standing on a shelf line
                if (uiState.activeTool != DrawingTool.HIGHLIGHTER) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        PenStyle.entries.forEach { style ->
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

                Spacer(modifier = Modifier.height(12.dp))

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
                            inkColor = uiState.currentColor,
                            selected = uiState.strokeTexture == StrokeTexture.SOLID,
                            onClick = { onSelectTexture(StrokeTexture.SOLID) },
                            modifier = Modifier.weight(1f)
                        )
                        StrokeTexturePill(
                            texture = StrokeTexture.SOFT,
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
        targetValue = if (selected) 0.dp else 14.dp,
        label = "penLift"
    )
    Box(
        modifier = Modifier
            .width(50.dp)
            .height(98.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(
            modifier = Modifier
                .width(48.dp)
                .height(96.dp)
                .offset(y = liftY)
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f

            // Cute curly ink squiggle drawn above the active pen tip (like Samsung Notes!)
            if (selected) {
                val loop = Path().apply {
                    moveTo(cx, h * 0.25f)
                    cubicTo(cx + 2f, h * 0.14f, cx + 14f, h * 0.12f, cx + 13f, h * 0.18f)
                    cubicTo(cx + 12f, h * 0.23f, cx + 5f, h * 0.21f, cx + 7f, h * 0.15f)
                    cubicTo(cx + 10f, h * 0.08f, cx + 19f, h * 0.10f, cx + 21f, h * 0.14f)
                }
                drawPath(
                    path = loop,
                    color = accentColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            when (style) {
                PenStyle.FOUNTAIN -> {
                    // White body + colored band
                    drawRect(Color(0xFFF3F4F6), topLeft = Offset(cx - 8f, h * 0.56f), size = Size(16f, h * 0.44f))
                    drawRect(accentColor, topLeft = Offset(cx - 8f, h * 0.56f), size = Size(16f, h * 0.14f))
                    // Sleek tapered fountain nib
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
                        moveTo(cx - 3f, h * 0.27f)
                        lineTo(cx + 3f, h * 0.27f)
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

                PenStyle.PENCIL -> {
                    // Faceted wood pencil body
                    drawRect(accentColor, topLeft = Offset(cx - 11f, h * 0.48f), size = Size(22f, h * 0.52f))
                    drawRect(accentColor.copy(alpha = 0.72f), topLeft = Offset(cx - 4f, h * 0.48f), size = Size(8f, h * 0.52f))
                    // Sharpened wood cone
                    val wood = Path().apply {
                        moveTo(cx, h * 0.24f)
                        lineTo(cx - 11f, h * 0.48f)
                        lineTo(cx + 11f, h * 0.48f)
                        close()
                    }
                    drawPath(wood, color = Color(0xFFEAD7BF))
                    // Colored lead tip
                    val lead = Path().apply {
                        moveTo(cx, h * 0.24f)
                        lineTo(cx - 4.2f, h * 0.33f)
                        lineTo(cx + 4.2f, h * 0.33f)
                        close()
                    }
                    drawPath(lead, color = accentColor)
                }

                PenStyle.BRUSH -> {
                    drawRect(Color(0xFFF3F4F6), topLeft = Offset(cx - 10f, h * 0.62f), size = Size(20f, h * 0.38f))
                    drawRect(accentColor, topLeft = Offset(cx - 10f, h * 0.54f), size = Size(20f, h * 0.12f))
                    val bristles = Path().apply {
                        moveTo(cx, h * 0.25f)
                        cubicTo(cx + 11f, h * 0.39f, cx + 10f, h * 0.50f, cx + 9f, h * 0.55f)
                        lineTo(cx - 9f, h * 0.55f)
                        cubicTo(cx - 10f, h * 0.50f, cx - 11f, h * 0.39f, cx, h * 0.25f)
                        close()
                    }
                    drawPath(
                        bristles,
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.72f), accentColor)
                        )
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
            if (texture == StrokeTexture.SOLID) {
                drawLine(
                    color = Color(0xFF1F2937),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            } else {
                drawLine(
                    color = inkColor.copy(alpha = 0.25f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 8.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF374151).copy(alpha = 0.65f),
                    start = Offset(2f, y),
                    end = Offset(size.width - 2f, y),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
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
