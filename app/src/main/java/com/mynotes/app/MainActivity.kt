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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mynotes.app.data.EditorMode
import com.mynotes.app.ui.DrawingSurface
import com.mynotes.app.ui.DrawingTool
import com.mynotes.app.ui.InkColorPalette
import com.mynotes.app.ui.NotesListScreen
import com.mynotes.app.ui.NotesUiState
import com.mynotes.app.ui.NotesViewModel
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
                        if (uiState.editorMode == EditorMode.DRAW) {
                            IconButton(onClick = onUndo, enabled = uiState.canUndo) {
                                Icon(imageVector = NoteIcons.Undo, contentDescription = "Undo")
                            }
                            IconButton(onClick = onRedo, enabled = uiState.canRedo) {
                                Icon(imageVector = NoteIcons.Redo, contentDescription = "Redo")
                            }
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

                // Draw / Text mode toggle + Save status strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModeSegmentedPill(
                        activeMode = uiState.editorMode,
                        onSelectMode = onModeChange
                    )
                    Text(
                        text = if (uiState.isSaving) "Saving…" else "Saved locally",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.editorMode == EditorMode.DRAW) {
                DrawingSurface(
                    strokes = uiState.strokes,
                    currentBrush = currentBrush,
                    onGetNextBrush = onGetNextBrush,
                    onStrokesFinished = onStrokesFinished,
                    isEraserMode = uiState.isEraserMode,
                    onEraseStart = onEraseStart,
                    onErase = onErase,
                    onEraseEnd = onEraseEnd,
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
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                )
            } else {
                // Clean white typed note sheet paired with the same note's sketches
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    BasicTextField(
                        value = uiState.activeBodyText,
                        onValueChange = onBodyChange,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            lineHeight = 25.sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { innerTextField ->
                            if (uiState.activeBodyText.isEmpty()) {
                                Text(
                                    text = "Start typing your note…",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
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
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete this note?") },
            text = { Text("This note and its handwritten strokes will be permanently removed from this device.") },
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
private fun ModeSegmentedPill(
    activeMode: EditorMode,
    onSelectMode: (EditorMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            ModePillItem(
                icon = NoteIcons.Pen,
                label = "Draw",
                selected = activeMode == EditorMode.DRAW,
                onClick = { onSelectMode(EditorMode.DRAW) }
            )
            ModePillItem(
                icon = NoteIcons.TextTool,
                label = "Text",
                selected = activeMode == EditorMode.TEXT,
                onClick = { onSelectMode(EditorMode.TEXT) }
            )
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
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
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
                ToolButton(
                    icon = NoteIcons.Pen,
                    label = "Pen",
                    selected = uiState.activeTool == DrawingTool.PEN,
                    onClick = { onSelectTool(DrawingTool.PEN) }
                )
                ToolButton(
                    icon = NoteIcons.Marker,
                    label = "Marker",
                    selected = uiState.activeTool == DrawingTool.MARKER,
                    onClick = { onSelectTool(DrawingTool.MARKER) }
                )
                ToolButton(
                    icon = NoteIcons.Highlighter,
                    label = "Highlight",
                    selected = uiState.activeTool == DrawingTool.HIGHLIGHTER,
                    onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) }
                )
                ToolButton(
                    icon = NoteIcons.Eraser,
                    label = "Eraser",
                    selected = uiState.activeTool == DrawingTool.ERASER,
                    onClick = { onSelectTool(DrawingTool.ERASER) }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!uiState.isEraserMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InkColorPalette.forEach { color ->
                            val isSelected = color == uiState.selectedColor
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 28.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.2f),
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectColor(color) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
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
