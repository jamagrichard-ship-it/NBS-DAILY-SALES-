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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DeliveryRecordEntity
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.SupplierCatalog
import com.example.ui.EomDisplayRow
import com.example.ui.MainUiState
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

enum class InventorySubMode(val label: String) {
    STOCK("Stock Sheet"),
    EOM("End-of-Month"),
    DELIVERY("Delivery (DR)")
}

data class EomCallbacks(
    val onSelectBranch: (String) -> Unit,
    val onSelectMonth: (String) -> Unit,
    val onSelectDate: (String) -> Unit,
    val onSelectSupplierFilter: (String?) -> Unit,
    val onActualCountChanged: (String, String) -> Unit,
    val onSoldPcsChanged: (String, String) -> Unit,
    val onPrefillFromPast: () -> Unit,
    val onExportBlankoPdf: (shareDirectly: Boolean) -> Unit,
    val onSaveAndExportPassPdf: (shareDirectly: Boolean, alsoExportPdf: Boolean) -> Unit
)

data class DeliveryCallbacks(
    val onSelectBranch: (String) -> Unit,
    val onSelectDate: (String) -> Unit,
    val onSelectType: (String) -> Unit,
    val onDrNumberChanged: (String) -> Unit,
    val onProductCodeChanged: (String) -> Unit,
    val onDescriptionChanged: (String) -> Unit,
    val onSupplierSelected: (String) -> Unit,
    val onAddSupplierClick: () -> Unit,
    val onQuantityChanged: (String) -> Unit,
    val onNotesChanged: (String) -> Unit,
    val onSaveDelivery: () -> Unit,
    val onFilterBranchChanged: (String?) -> Unit,
    val onSearchQueryChanged: (String) -> Unit,
    val onDeleteDelivery: (DeliveryRecordEntity) -> Unit,
    val onExportDeliveryPdf: (shareDirectly: Boolean) -> Unit
)

