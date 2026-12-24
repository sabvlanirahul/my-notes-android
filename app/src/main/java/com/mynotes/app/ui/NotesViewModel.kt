package com.mynotes.app.ui

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.copyWithComposeColor
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.geometry.MutableParallelogram
import androidx.ink.geometry.MutableSegment
import androidx.ink.geometry.MutableVec
import androidx.ink.strokes.Stroke
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mynotes.app.data.ChecklistItem
import com.mynotes.app.data.EditorMode
import com.mynotes.app.data.NoteDocument
import com.mynotes.app.data.NoteSummary
import com.mynotes.app.data.NotesRepository
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class DrawingTool(val label: String) {
    PEN("Pen"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser"),
    LASSO("Lasso")
}

enum class PenStyle(
    val label: String,
    val defaultThickness: Int,
    val defaultOpacity: Int,
    val defaultColor: Color,
    val defaultTexture: StrokeTexture
) {
    FOUNTAIN("Fountain", defaultThickness = 18, defaultOpacity = 100, defaultColor = Color(0xFF1D4ED8), defaultTexture = StrokeTexture.SOLID),
    CALLIGRAPHY("Calligraphy", defaultThickness = 26, defaultOpacity = 100, defaultColor = Color(0xFF132B3A), defaultTexture = StrokeTexture.SOLID),
    BALLPOINT("Ballpoint", defaultThickness = 16, defaultOpacity = 100, defaultColor = Color(0xFFF59E0B), defaultTexture = StrokeTexture.SOLID),
    PENCIL("Pencil", defaultThickness = 30, defaultOpacity = 74, defaultColor = Color(0xFFEF5350), defaultTexture = StrokeTexture.SOFT),
    BRUSH("Brush", defaultThickness = 42, defaultOpacity = 82, defaultColor = Color(0xFF34C77B), defaultTexture = StrokeTexture.SOFT)
}

enum class StrokeTexture(val label: String) {
    SOLID("Solid"),
    SOFT("Textured")
}

data class FavoritePenPreset(
    val id: String = UUID.randomUUID().toString(),
    val penStyle: PenStyle,
    val color: Color,
    val thickness: Int,
    val opacity: Int,
    val texture: StrokeTexture
)

// Default 3 quick-access color dots shown in the top toolbar (matches reference screenshot)
val DefaultQuickColors = listOf(
    Color(0xFFEF6C57), // Coral
    Color(0xFF7CCBB9), // Mint
    Color(0xFF132B3A)  // Deep Slate
)

// Multi-page swatch palettes shown at the bottom of the floating pen popover
val PenPalettePages: List<List<Color>> = listOf(
    listOf(
        Color(0xFFEF4444), // Red
        Color(0xFFFBBF24), // Amber
        Color(0xFFFEEF24), // Yellow
        Color(0xFF2DD4BF), // Teal
        Color(0xFF38BDF8), // Sky Blue
        Color(0xFF2563EB), // Royal Blue
        Color(0xFF9333EA), // Violet
        Color(0xFF1E1E1E)  // Charcoal Black
    ),
    listOf(
        Color(0xFFFDA4AF), // Soft Rose
        Color(0xFFFDBA74), // Peach
        Color(0xFFFDE68A), // Butter
        Color(0xFF99F6E4), // Seafoam
        Color(0xFFBAE6FD), // Baby Blue
        Color(0xFFC7D2FE), // Periwinkle
        Color(0xFFE9D5FF), // Lavender
        Color(0xFF94A3B8)  // Cool Gray
    ),
    listOf(
        Color(0xFF991B1B), // Maroon
        Color(0xFF9A3412), // Rust
        Color(0xFF854D0E), // Ochre
        Color(0xFF115E59), // Pine
        Color(0xFF1E3A8A), // Navy
        Color(0xFF3730A3), // Indigo
        Color(0xFF581C87), // Plum
        Color(0xFFFFFFFF)  // Chalk White (dark paper)
    )
)

data class NotesUiState(
    val notes: List<NoteSummary> = emptyList(),
    val isLoadingList: Boolean = true,
    val searchQuery: String = "",
    val activeNoteId: String? = null,
    val activeTitle: String = "",
    val activeBodyText: String = "",
    val activePageTemplate: PageTemplate = PageTemplate.PLAIN,
    val activePageColor: PageColor = PageColor.WHITE,
    val activeChecklist: List<ChecklistItem> = emptyList(),
    val activeIsPinned: Boolean = false,
    val activeCreatedAt: Long = 0L,
    val activeUpdatedAt: Long = 0L,
    val editorMode: EditorMode = EditorMode.DRAW,
    val isSaving: Boolean = false,
    val strokes: List<Stroke> = emptyList(),

    // Samsung Notes–style top toolbar & floating pen popover state
    val activeTool: DrawingTool = DrawingTool.PEN,
    val activePenStyle: PenStyle = PenStyle.PENCIL,
    val selectedColor: Color = Color(0xFFEF4444),
    val highlighterColor: Color = Color(0xFFFACC15),
    val penThickness: Int = PenStyle.PENCIL.defaultThickness,       // 1..100
    val penOpacity: Int = PenStyle.PENCIL.defaultOpacity,           // 10..100
    val highlighterThickness: Int = 55,                             // 1..100
    val highlighterOpacity: Int = 35,                               // 10..100
    val eraserThickness: Int = 44,                                  // 10..100
    val strokeTexture: StrokeTexture = StrokeTexture.SOFT,
    val quickColors: List<Color> = DefaultQuickColors,
    val favoritePens: List<FavoritePenPreset> = emptyList(),
    val activePalettePage: Int = 0,
    val isPenPopoverVisible: Boolean = false,
    val isFullscreen: Boolean = false,
    val isReadOnly: Boolean = false,
    val isCanvasLocked: Boolean = false,
    val showCustomColorPicker: Boolean = false,

    // Lasso selection state
    val lassoPath: List<Offset> = emptyList(),
    val selectedStrokeIndices: Set<Int> = emptySet(),

    val canUndo: Boolean = false,
    val canRedo: Boolean = false
) {
    val isEraserMode: Boolean get() = activeTool == DrawingTool.ERASER
    val isLassoMode: Boolean get() = activeTool == DrawingTool.LASSO
    val isInEditor: Boolean get() = activeNoteId != null
    val hasSelection: Boolean get() = selectedStrokeIndices.isNotEmpty()

    val currentColor: Color
        get() = if (activeTool == DrawingTool.HIGHLIGHTER) highlighterColor else selectedColor

    val currentThickness: Int
        get() = when (activeTool) {
            DrawingTool.HIGHLIGHTER -> highlighterThickness
            DrawingTool.ERASER -> eraserThickness
            else -> penThickness
        }

    val currentOpacity: Int
        get() = if (activeTool == DrawingTool.HIGHLIGHTER) highlighterOpacity else penOpacity

    val isCurrentPenFavorited: Boolean
        get() = favoritePens.any {
            it.penStyle == activePenStyle &&
                it.color == selectedColor &&
                it.thickness == penThickness &&
                it.opacity == penOpacity
        }

    val filteredNotes: List<NoteSummary>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return notes
            return notes.filter {
                it.title.lowercase().contains(q) || it.bodyText.lowercase().contains(q)
            }
        }
}

