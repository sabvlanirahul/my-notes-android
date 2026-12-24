package com.mynotes.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mynotes.app.data.AttachmentType
import com.mynotes.app.data.EditorMode
import com.mynotes.app.data.NoteSummary
import com.mynotes.app.ui.icons.NoteIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesListScreen(
    uiState: NotesUiState,
    onSearchChange: (String) -> Unit,
    onCreateNote: (EditorMode) -> Unit,
    onCreateInfiniteNote: () -> Unit,
    onOpenPenTestPage: () -> Unit,
    onImportPdf: () -> Unit,
    onImportImage: () -> Unit,
    onImportDocument: () -> Unit,
    onOpenNote: (String) -> Unit,
    onTogglePin: (NoteSummary) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    var isSearchVisible by remember { mutableStateOf(false) }
    var showImportMenu by remember { mutableStateOf(false) }
    var noteToDelete by remember { mutableStateOf<NoteSummary?>(null) }

    val notes = uiState.filteredNotes
    val pinnedNotes = remember(notes) { notes.filter { it.isPinned } }
    val otherNotes = remember(notes) { notes.filterNot { it.isPinned } }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    title = {
                        Column {
                            Text(text = "My Notes", fontWeight = FontWeight.Bold)
                            Text(
                                text = "${uiState.notes.size} ${if (uiState.notes.size == 1) "note" else "notes"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    actions = {
                        Box {
                            IconButton(onClick = { showImportMenu = true }) {
                                Icon(
                                    imageVector = NoteIcons.ImportFile,
                                    contentDescription = "Import or create special note"
                                )
                            }
                            DropdownMenu(
                                expanded = showImportMenu,
                                onDismissRequest = { showImportMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Import PDF") },
                                    leadingIcon = { Icon(NoteIcons.NoteDoc, null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showImportMenu = false
                                        onImportPdf()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import image") },
                                    leadingIcon = { Icon(NoteIcons.ImageIcon, null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showImportMenu = false
                                        onImportImage()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import text / Markdown / CSV") },
                                    leadingIcon = { Icon(NoteIcons.TextTool, null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showImportMenu = false
                                        onImportDocument()
                                    }
                                )
                                androidx.compose.material3.HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("New infinite canvas") },
                                    leadingIcon = { Icon(NoteIcons.Infinity, null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showImportMenu = false
                                        onCreateInfiniteNote()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Pen style test page") },
                                    leadingIcon = { Icon(NoteIcons.Pen, null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showImportMenu = false
                                        onOpenPenTestPage()
                                    }
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (isSearchVisible) {
                                    isSearchVisible = false
                                    onSearchChange("")
                                } else {
                                    isSearchVisible = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isSearchVisible) NoteIcons.Close else NoteIcons.Search,
                                contentDescription = if (isSearchVisible) "Close search" else "Search notes"
                            )
                        }
                    }
                )
                if (isSearchVisible) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search titles or text…") },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                    )
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onCreateNote(EditorMode.DRAW) },
                icon = { Icon(imageVector = NoteIcons.Plus, contentDescription = null) },
                text = { Text("New note") },
                modifier = Modifier.navigationBarsPadding()
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!uiState.isLoadingList && notes.isEmpty()) {
                EmptyNotesState(
                    hasSearch = uiState.searchQuery.isNotBlank(),
                    onCreateDraw = { onCreateNote(EditorMode.DRAW) },
                    onCreateText = { onCreateNote(EditorMode.TEXT) },
                    onImportPdf = onImportPdf
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (pinnedNotes.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            SectionHeader("Pinned")
                        }
                        items(pinnedNotes, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                onClick = { onOpenNote(note.id) },
                                onTogglePin = { onTogglePin(note) },
                                onDeleteRequest = { noteToDelete = note }
                            )
                        }
                    }

                    if (otherNotes.isNotEmpty()) {
                        if (pinnedNotes.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                SectionHeader("Notes")
                            }
                        }
                        items(otherNotes, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                onClick = { onOpenNote(note.id) },
                                onTogglePin = { onTogglePin(note) },
                                onDeleteRequest = { noteToDelete = note }
                            )
                        }
                    }
                }
            }
        }
    }

    noteToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            title = { Text("Delete note?") },
            text = { Text("\"${target.displayTitle}\" will be permanently deleted from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteNote(target.id)
                        noteToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { noteToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteCard(
    note: NoteSummary,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val cardBg = note.pageColor.color
    val titleColor = note.pageColor.contentColor
    val mutedColor = note.pageColor.mutedContentColor
    val chipBg = if (note.pageColor.isDark) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    }
    val chipFg = if (note.pageColor.isDark) {
        titleColor
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = note.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = NoteIcons.Pin,
                    contentDescription = if (note.isPinned) "Unpin" else "Pin",
                    tint = if (note.isPinned) MaterialTheme.colorScheme.primary else mutedColor.copy(alpha = 0.55f),
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(18.dp)
                        .clickable(onClick = onTogglePin)
                )
            }

            if (note.bodyText.isNotBlank()) {
                Text(
                    text = note.bodyText.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (note.attachmentType != AttachmentType.NONE || note.strokeCount > 0 || note.checklistTotal > 0) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (note.attachmentType == AttachmentType.PDF) {
                        Surface(shape = RoundedCornerShape(50), color = chipBg) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(NoteIcons.NoteDoc, null, tint = chipFg, modifier = Modifier.size(11.dp))
                                Text(
                                    text = if (note.attachmentPageCount > 1) "PDF · ${note.attachmentPageCount}p" else "PDF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chipFg
                                )
                            }
                        }
                    } else if (note.attachmentType == AttachmentType.IMAGE) {
                        Surface(shape = RoundedCornerShape(50), color = chipBg) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(NoteIcons.ImageIcon, null, tint = chipFg, modifier = Modifier.size(11.dp))
                                Text("Image", style = MaterialTheme.typography.labelSmall, color = chipFg)
                            }
                        }
                    }
                    if (note.strokeCount > 0) {
                        Surface(shape = RoundedCornerShape(50), color = chipBg) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(NoteIcons.Pen, null, tint = chipFg, modifier = Modifier.size(11.dp))
                                Text("${note.strokeCount}", style = MaterialTheme.typography.labelSmall, color = chipFg)
                            }
                        }
                    }
                    if (note.checklistTotal > 0) {
                        Surface(shape = RoundedCornerShape(50), color = chipBg) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(NoteIcons.Checklist, null, tint = chipFg, modifier = Modifier.size(11.dp))
                                Text("${note.checklistDone}/${note.checklistTotal}", style = MaterialTheme.typography.labelSmall, color = chipFg)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatNoteDate(note.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor
                )
                Icon(
                    imageVector = NoteIcons.Trash,
                    contentDescription = "Delete note",
                    tint = mutedColor.copy(alpha = 0.75f),
                    modifier = Modifier
                        .size(17.dp)
                        .clickable(onClick = onDeleteRequest)
                )
            }
        }
    }
}

@Composable
private fun EmptyNotesState(
    hasSearch: Boolean,
    onCreateDraw: () -> Unit,
    onCreateText: () -> Unit,
    onImportPdf: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = NoteIcons.NoteDoc,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (hasSearch) "No matching notes" else "No notes yet",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasSearch) {
                "Try searching for a different word."
            } else {
                "Start a sketch, typed note, or import a PDF or document."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasSearch) {
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickChip("Sketch", NoteIcons.Pen, true, onCreateDraw)
                QuickChip("Text", NoteIcons.TextTool, false, onCreateText)
                QuickChip("PDF", NoteIcons.ImportFile, false, onImportPdf)
            }
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (primary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        val fg = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
            Text(label, color = fg, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun formatNoteDate(timestamp: Long): String {
    val diffMs = System.currentTimeMillis() - timestamp
    val min = diffMs / 60_000L
    return when {
        min < 1L -> "Just now"
        min < 60L -> "${min}m ago"
        min < 60L * 24L -> "${min / 60L}h ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
    }
}
