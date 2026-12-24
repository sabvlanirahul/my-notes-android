package com.mynotes.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.ink.brush.Brush
import androidx.ink.brush.compose.copyWithComposeColor
import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.geometry.MutableParallelogram
import androidx.ink.geometry.MutableSegment
import androidx.ink.geometry.MutableVec
import androidx.ink.strokes.Stroke
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mynotes.app.data.AttachmentType
import com.mynotes.app.data.CanvasMode
import com.mynotes.app.data.ChecklistItem
import com.mynotes.app.data.DocumentImporter
import com.mynotes.app.data.EditorMode
import com.mynotes.app.data.ImportedDocumentResult
import com.mynotes.app.data.NoteDocument
import com.mynotes.app.data.NoteExporter
import com.mynotes.app.data.NoteSummary
import com.mynotes.app.data.NotesRepository
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate
import com.mynotes.app.data.PdfViewMode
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

enum class PenCategory(val label: String) {
    PENS("Pens"),
    PENCILS("Pencils & Art")
}

enum class PenStyle(
    val label: String,
    val subtitle: String,
    val category: PenCategory,
    val defaultThickness: Int,
    val defaultOpacity: Int,
    val defaultColor: Color,
    val defaultTexture: StrokeTexture
) {
    // Pen section (7 tools) — Fountain Pen is default!
    FOUNTAIN("Fountain", "Pressure & speed taper", PenCategory.PENS, 22, 100, Color(0xFF132B3A), StrokeTexture.SOLID),
    CALLIGRAPHY("Calligraphy", "Flat 42° chisel", PenCategory.PENS, 26, 100, Color(0xFF132B3A), StrokeTexture.SOLID),
    BALLPOINT("Ballpoint", "Even width, rounded ends", PenCategory.PENS, 18, 100, Color(0xFF1D4ED8), StrokeTexture.SOLID),
    GEL("Gel Pen", "Silky rich ink", PenCategory.PENS, 22, 100, Color(0xFF2563EB), StrokeTexture.SOLID),
    FINELINER("Fineliner", "Ultra-fine tech tip", PenCategory.PENS, 14, 100, Color(0xFF334155), StrokeTexture.SOLID),
    MARKER("Marker", "Broad felt chisel", PenCategory.PENS, 36, 95, Color(0xFF0EA5E9), StrokeTexture.SOLID),
    DASHED("Dashed", "Diagram dashed line", PenCategory.PENS, 20, 100, Color(0xFF7C3AED), StrokeTexture.SOLID),

    // Pencil & Art section (8 tools)
    PENCIL("Pencil", "Lighter graphite tooth", PenCategory.PENCILS, 28, 76, Color(0xFF334155), StrokeTexture.SOFT),
    PASTEL("Soft Pastel", "Feathered chalk mist", PenCategory.PENCILS, 46, 86, Color(0xFF9333EA), StrokeTexture.SOFT),
    SKETCH_PENCIL("2B Sketch", "Wide shading lead", PenCategory.PENCILS, 38, 70, Color(0xFF475569), StrokeTexture.SOFT),
    CRAYON("Crayon", "Heavy wax grain", PenCategory.PENCILS, 44, 86, Color(0xFFEA580C), StrokeTexture.SOFT),
    CHARCOAL("Charcoal", "Smudged dusty stick", PenCategory.PENCILS, 48, 72, Color(0xFF1F2937), StrokeTexture.SOFT),
    BRUSH("Brush", "Expressive bristle", PenCategory.PENCILS, 42, 84, Color(0xFF34C77B), StrokeTexture.SOFT),
    WATERCOLOR("Watercolor", "Soft wet-edge wash", PenCategory.PENCILS, 54, 68, Color(0xFF06B6D4), StrokeTexture.SOFT),
    NEON("Neon Glow", "Two-coat glow aura", PenCategory.PENCILS, 34, 100, Color(0xFFEC4899), StrokeTexture.SOLID)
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

val DefaultQuickColors = listOf(
    Color(0xFF132B3A),
    Color(0xFF2563EB),
    Color(0xFFEF4444)
)

val PenPalettePages: List<List<Color>> = listOf(
    listOf(
        Color(0xFFEF4444),
        Color(0xFFFBBF24),
        Color(0xFFFEEF24),
        Color(0xFF2DD4BF),
        Color(0xFF38BDF8),
        Color(0xFF2563EB),
        Color(0xFF9333EA),
        Color(0xFF1E1E1E)
    ),
    listOf(
        Color(0xFFFDA4AF),
        Color(0xFFFDBA74),
        Color(0xFFFDE68A),
        Color(0xFF99F6E4),
        Color(0xFFBAE6FD),
        Color(0xFFC7D2FE),
        Color(0xFFE9D5FF),
        Color(0xFF94A3B8)
    ),
    listOf(
        Color(0xFF991B1B),
        Color(0xFF9A3412),
        Color(0xFF854D0E),
        Color(0xFF115E59),
        Color(0xFF1E3A8A),
        Color(0xFF3730A3),
        Color(0xFF581C87),
        Color(0xFFFFFFFF)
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
    val activeCanvasMode: CanvasMode = CanvasMode.PAGED,
    val activeNotePageCount: Int = 1,
    val activeChecklist: List<ChecklistItem> = emptyList(),
    val activeIsPinned: Boolean = false,
    val activeCreatedAt: Long = 0L,
    val activeUpdatedAt: Long = 0L,
    val editorMode: EditorMode = EditorMode.DRAW,
    val isSaving: Boolean = false,
    val strokes: List<Stroke> = emptyList(),
    val strokeVersionToken: Int = 0,
    val isPenTestNote: Boolean = false,

    // Imported PDF / Image / Document state
    val activeAttachmentType: AttachmentType = AttachmentType.NONE,
    val activeAttachmentFileName: String? = null,
    val activeAttachmentPageCount: Int = 0,
    val activePdfAspectRatios: List<Float> = emptyList(),
    val activePdfViewMode: PdfViewMode = PdfViewMode.VERTICAL,
    val isSmoothPdfScroll: Boolean = true,
    val activePageIndex: Int = 0,
    val activePageBitmap: Bitmap? = null,
    val jumpToPageRequest: Pair<Int, Long>? = null,
    val isImporting: Boolean = false,
    val importError: String? = null,

    // Zoom, Pan, Samsung Notes Input, Palm Rejection, Export state
    val canvasZoom: Float = 1f,
    val canvasPan: Offset = Offset.Zero,
    val isPenWriting: Boolean = false,
    val fingerDrawingEnabled: Boolean = false,
    val keepScreenOn: Boolean = false,
    val isExporting: Boolean = false,
    val exportMessage: String? = null,
    val showJumpToPageDialog: Boolean = false,
    val showNoteInfoDialog: Boolean = false,

    // Top toolbar & floating pen popover state — Fountain Pen default!
    val activeTool: DrawingTool = DrawingTool.PEN,
    val activePenStyle: PenStyle = PenStyle.FOUNTAIN,
    val selectedColor: Color = Color(0xFF132B3A),
    val highlighterColor: Color = Color(0xFFFACC15),
    val penThickness: Int = PenStyle.FOUNTAIN.defaultThickness,
    val penOpacity: Int = PenStyle.FOUNTAIN.defaultOpacity,
    val highlighterThickness: Int = 55,
    val highlighterOpacity: Int = 35,
    val eraserThickness: Int = 44,
    val strokeTexture: StrokeTexture = StrokeTexture.SOLID,
    val quickColors: List<Color> = DefaultQuickColors,
    val favoritePens: List<FavoritePenPreset> = emptyList(),
    val activePalettePage: Int = 0,
    val isPenPopoverVisible: Boolean = false,
    val isFullscreen: Boolean = false,
    val isReadOnly: Boolean = false,
    val isCanvasLocked: Boolean = false,
    val showCustomColorPicker: Boolean = false,

    // Lasso selection state (page-scoped)
    val lassoPath: List<Offset> = emptyList(),
    val lassoPageIndex: Int = 0,
    val selectedStrokeIndices: Set<Int> = emptySet(),
    val selectedPageIndex: Int = 0,

    val canUndo: Boolean = false,
    val canRedo: Boolean = false
) {
    val isZoomed: Boolean get() = canvasZoom > 1.02f || canvasZoom < 0.98f
    val zoomPercent: Int get() = (canvasZoom * 100f).toInt()
    val isEraserMode: Boolean get() = activeTool == DrawingTool.ERASER
    val isLassoMode: Boolean get() = activeTool == DrawingTool.LASSO
    val isInEditor: Boolean get() = activeNoteId != null
    val hasSelection: Boolean get() = selectedStrokeIndices.isNotEmpty()
    val isMultiPagePdf: Boolean
        get() = activeAttachmentType == AttachmentType.PDF && activeAttachmentPageCount > 1
    val isInfiniteCanvas: Boolean
        get() = activeAttachmentType == AttachmentType.NONE && activeCanvasMode == CanvasMode.INFINITE
    val effectivePageCount: Int
        get() = when {
            activeAttachmentType == AttachmentType.PDF && activeAttachmentPageCount > 0 -> activeAttachmentPageCount
            activeAttachmentType == AttachmentType.IMAGE -> 1
            activeCanvasMode == CanvasMode.INFINITE -> 1
            else -> activeNotePageCount.coerceAtLeast(1)
        }
    val minZoom: Float get() = if (isInfiniteCanvas) 0.25f else 1f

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

private data class PageHistory(
    val snapshots: MutableList<List<Stroke>>,
    var index: Int
)

private const val MAX_HISTORY_SIZE = 50
private const val TEXT_SAVE_DEBOUNCE_MS = 350L
const val PEN_TEST_NOTE_TITLE = "Pen Style Test Page"

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val importer = DocumentImporter(application)
    private val repository = NotesRepository(application, importer)
    val textureStore = CustomBrushTextureStore()
    private val exporter = NoteExporter(application, importer, textureStore)

    private val _uiState = MutableStateFlow(NotesUiState())
    val uiState: StateFlow<NotesUiState> = _uiState.asStateFlow()

    private val _currentBrush = MutableStateFlow(buildBrushFromState(_uiState.value))
    val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()

    private val pageStrokesMap = mutableMapOf<Int, List<Stroke>>()
    private val pageHistories = mutableMapOf<Int, PageHistory>()
    private var previousErasePoint: MutableVec? = null
    private var previousErasePageIndex: Int = -1
    private var lastEditedPageIndex: Int = 0
    private var debouncedSaveJob: Job? = null
    private var quietSaveJob: Job? = null
    private var isNewUnsavedNote = false

    init {
        refreshNotesList()
    }

    override fun onCleared() {
        importer.closeActiveRenderer()
        super.onCleared()
    }

    fun getCurrentBrush(): Brush = _currentBrush.value

    fun dismissImportError() {
        _uiState.update { it.copy(importError = null) }
    }

    fun refreshNotesList() {
        viewModelScope.launch {
            val list = repository.listNotes()
            _uiState.update { it.copy(notes = list, isLoadingList = false) }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun importDocument(uri: Uri, intoCurrentNote: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, importError = null) }
            val existingId = if (intoCurrentNote) _uiState.value.activeNoteId else null
            val targetNoteId = existingId ?: UUID.randomUUID().toString()
            val now = System.currentTimeMillis()

            when (val result = importer.importFromUri(targetNoteId, uri)) {
                is ImportedDocumentResult.Pdf -> {
                    val ratios = importer.getPdfPageAspectRatios(result.storedFileName)
                    if (existingId != null) {
                        val oldFile = _uiState.value.activeAttachmentFileName
                        if (oldFile != null && oldFile != result.storedFileName) importer.deleteFile(oldFile)
                        _uiState.update { state ->
                            state.copy(
                                activeTitle = state.activeTitle.ifBlank { result.displayName },
                                activeAttachmentType = AttachmentType.PDF,
                                activeAttachmentFileName = result.storedFileName,
                                activeAttachmentPageCount = result.pageCount,
                                activePdfAspectRatios = ratios,
                                activePdfViewMode = PdfViewMode.VERTICAL,
                                activeCanvasMode = CanvasMode.PAGED,
                                activePageIndex = 0,
                                canvasZoom = 1f,
                                canvasPan = Offset.Zero,
                                activePageColor = PageColor.WHITE,
                                activePageTemplate = PageTemplate.PLAIN,
                                editorMode = EditorMode.DRAW,
                                isImporting = false,
                                isPenTestNote = false,
                                strokes = pageStrokesMap[0].orEmpty(),
                                strokeVersionToken = state.strokeVersionToken + 1,
                                activeUpdatedAt = now
                            )
                        }
                    } else {
                        isNewUnsavedNote = false
                        pageStrokesMap.clear()
                        pageHistories.clear()
                        lastEditedPageIndex = 0
                        ensurePageHistory(0, emptyList())
                        _uiState.update {
                            it.copy(
                                activeNoteId = targetNoteId,
                                activeTitle = result.displayName,
                                activeBodyText = "",
                                activePageTemplate = PageTemplate.PLAIN,
                                activePageColor = PageColor.WHITE,
                                activeCanvasMode = CanvasMode.PAGED,
                                activeNotePageCount = 1,
                                activeChecklist = emptyList(),
                                activeAttachmentType = AttachmentType.PDF,
                                activeAttachmentFileName = result.storedFileName,
                                activeAttachmentPageCount = result.pageCount,
                                activePdfAspectRatios = ratios,
                                activePdfViewMode = PdfViewMode.VERTICAL,
                                activePageIndex = 0,
                                activePageBitmap = null,
                                canvasZoom = 1f,
                                canvasPan = Offset.Zero,
                                activeIsPinned = false,
                                activeCreatedAt = now,
                                activeUpdatedAt = now,
                                editorMode = EditorMode.DRAW,
                                isImporting = false,
                                isPenTestNote = false,
                                strokes = emptyList(),
                                strokeVersionToken = it.strokeVersionToken + 1,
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
                    }
                    syncUndoRedoFlags()
                    persistActiveNoteNow()
                }

                is ImportedDocumentResult.ImageDoc -> {
                    if (existingId != null) {
                        val oldFile = _uiState.value.activeAttachmentFileName
                        if (oldFile != null && oldFile != result.storedFileName) importer.deleteFile(oldFile)
                        _uiState.update { state ->
                            state.copy(
                                activeTitle = state.activeTitle.ifBlank { result.displayName },
                                activeAttachmentType = AttachmentType.IMAGE,
                                activeAttachmentFileName = result.storedFileName,
                                activeAttachmentPageCount = 1,
                                activeCanvasMode = CanvasMode.PAGED,
                                activeNotePageCount = 1,
                                activePageIndex = 0,
                                activePageColor = PageColor.WHITE,
                                activePageTemplate = PageTemplate.PLAIN,
                                editorMode = EditorMode.DRAW,
                                isImporting = false,
                                isPenTestNote = false,
                                canvasZoom = 1f,
                                canvasPan = Offset.Zero,
                                activeUpdatedAt = now
                            )
                        }
                    } else {
                        isNewUnsavedNote = false
                        pageStrokesMap.clear()
                        pageHistories.clear()
                        lastEditedPageIndex = 0
                        ensurePageHistory(0, emptyList())
                        _uiState.update {
                            it.copy(
                                activeNoteId = targetNoteId,
                                activeTitle = result.displayName,
                                activeBodyText = "",
                                activePageTemplate = PageTemplate.PLAIN,
                                activePageColor = PageColor.WHITE,
                                activeCanvasMode = CanvasMode.PAGED,
                                activeNotePageCount = 1,
                                activeChecklist = emptyList(),
                                activeAttachmentType = AttachmentType.IMAGE,
                                activeAttachmentFileName = result.storedFileName,
                                activeAttachmentPageCount = 1,
                                activePageIndex = 0,
                                activePageBitmap = null,
                                canvasZoom = 1f,
                                canvasPan = Offset.Zero,
                                activeIsPinned = false,
                                activeCreatedAt = now,
                                activeUpdatedAt = now,
                                editorMode = EditorMode.DRAW,
                                isImporting = false,
                                isPenTestNote = false,
                                strokes = emptyList(),
                                strokeVersionToken = it.strokeVersionToken + 1,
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
                    }
                    syncUndoRedoFlags()
                    loadActiveImageBitmap(result.storedFileName)
                    persistActiveNoteNow()
                }

                is ImportedDocumentResult.TextDoc -> {
                    if (existingId != null) {
                        _uiState.update { state ->
                            val combined = if (state.activeBodyText.isBlank()) {
                                result.text
                            } else {
                                "${state.activeBodyText.trimEnd()}\n\n${result.text}"
                            }
                            state.copy(
                                activeTitle = state.activeTitle.ifBlank { result.displayName },
                                activeBodyText = combined,
                                editorMode = EditorMode.TEXT,
                                isImporting = false,
                                isPenTestNote = false,
                                activeUpdatedAt = now
                            )
                        }
                    } else {
                        isNewUnsavedNote = false
                        pageStrokesMap.clear()
                        pageHistories.clear()
                        lastEditedPageIndex = 0
                        ensurePageHistory(0, emptyList())
                        _uiState.update {
                            it.copy(
                                activeNoteId = targetNoteId,
                                activeTitle = result.displayName,
                                activeBodyText = result.text,
                                activePageTemplate = PageTemplate.LINED,
                                activePageColor = PageColor.WHITE,
                                activeCanvasMode = CanvasMode.PAGED,
                                activeNotePageCount = 1,
                                activeChecklist = emptyList(),
                                activeAttachmentType = AttachmentType.NONE,
                                activeAttachmentFileName = null,
                                activeAttachmentPageCount = 0,
                                activePageIndex = 0,
                                activePageBitmap = null,
                                activeIsPinned = false,
                                activeCreatedAt = now,
                                activeUpdatedAt = now,
                                editorMode = EditorMode.TEXT,
                                isImporting = false,
                                isPenTestNote = false,
                                strokes = emptyList(),
                                canUndo = false,
                                canRedo = false,
                                isPenPopoverVisible = false,
                                isReadOnly = false,
                                isCanvasLocked = false,
                                isFullscreen = false,
                                lassoPath = emptyList(),
                                selectedStrokeIndices = emptySet()
                            )
                        }
                    }
                    persistActiveNoteNow()
                }

                is ImportedDocumentResult.Failure -> {
                    _uiState.update { it.copy(isImporting = false, importError = result.reason) }
                }
            }
        }
    }

    /** Creates or opens a 2-page Pen Style Test Page filled with real Jetpack Ink strokes. */
    fun createPenTestPage() {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val testStrokes = NoteBrushes.buildPenTestPageStrokes(1080f)
        isNewUnsavedNote = false
        pageStrokesMap.clear()
        pageHistories.clear()
        testStrokes.forEach { (pIdx, list) ->
            pageStrokesMap[pIdx] = list
            ensurePageHistory(pIdx, list)
        }
        lastEditedPageIndex = 0
        _uiState.update {
            it.copy(
                activeNoteId = id,
                activeTitle = PEN_TEST_NOTE_TITLE,
                activeBodyText = "",
                activePageTemplate = PageTemplate.LINED,
                activePageColor = PageColor.WHITE,
                activeCanvasMode = CanvasMode.PAGED,
                activeNotePageCount = 2,
                activeChecklist = emptyList(),
                activeAttachmentType = AttachmentType.NONE,
                activeAttachmentFileName = null,
                activeAttachmentPageCount = 0,
                activePdfAspectRatios = emptyList(),
                activePageIndex = 0,
                activePageBitmap = null,
                canvasZoom = 1f,
                canvasPan = Offset.Zero,
                activeIsPinned = false,
                activeCreatedAt = now,
                activeUpdatedAt = now,
                editorMode = EditorMode.DRAW,
                isSaving = false,
                isPenTestNote = true,
                strokes = pageStrokesMap[0].orEmpty(),
                strokeVersionToken = it.strokeVersionToken + 1,
                canUndo = false,
                canRedo = false,
                activeTool = DrawingTool.PEN,
                activePenStyle = PenStyle.FOUNTAIN,
                selectedColor = PenStyle.FOUNTAIN.defaultColor,
                penThickness = PenStyle.FOUNTAIN.defaultThickness,
                penOpacity = PenStyle.FOUNTAIN.defaultOpacity,
                strokeTexture = PenStyle.FOUNTAIN.defaultTexture,
                isPenPopoverVisible = false,
                isReadOnly = false,
                isCanvasLocked = false,
                isFullscreen = false,
                lassoPath = emptyList(),
                selectedStrokeIndices = emptySet()
            )
        }
        refreshBrush()
        persistActiveNoteNow()
    }

    fun goToPage(newIndex: Int) {
        val state = _uiState.value
        val maxIdx = (state.effectivePageCount - 1).coerceAtLeast(0)
        val clamped = newIndex.coerceIn(0, maxIdx)
        lastEditedPageIndex = clamped
        _uiState.update {
            it.copy(
                activePageIndex = clamped,
                strokes = pageStrokesMap[clamped].orEmpty(),
                jumpToPageRequest = clamped to System.currentTimeMillis(),
                selectedStrokeIndices = emptySet(),
                lassoPath = emptyList(),
                isPenPopoverVisible = false
            )
        }
        syncUndoRedoFlags()
        scheduleQuietStrokeSave()
    }

    fun setPdfViewMode(mode: PdfViewMode) {
        _uiState.update {
            it.copy(
                activePdfViewMode = mode,
                canvasZoom = 1f,
                canvasPan = Offset.Zero,
                isPenPopoverVisible = false,
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
        persistActiveNoteNow()
    }

    fun setCanvasMode(mode: CanvasMode) {
        _uiState.update { state ->
            state.copy(
                activeCanvasMode = mode,
                canvasZoom = 1f,
                canvasPan = Offset.Zero,
                activePageIndex = if (mode == CanvasMode.INFINITE) 0 else state.activePageIndex,
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
        persistActiveNoteNow()
    }

    fun setCanvasTransform(zoom: Float, pan: Offset) {
        val state = _uiState.value
        val clampedZ = zoom.coerceIn(state.minZoom, 5f)
        _uiState.update {
            it.copy(
                canvasZoom = clampedZ,
                canvasPan = if (!state.isInfiniteCanvas && clampedZ <= 1.01f && !state.isMultiPagePdf && state.activeNotePageCount <= 1) {
                    Offset.Zero
                } else {
                    pan
                }
            )
        }
    }

    fun zoomIn() {
        val state = _uiState.value
        val next = (state.canvasZoom + 0.5f).coerceAtMost(5f)
        setCanvasTransform(next, state.canvasPan)
    }

    fun zoomOut() {
        val state = _uiState.value
        val next = (state.canvasZoom - 0.5f).coerceAtLeast(state.minZoom)
        setCanvasTransform(next, if (!state.isInfiniteCanvas && next <= 1.01f) Offset(0f, state.canvasPan.y) else state.canvasPan)
    }

    fun resetZoom() {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                canvasZoom = 1f,
                canvasPan = if (state.isInfiniteCanvas) Offset.Zero else Offset(0f, state.canvasPan.y)
            )
        }
    }

    fun recenterInfiniteCanvas() {
        _uiState.update { it.copy(canvasZoom = 1f, canvasPan = Offset.Zero) }
    }

    fun setPenWriting(writing: Boolean) {
        if (_uiState.value.isPenWriting != writing) {
            _uiState.update { it.copy(isPenWriting = writing) }
        }
    }

    fun toggleFingerDrawing() {
        _uiState.update { it.copy(fingerDrawingEnabled = !it.fingerDrawingEnabled) }
    }

    fun toggleSmoothPdfScroll() {
        _uiState.update { it.copy(isSmoothPdfScroll = !it.isSmoothPdfScroll) }
    }

    fun toggleKeepScreenOn() {
        _uiState.update { it.copy(keepScreenOn = !it.keepScreenOn) }
    }

    fun setShowJumpToPageDialog(show: Boolean) {
        _uiState.update { it.copy(showJumpToPageDialog = show) }
    }

    fun setShowNoteInfoDialog(show: Boolean) {
        _uiState.update { it.copy(showNoteInfoDialog = show) }
    }

    fun dismissExportMessage() {
        _uiState.update { it.copy(exportMessage = null) }
    }

    fun jumpToPage(oneBasedPage: Int) {
        val state = _uiState.value
        val maxIdx = (state.effectivePageCount - 1).coerceAtLeast(0)
        val target = (oneBasedPage - 1).coerceIn(0, maxIdx)
        lastEditedPageIndex = target
        _uiState.update {
            it.copy(
                activePageIndex = target,
                strokes = pageStrokesMap[target].orEmpty(),
                showJumpToPageDialog = false,
                jumpToPageRequest = target to System.currentTimeMillis()
            )
        }
        syncUndoRedoFlags()
        scheduleQuietStrokeSave()
    }

    fun onVisiblePageChanged(pageIndex: Int) {
        val state = _uiState.value
        val clamped = pageIndex.coerceIn(0, (state.effectivePageCount - 1).coerceAtLeast(0))
        if (clamped == state.activePageIndex) return
        _uiState.update { it.copy(activePageIndex = clamped, strokes = pageStrokesMap[clamped].orEmpty()) }
        if (state.isMultiPagePdf) {
            scheduleQuietStrokeSave()
        }
    }

    fun duplicateActiveNote() {
        val doc = currentDocumentSnapshot() ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val newId = UUID.randomUUID().toString()
            val copiedFile = if (doc.attachmentFileName != null) {
                importer.duplicateFile(doc.attachmentFileName, newId)
            } else null
            val copyTitle = if (doc.title.isBlank()) "Copy of note" else "${doc.title} (Copy)"
            val copyDoc = doc.copy(
                id = newId,
                title = copyTitle,
                attachmentFileName = copiedFile,
                isPinned = false,
                createdAt = now,
                updatedAt = now
            )
            repository.saveNote(copyDoc)
            val list = repository.listNotes()
            _uiState.update { it.copy(notes = list, exportMessage = "Duplicated as \"$copyTitle\"") }
        }
    }

    fun exportCurrentPagePng(viewportWidthPx: Int = 1080, viewportHeightPx: Int = 1920) {
        val doc = currentDocumentSnapshot() ?: return
        val pageIdx = _uiState.value.activePageIndex
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportMessage = null) }
            runCatching {
                val file = exporter.exportCurrentPageAsPng(doc, pageIdx, viewportWidthPx, viewportHeightPx)
                exporter.shareFile(file, "image/png", "Share note page as PNG")
            }.onFailure { err ->
                _uiState.update { it.copy(exportMessage = "Export failed: ${err.message}") }
            }
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    fun exportNotePdf(viewportWidthPx: Int = 1080, viewportHeightPx: Int = 1600) {
        val doc = currentDocumentSnapshot() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportMessage = null) }
            runCatching {
                val file = exporter.exportNoteAsPdf(doc, viewportWidthPx, viewportHeightPx)
                exporter.shareFile(file, "application/pdf", "Share note as PDF")
            }.onFailure { err ->
                _uiState.update { it.copy(exportMessage = "PDF export failed: ${err.message}") }
            }
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    fun strokesForPage(pageIndex: Int): List<Stroke> = pageStrokesMap[pageIndex].orEmpty()

    fun getCachedPdfPageBitmap(pageIndex: Int, preferredWidthPx: Int = 1440): Bitmap? {
        val fileName = _uiState.value.activeAttachmentFileName ?: return null
        return importer.getCachedPdfPageBitmap(fileName, pageIndex, preferredWidthPx)
    }

    suspend fun renderPdfPageBitmap(pageIndex: Int, targetWidthPx: Int = 1440): Bitmap? {
        val fileName = _uiState.value.activeAttachmentFileName ?: return null
        return importer.renderPdfPage(fileName, pageIndex, targetWidthPx)
    }

    private fun loadActiveImageBitmap(fileName: String?) {
        if (fileName == null) {
            _uiState.update { it.copy(activePageBitmap = null) }
            return
        }
        viewModelScope.launch {
            val bmp = importer.loadImageBitmap(fileName)
            if (_uiState.value.activeAttachmentFileName == fileName) {
                _uiState.update { it.copy(activePageBitmap = bmp) }
            }
        }
    }

    fun createNewNote(initialMode: EditorMode = EditorMode.DRAW, canvasMode: CanvasMode = CanvasMode.PAGED) {
        val now = System.currentTimeMillis()
        val draft = NoteDocument(createdAt = now, updatedAt = now, canvasMode = canvasMode)
        isNewUnsavedNote = true
        pageStrokesMap.clear()
        pageHistories.clear()
        lastEditedPageIndex = 0
        ensurePageHistory(0, emptyList())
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
                activeCanvasMode = canvasMode,
                activeNotePageCount = 1,
                activeChecklist = initialChecklist,
                activeAttachmentType = AttachmentType.NONE,
                activeAttachmentFileName = null,
                activeAttachmentPageCount = 0,
                activePdfAspectRatios = emptyList(),
                activePdfViewMode = PdfViewMode.VERTICAL,
                activePageIndex = 0,
                activePageBitmap = null,
                canvasZoom = 1f,
                canvasPan = Offset.Zero,
                activeIsPinned = false,
                activeCreatedAt = now,
                activeUpdatedAt = now,
                editorMode = initialMode,
                isSaving = false,
                isPenTestNote = false,
                strokes = emptyList(),
                strokeVersionToken = it.strokeVersionToken + 1,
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
            pageStrokesMap.clear()
            pageStrokesMap.putAll(doc.pageStrokes)
            pageHistories.clear()
            val maxPage = (doc.effectivePageCount - 1).coerceAtLeast(0)
            val resumePage = doc.lastPageIndex.coerceIn(0, maxPage)
            lastEditedPageIndex = resumePage
            val startStrokes = pageStrokesMap[resumePage].orEmpty()
            ensurePageHistory(resumePage, startStrokes)

            val initialMode = when {
                doc.attachmentType != AttachmentType.NONE -> EditorMode.DRAW
                doc.totalStrokeCount > 0 -> EditorMode.DRAW
                doc.checklist.isNotEmpty() -> EditorMode.CHECKLIST
                doc.bodyText.isNotBlank() -> EditorMode.TEXT
                else -> EditorMode.DRAW
            }
            val ratios = if (doc.attachmentType == AttachmentType.PDF && doc.attachmentFileName != null) {
                importer.getPdfPageAspectRatios(doc.attachmentFileName)
            } else {
                emptyList()
            }
            _uiState.update {
                it.copy(
                    activeNoteId = doc.id,
                    activeTitle = doc.title,
                    activeBodyText = doc.bodyText,
                    activePageTemplate = doc.pageTemplate,
                    activePageColor = doc.pageColor,
                    activeCanvasMode = doc.canvasMode,
                    activeNotePageCount = doc.effectivePageCount,
                    activeChecklist = doc.checklist,
                    activeAttachmentType = doc.attachmentType,
                    activeAttachmentFileName = doc.attachmentFileName,
                    activeAttachmentPageCount = doc.attachmentPageCount,
                    activePdfAspectRatios = ratios,
                    activePdfViewMode = doc.pdfViewMode,
                    activePageIndex = resumePage,
                    activePageBitmap = null,
                    canvasZoom = 1f,
                    canvasPan = Offset.Zero,
                    activeIsPinned = doc.isPinned,
                    activeCreatedAt = doc.createdAt,
                    activeUpdatedAt = doc.updatedAt,
                    editorMode = initialMode,
                    isSaving = false,
                    isPenTestNote = doc.title == PEN_TEST_NOTE_TITLE,
                    strokes = startStrokes,
                    strokeVersionToken = it.strokeVersionToken + 1,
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
            if (doc.attachmentType == AttachmentType.IMAGE) {
                loadActiveImageBitmap(doc.attachmentFileName)
            }
        }
    }

    fun closeEditorAndSave() {
        debouncedSaveJob?.cancel()
        quietSaveJob?.cancel()
        val state = _uiState.value
        val noteId = state.activeNoteId ?: return
        val doc = currentDocumentSnapshot()
        val isEmpty = doc != null && doc.isEffectivelyEmpty

        importer.closeActiveRenderer()

        _uiState.update {
            it.copy(
                activeNoteId = null,
                strokes = emptyList(),
                activeChecklist = emptyList(),
                activePageBitmap = null,
                activeAttachmentType = AttachmentType.NONE,
                activeAttachmentFileName = null,
                activeAttachmentPageCount = 0,
                isPenWriting = false,
                isPenTestNote = false,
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
        quietSaveJob?.cancel()
        val noteId = _uiState.value.activeNoteId ?: return
        importer.closeActiveRenderer()
        _uiState.update {
            it.copy(
                activeNoteId = null,
                strokes = emptyList(),
                activeChecklist = emptyList(),
                activePageBitmap = null,
                activeAttachmentType = AttachmentType.NONE,
                activeAttachmentFileName = null,
                isPenWriting = false,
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
        if (_uiState.value.hasSelection) {
            recolorSelectedStrokes(color)
            return
        }
        _uiState.update { state ->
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
        refreshBrush()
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
                pageColor.isDark && (state.selectedColor == Color(0xFF1E1E1E) || state.selectedColor == Color(0xFF132B3A)) -> Color.White
                !pageColor.isDark && state.selectedColor == Color.White -> Color(0xFF132B3A)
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

    fun onStrokesFinishedOnPage(pageIndex: Int, finishedStrokes: List<Stroke>) {
        if (finishedStrokes.isEmpty()) return
        val state = _uiState.value
        val existing = pageStrokesMap[pageIndex].orEmpty()
        val hist = ensurePageHistory(pageIndex, existing)
        val current = hist.snapshots.getOrElse(hist.index) { existing }
        lastEditedPageIndex = pageIndex
        commitStrokesOnPage(pageIndex, current + finishedStrokes)

        // Stacked notes auto-append a fresh blank page whenever the user writes on the last page!
        if (state.activeAttachmentType == AttachmentType.NONE &&
            state.activeCanvasMode == CanvasMode.PAGED &&
            pageIndex >= state.activeNotePageCount - 1
        ) {
            _uiState.update { it.copy(activeNotePageCount = pageIndex + 2) }
        }
        scheduleQuietStrokeSave()
    }

    fun undo() {
        val pageIdx = lastEditedPageIndex
        val hist = pageHistories[pageIdx] ?: return
        if (hist.index <= 0) return
        hist.index--
        val snapshot = hist.snapshots[hist.index]
        pageStrokesMap[pageIdx] = snapshot
        _uiState.update {
            it.copy(
                strokes = if (it.activePageIndex == pageIdx) snapshot else it.strokes,
                strokeVersionToken = it.strokeVersionToken + 1,
                selectedStrokeIndices = emptySet(),
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
        syncUndoRedoFlags()
        scheduleQuietStrokeSave()
    }

    fun redo() {
        val pageIdx = lastEditedPageIndex
        val hist = pageHistories[pageIdx] ?: return
        if (hist.index >= hist.snapshots.size - 1) return
        hist.index++
        val snapshot = hist.snapshots[hist.index]
        pageStrokesMap[pageIdx] = snapshot
        _uiState.update {
            it.copy(
                strokes = if (it.activePageIndex == pageIdx) snapshot else it.strokes,
                strokeVersionToken = it.strokeVersionToken + 1,
                selectedStrokeIndices = emptySet(),
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
        syncUndoRedoFlags()
        scheduleQuietStrokeSave()
    }

    fun clearAllStrokes() {
        val pageIdx = _uiState.value.activePageIndex
        if (pageStrokesMap[pageIdx].orEmpty().isEmpty()) return
        lastEditedPageIndex = pageIdx
        commitStrokesOnPage(pageIdx, emptyList())
        _uiState.update { it.copy(selectedStrokeIndices = emptySet(), isPenPopoverVisible = false) }
        scheduleQuietStrokeSave()
    }

    fun startEraseOnPage(pageIndex: Int) {
        previousErasePoint = null
        previousErasePageIndex = pageIndex
    }

    fun endErase() {
        previousErasePoint = null
        previousErasePageIndex = -1
        scheduleQuietStrokeSave()
    }

    fun eraseAtOnPage(pageIndex: Int, x: Float, y: Float) {
        val prev = if (previousErasePageIndex == pageIndex) previousErasePoint else null
        val currentPt = MutableVec(x, y)
        previousErasePoint = currentPt
        previousErasePageIndex = pageIndex
        if (prev == null) return

        val currentStrokes = pageStrokesMap[pageIndex].orEmpty()
        if (currentStrokes.isEmpty()) return

        val segment = MutableSegment(prev, currentPt)
        val padding = (_uiState.value.eraserThickness * 0.9f).coerceAtLeast(14f)
        val eraserShape = MutableParallelogram().populateFromSegmentAndPadding(segment, padding)

        val remaining = currentStrokes.filterNot { stroke ->
            stroke.shape.intersects(eraserShape, AffineTransform.IDENTITY)
        }
        if (remaining.size != currentStrokes.size) {
            lastEditedPageIndex = pageIndex
            commitStrokesOnPage(pageIndex, remaining)
        }
    }

    fun startLassoOnPage(pageIndex: Int, point: Offset) {
        _uiState.update {
            it.copy(
                lassoPageIndex = pageIndex,
                selectedPageIndex = pageIndex,
                lassoPath = listOf(point),
                selectedStrokeIndices = emptySet()
            )
        }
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
        val pageStrokes = pageStrokesMap[state.lassoPageIndex].orEmpty()
        val selected = mutableSetOf<Int>()
        pageStrokes.forEachIndexed { idx, stroke ->
            val box = stroke.shape.computeBoundingBox() ?: return@forEachIndexed
            val cx = (box.xMin + box.xMax) / 2f
            val cy = (box.yMin + box.yMax) / 2f
            if (isPointInPolygon(cx, cy, polygon)) {
                selected.add(idx)
            }
        }
        _uiState.update {
            it.copy(
                lassoPath = emptyList(),
                selectedPageIndex = state.lassoPageIndex,
                selectedStrokeIndices = selected
            )
        }
    }

    fun deleteSelectedStrokes() {
        val state = _uiState.value
        if (state.selectedStrokeIndices.isEmpty()) return
        val pageIdx = state.selectedPageIndex
        val pageStrokes = pageStrokesMap[pageIdx].orEmpty()
        val remaining = pageStrokes.filterIndexed { idx, _ -> idx !in state.selectedStrokeIndices }
        lastEditedPageIndex = pageIdx
        commitStrokesOnPage(pageIdx, remaining)
        _uiState.update { it.copy(selectedStrokeIndices = emptySet()) }
        persistActiveNoteNow()
    }

    fun recolorSelectedStrokes(newColor: Color) {
        val state = _uiState.value
        if (state.selectedStrokeIndices.isEmpty()) return
        val pageIdx = state.selectedPageIndex
        val pageStrokes = pageStrokesMap[pageIdx].orEmpty()
        val updated = pageStrokes.mapIndexed { idx, stroke ->
            if (idx in state.selectedStrokeIndices) {
                val alpha = if (NoteBrushes.isHighlighterFamily(stroke.brush.family)) 0.35f else 1f
                stroke.copy(brush = stroke.brush.copyWithComposeColor(newColor.copy(alpha = alpha)))
            } else {
                stroke
            }
        }
        lastEditedPageIndex = pageIdx
        commitStrokesOnPage(pageIdx, updated)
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

    private fun ensurePageHistory(pageIdx: Int, initial: List<Stroke>): PageHistory {
        return pageHistories.getOrPut(pageIdx) {
            PageHistory(mutableListOf(initial), 0)
        }
    }

    private fun syncUndoRedoFlags() {
        val hist = pageHistories[lastEditedPageIndex]
        _uiState.update {
            it.copy(
                canUndo = hist != null && hist.index > 0,
                canRedo = hist != null && hist.index < hist.snapshots.size - 1
            )
        }
    }

    private fun commitStrokesOnPage(pageIdx: Int, newStrokes: List<Stroke>) {
        val hist = ensurePageHistory(pageIdx, pageStrokesMap[pageIdx].orEmpty())
        if (hist.index < hist.snapshots.size - 1) {
            hist.snapshots.subList(hist.index + 1, hist.snapshots.size).clear()
        }
        hist.snapshots.add(newStrokes)
        hist.index++
        while (hist.snapshots.size > MAX_HISTORY_SIZE) {
            hist.snapshots.removeAt(0)
            hist.index--
        }
        pageStrokesMap[pageIdx] = newStrokes
        _uiState.update {
            it.copy(
                strokes = if (it.activePageIndex == pageIdx) newStrokes else it.strokes,
                strokeVersionToken = it.strokeVersionToken + 1,
                activeUpdatedAt = System.currentTimeMillis()
            )
        }
        syncUndoRedoFlags()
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
            canvasMode = state.activeCanvasMode,
            notePageCount = state.effectivePageCount,
            lastPageIndex = state.activePageIndex,
            checklist = state.activeChecklist,
            attachmentType = state.activeAttachmentType,
            attachmentFileName = state.activeAttachmentFileName,
            attachmentPageCount = state.activeAttachmentPageCount,
            pdfViewMode = state.activePdfViewMode,
            isPinned = state.activeIsPinned,
            createdAt = state.activeCreatedAt,
            updatedAt = state.activeUpdatedAt,
            pageStrokes = pageStrokesMap.toMap()
        )
    }

    private fun scheduleDebouncedSave() {
        debouncedSaveJob?.cancel()
        debouncedSaveJob = viewModelScope.launch {
            delay(TEXT_SAVE_DEBOUNCE_MS)
            persistActiveNoteNow()
        }
    }

    private fun scheduleQuietStrokeSave() {
        quietSaveJob?.cancel()
        quietSaveJob = viewModelScope.launch {
            delay(750L)
            val doc = currentDocumentSnapshot() ?: return@launch
            if (doc.isEffectivelyEmpty && isNewUnsavedNote) return@launch
            isNewUnsavedNote = false
            repository.saveNote(doc)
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

    private fun buildBrushFromState(state: NotesUiState): Brush = NoteBrushes.buildBrush(state)
}
