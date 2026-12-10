package com.example

import com.example.data.local.DailyReportEntity
import com.example.data.local.DailyReportWithItems
import com.example.data.local.DailySaleItemEntity
import com.example.data.local.ProductMasterEntity
import com.example.domain.analytics.ProductSortBy
import com.example.domain.analytics.ProductTimeframe
import com.example.domain.analytics.SalesAnalyticsEngine
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.SalesSkuCatalog
import com.example.domain.model.SupplierCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SalesAnalyticsTest {

    @Test
    fun `daily sales report output matches exact required format`() {
        val report = DailyReportWithItems(
            report = DailyReportEntity(
                id = 1L,
                branchCode = BranchCatalog.BRANCH_SM_PUERTO_CODE,
                reportDate = "2026-12-06",
                totalQuantity = 25,
                totalAmountCentavos = 122000L,
                createdAtMillis = 0L,
                updatedAtMillis = 0L
            ),
            items = listOf(
                DailySaleItemEntity(
                    id = 1L,
                    reportId = 1L,
                    productCode = "K3511-BK",
                    quantity = 23,
                    amountCentavos = 73600L
                ),
                DailySaleItemEntity(
                    id = 2L,
                    reportId = 1L,
                    productCode = "GBP20034",
                    quantity = 2,
                    amountCentavos = 48400L
                )
            )
        )

        val actual = Formatters.generateDailyReportText(
            reportWithItems = report,
            branch = BranchCatalog.branchSmPuerto,
            mtdSalesCentavos = 2457400L
        )

        val expected = """
            DAILY SALES REPORT

            DATE: DECEMBER 6, 2026

            BRANCH: 2381 NBS SM CITY PUERTO PRINCESA

            ITEMS SOLD:
            • K3511-BK - 23 PCS (₱736.00)
            • GBP20034 - 2 PCS (₱484.00)

            TOTAL UNOFFICIAL QUANTITY SOLD: 25 PCS TOTAL

            TOTAL UNOFFICIAL DAILY SALES: ₱1,220.00

            MTD SALES: ₱24,574.00
        """.trimIndent()

        assertEquals(expected, actual)
    }

    @Test
    fun `mtd resets automatically on new month and isolates branches`() {
        val novReport2381 = DailyReportWithItems(
            report = DailyReportEntity(
                id = 1L,
                branchCode = BranchCatalog.BRANCH_SM_PUERTO_CODE,
                reportDate = "2026-11-30",
                totalQuantity = 10,
                totalAmountCentavos = 500000L,
                createdAtMillis = 0L,
                updatedAtMillis = 0L
            ),
            items = emptyList()
        )
        val dec1Report2381 = DailyReportWithItems(
            report = DailyReportEntity(
                id = 2L,
                branchCode = BranchCatalog.BRANCH_SM_PUERTO_CODE,
                reportDate = "2026-12-01",
                totalQuantity = 5,
                totalAmountCentavos = 100000L,
                createdAtMillis = 0L,
                updatedAtMillis = 0L
            ),
            items = emptyList()
        )
        val dec6Report2381 = DailyReportWithItems(
            report = DailyReportEntity(
                id = 3L,
                branchCode = BranchCatalog.BRANCH_SM_PUERTO_CODE,
                reportDate = "2026-12-06",
                totalQuantity = 25,
                totalAmountCentavos = 122000L,
                createdAtMillis = 0L,
                updatedAtMillis = 0L
            ),
            items = listOf(
                DailySaleItemEntity(1L, 3L, "K3511-BK", 23, 73600L),
                DailySaleItemEntity(2L, 3L, "GBP20034", 2, 48400L)
            )
        )
        val dec6Report2249 = DailyReportWithItems(
            report = DailyReportEntity(
                id = 4L,
                branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
                reportDate = "2026-12-06",
                totalQuantity = 12,
                totalAmountCentavos = 350000L,
                createdAtMillis = 0L,
                updatedAtMillis = 0L
            ),
            items = listOf(
                DailySaleItemEntity(3L, 4L, "NB-100", 12, 350000L)
            )
        )

        val all = listOf(novReport2381, dec1Report2381, dec6Report2381, dec6Report2249)

        assertEquals(
            222000L,
            SalesAnalyticsEngine.computeBranchMtdCentavos(all, BranchCatalog.BRANCH_SM_PUERTO_CODE, "2026-12-06")
        )
        assertEquals(
            350000L,
            SalesAnalyticsEngine.computeBranchMtdCentavos(all, BranchCatalog.BRANCH_ROBINSON_CODE, "2026-12-06")
        )
        assertEquals(
            500000L,
            SalesAnalyticsEngine.computeBranchMtdCentavos(all, BranchCatalog.BRANCH_SM_PUERTO_CODE, "2026-11-30")
        )

        val topProducts2381 = SalesAnalyticsEngine.computeProductPerformance(
            reports = all,
            branchCodeFilter = BranchCatalog.BRANCH_SM_PUERTO_CODE,
            timeframe = ProductTimeframe.THIS_MONTH,
            sortBy = ProductSortBy.QUANTITY,
            todayIso = "2026-12-08"
        )
        assertEquals(2, topProducts2381.size)
        assertEquals("K3511-BK", topProducts2381.first().productCode)
        assertEquals(23, topProducts2381.first().totalQuantity)
    }

    @Test
    fun `no sold item report outputs clean zero-sale formatted text`() {
        val report = DailyReportWithItems(
            report = DailyReportEntity(
                id = 9L,
                branchCode = BranchCatalog.BRANCH_ROBINSON_CODE,
                reportDate = "2026-12-08",
                totalQuantity = 0,
                totalAmountCentavos = 0L,
                notes = Formatters.NO_SOLD_ITEM_NOTE,
                createdAtMillis = 0L,
                updatedAtMillis = 0L
            ),
            items = emptyList()
        )

        val actual = Formatters.generateDailyReportText(
            reportWithItems = report,
            branch = BranchCatalog.branchRobinson,
            mtdSalesCentavos = 150000L
        )

        val expected = """
            DAILY SALES REPORT

            DATE: DECEMBER 8, 2026

            BRANCH: 2249 NBS ROBINSON PALAWAN

            ITEMS SOLD:
            • NO SOLD ITEM FOR TODAY

            TOTAL UNOFFICIAL QUANTITY SOLD: 0 PCS TOTAL

            TOTAL UNOFFICIAL DAILY SALES: ₱0.00

            MTD SALES: ₱1,500.00
        """.trimIndent()

        assertEquals(expected, actual)
    }

    @Test
    fun `sku autocomplete matches case insensitively across prefix and middle and merges saved custom skus`() {
        val savedProducts = listOf(
            ProductMasterEntity(
                productCode = "K3511-BK",
                description = "Ballpen Black",
                supplierCategory = SupplierCatalog.SOHO_CONSOLIDATED_CORP,
                createdAtMillis = 0L,
                updatedAtMillis = 0L
            ),
            ProductMasterEntity(
                productCode = "CUSTOM-K3511",
                description = "Custom Pen Pack",
                supplierCategory = SupplierCatalog.ACCUPOINT_SYSTEM_INC,
                createdAtMillis = 0L,
                updatedAtMillis = 0L
            )
        )

        // Case-insensitive prefix + mid-string matching prioritizes prefix matches first
        val matches = SalesSkuCatalog.filterSuggestions("k3511", savedProducts)
        assertEquals(listOf("K3511-BK", "K3511-DBL", "CUSTOM-K3511"), matches.map { it.code })
        assertEquals("Ballpen Black", matches.first().description)
        assertTrue(matches.first().isFromSavedMasterlist)

        // Substring match at end of SKU works too
        val midMatches = SalesSkuCatalog.filterSuggestions("dbl", savedProducts)
        assertEquals(listOf("K3511-DBL"), midMatches.map { it.code })

        // Blank query returns empty list
        assertTrue(SalesSkuCatalog.filterSuggestions("   ", savedProducts).isEmpty())
    }
}
