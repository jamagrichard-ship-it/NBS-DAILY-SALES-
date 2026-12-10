package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.sp
import com.example.domain.analytics.ProductSortBy
import com.example.domain.analytics.ProductTimeframe
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.ProductPerformanceRow
import com.example.export.SalesPdfCategory
import com.example.ui.MainUiState
import com.example.ui.components.BranchComparisonChartCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SalesBarChartCard
import com.example.ui.theme.CardInk
import com.example.ui.theme.CardLime
import com.example.ui.theme.CardMint
import com.example.ui.theme.CardPink
import com.example.ui.theme.CardYellow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    uiState: MainUiState,
    onSelectBranchFilter: (String?) -> Unit,
    onSelectTimeframe: (ProductTimeframe) -> Unit,
    onSelectSortBy: (ProductSortBy) -> Unit,
    onExportCategoryPdf: (category: SalesPdfCategory, yearMonth: String, exactDateIso: String?, branchCode: String?, shareDirectly: Boolean) -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dash = uiState.dashboard
    val branch2249 = dash.branchMetrics[BranchCatalog.BRANCH_ROBINSON_CODE]
    val branch2381 = dash.branchMetrics[BranchCatalog.BRANCH_SM_PUERTO_CODE]
    val filter = uiState.analyticsFilter
    var selectedExportMonth by remember(uiState.availableYearMonths) {
        mutableStateOf(uiState.availableYearMonths.firstOrNull() ?: Formatters.yearMonthOf(dash.referenceDateIso))
    }
    var selectedDailyDateIso by remember { mutableStateOf<String?>(null) }
    var showDailyDatePicker by remember { mutableStateOf(false) }
    var shareMode by remember { mutableStateOf(false) }
    val maxProductMetric = uiState.productRankings.maxOfOrNull {
        if (filter.sortBy == ProductSortBy.QUANTITY) it.totalQuantity.toLong() else it.totalSalesCentavos
    }?.coerceAtLeast(1L) ?: 1L

    if (showDailyDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.isoManilaToUtcPickerMillis(
                selectedDailyDateIso ?: dash.referenceDateIso
            )
        )
        DatePickerDialog(
            onDismissRequest = { showDailyDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedDailyDateIso = Formatters.dateToIsoManila(millis)
                        }
                        showDailyDatePicker = false
                    }
                ) {
                    Text("Confirm", color = CardLime)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        selectedDailyDateIso = null
                        showDailyDatePicker = false
                    }
                ) {
                    Text("All Month", color = TextSecondary)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("analytics_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Sales Analytics",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Daily, weekly, monthly charts, category PDFs & product rankings",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Separate Category PDF Exports + CSV Export Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = NavySurface,
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Export PDF by Category",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            val scopeName = filter.branchCodeFilter ?: "All Branches (2249 & 2381)"
                            Text(
                                text = "$scopeName • ${Formatters.formatShortMonth(selectedExportMonth)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { shareMode = !shareMode },
                            shape = RoundedCornerShape(10.dp),
                            color = NavySurfaceElevated
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (shareMode) Icons.Outlined.Share else Icons.Outlined.Save,
                                    contentDescription = null,
                                    tint = CardYellow,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (shareMode) "Share" else "Save File",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CardYellow
                                )
                            }
                        }
                    }

                    // Month + Daily Date Filter Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        uiState.availableYearMonths.take(5).forEach { ym ->
                            FilterPill(
                                label = Formatters.formatShortMonth(ym),
                                selected = selectedExportMonth == ym,
                                selectedContainer = CardYellow,
                                onClick = { selectedExportMonth = ym }
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showDailyDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selectedDailyDateIso != null) CardLime else NavySurfaceElevated,
                            border = BorderStroke(1.dp, NavyBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = "Daily date filter",
                                    tint = if (selectedDailyDateIso != null) CardInk else CardYellow,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = selectedDailyDateIso?.let { Formatters.formatShortDate(it) } ?: "Daily: Full Month",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selectedDailyDateIso != null) CardInk else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 2x2 Category PDF Export Buttons
                    SalesPdfCategory.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { cat ->
                                val catColor = when (cat) {
                                    SalesPdfCategory.MTD -> CardYellow
                                    SalesPdfCategory.DAILY_SALES -> CardLime
                                    SalesPdfCategory.BESTSELLER -> CardPink
                                    SalesPdfCategory.MOST_SOLD_QUANTITY -> CardMint
                                }
                                Button(
                                    onClick = {
                                        onExportCategoryPdf(
                                            cat,
                                            selectedExportMonth,
                                            if (cat == SalesPdfCategory.DAILY_SALES) selectedDailyDateIso else null,
                                            filter.branchCodeFilter,
                                            shareMode
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("analytics_pdf_${cat.name.lowercase()}"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = catColor,
                                        contentColor = CardInk
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = cat.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("analytics_export_csv_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NavyBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TableChart,
                            contentDescription = null,
                            tint = CardLime,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export All Sales (CSV)", color = TextPrimary)
                    }
                }
            }
        }

        // Charts: Daily, Weekly, Monthly, Branch Comparison
        item {
            SalesBarChartCard(
                title = "Daily Sales Chart",
                subtitle = "Last 7 days revenue (₱)",
                points = dash.dailyChartPoints,
                barColor = CardLime
            )
        }

        item {
            SalesBarChartCard(
                title = "Weekly Sales Chart",
                subtitle = "Last 6 weeks performance",
                points = dash.weeklyChartPoints,
                barColor = CardYellow
            )
        }

        item {
            SalesBarChartCard(
                title = "Monthly Sales Chart",
                subtitle = "Last 6 months trend",
                points = dash.monthlyChartPoints,
                barColor = CardPink
            )
        }

        item {
            BranchComparisonChartCard(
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

        // Product Performance Section Header & Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Product Performance",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )

                // Branch Filter Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val branchOptions: List<Pair<String?, String>> = listOf(null to "All Branches") +
                        uiState.branches.map { it.code to "${it.code} ${it.shortName}" }
                    branchOptions.forEach { (code, label) ->
                        val selected = filter.branchCodeFilter == code
                        FilterPill(
                            label = label,
                            selected = selected,
                            selectedContainer = CardLime,
                            onClick = { onSelectBranchFilter(code) }
                        )
                    }
                }

                // Timeframe + Sort Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProductTimeframe.entries.forEach { tf ->
                        FilterPill(
                            label = tf.label,
                            selected = filter.timeframe == tf,
                            selectedContainer = CardYellow,
                            onClick = { onSelectTimeframe(tf) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProductSortBy.entries.forEach { sort ->
                        FilterPill(
                            label = sort.label,
                            selected = filter.sortBy == sort,
                            selectedContainer = CardPink,
                            onClick = { onSelectSortBy(sort) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (uiState.productRankings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Inventory2,
                    title = "No Product Data in Filter",
                    subtitle = "Save daily sales reports to see best-selling products by quantity (PCS) and highest-grossing items by sales amount (₱)."
                )
            }
        } else {
            items(
                items = uiState.productRankings,
                key = { it.productCode }
            ) { row ->
                ProductRankingCard(
                    row = row,
                    sortBy = filter.sortBy,
                    maxMetric = maxProductMetric
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    selectedContainer: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) selectedContainer else NavySurface,
        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) CardInk else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProductRankingCard(
    row: ProductPerformanceRow,
    sortBy: ProductSortBy,
    maxMetric: Long
) {
    val accent = when (row.rank) {
        1 -> CardYellow
        2 -> CardLime
        3 -> CardPink
        else -> CardLime.copy(alpha = 0.7f)
    }
    val ratio = if (sortBy == ProductSortBy.QUANTITY) {
        row.totalQuantity.toFloat() / maxMetric.toFloat()
    } else {
        row.totalSalesCentavos.toFloat() / maxMetric.toFloat()
    }.coerceIn(0.06f, 1f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = NavySurface
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (row.rank <= 3) accent else NavySurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "#${row.rank}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (row.rank <= 3) CardInk else TextPrimary
                        )
                    }
                    Column {
                        Text(
                            text = row.productCode,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${row.reportCount} report${if (row.reportCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatPeso(row.totalSalesCentavos),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = "${Formatters.formatQuantity(row.totalQuantity)} PCS",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(NavySurfaceElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent)
                )
            }
        }
    }
}