private const val MAX_HISTORY_SIZE = 50
private const val TEXT_SAVE_DEBOUNCE_MS = 350L

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NotesRepository(application)

    private val _uiState = MutableStateFlow(NotesUiState())
    val uiState: StateFlow<NotesUiState> = _uiState.asStateFlow()

    private val _currentBrush = MutableStateFlow(buildBrushFromState(_uiState.value))
    val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()

    private val history = mutableListOf<List<Stroke>>(emptyList())
    private var historyIndex = 0
    private var previousErasePoint: MutableVec? = null
    private var debouncedSaveJob: Job? = null
    private var isNewUnsavedNote = false

    init {
        refreshNotesList()
    }

    fun getCurrentBrush(): Brush = _currentBrush.value

    fun refreshNotesList() {
        viewModelScope.launch {
            val list = repository.listNotes()
            _uiState.update { it.copy(notes = list, isLoadingList = false) }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun createNewNote(initialMode: EditorMode = EditorMode.DRAW) {
        val now = System.currentTimeMillis()
        val draft = NoteDocument(createdAt = now, updatedAt = now)
        isNewUnsavedNote = true
        resetHistory(emptyList())
        val initialChecklist = if (initialMode == EditorMode.CHECKLIST) {
            listOf(ChecklistItem())
        } else {
            emptyList()
        }
        _uiState.update {
            it.copy(
                activeNoteId = draft.id,
                activeTitle = "",
                activeBodyText = "",
                activePageTemplate = PageTemplate.PLAIN,
                activePageColor = PageColor.WHITE,
                activeChecklist = initialChecklist,
                activeIsPinned = false,
                activeCreatedAt = now,
                activeUpdatedAt = now,
                editorMode = initialMode,
                isSaving = false,
                strokes = emptyList(),
                canUndo = false,
                canRedo = false,
                activeTool = DrawingTool.PEN,
                isPenPopoverVisible = false,
                isReadOnly = false,
                isCanvasLocked = false,
                isFullscreen = false,
                lassoPath = emptyList(),
                selectedStrokeIndices = emptySet()
            )
        }
        refreshBrush()
    }

    fun openNote(noteId: String) {
        viewModelScope.launch {
            val doc = repository.loadNote(noteId) ?: return@launch
            isNewUnsavedNote = false
            resetHistory(doc.strokes)
            val initialMode = when {
                doc.strokes.isNotEmpty() -> EditorMode.DRAW
                doc.checklist.isNotEmpty() -> EditorMode.CHECKLIST
                doc.bodyText.isNotBlank() -> EditorMode.TEXT
                else -> EditorMode.DRAW
            }
            _uiState.update {
                it.copy(
                    activeNoteId = doc.id,
                    activeTitle = doc.title,
                    activeBodyText = doc.bodyText,
                    activePageTemplate = doc.pageTemplate,
                    activePageColor = doc.pageColor,
                    activeChecklist = doc.checklist,
                    activeIsPinned = doc.isPinned,
                    activeCreatedAt = doc.createdAt,
                    activeUpdatedAt = doc.updatedAt,
                    editorMode = initialMode,
                    isSaving = false,
                    strokes = doc.strokes,
                    canUndo = false,
                    canRedo = false,
                    activeTool = DrawingTool.PEN,
                    isPenPopoverVisible = false,
                    isReadOnly = false,
                    isCanvasLocked = false,
                    isFullscreen = false,
                    lassoPath = emptyList(),
                    selectedStrokeIndices = emptySet()
                )
            }
            refreshBrush()
        }
    }

    fun closeEditorAndSave() {
        debouncedSaveJob?.cancel()
        val state = _uiState.value
        val noteId = state.activeNoteId ?: return
        val doc = currentDocumentSnapshot()
        val isEmpty = doc != null && doc.isEffectivelyEmpty

        _uiState.update {
            it.copy(
                activeNoteId = null,
                strokes = emptyList(),
                activeChecklist = emptyList(),
                isSaving = false,
                isPenPopoverVisible = false,
                lassoPath = emptyList(),
                selectedStrokeIndices = emptySet()
            )
        }

        viewModelScope.launch {
            if (isEmpty && isNewUnsavedNote) {
                repository.deleteNote(noteId)
            } else if (doc != null) {
                repository.saveNote(doc)
            }
            refreshNotesList()
        }
    }

    fun deleteActiveNote() {
        debouncedSaveJob?.cancel()
        val noteId = _uiState.value.activeNoteId ?: return
        _uiState.update {
            it.copy(
                activeNoteId = null,
                strokes = emptyList(),
                activeChecklist = emptyList(),
                isSaving = false,
                isPenPopoverVisible = false
            )
        }
        viewModelScope.launch {
            repository.deleteNote(noteId)
            refreshNotesList()
        }
    }

    fun deleteNoteById(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
            refreshNotesList()
        }
    }

    fun togglePinById(note: NoteSummary) {
        viewModelScope.launch {
            repository.setPinned(note.id, !note.isPinned)
            refreshNotesList()
        }
    }

    fun toggleActivePin() {
        val next = !_uiState.value.activeIsPinned
        _uiState.update { it.copy(activeIsPinned = next, activeUpdatedAt = System.currentTimeMillis()) }
        persistActiveNoteNow()
    }

    fun setEditorMode(mode: EditorMode) {
        _uiState.update { state ->
            val updatedChecklist = if (mode == EditorMode.CHECKLIST && state.activeChecklist.isEmpty()) {
                listOf(ChecklistItem())
            } else {
                state.activeChecklist
            }
            state.copy(
                editorMode = mode,
                activeChecklist = updatedChecklist,
                isPenPopoverVisible = false,
                selectedStrokeIndices = emptySet(),
                lassoPath = emptyList()
            )
        }
    }

    fun toggleFullscreen() {
        _uiState.update { it.copy(isFullscreen = !it.isFullscreen, isPenPopoverVisible = false) }
    }

    fun toggleReadOnly() {
        _uiState.update { it.copy(isReadOnly = !it.isReadOnly, isPenPopoverVisible = false) }
    }

    fun toggleCanvasLocked() {
        _uiState.update { it.copy(isCanvasLocked = !it.isCanvasLocked, isPenPopoverVisible = false) }
    }

    fun setPenPopoverVisible(visible: Boolean) {
        _uiState.update { it.copy(isPenPopoverVisible = visible) }
    }

    fun setShowCustomColorPicker(show: Boolean) {
        _uiState.update { it.copy(showCustomColorPicker = show) }
    }

    fun setPalettePage(page: Int) {
        _uiState.update { it.copy(activePalettePage = page.coerceIn(0, PenPalettePages.size)) }
    }

    fun onToolTapped(tool: DrawingTool) {
        _uiState.update { state ->
            if (tool == DrawingTool.PEN && state.editorMode == EditorMode.DRAW && state.activeTool == DrawingTool.PEN) {
                state.copy(isPenPopoverVisible = !state.isPenPopoverVisible)
            } else if (tool == DrawingTool.HIGHLIGHTER && state.editorMode == EditorMode.DRAW && state.activeTool == DrawingTool.HIGHLIGHTER) {
                state.copy(isPenPopoverVisible = !state.isPenPopoverVisible)
            } else if (tool == DrawingTool.ERASER && state.editorMode == EditorMode.DRAW && state.activeTool == DrawingTool.ERASER) {
                state.copy(isPenPopoverVisible = !state.isPenPopoverVisible)
            } else {
                state.copy(
                    editorMode = EditorMode.DRAW,
                    activeTool = tool,
                    isReadOnly = false,
                    isPenPopoverVisible = false,
                    lassoPath = emptyList(),
                    selectedStrokeIndices = emptySet()
                )
            }
        }
        refreshBrush()
    }

    fun selectPenStyle(style: PenStyle) {
        _uiState.update { state ->
            state.copy(
                activeTool = DrawingTool.PEN,
                activePenStyle = style,
                penThickness = style.defaultThickness,
                penOpacity = style.defaultOpacity,
                strokeTexture = style.defaultTexture
            )
        }
        refreshBrush()
    }

    fun setStrokeTexture(texture: StrokeTexture) {
        _uiState.update { state ->
            val adjustedOpacity = if (texture == StrokeTexture.SOFT && state.penOpacity > 88) {
                74
            } else if (texture == StrokeTexture.SOLID && state.activeTool == DrawingTool.PEN && state.penOpacity < 90) {
                100
            } else {
                state.penOpacity
            }
            state.copy(strokeTexture = texture, penOpacity = adjustedOpacity)
        }
        refreshBrush()
    }

    fun selectColor(color: Color) {
        _uiState.update { state ->
            if (state.hasSelection) {
                // If user has lasso-selected strokes, apply color directly!
                return@update state
            }
            if (state.activeTool == DrawingTool.HIGHLIGHTER) {
                state.copy(highlighterColor = color)
            } else {
                val updatedQuick = (listOf(color) + state.quickColors.filterNot { it == color }).take(3)
                state.copy(
                    selectedColor = color,
                    activeTool = if (state.activeTool == DrawingTool.ERASER || state.activeTool == DrawingTool.LASSO) DrawingTool.PEN else state.activeTool,
                    editorMode = EditorMode.DRAW,
                    quickColors = updatedQuick
                )
            }
        }
        if (_uiState.value.hasSelection) {
            recolorSelectedStrokes(color)
        } else {
            refreshBrush()
        }
    }

    fun selectQuickColor(color: Color) {
        _uiState.update { state ->
            if (state.activeTool == DrawingTool.HIGHLIGHTER) {
                state.copy(highlighterColor = color, editorMode = EditorMode.DRAW)
            } else {
                state.copy(
                    selectedColor = color,
                    activeTool = DrawingTool.PEN,
                    editorMode = EditorMode.DRAW
                )
            }
        }
        refreshBrush()
    }

    fun setCurrentThickness(value: Int) {
        val clamped = value.coerceIn(1, 100)
        _uiState.update { state ->
            when (state.activeTool) {
                DrawingTool.HIGHLIGHTER -> state.copy(highlighterThickness = clamped)
                DrawingTool.ERASER -> state.copy(eraserThickness = clamped.coerceAtLeast(10))
                else -> state.copy(penThickness = clamped)
            }
        }
        refreshBrush()
    }

    fun setCurrentOpacity(value: Int) {
        val clamped = value.coerceIn(10, 100)
        _uiState.update { state ->
            if (state.activeTool == DrawingTool.HIGHLIGHTER) {
                state.copy(highlighterOpacity = clamped)
            } else {
                state.copy(penOpacity = clamped)
            }
        }
        refreshBrush()
    }

    fun toggleFavoriteCurrentPen() {
        _uiState.update { state ->
            val existing = state.favoritePens.firstOrNull {
                it.penStyle == state.activePenStyle &&
                    it.color == state.selectedColor &&
                    it.thickness == state.penThickness &&
                    it.opacity == state.penOpacity
            }
            val nextFavs = if (existing != null) {
                state.favoritePens.filterNot { it.id == existing.id }
            } else {
                listOf(
                    FavoritePenPreset(
                        penStyle = state.activePenStyle,
                        color = state.selectedColor,
                        thickness = state.penThickness,
                        opacity = state.penOpacity,
                        texture = state.strokeTexture
                    )
                ) + state.favoritePens.take(7)
            }
            state.copy(favoritePens = nextFavs)
        }
    }

    fun applyFavoritePen(preset: FavoritePenPreset) {
        _uiState.update {
            it.copy(
                activeTool = DrawingTool.PEN,
                activePenStyle = preset.penStyle,
                selectedColor = preset.color,
                penThickness = preset.thickness,
                penOpacity = preset.opacity,
                strokeTexture = preset.texture
            )
        }
        refreshBrush()
    }

    fun setPageTemplate(template: PageTemplate) {
        _uiState.update { it.copy(activePageTemplate = template, activeUpdatedAt = System.currentTimeMillis()) }
        persistActiveNoteNow()
    }

    fun setPageColor(pageColor: PageColor) {
        _uiState.update { state ->
            val nextInk = when {
                pageColor.isDark && state.selectedColor == Color(0xFF1E1E1E) -> Color.White
                !pageColor.isDark && state.selectedColor == Color.White -> Color(0xFF1E1E1E)
                else -> state.selectedColor
            }
            state.copy(
                activePageColor = pageColor,
                selectedColor = nextInk,
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
        refreshBrush()
        persistActiveNoteNow()
    }

    fun updateTitle(newTitle: String) {
        _uiState.update { it.copy(activeTitle = newTitle, activeUpdatedAt = System.currentTimeMillis(), isSaving = true) }
        scheduleDebouncedSave()
    }

    fun updateBodyText(newBody: String) {
        _uiState.update { it.copy(activeBodyText = newBody, activeUpdatedAt = System.currentTimeMillis(), isSaving = true) }
        scheduleDebouncedSave()
    }

    // Checklist actions
    fun addChecklistItem() {
        _uiState.update {
            it.copy(
                activeChecklist = it.activeChecklist + ChecklistItem(),
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
    }

    fun toggleChecklistItem(id: String) {
        _uiState.update { state ->
            state.copy(
                activeChecklist = state.activeChecklist.map { item ->
                    if (item.id == id) item.copy(isDone = !item.isDone) else item
                },
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
        persistActiveNoteNow()
    }

    fun updateChecklistItemText(id: String, text: String) {
        _uiState.update { state ->
            state.copy(
                activeChecklist = state.activeChecklist.map { item ->
                    if (item.id == id) item.copy(text = text) else item
                },
                activeUpdatedAt = System.currentTimeMillis(),
                isSaving = true
            )
        }
        scheduleDebouncedSave()
    }

    fun removeChecklistItem(id: String) {
        _uiState.update { state ->
            state.copy(
                activeChecklist = state.activeChecklist.filterNot { it.id == id },
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
        persistActiveNoteNow()
    }

    // Stroke authoring & history
    fun onStrokesFinished(finishedStrokes: List<Stroke>) {
        if (finishedStrokes.isEmpty()) return
        val current = history.getOrElse(historyIndex) { emptyList() }
        commitStrokes(current + finishedStrokes)
        persistActiveNoteNow()
    }

    fun undo() {
        if (historyIndex <= 0) return
        historyIndex--
        val snapshot = history[historyIndex]
        _uiState.update {
            it.copy(
                strokes = snapshot,
                selectedStrokeIndices = emptySet(),
                activeUpdatedAt = System.currentTimeMillis(),
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1
            )
        }
        persistActiveNoteNow()
    }

    fun redo() {
        if (historyIndex >= history.size - 1) return
        historyIndex++
        val snapshot = history[historyIndex]
        _uiState.update {
            it.copy(
                strokes = snapshot,
                selectedStrokeIndices = emptySet(),
                activeUpdatedAt = System.currentTimeMillis(),
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1
            )
        }
        persistActiveNoteNow()
    }

    fun clearAllStrokes() {
        if (_uiState.value.strokes.isEmpty()) return
        commitStrokes(emptyList())
        _uiState.update { it.copy(selectedStrokeIndices = emptySet(), isPenPopoverVisible = false) }
        persistActiveNoteNow()
    }

    // Geometry-based eraser
    fun startErase() {
        previousErasePoint = null
    }

    fun endErase() {
        previousErasePoint = null
        persistActiveNoteNow()
    }

    fun eraseAt(x: Float, y: Float) {
        val prev = previousErasePoint
        val currentPt = MutableVec(x, y)
        previousErasePoint = currentPt
        if (prev == null) return

        val currentStrokes = history.getOrElse(historyIndex) { emptyList() }
        if (currentStrokes.isEmpty()) return

        val segment = MutableSegment(prev, currentPt)
        val padding = (_uiState.value.eraserThickness * 0.9f).coerceAtLeast(14f)
        val eraserShape = MutableParallelogram().populateFromSegmentAndPadding(segment, padding)

        val remaining = currentStrokes.filterNot { stroke ->
            stroke.shape.intersects(eraserShape, AffineTransform.IDENTITY)
        }
        if (remaining.size != currentStrokes.size) {
            commitStrokes(remaining)
        }
    }

    // Lasso selection
    fun startLasso(point: Offset) {
        _uiState.update { it.copy(lassoPath = listOf(point), selectedStrokeIndices = emptySet()) }
    }

    fun extendLasso(point: Offset) {
        _uiState.update { it.copy(lassoPath = it.lassoPath + point) }
    }

    fun finishLasso() {
        val state = _uiState.value
        val polygon = state.lassoPath
        if (polygon.size < 3) {
            _uiState.update { it.copy(lassoPath = emptyList(), selectedStrokeIndices = emptySet()) }
            return
        }
        val selected = mutableSetOf<Int>()
        state.strokes.forEachIndexed { idx, stroke ->
            val box = stroke.shape.computeBoundingBox() ?: return@forEachIndexed
            val cx = (box.xMin + box.xMax) / 2f
            val cy = (box.yMin + box.yMax) / 2f
            if (isPointInPolygon(cx, cy, polygon)) {
                selected.add(idx)
            }
        }
        _uiState.update { it.copy(lassoPath = emptyList(), selectedStrokeIndices = selected) }
    }

    fun deleteSelectedStrokes() {
        val state = _uiState.value
        if (state.selectedStrokeIndices.isEmpty()) return
        val remaining = state.strokes.filterIndexed { idx, _ -> idx !in state.selectedStrokeIndices }
        commitStrokes(remaining)
        _uiState.update { it.copy(selectedStrokeIndices = emptySet()) }
        persistActiveNoteNow()
    }

    fun recolorSelectedStrokes(newColor: Color) {
        val state = _uiState.value
        if (state.selectedStrokeIndices.isEmpty()) return
        val updated = state.strokes.mapIndexed { idx, stroke ->
            if (idx in state.selectedStrokeIndices) {
                val alpha = stroke.brush.colorLong.let {
                    if (stroke.brush.family == StockBrushes.highlighter()) 0.35f else 1f
                }
                stroke.copy(brush = stroke.brush.copyWithComposeColor(newColor.copy(alpha = alpha)))
            } else {
                stroke
            }
        }
        commitStrokes(updated)
        persistActiveNoteNow()
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedStrokeIndices = emptySet(), lassoPath = emptyList()) }
    }

    private fun isPointInPolygon(px: Float, py: Float, polygon: List<Offset>): Boolean {
        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val xi = polygon[i].x
            val yi = polygon[i].y
            val xj = polygon[j].x
            val yj = polygon[j].y
            val intersects = ((yi > py) != (yj > py)) &&
                (px < (xj - xi) * (py - yi) / ((yj - yi).takeIf { it != 0f } ?: 0.0001f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    private fun resetHistory(initialStrokes: List<Stroke>) {
        history.clear()
        history.add(initialStrokes)
        historyIndex = 0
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
                activeUpdatedAt = System.currentTimeMillis(),
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.size - 1
            )
        }
    }

    private fun currentDocumentSnapshot(): NoteDocument? {
        val state = _uiState.value
        val id = state.activeNoteId ?: return null
        return NoteDocument(
            id = id,
            title = state.activeTitle,
            bodyText = state.activeBodyText,
            pageTemplate = state.activePageTemplate,
            pageColor = state.activePageColor,
            checklist = state.activeChecklist,
            isPinned = state.activeIsPinned,
            createdAt = state.activeCreatedAt,
            updatedAt = state.activeUpdatedAt,
            strokes = state.strokes
        )
    }

    private fun scheduleDebouncedSave() {
        debouncedSaveJob?.cancel()
        debouncedSaveJob = viewModelScope.launch {
            delay(TEXT_SAVE_DEBOUNCE_MS)
            persistActiveNoteNow()
        }
    }

    private fun persistActiveNoteNow() {
        val doc = currentDocumentSnapshot() ?: return
        if (doc.isEffectivelyEmpty && isNewUnsavedNote) {
            _uiState.update { it.copy(isSaving = false) }
            return
        }
        isNewUnsavedNote = false
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.saveNote(doc)
            val list = repository.listNotes()
            _uiState.update { it.copy(notes = list, isSaving = false) }
        }
    }

    private fun refreshBrush() {
        val state = _uiState.value
        if (state.activeTool == DrawingTool.ERASER || state.activeTool == DrawingTool.LASSO) return
        _currentBrush.value = buildBrushFromState(state)
    }

    private fun buildBrushFromState(state: NotesUiState): Brush {
        val isHighlighter = state.activeTool == DrawingTool.HIGHLIGHTER
        val family: BrushFamily = when {
            isHighlighter -> StockBrushes.highlighter()
            state.activePenStyle == PenStyle.BALLPOINT -> StockBrushes.marker()
            state.activePenStyle == PenStyle.BRUSH -> StockBrushes.marker()
            else -> StockBrushes.pressurePen()
        }
        val baseColor = if (isHighlighter) state.highlighterColor else state.selectedColor
        val opacityPct = if (isHighlighter) state.highlighterOpacity else state.penOpacity
        val alpha = (opacityPct / 100f).coerceIn(0.1f, 1f)
        val rawSize = if (isHighlighter) {
            10f + (state.highlighterThickness / 100f) * 46f
        } else {
            val scale = when (state.activePenStyle) {
                PenStyle.FOUNTAIN -> 0.24f
                PenStyle.CALLIGRAPHY -> 0.34f
                PenStyle.BALLPOINT -> 0.20f
                PenStyle.PENCIL -> 0.28f
                PenStyle.BRUSH -> 0.48f
            }
            2f + state.penThickness * scale
        }
        val safeSize = rawSize.coerceAtLeast(1.5f)
        val epsilon = (safeSize * 0.02f).coerceIn(0.05f, 0.2f).coerceAtMost(safeSize)
        return Brush.createWithComposeColor(
            family = family,
            color = baseColor.copy(alpha = alpha),
            size = safeSize,
            epsilon = epsilon
        )
    }
}
