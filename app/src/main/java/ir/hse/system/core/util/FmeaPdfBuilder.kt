package ir.hse.system.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import ir.hse.system.core.data.db.FmeaRiskEntity
import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.data.model.FmeaActionStatus
import ir.hse.system.core.data.model.FmeaRiskType
import ir.hse.system.core.fmea.FmeaReference
import ir.hse.system.core.fmea.FmeaScales
import ir.hse.system.core.fmea.FmeaScoring
import java.io.File
import java.io.FileOutputStream

/**
 * سازنده «کاربرگ رسمی ارزیابی ریسک FMEA» (A4 افقی، 842×595) مطابق AIAG-VDA FMEA Handbook 2019:
 * ستون‌های رسمی تحلیل خرابی، امتیازدهی S/O/D، اولویت اقدام AP و RPN مکمل، برنامه اقدام و ریسک باقیمانده،
 * پیوست جنبه‌های زیست‌محیطی (ISO 14001)، پیوست مقیاس‌های امتیازدهی و جدول AP، گام‌های هفت‌گانه و کادر امضا.
 */
object FmeaPdfBuilder {

    private const val PAGE_W = 842
    private const val PAGE_H = 595
    private const val MARGIN = 22f
    private const val CONTENT_L = MARGIN
    private const val CONTENT_R = PAGE_W - MARGIN
    private const val CONTENT_W = CONTENT_R - CONTENT_L // 798
    private const val BODY_BOTTOM = 566f

    private val NAVY = Color.rgb(0x0A, 0x25, 0x40)
    private val ORG = Color.rgb(0x1E, 0x5F, 0x8A)
    private val TEXT = Color.rgb(0x1F, 0x29, 0x37)
    private val GRAY = Color.rgb(0x64, 0x74, 0x8B)
    private val GRID = Color.rgb(0x94, 0xA3, 0xB8)
    private val HEADER_SUB = Color.rgb(0xE2, 0xE8, 0xF0)
    private val ZEBRA = Color.rgb(0xF8, 0xFA, 0xFC)
    private val SOFT = Color.rgb(0xF1, 0xF5, 0xF9)
    private val GREEN = Color.rgb(0x19, 0x87, 0x54)
    private val ORANGE = Color.rgb(0xD9, 0x77, 0x06)
    private val RED = Color.rgb(0xDC, 0x35, 0x45)
    private val H_BG = Color.rgb(0xFE, 0xE2, 0xE2)
    private val M_BG = Color.rgb(0xFE, 0xF3, 0xC7)
    private val L_BG = Color.rgb(0xDC, 0xFC, 0xE7)

    private const val CELL_PAD_X = 2.4f
    private const val CELL_PAD_Y = 2.2f
    private const val MIN_ROW_H = 15f
    private const val MAX_CELL_LINES = 16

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

    // ------------------------------------------------------------ ستون‌های جدول اصلی (راست به چپ)

    private val COL_TITLES = arrayOf(
        "#", "گام / تجهیز", "وظیفه / کارکرد", "حالت خرابی", "اثر خرابی",
        "S", "علت خرابی", "O", "کنترل پیشگیرانه", "کنترل کشفی", "D", "AP", "RPN",
        "اقدام اصلاحی پیشنهادی", "مسئول", "مهلت", "وضعیت", "S′/O′/D′", "RPN′/AP′"
    )
    private val COL_WIDTHS = floatArrayOf(
        22f, 70f, 56f, 61f, 66f,
        14f, 61f, 14f, 66f, 62f, 14f, 18f, 18f,
        74f, 44f, 30f, 40f, 36f, 32f
    )
    private val COL_GROUPS = arrayOf(
        "شناسایی و تحلیل (ساختار، عملکرد، خرابی)" to 0..4,
        "ارزیابی ریسک اولیه (S · O · D · AP · RPN)" to 5..12,
        "بهینه‌سازی و برنامه اقدام" to 13..16,
        "ریسک باقیمانده" to 17..18
    )
    private val COL_LEFT: FloatArray = FloatArray(COL_WIDTHS.size).also { arr ->
        var x = CONTENT_R
        for (i in COL_WIDTHS.indices) {
            x -= COL_WIDTHS[i]
            arr[i] = x
        }
    }

    // ------------------------------------------------------------ ستون‌های پیوست زیست‌محیطی

    private val ENV_TITLES = arrayOf(
        "ردیف", "گام / تجهیز", "دسته جنبه", "جنبه زیست‌محیطی", "پیامد زیست‌محیطی",
        "S/O/D و AP", "جنبه مهم؟", "معیار اهمیت", "اقدام اصلاحی", "مسئول / مهلت", "وضعیت"
    )
    private val ENV_WIDTHS = floatArrayOf(
        24f, 78f, 74f, 112f, 112f, 62f, 46f, 100f, 110f, 52f, 28f
    )
    private val ENV_LEFT: FloatArray = FloatArray(ENV_WIDTHS.size).also { arr ->
        var x = CONTENT_R
        for (i in ENV_WIDTHS.indices) {
            x -= ENV_WIDTHS[i]
            arr[i] = x
        }
    }

    private class Writer(
        private val fonts: Fonts,
        private val worksheetNo: String,
        private val risks: List<FmeaRiskEntity>,
        private val logoLarge: Bitmap?,
        private val totalPages: Int
    ) {
        val doc = PdfDocument()
        var pageCount = 0
            private set

        private var pageNumber = 0
        private lateinit var page: PdfDocument.Page
        private lateinit var canvas: Canvas
        private var y = 0f
        private var mainHeaderY = 0f
        private var envHeaderY = 0f

        private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        private fun tp(bold: Boolean = false, size: Float = 6.4f, color: Int = TEXT): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = if (bold) fonts.bold else fonts.regular
                textSize = size
                this.color = color
            }

