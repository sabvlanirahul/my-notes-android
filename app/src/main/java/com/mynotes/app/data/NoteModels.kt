package com.mynotes.app.data

import androidx.ink.strokes.Stroke
import java.util.UUID

enum class EditorMode {
    DRAW,
    TEXT
}

data class NoteSummary(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val bodyText: String = "",
    val strokeCount: Int = 0,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val displayTitle: String
        get() = title.trim().ifEmpty {
            val firstLine = bodyText.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            when {
                !firstLine.isNullOrEmpty() -> firstLine.take(48)
                strokeCount > 0 -> "Handwritten note"
                else -> "Untitled note"
            }
        }

    val isEffectivelyEmpty: Boolean
        get() = title.isBlank() && bodyText.isBlank() && strokeCount == 0
}

data class NoteDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val bodyText: String = "",
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val strokes: List<Stroke> = emptyList()
) {
    fun toSummary(): NoteSummary = NoteSummary(
        id = id,
        title = title,
        bodyText = bodyText,
        strokeCount = strokes.size,
        isPinned = isPinned,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
