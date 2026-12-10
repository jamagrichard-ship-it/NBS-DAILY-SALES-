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
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ProductMasterEntity
import com.example.data.local.SupplierEntity
import com.example.domain.model.Formatters
import com.example.domain.model.SupplierCatalog
import com.example.ui.MainUiState
import com.example.ui.ProductMasterView
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FloatingMetricCard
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

@Composable
fun ProductsMasterScreen(
    uiState: MainUiState,
    onSearchChanged: (String) -> Unit,
    onCategoryFilterChanged: (String?) -> Unit,
    onAddSupplierClick: () -> Unit,
    onAddManualProduct: (code: String, description: String, supplierCategory: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onEditProduct: (originalCode: String, newCode: String, newDesc: String, supplierCategory: String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onDeleteProduct: (ProductMasterEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductMasterEntity?>(null) }

    if (showAddDialog) {
        ProductEditorDialog(
            title = "Add Product to Masterlist",
            suppliers = uiState.suppliers,
            onAddSupplierClick = onAddSupplierClick,
            initialCode = "",
            initialDescription = "",
            initialSupplierCategory = "",
            confirmLabel = "Save Item",
            onDismiss = { showAddDialog = false },
            onConfirm = { code, desc, cat, onError ->
                onAddManualProduct(code, desc, cat, onError) { showAddDialog = false }
            }
        )
    }

    val targetEdit = editingProduct
    if (targetEdit != null) {
        ProductEditorDialog(
            title = "Edit Masterlist Item",
            suppliers = uiState.suppliers,
            onAddSupplierClick = onAddSupplierClick,
            initialCode = targetEdit.productCode,
            initialDescription = targetEdit.description,
            initialSupplierCategory = targetEdit.supplierCategory,
            confirmLabel = "Update Item",
            onDismiss = { editingProduct = null },
            onConfirm = { newCode, newDesc, cat, onError ->
                onEditProduct(targetEdit.productCode, newCode, newDesc, cat, onError) {
                    editingProduct = null
                }
            }
        )
    }

    val totalProducts = uiState.productMasterlist.size
    val withDescription = uiState.productMasterlist.count { it.description.isNotBlank() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("products_master_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Product Masterlist",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Shared catalog across 2249 & 2381 • Auto-updated",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardLime,
                        contentColor = CardInk
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("add_master_product_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Item", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Summary Card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FloatingMetricCard(
                    title = "SHARED ITEMS",
                    primaryValue = totalProducts.toString(),
                    containerColor = CardLime,
                    icon = Icons.Outlined.Category,
                    line1 = "$withDescription with descriptions",
                    line2 = "Duplicate codes blocked",
                    modifier = Modifier.weight(1f)
                )
                FloatingMetricCard(
                    title = "AUTO-REGISTER",
                    primaryValue = "Active",
                    containerColor = CardPink,
                    icon = Icons.Outlined.Add,
                    line1 = "Saves from Sales & Stock",
                    line2 = "Instant lookup on type",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Search
        item {
            OutlinedTextField(
                value = uiState.productSearchQuery,
                onValueChange = onSearchChanged,
                placeholder = { Text("Search masterlist by code or description") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                },
                trailingIcon = {
                    if (uiState.productSearchQuery.isNotEmpty()) {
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
                    focusedBorderColor = CardLime,
                    unfocusedBorderColor = NavyBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = CardLime
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("masterlist_search_input")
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
                    val selected = uiState.productCategoryFilter == cat
                    val accent = when (cat) {
                        SupplierCatalog.SOHO_CONSOLIDATED_CORP -> CardMint
                        SupplierCatalog.ACCUPOINT_SYSTEM_INC -> CardPink
                        else -> CardLime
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

        if (uiState.productMasterViews.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Category,
                    title = if (uiState.productMasterlist.isEmpty()) {
                        "Product Masterlist Is Empty"
                    } else {
                        "No Matching Products"
                    },
                    subtitle = if (uiState.productMasterlist.isEmpty()) {
                        "Any Item Code entered in Daily Sales or Inventory is automatically saved here permanently."
                    } else {
                        "Try searching with a different item code or keyword."
                    },
                    actionLabel = if (uiState.productMasterlist.isEmpty()) "Add First Item" else null,
                    onActionClick = if (uiState.productMasterlist.isEmpty()) {
                        { showAddDialog = true }
                    } else {
                        null
                    }
                )
            }
        } else {
            items(
                items = uiState.productMasterViews,
                key = { it.product.productCode }
            ) { itemView ->
                MasterProductRowCard(
                    itemView = itemView,
                    onEdit = { editingProduct = itemView.product },
                    onDelete = { onDeleteProduct(itemView.product) }
                )
            }
        }
    }
}

@Composable
private fun MasterProductRowCard(
    itemView: ProductMasterView,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = itemView.product.productCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CardLime
                    )
                    Text(
                        text = itemView.product.description.ifBlank { "No description yet — tap Edit to add" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (itemView.product.description.isNotBlank()) TextPrimary else TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (itemView.product.supplierCategory.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val catAccent = if (itemView.product.supplierCategory == SupplierCatalog.SOHO_CONSOLIDATED_CORP) {
                            CardMint
                        } else {
                            CardPink
                        }
                        StockBadge(
                            label = itemView.product.supplierCategory,
                            accent = catAccent
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit ${itemView.product.productCode}",
                            tint = CardYellow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete ${itemView.product.productCode}",
                            tint = NegativeCoral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Independent Branch Inventory Badges + Total Sold + Learned Unit Price
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StockBadge(
                    label = "2249 Stock: ${itemView.stock2249?.toString() ?: "—"}",
                    accent = if ((itemView.stock2249 ?: 0) < 0) NegativeCoral else CardLime
                )
                StockBadge(
                    label = "2381 Stock: ${itemView.stock2381?.toString() ?: "—"}",
                    accent = if ((itemView.stock2381 ?: 0) < 0) NegativeCoral else CardYellow
                )
                StockBadge(
                    label = "Sold: ${itemView.totalSoldQty} PCS",
                    accent = CardPink
                )
                if (itemView.learnedUnitPriceCentavos > 0L) {
                    StockBadge(
                        label = "${Formatters.formatPeso(itemView.learnedUnitPriceCentavos)}/pc",
                        accent = PositiveGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun StockBadge(
    label: String,
    accent: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun ProductEditorDialog(
    title: String,
    suppliers: List<SupplierEntity>,
    onAddSupplierClick: () -> Unit,
    initialCode: String,
    initialDescription: String,
    initialSupplierCategory: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (code: String, description: String, supplierCategory: String, onError: (String) -> Unit) -> Unit
) {
    var code by remember { mutableStateOf(initialCode) }
    var description by remember { mutableStateOf(initialDescription) }
    var supplierCategory by remember { mutableStateOf(initialSupplierCategory) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CardLime,
                    unfocusedBorderColor = NavyBorder,
                    focusedLabelColor = CardLime,
                    unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it.uppercase()
                        errorMessage = null
                    },
                    label = { Text("Item Code") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    colors = colors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        errorMessage = null
                    },
                    label = { Text("Item Description (Optional)") },
                    singleLine = true,
                    colors = colors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                MandatorySupplierSelector(
                    suppliers = suppliers,
                    selectedSupplier = supplierCategory,
                    onSelectSupplier = { chosen ->
                        val norm = SupplierCatalog.normalize(chosen)
                        supplierCategory = if (SupplierCatalog.normalize(supplierCategory) == norm) "" else norm
                        errorMessage = null
                    },
                    onAddSupplierClick = onAddSupplierClick,
                    testTagPrefix = "master_supplier"
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = NegativeCoral
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(code, description, supplierCategory) { err -> errorMessage = err }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CardLime,
                    contentColor = CardInk
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
