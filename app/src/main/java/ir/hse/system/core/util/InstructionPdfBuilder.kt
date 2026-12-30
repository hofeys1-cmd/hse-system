package ir.hse.system.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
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
import java.io.File
import java.io.FileOutputStream

/**
 * سازنده خروجی PDF دستورالعمل‌ها مطابق «قالب مدرک» سازمان (فایل Word مصوب):
 * کادر دولخت دور همه صفحات، لوگوی MISCO در سربرگ سه‌ستونی (لوگو، عنوان، شماره/ویرایش/تاریخ ویرایش)،
 * صفحه اول با لوگوی بزرگ و جدول مشخصات ۵ ستونه و کادر «مهر مدیریت کیفیت»،
 * صفحه «وضعیت ویرایش» با جدول ۲۰ ردیفی، صفحه فهرست (بخش‌ها، جداول و اشکال)،
 * هفت بخش اصلی، پاصفحه «صفحه: X از Y» و مهر تأیید سبز روی صفحه اول برای دستورالعمل تأییدشده.
 * خروجی فقط در حافظه خصوصی برنامه ذخیره می‌شود و هیچ مسیر دانلود یا اشتراک‌گذاری ندارد.
 */
object InstructionPdfBuilder {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val PAGE_WF = 595f
    private const val PAGE_HF = 842f

    // کادر دولخت صفحه
    private const val BORDER_L = 31.5f
    private const val BORDER_R = 563.5f
    private const val BORDER_T = 27f
    private const val BORDER_B = 820.5f

    // محدوده محتوای صفحات (پایین‌تر از سربرگ جدولی)
    private const val CONTENT_L = 36f
    private const val CONTENT_R = 559f
    private const val CONTENT_W = CONTENT_R - CONTENT_L
    private const val CONTENT_TOP = 99f
    private const val CONTENT_BOTTOM = 785f

    private val DARK = Color.rgb(0x33, 0x33, 0x33)
    private val BORDER = Color.rgb(0x3A, 0x3A, 0x3A)
    private val GRAY = Color.rgb(0x66, 0x66, 0x66)
    private val HEADER_BG = Color.rgb(0x33, 0x33, 0x33)
    private val WATERMARK_COLOR = Color.rgb(0xE1, 0xE1, 0xE1)
    private val GREEN = Color.rgb(0x15, 0x80, 0x3D)

    // سربرگ سه‌ستونی (عرض‌ها بر پایه قالب Word: 3566 / 3309 / 3823 twip)
    private const val HDR_TOP = 27f
    private const val HDR_H = 56f
    private const val HDR_W = 534.9f
    private val HDR_COLS = floatArrayOf(178.3f, 165.45f, 191.15f) // راست به چپ: لوگو، عنوان، مشخصات

    // جدول مشخصات صفحه اول (1963 / 2156 / 1887 / 2198 / 1879 twip)
    private val COVER_COLS = floatArrayOf(98.15f, 107.8f, 94.35f, 109.9f, 93.95f)
    private const val COVER_ROW_H = 22f
    private const val COVER_VAL_H = 26f

    // کادر کنترل مدارک و مهر مدیریت کیفیت (8107 / 1966 twip)
    private const val CONTROL_TOP = 592f
    private const val CONTROL_H = 113.4f
    private const val CONTROL_TEXT_W = 405.35f
    private const val CONTROL_STAMP_W = 98.3f
    private const val CONTROL_TOTAL_W = CONTROL_TEXT_W + CONTROL_STAMP_W

    // جدول وضعیت ویرایش (1586 / 1548 / 6094 twip)
    private val REV_COLS = floatArrayOf(79.3f, 77.4f, 304.7f) // راست به چپ: شماره، تاریخ، شرح ویرایش
    private const val REV_TOTAL_W = 461.4f
    private const val REV_HEADER_H = 23.2f
    private const val REV_ROW_H = 24.1f
    private const val REV_DATA_ROWS = 20

