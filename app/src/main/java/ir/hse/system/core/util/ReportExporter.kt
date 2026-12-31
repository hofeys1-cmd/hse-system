package ir.hse.system.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import ir.hse.system.R
import java.io.File

/** داده خام برای خروجی گزارش */
data class ExportTable(
    val title: String,
    val periodLabel: String,
    val columns: List<String>,
    val rows: List<List<String>>
)

/** خروجی CSV (سازگار با Excel با BOM فارسی) و PDF */
object ReportExporter {

    fun csv(table: ExportTable): String = buildString {
        append("\uFEFF")
        append(csvRow(listOf(table.title)))
        append(csvRow(listOf("مجتمع فولاد بافق (MISCO) — سامانه جامع مدیریت HSE")))
        append(csvRow(listOf("بازه: ${table.periodLabel}")))
        append('\n')
        append(csvRow(table.columns))
        table.rows.forEach { append(csvRow(it)) }
    }

    private fun csvRow(cells: List<String>): String {
        val escaped = cells.map { c ->
            val v = c.replace("\"", "\"\"")
            if (v.contains(',') || v.contains('\n') || v.contains('"')) "\"$v\"" else v
        }
        return escaped.joinToString(",") + "\n"
    }

    suspend fun writeCsv(context: Context, uri: Uri, table: ExportTable): Boolean = try {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csv(table).toByteArray(Charsets.UTF_8))
        }
        true
    } catch (e: Exception) {
        false
    }

    /** ساخت PDF فارسی با PdfDocument سیستم (بدون کتابخانه خارجی) */
    suspend fun writePdf(context: Context, uri: Uri, table: ExportTable): Boolean = try {
        val doc = buildPdf(context, table)
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                doc.writeTo(out)
            }
        } finally {
            doc.close()
        }
        true
    } catch (e: Exception) {
        false
    }

    private fun buildPdf(context: Context, table: ExportTable): PdfDocument {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 @72dpi
        val pageHeight = 842
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.rgb(10, 37, 64)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val headerPaint = Paint().apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val cellPaint = Paint().apply {
            color = Color.rgb(18, 38, 58)
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        val headerBg = Paint().apply { color = Color.rgb(30, 95, 138) }
        val stripeBg = Paint().apply { color = Color.rgb(244, 247, 250) }
        val footerPaint = Paint().apply {
            color = Color.rgb(91, 112, 131)
            textSize = 8f
            textAlign = Paint.Align.CENTER
        }
        val footerLine = Paint().apply { color = Color.rgb(214, 224, 234); strokeWidth = 0.6f }

        // نشان رسمی مجتمع فولاد بافق در سرصفحه خروجی
        val logo: Bitmap? = try {
            BitmapFactory.decodeResource(context.resources, R.drawable.misco_logo_large)
        } catch (e: Exception) {
            null
        }

        val rowHeight = 18f
        val colWidths = distributeWidths(table.columns.size, pageWidth - 2 * margin)
        val rowsPerPage = ((pageHeight - 2 * margin - 80) / rowHeight).toInt()

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas
        var y = drawHeader(canvas, table, margin, titlePaint, headerPaint, headerBg, colWidths, logo, pageWidth.toFloat())

        table.rows.forEachIndexed { index, row ->
            if (y + rowHeight > pageHeight - margin) {
                drawFooter(canvas, pageNumber, pageHeight, margin, footerPaint, footerLine)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = drawHeader(canvas, table, margin, titlePaint, headerPaint, headerBg, colWidths, logo, pageWidth.toFloat())
            }
            if (index % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, stripeBg)
            }
            var x = pageWidth - margin
            row.forEachIndexed { ci, cell ->
                val w = colWidths[ci]
                canvas.drawText(cell, x - w / 2, y + 13f, cellPaint)
                x -= w
            }
            y += rowHeight
        }
        drawFooter(canvas, pageNumber, pageHeight, margin, footerPaint, footerLine)
        doc.finishPage(page)
        return doc
    }

    private fun distributeWidths(cols: Int, total: Float): List<Float> {
        if (cols == 0) return emptyList()
        val w = total / cols
        return List(cols) { w }
    }

    private fun drawHeader(
        canvas: Canvas, table: ExportTable, margin: Float,
        titlePaint: Paint, headerPaint: Paint, headerBg: Paint, colWidths: List<Float>,
        logo: Bitmap?, pageWidth: Float
    ): Float {
        // نشان MISCO در گوشه چپ سرصفحه (چیدمان راست‌به‌چپ)
        if (logo != null && logo.width > 0) {
            val h = 26f
            val w = h * logo.width / logo.height
            val dest = android.graphics.RectF(margin, margin - 2f, margin + w, margin - 2f + h)
            canvas.drawBitmap(logo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        canvas.drawText(table.title, pageWidth - margin, margin + 14f, titlePaint)
        val sub = Paint(titlePaint).apply { textSize = 10f; typeface = Typeface.DEFAULT }
        canvas.drawText("بازه: ${table.periodLabel} — سامانه جامع مدیریت HSE مجتمع فولاد بافق", pageWidth - margin, margin + 30f, sub)

        var y = margin + 46f
        canvas.drawRect(margin, y, pageWidth - margin, y + rowHeightPx, headerBg)
        var x = pageWidth - margin
        table.columns.forEachIndexed { ci, col ->
            val w = colWidths.getOrElse(ci) { 40f }
            canvas.drawText(col, x - w / 2, y + 12f, headerPaint)
            x -= w
        }
        return y + rowHeightPx
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, pageHeight: Int, margin: Float, footerPaint: Paint, footerLine: Paint) {
        val y = pageHeight - 30f
        canvas.drawLine(margin, y, canvas.width - margin, y, footerLine)
        canvas.drawText(
            "مجتمع فولاد بافق (MISCO) — سامانه جامع مدیریت HSE | صفحه $pageNumber",
            canvas.width / 2f, y + 12f, footerPaint
        )
    }

    private val rowHeightPx = 18f

    /** ساخت جدول PDF/CSV برای اشتراک‌گذاری به‌صورت فایل موقت */
    fun toCacheFile(context: Context, table: ExportTable, ext: String): File? = try {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val f = File(dir, "${table.title.replace(" ", "_")}_${System.currentTimeMillis()}.$ext")
        when (ext) {
            "csv" -> f.writeText(csv(table), Charsets.UTF_8)
            "pdf" -> {
                val doc = buildPdf(context, table)
                try {
                    f.outputStream().use { out -> doc.writeTo(out) }
                } finally {
                    doc.close()
                }
            }
        }
        if (f.length() > 0L) f else null
    } catch (e: Exception) {
        null
    }
}