        private fun layout(
            text: String, paint: TextPaint, width: Float,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
            spacing: Float = 1.14f, maxLines: Int = Int.MAX_VALUE
        ): StaticLayout {
            val b = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, spacing)
                .setIncludePad(false)
                .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            if (maxLines != Int.MAX_VALUE) b.setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
            return b.build()
        }

        /** رسم بلوک متنی در کادر [left, left+width] از بالا؛ ارتفاع رسم‌شده برگردانده می‌شود */
        private fun drawBlock(
            text: String, paint: TextPaint, left: Float, top: Float, width: Float,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
            spacing: Float = 1.14f, maxLines: Int = Int.MAX_VALUE
        ): Float {
            if (text.isEmpty()) return 0f
            val st = layout(text, paint, width, align, spacing, maxLines)
            canvas.save()
            canvas.clipRect(left, top, left + width, top + st.height + 2f)
            canvas.translate(left, top)
            st.draw(canvas)
            canvas.restore()
            return st.height.toFloat()
        }

        private fun rect(left: Float, top: Float, right: Float, bottom: Float, color: Int) {
            fillPaint.color = color
            canvas.drawRect(left, top, right, bottom, fillPaint)
        }

        private fun stroke(left: Float, top: Float, right: Float, bottom: Float, color: Int = GRID, width: Float = 0.45f) {
            linePaint.color = color
            linePaint.strokeWidth = width
            canvas.drawRect(left, top, right, bottom, linePaint)
        }

        private fun hLine(x1: Float, x2: Float, yy: Float, color: Int = GRID, width: Float = 0.45f) {
            linePaint.color = color
            linePaint.strokeWidth = width
            canvas.drawLine(x1, yy, x2, yy, linePaint)
        }

        private fun vLine(xx: Float, y1: Float, y2: Float, color: Int = GRID, width: Float = 0.45f) {
            linePaint.color = color
            linePaint.strokeWidth = width
            canvas.drawLine(xx, y1, xx, y2, linePaint)
        }

        // ------------------------------------------------------------ چرخه صفحه

        private fun startPage() {
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            drawHeader()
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

        // ------------------------------------------------------------ سربرگ و پاصفحه

        private fun drawHeader() {
            val logoH = 25f
            val logoW = logoH * 709f / 226f
            logoLarge?.let {
                canvas.drawBitmap(it, null, RectF(CONTENT_R - logoW, 13f, CONTENT_R, 13f + logoH), imagePaint)
            }
            // عنوان وسط
            drawBlock(
                "کاربرگ رسمی ارزیابی ریسک FMEA", tp(bold = true, size = 13f, color = NAVY),
                CONTENT_L + 150f, 12f, CONTENT_W - 300f, Layout.Alignment.ALIGN_CENTER, 1.05f, 1
            )
            drawBlock(
                "تحلیل حالت و اثر خرابی — ایمنی، بهداشت و محیط زیست | AIAG-VDA FMEA Handbook 2019 · IEC 60812:2018 · ISO 45001 · ISO 14001",
                tp(size = 6.6f, color = GRAY),
                CONTENT_L + 130f, 30f, CONTENT_W - 260f, Layout.Alignment.ALIGN_CENTER, 1.05f, 1
            )
            // مشخصات چپ سربرگ
            val metaX = CONTENT_L
            val metaW = 146f
            val dateText = JalaliDate.numeric(System.currentTimeMillis())
            drawBlock("شماره کاربرگ: ${worksheetNo.ifBlank { "—" }}", tp(bold = true, size = 7.2f, color = ORG), metaX, 15f, metaW, Layout.Alignment.ALIGN_OPPOSITE, 1.05f, 1)
            drawBlock("تاریخ تهیه: $dateText", tp(size = 6.8f, color = GRAY), metaX, 27f, metaW, Layout.Alignment.ALIGN_OPPOSITE, 1.05f, 1)
            hLine(CONTENT_L, CONTENT_R, 42.5f, NAVY, 0.9f)
        }

        private fun drawFooter() {
            hLine(CONTENT_L, CONTENT_R, 572.5f, GRID, 0.5f)
            drawBlock(
                "سامانه جامع مدیریت HSE — مجتمع فولاد بافق (MISCO)",
                tp(size = 6.5f, color = GRAY), CONTENT_L, 576f, 260f, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1
            )
            drawBlock(
                "کاربرگ رسمی FMEA — سند داخلی",
                tp(size = 6.5f, color = GRAY), CONTENT_L + 280f, 576f, CONTENT_W - 560f, Layout.Alignment.ALIGN_CENTER, 1.05f, 1
            )
            val pageText = if (totalPages > 0)
                "صفحه ${PersianText.fa(pageNumber)} از ${PersianText.fa(totalPages)}"
            else "صفحه ${PersianText.fa(pageNumber)}"
            drawBlock(
                pageText, tp(size = 6.8f, color = TEXT), CONTENT_R - 200f, 576f, 200f, Layout.Alignment.ALIGN_OPPOSITE, 1.05f, 1
            )
        }

        // ------------------------------------------------------------ صفحه اول: مشخصات و شاخص‌ها

        private fun drawMetaBlock(top: Float): Float {
            val first = risks.firstOrNull()
            val types = risks.flatMap { it.riskTypeList }.distinct().mapNotNull { FmeaRiskType.from(it)?.fa }.joinToString("، ")
            val units = risks.map { it.processStep }.filter { it.isNotBlank() }.distinct().take(3).joinToString("، ")
            val equip = risks.map { it.equipment }.filter { it.isNotBlank() }.distinct().take(3).joinToString("، ")
            val assessor = first?.assessorName.orEmpty()
            val team = first?.teamMembers.orEmpty()
            val assessDate = if ((first?.assessmentDate ?: 0L) > 0) JalaliDate.numeric(first!!.assessmentDate) else "—"

            val cells = listOf(
                "واحد / گام فرایند" to units.ifBlank { "—" },
                "تجهیز / خط" to equip.ifBlank { "—" },
                "حوزه‌های ریسک" to types.ifBlank { "—" },
                "ارزیاب" to assessor.ifBlank { "—" },
                "تیم ارزیابی" to team.ifBlank { "—" },
                "تاریخ ارزیابی" to assessDate,
                "تعداد ردیف‌ها" to PersianText.fa(risks.size),
                "مبنای استاندارد" to "AIAG-VDA 2019 / IEC 60812"
            )
            val colW = CONTENT_W / 4f
            val rowH = 16f
            // ردیف اول: ۴ خانه از راست، ردیف دوم: ۴ خانه
            var yy = top
            for (row in 0 until 2) {
                for (c in 0 until 4) {
                    val idx = row * 4 + c
                    val left = CONTENT_R - (c + 1) * colW
                    rect(left, yy, left + colW, yy + rowH, if (row == 0) SOFT else ZEBRA)
                    val (label, value) = cells[idx]
                    drawBlock("$label:", tp(bold = true, size = 6.3f, color = ORG), left + 12f, yy + 4.6f, 56f, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
                    drawBlock(value, tp(size = 6.5f, color = TEXT), left + 4f, yy + 4.6f, colW - 70f, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
                    stroke(left, yy, left + colW, yy + rowH)
                }
                yy += rowH
            }
            return yy
        }

        private fun drawKpiStrip(top: Float): Float {
            val ap = risks.map { FmeaScoring.actionPriority(it.severity, it.occurrence, it.detection) }
            val envCount = risks.count { FmeaRiskType.ENVIRONMENT.name in it.riskTypeList }
            val sigCount = risks.count {
                FmeaRiskType.ENVIRONMENT.name in it.riskTypeList &&
                    FmeaScoring.isEnvironmentalSignificant(it.riskTypeList, it.severity, it.occurrence, it.environmentalSignificant)
            }
            val avgRpn = if (risks.isEmpty()) 0 else risks.map { it.rpn }.average().toInt()
            val items = listOf(
                Triple("تعداد ریسک‌ها", PersianText.fa(risks.size), ORG),
                Triple("اولویت بالا (H)", PersianText.fa(ap.count { it == ActionPriority.HIGH }), RED),
                Triple("اولویت متوسط (M)", PersianText.fa(ap.count { it == ActionPriority.MEDIUM }), ORANGE),
                Triple("اولویت پایین (L)", PersianText.fa(ap.count { it == ActionPriority.LOW }), GREEN),
                Triple("جنبه‌های زیست‌محیطی", PersianText.fa(envCount), ORG),
                Triple("جنبه‌های مهم زیست‌محیطی", PersianText.fa(sigCount), RED),
                Triple("میانگین RPN", PersianText.fa(avgRpn), NAVY)
            )
            val h = 24f
            val gap = 4f
            val w = (CONTENT_W - gap * (items.size - 1)) / items.size
            items.forEachIndexed { i, (label, value, color) ->
                val left = CONTENT_R - (i + 1) * w - i * gap
                rect(left, top, left + w, top + h, SOFT)
                stroke(left, top, left + w, top + h, GRID)
                drawBlock(value, tp(bold = true, size = 9f, color = color), left, top + 2.5f, w, Layout.Alignment.ALIGN_CENTER, 1.0f, 1)
                drawBlock(label, tp(size = 5.7f, color = GRAY), left, top + 13.5f, w, Layout.Alignment.ALIGN_CENTER, 1.0f, 1)
            }
            return top + h
        }

        // ------------------------------------------------------------ جدول اصلی

        private fun cellText(col: Int, r: FmeaRiskEntity, idx: Int): String = when (col) {
            0 -> PersianText.fa(idx + 1)
            1 -> listOf(r.processStep, r.equipment).filter { it.isNotBlank() }.joinToString("\n")
            2 -> r.function
            3 -> {
                val types = r.riskTypeList.mapNotNull { FmeaRiskType.from(it)?.fa }.joinToString("، ")
                (if (types.isNotBlank()) "حوزه: $types\n" else "") + r.failureMode
            }
            4 -> r.failureEffect
            5 -> PersianText.fa(r.severity)
            6 -> r.failureCause
            7 -> PersianText.fa(r.occurrence)
            8 -> r.preventionControl
            9 -> r.detectionControl
            10 -> PersianText.fa(r.detection)
            11 -> FmeaScoring.actionPriority(r.severity, r.occurrence, r.detection).short
            12 -> PersianText.fa(r.rpn)
            13 -> buildString {
                append(r.recommendedAction)
                if (r.actionTaken.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("اقدام انجام‌شده: ${r.actionTaken}")
                }
            }
            14 -> r.responsiblePerson
            15 -> if (r.targetDate > 0) JalaliDate.numeric(r.targetDate) else "—"
            16 -> FmeaActionStatus.from(r.actionStatus).fa
            17 -> {
                val rpn = r.residualRpn
                if (rpn != null) "${PersianText.fa(r.residualSeverity)} / ${PersianText.fa(r.residualOccurrence)} / ${PersianText.fa(r.residualDetection)}" else "—"
            }
            18 -> {
                val rpn = r.residualRpn
                if (rpn != null) {
                    val ap = r.residualActionPriority?.let { ActionPriority.from(it)?.short } ?: "—"
                    "${PersianText.fa(rpn)} / $ap"
                } else "—"
            }
            else -> ""
        }

        private fun isCentered(col: Int) = col == 0 || col == 5 || col == 7 || col == 10 || col == 11 || col == 12 || col == 17 || col == 18

        private fun cellPaint(col: Int, r: FmeaRiskEntity): TextPaint = when (col) {
            5, 7, 10, 12 -> tp(bold = true, size = 7.2f, color = TEXT)
            11 -> {
                val ap = FmeaScoring.actionPriority(r.severity, r.occurrence, r.detection)
                tp(bold = true, size = 8f, color = apColor(ap))
            }
            16 -> {
                val status = FmeaActionStatus.from(r.actionStatus)
                tp(bold = true, size = 6.2f, color = when (status) {
                    FmeaActionStatus.DONE -> GREEN
                    FmeaActionStatus.IN_PROGRESS -> ORANGE
                    FmeaActionStatus.OPEN -> RED
                })
            }
            0 -> tp(bold = true, size = 6.4f, color = GRAY)
            else -> tp(size = 6.2f, color = TEXT)
        }

        private fun apColor(ap: ActionPriority): Int = when (ap) {
            ActionPriority.HIGH -> RED
            ActionPriority.MEDIUM -> ORANGE
            ActionPriority.LOW -> GREEN
        }

        private fun apBg(ap: ActionPriority): Int = when (ap) {
            ActionPriority.HIGH -> H_BG
            ActionPriority.MEDIUM -> M_BG
            ActionPriority.LOW -> L_BG
        }

        private fun drawMainTableHeader(top: Float): Float {
            val groupH = 14f
            val colH = 25f
            // ردیف گروه‌ها
            for ((label, range) in COL_GROUPS) {
                val left = COL_LEFT[range.last]
                val right = COL_LEFT[range.first] + COL_WIDTHS[range.first]
                rect(left, top, right, top + groupH, ORG)
                stroke(left, top, right, top + groupH, NAVY, 0.6f)
                drawBlock(label, tp(bold = true, size = 6.7f, color = Color.WHITE), left + 2f, top + 3f, right - left - 4f, Layout.Alignment.ALIGN_CENTER, 1.0f, 1)
            }
            // ردیف عنوان ستون‌ها
            val ty = top + groupH
            rect(CONTENT_L, ty, CONTENT_R, ty + colH, HEADER_SUB)
            for (i in COL_TITLES.indices) {
                val left = COL_LEFT[i]
                val right = left + COL_WIDTHS[i]
                stroke(left, ty, right, ty + colH, GRID, 0.45f)
                val st = layout(COL_TITLES[i], tp(bold = true, size = 5.9f, color = NAVY), COL_WIDTHS[i] - 3f, Layout.Alignment.ALIGN_CENTER, 1.0f, 3)
                canvas.save()
                canvas.clipRect(left, ty, right, ty + colH)
                canvas.translate(left + 1.5f, ty + ((colH - st.height) / 2f).coerceAtLeast(0f))
                st.draw(canvas)
                canvas.restore()
            }
            return ty + colH
        }

        private fun drawMainRows(startY: Float) {
            var idx = 0
            for (r in risks) {
                val layouts = Array(COL_TITLES.size) { c ->
                    layout(
                        cellText(c, r, idx), cellPaint(c, r), COL_WIDTHS[c] - 2 * CELL_PAD_X,
                        if (isCentered(c)) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL,
                        1.1f, MAX_CELL_LINES
                    )
                }
                val contentH = layouts.maxOf { it.height.toFloat() }
                val rowH = (contentH + 2 * CELL_PAD_Y).coerceAtLeast(MIN_ROW_H)
                if (y + rowH > BODY_BOTTOM) {
                    newPage()
                    y = 50f
                    y = drawMainTableHeader(y)
                }
                val top = y
                if (idx % 2 == 1) rect(CONTENT_L, top, CONTENT_R, top + rowH, ZEBRA)
                // رنگ زمینه سلول AP و ریسک باقیمانده
                val ap = FmeaScoring.actionPriority(r.severity, r.occurrence, r.detection)
                rect(COL_LEFT[11], top, COL_LEFT[11] + COL_WIDTHS[11], top + rowH, apBg(ap))
                val rap = FmeaScoring.residualActionPriority(r.residualSeverity, r.residualOccurrence, r.residualDetection)
                if (rap != null) rect(COL_LEFT[18], top, COL_LEFT[18] + COL_WIDTHS[18], top + rowH, apBg(rap))
                // متن سلول‌ها
                for (c in COL_TITLES.indices) {
                    val st = layouts[c]
                    val left = COL_LEFT[c] + CELL_PAD_X
                    val w = COL_WIDTHS[c] - 2 * CELL_PAD_X
                    canvas.save()
                    canvas.clipRect(left - 0.5f, top + CELL_PAD_Y, left + w + 0.5f, top + rowH - CELL_PAD_Y + 1.5f)
                    canvas.translate(left, top + CELL_PAD_Y)
                    st.draw(canvas)
                    canvas.restore()
                }
                // خطوط افقی و عمودی
                hLine(CONTENT_L, CONTENT_R, top, GRID, 0.45f)
                hLine(CONTENT_L, CONTENT_R, top + rowH, GRID, 0.45f)
                for (c in COL_TITLES.indices) {
                    vLine(COL_LEFT[c], top, top + rowH, GRID, 0.45f)
                }
                vLine(CONTENT_R, top, top + rowH, GRID, 0.45f)
                // خط جداکننده گروه‌ها
                for ((_, range) in COL_GROUPS) {
                    vLine(COL_LEFT[range.last], top, top + rowH, GRID, 0.7f)
                }
                y = top + rowH
                idx++
            }
            if (risks.isEmpty()) {
                drawBlock(
                    "هیچ ردیف ارزیابی ریسکی ثبت نشده است.", tp(size = 8f, color = GRAY),
                    CONTENT_L, y + 24f, CONTENT_W, Layout.Alignment.ALIGN_CENTER, 1.1f, 2
                )
                y += 50f
            }
        }

        // ------------------------------------------------------------ پیوست زیست‌محیطی

        private fun envCellText(col: Int, r: FmeaRiskEntity, idx: Int): String = when (col) {
            0 -> PersianText.fa(idx + 1)
            1 -> listOf(r.processStep, r.equipment).filter { it.isNotBlank() }.joinToString("\n")
            2 -> r.aspectCategory
            3 -> r.environmentalAspect
            4 -> r.environmentalImpact
            5 -> {
                val ap = FmeaScoring.actionPriority(r.severity, r.occurrence, r.detection)
                "S/O/D: ${PersianText.fa(r.severity)}/${PersianText.fa(r.occurrence)}/${PersianText.fa(r.detection)}\nAP: ${ap.short}"
            }
            6 -> {
                val sig = FmeaScoring.isEnvironmentalSignificant(r.riskTypeList, r.severity, r.occurrence, r.environmentalSignificant)
                if (sig) "بله — مهم" else "خیر"
            }
            7 -> r.environmentalCriteria.ifBlank {
                FmeaScoring.environmentalCriteriaText(
                    r.riskTypeList, r.severity, r.occurrence,
                    FmeaScoring.isEnvironmentalSignificant(r.riskTypeList, r.severity, r.occurrence, r.environmentalSignificant)
                )
            }
            8 -> r.recommendedAction
            9 -> {
                val date = if (r.targetDate > 0) JalaliDate.numeric(r.targetDate) else ""
                listOf(r.responsiblePerson, date).filter { it.isNotBlank() }.joinToString("\n")
            }
            10 -> FmeaActionStatus.from(r.actionStatus).fa
            else -> ""
        }

        private fun drawEnvHeader(top: Float): Float {
            val titleH = 22f
            drawBlock(
                "پیوست ۱ — جنبه‌های زیست‌محیطی و ارزیابی اهمیت (ISO 14001:2015)",
                tp(bold = true, size = 9f, color = ORG), CONTENT_L, top, CONTENT_W, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1
            )
            drawBlock(
                "جنبه‌های زیست‌محیطی مرتبط با ردیف‌های دارای حوزه «محیط زیست»؛ معیار اهمیت: S ≥ ۷ یا (S ≥ ۴ و O ≥ ۶) و قابل بازنویسی توسط تیم ارزیابی",
                tp(size = 6.2f, color = GRAY), CONTENT_L, top + 12f, CONTENT_W, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1
            )
            val hy = top + titleH
            val hH = 24f
            rect(CONTENT_L, hy, CONTENT_R, hy + hH, HEADER_SUB)
            for (i in ENV_TITLES.indices) {
                val left = ENV_LEFT[i]
                val right = left + ENV_WIDTHS[i]
                stroke(left, hy, right, hy + hH, GRID, 0.45f)
                val st = layout(ENV_TITLES[i], tp(bold = true, size = 5.9f, color = NAVY), ENV_WIDTHS[i] - 3f, Layout.Alignment.ALIGN_CENTER, 1.0f, 3)
                canvas.save()
                canvas.clipRect(left, hy, right, hy + hH)
                canvas.translate(left + 1.5f, hy + ((hH - st.height) / 2f).coerceAtLeast(0f))
                st.draw(canvas)
                canvas.restore()
            }
            return hy + hH
        }

        private fun drawEnvTable() {
            val envRisks = risks.filter { FmeaRiskType.ENVIRONMENT.name in it.riskTypeList }
            y = drawEnvHeader(52f)
            var idx = 0
            for (r in envRisks) {
                val layouts = Array(ENV_TITLES.size) { c ->
                    val centered = c == 0 || c == 5 || c == 6 || c == 10
                    layout(
                        envCellText(c, r, idx), tp(bold = c == 6 || c == 10, size = 6.2f,
                            color = if (c == 6 && FmeaScoring.isEnvironmentalSignificant(r.riskTypeList, r.severity, r.occurrence, r.environmentalSignificant)) RED else TEXT),
                        ENV_WIDTHS[c] - 2 * CELL_PAD_X,
                        if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL,
                        1.1f, 12
                    )
                }
                val contentH = layouts.maxOf { it.height.toFloat() }
                val rowH = (contentH + 2 * CELL_PAD_Y).coerceAtLeast(MIN_ROW_H)
                if (y + rowH > BODY_BOTTOM) {
                    newPage()
                    y = drawEnvHeader(50f)
                }
                val top = y
                if (idx % 2 == 1) rect(CONTENT_L, top, CONTENT_R, top + rowH, ZEBRA)
                for (c in ENV_TITLES.indices) {
                    val st = layouts[c]
                    val left = ENV_LEFT[c] + CELL_PAD_X
                    val w = ENV_WIDTHS[c] - 2 * CELL_PAD_X
                    canvas.save()
                    canvas.clipRect(left - 0.5f, top + CELL_PAD_Y, left + w + 0.5f, top + rowH - CELL_PAD_Y + 1.5f)
                    canvas.translate(left, top + CELL_PAD_Y)
                    st.draw(canvas)
                    canvas.restore()
                }
                hLine(CONTENT_L, CONTENT_R, top, GRID, 0.45f)
                hLine(CONTENT_L, CONTENT_R, top + rowH, GRID, 0.45f)
                for (c in ENV_TITLES.indices) vLine(ENV_LEFT[c], top, top + rowH, GRID, 0.45f)
                vLine(CONTENT_R, top, top + rowH, GRID, 0.45f)
                y = top + rowH
                idx++
            }
            if (envRisks.isEmpty()) {
                drawBlock(
                    "در این کاربرگ ردیفی با حوزه ریسک «محیط زیست» ثبت نشده است.",
                    tp(size = 8f, color = GRAY), CONTENT_L, y + 20f, CONTENT_W, Layout.Alignment.ALIGN_CENTER, 1.1f, 2
                )
            }
        }

        // ------------------------------------------------------------ پیوست مقیاس‌های امتیازدهی

        private fun drawScaleColumn(title: String, subtitle: String, headerColor: Int, levels: List<ir.hse.system.core.fmea.ScaleLevel>, left: Float, width: Float, top: Float) {
            val innerW = width - 22f
            val headH = 24f
            rect(left, top, left + width, top + headH, headerColor)
            drawBlock(title, tp(bold = true, size = 8.2f, color = Color.WHITE), left + 2f, top + 2.5f, width - 4f, Layout.Alignment.ALIGN_CENTER, 1.05f, 1)
            drawBlock(subtitle, tp(size = 5.9f, color = Color.WHITE), left + 2f, top + 12.5f, width - 4f, Layout.Alignment.ALIGN_CENTER, 1.05f, 1)

            val numberPaint = tp(bold = true, size = 8f, color = headerColor)
            val titlePaint = tp(bold = true, size = 6.7f, color = TEXT)
            val descPaint = tp(size = 6.1f, color = GRAY)
            var yy = top + headH
            for (level in levels) {
                val titleLayout = layout("${PersianText.fa(level.value)} — ${level.title}", titlePaint, innerW - 2f, Layout.Alignment.ALIGN_NORMAL, 1.08f, 1)
                val descLayout = layout(level.description, descPaint, innerW - 2f, Layout.Alignment.ALIGN_NORMAL, 1.1f, 3)
                val rowH = (titleLayout.height + descLayout.height + 7f).coerceAtLeast(24f)
                if (yy + rowH > BODY_BOTTOM) break
                if (level.value % 2 == 0) rect(left, yy, left + width, yy + rowH, ZEBRA)
                rect(left + width - 19f, yy + (rowH - 12f) / 2f, left + width - 3f, yy + (rowH + 12f) / 2f, headerColor)
                drawBlock(PersianText.fa(level.value), numberPaint, left + width - 19f, yy + (rowH - 10f) / 2f, 16f, Layout.Alignment.ALIGN_CENTER, 1.0f, 1)
                canvas.save()
                canvas.translate(left + 4f, yy + 3f)
                titleLayout.draw(canvas)
                canvas.translate(0f, titleLayout.height.toFloat() + 0.5f)
                descLayout.draw(canvas)
                canvas.restore()
                hLine(left, left + width, yy + rowH, GRID, 0.4f)
                yy += rowH
            }
            stroke(left, top, left + width, yy, GRID, 0.6f)
        }

        private fun drawGuideScales() {
            y = 50f
            drawBlock(
                "پیوست ۲ — راهنمای امتیازدهی شدت (S)، وقوع (O) و کشف (D) — مقیاس ۱ تا ۱۰",
                tp(bold = true, size = 9.5f, color = ORG), CONTENT_L, y, CONTENT_W, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1
            )
            drawBlock(
                "مقیاس‌ها مطابق AIAG-VDA FMEA Handbook (2019) و کاربردی‌سازی برای ایمنی، بهداشت و محیط زیست صنعت فولاد؛ عدد ۱۰ بدترین/بیشترین وضعیت است.",
                tp(size = 6.4f, color = GRAY), CONTENT_L, y + 13f, CONTENT_W, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1
            )
            val top = y + 27f
            val gap = 10f
            val colW = (CONTENT_W - 2 * gap) / 3f
            // چیدمان راست به چپ: شدت (راست)، وقوع (وسط)، کشف (چپ)
            drawScaleColumn("شدت پیامد (Severity)", "بدترین پیامد قابل تصور (ایمنی / بهداشت / محیط زیست)", RED, FmeaScales.severity, CONTENT_R - colW, colW, top)
            drawScaleColumn("وقوع (Occurrence)", "احتمال یا بسامد رخداد علت خرابی", ORANGE, FmeaScales.occurrence, CONTENT_R - 2 * colW - gap, colW, top)
            drawScaleColumn("کشف (Detection)", "توان کنترل‌های فعلی در کشف پیش از بروز پیامد", ORG, FmeaScales.detection, CONTENT_L, colW, top)
        }

        // ------------------------------------------------------------ پیوست جدول AP، گام‌ها، استانداردها و امضا

        private fun drawGuideAp() {
            y = 50f
            // ---------- پنل راست: جدول AP
            val matrixW = 300f
            val matrixLeft = CONTENT_R - matrixW
            drawBlock(
                "جدول اولویت اقدام (AP) — AIAG-VDA 2019",
                tp(bold = true, size = 8.4f, color = ORG), matrixLeft, y, matrixW, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1
            )
            var my = y + 13f
            val sW = 30f
            val dW = 34f
            val oW = (matrixW - sW - dW) / 5f
            val oBands = listOf("۱" to 1, "۲–۳" to 2, "۴–۵" to 4, "۶–۷" to 6, "۸–۱۰" to 8)
            val dBands = listOf("۱" to 1, "۲–۴" to 2, "۵–۶" to 5, "۷–۱۰" to 7)
            val sBands = listOf("۹–۱۰" to 10, "۷–۸" to 7, "۴–۶" to 4, "۲–۳" to 2, "۱" to 1)
            // ردیف سرستون‌ها (۲ ردیف)
            val xDLeft = matrixLeft
            val xSLeft = xDLeft + dW // چون راست‌به‌چپ از چپ‌ترین ستون جدول شروع می‌کنیم: [O5..O1][D][S]
            // ستون‌ها از چپ به راست: O(8-10) ... O(1), D, S  → در نمایش راست‌به‌چپ، S در راست‌ترین خانه است
            val oLefts = FloatArray(5) { i -> matrixLeft + (4 - i) * oW } // i=0 → O=1 در راست‌ترین ستون O
            val sLeft = matrixLeft + 5 * oW + dW
            val dLeft = matrixLeft + 5 * oW
            // سرستون O (بالای ۵ ستون O)
            val head1 = 12f
            rect(matrixLeft, my, matrixLeft + 5 * oW, my + head1, ORG)
            drawBlock("بسامد وقوع (O)", tp(bold = true, size = 6.2f, color = Color.WHITE), matrixLeft, my + 2.4f, 5 * oW, Layout.Alignment.ALIGN_CENTER, 1f, 1)
            rect(dLeft, my, sLeft, my + head1, SOFT)
            rect(sLeft, my, matrixLeft + matrixW, my + head1, SOFT)
            val head2 = 14f
            val hy2 = my + head1
            rect(matrixLeft, hy2, matrixLeft + 5 * oW, hy2 + head2, HEADER_SUB)
            oBands.forEachIndexed { i, (label, _) ->
                val l = oLefts[i]
                stroke(l, hy2, l + oW, hy2 + head2, GRID, 0.4f)
                drawBlock(label, tp(bold = true, size = 6.2f, color = NAVY), l, hy2 + 3f, oW, Layout.Alignment.ALIGN_CENTER, 1f, 1)
            }
            rect(dLeft, hy2, dLeft + dW, hy2 + head2, HEADER_SUB)
            stroke(dLeft, hy2, sLeft, hy2 + head2, GRID, 0.4f)
            drawBlock("کشف (D)", tp(bold = true, size = 6f, color = NAVY), dLeft, hy2 + 3f, dW, Layout.Alignment.ALIGN_CENTER, 1f, 1)
            rect(sLeft, hy2, sLeft + sW, hy2 + head2, HEADER_SUB)
            stroke(sLeft, hy2, sLeft + sW, hy2 + head2, GRID, 0.4f)
            drawBlock("شدت (S)", tp(bold = true, size = 6f, color = NAVY), sLeft, hy2 + 3f, sW, Layout.Alignment.ALIGN_CENTER, 1f, 1)
            my = hy2 + head2
            val rowH = 12.2f
            for ((sLabel, sRep) in sBands) {
                val bandTop = my
                for ((dLabel, dRep) in dBands) {
                    for (i in 0 until 5) {
                        val (_, oRep) = oBands[i]
                        val ap = FmeaScoring.actionPriority(sRep, oRep, dRep)
                        val l = oLefts[i]
                        rect(l, my, l + oW, my + rowH, apBg(ap))
                        stroke(l, my, l + oW, my + rowH, GRID, 0.4f)
                        drawBlock(ap.short, tp(bold = true, size = 6.8f, color = apColor(ap)), l, my + 2.2f, oW, Layout.Alignment.ALIGN_CENTER, 1f, 1)
                    }
                    rect(dLeft, my, dLeft + dW, my + rowH, ZEBRA)
                    stroke(dLeft, my, dLeft + dW, my + rowH, GRID, 0.4f)
                    drawBlock(dLabel, tp(size = 6f, color = TEXT), dLeft, my + 2.5f, dW, Layout.Alignment.ALIGN_CENTER, 1f, 1)
                    my += rowH
                }
                val bandH = my - bandTop
                rect(sLeft, bandTop, sLeft + sW, bandTop + bandH, SOFT)
                stroke(sLeft, bandTop, sLeft + sW, bandTop + bandH, GRID, 0.5f)
                drawBlock(sLabel, tp(bold = true, size = 6.4f, color = NAVY), sLeft, bandTop + bandH / 2f - 5f, sW, Layout.Alignment.ALIGN_CENTER, 1f, 1)
            }
            val matrixBottom = my
            // راهنمای رنگ و توضیح AP
            val legendTop = matrixBottom + 6f
            val legends = listOf(
                Triple(ActionPriority.HIGH, "H — اقدام الزامی: تعریف اقدام اصلاحی یا مستندسازی توجیه پذیرش ریسک", RED),
                Triple(ActionPriority.MEDIUM, "M — اقدام توصیه‌شده: در صورت عدم اقدام، توجیه مستند شود", ORANGE),
                Triple(ActionPriority.LOW, "L — اقدام اختیاری: کنترل‌های موجود کافی تلقی می‌شود", GREEN)
            )
            legends.forEachIndexed { i, (ap, text, color) ->
                val ly = legendTop + i * 13f
                rect(matrixLeft, ly, matrixLeft + 22f, ly + 10f, apBg(ap))
                stroke(matrixLeft, ly, matrixLeft + 22f, ly + 10f, GRID, 0.4f)
                drawBlock(ap.short, tp(bold = true, size = 6.6f, color = color), matrixLeft, ly + 2f, 22f, Layout.Alignment.ALIGN_CENTER, 1f, 1)
                drawBlock(text, tp(size = 6f, color = TEXT), matrixLeft + 26f, ly + 2f, matrixW - 26f, Layout.Alignment.ALIGN_NORMAL, 1f, 1)
            }

            // ---------- پنل چپ: گام‌های هفت‌گانه و استانداردها
            val leftPanelLeft = CONTENT_L
            val leftPanelW = matrixLeft - 14f - CONTENT_L
            var ly = y
            drawBlock("گام‌های هفت‌گانه AIAG-VDA", tp(bold = true, size = 8.4f, color = ORG), leftPanelLeft, ly, leftPanelW, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
            ly += 13f
            for (step in FmeaReference.steps) {
                val t = "${step.number}. ${step.title}"
                val titleH = drawBlock(t, tp(bold = true, size = 6.8f, color = NAVY), leftPanelLeft, ly, leftPanelW, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
                ly += titleH + 0.5f
                val descH = drawBlock(step.description, tp(size = 6.1f, color = TEXT), leftPanelLeft, ly, leftPanelW, Layout.Alignment.ALIGN_NORMAL, 1.1f, 2)
                ly += descH + 2.2f
                if (ly > 330f) break
            }
            ly += 3f
            drawBlock("استانداردهای مرجع", tp(bold = true, size = 8.4f, color = ORG), leftPanelLeft, ly, leftPanelW, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
            ly += 13f
            for (std in FmeaReference.standards) {
                val h = drawBlock("• ${std.code} — ${std.title}", tp(size = 6.1f, color = TEXT), leftPanelLeft, ly, leftPanelW, Layout.Alignment.ALIGN_NORMAL, 1.08f, 1)
                ly += h + 1.6f
                if (ly > 420f) break
            }

            // ---------- کادر نکات کاربرگ (زیر جدول AP / پنل چپ)
            val notesTop = maxOf(legendTop + 3 * 13f, ly) + 6f
            val notesH = 34f
            rect(CONTENT_L, notesTop, CONTENT_R, notesTop + notesH, SOFT)
            stroke(CONTENT_L, notesTop, CONTENT_R, notesTop + notesH, GRID, 0.5f)
            val noteText = "نکته ۱: اولویت اقدام (AP) ملاک اصلی تصمیم‌گیری است و RPN = S×O×D صرفاً شاخص مکمل برای روند و مقایسه است. " +
                "نکته ۲: ریسک باقیمانده پس از اجرای اقدام و با امتیازدهی مجدد S′/O′/D′ ارزیابی می‌شود. " +
                "نکته ۳: جنبه زیست‌محیطی در صورت دارا بودن شرایط (S ≥ ۷ یا S ≥ ۴ و O ≥ ۶) یا تصمیم مستند تیم، «مهم» محسوب و نیازمند کنترل عملیاتی و پایش است (ISO 14001 بند ۶.۱.۲)."
            drawBlock(noteText, tp(size = 6.1f, color = TEXT), CONTENT_L + 5f, notesTop + 4f, CONTENT_W - 10f, Layout.Alignment.ALIGN_NORMAL, 1.18f, 3)

            // ---------- کادر امضا
            val sigTop = (notesTop + notesH + 8f).coerceAtMost(BODY_BOTTOM - 66f)
            val roles = listOf("ارزیاب", "سرپرست واحد / فرایند", "مدیر HSE", "تأییدکننده (مدیریت)")
            val sigW = CONTENT_W / 4f
            val sigHeadH = 15f
            val sigBodyH = 42f
            val first = risks.firstOrNull()
            for (i in roles.indices) {
                val left = CONTENT_R - (i + 1) * sigW
                rect(left, sigTop, left + sigW, sigTop + sigHeadH, ORG)
                stroke(left, sigTop, left + sigW, sigTop + sigBodyH + sigHeadH, GRID, 0.5f)
                drawBlock(roles[i], tp(bold = true, size = 6.7f, color = Color.WHITE), left, sigTop + 3.5f, sigW, Layout.Alignment.ALIGN_CENTER, 1f, 1)
                val bodyTop = sigTop + sigHeadH
                if (i == 0 && first != null && first.assessorName.isNotBlank()) {
                    drawBlock("نام: ${first.assessorName}", tp(size = 6.3f, color = TEXT), left + 4f, bodyTop + 5f, sigW - 8f, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
                } else {
                    drawBlock("نام: ......................................", tp(size = 6.3f, color = TEXT), left + 4f, bodyTop + 5f, sigW - 8f, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
                }
                drawBlock("امضا:", tp(size = 6.3f, color = TEXT), left + 4f, bodyTop + 17f, sigW - 8f, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
                drawBlock("تاریخ: ..................", tp(size = 6.3f, color = TEXT), left + 4f, bodyTop + 29f, sigW - 8f, Layout.Alignment.ALIGN_NORMAL, 1.05f, 1)
            }
        }

        // ------------------------------------------------------------ رندر کلی

        fun render(): PdfDocument {
            startPage()
            y = 47f
            y = drawMetaBlock(y) + 4f
            y = drawKpiStrip(y) + 5f
            y = drawMainTableHeader(y)
            drawMainRows(y)

            val hasEnv = risks.any { FmeaRiskType.ENVIRONMENT.name in it.riskTypeList }
            if (hasEnv) {
                newPage()
                drawEnvTable()
            }

            newPage()
            drawGuideScales()

            newPage()
            drawGuideAp()

            finishPage()
            return doc
        }
    }

    /** ساخت (یا به‌روزرسانی) فایل PDF کاربرگ در حافظه خصوصی برنامه؛ مسیر فایل برگردانده می‌شود */
    fun build(context: Context, worksheetNo: String, risks: List<FmeaRiskEntity>): File {
        val dir = File(context.filesDir, "fmea_pdf").apply { mkdirs() }
        val safeNo = worksheetNo.replace(Regex("[^A-Za-z0-9۰-۹_-]"), "_").ifBlank { "all" }
        val file = File(dir, "fmea_$safeNo.pdf")
        val fonts = Fonts.load(context)
        val logoLarge = BitmapFactory.decodeResource(context.resources, R.drawable.misco_logo_large)

        val first = Writer(fonts, worksheetNo, risks, logoLarge, 0)
        first.render()
        val total = first.pageCount
        first.doc.close()

        val second = Writer(fonts, worksheetNo, risks, logoLarge, total)
        second.render()
        FileOutputStream(file).use { out -> second.doc.writeTo(out) }
        second.doc.close()
        return file
    }
}