    private const val CONTROL_TEXT =
        "این مدرک تحت پوشش کنترل مدارک نظام مدیریت یکپارچه این شرکت می‌باشد. کپی و یا تکثیر آن به هر طریق " +
            "و توسط هر فرد درون و برون سازمانی مجاز نبوده و منوط به اخذ مجوز از شرکت مذکور می‌باشد. " +
            "در موارد استناد به این مدرک توجه شود که آخرین ویرایش دارای ارزش بوده و نسخه‌های قدیمی از درجه اعتبار خارج است."

    private const val DRAFT_WATERMARK = "پیش‌نویس اولیه"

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
        private val logoLarge: Bitmap?,
        private val logoSmall: Bitmap?,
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

        private val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.6f; color = BORDER
        }
        private val thinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.45f; color = BORDER
        }
        private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.9f; color = BORDER
        }
        private val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = HEADER_BG
        }
        private val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = Color.WHITE
        }
        private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(0x50, 0x50, 0x50)
            strokeWidth = 0.9f
            pathEffect = DashPathEffect(floatArrayOf(1.1f, 3.0f), 0f)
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

        // ------------------------------------------------------------ چرخه صفحه

        private fun startPage(cover: Boolean) {
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            if (!ins.isApproved) drawWatermark()
            drawPageBorder()
            if (!cover) drawHeader()
            y = CONTENT_TOP
        }

        private fun finishPage() {
            drawFooter()
            doc.finishPage(page)
            pageCount = pageNumber
        }

        private fun newPage(cover: Boolean = false) {
            finishPage()
            startPage(cover)
        }

        fun render(): PdfDocument {
            startPage(cover = true)
            drawCover()
            newPage()
            drawRevisionPage()
            newPage()
            drawToc()
            newPage()
            drawSections()
            finishPage()
            return doc
        }

        // ------------------------------------------------------------ ابزار چیدمان

        private fun buildStatic(
            text: String, paint: TextPaint, width: Int,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
            spacing: Float = 1.3f, maxLines: Int = Int.MAX_VALUE
        ): StaticLayout {
            val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, spacing)
                .setIncludePad(false)
                .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            if (maxLines != Int.MAX_VALUE) {
                builder.setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
            }
            return builder.build()
        }

        private fun drawLayout(
            text: String, paint: TextPaint, xRight: Float, startY: Float, width: Float,
            spacing: Float = 1.5f, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): Float {
            if (text.isEmpty()) return startY
            val st = buildStatic(text, paint, width.toInt().coerceAtLeast(1), align, spacing)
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
            val st = buildStatic(text, paint, width.toInt().coerceAtLeast(1), align, spacing, maxLines)
            val ty = top + ((height - st.height) / 2f).coerceAtLeast(0f)
            canvas.save()
            canvas.clipRect(left, top, left + width, top + height)
            canvas.translate(left, ty)
            st.draw(canvas)
            canvas.restore()
            return st.height.toFloat()
        }

        // ------------------------------------------------------------ اجزای قالب

        private fun drawPageBorder() {
            canvas.drawRect(BORDER_L, BORDER_T, BORDER_R, BORDER_B, outerPaint)
            val g = 2.2f
            canvas.drawRect(BORDER_L + g, BORDER_T + g, BORDER_R - g, BORDER_B - g, inkPaint)
        }

        private fun drawWatermark() {
            val paint = tp(bold = true, size = 58f, color = WATERMARK_COLOR)
            val st = buildStatic(DRAFT_WATERMARK, paint, 640, Layout.Alignment.ALIGN_CENTER, 1.0f, maxLines = 1)
            canvas.save()
            canvas.rotate(-32f, PAGE_WF / 2f, PAGE_HF / 2f)
            canvas.translate(PAGE_WF / 2f - 320f, PAGE_HF / 2f - st.height / 2f)
            st.draw(canvas)
            canvas.restore()
        }

        private fun drawDoubleRect(left: Float, top: Float, right: Float, bottom: Float) {
            canvas.drawRect(left, top, right, bottom, outerPaint)
            val g = 2.0f
            canvas.drawRect(left + g, top + g, right - g, bottom - g, inkPaint)
        }

        private fun drawFooter() {
            val text = if (totalPages > 0) {
                "صفحه: ${PersianText.fa(pageNumber)} از ${PersianText.fa(totalPages)}"
            } else {
                "صفحه: ${PersianText.fa(pageNumber)}"
            }
            drawFitted(
                text, tpMedium(8.5f, DARK), BORDER_L, 792f, BORDER_R - BORDER_L, 16f, Layout.Alignment.ALIGN_CENTER
            )
        }

        /** سربرگ سه‌ستونی همه صفحات جز صفحه اول: لوگو (راست)، عنوان (وسط)، مشخصات (چپ) */
        private fun drawHeader() {
            val left = (PAGE_WF - HDR_W) / 2f
            val right = left + HDR_W
            val top = HDR_TOP
            val bottom = top + HDR_H
            val logoLeft = right - HDR_COLS[0]
            val titleLeft = logoLeft - HDR_COLS[1]

            canvas.drawRect(left, top, right, bottom, whiteFill)

            logoSmall?.let { bmp ->
                val w = 164.65f
                val h = 52.3f
                val l = logoLeft + (HDR_COLS[0] - w) / 2f
                val t = top + (HDR_H - h) / 2f
                canvas.drawBitmap(bmp, null, RectF(l, t, l + w, t + h), imagePaint)
            }

            val title = PersianText.normalize(ins.title)
            drawHeaderTitle(title, titleLeft + 4f, top + 3f, HDR_COLS[1] - 8f, HDR_H - 6f)

            val meta = listOf(
                "شماره مدرک: ${PersianText.normalize(ins.code)}",
                "شماره ویرایش مدرک: ${PersianText.normalize(ins.docVersion)}",
                "تاریخ ویرایش مدرک: ${JalaliDate.numeric(ins.updatedAt)}"
            ).joinToString("\n")
            val metaSt = buildStatic(
                meta, tp(size = 8.3f, color = DARK), (HDR_COLS[2] - 14f).toInt(), Layout.Alignment.ALIGN_NORMAL, 1.32f
            )
            canvas.save()
            canvas.translate(titleLeft + 7f, top + ((HDR_H - metaSt.height) / 2f).coerceAtLeast(2f))
            metaSt.draw(canvas)
            canvas.restore()

            drawDoubleRect(left, top, right, bottom)
            canvas.drawLine(logoLeft, top, logoLeft, bottom, inkPaint)
            canvas.drawLine(titleLeft, top, titleLeft, bottom, inkPaint)
        }

        private fun drawHeaderTitle(text: String, left: Float, top: Float, width: Float, height: Float) {
            val sizes = floatArrayOf(12.5f, 12f, 11.5f, 11f, 10.5f, 10f, 9.5f, 9f, 8.5f)
            for (size in sizes) {
                val st = buildStatic(text, tp(bold = true, size = size, color = DARK), width.toInt(), Layout.Alignment.ALIGN_CENTER, 1.2f, maxLines = 2)
                if (st.height <= height) {
                    canvas.save()
                    canvas.translate(left, top + (height - st.height) / 2f)
                    st.draw(canvas)
                    canvas.restore()
                    return
                }
            }
            drawFitted(text, tp(bold = true, size = 8.5f, color = DARK), left, top, width, height, Layout.Alignment.ALIGN_CENTER, 1.2f, maxLines = 2)
        }

        // ------------------------------------------------------------ صفحه اول

        private fun drawCover() {
            val logoW = 368.5f
            val logoH = 117.4f
            val logoTop = 86f
            if (logoLarge != null) {
                val rect = RectF((PAGE_WF - logoW) / 2f, logoTop, (PAGE_WF + logoW) / 2f, logoTop + logoH)
                canvas.drawBitmap(logoLarge, null, rect, imagePaint)
            } else {
                drawFitted(
                    "MISCO — مجتمع فولاد بافق", tp(bold = true, size = 30f, color = Color.rgb(0xCE, 0x00, 0x00)),
                    (PAGE_WF - logoW) / 2f, logoTop + 20f, logoW, 70f, Layout.Alignment.ALIGN_CENTER
                )
            }

            val titlePaint = tp(bold = true, size = 20f, color = DARK)
            val titleBottom = drawLayout(
                PersianText.normalize(ins.title), titlePaint, CONTENT_R, 276f, CONTENT_W, 1.35f, Layout.Alignment.ALIGN_CENTER
            )
            val metaTop = maxOf(404f, titleBottom + 26f)
            drawCoverMetaTable(metaTop)

            drawControlBox(CONTROL_TOP)
            if (ins.isApproved) drawApprovalArea(CONTROL_TOP + CONTROL_H)
        }

        private fun drawCoverMetaTable(top: Float) {
            val labels = listOf("شماره مدرک", "تاریخ ایجاد", "آخرین ویرایش", "تاریخ آخرین ویرایش", "تعداد صفحه")
            val values = listOf(
                PersianText.normalize(ins.code),
                JalaliDate.numeric(ins.createdAt),
                PersianText.normalize(ins.docVersion),
                JalaliDate.numeric(ins.updatedAt),
                if (totalPages > 0) PersianText.fa(totalPages) else "—"
            )
            val totalW = COVER_COLS.sum()
            val left0 = (PAGE_WF - totalW) / 2f
            val right0 = left0 + totalW

            // ردیف عنوان جدول: پس‌زمینه تیره و متن سفید
            var xRight = right0
            labels.forEachIndexed { i, label ->
                val w = COVER_COLS[i]
                val l = xRight - w
                canvas.drawRect(l, top, xRight, top + COVER_ROW_H, headerFill)
                drawFitted(
                    label, tpMedium(9f, Color.WHITE), l + 3f, top, w - 6f, COVER_ROW_H,
                    Layout.Alignment.ALIGN_CENTER, 1.15f, maxLines = 1
                )
                xRight = l
            }
            // ردیف مقادیر
            val valTop = top + COVER_ROW_H
            xRight = right0
            values.forEachIndexed { i, value ->
                val w = COVER_COLS[i]
                val l = xRight - w
                canvas.drawRect(l, valTop, xRight, valTop + COVER_VAL_H, whiteFill)
                drawFitted(
                    value, tp(size = 9.5f, color = DARK), l + 3f, valTop, w - 6f, COVER_VAL_H,
                    Layout.Alignment.ALIGN_CENTER, 1.2f, maxLines = 1
                )
                xRight = l
            }
            // خطوط جدول
            xRight = right0
            for (w in COVER_COLS) {
                xRight -= w
                canvas.drawLine(xRight, top, xRight, valTop + COVER_VAL_H, thinPaint)
            }
            canvas.drawLine(left0, valTop, right0, valTop, thinPaint)
            canvas.drawRect(left0, top, right0, valTop + COVER_VAL_H, outerPaint)
        }

        private fun drawControlBox(top: Float) {
            val left = (PAGE_WF - CONTROL_TOTAL_W) / 2f
            val right = left + CONTROL_TOTAL_W
            val split = right - CONTROL_TEXT_W
            val bottom = top + CONTROL_H
            canvas.drawRect(left, top, right, bottom, whiteFill)

            val body = PersianText.normalize(CONTROL_TEXT)
            var size = 12.5f
            var st = buildStatic(body, tp(size = size, color = DARK), (CONTROL_TEXT_W - 16f).toInt(), Layout.Alignment.ALIGN_NORMAL, 1.5f)
            while (st.height > CONTROL_H - 10f && size > 9.5f) {
                size -= 0.5f
                st = buildStatic(body, tp(size = size, color = DARK), (CONTROL_TEXT_W - 16f).toInt(), Layout.Alignment.ALIGN_NORMAL, 1.5f)
            }
            canvas.save()
            canvas.translate(split + 8f, top + ((CONTROL_H - st.height) / 2f).coerceAtLeast(4f))
            st.draw(canvas)
            canvas.restore()

            val stampSt = buildStatic(
                "مهر مدیریت کیفیت", tpMedium(11f, DARK), (CONTROL_STAMP_W - 8f).toInt(), Layout.Alignment.ALIGN_CENTER, 1.4f
            )
            canvas.save()
            canvas.translate(left + 4f, top + ((CONTROL_H - stampSt.height) / 2f).coerceAtLeast(4f))
            stampSt.draw(canvas)
            canvas.restore()

            canvas.drawRect(left, top, right, bottom, outerPaint)
            canvas.drawLine(split, top, split, bottom, inkPaint)
        }

        /** بلوک مهر تأیید سبز روی صفحه اول + جمله تأیید در کنار آن */
        private fun drawApprovalArea(top: Float) {
            val bottom = CONTENT_BOTTOM + 2f
            val cy = (top + bottom) / 2f
            val r = 36f
            val sealCx = (PAGE_WF - CONTROL_TOTAL_W) / 2f + CONTROL_STAMP_W / 2f
            drawSeal(sealCx, cy, r)

            val tableRight = (PAGE_WF + CONTROL_TOTAL_W) / 2f
            val statementLeft = sealCx + r + 18f
            val statementW = (tableRight - statementLeft).coerceAtLeast(120f)
            val statement = "این دستورالعمل توسط ${PersianText.normalize(ins.approvedBy)} در تاریخ ${JalaliDate.short(ins.approvedAt)} " +
                "تأیید و برای اجرا منتشر شده است."
            val p = tp(size = 10f, color = DARK)
            val st = buildStatic(statement, p, statementW.toInt(), Layout.Alignment.ALIGN_NORMAL, 1.45f)
            canvas.save()
            canvas.translate(statementLeft, cy - st.height / 2f)
            st.draw(canvas)
            canvas.restore()
        }

        private fun drawSeal(cx: Float, cy: Float, r: Float) {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(-12f)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; color = GREEN; alpha = 235
            }
            stroke.strokeWidth = 2.2f
            canvas.drawCircle(0f, 0f, r, stroke)
            stroke.strokeWidth = 1.0f
            canvas.drawCircle(0f, 0f, r * 0.88f, stroke)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL; color = GREEN; alpha = 20
            }
            canvas.drawCircle(0f, 0f, r * 0.87f, fill)
            stroke.strokeWidth = 0.8f
            canvas.drawLine(-r * 0.63f, -r * 0.21f, r * 0.63f, -r * 0.21f, stroke)
            canvas.drawLine(-r * 0.63f, r * 0.15f, r * 0.63f, r * 0.15f, stroke)

            val w = (r * 2f - 10f).toInt()
            sealLine("تأیید شد", true, r * 0.31f, -r * 0.68f, w)
            sealLine("مدیریت HSE", true, r * 0.16f, -r * 0.14f, w)
            sealLine(PersianText.normalize(ins.approvedBy).take(22), false, r * 0.155f, r * 0.22f, w)
            sealLine(JalaliDate.numeric(ins.approvedAt), false, r * 0.145f, r * 0.45f, w)
            canvas.restore()
        }

        private fun sealLine(text: String, bold: Boolean, size: Float, top: Float, width: Int) {
            if (text.isBlank()) return
            val p = tp(bold, size, GREEN, alpha = 235)
            val st = buildStatic(text, p, width, Layout.Alignment.ALIGN_CENTER, 1.05f, maxLines = 1)
            canvas.save()
            canvas.translate(-width / 2f, top)
            st.draw(canvas)
            canvas.restore()
        }

        // ------------------------------------------------------------ صفحه وضعیت ویرایش

        private fun drawRevisionPage() {
            y = 103f
            y = drawLayout(
                "وضعیت ویرایش", tp(bold = true, size = 13.5f, color = DARK), CONTENT_R, y, CONTENT_W,
                1.2f, Layout.Alignment.ALIGN_CENTER
            ) + 12f
            drawRevisionTable(y)
        }

        private fun drawRevisionTable(top: Float) {
            val left0 = (PAGE_WF - REV_TOTAL_W) / 2f
            val right0 = left0 + REV_TOTAL_W

            val dataRows = buildList {
                add(listOf(PersianText.normalize(ins.docVersion), JalaliDate.numeric(ins.createdAt), "ایجاد مدرک"))
                val note = PersianText.normalize(ins.revisionNote).trim()
                if (note.isNotBlank() && note != "ایجاد مدرک") {
                    add(listOf(PersianText.normalize(ins.docVersion), JalaliDate.numeric(ins.updatedAt), note))
                }
            }

            // سربرگ جدول: پس‌زمینه تیره با متن سفید
            val headers = listOf("شماره ویرایش", "تاریخ ویرایش", "شرح ویرایش")
            var xRight = right0
            headers.forEachIndexed { i, label ->
                val w = REV_COLS[i]
                val l = xRight - w
                canvas.drawRect(l, top, xRight, top + REV_HEADER_H, headerFill)
                drawFitted(
                    label, tpMedium(9.5f, Color.WHITE), l + 4f, top, w - 8f, REV_HEADER_H,
                    Layout.Alignment.ALIGN_CENTER, 1.15f, maxLines = 1
                )
                xRight = l
            }

            // ردیف‌های داده و ردیف‌های خالی (مجموعاً ۲۰ ردیف مانند قالب)
            var rowTop = top + REV_HEADER_H
            for (i in 0 until REV_DATA_ROWS) {
                val cells = dataRows.getOrNull(i)
                xRight = right0
                for (c in 0 until REV_COLS.size) {
                    val w = REV_COLS[c]
                    val l = xRight - w
                    canvas.drawRect(l, rowTop, xRight, rowTop + REV_ROW_H, whiteFill)
                    if (cells != null) {
                        drawFitted(
                            cells[c], tp(size = 9.5f, color = DARK), l + 5f, rowTop, w - 10f, REV_ROW_H,
                            Layout.Alignment.ALIGN_CENTER, 1.15f, maxLines = 1
                        )
                    }
                    xRight = l
                }
                rowTop += REV_ROW_H
            }
            val bottom = rowTop

            // شبکه جدول
            xRight = right0
            for (w in REV_COLS) {
                xRight -= w
                canvas.drawLine(xRight, top, xRight, bottom, thinPaint)
            }
            var lineY = top + REV_HEADER_H
            while (lineY <= bottom + 0.1f) {
                canvas.drawLine(left0, lineY, right0, lineY, thinPaint)
                lineY += REV_ROW_H
            }
            canvas.drawRect(left0, top, right0, bottom, outerPaint)
        }

        // ------------------------------------------------------------ فهرست مطالب

        private fun drawToc() {
            y = 103f
            y = drawLayout(
                "فهرست", tp(bold = true, size = 14.5f, color = DARK), CONTENT_R, y, CONTENT_W,
                1.2f, Layout.Alignment.ALIGN_CENTER
            ) + 18f

            val rowH = 30f
            sections.forEach { s ->
                drawTocRow(y, "${s.num}- ${s.title}", tocPages[s.key], rowH)
                y += rowH
            }

            y += 14f
            y = drawLayout(
                "فهرست جداول", tp(bold = true, size = 13f, color = DARK), CONTENT_R, y, CONTENT_W,
                1.2f, Layout.Alignment.ALIGN_CENTER
            ) + 8f
            drawTocRow(y, "جدول ۱: مشخصات مدرک", 1, 28f)
            y += 28f
            drawTocRow(y, "جدول ۲: وضعیت ویرایش", 2, 28f)
            y += 28f

            if (ins.isApproved) {
                y += 14f
                y = drawLayout(
                    "فهرست اشکال", tp(bold = true, size = 13f, color = DARK), CONTENT_R, y, CONTENT_W,
                    1.2f, Layout.Alignment.ALIGN_CENTER
                ) + 8f
                drawTocRow(y, "شکل ۱: مهر تأیید و انتشار", 1, 28f)
                y += 28f
            }
        }

        private fun drawTocRow(top: Float, text: String, page: Int?, rowH: Float) {
            val st = buildStatic(text, tp(size = 12f, color = DARK), CONTENT_W.toInt(), Layout.Alignment.ALIGN_NORMAL, 1.2f, maxLines = 1)
            val textW = if (st.lineCount > 0) st.getLineWidth(0).coerceAtMost(CONTENT_W - 50f) else 0f

            val numText = page?.let { PersianText.fa(it) } ?: "—"
            drawFitted(numText, tpMedium(12f, DARK), CONTENT_L, top, 26f, rowH, Layout.Alignment.ALIGN_CENTER)

            val dotStart = CONTENT_L + 34f
            val dotEnd = CONTENT_R - textW - 12f
            if (dotEnd > dotStart) {
                val lineY = top + rowH * 0.66f
                canvas.drawLine(dotStart, lineY, dotEnd, lineY, dotPaint)
            }

            canvas.save()
            canvas.translate(CONTENT_L, top + (rowH - st.height) / 2f)
            st.draw(canvas)
            canvas.restore()
        }

        // ------------------------------------------------------------ بخش‌های اصلی

        private fun drawSections() {
            sections.forEach { s ->
                if (CONTENT_BOTTOM - y < 64f) newPage()
                if (recordPages) recordedPages[s.key] = pageNumber
                y = drawLayout(
                    "${s.num}- ${s.title}", tp(bold = true, size = 14f, color = DARK), CONTENT_R, y, CONTENT_W, 1.25f
                ) + 6f
                val content = s.content.trim()
                if (content.isBlank()) {
                    y = drawLayout(
                        "این بخش تکمیل نشده است.", tp(size = 11f, color = GRAY), CONTENT_R, y, CONTENT_W, 1.4f
                    ) + 14f
                } else {
                    y = drawRichText(content) + 16f
                }
            }
        }

        private fun drawRichText(text: String): Float {
            val bodyPaint = tp(size = 12.5f, color = DARK)
            val labelPaint = tpMedium(12.5f, DARK)
            val lines = PersianText.normalize(text).replace("\r\n", "\n").split('\n')
            lines.forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty()) {
                    if (y < CONTENT_BOTTOM - 6f) y += 6f
                } else if (line.endsWith(":") && line.length <= 64) {
                    y = drawLayout(line, labelPaint, CONTENT_R, y, CONTENT_W, 1.45f) + 4f
                } else {
                    y = drawLayout(line, bodyPaint, CONTENT_R, y, CONTENT_W, 1.55f) + 4f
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

        val logoLarge = BitmapFactory.decodeResource(context.resources, R.drawable.misco_logo_large)
        val logoSmall = BitmapFactory.decodeResource(context.resources, R.drawable.misco_logo_small)

        val first = Writer(fonts, instruction, logoLarge, logoSmall, emptyMap(), 0, recordPages = true)
        first.render()
        val tocPages = first.recordedPages.toMap()
        val total = first.pageCount
        first.doc.close()

        val second = Writer(fonts, instruction, logoLarge, logoSmall, tocPages, total, recordPages = false)
        second.render()
        FileOutputStream(file).use { out -> second.doc.writeTo(out) }
        second.doc.close()
        return file
    }
}
