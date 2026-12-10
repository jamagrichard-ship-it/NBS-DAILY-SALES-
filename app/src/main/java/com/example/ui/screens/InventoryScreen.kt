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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.InventoryRecordEntity
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.SupplierCatalog
import com.example.ui.InventoryExportFormat
import com.example.ui.InventoryTableRow
import com.example.ui.MainUiState
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MandatorySupplierSelector
import com.example.ui.theme.CardInk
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
fun InventoryScreen(
    uiState: MainUiState,
    onSelectBranch: (String) -> Unit,
    onSelectDate: (String) -> Unit,
    onItemCodeChanged: (String) -> Unit,
    onBarcodeScanned: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onAddSupplierClick: () -> Unit,
    onPastInventoryChanged: (String) -> Unit,
    onNewInventoryChanged: (String) -> Unit,
    onSoldPcsChanged: (String) -> Unit,
    onSaveInventoryEntry: () -> Unit,
    onCancelEdit: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onCategoryFilterChanged: (String?) -> Unit,
    onStartNewCountForRow: (InventoryTableRow) -> Unit,
    onEditRecord: (InventoryRecordEntity) -> Unit,
    onDeleteRecord: (InventoryRecordEntity) -> Unit,
    onExportInventory: (InventoryExportFormat, Boolean) -> Unit,
    eomCallbacks: EomCallbacks,
    deliveryCallbacks: DeliveryCallbacks,
    onDeliveryBarcodeScanned: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = uiState.inventoryDraft
    val branchAccent = if (draft.selectedBranchCode == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow
    var subMode by remember { mutableStateOf(InventorySubMode.STOCK) }
    var activeDatePickerTarget by remember { mutableStateOf<String?>(null) } // "STOCK", "EOM", "DELIVERY"
    var barcodeScannerTarget by remember { mutableStateOf<String?>(null) } // "STOCK", "DELIVERY"
    var shareMode by remember { mutableStateOf(false) }

    val itemCodeFocusRequester = remember { FocusRequester() }
    val newInventoryFocusRequester = remember { FocusRequester() }

    if (barcodeScannerTarget != null) {
        val target = barcodeScannerTarget
        BarcodeScannerDialog(
            onBarcodeScanned = { scanned ->
                barcodeScannerTarget = null
                if (target == "DELIVERY") {
                    onDeliveryBarcodeScanned(scanned)
                } else {
                    onBarcodeScanned(scanned)
                    runCatching { newInventoryFocusRequester.requestFocus() }
                }
            },
            onManualEntryRequested = {
                barcodeScannerTarget = null
                if (target == "STOCK") {
                    runCatching { itemCodeFocusRequester.requestFocus() }
                }
            },
            onDismiss = { barcodeScannerTarget = null }
        )
    }

    if (activeDatePickerTarget != null) {
        val target = activeDatePickerTarget
        val initialIso = when (target) {
            "EOM" -> uiState.eomDraft.eomDateIso
            "DELIVERY" -> uiState.deliveryDraft.deliveryDateIso
            else -> draft.recordedDateIso
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.isoManilaToUtcPickerMillis(initialIso)
        )
        DatePickerDialog(
            onDismissRequest = { activeDatePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val iso = Formatters.dateToIsoManila(millis)
                            when (target) {
                                "EOM" -> eomCallbacks.onSelectDate(iso)
                                "DELIVERY" -> deliveryCallbacks.onSelectDate(iso)
                                else -> onSelectDate(iso)
                            }
                        }
                        activeDatePickerTarget = null
                    }
                ) {
                    Text("Confirm", color = CardLime)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePickerTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("inventory_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Sub-Mode Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (subMode) {
                                InventorySubMode.STOCK -> "Inventory Sheet"
                                InventorySubMode.EOM -> "EOM Inventory"
                                InventorySubMode.DELIVERY -> "Delivery (DR)"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = when (subMode) {
                                InventorySubMode.STOCK -> "Scan barcode, track stock, and auto-deduct daily sales"
                                InventorySubMode.EOM -> "Blanko count sheet & Pass Inventory Qty report"
                                InventorySubMode.DELIVERY -> "Record incoming deliveries & stock transfers by DR No."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    if (subMode == InventorySubMode.STOCK) {
                        Surface(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeDatePickerTarget = "STOCK" }
                                .testTag("inventory_date_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = NavySurface,
                            border = BorderStroke(1.dp, NavyBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = "Select inventory date",
                                    tint = CardYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = Formatters.formatShortDate(draft.recordedDateIso),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                // 3-Mode Sub-navigation: Stock Sheet | End-of-Month | Delivery (DR)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InventorySubMode.entries.forEach { mode ->
                        val selected = subMode == mode
                        val accent = when (mode) {
                            InventorySubMode.STOCK -> CardLime
                            InventorySubMode.EOM -> CardYellow
                            InventorySubMode.DELIVERY -> CardMint
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { subMode = mode }
                                .testTag("inv_mode_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accent else NavySurface,
                            border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) CardInk else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (subMode == InventorySubMode.EOM) {
            eomSectionItems(
                uiState = uiState,
                callbacks = eomCallbacks,
                shareMode = shareMode,
                onToggleShareMode = { shareMode = !shareMode },
                onOpenEomDatePicker = { activeDatePickerTarget = "EOM" }
            )
            return@LazyColumn
        }

        if (subMode == InventorySubMode.DELIVERY) {
            deliverySectionItems(
                uiState = uiState,
                callbacks = deliveryCallbacks,
                shareMode = shareMode,
                onToggleShareMode = { shareMode = !shareMode },
                onOpenDeliveryDatePicker = { activeDatePickerTarget = "DELIVERY" },
                onOpenBarcodeScanner = { barcodeScannerTarget = "DELIVERY" }
            )
            return@LazyColumn
        }

        // Branch Selector (Strict Branch Isolation)
        item {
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
                            .testTag("inventory_branch_${branch.code}"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) accent else NavySurface,
                        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                        contentDescription = "Selected branch",
                                        tint = CardInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = branch.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) CardInk else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Prominent SCAN BARCODE Button
        item {
            Button(
                onClick = { barcodeScannerTarget = "STOCK" },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("scan_barcode_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CardYellow,
                    contentColor = CardInk
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "SCAN BARCODE",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Manual / Scanned Item Entry Card (NO unsolicited suggestions)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = NavySurface,
                border = BorderStroke(1.dp, if (draft.isEditingRecord) CardYellow else NavyBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (draft.isEditingRecord) "Edit Inventory Record" else "Add / Save Inventory Item",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (draft.isEditingRecord) {
                            TextButton(onClick = onCancelEdit) {
                                Text("Cancel Edit", color = CardPink)
                            }
                        }
                    }

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = branchAccent,
                        unfocusedBorderColor = NavyBorder,
                        focusedLabelColor = branchAccent,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = branchAccent
                    )

                    OutlinedTextField(
                        value = draft.itemCodeInput,
                        onValueChange = onItemCodeChanged,
                        label = { Text("Item Code / Barcode") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Next
                        ),
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(itemCodeFocusRequester)
                            .testTag("inventory_item_code_input")
                    )

                    // Exact-match recognition ONLY (never unsolicited suggestions)
                    if (draft.recognizedProduct != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = PositiveGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Recognized saved item" +
                                    if (draft.recognizedProduct.description.isNotBlank()) {
                                        ": ${draft.recognizedProduct.description}"
                                    } else {
                                        ""
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = PositiveGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draft.itemDescriptionInput,
                        onValueChange = onDescriptionChanged,
                        label = { Text("Item Description (Optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inventory_description_input")
                    )

                    MandatorySupplierSelector(
                        suppliers = uiState.suppliers,
                        selectedSupplier = draft.supplierCategoryInput,
                        onSelectSupplier = onCategorySelected,
                        onAddSupplierClick = onAddSupplierClick,
                        testTagPrefix = "inventory_category"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.pastInventoryInput,
                            onValueChange = onPastInventoryChanged,
                            label = { Text("Past Quantity") },
                            supportingText = {
                                Text(
                                    text = if (draft.autoRetrievedPastInventory != null) {
                                        "From last Qty Actual"
                                    } else {
                                        "Baseline qty (±)"
                                    },
                                    color = if (draft.autoRetrievedPastInventory != null) PositiveGreen else TextMuted,
                                    fontSize = 10.sp
                                )
                            },
                            trailingIcon = {
                                TextButton(
                                    onClick = {
                                        val toggled = if (draft.pastInventoryInput.startsWith("-")) {
                                            draft.pastInventoryInput.removePrefix("-")
                                        } else if (draft.pastInventoryInput.isEmpty()) {
                                            "-"
                                        } else {
                                            "-${draft.pastInventoryInput}"
                                        }
                                        onPastInventoryChanged(toggled)
                                    }
                                ) {
                                    Text("±", fontWeight = FontWeight.Bold, color = CardYellow)
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            colors = fieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("inventory_past_input")
                        )

                        OutlinedTextField(
                            value = draft.newInventoryInput,
                            onValueChange = onNewInventoryChanged,
                            label = { Text("Qty Actual") },
                            supportingText = {
                                Text(
                                    text = "Actual count (±)",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            },
                            trailingIcon = {
                                TextButton(
                                    onClick = {
                                        val toggled = if (draft.newInventoryInput.startsWith("-")) {
                                            draft.newInventoryInput.removePrefix("-")
                                        } else if (draft.newInventoryInput.isEmpty()) {
                                            "-"
                                        } else {
                                            "-${draft.newInventoryInput}"
                                        }
                                        onNewInventoryChanged(toggled)
                                    }
                                ) {
                                    Text("±", fontWeight = FontWeight.Bold, color = CardYellow)
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            colors = fieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(newInventoryFocusRequester)
                                .testTag("inventory_new_input")
                        )
                    }

                    OutlinedTextField(
                        value = draft.soldPcsInput,
                        onValueChange = onSoldPcsChanged,
                        label = { Text("Sold Pcs (auto: Past − Actual, or enter directly)") },
                        supportingText = {
                            Text(
                                text = "After saving, Qty Actual becomes the next Past Quantity",
                                color = PositiveGreen,
                                fontSize = 11.sp
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inventory_sold_input")
                    )

                    if (draft.validationError != null) {
                        Text(
                            text = draft.validationError,
                            style = MaterialTheme.typography.bodySmall,
                            color = NegativeCoral
                        )
                    }

                    Button(
                        onClick = onSaveInventoryEntry,
                        enabled = !draft.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_inventory_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = branchAccent,
                            contentColor = CardInk
                        )
                    ) {
                        Icon(
                            imageVector = if (draft.isEditingRecord) Icons.Outlined.Save else Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (draft.isEditingRecord) {
                                "SAVE INVENTORY UPDATE"
                            } else {
                                "ADD ITEM & SAVE INVENTORY"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Export Inventory Sheet Strip (Export PDF / Export Excel / CSV)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = NavySurface
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Export Branch ${draft.selectedBranchCode} Sheet",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportFormatPill(
                            label = "Export PDF",
                            icon = Icons.Outlined.PictureAsPdf,
                            accent = CardPink,
                            onClick = { onExportInventory(InventoryExportFormat.PDF, shareMode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_inventory_pdf")
                        )
                        ExportFormatPill(
                            label = "Export Excel",
                            icon = Icons.Outlined.TableView,
                            accent = CardLime,
                            onClick = { onExportInventory(InventoryExportFormat.XLSX, shareMode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_inventory_xlsx")
                        )
                        ExportFormatPill(
                            label = "CSV",
                            icon = Icons.Outlined.TableChart,
                            accent = CardYellow,
                            onClick = { onExportInventory(InventoryExportFormat.CSV, shareMode) },
                            modifier = Modifier
                                .weight(0.75f)
                                .testTag("export_inventory_csv")
                        )
                    }
                }
            }
        }

        // Inventory Table Search
        item {
            OutlinedTextField(
                value = uiState.inventorySearchQuery,
                onValueChange = onSearchChanged,
                placeholder = { Text("Search item code or description") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                },
                trailingIcon = {
                    if (uiState.inventorySearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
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
                    focusedBorderColor = branchAccent,
                    unfocusedBorderColor = NavyBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = branchAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inventory_search_input")
            )
        }

        // Supplier Category Filter Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val choices: List<Pair<String?, String>> = listOf(null to "All Suppliers") +
                    uiState.suppliers.map { it.name to it.name }
                choices.forEach { (cat, label) ->
                    val selected = uiState.inventoryCategoryFilter == cat
                    val accent = when (cat) {
                        SupplierCatalog.SOHO_CONSOLIDATED_CORP -> CardMint
                        SupplierCatalog.ACCUPOINT_SYSTEM_INC -> CardPink
                        else -> branchAccent
                    }
                    Surface(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onCategoryFilterChanged(cat) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent else NavySurface,
                        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) CardInk else TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Inventory Table Header: | ITEM CODE | DESCRIPTION | PAST | ACTUAL | SOLD |
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                color = NavySurfaceElevated
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ITEM CODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = branchAccent,
                        modifier = Modifier.weight(1.0f)
                    )
                    Text(
                        text = "DESCRIPTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1.1f)
                    )
                    Text(
                        text = "PAST",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.weight(0.55f)
                    )
                    Text(
                        text = "ACTUAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = branchAccent,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.weight(0.6f)
                    )
                    Text(
                        text = "SOLD",
                        style = MaterialTheme.typography.labelSmall,
                        color = CardPink,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }
        }

        if (uiState.activeBranchInventoryTable.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Inventory2,
                    title = "No Items in Branch ${draft.selectedBranchCode} Sheet",
                    subtitle = "Tap SCAN BARCODE or enter an Item Code and Qty Actual / Sold Pcs above. Only items you scan or enter appear here."
                )
            }
        } else {
            items(
                items = uiState.activeBranchInventoryTable,
                key = { "${it.latestRecord.branchCode}_${it.itemCode}" }
            ) { row ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = NavySurface
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.itemCode,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.0f)
                            )
                            Text(
                                text = row.itemDescription.ifBlank { "—" },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1.1f)
                                    .padding(horizontal = 4.dp)
                            )
                            Text(
                                text = row.pastInventory.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = TextMuted,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.55f)
                            )
                            Text(
                                text = row.newInventory.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (row.newInventory < 0) NegativeCoral else branchAccent,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.6f)
                            )
                            Text(
                                text = row.soldPcs.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (row.soldPcs > 0) CardPink else TextMuted,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.55f)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = NavyBorder.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Updated ${Formatters.formatShortDate(row.latestRecord.recordedDate)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (row.supplierCategory.isNotBlank()) {
                                        val catAccent = if (row.supplierCategory == SupplierCatalog.SOHO_CONSOLIDATED_CORP) {
                                            CardMint
                                        } else {
                                            CardPink
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(catAccent.copy(alpha = 0.16f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = row.supplierCategory,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                color = catAccent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (row.newInventory < 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(NegativeCoral.copy(alpha = 0.18f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "NEGATIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = NegativeCoral
                                            )
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { onStartNewCountForRow(row) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        tint = branchAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("New Count", color = branchAccent, fontSize = 11.sp)
                                }
                                IconButton(
                                    onClick = { onEditRecord(row.latestRecord) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit record",
                                        tint = CardYellow,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRecord(row.latestRecord) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete record",
                                        tint = NegativeCoral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportFormatPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = accent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CardInk,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = CardInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
