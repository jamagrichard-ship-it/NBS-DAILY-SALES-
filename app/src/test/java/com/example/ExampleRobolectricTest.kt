package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NbsSalesDatabase
import com.example.data.repository.EomCountInput
import com.example.data.repository.SalesRepository
import com.example.data.repository.SaveDeliveryResult
import com.example.data.repository.SaveEomResult
import com.example.data.repository.SaveInventoryResult
import com.example.data.repository.SaveProductResult
import com.example.data.repository.SaveReportResult
import com.example.data.repository.SaveSupplierResult
import com.example.domain.analytics.SalesAnalyticsEngine
import com.example.domain.model.BranchCatalog
import com.example.domain.model.SaleItemDraft
import com.example.domain.model.SupplierCatalog
import com.example.export.EomExportRow
import com.example.export.ExportManager
import com.example.export.InventoryExportRow
import com.example.export.SalesPdfCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: NbsSalesDatabase
    private lateinit var repository: SalesRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NbsSalesDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = SalesRepository(db.salesDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MY SALE REPORT", appName)
    }

    @Test
    fun `repository prevents duplicate reports and updates totals on edit and backup restore`() = runTest {
        val save1 = repository.saveReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_SM_PUERTO_CODE,
            reportDate = "2026-12-06",
            items = listOf(
                SaleItemDraft(productCode = "K3511-BK", quantity = 23, amountCentavos = 73600L, supplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP),
                SaleItemDraft(productCode = "GBP20034", quantity = 2, amountCentavos = 48400L, supplierCategory = SupplierCatalog.ACCUPOINT_SYSTEM_INC)
            )
        )
        assertTrue(save1 is SaveReportResult.Success)
        val id1 = (save1 as SaveReportResult.Success).reportId

        // Verify sales products were auto-registered in shared Masterlist
        assertNotNull(repository.getProductByCode("K3511-BK"))
        assertNotNull(repository.getProductByCode("GBP20034"))

        // Duplicate for same branch & date is rejected
        val dup = repository.saveReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_SM_PUERTO_CODE,
            reportDate = "2026-12-06",
            items = listOf(
                SaleItemDraft(productCode = "OTHER", quantity = 1, amountCentavos = 10000L, supplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP)
            )
        )
        assertTrue(dup is SaveReportResult.DuplicateConflict)

        // Independent branch on same date is allowed
        val save2 = repository.saveReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            reportDate = "2026-12-06",
            items = listOf(
                SaleItemDraft(productCode = "PENCIL-01", quantity = 10, amountCentavos = 50000L, supplierCategory = SupplierCatalog.ACCUPOINT_SYSTEM_INC)
            )
        )
        assertTrue(save2 is SaveReportResult.Success)

        val reports = repository.reportsWithItems.first()
        assertEquals(2, reports.size)

        val mtd2381 = SalesAnalyticsEngine.computeBranchMtdCentavos(
            reports,
            BranchCatalog.BRANCH_SM_PUERTO_CODE,
            "2026-12-06"
        )
        val mtd2249 = SalesAnalyticsEngine.computeBranchMtdCentavos(
            reports,
            BranchCatalog.BRANCH_ROBINSON_CODE,
            "2026-12-06"
        )
        assertEquals(122000L, mtd2381)
        assertEquals(50000L, mtd2249)

        // Export JSON backup and restore into cleared DB
        val json = repository.exportBackupJson()
        repository.deleteReport(id1)
        assertEquals(1, repository.reportsWithItems.first().size)

        repository.restoreBackupJson(json)
        assertEquals(2, repository.reportsWithItems.first().size)
    }

    @Test
    fun `automatic masterlist shares items across branches while inventory remains branch specific and preserves history`() = runTest {
        // 1. First entry in Branch 2249 automatically registers item in Masterlist
        val inv1 = repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawProductCode = "k3511-bk",
            rawDescription = "Ballpen Black",
            rawSupplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            recordedDate = "2026-12-05",
            pastInventory = 0,
            newInventory = 50
        )
        assertTrue(inv1 is SaveInventoryResult.Success)

        // Masterlist automatically stores K3511-BK -> Ballpen Black & blocks duplicates
        val master = repository.getProductByCode("K3511-BK")
        assertNotNull(master)
        assertEquals("Ballpen Black", master?.description)

        val dupManual = repository.addProductManually(
            rawCode = "K3511-BK",
            rawDescription = "Duplicate Attempt",
            rawSupplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP
        )
        assertTrue(dupManual is SaveProductResult.DuplicateCode)

        // 2. Branch 2381 recognizes the shared Masterlist item, but has NO past inventory of its own yet!
        assertNull(repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_SM_PUERTO_CODE, "K3511-BK"))
        assertEquals(50, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "K3511-BK"))

        // 3. Second count in Branch 2249 appends a new historical record (never overwrites Dec 5)
        val prev2249 = repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "K3511-BK")!!
        val inv2 = repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawProductCode = "K3511-BK",
            rawDescription = "",
            rawSupplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            recordedDate = "2026-12-08",
            pastInventory = prev2249,
            newInventory = 38
        )
        assertTrue(inv2 is SaveInventoryResult.Success)

        // Branch 2381 records its own independent count
        val inv3 = repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_SM_PUERTO_CODE,
            rawProductCode = "K3511-BK",
            rawDescription = "",
            rawSupplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            recordedDate = "2026-12-08",
            pastInventory = 0,
            newInventory = 120
        )
        assertTrue(inv3 is SaveInventoryResult.Success)

        // Verify all 3 historical records are preserved & independent
        val allHistory = repository.inventoryRecords.first()
        assertEquals(3, allHistory.size)
        assertEquals(38, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "K3511-BK"))
        assertEquals(120, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_SM_PUERTO_CODE, "K3511-BK"))

        // Verify JSON v2 backup & restore preserves inventory + masterlist
        val backupJson = repository.exportBackupJson()
        val restoreResult = repository.restoreBackupJson(backupJson)
        assertTrue(restoreResult is com.example.data.repository.RestoreBackupResult.Success)
        assertEquals(3, repository.inventoryRecords.first().size)
        assertEquals("Ballpen Black", repository.getProductByCode("K3511-BK")?.description)
    }

    @Test
    fun `inventory exporters generate exact Past Quantity, Qty Actual, and Sold Pcs columns in CSV, XLSX, and PDF`() {
        val rows = listOf(
            InventoryExportRow("K3511-BK", "Ballpen Black", pastInventory = 50, newInventory = 38, soldPcs = 12),
            InventoryExportRow("GBP20034", "Gel Pen Blue", pastInventory = 12, newInventory = 20, soldPcs = 0)
        )

        val csv = ExportManager.buildInventoryCsvBytes(rows).toString(Charsets.UTF_8)
        assertTrue(csv.startsWith("ITEM CODE,ITEM DESCRIPTION,PAST QUANTITY,QTY ACTUAL,SOLD PCS"))
        assertTrue(csv.contains("\"K3511-BK\",\"Ballpen Black\",50,38,12"))
        assertTrue(csv.contains("\"GBP20034\",\"Gel Pen Blue\",12,20,0"))
        assertTrue(csv.contains("Richard Janiaco Jamag (Promodiser)"))

        val xlsxBytes = ExportManager.buildInventoryXlsxBytes(BranchCatalog.branchRobinson, rows)
        val zipEntries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        val sheetXml = zipEntries["xl/worksheets/sheet1.xml"] ?: ""
        assertTrue(sheetXml.contains("ITEM CODE"))
        assertTrue(sheetXml.contains("ITEM DESCRIPTION"))
        assertTrue(sheetXml.contains("PAST QUANTITY"))
        assertTrue(sheetXml.contains("QTY ACTUAL"))
        assertTrue(sheetXml.contains("SOLD PCS"))
        assertTrue(sheetXml.contains("K3511-BK"))
        assertTrue(sheetXml.contains("Ballpen Black"))
        assertTrue(sheetXml.contains("<c r=\"E2\" t=\"n\"><v>12</v></c>"))
        assertTrue(sheetXml.contains("Richard Janiaco Jamag (Promodiser)"))

        val pdfBytes = ExportManager.buildInventoryPdfBytes(BranchCatalog.branchRobinson, "2026-12-10", rows)
        assertTrue(pdfBytes.size > 500)
        assertEquals("%PDF", pdfBytes.take(4).toByteArray().toString(Charsets.US_ASCII))
    }

    @Test
    fun `no sold item report persists independently prevents duplicates and restores from backup`() = runTest {
        val noSaleRes = repository.saveNoSoldItemReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            reportDate = "2026-12-08"
        )
        assertTrue(noSaleRes is SaveReportResult.Success)
        val reportId = (noSaleRes as SaveReportResult.Success).reportId

        val fetched = repository.getReportById(reportId)
        assertNotNull(fetched)
        assertEquals(0, fetched?.report?.totalQuantity)
        assertEquals(0L, fetched?.report?.totalAmountCentavos)
        assertEquals(com.example.domain.model.Formatters.NO_SOLD_ITEM_NOTE, fetched?.report?.notes)
        assertTrue(fetched?.items?.isEmpty() == true)

        // Duplicate on same branch + date is blocked
        val dup = repository.saveNoSoldItemReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            reportDate = "2026-12-08"
        )
        assertTrue(dup is SaveReportResult.DuplicateConflict)

        // Dashboard marks branch as reported today
        val reports = repository.reportsWithItems.first()
        val dash = SalesAnalyticsEngine.computeDashboard(BranchCatalog.initialBranches, reports, "2026-12-08")
        assertEquals(1, dash.branchesReportingToday)
        assertTrue(dash.branchMetrics[BranchCatalog.BRANCH_ROBINSON_CODE]?.todayReported == true)

        // Survives JSON backup & restore
        val json = repository.exportBackupJson()
        repository.deleteReport(reportId)
        assertEquals(0, repository.reportsWithItems.first().size)

        repository.restoreBackupJson(json)
        val restored = repository.reportsWithItems.first()
        assertEquals(1, restored.size)
        assertEquals(com.example.domain.model.Formatters.NO_SOLD_ITEM_NOTE, restored.first().report.notes)
    }

    @Test
    fun `saving editing and deleting daily sales automatically deducts and reconciles matching branch stock`() = runTest {
        // Branch 2249 has 50 PCS of K3511-BK; Branch 2381 has 100 PCS
        repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawProductCode = "K3511-BK",
            rawDescription = "Ballpen Black",
            rawSupplierCategory = com.example.domain.model.SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            recordedDate = "2026-12-09",
            pastInventory = 0,
            newInventory = 50
        )
        repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_SM_PUERTO_CODE,
            rawProductCode = "K3511-BK",
            rawDescription = "Ballpen Black",
            rawSupplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            recordedDate = "2026-12-09",
            pastInventory = 0,
            newInventory = 100
        )

        // Sell 12 PCS of K3511-BK + unstocked item UNTRACKED-99 at Branch 2249
        val saveRes = repository.saveReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            reportDate = "2026-12-09",
            items = listOf(
                SaleItemDraft(productCode = "K3511-BK", quantity = 12, amountCentavos = 38400L, supplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP),
                SaleItemDraft(productCode = "UNTRACKED-99", quantity = 3, amountCentavos = 15000L, supplierCategory = SupplierCatalog.ACCUPOINT_SYSTEM_INC)
            )
        )
        assertTrue(saveRes is SaveReportResult.Success)
        val success = saveRes as SaveReportResult.Success
        assertEquals(2, success.deductedItemsCount)

        // Branch 2249 stock is deducted 50 -> 38; Branch 2381 stays 100; UNTRACKED-99 auto-creates starting 0 -> -3
        assertEquals(38, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "K3511-BK"))
        assertEquals(100, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_SM_PUERTO_CODE, "K3511-BK"))
        assertEquals(-3, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "UNTRACKED-99"))

        // Supplier category on K3511-BK is preserved after sale auto-registration
        assertEquals(
            SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            repository.getProductByCode("K3511-BK")?.supplierCategory
        )

        // Edit Branch 2249 sale quantity down from 12 to 8 and remove UNTRACKED-99 -> reconciles 38 -> 42 and -3 -> 0
        val editRes = repository.saveReport(
            editingReportId = success.reportId,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            reportDate = "2026-12-09",
            items = listOf(
                SaleItemDraft(productCode = "K3511-BK", quantity = 8, amountCentavos = 25600L, supplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP)
            )
        )
        assertTrue(editRes is SaveReportResult.Success)
        assertEquals(42, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "K3511-BK"))
        assertEquals(0, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "UNTRACKED-99"))

        // Delete the report -> remaining 8 PCS restored -> stock returns to 50
        repository.deleteReport(success.reportId)
        assertEquals(50, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "K3511-BK"))
    }

    @Test
    fun `items can be assigned to SOHO CONSOLIDATED CORP or ACCUPOINT SYSTEM INC and persist in backup`() = runTest {
        val p1 = repository.addProductManually(
            rawCode = "ITEM-SOHO",
            rawDescription = "Soho Notebook",
            rawSupplierCategory = com.example.domain.model.SupplierCatalog.SOHO_CONSOLIDATED_CORP
        )
        val p2 = repository.addProductManually(
            rawCode = "ITEM-ACCU",
            rawDescription = "Accupoint Scanner",
            rawSupplierCategory = com.example.domain.model.SupplierCatalog.ACCUPOINT_SYSTEM_INC
        )
        assertTrue(p1 is SaveProductResult.Success)
        assertTrue(p2 is SaveProductResult.Success)

        assertEquals(
            com.example.domain.model.SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            repository.getProductByCode("ITEM-SOHO")?.supplierCategory
        )
        assertEquals(
            com.example.domain.model.SupplierCatalog.ACCUPOINT_SYSTEM_INC,
            repository.getProductByCode("ITEM-ACCU")?.supplierCategory
        )

        // Reassign category via Masterlist edit
        val edited = repository.editProductInMasterlist(
            originalCode = "ITEM-SOHO",
            newRawCode = "ITEM-SOHO",
            newRawDescription = "Soho Notebook Updated",
            newRawSupplierCategory = com.example.domain.model.SupplierCatalog.ACCUPOINT_SYSTEM_INC
        )
        assertTrue(edited is SaveProductResult.Success)
        assertEquals(
            com.example.domain.model.SupplierCatalog.ACCUPOINT_SYSTEM_INC,
            repository.getProductByCode("ITEM-SOHO")?.supplierCategory
        )

        // Verify categories survive JSON backup & restore
        val json = repository.exportBackupJson()
        repository.deleteProductFromMasterlist("ITEM-SOHO")
        repository.deleteProductFromMasterlist("ITEM-ACCU")
        assertNull(repository.getProductByCode("ITEM-SOHO"))

        repository.restoreBackupJson(json)
        assertEquals(
            com.example.domain.model.SupplierCatalog.ACCUPOINT_SYSTEM_INC,
            repository.getProductByCode("ITEM-SOHO")?.supplierCategory
        )
        assertEquals(
            SupplierCatalog.ACCUPOINT_SYSTEM_INC,
            repository.getProductByCode("ITEM-ACCU")?.supplierCategory
        )
    }

    @Test
    fun `category pdf exports generate non-empty pdfs for all 4 categories and compute unit price`() = runTest {
        val saveRes = repository.saveReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            reportDate = "2026-12-10",
            items = listOf(
                SaleItemDraft(
                    productCode = "K3511-BK",
                    quantity = 5,
                    amountCentavos = 16000L, // ₱32.00 per pc
                    supplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP
                )
            )
        )
        assertTrue(saveRes is SaveReportResult.Success)

        // Learned unit price (16000 / 5 = 3200 centavos = ₱32.00) is saved in Product Masterlist
        val learned = repository.getProductByCode("K3511-BK")?.lastUnitPriceCentavos
        assertEquals(3200L, learned)

        val reports = repository.reportsWithItems.first()
        val products = repository.productMasterlist.first().associateBy { it.productCode }
        val branches = BranchCatalog.initialBranches.associateBy { it.code }

        for (category in SalesPdfCategory.entries) {
            val pdfBytes = ExportManager.buildCategoryPdfBytes(
                category = category,
                yearMonth = "2026-12",
                exactDateIso = if (category == SalesPdfCategory.DAILY_SALES) "2026-12-10" else null,
                branchFilter = BranchCatalog.branchRobinson,
                allReports = reports,
                branchesByCode = branches,
                productsByCode = products
            )
            assertTrue("Expected non-empty PDF for $category", pdfBytes.size > 500)
            assertEquals("%PDF", pdfBytes.take(4).toByteArray().toString(Charsets.US_ASCII))
        }
    }

    @Test
    fun `mandatory supplier validation blocks blank suppliers and supports custom suppliers`() = runTest {
        val blankProduct = repository.addProductManually("NO-SUP-1", "Desc", "")
        assertTrue(blankProduct is SaveProductResult.Error)

        val blankInv = repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawProductCode = "NO-SUP-2",
            rawDescription = "Desc",
            rawSupplierCategory = "",
            recordedDate = "2026-12-10",
            pastInventory = 0,
            newInventory = 10
        )
        assertTrue(blankInv is SaveInventoryResult.Error)

        val blankReport = repository.saveReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            reportDate = "2026-12-10",
            items = listOf(SaleItemDraft(productCode = "NO-SUP-3", quantity = 2, amountCentavos = 1000L, supplierCategory = ""))
        )
        assertTrue(blankReport is SaveReportResult.Error)

        val blankDelivery = repository.saveDeliveryEntry(
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawDrNumber = "DR-101",
            deliveryDate = "2026-12-10",
            deliveryType = "INCOMING",
            rawProductCode = "NO-SUP-4",
            rawDescription = "Desc",
            rawSupplierCategory = "",
            quantity = 10
        )
        assertTrue(blankDelivery is SaveDeliveryResult.Error)

        val customSup = repository.addSupplier("Pilot Stationery Corp")
        assertTrue(customSup is SaveSupplierResult.Success)
        val okProduct = repository.addProductManually("PILOT-G2", "Gel Pen", "Pilot Stationery Corp")
        assertTrue(okProduct is SaveProductResult.Success)
        assertEquals("PILOT STATIONERY CORP", repository.getProductByCode("PILOT-G2")?.supplierCategory)
    }

    @Test
    fun `negative stock eom blanko and pass pdfs and delivery dr lifecycle work end to end`() = runTest {
        // Initial inventory 3 PCS in Branch 2249
        repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawProductCode = "ITEM-NEG",
            rawDescription = "Marker",
            rawSupplierCategory = SupplierCatalog.ACCUPOINT_SYSTEM_INC,
            recordedDate = "2026-12-10",
            pastInventory = 0,
            newInventory = 3
        )

        // Selling 8 PCS reduces stock 3 -> -5 (no clamping!)
        val saleRes = repository.saveReport(
            editingReportId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            reportDate = "2026-12-10",
            items = listOf(
                SaleItemDraft(
                    productCode = "ITEM-NEG",
                    quantity = 8,
                    amountCentavos = 40000L,
                    supplierCategory = SupplierCatalog.ACCUPOINT_SYSTEM_INC
                )
            )
        )
        assertTrue(saleRes is SaveReportResult.Success)
        assertEquals(-5, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "ITEM-NEG"))

        // Save EOM Snapshot with pastQty = -5, actualQty = 0, soldPcs = 0
        val eomRes = repository.saveEomInventorySnapshot(
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            yearMonth = "2026-12",
            eomDate = "2026-12-31",
            items = listOf(
                EomCountInput(
                    productCode = "ITEM-NEG",
                    itemDescription = "Marker",
                    supplierCategory = SupplierCatalog.ACCUPOINT_SYSTEM_INC,
                    pastQty = -5,
                    actualQty = 0,
                    soldPcs = 0
                )
            )
        )
        assertTrue(eomRes is SaveEomResult.Success)
        // EOM confirmation rolls Qty Actual (0) forward as the new baseline stock for Branch 2249
        assertEquals(0, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "ITEM-NEG"))

        val eomExportRows = listOf(
            EomExportRow("ITEM-NEG", "Marker", SupplierCatalog.ACCUPOINT_SYSTEM_INC, pastQty = -5, actualQty = 0, soldPcs = 0)
        )
        val blankoPdf = ExportManager.buildEomBlankoPdfBytes(BranchCatalog.branchRobinson, "2026-12", "2026-12-31", null, eomExportRows)
        val passPdf = ExportManager.buildEomPassInventoryPdfBytes(BranchCatalog.branchRobinson, "2026-12", "2026-12-31", null, eomExportRows)
        assertTrue(blankoPdf.size > 500 && passPdf.size > 500)

        // Delivery DR adds +20 PCS -> lifts stock 0 to 20
        val drRes = repository.saveDeliveryEntry(
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawDrNumber = "DR-2026-88",
            deliveryDate = "2026-12-11",
            deliveryType = "INCOMING",
            rawProductCode = "ITEM-NEG",
            rawDescription = "Marker",
            rawSupplierCategory = SupplierCatalog.ACCUPOINT_SYSTEM_INC,
            quantity = 20,
            notes = "Restock box"
        )
        assertTrue(drRes is SaveDeliveryResult.Success)
        val drSuccess = drRes as SaveDeliveryResult.Success
        assertEquals(0, drSuccess.previousStock)
        assertEquals(20, drSuccess.updatedStock)
        assertEquals(20, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "ITEM-NEG"))

        val drPdf = ExportManager.buildDeliveryLogPdfBytes(
            branchFilter = BranchCatalog.branchRobinson,
            drSearchQuery = "DR-2026-88",
            deliveries = repository.deliveryRecords.first(),
            branchesByCode = BranchCatalog.initialBranches.associateBy { it.code }
        )
        assertTrue(drPdf.size > 500)

        // JSON backup & restore preserves deliveries, EOM records, and custom suppliers
        val backup = repository.exportBackupJson()
        repository.deleteDeliveryRecord(drSuccess.deliveryId)
        assertEquals(0, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "ITEM-NEG"))

        val restored = repository.restoreBackupJson(backup)
        assertTrue(restored is com.example.data.repository.RestoreBackupResult.Success)
        assertEquals(1, repository.deliveryRecords.first().size)
        assertEquals(1, repository.eomInventoryRecords.first().size)
    }

    @Test
    fun `past quantity qty actual sold pcs rollover and negative actual persist across cycles`() = runTest {
        // Cycle 1: Past Quantity = 50, Qty Actual = 38 -> Sold Pcs = 12
        val cycle1 = repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawProductCode = "CYCLE-01",
            rawDescription = "Correction Tape",
            rawSupplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            recordedDate = "2026-12-01",
            pastInventory = 50,
            newInventory = 38,
            soldPcs = 12
        )
        assertTrue(cycle1 is SaveInventoryResult.Success)
        // Qty Actual (38) becomes the next Past Quantity
        val nextPast1 = repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "CYCLE-01")
        assertEquals(38, nextPast1)

        // Cycle 2 via Sold Pcs: Past Quantity = 38, Sold Pcs = 42 -> Qty Actual = -4 (negative allowed)
        val soldDirect = 42
        val computedActual = nextPast1!! - soldDirect
        assertEquals(-4, computedActual)
        val cycle2 = repository.saveInventoryEntry(
            editingRecordId = null,
            branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
            rawProductCode = "CYCLE-01",
            rawDescription = "Correction Tape",
            rawSupplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP,
            recordedDate = "2026-12-02",
            pastInventory = nextPast1,
            newInventory = computedActual,
            soldPcs = soldDirect
        )
        assertTrue(cycle2 is SaveInventoryResult.Success)
        assertEquals(-4, repository.getLastNewInventoryForBranch(BranchCatalog.BRANCH_ROBINSON_CODE, "CYCLE-01"))

        val latest = repository.inventoryRecords.first().first { it.productCode == "CYCLE-01" }
        assertEquals(38, latest.pastInventory)
        assertEquals(-4, latest.newInventory)
        assertEquals(42, latest.soldPcs)
    }
}