fun LazyListScope.eomSectionItems(
    uiState: MainUiState,
    callbacks: EomCallbacks,
    shareMode: Boolean,
    onToggleShareMode: () -> Unit,
    onOpenEomDatePicker: () -> Unit
) {
    val eom = uiState.eomDraft
    val branchAccent = if (eom.selectedBranchCode == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow

    // Branch + EOM Date Header Card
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
                            text = "End-of-Month (EOM) Inventory",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Blanko physical sheet & Pass Inventory Qty",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenEomDatePicker)
                            .testTag("eom_date_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = NavySurfaceElevated,
                        border = BorderStroke(1.dp, NavyBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = "Pick EOM date",
                                tint = CardYellow,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = Formatters.formatShortDate(eom.eomDateIso),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // Branch chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.branches.forEach { branch ->
                        val selected = branch.code == eom.selectedBranchCode
                        val accent = if (branch.code == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { callbacks.onSelectBranch(branch.code) }
                                .testTag("eom_branch_${branch.code}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accent else NavySurfaceElevated,
                            border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${branch.code} ${branch.shortName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) CardInk else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }
                }

                // EOM Period Month chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.availableYearMonths.forEach { ym ->
                        val selected = ym == eom.selectedYearMonth
                        Surface(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { callbacks.onSelectMonth(ym) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CardYellow else NavySurfaceElevated,
                            border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = Formatters.formatShortMonth(ym),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) CardInk else TextSecondary
                                )
                            }
                        }
                    }
                }

                // Supplier Filter Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val options: List<Pair<String?, String>> = listOf(null to "All Suppliers") +
                        uiState.suppliers.map { it.name to it.name }
                    options.forEach { (sup, label) ->
                        val selected = eom.supplierFilter == sup
                        val accent = when (sup) {
                            SupplierCatalog.SOHO_CONSOLIDATED_CORP -> CardMint
                            SupplierCatalog.ACCUPOINT_SYSTEM_INC -> CardPink
                            else -> branchAccent
                        }
                        Surface(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { callbacks.onSelectSupplierFilter(sup) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accent else NavySurfaceElevated,
                            border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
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
        }
    }

    // EOM Report Actions Card: Blanko PDF & Pass Inventory Qty PDF
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = NavySurface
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
                    Text(
                        text = "EOM Report Generation",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleShareMode),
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
                    Button(
                        onClick = { callbacks.onExportBlankoPdf(shareMode) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_eom_blanko_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CardYellow,
                            contentColor = CardInk
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Blanko PDF", fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = { callbacks.onSaveAndExportPassPdf(shareMode, true) },
                        enabled = !eom.isSaving,
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp)
                            .testTag("export_eom_pass_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CardMint,
                            contentColor = CardInk
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pass Inv Qty PDF", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = callbacks.onPrefillFromPast,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NavyBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoFixHigh,
                            contentDescription = null,
                            tint = CardLime,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy Past Qty", color = TextPrimary, fontSize = 12.sp, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { callbacks.onSaveAndExportPassPdf(false, false) },
                        enabled = !eom.isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("save_eom_snapshot_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CardLime.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Save,
                            contentDescription = null,
                            tint = CardLime,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save EOM Counts", color = CardLime, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    if (uiState.eomDisplayRows.isEmpty()) {
        item {
            EmptyStateCard(
                icon = Icons.Outlined.Description,
                title = "No Items for EOM Count",
                subtitle = "Add or scan products in Inventory or Masterlist first so they appear in your Blanko and Pass Inventory Qty EOM sheets."
            )
        }
    } else {
        items(
            items = uiState.eomDisplayRows,
            key = { "eom_${eom.selectedBranchCode}_${it.productCode}" }
        ) { row ->
            val currentActual = eom.actualCountsByCode[row.productCode]
                ?: row.savedActualQty?.toString()
                ?: ""
            val currentSold = eom.soldPcsByCode[row.productCode]
                ?: row.savedSoldPcs?.toString()
                ?: ""
            EomCountRowCard(
                row = row,
                actualInput = currentActual,
                soldInput = currentSold,
                onActualChanged = { callbacks.onActualCountChanged(row.productCode, it) },
                onSoldChanged = { callbacks.onSoldPcsChanged(row.productCode, it) }
            )
        }
    }
}

@Composable
private fun EomCountRowCard(
    row: EomDisplayRow,
    actualInput: String,
    soldInput: String,
    onActualChanged: (String) -> Unit,
    onSoldChanged: (String) -> Unit
) {
    val parsedActual = actualInput.trim().toIntOrNull()
    val parsedSold = soldInput.trim().toIntOrNull()
    val effectiveActual = parsedActual ?: parsedSold?.let { row.pastQty - it } ?: row.savedActualQty ?: row.pastQty
    val effectiveSold = parsedSold ?: maxOf(0, row.pastQty - effectiveActual)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = NavySurface
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.productCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = CardLime
                    )
                    if (row.itemDescription.isNotBlank()) {
                        Text(
                            text = row.itemDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (row.supplierCategory.isNotBlank()) {
                        Text(
                            text = row.supplierCategory,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.supplierCategory == SupplierCatalog.SOHO_CONSOLIDATED_CORP) CardMint else CardPink,
                            maxLines = 1
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Past Qty: ${row.pastQty}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (row.pastQty < 0) NegativeCoral else TextPrimary
                    )
                    Text(
                        text = "Sold: $effectiveSold pcs",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = when {
                            effectiveActual < 0 -> NegativeCoral
                            effectiveSold > 0 -> CardPink
                            else -> TextMuted
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = actualInput,
                    onValueChange = onActualChanged,
                    label = { Text("Qty Actual") },
                    placeholder = { Text("${row.pastQty}", color = TextMuted) },
                    singleLine = true,
                    trailingIcon = {
                        TextButton(
                            onClick = {
                                val toggled = if (actualInput.startsWith("-")) {
                                    actualInput.removePrefix("-")
                                } else if (actualInput.isEmpty()) {
                                    "-"
                                } else {
                                    "-$actualInput"
                                }
                                onActualChanged(toggled)
                            }
                        ) {
                            Text("±", fontWeight = FontWeight.Bold, color = CardYellow)
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CardMint,
                        unfocusedBorderColor = NavyBorder,
                        focusedLabelColor = CardMint,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("eom_actual_${row.productCode}")
                )

                OutlinedTextField(
                    value = soldInput,
                    onValueChange = onSoldChanged,
                    label = { Text("Sold Pcs") },
                    placeholder = { Text("0", color = TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CardPink,
                        unfocusedBorderColor = NavyBorder,
                        focusedLabelColor = CardPink,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("eom_sold_${row.productCode}")
                )
            }
        }
    }
}

fun LazyListScope.deliverySectionItems(
    uiState: MainUiState,
    callbacks: DeliveryCallbacks,
    shareMode: Boolean,
    onToggleShareMode: () -> Unit,
    onOpenDeliveryDatePicker: () -> Unit,
    onOpenBarcodeScanner: () -> Unit
) {
    val d = uiState.deliveryDraft
    val branchAccent = if (d.selectedBranchCode == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow

    // Entry Card for Delivery (DR No.)
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, NavyBorder)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Record Delivery (DR No.)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Incoming / Transfer stock immediately updates branch qty",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenDeliveryDatePicker)
                            .testTag("delivery_date_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = NavySurfaceElevated,
                        border = BorderStroke(1.dp, NavyBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = "Select delivery date",
                                tint = CardYellow,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = Formatters.formatShortDate(d.deliveryDateIso),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // Target Branch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.branches.forEach { branch ->
                        val selected = branch.code == d.selectedBranchCode
                        val accent = if (branch.code == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { callbacks.onSelectBranch(branch.code) }
                                .testTag("delivery_branch_${branch.code}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accent else NavySurfaceElevated,
                            border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${branch.code} ${branch.shortName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) CardInk else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Delivery Type toggle (INCOMING / TRANSFER)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("INCOMING" to "Incoming Delivery", "TRANSFER" to "Stock Transfer").forEach { (typeKey, label) ->
                        val selected = d.deliveryType == typeKey
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { callbacks.onSelectType(typeKey) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CardMint else NavySurfaceElevated,
                            border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) CardInk else TextSecondary
                                )
                            }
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
                    value = d.drNumberInput,
                    onValueChange = callbacks.onDrNumberChanged,
                    label = { Text("DR No. (e.g. DR-2026-0041)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Next
                    ),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delivery_dr_number_input")
                )

                OutlinedTextField(
                    value = d.productCodeInput,
                    onValueChange = callbacks.onProductCodeChanged,
                    label = { Text("Item Code / SKU") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = onOpenBarcodeScanner) {
                            Icon(
                                imageVector = Icons.Outlined.QrCodeScanner,
                                contentDescription = "Scan barcode for delivery",
                                tint = CardYellow
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Next
                    ),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delivery_product_code_input")
                )

                OutlinedTextField(
                    value = d.itemDescriptionInput,
                    onValueChange = callbacks.onDescriptionChanged,
                    label = { Text("Item Description (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delivery_description_input")
                )

                MandatorySupplierSelector(
                    suppliers = uiState.suppliers,
                    selectedSupplier = d.supplierCategoryInput,
                    onSelectSupplier = callbacks.onSupplierSelected,
                    onAddSupplierClick = callbacks.onAddSupplierClick,
                    testTagPrefix = "delivery_supplier"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = d.quantityInput,
                        onValueChange = callbacks.onQuantityChanged,
                        label = { Text("Delivered Qty") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("delivery_quantity_input")
                    )

                    OutlinedTextField(
                        value = d.notesInput,
                        onValueChange = callbacks.onNotesChanged,
                        label = { Text("Notes (Optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("delivery_notes_input")
                    )
                }

                if (d.validationError != null) {
                    Text(
                        text = d.validationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = NegativeCoral
                    )
                }

                Button(
                    onClick = callbacks.onSaveDelivery,
                    enabled = !d.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_delivery_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = branchAccent,
                        contentColor = CardInk
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SAVE DELIVERY (DR) & ADD STOCK", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // DR Log Header & Export + Filter Controls
    item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Delivery (DR) Log (${uiState.filteredDeliveries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleShareMode),
                        shape = RoundedCornerShape(10.dp),
                        color = NavySurfaceElevated
                    ) {
                        Text(
                            text = if (shareMode) "Share" else "Save",
                            style = MaterialTheme.typography.labelSmall,
                            color = CardYellow,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { callbacks.onExportDeliveryPdf(shareMode) }
                            .testTag("export_delivery_pdf_button"),
                        shape = RoundedCornerShape(10.dp),
                        color = CardPink
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = null,
                                tint = CardInk,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "DR PDF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CardInk
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = uiState.deliveryFilter.drSearchQuery,
                onValueChange = callbacks.onSearchQueryChanged,
                placeholder = { Text("Filter by DR No., SKU, or supplier") },
                leadingIcon = {
                    Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = TextSecondary)
                },
                trailingIcon = {
                    if (uiState.deliveryFilter.drSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { callbacks.onSearchQueryChanged("") }) {
                            Icon(imageVector = Icons.Outlined.Clear, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = branchAccent,
                    unfocusedBorderColor = NavyBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delivery_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val scopes: List<Pair<String?, String>> = listOf(null to "All Branches") +
                    uiState.branches.map { it.code to "${it.code} ${it.shortName}" }
                scopes.forEach { (code, label) ->
                    val selected = uiState.deliveryFilter.branchCodeFilter == code
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { callbacks.onFilterBranchChanged(code) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CardLime else NavySurface,
                        border = if (selected) null else BorderStroke(1.dp, NavyBorder)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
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
    }

    if (uiState.filteredDeliveries.isEmpty()) {
        item {
            EmptyStateCard(
                icon = Icons.Outlined.LocalShipping,
                title = "No Delivery (DR) Entries",
                subtitle = "Record an incoming delivery or transfer above. Delivered quantities are added directly to the branch inventory balance."
            )
        }
    } else {
        items(
            items = uiState.filteredDeliveries,
            key = { "dr_${it.id}" }
        ) { del ->
            DeliveryRecordCard(
                delivery = del,
                onDelete = { callbacks.onDeleteDelivery(del) }
            )
        }
    }
}

@Composable
private fun DeliveryRecordCard(
    delivery: DeliveryRecordEntity,
    onDelete: () -> Unit
) {
    val branchAccent = if (delivery.branchCode == BranchCatalog.BRANCH_ROBINSON_CODE) CardLime else CardYellow
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = NavySurface
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(branchAccent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = delivery.branchCode,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = branchAccent
                        )
                    }
                    Column {
                        Text(
                            text = "DR ${delivery.drNumber}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${Formatters.formatDisplayDate(delivery.deliveryDate)} • ${delivery.deliveryType}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "+${delivery.quantity} PCS",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = PositiveGreen
                    )
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete DR ${delivery.drNumber}",
                            tint = NegativeCoral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = NavyBorder.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = delivery.productCode +
                            if (delivery.itemDescription.isNotBlank()) " — ${delivery.itemDescription}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (delivery.notes.isNotBlank()) {
                        Text(
                            text = delivery.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = delivery.supplierCategory,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (delivery.supplierCategory == SupplierCatalog.SOHO_CONSOLIDATED_CORP) CardMint else CardPink,
                    maxLines = 1
                )
            }
        }
    }
}
