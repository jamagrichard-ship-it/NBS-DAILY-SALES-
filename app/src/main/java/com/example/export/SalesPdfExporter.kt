package com.example.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems
import com.example.data.local.DeliveryRecordEntity
import com.example.data.local.ProductMasterEntity
import com.example.domain.analytics.ProductSortBy
import com.example.domain.analytics.ProductTimeframe
import com.example.domain.analytics.SalesAnalyticsEngine
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.SupplierCatalog
import java.io.ByteArrayOutputStream
import java.util.Locale

enum class SalesPdfCategory(val label: String, val fileSlug: String, val accentHex: String) {
    MTD("MTD Summary", "MTD_Summary", "#FDE067"),
    DAILY_SALES("Daily Sales", "Daily_Sales", "#B8F056"),
    BESTSELLER("Bestseller (Revenue)", "Bestseller_Revenue", "#F5B8C8"),
    MOST_SOLD_QUANTITY("Most Sold Qty", "Most_Sold_Quantity", "#7BE3C4")
}

data class EomExportRow(
    val itemCode: String,
    val itemDescription: String,
    val supplierCategory: String,
    val pastQty: Int,
    val actualQty: Int? = null,
    val soldPcs: Int = maxOf(0, pastQty - (actualQty ?: pastQty))
)

object SalesPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f) // 523f
    private const val BOTTOM_SAFE_Y = PAGE_HEIGHT - 64f // 778f

    private class PdfCursor(
        val document: PdfDocument,
        val headerDrawer: (Canvas, Int) -> Float
    ) {
        var pageNumber: Int = 1
        var page: PdfDocument.Page = document.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        )
        val canvas: Canvas get() = page.canvas
        var y: Float = headerDrawer(page.canvas, pageNumber)

        fun ensureSpace(neededHeight: Float, repeatTableHeader: ((Canvas) -> Float)? = null) {
            if (y + neededHeight <= BOTTOM_SAFE_Y) return
            drawPdfFooter(page.canvas, pageNumber)
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            y = headerDrawer(page.canvas, pageNumber)
            if (repeatTableHeader != null) {
                y = repeatTableHeader(page.canvas)
            }
        }

        fun finishAndToBytes(): ByteArray {
            drawPdfFooter(page.canvas, pageNumber)
            document.finishPage(page)
            val out = ByteArrayOutputStream()
            document.writeTo(out)
            document.close()
            return out.toByteArray()
        }
    }

    private inline fun tryRenderPdf(
        title: String,
        subtitle: String,
        fallbackLines: () -> List<String>,
        nativeRenderer: (PdfDocument) -> ByteArray
    ): ByteArray {
        val doc = PdfDocument()
        return try {
            nativeRenderer(doc)
        } catch (e: IllegalStateException) {
            runCatching { doc.close() }
            buildRawPdf14Bytes(title = title, subtitle = subtitle, lines = fallbackLines())
        } catch (e: UnsatisfiedLinkError) {
            runCatching { doc.close() }
            buildRawPdf14Bytes(title = title, subtitle = subtitle, lines = fallbackLines())
        }
    }

    /**
     * Standards-compliant A4 PDF-1.4 writer used if Android native PdfDocument is unavailable.
     */
    private fun buildRawPdf14Bytes(
        title: String,
        subtitle: String,
        lines: List<String>
    ): ByteArray {
        fun sanitize(text: String): String = text
            .replace("₱", "PHP ")
            .replace("•", "-")
            .replace("—", "-")
            .replace("→", "->")
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .filter { it.code in 32..126 }

        val linesPerPage = 44
        val pages = lines.ifEmpty { listOf("No records found.") }.chunked(linesPerPage)
        val totalPages = pages.size

        // Objects:
        // 1: Catalog, 2: Pages, 3: Font (Helvetica), 4: FontBold (Helvetica-Bold)
        // Then per page i (0..totalPages-1): 5 + 2*i = Page, 6 + 2*i = Content stream
        val objects = mutableListOf<String>()
        val kidsRefs = (0 until totalPages).joinToString(" ") { "${5 + it * 2} 0 R" }
        objects.add("<< /Type /Catalog /Pages 2 0 R >>")
        objects.add("<< /Type /Pages /Kids [$kidsRefs] /Count $totalPages >>")
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>")
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>")

        pages.forEachIndexed { pageIdx, pageLines ->
            val pageObjNum = 5 + pageIdx * 2
            val contentObjNum = pageObjNum + 1
            val stream = buildString {
                appendLine("0.094 0.106 0.157 rg")
                appendLine("0 742 595 100 re f")
                appendLine("BT /F2 15 Tf 1 1 1 rg 36 802 Td (${sanitize("MY SALE REPORT - $title")}) Tj ET")
                appendLine("BT /F1 9 Tf 0.85 0.88 0.94 rg 36 782 Td (${sanitize(subtitle)}) Tj ET")
                appendLine("BT /F1 8.5 Tf 0.85 0.88 0.94 rg 36 764 Td (${sanitize("Prepared by: ${Formatters.PROMODISER_DISPLAY_NAME}")}) Tj ET")
                var yPos = 716
                for (line in pageLines) {
                    appendLine("BT /F1 9 Tf 0.1 0.11 0.16 rg 36 $yPos Td (${sanitize(line)}) Tj ET")
                    yPos -= 14
                }
                appendLine("0.85 0.88 0.92 RG 36 46 m 559 46 l S")
                appendLine("BT /F2 8.5 Tf 0.36 0.39 0.47 rg 36 28 Td (${sanitize("Prepared by: ${Formatters.PROMODISER_DISPLAY_NAME}")}) Tj ET")
                appendLine("BT /F1 8.5 Tf 0.36 0.39 0.47 rg 510 28 Td (Page ${pageIdx + 1}/$totalPages) Tj ET")
            }
            val streamBytes = stream.toByteArray(Charsets.US_ASCII)
            objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents $contentObjNum 0 R >>")
            objects.add("<< /Length ${streamBytes.size} >>\nstream\n$stream\nendstream")
        }

        val out = StringBuilder()
        out.append("%PDF-1.4\n")
        val offsets = mutableListOf(0)
        objects.forEachIndexed { idx, body ->
            offsets.add(out.length)
            out.append("${idx + 1} 0 obj\n$body\nendobj\n")
        }
        val xrefPos = out.length
        out.append("xref\n0 ${objects.size + 1}\n")
        out.append("0000000000 65535 f \n")
        for (i in 1..objects.size) {
            out.append(String.format(Locale.US, "%010d 00000 n \n", offsets[i]))
        }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        return out.toString().toByteArray(Charsets.US_ASCII)
    }

    private val headerBgPaint = Paint().apply { color = Color.parseColor("#181B28") }
    private val cardBgPaint = Paint().apply { color = Color.parseColor("#F5F7FA") }
    private val zebraBgPaint = Paint().apply { color = Color.parseColor("#FAFBFD") }
    private val dividerPaint = Paint().apply {
        color = Color.parseColor("#DCE2EC")
        strokeWidth = 0.8f
    }
    private val boxBorderPaint = Paint().apply {
        color = Color.parseColor("#CBD5E1")
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val titleWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 17.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val subtitleLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        textSize = 9.5f
    }
    private val badgeDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#181B28")
        textSize = 8.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 8.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#181B28")
        textSize = 9.5f
    }
    private val bodyMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = 8.5f
    }
    private val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#181B28")
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val negativeBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C62828")
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val positiveBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B5E20")
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rightLabelPaint = Paint(labelPaint).apply { textAlign = Paint.Align.RIGHT }
    private val rightBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
    private val rightBodyBoldPaint = Paint(bodyBoldPaint).apply { textAlign = Paint.Align.RIGHT }

    private fun drawPdfFooter(canvas: Canvas, pageNumber: Int) {
        val footerLinePaint = Paint().apply {
            color = Color.parseColor("#DCE2EC")
            strokeWidth = 1f
        }
        val footerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5B6478")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerRightPaint = Paint(footerTextPaint).apply {
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val lineY = PAGE_HEIGHT - 44f
        canvas.drawLine(MARGIN, lineY, PAGE_WIDTH - MARGIN, lineY, footerLinePaint)
        canvas.drawText(
            "Prepared by: ${Formatters.PROMODISER_DISPLAY_NAME}",
            MARGIN,
            PAGE_HEIGHT - 26f,
            footerTextPaint
        )
        canvas.drawText(
            "Page $pageNumber",
            PAGE_WIDTH - MARGIN,
            PAGE_HEIGHT - 26f,
            footerRightPaint
        )
    }

    private fun drawStandardBanner(
        canvas: Canvas,
        reportType: String,
        accentHex: String,
        branchLine: String,
        periodLine: String,
        pageNumber: Int
    ): Float {
        val headerHeight = if (pageNumber == 1) 116f else 72f
        val accentPaint = Paint().apply { color = Color.parseColor(accentHex) }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerHeight, headerBgPaint)
        canvas.drawRect(0f, headerHeight - 4f, PAGE_WIDTH.toFloat(), headerHeight, accentPaint)

        if (pageNumber == 1) {
            canvas.drawText("MY SALE REPORT", MARGIN, 32f, titleWhitePaint)

            val pillWidth = badgeDarkPaint.measureText(reportType) + 18f
            val pillLeft = (PAGE_WIDTH - MARGIN - pillWidth).coerceAtLeast(MARGIN + 220f)
            canvas.drawRoundRect(pillLeft, 16f, PAGE_WIDTH - MARGIN, 36f, 6f, 6f, accentPaint)
            canvas.drawText(reportType, pillLeft + 9f, 29f, badgeDarkPaint)

            val branchWrapped = wrapLines("BRANCH: $branchLine", subtitleLightPaint, CONTENT_WIDTH)
            var subY = 56f
            for (line in branchWrapped.take(2)) {
                canvas.drawText(line, MARGIN, subY, subtitleLightPaint)
                subY += 14f
            }
            canvas.drawText(periodLine, MARGIN, subY.coerceAtLeast(74f), subtitleLightPaint)
            canvas.drawText(
                "PREPARED BY: ${Formatters.PROMODISER_DISPLAY_NAME}",
                MARGIN,
                (subY + 15f).coerceAtLeast(91f),
                subtitleLightPaint
            )
            return headerHeight + 18f
        } else {
            canvas.drawText("MY SALE REPORT — $reportType (CONT.)", MARGIN, 30f, titleWhitePaint.apply { textSize = 13.5f })
            titleWhitePaint.textSize = 17.5f
            canvas.drawText("$branchLine  •  $periodLine", MARGIN, 50f, subtitleLightPaint)
            return headerHeight + 14f
        }
    }

    private fun wrapLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int = 3): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return listOf("—")
        val lines = mutableListOf<String>()
        var remaining = clean
        while (remaining.isNotEmpty() && lines.size < maxLines) {
            val count = paint.breakText(remaining, true, maxWidth, null)
            if (count <= 0) break
            if (count >= remaining.length) {
                lines.add(remaining)
                remaining = ""
            } else {
                var splitIdx = count
                val lastSpace = remaining.lastIndexOf(' ', startIndex = (count - 1).coerceAtLeast(0))
                if (lastSpace > count / 2) {
                    splitIdx = lastSpace + 1
                }
                lines.add(remaining.substring(0, splitIdx).trimEnd())
                remaining = remaining.substring(splitIdx).trimStart()
            }
        }
        if (remaining.isNotEmpty() && lines.isNotEmpty()) {
            val last = lines.last()
            lines[lines.lastIndex] = if (last.length > 3) last.dropLast(1) + "…" else "$last…"
        }
        return lines
    }

    private fun drawKpiRow(canvas: Canvas, topY: Float, cards: List<Pair<String, String>>): Float {
        val gap = 10f
        val cardW = (CONTENT_WIDTH - gap * (cards.size - 1)) / cards.size.toFloat()
        val cardH = 54f
        cards.forEachIndexed { idx, (label, value) ->
            val left = MARGIN + idx * (cardW + gap)
            canvas.drawRoundRect(left, topY, left + cardW, topY + cardH, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(left, topY, left + cardW, topY + cardH, 8f, 8f, boxBorderPaint)
            val fittedLabel = wrapLines(label, labelPaint, cardW - 16f, 1).first()
            val fittedValue = wrapLines(value, bodyBoldPaint, cardW - 16f, 1).first()
            canvas.drawText(fittedLabel, left + 10f, topY + 19f, labelPaint)
            canvas.drawText(fittedValue, left + 10f, topY + 40f, bodyBoldPaint)
        }
        return topY + cardH + 16f
    }

    fun buildDailyReportPdfBytes(
        reportWithItems: DailyReportWithItems,
        branch: BranchEntity,
        mtdSalesCentavos: Long,
        productsByCode: Map<String, ProductMasterEntity> = emptyMap()
    ): ByteArray {
        val branchLine = "${branch.code} ${branch.name}"
        val periodLine = "DATE: ${Formatters.formatReportDateUppercase(reportWithItems.report.reportDate)}"
        return tryRenderPdf(
            title = "DAILY SALES REPORT",
            subtitle = "$branchLine | $periodLine",
            fallbackLines = {
                buildList {
                    if (reportWithItems.items.isEmpty()) {
                        add("NO SOLD ITEM FOR TODAY (0 PCS | PHP 0.00)")
                    } else {
                        reportWithItems.items.forEach { item ->
                            val sup = SupplierCatalog.shortLabel(
                                item.supplierCategory.ifBlank { productsByCode[item.productCode]?.supplierCategory.orEmpty() }
                            )
                            val unit = if (item.quantity > 0) Math.round(item.amountCentavos.toDouble() / item.quantity) else 0L
                            add("${item.productCode} | $sup | ${item.quantity} PCS x ${Formatters.formatPeso(unit)} = ${Formatters.formatPeso(item.amountCentavos)}")
                        }
                    }
                    add("")
                    add("TOTAL QTY SOLD: ${reportWithItems.report.totalQuantity} PCS")
                    add("TOTAL DAILY SALES: ${Formatters.formatPeso(reportWithItems.report.totalAmountCentavos)}")
                    add("MTD SALES (${branch.code}): ${Formatters.formatPeso(mtdSalesCentavos)}")
                }
            }
        ) { document ->
        val cursor = PdfCursor(document) { c, pageNum ->
            drawStandardBanner(
                canvas = c,
                reportType = "DAILY SALES REPORT",
                accentHex = "#B8F056",
                branchLine = branchLine,
                periodLine = periodLine,
                pageNumber = pageNum
            )
        }

        fun drawItemsTableHeader(c: Canvas): Float {
            val top = cursor.y
            c.drawRoundRect(MARGIN, top - 13f, PAGE_WIDTH - MARGIN, top + 10f, 5f, 5f, cardBgPaint)
            c.drawText("ITEM CODE", MARGIN + 6f, top, labelPaint)
            c.drawText("SUPPLIER", MARGIN + 125f, top, labelPaint)
            c.drawText("QTY", MARGIN + 305f, top, rightLabelPaint)
            c.drawText("UNIT PRICE", MARGIN + 405f, top, rightLabelPaint)
            c.drawText("TOTAL SOLD", PAGE_WIDTH - MARGIN - 6f, top, rightLabelPaint)
            return top + 20f
        }

        cursor.y = drawItemsTableHeader(cursor.canvas)

        if (reportWithItems.items.isEmpty()) {
            cursor.canvas.drawText("NO SOLD ITEM FOR TODAY", MARGIN + 6f, cursor.y, bodyBoldPaint)
            cursor.canvas.drawText("—", MARGIN + 125f, cursor.y, bodyMutedPaint)
            cursor.canvas.drawText("0 PCS", MARGIN + 305f, cursor.y, rightBodyPaint)
            cursor.canvas.drawText("₱0.00", MARGIN + 405f, cursor.y, rightBodyPaint)
            cursor.canvas.drawText(Formatters.formatPeso(0L), PAGE_WIDTH - MARGIN - 6f, cursor.y, rightBodyBoldPaint)
            cursor.y += 14f
            cursor.canvas.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
            cursor.y += 14f
        } else {
            reportWithItems.items.forEachIndexed { idx, item ->
                val supplierRaw = item.supplierCategory.ifBlank {
                    productsByCode[item.productCode]?.supplierCategory.orEmpty()
                }
                val supplierShort = SupplierCatalog.shortLabel(supplierRaw)
                val codeLines = wrapLines(item.productCode, bodyBoldPaint, 112f, 2)
                val supLines = wrapLines(supplierShort, bodyMutedPaint, 120f, 2)
                val rowLines = maxOf(codeLines.size, supLines.size)
                val rowHeight = rowLines * 12f + 12f

                cursor.ensureSpace(rowHeight + 6f) { drawItemsTableHeader(it) }
                val c = cursor.canvas
                if (idx % 2 == 1) {
                    c.drawRect(MARGIN, cursor.y - 11f, PAGE_WIDTH - MARGIN, cursor.y + rowHeight - 13f, zebraBgPaint)
                }
                codeLines.forEachIndexed { lineIdx, line ->
                    c.drawText(line, MARGIN + 6f, cursor.y + lineIdx * 12f, bodyBoldPaint)
                }
                supLines.forEachIndexed { lineIdx, line ->
                    c.drawText(line, MARGIN + 125f, cursor.y + lineIdx * 12f, bodyMutedPaint)
                }
                val unitCentavos = if (item.quantity > 0) {
                    Math.round(item.amountCentavos.toDouble() / item.quantity.toDouble())
                } else {
                    0L
                }
                c.drawText("${item.quantity} PCS", MARGIN + 305f, cursor.y, rightBodyPaint)
                c.drawText(Formatters.formatPeso(unitCentavos), MARGIN + 405f, cursor.y, rightBodyPaint)
                c.drawText(Formatters.formatPeso(item.amountCentavos), PAGE_WIDTH - MARGIN - 6f, cursor.y, rightBodyBoldPaint)

                cursor.y += rowHeight - 6f
                c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                cursor.y += 12f
            }
        }

        cursor.y += 6f
        cursor.ensureSpace(102f)
        val sumTop = cursor.y
        val c = cursor.canvas
        c.drawRoundRect(MARGIN, sumTop, PAGE_WIDTH - MARGIN, sumTop + 92f, 10f, 10f, cardBgPaint)
        c.drawRoundRect(MARGIN, sumTop, PAGE_WIDTH - MARGIN, sumTop + 92f, 10f, 10f, boxBorderPaint)
        c.drawText("TOTAL UNOFFICIAL QUANTITY SOLD", MARGIN + 14f, sumTop + 26f, labelPaint)
        c.drawText("${reportWithItems.report.totalQuantity} PCS TOTAL", PAGE_WIDTH - MARGIN - 14f, sumTop + 26f, rightBodyBoldPaint)
        c.drawText("TOTAL UNOFFICIAL DAILY SALES", MARGIN + 14f, sumTop + 51f, labelPaint)
        c.drawText(Formatters.formatPeso(reportWithItems.report.totalAmountCentavos), PAGE_WIDTH - MARGIN - 14f, sumTop + 51f, rightBodyBoldPaint)
        c.drawText("MTD SALES (BRANCH ${branch.code})", MARGIN + 14f, sumTop + 76f, labelPaint)
        c.drawText(Formatters.formatPeso(mtdSalesCentavos), PAGE_WIDTH - MARGIN - 14f, sumTop + 76f, rightBodyBoldPaint)

        cursor.finishAndToBytes()
        }
    }

    fun buildCategoryPdfBytes(
        category: SalesPdfCategory,
        yearMonth: String,
        exactDateIso: String?,
        branchFilter: BranchEntity?,
        allReports: List<DailyReportWithItems>,
        branchesByCode: Map<String, BranchEntity>,
        productsByCode: Map<String, ProductMasterEntity>
    ): ByteArray {
        return when (category) {
            SalesPdfCategory.MTD -> buildMtdPdfBytes(yearMonth, branchFilter, allReports, branchesByCode)
            SalesPdfCategory.DAILY_SALES -> buildDailySalesCategoryPdfBytes(yearMonth, exactDateIso, branchFilter, allReports, branchesByCode, productsByCode)
            SalesPdfCategory.BESTSELLER -> buildProductRankingCategoryPdfBytes(
                category = SalesPdfCategory.BESTSELLER,
                sortBy = ProductSortBy.SALES_AMOUNT,
                yearMonth = yearMonth,
                branchFilter = branchFilter,
                allReports = allReports,
                productsByCode = productsByCode
            )
            SalesPdfCategory.MOST_SOLD_QUANTITY -> buildProductRankingCategoryPdfBytes(
                category = SalesPdfCategory.MOST_SOLD_QUANTITY,
                sortBy = ProductSortBy.QUANTITY,
                yearMonth = yearMonth,
                branchFilter = branchFilter,
                allReports = allReports,
                productsByCode = productsByCode
            )
        }
    }

    private fun buildMtdPdfBytes(
        yearMonth: String,
        branchFilter: BranchEntity?,
        allReports: List<DailyReportWithItems>,
        branchesByCode: Map<String, BranchEntity>
    ): ByteArray {
        val monthReports = allReports
            .filter {
                Formatters.yearMonthOf(it.report.reportDate) == yearMonth &&
                    (branchFilter == null || it.report.branchCode == branchFilter.code)
            }
            .sortedBy { it.report.reportDate }

        val scopeLabel = branchFilter?.let { "${it.code} ${it.name}" } ?: "ALL NBS BRANCHES (2249 & 2381)"
        val periodLabel = "PERIOD: ${Formatters.formatMonthYear(yearMonth).uppercase(Locale.US)}"

        return tryRenderPdf(
            title = "MTD SUMMARY REPORT",
            subtitle = "$scopeLabel | $periodLabel",
            fallbackLines = {
                buildList {
                    add("REPORTS: ${monthReports.size} | UNITS: ${monthReports.sumOf { it.report.totalQuantity }} PCS | MTD: ${Formatters.formatPeso(monthReports.sumOf { it.report.totalAmountCentavos })}")
                    add("")
                    monthReports.forEach { e ->
                        add("${e.report.reportDate} | ${e.report.branchCode} | ${e.report.totalQuantity} PCS | ${Formatters.formatPeso(e.report.totalAmountCentavos)}")
                    }
                }
            }
        ) { document ->
        val cursor = PdfCursor(document) { c, pageNum ->
            drawStandardBanner(c, "MTD SUMMARY REPORT", SalesPdfCategory.MTD.accentHex, scopeLabel, periodLabel, pageNum)
        }

        val totalQty = monthReports.sumOf { it.report.totalQuantity }
        val totalSales = monthReports.sumOf { it.report.totalAmountCentavos }
        cursor.y = drawKpiRow(
            cursor.canvas,
            cursor.y,
            listOf(
                "REPORTS COUNT" to "${monthReports.size}",
                "TOTAL UNITS SOLD" to "${Formatters.formatQuantity(totalQty)} PCS",
                "MTD TOTAL SALES" to Formatters.formatPeso(totalSales)
            )
        )

        // Independent branch summary when All Branches selected
        if (branchFilter == null) {
            val b2249 = monthReports.filter { it.report.branchCode == BranchCatalog.BRANCH_ROBINSON_CODE }
            val b2381 = monthReports.filter { it.report.branchCode == BranchCatalog.BRANCH_SM_PUERTO_CODE }
            cursor.ensureSpace(64f)
            cursor.y = drawKpiRow(
                cursor.canvas,
                cursor.y,
                listOf(
                    "2249 ROBINSON MTD" to "${Formatters.formatPeso(b2249.sumOf { it.report.totalAmountCentavos })} (${b2249.sumOf { it.report.totalQuantity }} PCS)",
                    "2381 SM PUERTO MTD" to "${Formatters.formatPeso(b2381.sumOf { it.report.totalAmountCentavos })} (${b2381.sumOf { it.report.totalQuantity }} PCS)"
                )
            )
        }

        fun drawDailyTableHeader(c: Canvas): Float {
            val top = cursor.y
            c.drawRoundRect(MARGIN, top - 13f, PAGE_WIDTH - MARGIN, top + 10f, 5f, 5f, cardBgPaint)
            c.drawText("DATE", MARGIN + 6f, top, labelPaint)
            c.drawText("BRANCH", MARGIN + 135f, top, labelPaint)
            c.drawText("ITEMS", MARGIN + 335f, top, rightLabelPaint)
            c.drawText("QTY", MARGIN + 410f, top, rightLabelPaint)
            c.drawText("DAILY SALES", PAGE_WIDTH - MARGIN - 6f, top, rightLabelPaint)
            return top + 20f
        }

        cursor.ensureSpace(50f)
        cursor.canvas.drawText("DAILY REPORTS BREAKDOWN", MARGIN, cursor.y, labelPaint)
        cursor.y += 18f
        cursor.y = drawDailyTableHeader(cursor.canvas)

        if (monthReports.isEmpty()) {
            cursor.canvas.drawText("No sales reports recorded for this period.", MARGIN + 6f, cursor.y, bodyMutedPaint)
            cursor.y += 22f
        } else {
            monthReports.forEachIndexed { idx, entry ->
                val b = branchesByCode[entry.report.branchCode] ?: BranchCatalog.defaultByCode(entry.report.branchCode)
                val branchText = wrapLines("${b.code} ${b.shortName}", bodyPaint, 155f, 2)
                val rowHeight = branchText.size * 12f + 10f
                cursor.ensureSpace(rowHeight + 4f) { drawDailyTableHeader(it) }
                val c = cursor.canvas
                if (idx % 2 == 1) {
                    c.drawRect(MARGIN, cursor.y - 11f, PAGE_WIDTH - MARGIN, cursor.y + rowHeight - 12f, zebraBgPaint)
                }
                c.drawText(Formatters.formatDisplayDate(entry.report.reportDate), MARGIN + 6f, cursor.y, bodyPaint)
                branchText.forEachIndexed { lIdx, line ->
                    c.drawText(line, MARGIN + 135f, cursor.y + lIdx * 12f, bodyPaint)
                }
                val itemCountLabel = if (entry.items.isEmpty()) "No Sale" else "${entry.items.size} SKU"
                c.drawText(itemCountLabel, MARGIN + 335f, cursor.y, rightBodyPaint)
                c.drawText("${entry.report.totalQuantity} PCS", MARGIN + 410f, cursor.y, rightBodyPaint)
                c.drawText(Formatters.formatPeso(entry.report.totalAmountCentavos), PAGE_WIDTH - MARGIN - 6f, cursor.y, rightBodyBoldPaint)
                cursor.y += rowHeight - 6f
                c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                cursor.y += 12f
            }
        }

        cursor.finishAndToBytes()
        }
    }

    private fun buildDailySalesCategoryPdfBytes(
        yearMonth: String,
        exactDateIso: String?,
        branchFilter: BranchEntity?,
        allReports: List<DailyReportWithItems>,
        branchesByCode: Map<String, BranchEntity>,
        productsByCode: Map<String, ProductMasterEntity>
    ): ByteArray {
        val filtered = allReports
            .filter { entry ->
                val branchOk = branchFilter == null || entry.report.branchCode == branchFilter.code
                val dateOk = if (exactDateIso != null) {
                    entry.report.reportDate == exactDateIso
                } else {
                    Formatters.yearMonthOf(entry.report.reportDate) == yearMonth
                }
                branchOk && dateOk
            }
            .sortedWith(compareByDescending<DailyReportWithItems> { it.report.reportDate }.thenBy { it.report.branchCode })

        val scopeLabel = branchFilter?.let { "${it.code} ${it.name}" } ?: "ALL NBS BRANCHES (2249 & 2381)"
        val periodLabel = if (exactDateIso != null) {
            "DATE: ${Formatters.formatReportDateUppercase(exactDateIso)}"
        } else {
            "PERIOD: ${Formatters.formatMonthYear(yearMonth).uppercase(Locale.US)}"
        }

        return tryRenderPdf(
            title = "DAILY SALES REPORT",
            subtitle = "$scopeLabel | $periodLabel",
            fallbackLines = {
                buildList {
                    filtered.forEach { e ->
                        if (e.items.isEmpty()) {
                            add("${e.report.reportDate} | ${e.report.branchCode} | NO SOLD ITEM")
                        } else {
                            e.items.forEach { item ->
                                add("${e.report.reportDate} | ${e.report.branchCode} | ${item.productCode} | ${item.quantity} PCS | ${Formatters.formatPeso(item.amountCentavos)}")
                            }
                        }
                    }
                }
            }
        ) { document ->
        val cursor = PdfCursor(document) { c, pageNum ->
            drawStandardBanner(c, "DAILY SALES REPORT", SalesPdfCategory.DAILY_SALES.accentHex, scopeLabel, periodLabel, pageNum)
        }

        val totalQty = filtered.sumOf { it.report.totalQuantity }
        val totalSales = filtered.sumOf { it.report.totalAmountCentavos }
        cursor.y = drawKpiRow(
            cursor.canvas,
            cursor.y,
            listOf(
                "DAILY REPORTS" to "${filtered.size}",
                "TOTAL UNITS SOLD" to "${Formatters.formatQuantity(totalQty)} PCS",
                "TOTAL SALES" to Formatters.formatPeso(totalSales)
            )
        )

        fun drawDailyItemHeader(c: Canvas): Float {
            val top = cursor.y
            c.drawRoundRect(MARGIN, top - 13f, PAGE_WIDTH - MARGIN, top + 10f, 5f, 5f, cardBgPaint)
            c.drawText("DATE / BRANCH", MARGIN + 6f, top, labelPaint)
            c.drawText("ITEM CODE", MARGIN + 125f, top, labelPaint)
            c.drawText("SUPPLIER", MARGIN + 235f, top, labelPaint)
            c.drawText("QTY", MARGIN + 385f, top, rightLabelPaint)
            c.drawText("UNIT", MARGIN + 448f, top, rightLabelPaint)
            c.drawText("TOTAL", PAGE_WIDTH - MARGIN - 6f, top, rightLabelPaint)
            return top + 20f
        }

        cursor.y = drawDailyItemHeader(cursor.canvas)

        if (filtered.isEmpty()) {
            cursor.canvas.drawText("No daily sales recorded for the selected filter.", MARGIN + 6f, cursor.y, bodyMutedPaint)
        } else {
            var rowIdx = 0
            for (entry in filtered) {
                val b = branchesByCode[entry.report.branchCode] ?: BranchCatalog.defaultByCode(entry.report.branchCode)
                if (entry.items.isEmpty()) {
                    cursor.ensureSpace(26f) { drawDailyItemHeader(it) }
                    val c = cursor.canvas
                    c.drawText("${Formatters.formatShortDate(entry.report.reportDate)} • ${b.code}", MARGIN + 6f, cursor.y, bodyPaint)
                    c.drawText("NO SOLD ITEM", MARGIN + 125f, cursor.y, bodyMutedPaint)
                    c.drawText("0", MARGIN + 385f, cursor.y, rightBodyPaint)
                    c.drawText("₱0.00", MARGIN + 448f, cursor.y, rightBodyPaint)
                    c.drawText("₱0.00", PAGE_WIDTH - MARGIN - 6f, cursor.y, rightBodyBoldPaint)
                    cursor.y += 12f
                    c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                    cursor.y += 12f
                } else {
                    for (item in entry.items) {
                        val supplierRaw = item.supplierCategory.ifBlank {
                            productsByCode[item.productCode]?.supplierCategory.orEmpty()
                        }
                        val codeLines = wrapLines(item.productCode, bodyBoldPaint, 102f, 2)
                        val supLines = wrapLines(SupplierCatalog.shortLabel(supplierRaw), bodyMutedPaint, 112f, 2)
                        val rowHeight = maxOf(codeLines.size, supLines.size) * 12f + 10f
                        cursor.ensureSpace(rowHeight + 4f) { drawDailyItemHeader(it) }
                        val c = cursor.canvas
                        if (rowIdx % 2 == 1) {
                            c.drawRect(MARGIN, cursor.y - 11f, PAGE_WIDTH - MARGIN, cursor.y + rowHeight - 12f, zebraBgPaint)
                        }
                        c.drawText("${Formatters.formatShortDate(entry.report.reportDate)} • ${b.code}", MARGIN + 6f, cursor.y, bodyPaint)
                        codeLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 125f, cursor.y + i * 12f, bodyBoldPaint) }
                        supLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 235f, cursor.y + i * 12f, bodyMutedPaint) }
                        val unitPrice = if (item.quantity > 0) Math.round(item.amountCentavos.toDouble() / item.quantity) else 0L
                        c.drawText("${item.quantity}", MARGIN + 385f, cursor.y, rightBodyPaint)
                        c.drawText(Formatters.formatPeso(unitPrice), MARGIN + 448f, cursor.y, rightBodyPaint)
                        c.drawText(Formatters.formatPeso(item.amountCentavos), PAGE_WIDTH - MARGIN - 6f, cursor.y, rightBodyBoldPaint)
                        cursor.y += rowHeight - 6f
                        c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                        cursor.y += 12f
                        rowIdx++
                    }
                }
            }
        }

        cursor.finishAndToBytes()
        }
    }

    private fun buildProductRankingCategoryPdfBytes(
        category: SalesPdfCategory,
        sortBy: ProductSortBy,
        yearMonth: String,
        branchFilter: BranchEntity?,
        allReports: List<DailyReportWithItems>,
        productsByCode: Map<String, ProductMasterEntity>
    ): ByteArray {
        val monthReports = allReports.filter {
            Formatters.yearMonthOf(it.report.reportDate) == yearMonth &&
                (branchFilter == null || it.report.branchCode == branchFilter.code)
        }
        val ranked = SalesAnalyticsEngine.computeProductPerformance(
            reports = monthReports,
            branchCodeFilter = branchFilter?.code,
            timeframe = ProductTimeframe.ALL_TIME,
            sortBy = sortBy
        )

        val reportTitle = if (category == SalesPdfCategory.BESTSELLER) {
            "BESTSELLER (BY SALES)"
        } else {
            "MOST SOLD QUANTITY"
        }
        val scopeLabel = branchFilter?.let { "${it.code} ${it.name}" } ?: "ALL NBS BRANCHES (2249 & 2381)"
        val periodLabel = "PERIOD: ${Formatters.formatMonthYear(yearMonth).uppercase(Locale.US)}"

        return tryRenderPdf(
            title = reportTitle,
            subtitle = "$scopeLabel | $periodLabel",
            fallbackLines = {
                ranked.map { row ->
                    "#${row.rank} | ${row.productCode} | ${row.totalQuantity} PCS | ${Formatters.formatPeso(row.totalSalesCentavos)}"
                }
            }
        ) { document ->
        val cursor = PdfCursor(document) { c, pageNum ->
            drawStandardBanner(c, reportTitle, category.accentHex, scopeLabel, periodLabel, pageNum)
        }

        val totalUnits = ranked.sumOf { it.totalQuantity }
        val totalRevenue = ranked.sumOf { it.totalSalesCentavos }
        val leaderText = ranked.firstOrNull()?.let {
            if (category == SalesPdfCategory.BESTSELLER) {
                "${it.productCode} (${Formatters.formatPeso(it.totalSalesCentavos)})"
            } else {
                "${it.productCode} (${it.totalQuantity} PCS)"
            }
        } ?: "—"

        cursor.y = drawKpiRow(
            cursor.canvas,
            cursor.y,
            listOf(
                "#1 TOP ITEM" to leaderText,
                "TOTAL UNITS SOLD" to "${Formatters.formatQuantity(totalUnits)} PCS",
                "TOTAL REVENUE" to Formatters.formatPeso(totalRevenue)
            )
        )

        fun drawRankHeader(c: Canvas): Float {
            val top = cursor.y
            c.drawRoundRect(MARGIN, top - 13f, PAGE_WIDTH - MARGIN, top + 10f, 5f, 5f, cardBgPaint)
            c.drawText("RANK", MARGIN + 6f, top, labelPaint)
            c.drawText("ITEM CODE", MARGIN + 48f, top, labelPaint)
            c.drawText("SUPPLIER / DESC", MARGIN + 158f, top, labelPaint)
            c.drawText("QTY (PCS)", MARGIN + 370f, top, rightLabelPaint)
            c.drawText("AVG PRICE", MARGIN + 445f, top, rightLabelPaint)
            c.drawText("TOTAL SALES", PAGE_WIDTH - MARGIN - 6f, top, rightLabelPaint)
            return top + 20f
        }

        cursor.y = drawRankHeader(cursor.canvas)

        if (ranked.isEmpty()) {
            cursor.canvas.drawText("No sold items recorded for this branch and period.", MARGIN + 6f, cursor.y, bodyMutedPaint)
        } else {
            ranked.forEachIndexed { idx, row ->
                val master = productsByCode[row.productCode]
                val infoText = listOfNotNull(
                    master?.supplierCategory?.takeIf { it.isNotBlank() }?.let { SupplierCatalog.shortLabel(it) },
                    master?.description?.takeIf { it.isNotBlank() }
                ).joinToString(" • ").ifBlank { "—" }

                val codeLines = wrapLines(row.productCode, bodyBoldPaint, 102f, 2)
                val infoLines = wrapLines(infoText, bodyMutedPaint, 155f, 2)
                val rowHeight = maxOf(codeLines.size, infoLines.size) * 12f + 10f

                cursor.ensureSpace(rowHeight + 4f) { drawRankHeader(it) }
                val c = cursor.canvas
                if (idx % 2 == 1) {
                    c.drawRect(MARGIN, cursor.y - 11f, PAGE_WIDTH - MARGIN, cursor.y + rowHeight - 12f, zebraBgPaint)
                }

                c.drawText("#${row.rank}", MARGIN + 6f, cursor.y, bodyBoldPaint)
                codeLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 48f, cursor.y + i * 12f, bodyBoldPaint) }
                infoLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 158f, cursor.y + i * 12f, bodyMutedPaint) }

                val avgUnitCentavos = if (row.totalQuantity > 0) {
                    Math.round(row.totalSalesCentavos.toDouble() / row.totalQuantity.toDouble())
                } else {
                    0L
                }
                c.drawText(Formatters.formatQuantity(row.totalQuantity), MARGIN + 370f, cursor.y, if (sortBy == ProductSortBy.QUANTITY) rightBodyBoldPaint else rightBodyPaint)
                c.drawText(Formatters.formatPeso(avgUnitCentavos), MARGIN + 445f, cursor.y, rightBodyPaint)
                c.drawText(Formatters.formatPeso(row.totalSalesCentavos), PAGE_WIDTH - MARGIN - 6f, cursor.y, if (sortBy == ProductSortBy.SALES_AMOUNT) rightBodyBoldPaint else rightBodyPaint)

                cursor.y += rowHeight - 6f
                c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                cursor.y += 12f
            }
        }

        cursor.finishAndToBytes()
        }
    }

    fun buildInventoryPdfBytes(
        branch: BranchEntity,
        asOfDateIso: String,
        rows: List<InventoryExportRow>
    ): ByteArray {
        val branchLine = "${branch.code} ${branch.name}"
        val periodLine = "AS OF: ${Formatters.formatReportDateUppercase(asOfDateIso)}  •  ITEMS: ${rows.size}"
        return tryRenderPdf(
            title = "CURRENT INVENTORY",
            subtitle = "$branchLine | $periodLine",
            fallbackLines = {
                rows.map { r -> "${r.itemCode} | ${r.itemDescription.ifBlank { "-" }} | Past Qty: ${r.pastInventory} | Qty Actual: ${r.newInventory} | Sold Pcs: ${r.soldPcs}" }
            }
        ) { document ->
        val cursor = PdfCursor(document) { c, pageNum ->
            drawStandardBanner(
                canvas = c,
                reportType = "CURRENT INVENTORY",
                accentHex = "#B8F056",
                branchLine = branchLine,
                periodLine = periodLine,
                pageNumber = pageNum
            )
        }

        fun drawInvHeader(c: Canvas): Float {
            val top = cursor.y
            c.drawRoundRect(MARGIN, top - 13f, PAGE_WIDTH - MARGIN, top + 10f, 5f, 5f, cardBgPaint)
            c.drawText("ITEM CODE", MARGIN + 6f, top, labelPaint)
            c.drawText("ITEM DESCRIPTION", MARGIN + 105f, top, labelPaint)
            c.drawText("SUPPLIER", MARGIN + 250f, top, labelPaint)
            c.drawText("PAST QTY", MARGIN + 402f, top, rightLabelPaint)
            c.drawText("QTY ACTUAL", MARGIN + 468f, top, rightLabelPaint)
            c.drawText("SOLD PCS", PAGE_WIDTH - MARGIN - 6f, top, rightLabelPaint)
            return top + 20f
        }

        cursor.y = drawKpiRow(
            cursor.canvas,
            cursor.y,
            listOf(
                "TOTAL SKUS" to "${rows.size}",
                "TOTAL QTY ACTUAL" to "${rows.sumOf { it.newInventory }} PCS",
                "TOTAL SOLD PCS" to "${rows.sumOf { it.soldPcs }} PCS"
            )
        )
        cursor.y = drawInvHeader(cursor.canvas)

        if (rows.isEmpty()) {
            cursor.canvas.drawText("No inventory items recorded for this branch.", MARGIN + 6f, cursor.y, bodyMutedPaint)
        } else {
            rows.forEachIndexed { idx, row ->
                val codeLines = wrapLines(row.itemCode, bodyBoldPaint, 94f, 2)
                val descLines = wrapLines(row.itemDescription.ifBlank { "—" }, bodyPaint, 138f, 2)
                val supLines = wrapLines(SupplierCatalog.shortLabel(row.supplierCategory), bodyMutedPaint, 95f, 2)
                val rowHeight = maxOf(codeLines.size, descLines.size, supLines.size) * 12f + 10f

                cursor.ensureSpace(rowHeight + 4f) { drawInvHeader(it) }
                val c = cursor.canvas
                if (idx % 2 == 1) {
                    c.drawRect(MARGIN, cursor.y - 11f, PAGE_WIDTH - MARGIN, cursor.y + rowHeight - 12f, zebraBgPaint)
                }
                codeLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 6f, cursor.y + i * 12f, bodyBoldPaint) }
                descLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 105f, cursor.y + i * 12f, bodyPaint) }
                supLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 250f, cursor.y + i * 12f, bodyMutedPaint) }
                c.drawText(row.pastInventory.toString(), MARGIN + 402f, cursor.y, rightBodyPaint)
                val actualPaint = if (row.newInventory < 0) {
                    Paint(negativeBoldPaint).apply { textAlign = Paint.Align.RIGHT }
                } else {
                    rightBodyBoldPaint
                }
                c.drawText(row.newInventory.toString(), MARGIN + 468f, cursor.y, actualPaint)
                c.drawText(row.soldPcs.toString(), PAGE_WIDTH - MARGIN - 6f, cursor.y, rightBodyPaint)

                cursor.y += rowHeight - 6f
                c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                cursor.y += 12f
            }
        }

        cursor.finishAndToBytes()
        }
    }

    /**
     * End-of-Month Report 1: BLANKO (Blank physical count sheet with sign-off block).
     */
    fun buildEomBlankoPdfBytes(
        branch: BranchEntity,
        yearMonth: String,
        asOfDateIso: String,
        supplierFilter: String?,
        rows: List<EomExportRow>
    ): ByteArray {
        val supLabel = supplierFilter?.let { " • $it" }.orEmpty()
        val branchLine = "${branch.code} ${branch.name}$supLabel"
        val periodLine = "EOM PERIOD: ${Formatters.formatMonthYear(yearMonth).uppercase(Locale.US)}  •  AS OF ${Formatters.formatReportDateUppercase(asOfDateIso)}"
        return tryRenderPdf(
            title = "EOM BLANKO SHEET",
            subtitle = "$branchLine | $periodLine",
            fallbackLines = {
                rows.mapIndexed { idx, r ->
                    "${idx + 1}. ${r.itemCode} | ${r.itemDescription.ifBlank { "-" }} | ${SupplierCatalog.shortLabel(r.supplierCategory)} | Past: ${r.pastQty} | Qty Actual: [     ] | Sold: [     ]"
                }
            }
        ) { document ->
        val cursor = PdfCursor(document) { c, pageNum ->
            drawStandardBanner(
                canvas = c,
                reportType = "EOM BLANKO SHEET",
                accentHex = "#FDE067",
                branchLine = branchLine,
                periodLine = periodLine,
                pageNumber = pageNum
            )
        }

        fun drawBlankoHeader(c: Canvas): Float {
            val top = cursor.y
            c.drawRoundRect(MARGIN, top - 13f, PAGE_WIDTH - MARGIN, top + 10f, 5f, 5f, cardBgPaint)
            c.drawText("#", MARGIN + 6f, top, labelPaint)
            c.drawText("ITEM CODE", MARGIN + 24f, top, labelPaint)
            c.drawText("ITEM DESCRIPTION", MARGIN + 118f, top, labelPaint)
            c.drawText("SUPPLIER", MARGIN + 258f, top, labelPaint)
            c.drawText("PAST QTY", MARGIN + 382f, top, rightLabelPaint)
            c.drawText("QTY ACTUAL", MARGIN + 392f, top, labelPaint)
            c.drawText("SOLD PCS", PAGE_WIDTH - MARGIN - 6f, top, rightLabelPaint)
            return top + 20f
        }

        cursor.y = drawBlankoHeader(cursor.canvas)

        if (rows.isEmpty()) {
            cursor.canvas.drawText("No items registered for physical count in this branch.", MARGIN + 6f, cursor.y, bodyMutedPaint)
            cursor.y += 28f
        } else {
            rows.forEachIndexed { idx, row ->
                val codeLines = wrapLines(row.itemCode, bodyBoldPaint, 88f, 2)
                val descLines = wrapLines(row.itemDescription.ifBlank { "—" }, bodyPaint, 132f, 2)
                val supLines = wrapLines(SupplierCatalog.shortLabel(row.supplierCategory), bodyMutedPaint, 82f, 2)
                val rowHeight = maxOf(codeLines.size, descLines.size, supLines.size) * 12f + 14f

                cursor.ensureSpace(rowHeight + 4f) { drawBlankoHeader(it) }
                val c = cursor.canvas
                if (idx % 2 == 1) {
                    c.drawRect(MARGIN, cursor.y - 11f, PAGE_WIDTH - MARGIN, cursor.y + rowHeight - 12f, zebraBgPaint)
                }
                c.drawText("${idx + 1}", MARGIN + 6f, cursor.y, bodyMutedPaint)
                codeLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 24f, cursor.y + i * 12f, bodyBoldPaint) }
                descLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 118f, cursor.y + i * 12f, bodyPaint) }
                supLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 258f, cursor.y + i * 12f, bodyMutedPaint) }
                c.drawText(row.pastQty.toString(), MARGIN + 382f, cursor.y, rightBodyPaint)

                // Blank write-in boxes for Qty Actual and Sold Pcs
                c.drawRoundRect(MARGIN + 392f, cursor.y - 10f, MARGIN + 452f, cursor.y + 8f, 3f, 3f, boxBorderPaint)
                c.drawRoundRect(MARGIN + 462f, cursor.y - 10f, PAGE_WIDTH - MARGIN - 6f, cursor.y + 8f, 3f, 3f, boxBorderPaint)

                cursor.y += rowHeight - 6f
                c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                cursor.y += 12f
            }
        }

        // Sign-off Block
        cursor.y += 12f
        cursor.ensureSpace(88f)
        drawSignOffBlock(cursor.canvas, cursor.y)
        cursor.finishAndToBytes()
        }
    }

    /**
     * End-of-Month Report 2: PASS INVENTORY QTY (Past Qty, Qty Actual, Sold Pcs).
     */
    fun buildEomPassInventoryPdfBytes(
        branch: BranchEntity,
        yearMonth: String,
        asOfDateIso: String,
        supplierFilter: String?,
        rows: List<EomExportRow>
    ): ByteArray {
        val supLabel = supplierFilter?.let { " • $it" }.orEmpty()
        val branchLine = "${branch.code} ${branch.name}$supLabel"
        val periodLine = "EOM PERIOD: ${Formatters.formatMonthYear(yearMonth).uppercase(Locale.US)}  •  DATE: ${Formatters.formatReportDateUppercase(asOfDateIso)}"
        return tryRenderPdf(
            title = "PASS INVENTORY QTY",
            subtitle = "$branchLine | $periodLine",
            fallbackLines = {
                rows.map { r ->
                    val actual = r.actualQty ?: r.pastQty
                    "${r.itemCode} | ${SupplierCatalog.shortLabel(r.supplierCategory)} | Past Qty: ${r.pastQty} | Qty Actual: $actual | Sold Pcs: ${r.soldPcs}"
                }
            }
        ) { document ->
        val cursor = PdfCursor(document) { c, pageNum ->
            drawStandardBanner(
                canvas = c,
                reportType = "PASS INVENTORY QTY",
                accentHex = "#7BE3C4",
                branchLine = branchLine,
                periodLine = periodLine,
                pageNumber = pageNum
            )
        }

        val totalPast = rows.sumOf { it.pastQty }
        val totalActual = rows.sumOf { it.actualQty ?: it.pastQty }
        val totalSold = rows.sumOf { it.soldPcs }

        cursor.y = drawKpiRow(
            cursor.canvas,
            cursor.y,
            listOf(
                "COUNTED SKUS" to "${rows.size}",
                "TOTAL PAST QTY" to "$totalPast PCS",
                "TOTAL QTY ACTUAL" to "$totalActual PCS",
                "TOTAL SOLD PCS" to "$totalSold PCS"
            )
        )

        fun drawPassHeader(c: Canvas): Float {
            val top = cursor.y
            c.drawRoundRect(MARGIN, top - 13f, PAGE_WIDTH - MARGIN, top + 10f, 5f, 5f, cardBgPaint)
            c.drawText("ITEM CODE", MARGIN + 6f, top, labelPaint)
            c.drawText("DESCRIPTION", MARGIN + 105f, top, labelPaint)
            c.drawText("SUPPLIER", MARGIN + 245f, top, labelPaint)
            c.drawText("PAST QTY", MARGIN + 392f, top, rightLabelPaint)
            c.drawText("QTY ACTUAL", MARGIN + 462f, top, rightLabelPaint)
            c.drawText("SOLD PCS", PAGE_WIDTH - MARGIN - 6f, top, rightLabelPaint)
            return top + 20f
        }

        cursor.y = drawPassHeader(cursor.canvas)

        if (rows.isEmpty()) {
            cursor.canvas.drawText("No End-of-Month count items available.", MARGIN + 6f, cursor.y, bodyMutedPaint)
            cursor.y += 28f
        } else {
            rows.forEachIndexed { idx, row ->
                val codeLines = wrapLines(row.itemCode, bodyBoldPaint, 94f, 2)
                val descLines = wrapLines(row.itemDescription.ifBlank { "—" }, bodyPaint, 132f, 2)
                val supLines = wrapLines(SupplierCatalog.shortLabel(row.supplierCategory), bodyMutedPaint, 95f, 2)
                val rowHeight = maxOf(codeLines.size, descLines.size, supLines.size) * 12f + 10f

                cursor.ensureSpace(rowHeight + 4f) { drawPassHeader(it) }
                val c = cursor.canvas
                if (idx % 2 == 1) {
                    c.drawRect(MARGIN, cursor.y - 11f, PAGE_WIDTH - MARGIN, cursor.y + rowHeight - 12f, zebraBgPaint)
                }
                codeLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 6f, cursor.y + i * 12f, bodyBoldPaint) }
                descLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 105f, cursor.y + i * 12f, bodyPaint) }
                supLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 245f, cursor.y + i * 12f, bodyMutedPaint) }

                val pastPaint = if (row.pastQty < 0) {
                    Paint(negativeBoldPaint).apply { textAlign = Paint.Align.RIGHT }
                } else {
                    rightBodyPaint
                }
                c.drawText(row.pastQty.toString(), MARGIN + 392f, cursor.y, pastPaint)

                val actualVal = row.actualQty ?: row.pastQty
                val actualPaint = if (actualVal < 0) {
                    Paint(negativeBoldPaint).apply { textAlign = Paint.Align.RIGHT }
                } else {
                    rightBodyBoldPaint
                }
                c.drawText(actualVal.toString(), MARGIN + 462f, cursor.y, actualPaint)

                val soldPaint = if (row.soldPcs > 0) {
                    Paint(positiveBoldPaint).apply { textAlign = Paint.Align.RIGHT }
                } else {
                    rightBodyPaint
                }
                c.drawText(row.soldPcs.toString(), PAGE_WIDTH - MARGIN - 6f, cursor.y, soldPaint)

                cursor.y += rowHeight - 6f
                c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                cursor.y += 12f
            }
        }

        cursor.y += 12f
        cursor.ensureSpace(88f)
        drawSignOffBlock(cursor.canvas, cursor.y)
        cursor.finishAndToBytes()
        }
    }

    fun buildDeliveryLogPdfBytes(
        branchFilter: BranchEntity?,
        drSearchQuery: String,
        deliveries: List<DeliveryRecordEntity>,
        branchesByCode: Map<String, BranchEntity>
    ): ByteArray {
        val scopeLabel = branchFilter?.let { "${it.code} ${it.name}" } ?: "ALL NBS BRANCHES (2249 & 2381)"
        val filterNote = if (drSearchQuery.isBlank()) "ALL DR RECEIPTS" else "DR FILTER: ${drSearchQuery.uppercase()}"
        return tryRenderPdf(
            title = "DELIVERY (DR) LOG",
            subtitle = "$scopeLabel | $filterNote",
            fallbackLines = {
                deliveries.map { del ->
                    "${del.drNumber} | ${del.deliveryDate} | ${del.branchCode} | ${del.productCode} | ${SupplierCatalog.shortLabel(del.supplierCategory)} | +${del.quantity} PCS"
                }
            }
        ) { document ->
        val cursor = PdfCursor(document) { c, pageNum ->
            drawStandardBanner(c, "DELIVERY (DR) LOG", "#B8F056", scopeLabel, "$filterNote  •  ENTRIES: ${deliveries.size}", pageNum)
        }

        cursor.y = drawKpiRow(
            cursor.canvas,
            cursor.y,
            listOf(
                "TOTAL DR ENTRIES" to "${deliveries.size}",
                "UNIQUE DR NOS." to "${deliveries.map { it.drNumber }.distinct().size}",
                "TOTAL DELIVERED QTY" to "${deliveries.sumOf { it.quantity }} PCS"
            )
        )

        fun drawDrHeader(c: Canvas): Float {
            val top = cursor.y
            c.drawRoundRect(MARGIN, top - 13f, PAGE_WIDTH - MARGIN, top + 10f, 5f, 5f, cardBgPaint)
            c.drawText("DR NO. / DATE", MARGIN + 6f, top, labelPaint)
            c.drawText("BRANCH", MARGIN + 125f, top, labelPaint)
            c.drawText("ITEM CODE", MARGIN + 220f, top, labelPaint)
            c.drawText("SUPPLIER", MARGIN + 335f, top, labelPaint)
            c.drawText("QTY", PAGE_WIDTH - MARGIN - 6f, top, rightLabelPaint)
            return top + 20f
        }

        cursor.y = drawDrHeader(cursor.canvas)

        if (deliveries.isEmpty()) {
            cursor.canvas.drawText("No Delivery (DR) records match the selected filter.", MARGIN + 6f, cursor.y, bodyMutedPaint)
        } else {
            deliveries.forEachIndexed { idx, del ->
                val b = branchesByCode[del.branchCode] ?: BranchCatalog.defaultByCode(del.branchCode)
                val drLines = wrapLines("${del.drNumber} (${Formatters.formatShortDate(del.deliveryDate)})", bodyBoldPaint, 112f, 2)
                val branchLines = wrapLines("${b.code} ${b.shortName}", bodyPaint, 88f, 2)
                val codeLines = wrapLines(del.productCode, bodyBoldPaint, 108f, 2)
                val supLines = wrapLines(SupplierCatalog.shortLabel(del.supplierCategory), bodyMutedPaint, 125f, 2)
                val rowHeight = maxOf(drLines.size, branchLines.size, codeLines.size, supLines.size) * 12f + 10f

                cursor.ensureSpace(rowHeight + 4f) { drawDrHeader(it) }
                val c = cursor.canvas
                if (idx % 2 == 1) {
                    c.drawRect(MARGIN, cursor.y - 11f, PAGE_WIDTH - MARGIN, cursor.y + rowHeight - 12f, zebraBgPaint)
                }
                drLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 6f, cursor.y + i * 12f, bodyBoldPaint) }
                branchLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 125f, cursor.y + i * 12f, bodyPaint) }
                codeLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 220f, cursor.y + i * 12f, bodyBoldPaint) }
                supLines.forEachIndexed { i, line -> c.drawText(line, MARGIN + 335f, cursor.y + i * 12f, bodyMutedPaint) }
                c.drawText("+${del.quantity} PCS", PAGE_WIDTH - MARGIN - 6f, cursor.y, Paint(positiveBoldPaint).apply { textAlign = Paint.Align.RIGHT })

                cursor.y += rowHeight - 6f
                c.drawLine(MARGIN, cursor.y, PAGE_WIDTH - MARGIN, cursor.y, dividerPaint)
                cursor.y += 12f
            }
        }

        cursor.finishAndToBytes()
        }
    }

    private fun drawSignOffBlock(canvas: Canvas, topY: Float) {
        val gap = 16f
        val boxW = (CONTENT_WIDTH - gap * 2) / 3f
        val labels = listOf(
            "PREPARED BY" to Formatters.PROMODISER_DISPLAY_NAME,
            "CHECKED BY (NBS)" to "Signature over Printed Name",
            "STORE REPRESENTATIVE" to "Date & Time Signed"
        )
        labels.forEachIndexed { idx, (title, sub) ->
            val left = MARGIN + idx * (boxW + gap)
            canvas.drawRoundRect(left, topY, left + boxW, topY + 74f, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(left, topY, left + boxW, topY + 74f, 8f, 8f, boxBorderPaint)
            canvas.drawText(title, left + 10f, topY + 18f, labelPaint)
            canvas.drawLine(left + 10f, topY + 48f, left + boxW - 10f, topY + 48f, boxBorderPaint)
            val subLine = wrapLines(sub, bodyMutedPaint, boxW - 20f, 1).first()
            canvas.drawText(subLine, left + 10f, topY + 62f, bodyMutedPaint)
        }
    }
}
