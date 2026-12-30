package ir.hse.system.core.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import ir.hse.system.R
import ir.hse.system.core.data.db.InstructionEntity
import ir.hse.system.core.data.model.InstructionStatus
import java.io.File
import java.io.FileOutputStream

/**
 * سازنده خروجی PDF دستورالعمل‌ها مطابق «قالب مدرک» سازمان:
 * سربرگ جدول کنترل مدارک در همه صفحات، مشخصات مدرک، تاریخچه بازنگری، بیانیه کنترل مدارک،
 * فهرست مطالب، هفت بخش اصلی، پاصفحه «صفحه: X از Y» و مهر تأیید سبز روی صفحه اول برای دستورالعمل تأییدشده.
 * خروجی فقط در حافظه خصوصی برنامه ذخیره می‌شود و هیچ مسیر دانلود یا اشتراک‌گذاری ندارد.
 */
object InstructionPdfBuilder {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 34f
    private const val CONTENT_TOP = 78f
    private const val CONTENT_BOTTOM = 790f

    private val RED = Color.rgb(0xCE, 0x00, 0x00)
    private val DARK = Color.rgb(0x33, 0x33, 0x33)
    private val GRAY = Color.rgb(0x66, 0x66, 0x66)
    private val LINE = Color.rgb(0x9A, 0x9A, 0x9A)
    private val HEAD_BG = Color.rgb(0xF2, 0xF2, 0xF2)
    private val GREEN = Color.rgb(0x15, 0x80, 0x3D)

    private const val CONTROL_TEXT =
        "این مدرک تحت پوشش کنترل مدارک نظام مدیریت یکپارچه این شرکت می‌باشد. کپی و یا تکثیر آن به هر طریق " +
            "و توسط هر فرد درون و برون سازمانی مجاز نبوده و منوط به اخذ مجوز از شرکت مذکور می‌باشد. " +
            "در موارد استناد به این مدرک توجه شود که آخرین ویرایش دارای ارزش بوده و نسخه‌های قدیمی از درجه اعتبار خارج است."

    private data class Section(val key: String, val num: String, val title: String, val content: String)

    private class Fonts(val regular: Typeface, val medium: Typeface, val bold: Typeface) {
        companion object {
            fun load(context: Context): Fonts {
                val r = ResourcesCompat.getFont(context, R.font.vazirmatn_regular) ?: Typeface.DEFAULT
                val m = ResourcesCompat.getFont(context, R.font.vazirmatn_medium) ?: r
                val b = ResourcesCompat.getFont(context, R.font.vazirmatn_bold) ?: Typeface.DEFAULT_BOLD
                return Fonts(r, m, b)
            }
        }
    }

