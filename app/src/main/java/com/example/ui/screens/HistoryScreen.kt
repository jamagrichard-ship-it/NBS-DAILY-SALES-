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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems
import com.example.data.local.InventoryRecordEntity
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ReportSummaryListCard
import com.example.ui.theme.CardInk
import com.example.ui.theme.CardLime
import com.example.ui.theme.CardPink
import com.example.ui.theme.CardYellow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NegativeCoral
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onSearchChanged: (String) -> Unit,
    onBranchFilterChanged: (String?) -> Unit,
    onMonthFilterChanged: (String?) -> Unit,
    onExactDateFilterChanged: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onInvSearchChanged: (String) -> Unit,
    onInvBranchFilterChanged: (String?) -> Unit,
    onInvMonthFilterChanged: (String?) -> Unit,
    onInvExactDateFilterChanged: (String?) -> Unit,
    onClearInvFilters: () -> Unit,
    onOpenDataTools: () -> Unit,
    onViewReport: (DailyReportWithItems) -> Unit,
    onEditReport: (DailyReportWithItems) -> Unit,
    onDeleteReport: (DailyReportWithItems) -> Unit,
    onEditInventory: (InventoryRecordEntity) -> Unit,
    onDeleteInventory: (InventoryRecordEntity) -> Unit,
    onAddNewReport: () -> Unit,
    onNavigateInventory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableIntStateOf(0) } // 0 = Sales History, 1 = Inventory History
    var showDateFilterPicker by remember { mutableStateOf(false) }

    val salesFilter = uiState.historyFilter
    val invFilter = uiState.inventoryHistoryFilter

    if (showDateFilterPicker) {
        val currentExact = if (selectedSegment == 0) salesFilter.exactDateIsoFilter else invFilter.exactDateIsoFilter
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.isoManilaToUtcPickerMillis(
                currentExact ?: Formatters.todayIsoManila()
            )
        )
        DatePickerDialog(
            onDismissRequest = { showDateFilterPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val iso = Formatters.dateToIsoManila(millis)
                            if (selectedSegment == 0) {
                                onExactDateFilterChanged(iso)
                            } else {
                                onInvExactDateFilterChanged(iso)
                            }
                        }
                        showDateFilterPicker = false
                    }
                ) {
                    Text("Apply Date", color = CardLime)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (selectedSegment == 0) onExactDateFilterChanged(null)
                        else onInvExactDateFilterChanged(null)
                        showDateFilterPicker = false
                    }
                ) {
                    Text("Clear Date", color = TextSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    val filteredTotalSales = uiState.filteredHistoryReports.sumOf { it.report.totalAmountCentavos }
    val filteredTotalQty = uiState.filteredHistoryReports.sumOf { it.report.totalQuantity }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("history_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Backup/Export Trigger
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "History Logs",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Sales reports & branch inventory audit trail",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Surface(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenDataTools)
                        .testTag("history_backup_button"),
                    color = NavySurface,
                    border = BorderStroke(1.dp, NavyBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Backup,
                            contentDescription = "Backup and export",
                            tint = CardPink,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Backup",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Segment Switcher: Sales History vs Inventory History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("Sales Reports", "Inventory History").forEachIndexed { idx, label ->
                    val selected = idx == selectedSegment
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedSegment = idx }
                            .testTag(if (idx == 0) "tab_sales_history" else "tab_inventory_history"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            if (idx == 0) CardLime else CardYellow
                        } else {
                            NavySurface
                        },
                        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) CardInk else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Search + Date Picker
        item {
            val activeSearch = if (selectedSegment == 0) salesFilter.searchQuery else invFilter.searchQuery
            val activeExactDate = if (selectedSegment == 0) salesFilter.exactDateIsoFilter else invFilter.exactDateIsoFilter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = activeSearch,
                    onValueChange = { q ->
                        if (selectedSegment == 0) onSearchChanged(q) else onInvSearchChanged(q)
                    },
                    placeholder = {
                        Text(
                            if (selectedSegment == 0) {
                                "Search date, branch, or product code"
                            } else {
                                "Search item code, description, or date"
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    },
                    trailingIcon = {
                        if (activeSearch.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    if (selectedSegment == 0) onSearchChanged("") else onInvSearchChanged("")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = "Clear search",
                                    tint = TextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CardLime,
                        unfocusedBorderColor = NavyBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = CardLime
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("history_search_input")
                )

                Surface(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showDateFilterPicker = true }
                        .testTag("history_date_picker_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (activeExactDate != null) CardYellow else NavySurface,
                    border = if (activeExactDate != null) null else BorderStroke(1.dp, NavyBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = "Filter by date",
                            tint = if (activeExactDate != null) CardInk else CardYellow
                        )
                    }
                }
            }
        }

        // Branch Filter Chips
        item {
            val activeBranch = if (selectedSegment == 0) salesFilter.branchCodeFilter else invFilter.branchCodeFilter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val branchChoices: List<Pair<String?, String>> = listOf(null to "All Branches") +
                    uiState.branches.map { it.code to "${it.code} ${it.shortName}" }
                branchChoices.forEach { (code, label) ->
                    val selected = activeBranch == code
                    Surface(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (selectedSegment == 0) onBranchFilterChanged(code)
                                else onInvBranchFilterChanged(code)
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CardLime else NavySurface,
                        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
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
            }
        }

        // Month Filter Chips
        item {
            val activeMonth = if (selectedSegment == 0) salesFilter.yearMonthFilter else invFilter.yearMonthFilter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val monthChoices: List<Pair<String?, String>> = listOf(null to "All Months") +
                    uiState.availableYearMonths.map { it to Formatters.formatMonthYear(it) }
                monthChoices.forEach { (ym, label) ->
                    val selected = activeMonth == ym
                    Surface(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (selectedSegment == 0) onMonthFilterChanged(ym)
                                else onInvMonthFilterChanged(ym)
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CardYellow else NavySurface,
                        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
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
        }

        if (selectedSegment == 0) {
            // SALES HISTORY SUMMARY & LIST
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = NavySurface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${uiState.filteredHistoryReports.size} report${if (uiState.filteredHistoryReports.size == 1) "" else "s"} • $filteredTotalQty PCS",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            if (salesFilter.exactDateIsoFilter != null) {
                                Text(
                                    text = "Date: ${Formatters.formatDisplayDate(salesFilter.exactDateIsoFilter)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CardYellow
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = Formatters.formatPeso(filteredTotalSales),
                                style = MaterialTheme.typography.titleMedium,
                                color = CardLime
                            )
                            if (salesFilter.searchQuery.isNotEmpty() ||
                                salesFilter.branchCodeFilter != null ||
                                salesFilter.yearMonthFilter != null ||
                                salesFilter.exactDateIsoFilter != null
                            ) {
                                Spacer(modifier = Modifier.width(8.dp))
                                TextButton(onClick = onClearFilters) {
                                    Text("Reset", color = CardPink)
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.filteredHistoryReports.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.History,
                        title = if (uiState.allReports.isEmpty()) {
                            "No Sales History Yet"
                        } else {
                            "No Matching Sales Reports"
                        },
                        subtitle = if (uiState.allReports.isEmpty()) {
                            "Saved daily sales reports will appear here with full search, filtering, PDF export, and edit/delete controls."
                        } else {
                            "Try adjusting your search query, branch filter, or month filter."
                        },
                        actionLabel = if (uiState.allReports.isEmpty()) "Create Report" else "Clear Filters",
                        onActionClick = if (uiState.allReports.isEmpty()) onAddNewReport else onClearFilters
                    )
                }
            } else {
                items(
                    items = uiState.filteredHistoryReports,
                    key = { "sale_${it.report.id}" }
                ) { entry ->
                    val branch = uiState.branchesByCode[entry.report.branchCode]
                        ?: BranchCatalog.defaultByCode(entry.report.branchCode)
                    val mtd = uiState.dashboard.mtdByReportId[entry.report.id]
                        ?: entry.report.totalAmountCentavos
                    ReportSummaryListCard(
                        reportWithItems = entry,
                        branch = branch,
                        mtdCentavos = mtd,
                        onViewClick = { onViewReport(entry) },
                        onEditClick = { onEditReport(entry) },
                        onDeleteClick = { onDeleteReport(entry) }
                    )
                }
            }
        } else {
            // INVENTORY HISTORY SUMMARY & LIST
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = NavySurface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${uiState.filteredInventoryHistory.size} inventory record${if (uiState.filteredInventoryHistory.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            if (invFilter.exactDateIsoFilter != null) {
                                Text(
                                    text = "Date: ${Formatters.formatDisplayDate(invFilter.exactDateIsoFilter)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CardYellow
                                )
                            }
                        }

                        if (invFilter.searchQuery.isNotEmpty() ||
                            invFilter.branchCodeFilter != null ||
                            invFilter.yearMonthFilter != null ||
                            invFilter.exactDateIsoFilter != null
                        ) {
                            TextButton(onClick = onClearInvFilters) {
                                Text("Reset", color = CardPink)
                            }
                        }
                    }
                }
            }

            if (uiState.filteredInventoryHistory.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Inventory2,
                        title = if (uiState.allInventoryRecordsResolved.isEmpty()) {
                            "No Inventory History Yet"
                        } else {
                            "No Matching Inventory Records"
                        },
                        subtitle = if (uiState.allInventoryRecordsResolved.isEmpty()) {
                            "Every inventory count saved for 2249 or 2381 is preserved here as an immutable history trail."
                        } else {
                            "Try adjusting your search or branch/date filters."
                        },
                        actionLabel = if (uiState.allInventoryRecordsResolved.isEmpty()) "Record Inventory" else "Clear Filters",
                        onActionClick = if (uiState.allInventoryRecordsResolved.isEmpty()) onNavigateInventory else onClearInvFilters
                    )
                }
            } else {
                items(
                    items = uiState.filteredInventoryHistory,
                    key = { "inv_${it.id}" }
                ) { rec ->
                    val branch = uiState.branchesByCode[rec.branchCode]
                        ?: BranchCatalog.defaultByCode(rec.branchCode)
                    InventoryHistoryCard(
                        record = rec,
                        branch = branch,
                        onEdit = { onEditInventory(rec) },
                        onDelete = { onDeleteInventory(rec) }
                    )
                }
            }
        }
    }
}

@Composable
private fun InventoryHistoryCard(
    record: InventoryRecordEntity,
    branch: BranchEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = if (branch.code == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = NavySurface
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = branch.code,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = accent
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.productCode,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                if (record.itemDescription.isNotBlank()) {
                    Text(
                        text = record.itemDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${Formatters.formatDisplayDate(record.recordedDate)} • ${branch.shortName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = "Past: ${record.pastInventory}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Actual: ${record.newInventory}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (record.newInventory < 0) NegativeCoral else accent
                    )
                    Text(
                        text = "• Sold: ${record.soldPcs} pcs",
                        style = MaterialTheme.typography.labelSmall,
                        color = CardPink
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit inventory record",
                        tint = CardYellow,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete inventory record",
                        tint = NegativeCoral,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
