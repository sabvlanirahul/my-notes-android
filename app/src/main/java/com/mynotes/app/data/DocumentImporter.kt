package com.mynotes.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed class ImportedDocumentResult {
    data class Pdf(
        val displayName: String,
        val storedFileName: String,
        val pageCount: Int
    ) : ImportedDocumentResult()

    data class ImageDoc(
        val displayName: String,
        val storedFileName: String
    ) : ImportedDocumentResult()

    data class TextDoc(
        val displayName: String,
        val text: String
    ) : ImportedDocumentResult()

    data class Failure(val reason: String) : ImportedDocumentResult()
}

/**
 * Handles importing PDFs, images, and text/Markdown documents via Android's
 * Storage Access Framework (no storage runtime permission required).
 */
class DocumentImporter(context: Context) {

    private val appContext = context.applicationContext
    val importsDir: File = File(appContext.filesDir, "imports").apply {
        if (!exists()) mkdirs()
    }

    private val pdfMutex = Mutex()
    private val cacheSizeKb: Int = minOf(
        48 * 1024,
        (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt()
    ).coerceAtLeast(16 * 1024)
    private val pageCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val aspectRatioCache = mutableMapOf<String, List<Float>>()

    private val rendererLock = Any()

    // Reusable active PdfRenderer so scrolling 100+ page PDFs never re-parses the file header per page
    private var activeRendererFileName: String? = null
    private var activePfd: ParcelFileDescriptor? = null
    private var activeRenderer: PdfRenderer? = null

    fun resolveFile(storedFileName: String?): File? {
        if (storedFileName.isNullOrBlank()) return null
        val f = File(importsDir, storedFileName)
        return if (f.exists()) f else null
    }

    fun closeActiveRenderer() = synchronized(rendererLock) {
        runCatching { activeRenderer?.close() }
        runCatching { activePfd?.close() }
        activeRenderer = null
        activePfd = null
        activeRendererFileName = null
    }

    private fun obtainRenderer(storedFileName: String): PdfRenderer? = synchronized(rendererLock) {
        if (activeRendererFileName == storedFileName && activeRenderer != null) {
            return activeRenderer
        }
        closeActiveRenderer()
        val file = resolveFile(storedFileName) ?: return null
        return runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            activePfd = pfd
            activeRenderer = renderer
            activeRendererFileName = storedFileName
            renderer
        }.getOrNull()
    }

    fun getCachedPdfPageBitmap(
        storedFileName: String,
        pageIndex: Int,
        preferredWidthPx: Int = 1440
    ): Bitmap? {
        val bucketWidth = bucketWidth(preferredWidthPx)
        pageCache.get("$storedFileName#$pageIndex#$bucketWidth")?.let { if (!it.isRecycled) return it }
        // Fallback: return any cached resolution for instant flicker-free display while sharpening
        val prefix = "$storedFileName#$pageIndex#"
        return pageCache.snapshot().entries
            .firstOrNull { it.key.startsWith(prefix) && !it.value.isRecycled }
            ?.value
    }

    private fun bucketWidth(rawPx: Int): Int = when {
        rawPx <= 1150 -> 1080
        rawPx <= 1650 -> 1440
        rawPx <= 2200 -> 1920
        else -> 2560
    }

    fun duplicateFile(storedFileName: String?, newNoteId: String): String? {
        val src = resolveFile(storedFileName) ?: return null
        val ext = src.extension.ifBlank { "pdf" }
        val newName = "${sanitize(newNoteId)}_${System.currentTimeMillis() % 10000}.$ext"
        val dst = File(importsDir, newName)
        return runCatching {
            src.copyTo(dst, overwrite = true)
            newName
        }.getOrNull()
    }

    fun deleteFile(storedFileName: String?) {
        if (storedFileName.isNullOrBlank()) return
        if (activeRendererFileName == storedFileName) {
            closeActiveRenderer()
        }
        val f = File(importsDir, storedFileName)
        if (f.exists()) f.delete()
        aspectRatioCache.remove(storedFileName)
        val prefix = "$storedFileName#"
        pageCache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { pageCache.remove(it) }
    }

