package com.mynotes.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.graphics.withSave
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.mynotes.app.ui.CustomBrushTextureStore
import com.mynotes.app.ui.NoteBrushes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Exports notes, typed content, checklists, and annotated PDF pages to shareable
 * PNG images or flattened multi-page PDF files via Android's built-in PdfDocument
 * and FileProvider (zero external dependencies).
 */
class NoteExporter(
    private val context: Context,
    private val importer: DocumentImporter,
    private val textureStore: CustomBrushTextureStore
) {
    private val exportsDir: File = File(context.applicationContext.cacheDir, "exports").apply {
        if (!exists()) mkdirs()
    }

    suspend fun exportCurrentPageAsPng(
        doc: NoteDocument,
        pageIndex: Int,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): File = withContext(Dispatchers.IO) {
        if (!exportsDir.exists()) exportsDir.mkdirs()
        val w = viewportWidthPx.coerceIn(720, 1800)
        val h = viewportHeightPx.coerceIn(720, 2800)
        val bitmap = renderPageToBitmap(doc, pageIndex, w, h)
        val fileName = "${safeFileName(doc.title.ifBlank { "MyNote" })}_p${pageIndex + 1}.png"
        val outFile = File(exportsDir, fileName)
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
        outFile
    }

    suspend fun exportNoteAsPdf(
        doc: NoteDocument,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): File = withContext(Dispatchers.IO) {
        if (!exportsDir.exists()) exportsDir.mkdirs()
        val pdfDoc = PdfDocument()
        try {
            val totalPages = if (doc.attachmentType == AttachmentType.PDF && doc.attachmentPageCount > 0) {
                doc.attachmentPageCount
            } else {
                1
            }
            val w = viewportWidthPx.coerceIn(720, 1440)
            for (pageIdx in 0 until totalPages) {
                val h = if (doc.attachmentType == AttachmentType.PDF && doc.attachmentFileName != null) {
                    val ratios = importer.getPdfPageAspectRatios(doc.attachmentFileName)
                    val ratio = ratios.getOrElse(pageIdx) { 0.707f }.coerceIn(0.4f, 2.5f)
                    (w / ratio).toInt().coerceIn(480, 2400)
                } else {
                    viewportHeightPx.coerceIn(960, 2200)
                }
                val pageBmp = renderPageToBitmap(doc, pageIdx, w, h)
                val info = PdfDocument.PageInfo.Builder(w, h, pageIdx + 1).create()
                val pdfPage = pdfDoc.startPage(info)
                pdfPage.canvas.drawBitmap(pageBmp, 0f, 0f, null)
                pdfDoc.finishPage(pdfPage)
                pageBmp.recycle()
            }
            val fileName = "${safeFileName(doc.title.ifBlank { "MyNote" })}.pdf"
            val outFile = File(exportsDir, fileName)
            FileOutputStream(outFile).use { out -> pdfDoc.writeTo(out) }
            outFile
        } finally {
            pdfDoc.close()
        }
    }

    fun shareFile(file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private suspend fun renderPageToBitmap(
        doc: NoteDocument,
        pageIndex: Int,
        widthPx: Int,
        heightPx: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Background paper tint
        canvas.drawColor(doc.pageColor.hex.toInt())

        // 2. Imported PDF page / image background
        val fileName = doc.attachmentFileName
        val bgBmp = when {
            doc.attachmentType == AttachmentType.PDF && fileName != null ->
                importer.renderPdfPage(fileName, pageIndex, widthPx)
            doc.attachmentType == AttachmentType.IMAGE && fileName != null ->
                importer.loadImageBitmap(fileName, widthPx)
            else -> null
        }

        if (bgBmp != null && !bgBmp.isRecycled) {
            val scale = widthPx.toFloat() / bgBmp.width.coerceAtLeast(1).toFloat()
            val drawH = bgBmp.height * scale
            val dst = android.graphics.RectF(0f, 0f, widthPx.toFloat(), drawH)
            canvas.drawBitmap(bgBmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            drawPaperTemplate(canvas, doc.pageTemplate, doc.pageColor, widthPx, heightPx)
        }

        // 3. Optional typed body text & checklist on page 0
        if (pageIndex == 0 && (doc.bodyText.isNotBlank() || doc.checklist.any { it.text.isNotBlank() })) {
            drawTextAndChecklist(canvas, doc, widthPx)
        }

        // 4. Ink strokes via CanvasStrokeRenderer (auto software path fallback)
        val strokes: List<Stroke> = doc.pageStrokes[pageIndex].orEmpty()
        if (strokes.isNotEmpty()) {
            val renderer = CanvasStrokeRenderer.create(textureStore)
            val matrix = Matrix()
            val multiplyPaint = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            }
            for (i in strokes.indices) {
                val stroke = strokes[i]
                if (NoteBrushes.isHighlighterFamily(stroke.brush.family) && !doc.pageColor.isDark) {
                    val saveCount = canvas.saveLayer(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), multiplyPaint)
                    canvas.withSave {
                        renderer.draw(canvas = this, stroke = stroke, strokeToScreenTransform = matrix)
                    }
                    canvas.restoreToCount(saveCount)
                } else {
                    canvas.withSave {
                        renderer.draw(canvas = this, stroke = stroke, strokeToScreenTransform = matrix)
                    }
                }
            }
        }
        return bitmap
    }

    private fun drawPaperTemplate(canvas: Canvas, template: PageTemplate, pageColor: PageColor, w: Int, h: Int) {
        val linePaint = Paint().apply {
            color = if (pageColor.isDark) Color.argb(46, 148, 163, 184) else Color.argb(36, 37, 99, 235)
            strokeWidth = 2f
        }
        val dotPaint = Paint().apply {
            color = if (pageColor.isDark) Color.argb(72, 148, 163, 184) else Color.argb(52, 17, 24, 39)
            style = Paint.Style.FILL
        }
        val step = 64f
        when (template) {
            PageTemplate.PLAIN -> Unit
            PageTemplate.LINED -> {
                var y = step * 1.5f
                while (y < h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, linePaint)
                    y += step
                }
            }
            PageTemplate.GRID -> {
                var x = step
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h.toFloat(), linePaint)
                    x += step
                }
                var y = step
                while (y < h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, linePaint)
                    y += step
                }
            }
            PageTemplate.DOTTED -> {
                var y = step
                while (y < h) {
                    var x = step
                    while (x < w) {
                        canvas.drawCircle(x, y, 3.5f, dotPaint)
                        x += step
                    }
                    y += step
                }
            }
        }
    }

    private fun drawTextAndChecklist(canvas: Canvas, doc: NoteDocument, widthPx: Int) {
        val contentText = buildString {
            if (doc.title.isNotBlank()) {
                appendLine(doc.title)
                appendLine()
            }
            if (doc.bodyText.isNotBlank()) {
                appendLine(doc.bodyText)
                appendLine()
            }
            doc.checklist.filter { it.text.isNotBlank() }.forEach { item ->
                appendLine(if (item.isDone) "☑ ${item.text}" else "☐ ${item.text}")
            }
        }.trim()
        if (contentText.isEmpty()) return

        val pad = 48
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (doc.pageColor.isDark) Color.rgb(243, 244, 246) else Color.rgb(17, 24, 39)
            textSize = 36f
        }
        val layout = StaticLayout.Builder
            .obtain(contentText, 0, contentText.length, textPaint, (widthPx - pad * 2).coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(8f, 1.15f)
            .build()
        canvas.withSave {
            translate(pad.toFloat(), pad.toFloat())
            layout.draw(this)
        }
    }

    private fun safeFileName(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").take(42).ifBlank { "MyNote" }
}
