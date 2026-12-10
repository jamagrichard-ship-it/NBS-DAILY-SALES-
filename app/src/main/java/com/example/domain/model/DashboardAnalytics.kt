package com.example.domain.model

import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems

data class BranchDashboardMetrics(
    val branch: BranchEntity,
    val todaySalesCentavos: Long = 0L,
    val todayQuantity: Int = 0,
    val todayReported: Boolean = false,
    val mtdSalesCentavos: Long = 0L,
    val mtdQuantity: Int = 0,
    val last7DaysSalesCentavos: Long = 0L,
    val previousMonthSalesCentavos: Long = 0L,
    val totalReportsCount: Int = 0,
    val topProductCode: String? = null,
    val topProductQuantity: Int = 0,
    val recentReports: List<DailyReportWithItems> = emptyList(),
    val dailyTrend: List<ChartPoint> = emptyList()
)

data class ChartPoint(
    val label: String,
    val valueCentavos: Long,
    val secondaryValueCentavos: Long = 0L,
    val quantity: Int = 0
)

data class ProductPerformanceRow(
    val rank: Int,
    val productCode: String,
    val totalQuantity: Int,
    val totalSalesCentavos: Long,
    val reportCount: Int
)

data class DashboardMetrics(
    val referenceDateIso: String = Formatters.todayIsoManila(),
    val todayTotalSalesCentavos: Long = 0L,
    val yesterdayTotalSalesCentavos: Long = 0L,
    val todayTotalItems: Int = 0,
    val branchesReportingToday: Int = 0,
    val totalBranches: Int = 2,
    val mtdTotalSalesCentavos: Long = 0L,
    val previousMonthTotalSalesCentavos: Long = 0L,
    val last7DaysSalesCentavos: Long = 0L,
    val bestSellingProductCode: String? = null,
    val bestSellingProductQty: Int = 0,
    val bestSellingProductSalesCentavos: Long = 0L,
    val highestGrossingProductCode: String? = null,
    val highestGrossingProductSalesCentavos: Long = 0L,
    val dailyComparisonPercent: Double? = null,
    val monthlyComparisonPercent: Double? = null,
    val branchMetrics: Map<String, BranchDashboardMetrics> = emptyMap(),
    val dailyChartPoints: List<ChartPoint> = emptyList(),
    val weeklyChartPoints: List<ChartPoint> = emptyList(),
    val monthlyChartPoints: List<ChartPoint> = emptyList(),
    val branchComparisonPoints: List<ChartPoint> = emptyList(),
    val recentReports: List<DailyReportWithItems> = emptyList(),
    val mtdByReportId: Map<Long, Long> = emptyMap()
)