    suspend fun importFromUri(noteId: String, uri: Uri): ImportedDocumentResult = withContext(Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver
            val mimeType = resolver.getType(uri)?.lowercase().orEmpty()
            val displayName = queryDisplayName(uri) ?: "Imported document"
            val ext = displayName.substringAfterLast('.', "").lowercase()

            when {
                mimeType == "application/pdf" || ext == "pdf" -> importPdf(noteId, uri, displayName)
                mimeType.startsWith("image/") || ext in IMAGE_EXTENSIONS -> importImage(noteId, uri, displayName, ext)
                mimeType.startsWith("text/") || ext in TEXT_EXTENSIONS -> importText(uri, displayName)
                else -> {
                    val sample = resolver.openInputStream(uri)?.use { input ->
                        val buf = ByteArray(256)
                        val count = input.read(buf)
                        if (count > 0) buf.copyOf(count) else ByteArray(0)
                    } ?: ByteArray(0)
                    val looksBinary = sample.any { it.toInt() == 0 }
                    if (looksBinary) {
                        ImportedDocumentResult.Failure("Unsupported file type ($displayName). Try PDF, image, TXT, MD, or CSV.")
                    } else {
                        importText(uri, displayName)
                    }
                }
            }
        } catch (e: Exception) {
            ImportedDocumentResult.Failure(e.message ?: "Could not import document.")
        }
    }

    private fun importPdf(noteId: String, uri: Uri, displayName: String): ImportedDocumentResult {
        if (!importsDir.exists()) importsDir.mkdirs()
        val fileName = "${sanitize(noteId)}.pdf"
        val dest = File(importsDir, fileName)
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: return ImportedDocumentResult.Failure("Could not open PDF stream.")

        val pageCount = ParcelFileDescriptor.open(dest, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer -> renderer.pageCount }
        }
        if (pageCount <= 0) {
            dest.delete()
            return ImportedDocumentResult.Failure("The selected PDF has no pages.")
        }
        clearCacheFor(fileName)
        return ImportedDocumentResult.Pdf(
            displayName = displayName.removeSuffixIgnoreCase(".pdf"),
            storedFileName = fileName,
            pageCount = pageCount
        )
    }

    private fun importImage(noteId: String, uri: Uri, displayName: String, ext: String): ImportedDocumentResult {
        if (!importsDir.exists()) importsDir.mkdirs()
        val safeExt = ext.takeIf { it in IMAGE_EXTENSIONS } ?: "jpg"
        val fileName = "${sanitize(noteId)}_img.$safeExt"
        val dest = File(importsDir, fileName)
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: return ImportedDocumentResult.Failure("Could not open image stream.")

        clearCacheFor(fileName)
        return ImportedDocumentResult.ImageDoc(
            displayName = displayName.substringBeforeLast('.').ifBlank { "Image note" },
            storedFileName = fileName
        )
    }

    private fun clearCacheFor(storedFileName: String) {
        if (activeRendererFileName == storedFileName) {
            closeActiveRenderer()
        }
        aspectRatioCache.remove(storedFileName)
        val prefix = "$storedFileName#"
        pageCache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { pageCache.remove(it) }
    }

    suspend fun getPdfPageAspectRatios(storedFileName: String): List<Float> = withContext(Dispatchers.IO) {
        aspectRatioCache[storedFileName]?.let { return@withContext it }
        pdfMutex.withLock {
            aspectRatioCache[storedFileName]?.let { return@withLock it }
            val renderer = obtainRenderer(storedFileName) ?: return@withLock emptyList()
            val ratios = runCatching {
                List(renderer.pageCount) { idx ->
                    renderer.openPage(idx).use { page ->
                        (page.width.toFloat() / page.height.coerceAtLeast(1).toFloat())
                            .coerceIn(0.38f, 2.6f)
                    }
                }
            }.getOrDefault(emptyList())
            if (ratios.isNotEmpty()) aspectRatioCache[storedFileName] = ratios
            ratios
        }
    }

    private fun importText(uri: Uri, displayName: String): ImportedDocumentResult {
        val text = appContext.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: return ImportedDocumentResult.Failure("Could not read text document.")

        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "Imported note" }
        return ImportedDocumentResult.TextDoc(
            displayName = cleanTitle,
            text = text.take(MAX_TEXT_CHARS)
        )
    }

    suspend fun renderPdfPage(
        storedFileName: String,
        pageIndex: Int,
        targetWidthPx: Int = 1440
    ): Bitmap? = withContext(Dispatchers.IO) {
        val safeWidth = bucketWidth(targetWidthPx.coerceIn(720, 2600))
        val cacheKey = "$storedFileName#$pageIndex#$safeWidth"
        pageCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        pdfMutex.withLock {
            pageCache.get(cacheKey)?.let { if (!it.isRecycled) return@withLock it }
            val renderer = obtainRenderer(storedFileName) ?: return@withLock null
            if (pageIndex !in 0 until renderer.pageCount) return@withLock null
            runCatching {
                renderer.openPage(pageIndex).use { page ->
                    val scale = safeWidth.toFloat() / page.width.coerceAtLeast(1).toFloat()
                    val outW = safeWidth
                    val outH = (page.height * scale).toInt().coerceIn(200, 3800)
                    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pageCache.put(cacheKey, bitmap)
                    bitmap
                }
            }.getOrNull()
        }
    }

    suspend fun loadImageBitmap(storedFileName: String, maxWidthPx: Int = 1440): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "$storedFileName#img#$maxWidthPx"
        pageCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }
        val file = resolveFile(storedFileName) ?: return@withContext null
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxWidthPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            if (bmp != null) pageCache.put(cacheKey, bmp)
            bmp
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun sanitize(id: String): String = id.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    private fun String.removeSuffixIgnoreCase(suffix: String): String =
        if (endsWith(suffix, ignoreCase = true)) dropLast(suffix.length) else this

    companion object {
        private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "bmp")
        private val TEXT_EXTENSIONS = setOf("txt", "md", "markdown", "csv", "log", "json", "xml", "kt", "py")
        private const val MAX_TEXT_CHARS = 120_000
    }
}
