package com.mynotes.app.data

import androidx.compose.ui.graphics.Color
import androidx.ink.strokes.Stroke
import java.util.UUID

enum class EditorMode {
    DRAW,
    TEXT,
    CHECKLIST
}

enum class AttachmentType {
    NONE,
    PDF,
    IMAGE
}

enum class PdfViewMode(val label: String) {
    HORIZONTAL("Single page"),
    VERTICAL("Continuous")
}

enum class CanvasMode(val label: String) {
    PAGED("Pages"),
    INFINITE("Infinite")
}

enum class PageTemplate(val label: String) {
    PLAIN("Plain"),
    LINED("Lined"),
    GRID("Grid"),
    DOTTED("Dotted")
}

enum class PageColor(val label: String, val hex: Long, val isDark: Boolean = false) {
    WHITE("White", 0xFFFFFFFF),
    CREAM("Cream", 0xFFFDF8E7),
    SKY("Sky", 0xFFEEF6FF),
    MINT("Mint", 0xFFEEFAF2),
    BLUSH("Blush", 0xFFFDF1F4),
    DARK("Dark", 0xFF141A24, isDark = true);

    val color: Color get() = Color(hex)
    val contentColor: Color get() = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val mutedContentColor: Color get() = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280)
    val lineColor: Color get() = if (isDark) Color(0x2E94A3B8) else Color(0x242563EB)
    val dotColor: Color get() = if (isDark) Color(0x4794A3B8) else Color(0x33111827)
}

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val isDone: Boolean = false
)

data class NoteSummary(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val bodyText: String = "",
    val strokeCount: Int = 0,
    val checklistTotal: Int = 0,
    val checklistDone: Int = 0,
    val pageTemplate: PageTemplate = PageTemplate.PLAIN,
    val pageColor: PageColor = PageColor.WHITE,
    val canvasMode: CanvasMode = CanvasMode.PAGED,
    val notePageCount: Int = 1,
    val attachmentType: AttachmentType = AttachmentType.NONE,
    val attachmentPageCount: Int = 0,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val displayTitle: String
        get() = title.trim().ifEmpty {
            val firstLine = bodyText.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            when {
                !firstLine.isNullOrEmpty() -> firstLine.take(48)
                attachmentType == AttachmentType.PDF -> "PDF document"
                attachmentType == AttachmentType.IMAGE -> "Image note"
                checklistTotal > 0 -> "Checklist"
                strokeCount > 0 -> "Handwritten note"
                else -> "Untitled note"
            }
        }
}

data class NoteDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val bodyText: String = "",
    val pageTemplate: PageTemplate = PageTemplate.PLAIN,
    val pageColor: PageColor = PageColor.WHITE,
    val canvasMode: CanvasMode = CanvasMode.PAGED,
    val notePageCount: Int = 1,
    val lastPageIndex: Int = 0,
    val checklist: List<ChecklistItem> = emptyList(),
    val attachmentType: AttachmentType = AttachmentType.NONE,
    val attachmentFileName: String? = null,
    val attachmentPageCount: Int = 0,
    val pdfViewMode: PdfViewMode = PdfViewMode.VERTICAL,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pageStrokes: Map<Int, List<Stroke>> = emptyMap()
) {
    val totalStrokeCount: Int get() = pageStrokes.values.sumOf { it.size }

    val effectivePageCount: Int
        get() = when {
            attachmentType == AttachmentType.PDF && attachmentPageCount > 0 -> attachmentPageCount
            canvasMode == CanvasMode.INFINITE -> 1
            else -> maxOf(notePageCount, (pageStrokes.keys.maxOrNull() ?: 0) + 1, 1)
        }

    val isEffectivelyEmpty: Boolean
        get() = title.isBlank() &&
            bodyText.isBlank() &&
            attachmentType == AttachmentType.NONE &&
            totalStrokeCount == 0 &&
            checklist.all { it.text.isBlank() }
}
