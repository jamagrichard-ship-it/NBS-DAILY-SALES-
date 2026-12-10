package com.example.domain.analytics

import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems
import com.example.domain.model.BranchCatalog
import com.example.domain.model.BranchDashboardMetrics
import com.example.domain.model.ChartPoint
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.Formatters
import com.example.domain.model.ProductPerformanceRow

enum class ProductTimeframe(val label: String) {
    THIS_MONTH("This Month"),
    LAST_7_DAYS("Last 7 Days"),
    ALL_TIME("All Time")
}

enum class ProductSortBy(val label: String) {
    QUANTITY("Top Quantity"),
    SALES_AMOUNT("Highest Sales")
}

object SalesAnalyticsEngine {

    fun computeBranchMtdCentavos(
        allReports: List<DailyReportWithItems>,
        branchCode: String,
        asOfDateIso: String
    ): Long {
        val monthStart = Formatters.monthStartIso(asOfDateIso)
        return allReports
            .asSequence()
            .filter {
                it.report.branchCode == branchCode &&
                    it.report.reportDate >= monthStart &&
                    it.report.reportDate <= asOfDateIso
            }
            .sumOf { it.report.totalAmountCentavos }
    }

    fun computeDashboard(
        branches: List<BranchEntity>,
        reports: List<DailyReportWithItems>,
        todayIso: String = Formatters.todayIsoManila()
    ): DashboardMetrics {
        val activeBranches = branches.ifEmpty { BranchCatalog.initialBranches }
        val yesterdayIso = Formatters.addDaysIso(todayIso, -1)
        val sevenDaysStartIso = Formatters.addDaysIso(todayIso, -6)
        val currentMonthStartIso = Formatters.monthStartIso(todayIso)
        val currentYearMonth = Formatters.yearMonthOf(todayIso)
        val prevYearMonth = Formatters.previousYearMonth(currentYearMonth)

        val sortedReports = reports.sortedWith(
            compareByDescending<DailyReportWithItems> { it.report.reportDate }
                .thenByDescending { it.report.updatedAtMillis }
        )

        val mtdByReportId = mutableMapOf<Long, Long>()
        for (entry in sortedReports) {
            mtdByReportId[entry.report.id] = computeBranchMtdCentavos(
                allReports = sortedReports,
                branchCode = entry.report.branchCode,
                asOfDateIso = entry.report.reportDate
            )
        }

        val todayReports = sortedReports.filter { it.report.reportDate == todayIso }
        val yesterdayReports = sortedReports.filter { it.report.reportDate == yesterdayIso }
        val last7DaysReports = sortedReports.filter {
            it.report.reportDate >= sevenDaysStartIso && it.report.reportDate <= todayIso
        }
        val mtdReports = sortedReports.filter {
            it.report.reportDate >= currentMonthStartIso && it.report.reportDate <= todayIso
        }
        val prevMonthReports = sortedReports.filter {
            Formatters.yearMonthOf(it.report.reportDate) == prevYearMonth
        }

        val todaySales = todayReports.sumOf { it.report.totalAmountCentavos }
        val yesterdaySales = yesterdayReports.sumOf { it.report.totalAmountCentavos }
        val todayItems = todayReports.sumOf { it.report.totalQuantity }
        val branchesReportingToday = todayReports.map { it.report.branchCode }.distinct().size
        val mtdTotalSales = mtdReports.sumOf { it.report.totalAmountCentavos }
        val prevMonthTotalSales = prevMonthReports.sumOf { it.report.totalAmountCentavos }
        val last7DaysSales = last7DaysReports.sumOf { it.report.totalAmountCentavos }

        val dailyComparisonPct = computePercentageChange(todaySales, yesterdaySales)
        val monthlyComparisonPct = computePercentageChange(mtdTotalSales, prevMonthTotalSales)

        val productRowsAllTimeOrMonth = computeProductPerformance(
            reports = if (mtdReports.isNotEmpty()) mtdReports else sortedReports,
            branchCodeFilter = null,
            timeframe = ProductTimeframe.ALL_TIME,
            sortBy = ProductSortBy.QUANTITY,
            todayIso = todayIso
        )
        val bestByQty = productRowsAllTimeOrMonth.firstOrNull()
        val bestBySales = productRowsAllTimeOrMonth.maxByOrNull { it.totalSalesCentavos }

        val branchMetricsMap = activeBranches.associate { branch ->
            branch.code to computeSingleBranchMetrics(
                branch = branch,
                allReports = sortedReports,
                todayIso = todayIso,
                sevenDaysStartIso = sevenDaysStartIso,
                currentMonthStartIso = currentMonthStartIso,
                prevYearMonth = prevYearMonth
            )
        }

        val dailyChartPoints = buildDailyChartPoints(sortedReports, todayIso, days = 7)
        val weeklyChartPoints = buildWeeklyChartPoints(sortedReports, todayIso, weeks = 6)
        val monthlyChartPoints = buildMonthlyChartPoints(sortedReports, currentYearMonth, months = 6)
        val branchComparisonPoints = activeBranches.map { branch ->
            val metrics = branchMetricsMap[branch.code]
            ChartPoint(
                label = branch.code,
                valueCentavos = metrics?.mtdSalesCentavos ?: 0L,
                secondaryValueCentavos = metrics?.todaySalesCentavos ?: 0L,
                quantity = metrics?.mtdQuantity ?: 0
            )
        }

        return DashboardMetrics(
            referenceDateIso = todayIso,
            todayTotalSalesCentavos = todaySales,
            yesterdayTotalSalesCentavos = yesterdaySales,
            todayTotalItems = todayItems,
            branchesReportingToday = branchesReportingToday,
            totalBranches = activeBranches.size,
            mtdTotalSalesCentavos = mtdTotalSales,
            previousMonthTotalSalesCentavos = prevMonthTotalSales,
            last7DaysSalesCentavos = last7DaysSales,
            bestSellingProductCode = bestByQty?.productCode,
            bestSellingProductQty = bestByQty?.totalQuantity ?: 0,
            bestSellingProductSalesCentavos = bestByQty?.totalSalesCentavos ?: 0L,
            highestGrossingProductCode = bestBySales?.productCode,
            highestGrossingProductSalesCentavos = bestBySales?.totalSalesCentavos ?: 0L,
            dailyComparisonPercent = dailyComparisonPct,
            monthlyComparisonPercent = monthlyComparisonPct,
            branchMetrics = branchMetricsMap,
            dailyChartPoints = dailyChartPoints,
            weeklyChartPoints = weeklyChartPoints,
            monthlyChartPoints = monthlyChartPoints,
            branchComparisonPoints = branchComparisonPoints,
            recentReports = sortedReports.take(8),
            mtdByReportId = mtdByReportId
        )
    }