    private class Writer(
        private val fonts: Fonts,
        private val ins: InstructionEntity,
        private val tocPages: Map<String, Int>,
        private val totalPages: Int,
        private val recordPages: Boolean
    ) {
        val doc = PdfDocument()
        val recordedPages = mutableMapOf<String, Int>()
        var pageCount = 0
            private set

        private var pageNumber = 0
        private lateinit var page: PdfDocument.Page
        private lateinit var canvas: Canvas
        private var y = CONTENT_TOP

        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.7f; color = LINE
        }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.5f; color = Color.rgb(0xCC, 0xCC, 0xCC)
        }
        private val fillHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = HEAD_BG
        }
        private val redFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = RED
        }

        private val sections: List<Section> by lazy {
            val legacyOnly = ins.purpose.isBlank() && ins.scope.isBlank() && ins.referencesText.isBlank() &&
                ins.definitionsText.isBlank() && ins.responsibilitiesText.isBlank() &&
                ins.procedureText.isBlank() && ins.attachmentsText.isBlank() && ins.body.isNotBlank()
            listOf(
                Section("purpose", "۱", "هدف", if (legacyOnly) ins.summary else ins.purpose),
                Section("scope", "۲", "دامنه کاربرد", ins.scope),
                Section("refs", "۳", "منابع و مراجع", ins.referencesText),
                Section("defs", "۴", "تعاریف", ins.definitionsText),
                Section("resp", "۵", "مسئولیت‌ها", ins.responsibilitiesText),
                Section("proc", "۶", "شرح عملیات", if (legacyOnly) ins.body else ins.procedureText),
                Section("attach", "۷", "ضمائم و پیوست‌ها", ins.attachmentsText)
            )
        }

        private fun tp(bold: Boolean = false, size: Float = 12f, color: Int = DARK, alpha: Int = 255): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = if (bold) fonts.bold else fonts.regular
                textSize = size
                this.color = color
                this.alpha = alpha
            }

        private fun tpMedium(size: Float, color: Int = DARK, alpha: Int = 255): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.medium
                textSize = size
                this.color = color
                this.alpha = alpha
            }

        private fun startPage() {
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
            canvas = page.canvas
            drawHeader()
            y = CONTENT_TOP
        }

        private fun finishPage() {
            drawFooter()
            doc.finishPage(page)
            pageCount = pageNumber
        }

        private fun newPage() {
            finishPage()
            startPage()
        }

        fun render(): PdfDocument {
            startPage()
            drawCover()
            newPage()
            drawToc()
            newPage()
            drawSections()
            finishPage()
            return doc
        }

        // ---------- سربرگ و پاصفحه ----------

        private fun statusLabel(): String = when (InstructionStatus.from(ins.approvalStatus)) {
            InstructionStatus.APPROVED -> "منتشرشده"
            InstructionStatus.PENDING -> "در انتظار تأیید"
            InstructionStatus.DRAFT -> "پیش‌نویس"
        }

        private fun drawHeader() {
            val cols = listOf(
                Triple("عنوان مدرک", PersianText.normalize(ins.title), 0.36f),
                Triple("شماره مدرک", PersianText.normalize(ins.code), 0.16f),
                Triple("شماره ویرایش", PersianText.normalize(ins.docVersion), 0.13f),
                Triple("وضعیت", statusLabel(), 0.14f),
                Triple("تاریخ انتشار", if (ins.isApproved) JalaliDate.numeric(ins.approvedAt) else "—", 0.21f)
            )
            val total = PAGE_W - 2 * MARGIN
            var xRight = PAGE_W - MARGIN
            val top = 20f
            val h = 32f
            cols.forEach { (label, value, weight) ->
                val w = total * weight
                val left = xRight - w
                canvas.drawRect(left, top, xRight, top + h, fillHeadPaint)
                canvas.drawRect(left, top, xRight, top + h, borderPaint)
                drawFitted(label, tpMedium(6.5f, GRAY), left + 3f, top + 2.5f, w - 6f, 9f, Layout.Alignment.ALIGN_CENTER)
                drawFitted(value, tp(bold = true, size = 7.8f, color = DARK), left + 3f, top + 11.5f, w - 6f, h - 14f, Layout.Alignment.ALIGN_CENTER, maxLines = 2)
                xRight = left
            }
        }

        private fun drawFooter() {
            canvas.drawLine(MARGIN, 800f, PAGE_W - MARGIN, 800f, linePaint)
            val noteW = PAGE_W - 2 * MARGIN - 100f
            drawFitted(
                "کنترل مدارک — تکثیر یا کپی این مدرک بدون مجوز ممنوع است.",
                tp(size = 7f, color = GRAY), MARGIN, 806f, noteW, 18f, Layout.Alignment.ALIGN_NORMAL
            )
            val pageText = if (totalPages > 0) {
                "صفحه: ${PersianText.fa(pageNumber)} از ${PersianText.fa(totalPages)}"
            } else {
                "صفحه: ${PersianText.fa(pageNumber)}"
            }
            drawFitted(pageText, tpMedium(8f, DARK), MARGIN, 805f, 92f, 18f, Layout.Alignment.ALIGN_CENTER)
        }

        // ---------- ابزارهای چیدمان متن ----------

        private fun drawLayout(
            text: String, paint: TextPaint, xRight: Float, startY: Float, width: Float,
            spacing: Float = 1.45f, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): Float {
            if (text.isEmpty()) return startY
            val st = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, spacing)
                .setIncludePad(false)
                .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .build()
            if (st.lineCount == 0) return startY
            var line = 0
            var curY = startY
            while (line < st.lineCount) {
                val avail = CONTENT_BOTTOM - curY
                if (avail < 12f) {
                    newPage(); curY = CONTENT_TOP; continue
                }
                var end = line
                while (end < st.lineCount && st.getLineBottom(end) - st.getLineTop(line) <= avail) end++
                if (end == line) {
                    if (curY > CONTENT_TOP + 1f) {
                        newPage(); curY = CONTENT_TOP; continue
                    }
                    end = line + 1
                }
                val h = st.getLineBottom(end - 1) - st.getLineTop(line)
                canvas.save()
                canvas.clipRect(xRight - width - 2f, curY, xRight + 2f, curY + h + 1f)
                canvas.translate(xRight - width, curY - st.getLineTop(line))
                st.draw(canvas)
                canvas.restore()
                curY += h
                line = end
                if (line < st.lineCount) {
                    newPage(); curY = CONTENT_TOP
                }
            }
            return curY
        }

        private fun drawFitted(
            text: String, paint: TextPaint, left: Float, top: Float, width: Float, height: Float,
            align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER,
            spacing: Float = 1.25f, maxLines: Int = Int.MAX_VALUE
        ): Float {
            val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, spacing)
                .setIncludePad(false)
            if (maxLines != Int.MAX_VALUE) {
                builder.setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
            }
            val st = builder.build()
            val ty = top + ((height - st.height) / 2f).coerceAtLeast(0f)
            canvas.save()
            canvas.clipRect(left, top, left + width, top + height)
            canvas.translate(left, ty)
            st.draw(canvas)
            canvas.restore()
            return st.height.toFloat()
        }

        private fun drawCaption(text: String, top: Float): Float {
            val full = PAGE_W - 2 * MARGIN
            val h = drawFitted(text, tp(bold = true, size = 10.5f, color = DARK), MARGIN, top, full, 18f, Layout.Alignment.ALIGN_CENTER)
            return top + h
        }

        // ---------- صفحه اول ----------

        private fun drawCover() {
            val full = PAGE_W - 2 * MARGIN
            val xRight = PAGE_W - MARGIN
            y = CONTENT_TOP
            y = drawLayout(
                "دستورالعمل نظام مدیریت HSE", tpMedium(9f, GRAY), xRight, y, full, 1.2f, Layout.Alignment.ALIGN_CENTER
            ) + 4f
            y = drawLayout(
                PersianText.normalize(ins.title), tp(bold = true, size = 20f, color = DARK), xRight, y, full, 1.3f, Layout.Alignment.ALIGN_CENTER
            ) + 8f
            y = drawLayout(
                "مشخصات مدرک در جدول ۱ و تاریخچه بازنگری آن در جدول ۲ آمده است. محتوای دستورالعمل در هفت بخش اصلی تنظیم شده است.",
                tp(size = 10f, color = DARK), xRight, y, full, 1.4f
            ) + 10f

            y = drawCaption("جدول ۱: مشخصات مدرک", y) + 4f
            y = drawMetaTable(y) + 10f

            y = drawLayout("خلاصه", tp(bold = true, size = 10.5f, color = RED), xRight, y, full, 1.3f) + 2f
            val summary = PersianText.normalize(ins.summary).ifBlank { "—" }
            y = drawLayout(summary, tp(size = 11f, color = DARK), xRight, y, full, 1.45f) + 5f
            if (ins.keywords.isNotBlank()) {
                y = drawLayout(
                    "کلمات کلیدی: ${PersianText.normalize(ins.keywords)}", tp(size = 10f, color = GRAY), xRight, y, full, 1.4f
                ) + 9f
            } else {
                y += 4f
            }

            y = drawCaption("جدول ۲: تاریخچه بازنگری", y) + 4f
            y = drawRevisionTable(y) + 12f

            y = drawControlBox(y) + 8f

            if (ins.isApproved) {
                drawApprovalArea()
            } else {
                drawDraftWatermark()
            }
        }

        private fun drawMetaTable(top: Float): Float {
            val labels = listOf("شماره مدرک", "تاریخ ایجاد", "آخرین ویرایش", "تاریخ آخرین ویرایش", "تعداد صفحه")
            val values = listOf(
                PersianText.normalize(ins.code),
                JalaliDate.numeric(ins.createdAt),
                PersianText.normalize(ins.docVersion),
                JalaliDate.numeric(ins.updatedAt),
                if (totalPages > 0) PersianText.fa(totalPages) else "—"
            )
            val w = (PAGE_W - 2 * MARGIN) / labels.size
            val rowH = 21f
            var xRight = PAGE_W - MARGIN
            for (i in labels.indices) {
                val left = xRight - w
                canvas.drawRect(left, top, xRight, top + rowH, fillHeadPaint)
                canvas.drawRect(left, top, xRight, top + rowH, borderPaint)
                drawFitted(labels[i], tpMedium(8f, DARK), left + 3f, top, w - 6f, rowH, Layout.Alignment.ALIGN_CENTER)
                xRight = left
            }
            xRight = PAGE_W - MARGIN
            for (i in values.indices) {
                val left = xRight - w
                canvas.drawRect(left, top + rowH, xRight, top + 2 * rowH, borderPaint)
                drawFitted(values[i], tp(size = 8.5f, color = DARK), left + 3f, top + rowH, w - 6f, rowH, Layout.Alignment.ALIGN_CENTER)
                xRight = left
            }
            return top + 2 * rowH
        }

        private fun drawRevisionTable(top: Float): Float {
            val weights = listOf(0.12f, 0.20f, 0.24f, 0.44f)
            val headers = listOf("ردیف", "شماره ویرایش", "تاریخ ویرایش", "شرح ویرایش")
            val note = PersianText.normalize(ins.revisionNote).trim()
            var rowY = drawTableRow(top, headers, weights, isHeader = true)
            val first = listOf("۱", PersianText.normalize(ins.docVersion), JalaliDate.numeric(ins.createdAt), "ایجاد مدرک")
            rowY = drawTableRow(rowY, first, weights, isHeader = false)
            if (ins.updatedAt - ins.createdAt > 60_000L) {
                val desc = if (note.isNotBlank() && note != "ایجاد مدرک") note else "بازنگری و به‌روزرسانی مدرک"
                val second = listOf("۲", PersianText.normalize(ins.docVersion), JalaliDate.numeric(ins.updatedAt), desc)
                rowY = drawTableRow(rowY, second, weights, isHeader = false)
            }
            return rowY
        }

        private fun drawTableRow(top: Float, cells: List<String>, weights: List<Float>, isHeader: Boolean): Float {
            val total = PAGE_W - 2 * MARGIN
            val paint = if (isHeader) tp(bold = true, size = 8.5f, color = DARK) else tp(size = 8.5f, color = DARK)
            val heights = cells.mapIndexed { i, cell ->
                val w = (total * weights[i] - 8f).toInt().coerceAtLeast(1)
                val st = StaticLayout.Builder.obtain(cell, 0, cell.length, paint, w)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setLineSpacing(0f, 1.25f)
                    .setIncludePad(false)
                    .build()
                st.height.toFloat()
            }
            val rowH = (heights.maxOrNull() ?: 0f) + 8f
            var xRight = PAGE_W - MARGIN
            cells.forEachIndexed { i, cell ->
                val w = total * weights[i]
                val left = xRight - w
                if (isHeader) canvas.drawRect(left, top, xRight, top + rowH, fillHeadPaint)
                canvas.drawRect(left, top, xRight, top + rowH, borderPaint)
                drawFitted(cell, paint, left + 4f, top, w - 8f, rowH, Layout.Alignment.ALIGN_CENTER)
                xRight = left
            }
            return top + rowH
        }

        private fun drawControlBox(top: Float): Float {
            val pad = 8f
            val textW = PAGE_W - 2 * MARGIN - 2 * pad
            val paint = tp(size = 9f, color = DARK)
            val body = PersianText.normalize(CONTROL_TEXT)
            val st = StaticLayout.Builder.obtain(body, 0, body.length, paint, textW.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, 1.4f)
                .setIncludePad(false)
                .build()
            val boxH = st.height + 2 * pad
            val rect = RectF(MARGIN, top, PAGE_W - MARGIN, top + boxH)
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.rgb(0xFA, 0xFA, 0xFA) }
            canvas.drawRect(rect, bg)
            canvas.drawRect(rect, borderPaint)
            canvas.save()
            canvas.translate(MARGIN + pad, top + pad)
            st.draw(canvas)
            canvas.restore()
            return top + boxH
        }

        /** بلوک مهر تأیید سبز روی صفحه اول + جمله تأیید در کنار آن */
        private fun drawApprovalArea() {
            val sealCx = MARGIN + 80f
            val sealCy = y + 60f
            drawSeal(sealCx, sealCy)

            val statementLeft = MARGIN + 152f
            val statementW = (PAGE_W - MARGIN) - statementLeft
            val statement = "این دستورالعمل توسط ${PersianText.normalize(ins.approvedBy)} در تاریخ ${JalaliDate.short(ins.approvedAt)} " +
                "تأیید و برای اجرا منتشر شده است."
            val p = tp(size = 10f, color = DARK)
            val st = StaticLayout.Builder.obtain(statement, 0, statement.length, p, statementW.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, 1.45f)
                .setIncludePad(false)
                .build()
            canvas.save()
            canvas.translate(statementLeft, sealCy - st.height / 2f)
            st.draw(canvas)
            canvas.restore()
            y += 124f
        }

        private fun drawSeal(cx: Float, cy: Float) {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(-12f)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; color = GREEN; alpha = 235
            }
            stroke.strokeWidth = 2.8f
            canvas.drawCircle(0f, 0f, 54f, stroke)
            stroke.strokeWidth = 1.2f
            canvas.drawCircle(0f, 0f, 47.5f, stroke)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL; color = GREEN; alpha = 20
            }
            canvas.drawCircle(0f, 0f, 47f, fill)
            stroke.strokeWidth = 0.9f
            canvas.drawLine(-34f, -11.5f, 34f, -11.5f, stroke)
            canvas.drawLine(-34f, 8f, 34f, 8f, stroke)

            sealLine("تأیید شد", true, 16f, -36f)
            sealLine("مدیریت HSE", true, 8.5f, -7f)
            sealLine(PersianText.normalize(ins.approvedBy).take(26), true, 8f, 12f)
            sealLine(JalaliDate.numeric(ins.approvedAt), false, 7.5f, 25f)
            canvas.restore()
        }

        private fun sealLine(text: String, bold: Boolean, size: Float, top: Float) {
            if (text.isBlank()) return
            val p = tp(bold, size, GREEN, alpha = 235)
            val st = StaticLayout.Builder.obtain(text, 0, text.length, p, 92)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, 1.1f)
                .setIncludePad(false)
                .setMaxLines(1)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(-46f, top)
            st.draw(canvas)
            canvas.restore()
        }

        private fun drawDraftWatermark() {
            val p = tp(bold = true, size = 46f, color = Color.rgb(0x88, 0x88, 0x88), alpha = 22)
            val st = StaticLayout.Builder.obtain("پیش‌نویس — فاقد اعتبار", 0, "پیش‌نویس — فاقد اعتبار".length, p, 420)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setIncludePad(false)
                .build()
            canvas.save()
            canvas.rotate(-32f, PAGE_W / 2f, PAGE_H / 2f)
            canvas.translate(PAGE_W / 2f - 210f, PAGE_H / 2f - st.height / 2f)
            st.draw(canvas)
            canvas.restore()
        }

        // ---------- فهرست مطالب ----------

        private fun drawToc() {
            val full = PAGE_W - 2 * MARGIN
            y = CONTENT_TOP
            y = drawLayout(
                "فهرست مطالب", tp(bold = true, size = 14f, color = RED), PAGE_W - MARGIN, y, full, 1.2f, Layout.Alignment.ALIGN_CENTER
            ) + 14f
            canvas.drawRect(PAGE_W - MARGIN - 80f, y, PAGE_W - MARGIN, y + 1.6f, redFill)
            y += 12f
            sections.forEach { s ->
                val rowTop = y
                val rowH = 26f
                val pg = tocPages[s.key]
                val numText = if (pg != null && pg > 0) PersianText.fa(pg) else "—"
                drawFitted(numText, tp(bold = true, size = 11f, color = DARK), MARGIN, rowTop, 46f, rowH, Layout.Alignment.ALIGN_CENTER)
                drawFitted(
                    "${s.num}- ${s.title}", tpMedium(12f, DARK), MARGIN + 55f, rowTop, full - 55f, rowH, Layout.Alignment.ALIGN_NORMAL
                )
                canvas.drawLine(MARGIN, rowTop + rowH - 1f, PAGE_W - MARGIN, rowTop + rowH - 1f, linePaint)
                y += rowH
            }
        }

        // ---------- بخش‌های اصلی ----------

        private fun drawSections() {
            val full = PAGE_W - 2 * MARGIN
            val xRight = PAGE_W - MARGIN
            sections.forEach { s ->
                if (CONTENT_BOTTOM - y < 48f) newPage()
                if (recordPages) recordedPages[s.key] = pageNumber
                y = drawLayout(
                    "${s.num}- ${s.title}", tp(bold = true, size = 14f, color = RED), xRight, y, full, 1.3f
                ) + 4f
                canvas.drawRect(xRight - 64f, y, xRight, y + 1.4f, redFill)
                y += 8f
                val content = s.content.trim()
                if (content.isBlank()) {
                    y = drawLayout("این بخش تکمیل نشده است.", tp(size = 11f, color = GRAY), xRight, y, full, 1.4f) + 12f
                } else {
                    y = drawRichText(content, full, xRight) + 14f
                }
            }
        }

        private fun drawRichText(text: String, width: Float, xRight: Float): Float {
            val bodyPaint = tp(size = 12.5f, color = DARK)
            val labelPaint = tp(bold = true, size = 12.5f, color = DARK)
            val lines = PersianText.normalize(text).replace("\r\n", "\n").split('\n')
            lines.forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty()) {
                    if (y < CONTENT_BOTTOM - 6f) y += 6f
                } else {
                    val paint = if (line.endsWith(":") && line.length <= 64) labelPaint else bodyPaint
                    y = drawLayout(line, paint, xRight, y, width, 1.5f) + 4f
                }
            }
            return y
        }
    }

    /** ساخت (یا به‌روزرسانی) فایل PDF در حافظه خصوصی برنامه؛ مسیر فایل برگردانده می‌شود */
    fun build(context: Context, instruction: InstructionEntity): File {
        val dir = File(context.filesDir, "instructions_pdf").apply { mkdirs() }
        val file = File(dir, "${instruction.id}.pdf")
        val fonts = Fonts.load(context)

        val first = Writer(fonts, instruction, emptyMap(), 0, recordPages = true)
        first.render()
        val tocPages = first.recordedPages.toMap()
        val total = first.pageCount
        first.doc.close()

        val second = Writer(fonts, instruction, tocPages, total, recordPages = false)
        second.render()
        FileOutputStream(file).use { out -> second.doc.writeTo(out) }
        second.doc.close()
        return file
    }
}
