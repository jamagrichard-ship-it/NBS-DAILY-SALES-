package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DailyReportWithItems
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.BranchComparisonChartCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FloatingMetricCard
import com.example.ui.components.ReportSummaryListCard
import com.example.ui.components.SalesBarChartCard
import com.example.ui.theme.CardInk
import com.example.ui.theme.CardLime
import com.example.ui.theme.CardMint
import com.example.ui.theme.CardPink
import com.example.ui.theme.CardYellow
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    uiState: MainUiState,
    onAddNewReport: () -> Unit,
    onOpenToolsSheet: () -> Unit,
    onNavigateBranches: () -> Unit,
    onNavigateAnalytics: () -> Unit,
    onNavigateHistory: () -> Unit,
    onViewReport: (DailyReportWithItems) -> Unit,
    onEditReport: (DailyReportWithItems) -> Unit,
    onDeleteReport: (DailyReportWithItems) -> Unit,
    modifier: Modifier = Modifier
) {
    val dash = uiState.dashboard
    val branch2249 = dash.branchMetrics[BranchCatalog.BRANCH_ROBINSON_CODE]
    val branch2381 = dash.branchMetrics[BranchCatalog.BRANCH_SM_PUERTO_CODE]

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    var selectedChartTab by remember { mutableIntStateOf(0) }
    val chartTabs = listOf("Daily", "Weekly", "Monthly", "Branches")

    val dailyDeltaText = formatDeltaString(dash.dailyComparisonPercent, dash.yesterdayTotalSalesCentavos, "yesterday")
    val monthlyDeltaText = formatDeltaString(dash.monthlyComparisonPercent, dash.previousMonthTotalSalesCentavos, "last mo")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header (FishWish style)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onOpenToolsSheet,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(NavySurface)
                            .testTag("home_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = "Exports and backup menu",
                            tint = TextPrimary
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.my_sale_report_logo),
                                contentDescription = "MY SALE REPORT logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )
                            Text(
                                text = "MY SALE REPORT",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = CardPink,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "PALAWAN BRANCHES • PHP (₱)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(CardLime.copy(alpha = 0.16f))
                            .border(1.5.dp, CardLime, CircleShape)
                            .clickable(onClick = onNavigateBranches)
                            .testTag("home_branches_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${dash.branchesReportingToday}/${dash.totalBranches}",
                            style = MaterialTheme.typography.labelLarge,
                            color = CardLime
                        )
                    }
                }

                // Greeting / live status line
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NavySurface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = CardYellow,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = Formatters.formatDisplayDate(dash.referenceDateIso),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = if (dash.branchesReportingToday == 0) {
                                "No branch reports submitted today yet. Tap Add New Sale below."
                            } else {
                                "${dash.branchesReportingToday} of ${dash.totalBranches} branches reported • ${dash.todayTotalItems} PCS sold today"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Hero Swipeable Floating Cards (FishWish HorizontalPager)
        item {
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 20.dp),
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> FloatingMetricCard(
                        title = "TODAY'S TOTAL SALES",
                        primaryValue = Formatters.formatPeso(dash.todayTotalSalesCentavos),
                        containerColor = CardYellow,
                        icon = Icons.Outlined.Payments,
                        secondaryIcon = Icons.Outlined.ShoppingBag,
                        secondaryValue = "${dash.todayTotalItems} PCS",
                        line1 = "2249 Robinson: ${Formatters.formatPeso(branch2249?.todaySalesCentavos ?: 0L)}",
                        line2 = "2381 SM Puerto: ${Formatters.formatPeso(branch2381?.todaySalesCentavos ?: 0L)}",
                        pagerDotCount = 3,
                        activePagerDot = 0,
                        testTagName = "card_today_sales",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onNavigateBranches
                    )

                    1 -> FloatingMetricCard(
                        title = "LAST 7 DAYS SALES",
                        primaryValue = Formatters.formatPeso(dash.last7DaysSalesCentavos),
                        containerColor = CardLime,
                        icon = Icons.Outlined.DateRange,
                        line1 = "2249 Robinson: ${Formatters.formatPeso(branch2249?.last7DaysSalesCentavos ?: 0L)}",
                        line2 = "2381 SM Puerto: ${Formatters.formatPeso(branch2381?.last7DaysSalesCentavos ?: 0L)}",
                        pagerDotCount = 3,
                        activePagerDot = 1,
                        testTagName = "card_last_7_days_hero",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onNavigateAnalytics
                    )

                    else -> FloatingMetricCard(
                        title = "MONTH-TO-DATE SALES",
                        primaryValue = Formatters.formatPeso(dash.mtdTotalSalesCentavos),
                        containerColor = CardPink,
                        icon = Icons.Outlined.CalendarMonth,
                        line1 = "2249 MTD: ${Formatters.formatPeso(branch2249?.mtdSalesCentavos ?: 0L)}",
                        line2 = "2381 MTD: ${Formatters.formatPeso(branch2381?.mtdSalesCentavos ?: 0L)}",
                        pagerDotCount = 3,
                        activePagerDot = 2,
                        testTagName = "card_mtd_hero",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onNavigateBranches
                    )
                }
            }
        }

        // 2-Column Bento Metric Grid (All 8 Dashboard Metrics)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Row 1: Total Items Sold + Branches Reporting
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FloatingMetricCard(
                        title = "TOTAL ITEMS SOLD",
                        primaryValue = "${Formatters.formatQuantity(dash.todayTotalItems)} PCS",
                        containerColor = CardPink,
                        icon = Icons.Outlined.Inventory2,
                        line1 = "2249: ${branch2249?.todayQuantity ?: 0} PCS today",
                        line2 = "2381: ${branch2381?.todayQuantity ?: 0} PCS today",
                        testTagName = "card_total_items",
                        modifier = Modifier.weight(1f),
                        onClick = onAddNewReport
                    )

                    FloatingMetricCard(
                        title = "BRANCHES REPORTING",
                        primaryValue = "${dash.branchesReportingToday} / ${dash.totalBranches}",
                        containerColor = CardLime,
                        icon = Icons.Outlined.Storefront,
                        line1 = "2249: ${if (branch2249?.todayReported == true) "Reported" else "Pending"}",
                        line2 = "2381: ${if (branch2381?.todayReported == true) "Reported" else "Pending"}",
                        testTagName = "card_branches_reporting",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateBranches
                    )
                }

                // Row 2: Month-To-Date Sales + Last 7 Days Sales
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FloatingMetricCard(
                        title = "MONTH-TO-DATE SALES",
                        primaryValue = Formatters.formatPesoCompact(dash.mtdTotalSalesCentavos),
                        containerColor = CardLime,
                        icon = Icons.Outlined.CalendarMonth,
                        line1 = Formatters.formatPeso(dash.mtdTotalSalesCentavos),
                        line2 = "Resets monthly per branch",
                        testTagName = "card_mtd_sales",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateBranches
                    )

                    FloatingMetricCard(
                        title = "LAST 7 DAYS SALES",
                        primaryValue = Formatters.formatPesoCompact(dash.last7DaysSalesCentavos),
                        containerColor = CardYellow,
                        icon = Icons.Outlined.DateRange,
                        line1 = Formatters.formatPeso(dash.last7DaysSalesCentavos),
                        line2 = "Rolling 7-day window",
                        testTagName = "card_7_days_sales",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAnalytics
                    )
                }

                // Row 3: Best-Selling Product + Daily Sales Comparison
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FloatingMetricCard(
                        title = "BEST-SELLING PRODUCT",
                        primaryValue = dash.bestSellingProductCode ?: "—",
                        containerColor = CardYellow,
                        icon = Icons.Outlined.ShoppingBag,
                        line1 = if (dash.bestSellingProductCode != null) {
                            "${dash.bestSellingProductQty} PCS sold"
                        } else {
                            "No products yet"
                        },
                        line2 = if (dash.bestSellingProductCode != null) {
                            Formatters.formatPeso(dash.bestSellingProductSalesCentavos)
                        } else {
                            "Add a daily report"
                        },
                        testTagName = "card_best_product",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAnalytics
                    )

                    FloatingMetricCard(
                        title = "DAILY COMPARISON",
                        primaryValue = dailyDeltaText.first,
                        containerColor = CardPink,
                        icon = Icons.Outlined.CompareArrows,
                        line1 = "Today: ${Formatters.formatPesoCompact(dash.todayTotalSalesCentavos)}",
                        line2 = dailyDeltaText.second,
                        testTagName = "card_daily_comparison",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAnalytics
                    )
                }

                // Row 4: Monthly Sales Performance
                FloatingMetricCard(
                    title = "MONTHLY SALES PERFORMANCE",
                    primaryValue = monthlyDeltaText.first,
                    containerColor = CardMint,
                    icon = Icons.Outlined.TrendingUp,
                    line1 = "Current MTD: ${Formatters.formatPeso(dash.mtdTotalSalesCentavos)}",
                    line2 = monthlyDeltaText.second,
                    testTagName = "card_monthly_performance",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onNavigateAnalytics
                )
            }
        }

        // FishWish Primary CTA Row (+ ADD NEW SALE + Export Tools button)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onAddNewReport,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("home_add_new_sale_button"),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardPink,
                        contentColor = CardInk
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ADD NEW SALE",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardYellow)
                        .clickable(onClick = onOpenToolsSheet)
                        .testTag("home_quick_export_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PictureAsPdf,
                        contentDescription = "Export PDF, CSV or Backup",
                        tint = CardInk,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Chart Selector + Chart Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chartTabs.forEachIndexed { idx, label ->
                        val selected = idx == selectedChartTab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedChartTab = idx },
                            color = if (selected) CardLime else NavySurface,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) CardInk else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                when (selectedChartTab) {
                    0 -> SalesBarChartCard(
                        title = "Daily Sales Chart",
                        subtitle = "Last 7 days combined NBS Palawan sales",
                        points = dash.dailyChartPoints,
                        barColor = CardLime
                    )

                    1 -> SalesBarChartCard(
                        title = "Weekly Sales Chart",
                        subtitle = "Last 6 weeks revenue trend",
                        points = dash.weeklyChartPoints,
                        barColor = CardYellow
                    )

                    2 -> SalesBarChartCard(
                        title = "Monthly Sales Chart",
                        subtitle = "Last 6 months performance",
                        points = dash.monthlyChartPoints,
                        barColor = CardPink
                    )

                    else -> BranchComparisonChartCard(
                        branch2249Label = "2249 Robinson",
                        branch2381Label = "2381 SM Puerto",
                        branch2249Today = branch2249?.todaySalesCentavos ?: 0L,
                        branch2381Today = branch2381?.todaySalesCentavos ?: 0L,
                        branch2249Week = branch2249?.last7DaysSalesCentavos ?: 0L,
                        branch2381Week = branch2381?.last7DaysSalesCentavos ?: 0L,
                        branch2249Mtd = branch2249?.mtdSalesCentavos ?: 0L,
                        branch2381Mtd = branch2381?.mtdSalesCentavos ?: 0L
                    )
                }
            }
        }

        // Recent Sales Reports Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Sales Reports",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                if (dash.recentReports.isNotEmpty()) {
                    TextButton(onClick = onNavigateHistory) {
                        Text("View All", color = CardLime)
                    }
                }
            }
        }

        if (dash.recentReports.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Sales Reports Recorded Yet",
                    subtitle = "Create your first daily sales report for 2249 NBS Robinson Palawan or 2381 NBS SM City Puerto Princesa.",
                    actionLabel = "Create First Report",
                    onActionClick = onAddNewReport,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        } else {
            items(
                items = dash.recentReports.take(5),
                key = { it.report.id }
            ) { entry ->
                val branch = uiState.branchesByCode[entry.report.branchCode]
                    ?: BranchCatalog.defaultByCode(entry.report.branchCode)
                val mtd = dash.mtdByReportId[entry.report.id] ?: entry.report.totalAmountCentavos
                ReportSummaryListCard(
                    reportWithItems = entry,
                    branch = branch,
                    mtdCentavos = mtd,
                    onViewClick = { onViewReport(entry) },
                    onEditClick = { onEditReport(entry) },
                    onDeleteClick = { onDeleteReport(entry) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
}

private fun formatDeltaString(
    percent: Double?,
    baselineCentavos: Long,
    baselineLabel: String
): Pair<String, String> {
    if (percent == null) {
        return if (baselineCentavos == 0L) {
            "New Period" to "No $baselineLabel baseline"
        } else {
            "—" to "$baselineLabel: ${Formatters.formatPeso(baselineCentavos)}"
        }
    }
    val sign = if (percent >= 0) "+" else ""
    val formattedPct = "$sign${String.format(java.util.Locale.US, "%.1f", percent)}%"
    return formattedPct to "vs $baselineLabel (${Formatters.formatPesoCompact(baselineCentavos)})"
}