    private fun computeSingleBranchMetrics(
        branch: BranchEntity,
        allReports: List<DailyReportWithItems>,
        todayIso: String,
        sevenDaysStartIso: String,
        currentMonthStartIso: String,
        prevYearMonth: String
    ): BranchDashboardMetrics {
        val branchReports = allReports.filter { it.report.branchCode == branch.code }
        val todayReport = branchReports.firstOrNull { it.report.reportDate == todayIso }
        val mtdReports = branchReports.filter {
            it.report.reportDate >= currentMonthStartIso && it.report.reportDate <= todayIso
        }
        val last7DaysReports = branchReports.filter {
            it.report.reportDate >= sevenDaysStartIso && it.report.reportDate <= todayIso
        }
        val prevMonthReports = branchReports.filter {
            Formatters.yearMonthOf(it.report.reportDate) == prevYearMonth
        }

        val topProducts = computeProductPerformance(
            reports = mtdReports.ifEmpty { branchReports },
            branchCodeFilter = branch.code,
            timeframe = ProductTimeframe.ALL_TIME,
            sortBy = ProductSortBy.QUANTITY,
            todayIso = todayIso
        )
        val topProduct = topProducts.firstOrNull()

        return BranchDashboardMetrics(
            branch = branch,
            todaySalesCentavos = todayReport?.report?.totalAmountCentavos ?: 0L,
            todayQuantity = todayReport?.report?.totalQuantity ?: 0,
            todayReported = todayReport != null,
            mtdSalesCentavos = mtdReports.sumOf { it.report.totalAmountCentavos },
            mtdQuantity = mtdReports.sumOf { it.report.totalQuantity },
            last7DaysSalesCentavos = last7DaysReports.sumOf { it.report.totalAmountCentavos },
            previousMonthSalesCentavos = prevMonthReports.sumOf { it.report.totalAmountCentavos },
            totalReportsCount = branchReports.size,
            topProductCode = topProduct?.productCode,
            topProductQuantity = topProduct?.totalQuantity ?: 0,
            recentReports = branchReports.take(6),
            dailyTrend = buildDailyChartPoints(branchReports, todayIso, days = 7)
        )
    }

