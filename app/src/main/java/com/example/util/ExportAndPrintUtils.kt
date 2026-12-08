package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.Farm
import java.io.File
import java.io.FileOutputStream

object ExportAndPrintUtils {

    fun saveBitmapToGalleryOrShare(context: Context, bitmap: Bitmap, fileName: String): Result<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "$fileName.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GauMitra")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    return Result.success("Saved QR label to Pictures/GauMitra/$fileName.png")
                }
            }
            shareBitmap(context, bitmap, fileName)
            Result.success("Opened share sheet for QR label")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareBitmap(context: Context, bitmap: Bitmap, fileName: String) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "$fileName.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share QR Label"))
    }

    fun shareCsv(context: Context, fileName: String, csvContent: String): Result<Unit> {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(csvContent)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export CSV Report"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun printBitmapLabel(context: Context, bitmap: Bitmap, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                private var pdfDocument: PrintedPdfDocument? = null

                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    pdfDocument = PrintedPdfDocument(context, newAttributes)
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                        .setPageCount(1)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val doc = pdfDocument ?: return
                    val page = doc.startPage(0)
                    val canvas = page.canvas
                    val scale = minOf(
                        (canvas.width - 80f) / bitmap.width.toFloat(),
                        (canvas.height - 80f) / bitmap.height.toFloat(),
                        1f
                    )
                    val drawW = bitmap.width * scale
                    val drawH = bitmap.height * scale
                    val left = (canvas.width - drawW) / 2f
                    val top = 40f
                    val scaled = Bitmap.createScaledBitmap(bitmap, drawW.toInt().coerceAtLeast(1), drawH.toInt().coerceAtLeast(1), true)
                    canvas.drawBitmap(scaled, left, top, null)
                    doc.finishPage(page)
                    try {
                        doc.writeTo(FileOutputStream(destination.fileDescriptor))
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    } finally {
                        doc.close()
                        pdfDocument = null
                    }
                }
            },
            null
        )
    }

    fun printStructuredReport(
        context: Context,
        farm: Farm?,
        reportTitle: String,
        subtitle: String,
        summaryLines: List<String>,
        headers: List<String>,
        rows: List<List<String>>
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "GauMitra_${reportTitle.replace(" ", "_")}"
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                private var pdfDocument: PrintedPdfDocument? = null
                private val rowsPerPage = 24
                private var totalPages = 1

                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    pdfDocument = PrintedPdfDocument(context, newAttributes)
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    totalPages = maxOf(1, (rows.size + rowsPerPage - 1) / rowsPerPage)
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(totalPages)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val doc = pdfDocument ?: return
                    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(27, 94, 32)
                        textSize = 18f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.DKGRAY
                        textSize = 10f
                    }
                    val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        textSize = 10f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        textSize = 9.5f
                    }
                    val linePaint = Paint().apply {
                        color = Color.LTGRAY
                        strokeWidth = 1f
                    }

                    for (pageIndex in 0 until totalPages) {
                        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageIndex + 1).create()
                        val page = doc.startPage(pageInfo)
                        val canvas = page.canvas
                        var y = 42f

                        // Brand Header
                        canvas.drawText("GAU MITRA • Smart Dairy Management", 36f, y, headerPaint)
                        y += 16f
                        val farmInfo = listOfNotNull(
                            farm?.name?.takeIf { it.isNotBlank() },
                            farm?.address?.takeIf { it.isNotBlank() },
                            farm?.mobileNumber?.takeIf { it.isNotBlank() }
                        ).joinToString(" | ")
                        if (farmInfo.isNotBlank()) {
                            canvas.drawText(farmInfo, 36f, y, subPaint)
                            y += 14f
                        }
                        canvas.drawText("$reportTitle — $subtitle (Generated ${DateUtils.todayIso()})", 36f, y, boldPaint)
                        y += 14f

                        if (pageIndex == 0 && summaryLines.isNotEmpty()) {
                            summaryLines.forEach { summary ->
                                canvas.drawText("• $summary", 40f, y, subPaint)
                                y += 13f
                            }
                            y += 6f
                        }

                        canvas.drawLine(36f, y, 559f, y, linePaint)
                        y += 14f

                        // Columns
                        val colCount = headers.size.coerceAtLeast(1)
                        val colWidth = (523f / colCount)
                        headers.forEachIndexed { idx, h ->
                            canvas.drawText(h.take(18), 36f + idx * colWidth, y, boldPaint)
                        }
                        y += 8f
                        canvas.drawLine(36f, y, 559f, y, linePaint)
                        y += 14f

                        val start = pageIndex * rowsPerPage
                        val end = minOf(rows.size, start + rowsPerPage)
                        for (r in start until end) {
                            val row = rows[r]
                            row.forEachIndexed { idx, cell ->
                                canvas.drawText(cell.take(22), 36f + idx * colWidth, y, cellPaint)
                            }
                            y += 18f
                            canvas.drawLine(36f, y - 5f, 559f, y - 5f, linePaint)
                        }

                        canvas.drawText("Page ${pageIndex + 1} of $totalPages", 36f, 818f, subPaint)
                        doc.finishPage(page)
                    }

                    try {
                        doc.writeTo(FileOutputStream(destination.fileDescriptor))
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    } finally {
                        doc.close()
                        pdfDocument = null
                    }
                }
            },
            null
        )
    }

    fun escapeCsv(value: String?): String {
        val v = value ?: ""
        return if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            "\"${v.replace("\"", "\"\"")}\""
        } else v
    }
}
