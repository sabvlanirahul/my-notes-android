package com.mynotes.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.mynotes.app.data.AttachmentType
import com.mynotes.app.data.CanvasMode
import com.mynotes.app.data.ChecklistItem
import com.mynotes.app.data.EditorMode
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate
import com.mynotes.app.data.PdfViewMode
import com.mynotes.app.ui.CustomColorPickerDialog
import com.mynotes.app.ui.DrawingTool
import com.mynotes.app.ui.FloatingPenPopover
import com.mynotes.app.ui.InfiniteCanvasSurface
import com.mynotes.app.ui.NotesListScreen
import com.mynotes.app.ui.NotesUiState
import com.mynotes.app.ui.NotesViewModel
import com.mynotes.app.ui.PaperBackground
import com.mynotes.app.ui.SinglePagePdfViewer
import com.mynotes.app.ui.StackedDocumentCanvas
import com.mynotes.app.ui.icons.NoteIcons
import com.mynotes.app.ui.theme.MyNotesTheme

class MainActivity : ComponentActivity() {
    private val notesViewModel: NotesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyNotesTheme {
                MyNotesApp(viewModel = notesViewModel)
            }
        }
    }
}

@Composable
fun MyNotesApp(viewModel: NotesViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val currentBrush by viewModel.currentBrush.collectAsState()
    var importIntoCurrent by remember { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importDocument(uri, intoCurrentNote = importIntoCurrent)
    }
    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importDocument(uri, intoCurrentNote = importIntoCurrent)
    }
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importDocument(uri, intoCurrentNote = importIntoCurrent)
    }

    val launchPdf: (Boolean) -> Unit = { intoCurrent ->
        importIntoCurrent = intoCurrent
        pdfLauncher.launch(arrayOf("application/pdf"))
    }
    val launchImage: (Boolean) -> Unit = { intoCurrent ->
        importIntoCurrent = intoCurrent
        imageLauncher.launch(arrayOf("image/*"))
    }
    val launchDoc: (Boolean) -> Unit = { intoCurrent ->
        importIntoCurrent = intoCurrent
        documentLauncher.launch(arrayOf("text/plain", "text/markdown", "text/csv", "text/*", "application/json", "*/*"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.isInEditor) {
            BackHandler {
                if (uiState.isPenPopoverVisible) {
                    viewModel.setPenPopoverVisible(false)
                } else {
                    viewModel.closeEditorAndSave()
                }
            }
            NoteEditorScreen(
                uiState = uiState,
                currentBrush = currentBrush,
                viewModel = viewModel,
                onImportPdf = { launchPdf(true) },
                onImportImage = { launchImage(true) },
                onImportDocument = { launchDoc(true) }
            )
        } else {
            NotesListScreen(
                uiState = uiState,
                onSearchChange = { viewModel.updateSearchQuery(it) },
                onCreateNote = { viewModel.createNewNote(it) },
                onCreateInfiniteNote = { viewModel.createNewNote(EditorMode.DRAW, CanvasMode.INFINITE) },
                onOpenPenTestPage = { viewModel.createPenTestPage() },
                onImportPdf = { launchPdf(false) },
                onImportImage = { launchImage(false) },
                onImportDocument = { launchDoc(false) },
                onOpenNote = { viewModel.openNote(it) },
                onTogglePin = { viewModel.togglePinById(it) },
                onDeleteNote = { viewModel.deleteNoteById(it) }
            )
        }

        if (uiState.isImporting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.6.dp)
                        Text("Importing document…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    uiState.importError?.let { errorMsg ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissImportError() },
            title = { Text("Import failed") },
            text = { Text(errorMsg) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissImportError() }) {
                    Text("OK")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorScreen(
    uiState: NotesUiState,
    currentBrush: androidx.ink.brush.Brush,
    viewModel: NotesViewModel,
    onImportPdf: () -> Unit,
    onImportImage: () -> Unit,
    onImportDocument: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showStyleSheet by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val localView = LocalView.current

    DisposableEffect(uiState.keepScreenOn) {
        localView.keepScreenOn = uiState.keepScreenOn
        onDispose { localView.keepScreenOn = false }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = uiState.activePageColor.color
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // 1. Top Title Header (Samsung Notes layout: <  Title   [ ]  Book  Page  +  ⋮)
            if (!uiState.isFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.closeEditorAndSave() }) {
                        Icon(
                            imageVector = NoteIcons.Back,
                            contentDescription = "Back",
                            tint = Color(0xFF1F2937)
                        )
                    }

                    BasicTextField(
                        value = uiState.activeTitle,
                        onValueChange = { viewModel.updateTitle(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color(0xFF111827),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(Color(0xFF2563EB)),
                        decorationBox = { innerTextField ->
                            if (uiState.activeTitle.isEmpty()) {
                                Text(
                                    text = "Untitled note",
                                    color = Color(0xFF9CA3AF),
                                    fontSize = 19.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )

                    IconButton(
                        onClick = { viewModel.toggleFullscreen() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = NoteIcons.Fullscreen,
                            contentDescription = "Fullscreen",
                            tint = Color(0xFF374151),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.toggleReadOnly() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = NoteIcons.BookRead,
                            contentDescription = "Read-only mode",
                            tint = if (uiState.isReadOnly) Color(0xFF2563EB) else Color(0xFF374151),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { showStyleSheet = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = NoteIcons.Palette,
                            contentDescription = "Page style",
                            tint = Color(0xFF374151),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showAddMenu = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = NoteIcons.Plus,
                                contentDescription = "Insert",
                                tint = Color(0xFF374151),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showAddMenu,
                            onDismissRequest = { showAddMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Typed text") },
                                leadingIcon = { Icon(NoteIcons.TextTool, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showAddMenu = false
                                    viewModel.setEditorMode(EditorMode.TEXT)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Checklist") },
                                leadingIcon = { Icon(NoteIcons.Checklist, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showAddMenu = false
                                    viewModel.setEditorMode(EditorMode.CHECKLIST)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Drawing canvas") },
                                leadingIcon = { Icon(NoteIcons.Pen, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showAddMenu = false
                                    viewModel.setEditorMode(EditorMode.DRAW)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Page style & color") },
                                leadingIcon = { Icon(NoteIcons.Palette, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showAddMenu = false
                                    showStyleSheet = true
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Import PDF") },
                                leadingIcon = { Icon(NoteIcons.ImportFile, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showAddMenu = false
                                    onImportPdf()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import image") },
                                leadingIcon = { Icon(NoteIcons.ImageIcon, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showAddMenu = false
                                    onImportImage()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import text / Markdown / CSV") },
                                leadingIcon = { Icon(NoteIcons.NoteDoc, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showAddMenu = false
                                    onImportDocument()
                                }
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = NoteIcons.MoreVert,
                                contentDescription = "More options",
                                tint = Color(0xFF374151),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (uiState.activeIsPinned) "Unpin note" else "Pin note") },
                                leadingIcon = { Icon(NoteIcons.Pin, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.toggleActivePin()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicate note") },
                                leadingIcon = { Icon(NoteIcons.Copy, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.duplicateActiveNote()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export & share PDF") },
                                leadingIcon = { Icon(NoteIcons.Share, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.exportNotePdf()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share page as PNG") },
                                leadingIcon = { Icon(NoteIcons.ImageIcon, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.exportCurrentPagePng()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Note info & stats") },
                                leadingIcon = { Icon(NoteIcons.Info, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.setShowNoteInfoDialog(true)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Pen style test page") },
                                leadingIcon = { Icon(NoteIcons.Pen, null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.createPenTestPage()
                                }
                            )
                            HorizontalDivider()
                            if (uiState.activeAttachmentType == AttachmentType.NONE) {
                                DropdownMenuItem(
                                    text = { Text("Infinite canvas") },
                                    leadingIcon = {
                                        if (uiState.isInfiniteCanvas) {
                                            Icon(NoteIcons.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        } else {
                                            Icon(NoteIcons.Infinity, null, modifier = Modifier.size(18.dp))
                                        }
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.setCanvasMode(
                                            if (uiState.isInfiniteCanvas) CanvasMode.PAGED else CanvasMode.INFINITE
                                        )
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Finger drawing") },
                                leadingIcon = {
                                    if (uiState.fingerDrawingEnabled) {
                                        Icon(NoteIcons.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    } else {
                                        Icon(NoteIcons.TouchFinger, null, modifier = Modifier.size(18.dp))
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.toggleFingerDrawing()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Keep screen on") },
                                leadingIcon = {
                                    if (uiState.keepScreenOn) {
                                        Icon(NoteIcons.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    } else {
                                        Spacer(modifier = Modifier.size(18.dp))
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.toggleKeepScreenOn()
                                }
                            )
                            if (uiState.isMultiPagePdf) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (uiState.activePdfViewMode == PdfViewMode.VERTICAL) {
                                                "Single page PDF view"
                                            } else {
                                                "Continuous vertical scroll"
                                            }
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (uiState.activePdfViewMode == PdfViewMode.VERTICAL) {
                                                NoteIcons.ViewHorizontal
                                            } else {
                                                NoteIcons.ViewVertical
                                            },
                                            null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.setPdfViewMode(
                                            if (uiState.activePdfViewMode == PdfViewMode.VERTICAL) PdfViewMode.HORIZONTAL else PdfViewMode.VERTICAL
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Smooth PDF scrolling") },
                                    leadingIcon = {
                                        if (uiState.isSmoothPdfScroll) {
                                            Icon(NoteIcons.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        } else {
                                            Spacer(modifier = Modifier.size(18.dp))
                                        }
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.toggleSmoothPdfScroll()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Jump to page…") },
                                    leadingIcon = { Icon(NoteIcons.ScrollPages, null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.setShowJumpToPageDialog(true)
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Clear strokes on page") },
                                leadingIcon = { Icon(NoteIcons.Eraser, null, modifier = Modifier.size(18.dp)) },
                                enabled = uiState.strokes.isNotEmpty(),
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.clearAllStrokes()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete note", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        NoteIcons.Trash,
                                        null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }
                }
            }

            // 2. Samsung Notes Horizontal Top Pen & Tool Strip (right underneath title bar!)
            if (!uiState.isReadOnly) {
                TopPenToolbarStrip(
                    uiState = uiState,
                    onKeyboardClick = {
                        viewModel.setEditorMode(
                            if (uiState.editorMode == EditorMode.TEXT) EditorMode.DRAW else EditorMode.TEXT
                        )
                    },
                    onToolTap = { viewModel.onToolTapped(it) },
                    onQuickColorClick = { viewModel.selectQuickColor(it) },
                    onThicknessClick = { viewModel.setPenPopoverVisible(!uiState.isPenPopoverVisible) },
                    onUndo = { viewModel.undo() },
                    onRedo = { viewModel.redo() },
                    onColorWheelClick = { viewModel.setShowCustomColorPicker(true) },
                    onChecklistClick = {
                        viewModel.setEditorMode(
                            if (uiState.editorMode == EditorMode.CHECKLIST) EditorMode.DRAW else EditorMode.CHECKLIST
                        )
                    },
                    onFingerDrawClick = { viewModel.toggleFingerDrawing() },
                    onLockClick = { viewModel.toggleCanvasLocked() },
                    onToolsGridClick = { showStyleSheet = true }
                )
            } else {
                // Minimal exit bar in Read-only mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF3F4F6))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Read-only mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF4B5563)
                    )
                    TextButton(onClick = { viewModel.toggleReadOnly() }) {
                        Text("Edit")
                    }
                }
            }

            // 3. Main Content Canvas + Floating Pen Settings Popover anchored top-left!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(uiState.activePageColor.color)
            ) {
                when (uiState.editorMode) {
                    EditorMode.DRAW -> {
                        val docId = uiState.activeNoteId ?: "draft"
                        when {
                            uiState.isInfiniteCanvas -> {
                                InfiniteCanvasSurface(
                                    noteId = docId,
                                    strokes = uiState.strokes,
                                    currentBrush = currentBrush,
                                    textureStore = viewModel.textureStore,
                                    onGetNextBrush = { viewModel.getCurrentBrush() },
                                    onStrokesFinished = { viewModel.onStrokesFinishedOnPage(0, it) },
                                    isEraserMode = uiState.isEraserMode,
                                    isLassoMode = uiState.isLassoMode,
                                    isReadOnly = uiState.isReadOnly || uiState.isCanvasLocked,
                                    fingerDrawingEnabled = uiState.fingerDrawingEnabled,
                                    zoom = uiState.canvasZoom,
                                    pan = uiState.canvasPan,
                                    onTransformChange = { z, p -> viewModel.setCanvasTransform(z, p) },
                                    onPenWritingChange = { viewModel.setPenWriting(it) },
                                    lassoPath = uiState.lassoPath,
                                    selectedStrokeIndices = uiState.selectedStrokeIndices,
                                    onEraseStart = { viewModel.startEraseOnPage(0) },
                                    onErase = { x, y -> viewModel.eraseAtOnPage(0, x, y) },
                                    onEraseEnd = { viewModel.endErase() },
                                    onLassoStart = { viewModel.startLassoOnPage(0, it) },
                                    onLassoExtend = { viewModel.extendLasso(it) },
                                    onLassoFinish = { viewModel.finishLasso() },
                                    onCanvasTapWhenPopoverOpen = if (uiState.isPenPopoverVisible) {
                                        { viewModel.setPenPopoverVisible(false) }
                                    } else null,
                                    pageTemplate = uiState.activePageTemplate,
                                    pageColor = uiState.activePageColor,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            uiState.isMultiPagePdf && uiState.activePdfViewMode == PdfViewMode.HORIZONTAL && uiState.activeAttachmentFileName != null -> {
                                SinglePagePdfViewer(
                                    docId = docId,
                                    pdfFileName = uiState.activeAttachmentFileName,
                                    pageCount = uiState.activeAttachmentPageCount,
                                    pageAspectRatios = uiState.activePdfAspectRatios,
                                    initialPageIndex = uiState.activePageIndex,
                                    isSmoothScroll = uiState.isSmoothPdfScroll,
                                    zoom = uiState.canvasZoom,
                                    pan = uiState.canvasPan,
                                    onTransformChange = { z, p -> viewModel.setCanvasTransform(z, p) },
                                    jumpToPageRequest = uiState.jumpToPageRequest,
                                    currentBrush = currentBrush,
                                    textureStore = viewModel.textureStore,
                                    getCachedPdfBitmap = { idx, w -> viewModel.getCachedPdfPageBitmap(idx, w) },
                                    loadPdfBitmap = { idx, w -> viewModel.renderPdfPageBitmap(idx, w) },
                                    strokesForPage = { idx -> viewModel.strokesForPage(idx) },
                                    strokeVersionToken = uiState.strokeVersionToken,
                                    onGetNextBrush = { viewModel.getCurrentBrush() },
                                    onStrokesFinishedOnPage = { idx, list -> viewModel.onStrokesFinishedOnPage(idx, list) },
                                    onVisiblePageChanged = { idx -> viewModel.onVisiblePageChanged(idx) },
                                    onPenWritingChange = { viewModel.setPenWriting(it) },
                                    isEraserMode = uiState.isEraserMode,
                                    isLassoMode = uiState.isLassoMode,
                                    isReadOnly = uiState.isReadOnly || uiState.isCanvasLocked,
                                    fingerDrawingEnabled = uiState.fingerDrawingEnabled,
                                    lassoPath = uiState.lassoPath,
                                    lassoPageIndex = uiState.lassoPageIndex,
                                    selectedStrokeIndices = uiState.selectedStrokeIndices,
                                    selectedPageIndex = uiState.selectedPageIndex,
                                    onEraseStart = { idx -> viewModel.startEraseOnPage(idx) },
                                    onEraseOnPage = { idx, x, y -> viewModel.eraseAtOnPage(idx, x, y) },
                                    onEraseEnd = { viewModel.endErase() },
                                    onLassoStart = { idx, pt -> viewModel.startLassoOnPage(idx, pt) },
                                    onLassoExtend = { pt -> viewModel.extendLasso(pt) },
                                    onLassoFinish = { viewModel.finishLasso() },
                                    onCanvasTapWhenPopoverOpen = if (uiState.isPenPopoverVisible) {
                                        { viewModel.setPenPopoverVisible(false) }
                                    } else null,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            else -> {
                                StackedDocumentCanvas(
                                    docId = docId,
                                    pageCount = uiState.effectivePageCount,
                                    pageAspectRatios = if (uiState.isMultiPagePdf) uiState.activePdfAspectRatios else emptyList(),
                                    initialPageIndex = uiState.activePageIndex,
                                    isPdf = uiState.activeAttachmentType == AttachmentType.PDF,
                                    pdfFileName = uiState.activeAttachmentFileName,
                                    imageBackgroundBitmap = if (uiState.activeAttachmentType == AttachmentType.IMAGE) uiState.activePageBitmap else null,
                                    pageTemplate = uiState.activePageTemplate,
                                    pageColor = uiState.activePageColor,
                                    isPenTestNote = uiState.isPenTestNote,
                                    currentBrush = currentBrush,
                                    textureStore = viewModel.textureStore,
                                    getCachedPdfBitmap = { idx, w -> viewModel.getCachedPdfPageBitmap(idx, w) },
                                    loadPdfBitmap = { idx, w -> viewModel.renderPdfPageBitmap(idx, w) },
                                    strokesForPage = { idx -> viewModel.strokesForPage(idx) },
                                    strokeVersionToken = uiState.strokeVersionToken,
                                    onGetNextBrush = { viewModel.getCurrentBrush() },
                                    onStrokesFinishedOnPage = { idx, list -> viewModel.onStrokesFinishedOnPage(idx, list) },
                                    onVisiblePageChanged = { idx -> viewModel.onVisiblePageChanged(idx) },
                                    isEraserMode = uiState.isEraserMode,
                                    isLassoMode = uiState.isLassoMode,
                                    isReadOnly = uiState.isReadOnly || uiState.isCanvasLocked,
                                    fingerDrawingEnabled = uiState.fingerDrawingEnabled,
                                    zoom = uiState.canvasZoom,
                                    pan = uiState.canvasPan,
                                    onTransformChange = { z, p -> viewModel.setCanvasTransform(z, p) },
                                    onPenWritingChange = { viewModel.setPenWriting(it) },
                                    jumpToPageRequest = uiState.jumpToPageRequest,
                                    isSmoothScroll = uiState.isSmoothPdfScroll,
                                    lassoPath = uiState.lassoPath,
                                    lassoPageIndex = uiState.lassoPageIndex,
                                    selectedStrokeIndices = uiState.selectedStrokeIndices,
                                    selectedPageIndex = uiState.selectedPageIndex,
                                    onEraseStart = { idx -> viewModel.startEraseOnPage(idx) },
                                    onEraseOnPage = { idx, x, y -> viewModel.eraseAtOnPage(idx, x, y) },
                                    onEraseEnd = { viewModel.endErase() },
                                    onLassoStart = { idx, pt -> viewModel.startLassoOnPage(idx, pt) },
                                    onLassoExtend = { pt -> viewModel.extendLasso(pt) },
                                    onLassoFinish = { viewModel.finishLasso() },
                                    onCanvasTapWhenPopoverOpen = if (uiState.isPenPopoverVisible) {
                                        { viewModel.setPenPopoverVisible(false) }
                                    } else null,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    EditorMode.TEXT -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PaperBackground(
                                template = uiState.activePageTemplate,
                                pageColor = uiState.activePageColor,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 20.dp, vertical = 18.dp)
                            ) {
                                BasicTextField(
                                    value = uiState.activeBodyText,
                                    onValueChange = { viewModel.updateBodyText(it) },
                                    readOnly = uiState.isReadOnly || uiState.isCanvasLocked,
                                    textStyle = TextStyle(
                                        color = uiState.activePageColor.contentColor,
                                        fontSize = 16.sp,
                                        lineHeight = 28.sp
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    decorationBox = { innerTextField ->
                                        if (uiState.activeBodyText.isEmpty()) {
                                            Text(
                                                text = "Start typing your note…",
                                                color = uiState.activePageColor.mutedContentColor.copy(alpha = 0.7f),
                                                fontSize = 16.sp
                                            )
                                        }
                                        innerTextField()
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    EditorMode.CHECKLIST -> {
                        ChecklistEditor(
                            items = uiState.activeChecklist,
                            pageTemplate = uiState.activePageTemplate,
                            pageColor = uiState.activePageColor,
                            readOnly = uiState.isReadOnly || uiState.isCanvasLocked,
                            onAddItem = { viewModel.addChecklistItem() },
                            onToggleItem = { viewModel.toggleChecklistItem(it) },
                            onTextChange = { id, text -> viewModel.updateChecklistItemText(id, text) },
                            onRemoveItem = { viewModel.removeChecklistItem(it) }
                        )
                    }
                }

                // Exit Fullscreen pill floating gently top-right when fullscreen is active
                if (uiState.isFullscreen) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCCFFFFFF),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clickable { viewModel.toggleFullscreen() }
                    ) {
                        Icon(
                            imageVector = NoteIcons.Collapse,
                            contentDescription = "Exit fullscreen",
                            tint = Color(0xFF1F2937),
                            modifier = Modifier
                                .padding(8.dp)
                                .size(18.dp)
                        )
                    }
                }

                // Floating Pen Settings Popover — exact top-left position under the Pen icon!
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isPenPopoverVisible,
                    enter = fadeIn() + scaleIn(transformOrigin = TransformOrigin(0.18f, 0f)),
                    exit = fadeOut() + scaleOut(transformOrigin = TransformOrigin(0.18f, 0f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp, top = 8.dp)
                ) {
                    FloatingPenPopover(
                        uiState = uiState,
                        onSelectPenStyle = { viewModel.selectPenStyle(it) },
                        onThicknessChange = { viewModel.setCurrentThickness(it) },
                        onOpacityChange = { viewModel.setCurrentOpacity(it) },
                        onSelectTexture = { viewModel.setStrokeTexture(it) },
                        onSelectColor = { viewModel.selectColor(it) },
                        onOpenColorPicker = { viewModel.setShowCustomColorPicker(true) },
                        onToggleFavorite = { viewModel.toggleFavoriteCurrentPen() },
                        onApplyFavorite = { viewModel.applyFavoritePen(it) },
                        onSelectPalettePage = { viewModel.setPalettePage(it) },
                        onClearStrokes = { viewModel.clearAllStrokes() },
                        onClose = { viewModel.setPenPopoverVisible(false) }
                    )
                }

                // Floating Lasso Selection Action Pill
                if (uiState.hasSelection) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF111827),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${uiState.selectedStrokeIndices.size} selected",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                            TextButton(onClick = { viewModel.setShowCustomColorPicker(true) }) {
                                Text("Color", color = Color(0xFF93C5FD))
                            }
                            TextButton(onClick = { viewModel.deleteSelectedStrokes() }) {
                                Text("Delete", color = Color(0xFFFCA5A5))
                            }
                            TextButton(onClick = { viewModel.clearSelection() }) {
                                Text("Done", color = Color.White)
                            }
                        }
                    }
                }

                // Floating Zoom Control Pill (appears top-end when zoomed or tapping zoom button)
                if (uiState.editorMode == EditorMode.DRAW && uiState.isZoomed) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xF0111827),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = if (uiState.isFullscreen) 56.dp else 10.dp, end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.zoomOut() },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(NoteIcons.ZoomOut, "Zoom out", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "${uiState.zoomPercent}%",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable { viewModel.resetZoom() }
                                    .padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { viewModel.zoomIn() },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(NoteIcons.ZoomIn, "Zoom in", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Floating PDF Bottom Bar:
                // [ ▲ | 9 / 107 | ▼ | Zoom | Continuous Scroll | Single Page View ]
                // Smoothly hides while the pen is actively writing!
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isMultiPagePdf &&
                        !uiState.hasSelection &&
                        uiState.editorMode == EditorMode.DRAW &&
                        !uiState.isPenWriting,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 18.dp)
                ) {
                    val isContinuous = uiState.activePdfViewMode == PdfViewMode.VERTICAL
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xF5FFFFFF),
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, Color(0x1F000000))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // 1. Up arrow -> previous page
                            IconButton(
                                onClick = { viewModel.goToPage(uiState.activePageIndex - 1) },
                                enabled = uiState.activePageIndex > 0,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = NoteIcons.ArrowUp,
                                    contentDescription = "Previous page",
                                    tint = if (uiState.activePageIndex > 0) Color(0xFF1F2937) else Color(0xFFD1D5DB),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            // 2. Page number "9 / 107" (tap to jump to any page)
                            Text(
                                text = "${uiState.activePageIndex + 1} / ${uiState.activeAttachmentPageCount}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1F2937),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { viewModel.setShowJumpToPageDialog(true) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                            // 3. Down arrow -> next page
                            IconButton(
                                onClick = { viewModel.goToPage(uiState.activePageIndex + 1) },
                                enabled = uiState.activePageIndex < uiState.activeAttachmentPageCount - 1,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = NoteIcons.ArrowDown,
                                    contentDescription = "Next page",
                                    tint = if (uiState.activePageIndex < uiState.activeAttachmentPageCount - 1) Color(0xFF1F2937) else Color(0xFFD1D5DB),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            VerticalDivider(
                                modifier = Modifier
                                    .height(20.dp)
                                    .padding(horizontal = 3.dp),
                                color = Color(0x22000000)
                            )
                            // 4. Zoom button
                            IconButton(
                                onClick = {
                                    if (uiState.isZoomed) viewModel.resetZoom() else viewModel.zoomIn()
                                },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (uiState.isZoomed) Color(0xFFE0ECFF) else Color.Transparent)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isZoomed) NoteIcons.ZoomOut else NoteIcons.ZoomIn,
                                    contentDescription = if (uiState.isZoomed) "Reset zoom" else "Zoom in",
                                    tint = if (uiState.isZoomed) Color(0xFF1D4ED8) else Color(0xFF374151),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            // 5. Continuous vertical scroll view
                            IconButton(
                                onClick = { viewModel.setPdfViewMode(PdfViewMode.VERTICAL) },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isContinuous) Color(0xFFE0ECFF) else Color.Transparent)
                            ) {
                                Icon(
                                    imageVector = NoteIcons.ViewVertical,
                                    contentDescription = "Continuous vertical scroll",
                                    tint = if (isContinuous) Color(0xFF1D4ED8) else Color(0xFF374151),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            // 6. Single page view
                            IconButton(
                                onClick = { viewModel.setPdfViewMode(PdfViewMode.HORIZONTAL) },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (!isContinuous) Color(0xFFE0ECFF) else Color.Transparent)
                            ) {
                                Icon(
                                    imageVector = NoteIcons.ViewHorizontal,
                                    contentDescription = "Single page view",
                                    tint = if (!isContinuous) Color(0xFF1D4ED8) else Color(0xFF374151),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Infinite canvas Recenter chip when panned far from origin
                if (uiState.isInfiniteCanvas &&
                    uiState.editorMode == EditorMode.DRAW &&
                    !uiState.hasSelection &&
                    !uiState.isPenWriting &&
                    uiState.canvasPan.getDistance() > 260f
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xEC111827),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 18.dp)
                            .clickable { viewModel.recenterInfiniteCanvas() }
                    ) {
                        Text(
                            text = "Recenter",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                // Compact Zoom chip on non-PDF draw notes when unzoomed
                if (!uiState.isMultiPagePdf && !uiState.isZoomed && !uiState.hasSelection && !uiState.isPenWriting && uiState.editorMode == EditorMode.DRAW && !uiState.isPenPopoverVisible) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xDDFFFFFF),
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, Color(0x16000000)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 14.dp, bottom = 14.dp)
                            .clickable { viewModel.zoomIn() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(NoteIcons.ZoomIn, "Zoom in", tint = Color(0xFF374151), modifier = Modifier.size(15.dp))
                            Text("100%", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color(0xFF374151))
                        }
                    }
                }

                if (uiState.isExporting) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x55000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 8.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.4.dp)
                                Text("Preparing export…", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showJumpToPageDialog && uiState.isMultiPagePdf) {
        var pageInput by remember { mutableStateOf((uiState.activePageIndex + 1).toString()) }
        AlertDialog(
            onDismissRequest = { viewModel.setShowJumpToPageDialog(false) },
            title = { Text("Jump to page") },
            text = {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { s -> pageInput = s.filter { it.isDigit() }.take(4) },
                    label = { Text("Page (1–${uiState.activeAttachmentPageCount})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = pageInput.toIntOrNull() ?: (uiState.activePageIndex + 1)
                        viewModel.jumpToPage(target)
                    }
                ) {
                    Text("Go")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setShowJumpToPageDialog(false) }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (uiState.showNoteInfoDialog) {
        val wordCount = remember(uiState.activeBodyText) {
            uiState.activeBodyText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        }
        val dateStr = remember(uiState.activeUpdatedAt) {
            SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(uiState.activeUpdatedAt.takeIf { it > 0 } ?: System.currentTimeMillis()))
        }
        AlertDialog(
            onDismissRequest = { viewModel.setShowNoteInfoDialog(false) },
            title = { Text("Note details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Words: $wordCount  ·  Characters: ${uiState.activeBodyText.length}")
                    Text("Strokes on page ${uiState.activePageIndex + 1}: ${uiState.strokes.size}")
                    Text("Canvas: ${uiState.activeCanvasMode.label} (${uiState.effectivePageCount} ${if (uiState.effectivePageCount == 1) "page" else "pages"})")
                    if (uiState.activeAttachmentPageCount > 0) {
                        Text("PDF view: ${uiState.activePdfViewMode.label} (${uiState.activeAttachmentPageCount} pages)")
                    }
                    if (uiState.activeChecklist.isNotEmpty()) {
                        val done = uiState.activeChecklist.count { it.isDone }
                        Text("Checklist: $done / ${uiState.activeChecklist.size} completed")
                    }
                    Text("Updated: $dateStr", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.setShowNoteInfoDialog(false) }) {
                    Text("Close")
                }
            }
        )
    }

    uiState.exportMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissExportMessage() },
            title = { Text("My Notes") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissExportMessage() }) {
                    Text("OK")
                }
            }
        )
    }

    if (uiState.showCustomColorPicker) {
        CustomColorPickerDialog(
            initialColor = uiState.currentColor,
            onPick = { viewModel.selectColor(it) },
            onDismiss = { viewModel.setShowCustomColorPicker(false) }
        )
    }

    if (showStyleSheet) {
        PageStyleBottomSheet(
            selectedTemplate = uiState.activePageTemplate,
            selectedColor = uiState.activePageColor,
            selectedCanvasMode = uiState.activeCanvasMode,
            showCanvasModeOption = uiState.activeAttachmentType == AttachmentType.NONE,
            onSelectTemplate = { viewModel.setPageTemplate(it) },
            onSelectColor = { viewModel.setPageColor(it) },
            onSelectCanvasMode = { viewModel.setCanvasMode(it) },
            onDismiss = { showStyleSheet = false }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete this note?") },
            text = { Text("This note, its checklist, and its handwritten strokes will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteActiveNote()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Exact Samsung Notes top horizontal tool strip order:
 * Keyboard | Pen | Highlighter | Eraser | Lasso |  | 3 Quick Color Dots | Line Thickness | Undo | Redo | Color Wheel | Checklist | Finger Draw | Lock | Grid Tools
 */
@Composable
private fun TopPenToolbarStrip(
    uiState: NotesUiState,
    onKeyboardClick: () -> Unit,
    onToolTap: (DrawingTool) -> Unit,
    onQuickColorClick: (Color) -> Unit,
    onThicknessClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onColorWheelClick: () -> Unit,
    onChecklistClick: () -> Unit,
    onFingerDrawClick: () -> Unit,
    onLockClick: () -> Unit,
    onToolsGridClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        Column {
            HorizontalDivider(color = Color(0xFFECEEF2), thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 1. Keyboard / Text mode
                StripIconButton(
                    selected = uiState.editorMode == EditorMode.TEXT,
                    onClick = onKeyboardClick
                ) {
                    Icon(NoteIcons.Keyboard, "Type text", tint = Color(0xFF374151), modifier = Modifier.size(21.dp))
                }

                // 2. Pen (colored tip matches active selectedColor)
                StripIconButton(
                    selected = uiState.editorMode == EditorMode.DRAW && uiState.activeTool == DrawingTool.PEN,
                    onClick = { onToolTap(DrawingTool.PEN) }
                ) {
                    Icon(
                        imageVector = NoteIcons.Pen,
                        contentDescription = "Pen",
                        tint = if (uiState.activeTool == DrawingTool.PEN) uiState.selectedColor else Color(0xFF374151),
                        modifier = Modifier.size(21.dp)
                    )
                }

                // 3. Highlighter
                StripIconButton(
                    selected = uiState.editorMode == EditorMode.DRAW && uiState.activeTool == DrawingTool.HIGHLIGHTER,
                    onClick = { onToolTap(DrawingTool.HIGHLIGHTER) }
                ) {
                    Icon(
                        imageVector = NoteIcons.Highlighter,
                        contentDescription = "Highlighter",
                        tint = if (uiState.activeTool == DrawingTool.HIGHLIGHTER) uiState.highlighterColor else Color(0xFF374151),
                        modifier = Modifier.size(21.dp)
                    )
                }

                // 4. Eraser
                StripIconButton(
                    selected = uiState.editorMode == EditorMode.DRAW && uiState.activeTool == DrawingTool.ERASER,
                    onClick = { onToolTap(DrawingTool.ERASER) }
                ) {
                    Icon(NoteIcons.Eraser, "Eraser", tint = Color(0xFF374151), modifier = Modifier.size(21.dp))
                }

                // 5. Lasso Selection
                StripIconButton(
                    selected = uiState.editorMode == EditorMode.DRAW && uiState.activeTool == DrawingTool.LASSO,
                    onClick = { onToolTap(DrawingTool.LASSO) }
                ) {
                    Icon(NoteIcons.Lasso, "Lasso selection", tint = Color(0xFF374151), modifier = Modifier.size(21.dp))
                }

                VerticalDivider(
                    modifier = Modifier
                        .height(22.dp)
                        .padding(horizontal = 4.dp),
                    color = Color(0xFFE5E7EB)
                )

                // 6. Three Quick Color Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    uiState.quickColors.forEach { dotColor ->
                        val isActive = dotColor == uiState.currentColor && uiState.editorMode == EditorMode.DRAW
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(
                                    width = if (isActive) 2.2.dp else 0.5.dp,
                                    color = if (isActive) Color(0xFF2563EB) else Color(0x28000000),
                                    shape = CircleShape
                                )
                                .clickable { onQuickColorClick(dotColor) }
                        )
                    }
                }

                // 7. Quick Thickness Bar Indicator (opens Pen popover)
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onThicknessClick),
                    contentAlignment = Alignment.Center
                ) {
                    val barHeight = (2f + (uiState.currentThickness / 100f) * 5f).dp
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1F2937))
                    )
                }

                // 8. Undo & Redo
                IconButton(
                    onClick = onUndo,
                    enabled = uiState.canUndo,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = NoteIcons.Undo,
                        contentDescription = "Undo",
                        tint = if (uiState.canUndo) Color(0xFF374151) else Color(0xFFD1D5DB),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = uiState.canRedo,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = NoteIcons.Redo,
                        contentDescription = "Redo",
                        tint = if (uiState.canRedo) Color(0xFF374151) else Color(0xFFD1D5DB),
                        modifier = Modifier.size(19.dp)
                    )
                }

                // 9. Change Color Picker button
                StripIconButton(selected = false, onClick = onColorWheelClick) {
                    Icon(NoteIcons.ColorPen, "Color picker", tint = Color(0xFF16A34A), modifier = Modifier.size(20.dp))
                }

                // 10. Checklist shortcut
                StripIconButton(
                    selected = uiState.editorMode == EditorMode.CHECKLIST,
                    onClick = onChecklistClick
                ) {
                    Icon(NoteIcons.Checklist, "Checklist", tint = Color(0xFF374151), modifier = Modifier.size(20.dp))
                }

                // 11. Finger drawing toggle (OFF = Samsung Notes finger scroll + pen-only writing)
                StripIconButton(
                    selected = uiState.fingerDrawingEnabled,
                    onClick = onFingerDrawClick
                ) {
                    Icon(
                        NoteIcons.TouchFinger,
                        if (uiState.fingerDrawingEnabled) "Finger drawing ON" else "Finger scrolling ON (Pen writes)",
                        tint = if (uiState.fingerDrawingEnabled) Color(0xFF2563EB) else Color(0xFF374151),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 12. Lock canvas / toolbar padlock
                StripIconButton(
                    selected = uiState.isCanvasLocked,
                    onClick = onLockClick
                ) {
                    Icon(
                        NoteIcons.Lock,
                        "Lock canvas",
                        tint = if (uiState.isCanvasLocked) Color(0xFF2563EB) else Color(0xFF374151),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 12. Tools / Page Style grid button
                StripIconButton(selected = false, onClick = onToolsGridClick) {
                    Icon(NoteIcons.ToolGrid, "Page templates", tint = Color(0xFF374151), modifier = Modifier.size(20.dp))
                }
            }
            HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp)
        }
    }
}

@Composable
private fun StripIconButton(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (selected) Color(0xFFE8EAEE) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun ChecklistEditor(
    items: List<ChecklistItem>,
    pageTemplate: PageTemplate,
    pageColor: PageColor,
    readOnly: Boolean,
    onAddItem: () -> Unit,
    onToggleItem: (String) -> Unit,
    onTextChange: (String, String) -> Unit,
    onRemoveItem: (String) -> Unit
) {
    val doneCount = items.count { it.isDone }
    Box(modifier = Modifier.fillMaxSize()) {
        PaperBackground(
            template = pageTemplate,
            pageColor = pageColor,
            modifier = Modifier.fillMaxSize()
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CHECKLIST",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = pageColor.mutedContentColor
                    )
                    Text(
                        text = "$doneCount/${items.size} done",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            items(items, key = { it.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.isDone,
                        onCheckedChange = if (readOnly) null else ({ onToggleItem(item.id) }),
                        colors = CheckboxDefaults.colors(uncheckedColor = pageColor.mutedContentColor)
                    )
                    BasicTextField(
                        value = item.text,
                        onValueChange = { onTextChange(item.id, it) },
                        readOnly = readOnly,
                        textStyle = TextStyle(
                            color = if (item.isDone) pageColor.mutedContentColor else pageColor.contentColor,
                            fontSize = 16.sp,
                            textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { innerTextField ->
                            if (item.text.isEmpty()) {
                                Text(
                                    text = "To-do item…",
                                    color = pageColor.mutedContentColor.copy(alpha = 0.65f),
                                    fontSize = 16.sp
                                )
                            }
                            innerTextField()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                    )
                    if (!readOnly) {
                        IconButton(onClick = { onRemoveItem(item.id) }) {
                            Icon(
                                imageVector = NoteIcons.Close,
                                contentDescription = "Remove item",
                                tint = pageColor.mutedContentColor.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (!readOnly) {
                item {
                    TextButton(
                        onClick = onAddItem,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(NoteIcons.Plus, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add item", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageStyleBottomSheet(
    selectedTemplate: PageTemplate,
    selectedColor: PageColor,
    selectedCanvasMode: CanvasMode,
    showCanvasModeOption: Boolean,
    onSelectTemplate: (PageTemplate) -> Unit,
    onSelectColor: (PageColor) -> Unit,
    onSelectCanvasMode: (CanvasMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Page style",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (showCanvasModeOption) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "CANVAS MODE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CanvasMode.entries.forEach { mode ->
                            val isSelected = mode == selectedCanvasMode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectCanvasMode(mode) },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (mode == CanvasMode.INFINITE) NoteIcons.Infinity else NoteIcons.ScrollPages,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "PAPER TEMPLATE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PageTemplate.entries.forEach { tpl ->
                        val isSelected = tpl == selectedTemplate
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectTemplate(tpl) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                ) {
                                    PaperBackground(
                                        template = tpl,
                                        pageColor = selectedColor,
                                        spacing = 10.dp
                                    )
                                }
                                Text(
                                    text = tpl.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "PAGE COLOR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PageColor.entries.forEach { tint ->
                        val isSelected = tint == selectedColor
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable { onSelectColor(tint) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(tint.color)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = tint.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
