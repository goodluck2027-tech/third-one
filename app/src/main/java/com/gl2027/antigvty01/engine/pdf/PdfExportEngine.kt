package com.gl2027.antigvty01.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.gl2027.antigvty01.data.model.LedgerEntryEntity
import com.gl2027.antigvty01.engine.image.PagePaperSize
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExportEngine {

    fun saveBitmapsAsPdf(
        context: Context,
        pages: List<Bitmap>,
        paperSize: PagePaperSize,
        fileNamePrefix: String = "GL2027_Print"
    ): File {
        val dir = File(context.filesDir, "prints").apply { mkdirs() }
        val file = File(dir, "${fileNamePrefix}_${System.currentTimeMillis()}.pdf")

        // Standard PDF points (72 dpi)
        val (ptW, ptH) = when (paperSize) {
            PagePaperSize.A4 -> 595 to 842
            PagePaperSize.LEGAL -> 612 to 1008
            PagePaperSize.PHOTO_4X6 -> 288 to 432
        }

        val doc = PdfDocument()
        pages.forEachIndexed { idx, bmp ->
            val info = PdfDocument.PageInfo.Builder(ptW, ptH, idx + 1).create()
            val page = doc.startPage(info)
            val canvas: Canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, ptW, ptH), paint)
            doc.finishPage(page)
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun saveBitmapAsJpg(context: Context, bmp: Bitmap, fileNamePrefix: String = "GL2027_Page"): File {
        val dir = File(context.filesDir, "prints").apply { mkdirs() }
        val file = File(dir, "${fileNamePrefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        return file
    }

    fun saveTextFile(context: Context, title: String, content: String): File {
        val dir = File(context.filesDir, "documents").apply { mkdirs() }
        val safe = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { "OCR" }
        val file = File(dir, "OCR_${safe}_${System.currentTimeMillis()}.txt")
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun saveKhataPdf(
        context: Context,
        shopName: String,
        periodLabel: String,
        entries: List<LedgerEntryEntity>
    ): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "GL2027_Khata_${System.currentTimeMillis()}.pdf")
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val dateFmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2942")
            textSize = 16f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 10f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.2f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2942")
            textSize = 9.5f
            isFakeBoldText = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        val collected = entries.filter { it.category == "INCOME" }.sumOf { it.amountPaid }
        val pending = entries.filter { it.category == "INCOME" }.sumOf { it.balance }
        val expense = entries.filter { it.category == "EXPENSE" }.sumOf { it.amountTotal }

        val chunked = if (entries.isEmpty()) listOf(emptyList()) else entries.chunked(32)
        chunked.forEachIndexed { pageIdx, rows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create())
            val c = page.canvas
            var y = 46f
            c.drawText(shopName, 36f, y, headerPaint)
            y += 18f
            c.drawText("Register Report • $periodLabel   (Page ${pageIdx + 1}/${chunked.size})", 36f, y, subPaint)
            y += 16f
            c.drawText("Collected: Rs. ${collected.toInt()}   |   Pending: Rs. ${pending.toInt()}   |   Expense: Rs. ${expense.toInt()}", 36f, y, boldPaint)
            y += 14f
            c.drawLine(36f, y, pageW - 36f, y, linePaint)
            y += 16f

            // Table headers
            c.drawText("Date", 36f, y, boldPaint)
            c.drawText("Customer", 112f, y, boldPaint)
            c.drawText("Service", 242f, y, boldPaint)
            c.drawText("Mode", 392f, y, boldPaint)
            c.drawText("Total", 458f, y, boldPaint)
            c.drawText("Paid", 514f, y, boldPaint)
            y += 8f
            c.drawLine(36f, y, pageW - 36f, y, linePaint)
            y += 15f

            for (e in rows) {
                c.drawText(dateFmt.format(Date(e.timestamp)), 36f, y, textPaint)
                c.drawText(e.customerName.take(20), 112f, y, textPaint)
                c.drawText(e.serviceName.take(24), 242f, y, textPaint)
                c.drawText(if (e.category == "EXPENSE") "EXP" else e.paymentMode, 392f, y, textPaint)
                c.drawText("₹${e.amountTotal.toInt()}", 458f, y, textPaint)
                c.drawText(if (e.category == "EXPENSE") "-₹${e.amountTotal.toInt()}" else "₹${e.amountPaid.toInt()}", 514f, y, textPaint)
                y += 19f
                c.drawLine(36f, y - 10f, pageW - 36f, y - 10f, Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.5f })
            }
            doc.finishPage(page)
        }

        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun saveKhataCsv(context: Context, entries: List<LedgerEntryEntity>): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "GL2027_Khata_${System.currentTimeMillis()}.csv")
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val sb = StringBuilder("DateTime,Customer,Phone,Service,Category,PaymentMode,TotalAmount,PaidAmount,PendingBalance,Note\n")
        for (e in entries) {
            fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
            sb.append(
                "${esc(dateFmt.format(Date(e.timestamp)))},${esc(e.customerName)},${esc(e.phone)},${esc(e.serviceName)},${e.category},${e.paymentMode},${e.amountTotal},${e.amountPaid},${e.balance},${esc(e.note)}\n"
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String = "GL2027 Print") {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("No destination")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
