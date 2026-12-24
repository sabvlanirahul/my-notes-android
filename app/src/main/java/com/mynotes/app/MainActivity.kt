package com.mynotes.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mynotes.app.data.ChecklistItem
import com.mynotes.app.data.EditorMode
import com.mynotes.app.data.PageColor
import com.mynotes.app.data.PageTemplate
import com.mynotes.app.ui.DrawingSurface
import com.mynotes.app.ui.DrawingTool
import com.mynotes.app.ui.InkColorPalette
import com.mynotes.app.ui.NotesListScreen
import com.mynotes.app.ui.NotesUiState
import com.mynotes.app.ui.NotesViewModel
import com.mynotes.app.ui.PaperBackground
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

    if (uiState.isInEditor) {
        BackHandler {
            viewModel.closeEditorAndSave()
        }
        NoteEditorScreen(
            uiState = uiState,
            currentBrush = currentBrush,
            onBack = { viewModel.closeEditorAndSave() },
            onTitleChange = { viewModel.updateTitle(it) },
            onBodyChange = { viewModel.updateBodyText(it) },
            onModeChange = { viewModel.setEditorMode(it) },
            onPageTemplateChange = { viewModel.setPageTemplate(it) },
            onPageColorChange = { viewModel.setPageColor(it) },
            onAddChecklistItem = { viewModel.addChecklistItem() },
            onToggleChecklistItem = { viewModel.toggleChecklistItem(it) },
            onChecklistItemTextChange = { id, text -> viewModel.updateChecklistItemText(id, text) },
            onRemoveChecklistItem = { viewModel.removeChecklistItem(it) },
            onTogglePin = { viewModel.toggleActivePin() },
            onDeleteNote = { viewModel.deleteActiveNote() },
            onGetNextBrush = { viewModel.getCurrentBrush() },
            onStrokesFinished = { viewModel.onStrokesFinished(it) },
            onSelectTool = { viewModel.selectTool(it) },
            onSelectColor = { viewModel.selectColor(it) },
            onSizeChange = { viewModel.setToolSize(it) },
            onUndo = { viewModel.undo() },
            onRedo = { viewModel.redo() },
            onClearStrokes = { viewModel.clearAllStrokes() },
            onEraseStart = { viewModel.startErase() },
            onErase = { x, y -> viewModel.eraseAt(x, y) },
            onEraseEnd = { viewModel.endErase() }
        )
    } else {
        NotesListScreen(
            uiState = uiState,
            onSearchChange = { viewModel.updateSearchQuery(it) },
            onCreateNote = { viewModel.createNewNote(it) },
            onOpenNote = { viewModel.openNote(it) },
            onTogglePin = { viewModel.togglePinById(it) },
            onDeleteNote = { viewModel.deleteNoteById(it) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorScreen(
    uiState: NotesUiState,
    currentBrush: androidx.ink.brush.Brush,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onModeChange: (EditorMode) -> Unit,
    onPageTemplateChange: (PageTemplate) -> Unit,
    onPageColorChange: (PageColor) -> Unit,
    onAddChecklistItem: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onChecklistItemTextChange: (String, String) -> Unit,
    onRemoveChecklistItem: (String) -> Unit,
    onTogglePin: () -> Unit,
    onDeleteNote: () -> Unit,
    onGetNextBrush: () -> androidx.ink.brush.Brush,
    onStrokesFinished: (List<androidx.ink.strokes.Stroke>) -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (Color) -> Unit,
    onSizeChange: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClearStrokes: () -> Unit,
    onEraseStart: () -> Unit,
    onErase: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showStyleSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(imageVector = NoteIcons.Back, contentDescription = "Back to notes")
                        }
                    },
                    title = {
                        BasicTextField(
                            value = uiState.activeTitle,
                            onValueChange = onTitleChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                if (uiState.activeTitle.isEmpty()) {
                                    Text(
                                        text = "Note title",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                innerTextField()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    actions = {
                        IconButton(onClick = { showStyleSheet = true }) {
                            Icon(
                                imageVector = NoteIcons.Palette,
                                contentDescription = "Page style",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onTogglePin) {
                            Icon(
                                imageVector = NoteIcons.Pin,
                                contentDescription = if (uiState.activeIsPinned) "Unpin" else "Pin",
                                tint = if (uiState.activeIsPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = NoteIcons.Trash,
                                contentDescription = "Delete note",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )

                // Draw / Text / List mode toggle + Undo/Redo / Save status strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 10.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModeSegmentedPill(
                        activeMode = uiState.editorMode,
                        onSelectMode = onModeChange
                    )
                    if (uiState.editorMode == EditorMode.DRAW) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onUndo,
                                enabled = uiState.canUndo,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = NoteIcons.Undo,
                                    contentDescription = "Undo",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = onRedo,
                                enabled = uiState.canRedo,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = NoteIcons.Redo,
                                    contentDescription = "Redo",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = if (uiState.isSaving) "Saving…" else "Saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState.editorMode) {
                EditorMode.DRAW -> {
                    DrawingSurface(
                        strokes = uiState.strokes,
                        currentBrush = currentBrush,
                        onGetNextBrush = onGetNextBrush,
                        onStrokesFinished = onStrokesFinished,
                        isEraserMode = uiState.isEraserMode,
                        onEraseStart = onEraseStart,
                        onErase = onErase,
                        onEraseEnd = onEraseEnd,
                        pageTemplate = uiState.activePageTemplate,
                        pageColor = uiState.activePageColor,
                        modifier = Modifier.fillMaxSize()
                    )

                    FloatingInkToolbar(
                        uiState = uiState,
                        onSelectTool = onSelectTool,
                        onSelectColor = onSelectColor,
                        onSizeChange = onSizeChange,
                        onClearStrokes = onClearStrokes,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    )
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
                                .padding(horizontal = 20.dp, vertical = 18.dp)
                        ) {
                            BasicTextField(
                                value = uiState.activeBodyText,
                                onValueChange = onBodyChange,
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
                        onAddItem = onAddChecklistItem,
                        onToggleItem = onToggleChecklistItem,
                        onTextChange = onChecklistItemTextChange,
                        onRemoveItem = onRemoveChecklistItem
                    )
                }
            }
        }
    }

    if (showStyleSheet) {
        PageStyleBottomSheet(
            selectedTemplate = uiState.activePageTemplate,
            selectedColor = uiState.activePageColor,
            onSelectTemplate = onPageTemplateChange,
            onSelectColor = onPageColorChange,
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
                        onDeleteNote()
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

@Composable
private fun ChecklistEditor(
    items: List<ChecklistItem>,
    pageTemplate: PageTemplate,
    pageColor: PageColor,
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
                        onCheckedChange = { onToggleItem(item.id) },
                        colors = CheckboxDefaults.colors(
                            uncheckedColor = pageColor.mutedContentColor
                        )
                    )
                    BasicTextField(
                        value = item.text,
                        onValueChange = { onTextChange(item.id, it) },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageStyleBottomSheet(
    selectedTemplate: PageTemplate,
    selectedColor: PageColor,
    onSelectTemplate: (PageTemplate) -> Unit,
    onSelectColor: (PageColor) -> Unit,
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

@Composable
private fun ModeSegmentedPill(
    activeMode: EditorMode,
    onSelectMode: (EditorMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            ModePillItem(NoteIcons.Pen, "Draw", activeMode == EditorMode.DRAW) { onSelectMode(EditorMode.DRAW) }
            ModePillItem(NoteIcons.TextTool, "Text", activeMode == EditorMode.TEXT) { onSelectMode(EditorMode.TEXT) }
            ModePillItem(NoteIcons.Checklist, "List", activeMode == EditorMode.CHECKLIST) { onSelectMode(EditorMode.CHECKLIST) }
        }
    }
}

@Composable
private fun ModePillItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(text = label, color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FloatingInkToolbar(
    uiState: NotesUiState,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (Color) -> Unit,
    onSizeChange: (Float) -> Unit,
    onClearStrokes: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolButton(NoteIcons.Pen, "Pen", uiState.activeTool == DrawingTool.PEN) { onSelectTool(DrawingTool.PEN) }
                ToolButton(NoteIcons.Marker, "Marker", uiState.activeTool == DrawingTool.MARKER) { onSelectTool(DrawingTool.MARKER) }
                ToolButton(NoteIcons.Highlighter, "Highlight", uiState.activeTool == DrawingTool.HIGHLIGHTER) { onSelectTool(DrawingTool.HIGHLIGHTER) }
                ToolButton(NoteIcons.Eraser, "Eraser", uiState.activeTool == DrawingTool.ERASER) { onSelectTool(DrawingTool.ERASER) }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!uiState.isEraserMode) {
                    Row(
                        modifier = Modifier
                            .weight(1.3f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InkColorPalette.forEach { color ->
                            val isSelected = color == uiState.selectedColor
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 27.dp else 23.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectColor(color) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    TextButton(
                        onClick = onClearStrokes,
                        enabled = uiState.strokes.isNotEmpty()
                    ) {
                        Text("Clear all")
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                Slider(
                    value = uiState.activeSize,
                    onValueChange = onSizeChange,
                    valueRange = uiState.activeTool.minSize..uiState.activeTool.maxSize,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}
