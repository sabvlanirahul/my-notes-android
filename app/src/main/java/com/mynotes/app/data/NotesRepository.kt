package com.mynotes.app.data

import android.content.Context
import android.util.Base64
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.StockBrushes
import androidx.ink.storage.decode
import androidx.ink.storage.encode
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInputBatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Atomic local file repository for notes, checklists, page styles, and Jetpack Ink vector strokes.
 * Backwards-compatible with Step 3 JSON notes via safe `opt*` defaults.
 */
class NotesRepository(context: Context) {

    private val notesDir: File = File(context.applicationContext.filesDir, "notes").apply {
        if (!exists()) mkdirs()
    }

    private val saveMutex = Mutex()

    private val stockBrushToKey: Map<BrushFamily, String> = mapOf(
        StockBrushes.pressurePen() to KEY_PRESSURE_PEN,
        StockBrushes.marker() to KEY_MARKER,
        StockBrushes.highlighter() to KEY_HIGHLIGHTER,
        StockBrushes.dashedLine() to KEY_DASHED_LINE
    )

    private val keyToStockBrush: Map<String, BrushFamily> = stockBrushToKey.entries
        .associate { (family, key) -> key to family }

    suspend fun listNotes(): List<NoteSummary> = withContext(Dispatchers.IO) {
        val files = notesDir.listFiles { f -> f.isFile && f.extension == "json" } ?: return@withContext emptyList()
        files.mapNotNull { file ->
            runCatching {
                val json = JSONObject(file.readText(Charsets.UTF_8))
                val checklistArr = json.optJSONArray("checklist") ?: JSONArray()
                var doneCount = 0
                for (i in 0 until checklistArr.length()) {
                    if (checklistArr.optJSONObject(i)?.optBoolean("isDone", false) == true) {
                        doneCount++
                    }
                }
                NoteSummary(
                    id = json.getString("id"),
                    title = json.optString("title", ""),
                    bodyText = json.optString("bodyText", ""),
                    strokeCount = json.optJSONArray("strokes")?.length() ?: 0,
                    checklistTotal = checklistArr.length(),
                    checklistDone = doneCount,
                    pageTemplate = parseTemplate(json.optString("pageTemplate", PageTemplate.PLAIN.name)),
                    pageColor = parseColor(json.optString("pageColor", PageColor.WHITE.name)),
                    isPinned = json.optBoolean("isPinned", false),
                    createdAt = json.optLong("createdAt", file.lastModified()),
                    updatedAt = json.optLong("updatedAt", file.lastModified())
                )
            }.getOrNull()
        }.sortedWith(compareByDescending<NoteSummary> { it.isPinned }.thenByDescending { it.updatedAt })
    }

    suspend fun loadNote(id: String): NoteDocument? = withContext(Dispatchers.IO) {
        val file = noteFile(id)
        if (!file.exists()) return@withContext null
        runCatching {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            val strokesJson = json.optJSONArray("strokes") ?: JSONArray()
            val strokes = buildList {
                for (i in 0 until strokesJson.length()) {
                    val strokeObj = strokesJson.optJSONObject(i) ?: continue
                    deserializeStroke(strokeObj)?.let(::add)
                }
            }
            val checklistJson = json.optJSONArray("checklist") ?: JSONArray()
            val checklist = buildList {
                for (i in 0 until checklistJson.length()) {
                    val itemObj = checklistJson.optJSONObject(i) ?: continue
                    add(
                        ChecklistItem(
                            id = itemObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            text = itemObj.optString("text", ""),
                            isDone = itemObj.optBoolean("isDone", false)
                        )
                    )
                }
            }
            NoteDocument(
                id = json.getString("id"),
                title = json.optString("title", ""),
                bodyText = json.optString("bodyText", ""),
                pageTemplate = parseTemplate(json.optString("pageTemplate", PageTemplate.PLAIN.name)),
                pageColor = parseColor(json.optString("pageColor", PageColor.WHITE.name)),
                checklist = checklist,
                isPinned = json.optBoolean("isPinned", false),
                createdAt = json.optLong("createdAt", file.lastModified()),
                updatedAt = json.optLong("updatedAt", file.lastModified()),
                strokes = strokes
            )
        }.getOrNull()
    }

