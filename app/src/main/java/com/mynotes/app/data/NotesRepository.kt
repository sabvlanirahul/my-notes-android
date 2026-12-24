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
import com.mynotes.app.ui.NoteBrushes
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
 * Atomic local file repository supporting per-page Jetpack Ink strokes, PDF/Image
 * attachment metadata, PDF scroll orientation, checklists, and page styles.
 * Backwards-compatible with older notes and stock brushes.
 */
class NotesRepository(context: Context, private val importer: DocumentImporter? = null) {

    private val notesDir: File = File(context.applicationContext.filesDir, "notes").apply {
        if (!exists()) mkdirs()
    }

    private val saveMutex = Mutex()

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
                val totalStrokes = countTotalStrokes(json)
                val attType = parseAttachmentType(json.optString("attachmentType", AttachmentType.NONE.name))
                NoteSummary(
                    id = json.getString("id"),
                    title = json.optString("title", ""),
                    bodyText = json.optString("bodyText", ""),
                    strokeCount = totalStrokes,
                    checklistTotal = checklistArr.length(),
                    checklistDone = doneCount,
                    pageTemplate = parseTemplate(json.optString("pageTemplate", PageTemplate.PLAIN.name)),
                    pageColor = parseColor(json.optString("pageColor", PageColor.WHITE.name)),
                    canvasMode = parseCanvasMode(json.optString("canvasMode", CanvasMode.PAGED.name)),
                    notePageCount = json.optInt("notePageCount", 1).coerceAtLeast(1),
                    attachmentType = attType,
                    attachmentPageCount = json.optInt("attachmentPageCount", 0),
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
            val pageStrokesMap = parsePageStrokes(json)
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
            val attFileName = json.optString("attachmentFileName", "").takeIf { it.isNotBlank() }
            val inferredPages = maxOf(
                json.optInt("notePageCount", 1),
                (pageStrokesMap.keys.maxOrNull() ?: 0) + 1,
                1
            )
            NoteDocument(
                id = json.getString("id"),
                title = json.optString("title", ""),
                bodyText = json.optString("bodyText", ""),
                pageTemplate = parseTemplate(json.optString("pageTemplate", PageTemplate.PLAIN.name)),
                pageColor = parseColor(json.optString("pageColor", PageColor.WHITE.name)),
                canvasMode = parseCanvasMode(json.optString("canvasMode", CanvasMode.PAGED.name)),
                notePageCount = inferredPages,
                lastPageIndex = json.optInt("lastPageIndex", 0).coerceAtLeast(0),
                checklist = checklist,
                attachmentType = parseAttachmentType(json.optString("attachmentType", AttachmentType.NONE.name)),
                attachmentFileName = attFileName,
                attachmentPageCount = json.optInt("attachmentPageCount", 0),
                pdfViewMode = parsePdfViewMode(json.optString("pdfViewMode", PdfViewMode.VERTICAL.name)),
                isPinned = json.optBoolean("isPinned", false),
                createdAt = json.optLong("createdAt", file.lastModified()),
                updatedAt = json.optLong("updatedAt", file.lastModified()),
                pageStrokes = pageStrokesMap
            )
        }.getOrNull()
    }

    suspend fun saveNote(document: NoteDocument): Unit = withContext(Dispatchers.IO) {
        saveMutex.withLock {
            if (!notesDir.exists()) notesDir.mkdirs()

            val pageStrokesObj = JSONObject()
            document.pageStrokes.forEach { (pageIdx, strokes) ->
                if (strokes.isNotEmpty()) {
                    val arr = JSONArray()
                    strokes.forEach { stroke -> serializeStroke(stroke)?.let(arr::put) }
                    pageStrokesObj.put(pageIdx.toString(), arr)
                }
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
                put("canvasMode", document.canvasMode.name)
                put("notePageCount", document.effectivePageCount)
                put("lastPageIndex", document.lastPageIndex)
                put("checklist", checklistArray)
                put("attachmentType", document.attachmentType.name)
                put("attachmentFileName", document.attachmentFileName ?: "")
                put("attachmentPageCount", document.attachmentPageCount)
                put("pdfViewMode", document.pdfViewMode.name)
                put("isPinned", document.isPinned)
                put("createdAt", document.createdAt)
                put("updatedAt", document.updatedAt)
                put("pageStrokes", pageStrokesObj)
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
        val attachmentToDelete = runCatching {
            val file = noteFile(id)
            if (file.exists()) JSONObject(file.readText(Charsets.UTF_8)).optString("attachmentFileName", "") else ""
        }.getOrNull()

        saveMutex.withLock {
            val file = noteFile(id)
            if (file.exists()) file.delete()
        }
        importer?.deleteFile(attachmentToDelete)
    }

    suspend fun setPinned(id: String, pinned: Boolean): Unit = withContext(Dispatchers.IO) {
        val existing = loadNote(id) ?: return@withContext
        saveNote(existing.copy(isPinned = pinned, updatedAt = System.currentTimeMillis()))
    }

    private fun countTotalStrokes(json: JSONObject): Int {
        val pagesObj = json.optJSONObject("pageStrokes")
        if (pagesObj != null) {
            var total = 0
            val keys = pagesObj.keys()
            while (keys.hasNext()) {
                total += pagesObj.optJSONArray(keys.next())?.length() ?: 0
            }
            return total
        }
        return json.optJSONArray("strokes")?.length() ?: 0
    }

    private fun parsePageStrokes(json: JSONObject): Map<Int, List<Stroke>> {
        val pagesObj = json.optJSONObject("pageStrokes")
        if (pagesObj != null) {
            val map = mutableMapOf<Int, List<Stroke>>()
            val keys = pagesObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val pageIdx = key.toIntOrNull() ?: continue
                val arr = pagesObj.optJSONArray(key) ?: continue
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { deserializeStroke(it)?.let(::add) }
                    }
                }
                if (list.isNotEmpty()) map[pageIdx] = list
            }
            return map
        }
        // Backwards compatibility with Step 3–5 single-page "strokes" array
        val legacy = json.optJSONArray("strokes") ?: return emptyMap()
        val list = buildList {
            for (i in 0 until legacy.length()) {
                legacy.optJSONObject(i)?.let { deserializeStroke(it)?.let(::add) }
            }
        }
        return if (list.isNotEmpty()) mapOf(0 to list) else emptyMap()
    }

    private fun parseTemplate(raw: String): PageTemplate =
        PageTemplate.entries.firstOrNull { it.name == raw } ?: PageTemplate.PLAIN

    private fun parseColor(raw: String): PageColor =
        PageColor.entries.firstOrNull { it.name == raw } ?: PageColor.WHITE

    private fun parseAttachmentType(raw: String): AttachmentType =
        AttachmentType.entries.firstOrNull { it.name == raw } ?: AttachmentType.NONE

    private fun parsePdfViewMode(raw: String): PdfViewMode =
        PdfViewMode.entries.firstOrNull { it.name == raw } ?: PdfViewMode.VERTICAL

    private fun parseCanvasMode(raw: String): CanvasMode =
        CanvasMode.entries.firstOrNull { it.name == raw } ?: CanvasMode.PAGED

    private fun noteFile(id: String): File {
        val safeId = id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(notesDir, "$safeId.json")
    }

    private fun serializeStroke(stroke: Stroke): JSONObject? = runCatching {
        val bytes = ByteArrayOutputStream().use { out ->
            stroke.inputs.encode(out)
            out.toByteArray()
        }
        val familyKey = NoteBrushes.familyToKey[stroke.brush.family] ?: NoteBrushes.KEY_FOUNTAIN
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
        val family = NoteBrushes.keyToFamily[familyKey] ?: StockBrushes.pressurePen()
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
    }
}
