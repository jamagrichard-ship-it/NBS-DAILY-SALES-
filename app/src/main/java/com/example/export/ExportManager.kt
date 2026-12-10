package com.example.export

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems
import com.example.data.local.DeliveryRecordEntity
import com.example.data.local.ProductMasterEntity
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import java.io.File
import java.io.FileOutputStream

object ExportManager {

    fun copyTextToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun sharePlainText(context: Context, title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareFileBytes(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        FileOutputStream(file).use { it.write(bytes) }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Unable to open destination file.")
        }
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to read selected file.")
        }
    }

    fun buildCsvBytes(
        reports: List<DailyReportWithItems>,
        branchesByCode: Map<String, BranchEntity>,
        mtdByReportId: Map<Long, Long>
    ): ByteArray {
        val sb = StringBuilder()
        sb.appendLine(
            "Report Date,Branch Code,Branch Name,Product Code,Supplier,Quantity (PCS),Unit Price (PHP),Amount (PHP),Report Total Qty (PCS),Report Total Daily Sales (PHP),Branch MTD Sales (PHP)"
        )
        val ordered = reports.sortedWith(
            compareByDescending<DailyReportWithItems> { it.report.reportDate }
                .thenBy { it.report.branchCode }
        )
        for (entry in ordered) {
            val r = entry.report
            val branch = branchesByCode[r.branchCode] ?: BranchCatalog.defaultByCode(r.branchCode)
            val mtd = mtdByReportId[r.id] ?: 0L
            if (entry.items.isEmpty()) {
                sb.append(csvCell(r.reportDate)).append(',')
                sb.append(csvCell(branch.code)).append(',')
                sb.append(csvCell(branch.name)).append(',')
                sb.append(csvCell("NO SOLD ITEM FOR TODAY")).append(',')
                sb.append(csvCell("")).append(',')
                sb.append(0).append(',')
                sb.append("0.00").append(',')
                sb.append("0.00").append(',')
                sb.append(0).append(',')
                sb.append("0.00").append(',')
                sb.append(Formatters.centavosToInputString(mtd)).append('\n')
            } else {
                for (item in entry.items) {
                    val unitCentavos = if (item.quantity > 0) {
                        Math.round(item.amountCentavos.toDouble() / item.quantity.toDouble())
                    } else {
                        0L
                    }
                    sb.append(csvCell(r.reportDate)).append(',')
                    sb.append(csvCell(branch.code)).append(',')
                    sb.append(csvCell(branch.name)).append(',')
                    sb.append(csvCell(item.productCode)).append(',')
                    sb.append(csvCell(item.supplierCategory)).append(',')
                    sb.append(item.quantity).append(',')
                    sb.append(Formatters.centavosToInputString(unitCentavos)).append(',')
                    sb.append(Formatters.centavosToInputString(item.amountCentavos)).append(',')
                    sb.append(r.totalQuantity).append(',')
                    sb.append(Formatters.centavosToInputString(r.totalAmountCentavos)).append(',')
                    sb.append(Formatters.centavosToInputString(mtd)).append('\n')
                }
            }
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun csvCell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun buildDailyReportPdfBytes(
        reportWithItems: DailyReportWithItems,
        branch: BranchEntity,
        mtdSalesCentavos: Long,
        productsByCode: Map<String, ProductMasterEntity> = emptyMap()
    ): ByteArray {
        return SalesPdfExporter.buildDailyReportPdfBytes(
            reportWithItems = reportWithItems,
            branch = branch,
            mtdSalesCentavos = mtdSalesCentavos,
            productsByCode = productsByCode
        )
    }

    fun buildMonthlySummaryPdfBytes(
        yearMonth: String,
        branchFilter: BranchEntity?,
        allReports: List<DailyReportWithItems>,
        branchesByCode: Map<String, BranchEntity>,
        productsByCode: Map<String, ProductMasterEntity> = emptyMap()
    ): ByteArray {
        return SalesPdfExporter.buildCategoryPdfBytes(
            category = SalesPdfCategory.MTD,
            yearMonth = yearMonth,
            exactDateIso = null,
            branchFilter = branchFilter,
            allReports = allReports,
            branchesByCode = branchesByCode,
            productsByCode = productsByCode
        )
    }

    fun buildCategoryPdfBytes(
        category: SalesPdfCategory,
        yearMonth: String,
        exactDateIso: String?,
        branchFilter: BranchEntity?,
        allReports: List<DailyReportWithItems>,
        branchesByCode: Map<String, BranchEntity>,
        productsByCode: Map<String, ProductMasterEntity> = emptyMap()
    ): ByteArray {
        return SalesPdfExporter.buildCategoryPdfBytes(
            category = category,
            yearMonth = yearMonth,
            exactDateIso = exactDateIso,
            branchFilter = branchFilter,
            allReports = allReports,
            branchesByCode = branchesByCode,
            productsByCode = productsByCode
        )
    }

    fun buildInventoryCsvBytes(rows: List<InventoryExportRow>): ByteArray {
        val sb = StringBuilder()
        sb.appendLine("ITEM CODE,ITEM DESCRIPTION,PAST QUANTITY,QTY ACTUAL,SOLD PCS")
        for (row in rows) {
            sb.append(csvCell(row.itemCode)).append(',')
            sb.append(csvCell(row.itemDescription)).append(',')
            sb.append(row.pastInventory).append(',')
            sb.append(row.newInventory).append(',')
            sb.append(row.soldPcs).append('\n')
        }
        sb.append('\n')
        sb.append(csvCell("PREPARED BY")).append(',').append(csvCell(Formatters.PROMODISER_DISPLAY_NAME)).append('\n')
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun buildInventoryXlsxBytes(
        branch: BranchEntity,
        rows: List<InventoryExportRow>
    ): ByteArray {
        return XlsxExporter.buildInventoryXlsxBytes(
            sheetTitle = "${branch.code} Inventory",
            rows = rows
        )
    }

    fun buildInventoryPdfBytes(
        branch: BranchEntity,
        asOfDateIso: String,
        rows: List<InventoryExportRow>
    ): ByteArray {
        return SalesPdfExporter.buildInventoryPdfBytes(
            branch = branch,
            asOfDateIso = asOfDateIso,
            rows = rows
        )
    }

    fun buildEomBlankoPdfBytes(
        branch: BranchEntity,
        yearMonth: String,
        asOfDateIso: String,
        supplierFilter: String?,
        rows: List<EomExportRow>
    ): ByteArray {
        return SalesPdfExporter.buildEomBlankoPdfBytes(
            branch = branch,
            yearMonth = yearMonth,
            asOfDateIso = asOfDateIso,
            supplierFilter = supplierFilter,
            rows = rows
        )
    }

    fun buildEomPassInventoryPdfBytes(
        branch: BranchEntity,
        yearMonth: String,
        asOfDateIso: String,
        supplierFilter: String?,
        rows: List<EomExportRow>
    ): ByteArray {
        return SalesPdfExporter.buildEomPassInventoryPdfBytes(
            branch = branch,
            yearMonth = yearMonth,
            asOfDateIso = asOfDateIso,
            supplierFilter = supplierFilter,
            rows = rows
        )
    }

    fun buildDeliveryLogPdfBytes(
        branchFilter: BranchEntity?,
        drSearchQuery: String,
        deliveries: List<DeliveryRecordEntity>,
        branchesByCode: Map<String, BranchEntity>
    ): ByteArray {
        return SalesPdfExporter.buildDeliveryLogPdfBytes(
            branchFilter = branchFilter,
            drSearchQuery = drSearchQuery,
            deliveries = deliveries,
            branchesByCode = branchesByCode
        )
    }
}
