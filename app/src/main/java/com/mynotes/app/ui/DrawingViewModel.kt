package com.mynotes.app.ui

import androidx.compose.ui.graphics.Color
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.geometry.MutableParallelogram
import androidx.ink.geometry.MutableSegment
import androidx.ink.geometry.MutableVec
import androidx.ink.strokes.Stroke
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class DrawingTool(val label: String, val defaultSize: Float, val minSize: Float, val maxSize: Float) {
    PEN("Pen", defaultSize = 6f, minSize = 2f, maxSize = 24f),
    MARKER("Marker", defaultSize = 12f, minSize = 4f, maxSize = 36f),
    HIGHLIGHTER("Highlighter", defaultSize = 26f, minSize = 12f, maxSize = 52f),
    ERASER("Eraser", defaultSize = 44f, minSize = 18f, maxSize = 84f)
}

val InkColorPalette = listOf(
    Color(0xFF111827), // Obsidian Black
    Color(0xFF2563EB), // Royal Blue
    Color(0xFFDC2626), // Crimson
    Color(0xFF059669), // Forest Green
    Color(0xFFD97706), // Amber
    Color(0xFFFACC15)  // Yellow (great for highlighter)
)

data class DrawingUiState(
    val strokes: List<Stroke> = emptyList(),
    val activeTool: DrawingTool = DrawingTool.PEN,
    val selectedColor: Color = InkColorPalette.first(),
    val toolSizes: Map<DrawingTool, Float> = DrawingTool.entries.associateWith { it.defaultSize },
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
) {
    val activeSize: Float get() = toolSizes[activeTool] ?: activeTool.defaultSize
    val isEraserMode: Boolean get() = activeTool == DrawingTool.ERASER
}

private const val HIGHLIGHTER_ALPHA = 0.35f
private const val MAX_HISTORY_SIZE = 50

class DrawingViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(DrawingUiState())
    val uiState: StateFlow<DrawingUiState> = _uiState.asStateFlow()

    private val _currentBrush = MutableStateFlow(
        buildBrush(DrawingTool.PEN, InkColorPalette.first(), DrawingTool.PEN.defaultSize)
    )
    val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()

    // Seed history with the initial empty snapshot so the very first stroke can be undone
    private val history = mutableListOf<List<Stroke>>(emptyList())
    private var historyIndex = 0
    private var previousErasePoint: MutableVec? = null

    fun getCurrentBrush(): Brush = _currentBrush.value

    fun selectTool(tool: DrawingTool) {
        _uiState.update { state ->
            // Pick yellow automatically if switching to highlighter from black ink for great UX
            val color = if (tool == DrawingTool.HIGHLIGHTER && state.selectedColor == InkColorPalette.first()) {
                InkColorPalette.last()
            } else if (tool != DrawingTool.HIGHLIGHTER && tool != DrawingTool.ERASER && state.selectedColor == InkColorPalette.last()) {
                InkColorPalette.first()
            } else {
                state.selectedColor
            }
            state.copy(activeTool = tool, selectedColor = color)
        }
        refreshBrush()
    }

    fun selectColor(color: Color) {
        _uiState.update { state ->
            val nextTool = if (state.activeTool == DrawingTool.ERASER) DrawingTool.PEN else state.activeTool
            state.copy(selectedColor = color, activeTool = nextTool)
        }
        refreshBrush()
    }

    fun setToolSize(size: Float) {
        _uiState.update { state ->
            val clamped = size.coerceIn(state.activeTool.minSize, state.activeTool.maxSize)
            state.copy(toolSizes = state.toolSizes + (state.activeTool to clamped))
        }
        refreshBrush()
    }

    fun onStrokesFinished(finishedStrokes: List<Stroke>) {
        if (finishedStrokes.isEmpty()) return
        val current = history.getOrElse(historyIndex) { emptyList() }
        commitStrokes(current + finishedStrokes)
    }

    fun undo() {
        if (historyIndex <= 0) return
        historyIndex--
        val snapshot = history[historyIndex]
        _uiState.update {
            it.copy(
                strokes = snapshot,
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1
            )
        }
    }

    fun redo() {
        if (historyIndex >= history.size - 1) return
        historyIndex++
        val snapshot = history[historyIndex]
        _uiState.update {
            it.copy(
                strokes = snapshot,
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1
            )
        }
    }

    fun clearAll() {
        if (_uiState.value.strokes.isEmpty()) return
        commitStrokes(emptyList())
    }

    fun startErase() {
        previousErasePoint = null
    }

    fun endErase() {
        previousErasePoint = null
    }

    fun eraseAt(x: Float, y: Float) {
        val prev = previousErasePoint
        val currentPt = MutableVec(x, y)
        previousErasePoint = currentPt
        if (prev == null) return

        val currentStrokes = history.getOrElse(historyIndex) { emptyList() }
        if (currentStrokes.isEmpty()) return

        val segment = MutableSegment(prev, currentPt)
        val padding = _uiState.value.activeSize / 2f
        val eraserShape = MutableParallelogram().populateFromSegmentAndPadding(segment, padding)

        val remaining = currentStrokes.filterNot { stroke ->
            stroke.shape.intersects(eraserShape, AffineTransform.IDENTITY)
        }
        if (remaining.size != currentStrokes.size) {
            commitStrokes(remaining)
        }
    }

    private fun commitStrokes(newStrokes: List<Stroke>) {
        if (historyIndex < history.size - 1) {
            history.subList(historyIndex + 1, history.size).clear()
        }
        history.add(newStrokes)
        historyIndex++
        while (history.size > MAX_HISTORY_SIZE) {
            history.removeAt(0)
            historyIndex--
        }
        _uiState.update {
            it.copy(
                strokes = newStrokes,
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1
            )
        }
    }

    private fun refreshBrush() {
        val state = _uiState.value
        if (state.activeTool == DrawingTool.ERASER) return
        _currentBrush.value = buildBrush(state.activeTool, state.selectedColor, state.activeSize)
    }

    private fun buildBrush(tool: DrawingTool, color: Color, size: Float): Brush {
        val family: BrushFamily = when (tool) {
            DrawingTool.MARKER -> StockBrushes.marker()
            DrawingTool.HIGHLIGHTER -> StockBrushes.highlighter()
            else -> StockBrushes.pressurePen()
        }
        val adjustedColor = if (tool == DrawingTool.HIGHLIGHTER) {
            color.copy(alpha = HIGHLIGHTER_ALPHA)
        } else {
            color.copy(alpha = 1f)
        }
        val safeSize = size.coerceAtLeast(1f)
        val epsilon = (safeSize * 0.02f).coerceIn(0.05f, 0.2f).coerceAtMost(safeSize)
        return Brush.createWithComposeColor(
            family = family,
            color = adjustedColor,
            size = safeSize,
            epsilon = epsilon
        )
    }
}