    fun computeProductPerformance(
        reports: List<DailyReportWithItems>,
        branchCodeFilter: String?,
        timeframe: ProductTimeframe,
        sortBy: ProductSortBy,
        todayIso: String = Formatters.todayIsoManila()
    ): List<ProductPerformanceRow> {
        val monthStart = Formatters.monthStartIso(todayIso)
        val sevenDaysStart = Formatters.addDaysIso(todayIso, -6)

        val filteredReports = reports.filter { entry ->
            val branchMatch = branchCodeFilter == null || entry.report.branchCode == branchCodeFilter
            val dateMatch = when (timeframe) {
                ProductTimeframe.THIS_MONTH ->
                    entry.report.reportDate >= monthStart && entry.report.reportDate <= todayIso
                ProductTimeframe.LAST_7_DAYS ->
                    entry.report.reportDate >= sevenDaysStart && entry.report.reportDate <= todayIso
                ProductTimeframe.ALL_TIME -> true
            }
            branchMatch && dateMatch
        }

        val accumulator = mutableMapOf<String, Triple<Int, Long, MutableSet<Long>>>()
        for (entry in filteredReports) {
            for (item in entry.items) {
                val code = item.productCode.trim().uppercase()
                val existing = accumulator[code]
                if (existing == null) {
                    accumulator[code] = Triple(
                        item.quantity,
                        item.amountCentavos,
                        mutableSetOf(entry.report.id)
                    )
                } else {
                    existing.third.add(entry.report.id)
                    accumulator[code] = Triple(
                        existing.first + item.quantity,
                        existing.second + item.amountCentavos,
                        existing.third
                    )
                }
            }
        }

        val comparator = when (sortBy) {
            ProductSortBy.QUANTITY -> compareByDescending<ProductPerformanceRow> { it.totalQuantity }
                .thenByDescending { it.totalSalesCentavos }
            ProductSortBy.SALES_AMOUNT -> compareByDescending<ProductPerformanceRow> { it.totalSalesCentavos }
                .thenByDescending { it.totalQuantity }
        }

        return accumulator.entries
            .map { (code, stats) ->
                ProductPerformanceRow(
                    rank = 0,
                    productCode = code,
                    totalQuantity = stats.first,
                    totalSalesCentavos = stats.second,
                    reportCount = stats.third.size
                )
            }
            .sortedWith(comparator)
            .mapIndexed { index, row -> row.copy(rank = index + 1) }
    }

    fun buildDailyChartPoints(
        reports: List<DailyReportWithItems>,
        todayIso: String,
        days: Int = 7
    ): List<ChartPoint> {
        return (days - 1 downTo 0).map { offset ->
            val dateIso = Formatters.addDaysIso(todayIso, -offset)
            val dayReports = reports.filter { it.report.reportDate == dateIso }
            val r2249 = dayReports
                .filter { it.report.branchCode == BranchCatalog.BRANCH_ROBINSON_CODE }
                .sumOf { it.report.totalAmountCentavos }
            val r2381 = dayReports
                .filter { it.report.branchCode == BranchCatalog.BRANCH_SM_PUERTO_CODE }
                .sumOf { it.report.totalAmountCentavos }
            ChartPoint(
                label = Formatters.formatShortDate(dateIso),
                valueCentavos = dayReports.sumOf { it.report.totalAmountCentavos },
                secondaryValueCentavos = r2249,
                quantity = dayReports.sumOf { it.report.totalQuantity }
            )
        }
    }

    fun buildWeeklyChartPoints(
        reports: List<DailyReportWithItems>,
        todayIso: String,
        weeks: Int = 6
    ): List<ChartPoint> {
        val currentWeekStart = Formatters.weekStartIso(todayIso)
        return (weeks - 1 downTo 0).map { weekOffset ->
            val startIso = Formatters.addDaysIso(currentWeekStart, -weekOffset * 7)
            val endIso = Formatters.addDaysIso(startIso, 6)
            val weekReports = reports.filter {
                it.report.reportDate >= startIso && it.report.reportDate <= endIso
            }
            ChartPoint(
                label = Formatters.formatShortDate(startIso),
                valueCentavos = weekReports.sumOf { it.report.totalAmountCentavos },
                quantity = weekReports.sumOf { it.report.totalQuantity }
            )
        }
    }

    fun buildMonthlyChartPoints(
        reports: List<DailyReportWithItems>,
        endYearMonth: String,
        months: Int = 6
    ): List<ChartPoint> {
        val yearMonths = Formatters.lastNYearMonths(endYearMonth, months)
        return yearMonths.map { ym ->
            val monthReports = reports.filter { Formatters.yearMonthOf(it.report.reportDate) == ym }
            ChartPoint(
                label = Formatters.formatShortMonth(ym),
                valueCentavos = monthReports.sumOf { it.report.totalAmountCentavos },
                quantity = monthReports.sumOf { it.report.totalQuantity }
            )
        }
    }

    private fun computePercentageChange(current: Long, previous: Long): Double? {
        if (previous <= 0L) return null
        return ((current - previous).toDouble() / previous.toDouble()) * 100.0
    }
}
