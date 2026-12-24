package com.mynotes.app.ui

import android.app.Application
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

enum class DrawingTool(val label: String, val defaultSize: Float, val minSize: Float, val maxSize: Float) {
    PEN("Pen", defaultSize = 6f, minSize = 2f, maxSize = 24f),
    MARKER("Marker", defaultSize = 12f, minSize = 4f, maxSize = 36f),
    HIGHLIGHTER("Highlighter", defaultSize = 26f, minSize = 12f, maxSize = 52f),
    ERASER("Eraser", defaultSize = 44f, minSize = 18f, maxSize = 84f)
}

val InkColorPalette = listOf(
    Color(0xFF111827), // Obsidian Black
    Color(0xFFFFFFFF), // Chalk White (for dark paper)
    Color(0xFF2563EB), // Royal Blue
    Color(0xFFDC2626), // Crimson
    Color(0xFF059669), // Forest Green
    Color(0xFFD97706), // Amber
    Color(0xFFFACC15)  // Yellow (highlighter)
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
    val activeTool: DrawingTool = DrawingTool.PEN,
    val selectedColor: Color = InkColorPalette.first(),
    val toolSizes: Map<DrawingTool, Float> = DrawingTool.entries.associateWith { it.defaultSize },
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
) {
    val activeSize: Float get() = toolSizes[activeTool] ?: activeTool.defaultSize
    val isEraserMode: Boolean get() = activeTool == DrawingTool.ERASER
    val isInEditor: Boolean get() = activeNoteId != null

    val filteredNotes: List<NoteSummary>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return notes
            return notes.filter {
                it.title.lowercase().contains(q) || it.bodyText.lowercase().contains(q)
            }
        }
}

private const val HIGHLIGHTER_ALPHA = 0.35f
private const val MAX_HISTORY_SIZE = 50
private const val TEXT_SAVE_DEBOUNCE_MS = 350L

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NotesRepository(application)

    private val _uiState = MutableStateFlow(NotesUiState())
    val uiState: StateFlow<NotesUiState> = _uiState.asStateFlow()

    private val _currentBrush = MutableStateFlow(
        buildBrush(DrawingTool.PEN, InkColorPalette.first(), DrawingTool.PEN.defaultSize)
    )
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
                selectedColor = InkColorPalette.first()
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
            val defaultInk = if (doc.pageColor.isDark) Color.White else InkColorPalette.first()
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
                    selectedColor = defaultInk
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
                isSaving = false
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
            it.copy(activeNoteId = null, strokes = emptyList(), activeChecklist = emptyList(), isSaving = false)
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
            state.copy(editorMode = mode, activeChecklist = updatedChecklist)
        }
    }

    fun setPageTemplate(template: PageTemplate) {
        _uiState.update { it.copy(activePageTemplate = template, activeUpdatedAt = System.currentTimeMillis()) }
        persistActiveNoteNow()
    }

    fun setPageColor(pageColor: PageColor) {
        _uiState.update { state ->
            // Automatically swap black <-> white ink so strokes remain readable on dark/light paper
            val nextInk = when {
                pageColor.isDark && state.selectedColor == Color(0xFF111827) -> Color.White
                !pageColor.isDark && state.selectedColor == Color.White -> Color(0xFF111827)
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

    fun selectTool(tool: DrawingTool) {
        _uiState.update { state ->
            val defaultInk = if (state.activePageColor.isDark) Color.White else Color(0xFF111827)
            val color = if (tool == DrawingTool.HIGHLIGHTER && (state.selectedColor == Color(0xFF111827) || state.selectedColor == Color.White)) {
                InkColorPalette.last()
            } else if (tool != DrawingTool.HIGHLIGHTER && tool != DrawingTool.ERASER && state.selectedColor == InkColorPalette.last()) {
                defaultInk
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
        persistActiveNoteNow()
    }

    fun undo() {
        if (historyIndex <= 0) return
        historyIndex--
        val snapshot = history[historyIndex]
        _uiState.update {
            it.copy(
                strokes = snapshot,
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
        persistActiveNoteNow()
    }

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
        val padding = _uiState.value.activeSize / 2f
        val eraserShape = MutableParallelogram().populateFromSegmentAndPadding(segment, padding)

        val remaining = currentStrokes.filterNot { stroke ->
            stroke.shape.intersects(eraserShape, AffineTransform.IDENTITY)
        }
        if (remaining.size != currentStrokes.size) {
            commitStrokes(remaining)
        }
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
