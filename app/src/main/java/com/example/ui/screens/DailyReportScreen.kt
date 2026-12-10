package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DailyReportWithItems
import com.example.data.local.ProductMasterEntity
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.SaleItemDraft
import com.example.domain.model.SalesSkuCatalog
import com.example.domain.model.SupplierCatalog
import com.example.ui.MainUiState
import com.example.ui.components.MandatorySupplierSelector
import com.example.ui.theme.CardInk
import com.example.ui.theme.CardInkMuted
import com.example.ui.theme.CardLime
import com.example.ui.theme.CardMint
import com.example.ui.theme.CardPink
import com.example.ui.theme.CardYellow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.NegativeCoral
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyReportScreen(
    uiState: MainUiState,
    onSelectDate: (String) -> Unit,
    onSelectBranch: (String) -> Unit,
    onProductCodeChanged: (String) -> Unit,
    onSupplierSelected: (String) -> Unit,
    onAddSupplierClick: () -> Unit,
    onQuantityChanged: (String) -> Unit,
    onUnitPriceChanged: (String) -> Unit,
    onAmountChanged: (String) -> Unit,
    onAddOrUpdateItem: () -> Unit,
    onEditItem: (SaleItemDraft) -> Unit,
    onCancelEditItem: () -> Unit,
    onDeleteItem: (String) -> Unit,
    onLoadExistingReport: (DailyReportWithItems) -> Unit,
    onResetNewReport: () -> Unit,
    onNoSoldItemToday: () -> Unit,
    onSaveReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = uiState.draft
    var showDatePicker by remember { mutableStateOf(false) }
    var isProductCodeFocused by remember { mutableStateOf(false) }
    var suppressDropdownAfterSelect by remember { mutableStateOf(false) }
    val quantityFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    val skuSuggestions = remember(draft.productCodeInput, uiState.productMasterlist) {
        SalesSkuCatalog.filterSuggestions(
            query = draft.productCodeInput,
            savedProducts = uiState.productMasterlist
        )
    }
    val showSuggestionsDropdown = isProductCodeFocused &&
        !suppressDropdownAfterSelect &&
        draft.productCodeInput.isNotBlank() &&
        skuSuggestions.isNotEmpty()

    BackHandler(enabled = showSuggestionsDropdown) {
        suppressDropdownAfterSelect = true
        focusManager.clearFocus()
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.isoManilaToUtcPickerMillis(draft.reportDateIso)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(Formatters.dateToIsoManila(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm", color = CardLime)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(showSuggestionsDropdown) {
                if (showSuggestionsDropdown) {
                    detectTapGestures {
                        suppressDropdownAfterSelect = true
                        focusManager.clearFocus()
                    }
                }
            }
            .testTag("daily_report_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (draft.isEditingReport) "Edit Sales Report" else "Daily Sales Report",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (draft.isEditingReport) {
                            "Updating saved report — no duplicate will be created"
                        } else {
                            "Record daily branch product sales in PHP (₱)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (draft.isEditingReport || draft.items.isNotEmpty()) {
                    IconButton(
                        onClick = onResetNewReport,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(NavySurface)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Start new report",
                            tint = CardYellow
                        )
                    }
                }
            }
        }

        // Report Date Selector
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showDatePicker = true }
                    .testTag("report_date_selector"),
                shape = RoundedCornerShape(20.dp),
                color = NavySurface,
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CardYellow.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = CardYellow
                            )
                        }
                        Column {
                            Text(
                                text = "REPORT DATE",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Text(
                                text = Formatters.formatDisplayDate(draft.reportDateIso),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                    }
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelLarge,
                        color = CardYellow
                    )
                }
            }
        }

        // Branch Selection (Independent Branches)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SELECT BRANCH",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    uiState.branches.forEach { branch ->
                        val selected = branch.code == draft.selectedBranchCode
                        val accent = if (branch.code == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectBranch(branch.code) }
                                .testTag("branch_select_${branch.code}"),
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) accent else NavySurface,
                            border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = branch.code,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (selected) CardInk else accent
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected",
                                            tint = CardInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = branch.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) CardInk else TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Action: No Sold Item for Today
        item {
            OutlinedButton(
                onClick = onNoSoldItemToday,
                enabled = !draft.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("no_sold_item_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CardYellow.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CardYellow.copy(alpha = 0.12f),
                    contentColor = CardYellow
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.EventBusy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "No Sold Item for Today",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Duplicate Conflict Guard Banner
        if (draft.duplicateConflict != null) {
            item {
                val existing = draft.duplicateConflict
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = CardYellow.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CardYellow)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = CardYellow
                            )
                            Text(
                                text = "Report Already Exists for This Branch & Date",
                                style = MaterialTheme.typography.titleSmall,
                                color = CardYellow
                            )
                        }
                        val summaryText = if (existing.items.isEmpty()) {
                            "No sold item report (0 PCS • ${Formatters.formatPeso(existing.report.totalAmountCentavos)})"
                        } else {
                            "${existing.items.size} items (${existing.report.totalQuantity} PCS • ${Formatters.formatPeso(existing.report.totalAmountCentavos)})"
                        }
                        Text(
                            text = "$summaryText already saved. Edit the existing report to avoid duplicates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        Button(
                            onClick = { onLoadExistingReport(existing) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CardYellow,
                                contentColor = CardInk
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("load_existing_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Load Existing Report to Edit", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Product Entry Form
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = NavySurface,
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (draft.editingItemLocalId != null) {
                                "Edit Product Line"
                            } else {
                                "Add Product Sold"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (draft.editingItemLocalId != null) {
                            TextButton(onClick = onCancelEditItem) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel", color = TextSecondary)
                            }
                        }
                    }

                    val textFieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CardLime,
                        unfocusedBorderColor = NavyBorder,
                        focusedLabelColor = CardLime,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = CardLime
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = draft.productCodeInput,
                            onValueChange = { rawValue ->
                                suppressDropdownAfterSelect = false
                                onProductCodeChanged(rawValue.uppercase())
                            },
                            label = { Text("Item Unit / Product Code (e.g. K3511-BK)") },
                            singleLine = true,
                            trailingIcon = {
                                if (draft.productCodeInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            suppressDropdownAfterSelect = false
                                            onProductCodeChanged("")
                                        },
                                        modifier = Modifier.testTag("clear_product_code_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Clear item code",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Next
                            ),
                            colors = textFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focusState ->
                                    isProductCodeFocused = focusState.isFocused
                                    if (!focusState.isFocused) {
                                        suppressDropdownAfterSelect = false
                                    }
                                }
                                .testTag("product_code_input")
                        )

                        AnimatedVisibility(visible = showSuggestionsDropdown) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sku_suggestions_dropdown"),
                                shape = RoundedCornerShape(16.dp),
                                color = NavySurfaceElevated,
                                border = BorderStroke(1.dp, CardLime.copy(alpha = 0.55f)),
                                shadowElevation = 10.dp,
                                tonalElevation = 6.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 240.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    skuSuggestions.forEachIndexed { index, suggestion ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    suppressDropdownAfterSelect = true
                                                    onProductCodeChanged(suggestion.code)
                                                    quantityFocusRequester.requestFocus()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                                .testTag("sku_suggestion_${suggestion.code}"),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = suggestion.code,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = CardLime,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (suggestion.description.isNotBlank()) {
                                                    Text(
                                                        text = suggestion.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            val badgeLabel = when {
                                                suggestion.supplierCategory == SupplierCatalog.SOHO_CONSOLIDATED_CORP -> "SOHO"
                                                suggestion.supplierCategory == SupplierCatalog.ACCUPOINT_SYSTEM_INC -> "ACCUPOINT"
                                                suggestion.isFromSavedMasterlist -> "SAVED"
                                                else -> "MASTER"
                                            }
                                            val badgeColor = when {
                                                suggestion.isFromSavedMasterlist -> PositiveGreen
                                                else -> CardYellow
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = badgeColor.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = badgeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        if (index < skuSuggestions.lastIndex) {
                                            HorizontalDivider(color = NavyBorder.copy(alpha = 0.6f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val trimmedCode = draft.productCodeInput.trim().uppercase()
                    val matchedMaster = if (trimmedCode.isNotEmpty()) {
                        uiState.productsByCode[trimmedCode]
                    } else {
                        null
                    }

                    if (matchedMaster != null) {
                        val details = listOfNotNull(
                            matchedMaster.description.takeIf { it.isNotBlank() },
                            matchedMaster.supplierCategory.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = PositiveGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Recognized saved item" +
                                    if (details.isNotBlank()) ": $details" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = PositiveGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (draft.recognizedLastUnitPriceCentavos != null) {
                        val lastPrice = Formatters.formatPeso(draft.recognizedLastUnitPriceCentavos)
                        val avgPrice = Formatters.formatPeso(
                            draft.recognizedAvgUnitPriceCentavos ?: draft.recognizedLastUnitPriceCentavos
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PositiveGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, PositiveGreen.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recognized_unit_price_banner")
                        ) {
                            Text(
                                text = "Recognized Unit Price: $lastPrice / pc (History Avg: $avgPrice / pc)",
                                style = MaterialTheme.typography.labelSmall,
                                color = PositiveGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    val branchStock = if (trimmedCode.isNotEmpty()) {
                        uiState.latestStockByBranchAndCode[draft.selectedBranchCode to trimmedCode]
                    } else {
                        null
                    }
                    if (trimmedCode.isNotEmpty() && (branchStock != null || draft.quantityInput.isNotBlank())) {
                        val pastQty = branchStock ?: 0
                        val enteredSold = draft.quantityInput.trim().toIntOrNull() ?: 0
                        val qtyActualAfter = pastQty - enteredSold
                        val pillColor = if (qtyActualAfter < 0) NegativeCoral else CardMint
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = pillColor.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_stock_preview_banner")
                        ) {
                            Text(
                                text = "Stock Preview (${draft.selectedBranchCode}): Past Qty $pastQty → Qty Actual $qtyActualAfter (Sold: $enteredSold pcs)",
                                style = MaterialTheme.typography.labelSmall,
                                color = pillColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    MandatorySupplierSelector(
                        suppliers = uiState.suppliers,
                        selectedSupplier = draft.supplierCategoryInput,
                        onSelectSupplier = onSupplierSelected,
                        onAddSupplierClick = onAddSupplierClick,
                        testTagPrefix = "daily_supplier"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.quantityInput,
                            onValueChange = onQuantityChanged,
                            label = { Text("Qty (PCS)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            colors = textFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(quantityFocusRequester)
                                .testTag("quantity_input")
                        )

                        OutlinedTextField(
                            value = draft.unitPriceInput,
                            onValueChange = onUnitPriceChanged,
                            label = { Text("Unit Price (₱)") },
                            singleLine = true,
                            prefix = { Text("₱", color = TextSecondary) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            colors = textFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("unit_price_input")
                        )
                    }

                    OutlinedTextField(
                        value = draft.amountInput,
                        onValueChange = onAmountChanged,
                        label = { Text("Total Sold Amount (₱)") },
                        supportingText = {
                            if (draft.unitPriceInput.isNotBlank() && !draft.amountManuallyEdited) {
                                Text(
                                    text = "Auto-calculated from Qty × Unit Price (or enter total to override)",
                                    color = PositiveGreen,
                                    fontSize = 11.sp
                                )
                            } else {
                                Text(
                                    text = "Entering Qty & Total automatically learns Unit Price (Total ÷ Qty)",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        },
                        singleLine = true,
                        prefix = { Text("₱", color = TextSecondary) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        colors = textFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("amount_input")
                    )

                    if (draft.itemValidationError != null) {
                        Text(
                            text = draft.itemValidationError,
                            style = MaterialTheme.typography.bodySmall,
                            color = NegativeCoral
                        )
                    }

                    Button(
                        onClick = onAddOrUpdateItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_product_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (draft.editingItemLocalId != null) CardYellow else CardLime,
                            contentColor = CardInk
                        )
                    ) {
                        Icon(
                            imageVector = if (draft.editingItemLocalId != null) Icons.Outlined.Check else Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (draft.editingItemLocalId != null) "Update Product Row" else "Add Product to Report",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Items List Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Items Sold (${draft.items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                if (draft.items.isNotEmpty()) {
                    Text(
                        text = "${draft.totalQuantity} PCS TOTAL",
                        style = MaterialTheme.typography.labelLarge,
                        color = CardLime
                    )
                }
            }
        }

        if (draft.items.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = NavySurface
                ) {
                    Text(
                        text = "No products added yet. Enter a product code, quantity (PCS), and amount (₱) above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = draft.items,
                key = { it.localId }
            ) { item ->
                val isEditingRow = item.localId == draft.editingItemLocalId
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isEditingRow) NavySurfaceElevated else NavySurface,
                    border = if (isEditingRow) BorderStroke(1.dp, CardYellow) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.productCode,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "${item.quantity} PCS × ${Formatters.formatPeso(item.unitPriceCentavos)} = ${Formatters.formatPeso(item.amountCentavos)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CardLime
                            )
                            if (item.supplierCategory.isNotBlank()) {
                                Text(
                                    text = item.supplierCategory,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.supplierCategory == SupplierCatalog.SOHO_CONSOLIDATED_CORP) CardMint else CardPink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = { onEditItem(item) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_item_${item.productCode}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit ${item.productCode}",
                                    tint = CardYellow,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteItem(item.localId) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_item_${item.productCode}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete ${item.productCode}",
                                    tint = NegativeCoral,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Auto-Calculated Summary Totals Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = CardLime
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "REPORT SUMMARY",
                        style = MaterialTheme.typography.labelMedium,
                        color = CardInkMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "TOTAL UNOFFICIAL QUANTITY SOLD",
                            style = MaterialTheme.typography.labelSmall,
                            color = CardInkMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${draft.totalQuantity} PCS TOTAL",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CardInk
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "TOTAL UNOFFICIAL DAILY SALES",
                            style = MaterialTheme.typography.labelSmall,
                            color = CardInkMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = Formatters.formatPeso(draft.totalAmountCentavos),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CardInk
                        )
                    }
                    HorizontalDivider(color = CardInk.copy(alpha = 0.15f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "BRANCH ${draft.selectedBranchCode} MTD SALES",
                            style = MaterialTheme.typography.labelSmall,
                            color = CardInkMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = Formatters.formatPeso(uiState.draftProjectedMtdCentavos),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CardInk
                        )
                    }
                }
            }
        }

        if (draft.formValidationError != null) {
            item {
                Text(
                    text = draft.formValidationError,
                    style = MaterialTheme.typography.bodySmall,
                    color = NegativeCoral
                )
            }
        }

        // Save Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (draft.isEditingReport) {
                    OutlinedButton(
                        onClick = onResetNewReport,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NavyBorder)
                    ) {
                        Text("Cancel Edit", color = TextPrimary)
                    }
                }

                Button(
                    onClick = onSaveReport,
                    enabled = !draft.isSaving,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(54.dp)
                        .testTag("save_report_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardPink,
                        contentColor = CardInk
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Save,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (draft.isEditingReport) "Update & Generate Output" else "Save & Generate Report",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
