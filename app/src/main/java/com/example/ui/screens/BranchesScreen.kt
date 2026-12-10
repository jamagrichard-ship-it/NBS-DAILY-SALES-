package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyReportWithItems
import com.example.domain.model.BranchCatalog
import com.example.domain.model.BranchDashboardMetrics
import com.example.domain.model.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FloatingMetricCard
import com.example.ui.components.ReportSummaryListCard
import com.example.ui.components.SalesBarChartCard
import com.example.ui.theme.CardInk
import com.example.ui.theme.CardLime
import com.example.ui.theme.CardMint
import com.example.ui.theme.CardPink
import com.example.ui.theme.CardYellow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BranchesScreen(
    uiState: MainUiState,
    onCreateReportForBranch: (String) -> Unit,
    onExportBranchMonthlyPdf: (String, String) -> Unit,
    onViewReport: (DailyReportWithItems) -> Unit,
    onEditReport: (DailyReportWithItems) -> Unit,
    onDeleteReport: (DailyReportWithItems) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedBranchCode by remember {
        mutableStateOf(BranchCatalog.BRANCH_ROBINSON_CODE)
    }

    val branchMetrics: BranchDashboardMetrics = uiState.dashboard.branchMetrics[selectedBranchCode]
        ?: BranchDashboardMetrics(branch = BranchCatalog.defaultByCode(selectedBranchCode))

    val is2249 = selectedBranchCode == BranchCatalog.BRANCH_ROBINSON_CODE
    val primaryAccent = if (is2249) CardLime else CardYellow
    val currentYearMonth = Formatters.yearMonthOf(uiState.dashboard.referenceDateIso)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("branches_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Branch Dashboards",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Independent sales, MTD totals & history per branch",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Branch Switcher Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                uiState.branches.forEach { branch ->
                    val selected = branch.code == selectedBranchCode
                    val accent = if (branch.code == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow
                    val metrics = uiState.dashboard.branchMetrics[branch.code]
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { selectedBranchCode = branch.code }
                            .testTag("branch_tab_${branch.code}"),
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) accent else NavySurface,
                        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Storefront,
                                    contentDescription = null,
                                    tint = if (selected) CardInk else accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = branch.code,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) CardInk else accent
                                )
                            }
                            Text(
                                text = branch.shortName,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) CardInk else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "MTD: ${Formatters.formatPesoCompact(metrics?.mtdSalesCentavos ?: 0L)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) CardInk.copy(alpha = 0.78f) else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Selected Branch Title Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = NavySurface
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${branchMetrics.branch.code} ${branchMetrics.branch.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = primaryAccent
                        )
                        Text(
                            text = "${branchMetrics.totalReportsCount} total reports • ${if (branchMetrics.todayReported) "Reported today" else "Not reported today"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Independent Branch Metric Cards (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FloatingMetricCard(
                        title = "TODAY'S SALES",
                        primaryValue = Formatters.formatPesoCompact(branchMetrics.todaySalesCentavos),
                        containerColor = primaryAccent,
                        icon = Icons.Outlined.Payments,
                        line1 = Formatters.formatPeso(branchMetrics.todaySalesCentavos),
                        line2 = "${branchMetrics.todayQuantity} PCS today",
                        modifier = Modifier.weight(1f)
                    )
                    FloatingMetricCard(
                        title = "BRANCH MTD SALES",
                        primaryValue = Formatters.formatPesoCompact(branchMetrics.mtdSalesCentavos),
                        containerColor = CardPink,
                        icon = Icons.Outlined.CalendarMonth,
                        line1 = Formatters.formatPeso(branchMetrics.mtdSalesCentavos),
                        line2 = "${branchMetrics.mtdQuantity} PCS this month",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FloatingMetricCard(
                        title = "LAST 7 DAYS",
                        primaryValue = Formatters.formatPesoCompact(branchMetrics.last7DaysSalesCentavos),
                        containerColor = CardMint,
                        icon = Icons.Outlined.DateRange,
                        line1 = Formatters.formatPeso(branchMetrics.last7DaysSalesCentavos),
                        line2 = "Prev mo: ${Formatters.formatPesoCompact(branchMetrics.previousMonthSalesCentavos)}",
                        modifier = Modifier.weight(1f)
                    )
                    FloatingMetricCard(
                        title = "TOP PRODUCT",
                        primaryValue = branchMetrics.topProductCode ?: "—",
                        containerColor = if (is2249) CardYellow else CardLime,
                        icon = Icons.Outlined.ShoppingBag,
                        line1 = if (branchMetrics.topProductCode != null) {
                            "${branchMetrics.topProductQuantity} PCS sold"
                        } else {
                            "No items yet"
                        },
                        line2 = "Branch-specific rank",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions for this Branch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onCreateReportForBranch(selectedBranchCode) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("branch_add_report_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = CardInk
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Report", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onExportBranchMonthlyPdf(currentYearMonth, selectedBranchCode) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyBorder)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PictureAsPdf,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Monthly PDF", color = TextPrimary)
                }
            }
        }

        // Branch 7-day trend chart
        item {
            SalesBarChartCard(
                title = "Branch ${branchMetrics.branch.code} • 7-Day Trend",
                subtitle = branchMetrics.branch.name,
                points = branchMetrics.dailyTrend,
                barColor = primaryAccent
            )
        }

        // Branch Recent History
        item {
            Text(
                text = "Branch ${branchMetrics.branch.code} Sales History",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        if (branchMetrics.recentReports.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Reports for Branch ${branchMetrics.branch.code}",
                    subtitle = "Submit a daily sales report for ${branchMetrics.branch.name} to track its independent MTD and product totals.",
                    actionLabel = "Log Branch Sale",
                    onActionClick = { onCreateReportForBranch(selectedBranchCode) }
                )
            }
        } else {
            items(
                items = branchMetrics.recentReports,
                key = { it.report.id }
            ) { entry ->
                val mtd = uiState.dashboard.mtdByReportId[entry.report.id]
                    ?: entry.report.totalAmountCentavos
                ReportSummaryListCard(
                    reportWithItems = entry,
                    branch = branchMetrics.branch,
                    mtdCentavos = mtd,
                    onViewClick = { onViewReport(entry) },
                    onEditClick = { onEditReport(entry) },
                    onDeleteClick = { onDeleteReport(entry) }
                )
            }
        }
    }
}