    suspend fun saveNote(document: NoteDocument): Unit = withContext(Dispatchers.IO) {
        saveMutex.withLock {
            if (!notesDir.exists()) notesDir.mkdirs()
            val strokesArray = JSONArray()
            document.strokes.forEach { stroke ->
                serializeStroke(stroke)?.let(strokesArray::put)
            }
            val checklistArray = JSONArray()
            document.checklist.forEach { item ->
                checklistArray.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("text", item.text)
                        put("isDone", item.isDone)
                    }
                )
            }
            val root = JSONObject().apply {
                put("id", document.id)
                put("title", document.title)
                put("bodyText", document.bodyText)
                put("pageTemplate", document.pageTemplate.name)
                put("pageColor", document.pageColor.name)
                put("checklist", checklistArray)
                put("isPinned", document.isPinned)
                put("createdAt", document.createdAt)
                put("updatedAt", document.updatedAt)
                put("strokes", strokesArray)
            }

            val target = noteFile(document.id)
            val temp = File(notesDir, "${document.id}.json.tmp")
            temp.writeText(root.toString(), Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                target.writeText(root.toString(), Charsets.UTF_8)
                temp.delete()
            }
        }
    }

    suspend fun deleteNote(id: String): Unit = withContext(Dispatchers.IO) {
        saveMutex.withLock {
            val file = noteFile(id)
            if (file.exists()) file.delete()
        }
    }

    suspend fun setPinned(id: String, pinned: Boolean): Unit = withContext(Dispatchers.IO) {
        val existing = loadNote(id) ?: return@withContext
        saveNote(existing.copy(isPinned = pinned, updatedAt = System.currentTimeMillis()))
    }

    private fun parseTemplate(raw: String): PageTemplate =
        PageTemplate.entries.firstOrNull { it.name == raw } ?: PageTemplate.PLAIN

    private fun parseColor(raw: String): PageColor =
        PageColor.entries.firstOrNull { it.name == raw } ?: PageColor.WHITE

    private fun noteFile(id: String): File {
        val safeId = id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(notesDir, "$safeId.json")
    }

    private fun serializeStroke(stroke: Stroke): JSONObject? = runCatching {
        val bytes = ByteArrayOutputStream().use { out ->
            stroke.inputs.encode(out)
            out.toByteArray()
        }
        val familyKey = stockBrushToKey[stroke.brush.family] ?: KEY_PRESSURE_PEN
        JSONObject().apply {
            put("inputs", Base64.encodeToString(bytes, Base64.NO_WRAP))
            put("family", familyKey)
            put("colorLong", stroke.brush.colorLong)
            put("size", stroke.brush.size.toDouble())
            put("epsilon", stroke.brush.epsilon.toDouble())
        }
    }.getOrNull()

    private fun deserializeStroke(obj: JSONObject): Stroke? = runCatching {
        val encoded = obj.getString("inputs")
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        val inputs = ByteArrayInputStream(bytes).use { input ->
            StrokeInputBatch.decode(input)
        }
        val familyKey = obj.optString("family", KEY_PRESSURE_PEN)
        val family = keyToStockBrush[familyKey] ?: StockBrushes.pressurePen()
        val colorLong = obj.getLong("colorLong")
        val size = obj.getDouble("size").toFloat().coerceAtLeast(1f)
        val epsilon = obj.getDouble("epsilon").toFloat().coerceIn(0.01f, size)
        val brush = Brush.createWithColorLong(
            family = family,
            colorLong = colorLong,
            size = size,
            epsilon = epsilon
        )
        Stroke(brush = brush, inputs = inputs)
    }.getOrNull()

    companion object {
        private const val KEY_PRESSURE_PEN = "pressure_pen"
        private const val KEY_MARKER = "marker"
        private const val KEY_HIGHLIGHTER = "highlighter"
        private const val KEY_DASHED_LINE = "dashed_line"
    }
}
