package com.example.ui

import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems
import com.example.data.local.DeliveryRecordEntity
import com.example.data.local.EomInventoryRecordEntity
import com.example.data.local.InventoryRecordEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.SupplierEntity
import com.example.domain.analytics.ProductSortBy
import com.example.domain.analytics.ProductTimeframe
import com.example.domain.model.BranchCatalog
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.Formatters
import com.example.domain.model.ProductPerformanceRow
import com.example.domain.model.SaleItemDraft

data class UnitPriceInfo(
    val lastUnitPriceCentavos: Long,
    val averageUnitPriceCentavos: Long,
    val salesObservations: Int
)

data class DraftReportState(
    val editingReportId: Long? = null,
    val reportDateIso: String = Formatters.todayIsoManila(),
    val selectedBranchCode: String = BranchCatalog.BRANCH_ROBINSON_CODE,
    val items: List<SaleItemDraft> = emptyList(),
    val editingItemLocalId: String? = null,
    val productCodeInput: String = "",
    val supplierCategoryInput: String = "",
    val supplierTouched: Boolean = false,
    val quantityInput: String = "",
    val unitPriceInput: String = "",
    val amountInput: String = "",
    val amountManuallyEdited: Boolean = false,
    val recognizedLastUnitPriceCentavos: Long? = null,
    val recognizedAvgUnitPriceCentavos: Long? = null,
    val notesInput: String = "",
    val itemValidationError: String? = null,
    val formValidationError: String? = null,
    val duplicateConflict: DailyReportWithItems? = null,
    val isSaving: Boolean = false
) {
    val totalQuantity: Int get() = items.sumOf { it.quantity }
    val totalAmountCentavos: Long get() = items.sumOf { it.amountCentavos }
    val isEditingReport: Boolean get() = editingReportId != null
}

data class InventoryDraftState(
    val editingRecordId: Long? = null,
    val selectedBranchCode: String = BranchCatalog.BRANCH_ROBINSON_CODE,
    val recordedDateIso: String = Formatters.todayIsoManila(),
    val itemCodeInput: String = "",
    val itemDescriptionInput: String = "",
    val supplierCategoryInput: String = "",
    val categoryTouched: Boolean = false,
    val pastInventoryInput: String = "0",
    val newInventoryInput: String = "",
    val soldPcsInput: String = "",
    val recognizedProduct: ProductMasterEntity? = null,
    val autoRetrievedPastInventory: Int? = null,
    val validationError: String? = null,
    val isSaving: Boolean = false
) {
    val isEditingRecord: Boolean get() = editingRecordId != null
}

data class InventoryTableRow(
    val latestRecord: InventoryRecordEntity,
    val itemCode: String,
    val itemDescription: String,
    val supplierCategory: String = "",
    val pastInventory: Int,
    val newInventory: Int,
    val soldPcs: Int = maxOf(0, pastInventory - newInventory)
)

data class EomDraftState(
    val selectedBranchCode: String = BranchCatalog.BRANCH_ROBINSON_CODE,
    val selectedYearMonth: String = Formatters.yearMonthOf(Formatters.todayIsoManila()),
    val eomDateIso: String = Formatters.todayIsoManila(),
    val supplierFilter: String? = null,
    val actualCountsByCode: Map<String, String> = emptyMap(),
    val soldPcsByCode: Map<String, String> = emptyMap(),
    val isSaving: Boolean = false
)

data class EomDisplayRow(
    val productCode: String,
    val itemDescription: String,
    val supplierCategory: String,
    val pastQty: Int,
    val savedActualQty: Int?,
    val savedSoldPcs: Int? = null
)

data class DeliveryDraftState(
    val selectedBranchCode: String = BranchCatalog.BRANCH_ROBINSON_CODE,
    val drNumberInput: String = "",
    val deliveryDateIso: String = Formatters.todayIsoManila(),
    val deliveryType: String = "INCOMING",
    val productCodeInput: String = "",
    val itemDescriptionInput: String = "",
    val supplierCategoryInput: String = "",
    val supplierTouched: Boolean = false,
    val quantityInput: String = "",
    val notesInput: String = "",
    val validationError: String? = null,
    val isSaving: Boolean = false
)

data class DeliveryFilterState(
    val branchCodeFilter: String? = null,
    val drSearchQuery: String = ""
)

data class ProductMasterView(
    val product: ProductMasterEntity,
    val stock2249: Int?,
    val stock2381: Int?,
    val totalSoldQty: Int,
    val learnedUnitPriceCentavos: Long
)

data class HistoryFilterState(
    val searchQuery: String = "",
    val branchCodeFilter: String? = null,
    val yearMonthFilter: String? = null,
    val exactDateIsoFilter: String? = null
)

data class InventoryHistoryFilterState(
    val searchQuery: String = "",
    val branchCodeFilter: String? = null,
    val yearMonthFilter: String? = null,
    val exactDateIsoFilter: String? = null
)

data class AnalyticsFilterState(
    val branchCodeFilter: String? = null,
    val timeframe: ProductTimeframe = ProductTimeframe.THIS_MONTH,
    val sortBy: ProductSortBy = ProductSortBy.QUANTITY
)

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
    data class NavigateToTab(val route: String) : UiEvent
}

data class PendingFileSave(
    val suggestedFileName: String,
    val mimeType: String,
    val bytes: ByteArray
)

enum class InventoryExportFormat {
    PDF, XLSX, CSV
}

data class MainUiState(
    val branches: List<BranchEntity> = BranchCatalog.initialBranches,
    val branchesByCode: Map<String, BranchEntity> = BranchCatalog.initialBranches.associateBy { it.code },
    val suppliers: List<SupplierEntity> = emptyList(),
    val allReports: List<DailyReportWithItems> = emptyList(),
    val dashboard: DashboardMetrics = DashboardMetrics(),
    val draft: DraftReportState = DraftReportState(),
    val draftProjectedMtdCentavos: Long = 0L,
    val unitPriceStatsByCode: Map<String, UnitPriceInfo> = emptyMap(),
    val productMasterlist: List<ProductMasterEntity> = emptyList(),
    val productsByCode: Map<String, ProductMasterEntity> = emptyMap(),
    val productMasterViews: List<ProductMasterView> = emptyList(),
    val productSearchQuery: String = "",
    val productCategoryFilter: String? = null,
    val inventoryDraft: InventoryDraftState = InventoryDraftState(),
    val inventorySearchQuery: String = "",
    val inventoryCategoryFilter: String? = null,
    val activeBranchInventoryTable: List<InventoryTableRow> = emptyList(),
    val latestStockByBranchAndCode: Map<Pair<String, String>, Int> = emptyMap(),
    val allInventoryRecordsResolved: List<InventoryRecordEntity> = emptyList(),
    val inventoryHistoryFilter: InventoryHistoryFilterState = InventoryHistoryFilterState(),
    val filteredInventoryHistory: List<InventoryRecordEntity> = emptyList(),
    val eomDraft: EomDraftState = EomDraftState(),
    val eomDisplayRows: List<EomDisplayRow> = emptyList(),
    val allEomRecords: List<EomInventoryRecordEntity> = emptyList(),
    val deliveryDraft: DeliveryDraftState = DeliveryDraftState(),
    val deliveryFilter: DeliveryFilterState = DeliveryFilterState(),
    val allDeliveries: List<DeliveryRecordEntity> = emptyList(),
    val filteredDeliveries: List<DeliveryRecordEntity> = emptyList(),
    val historyFilter: HistoryFilterState = HistoryFilterState(),
    val filteredHistoryReports: List<DailyReportWithItems> = emptyList(),
    val availableYearMonths: List<String> = listOf(Formatters.yearMonthOf(Formatters.todayIsoManila())),
    val analyticsFilter: AnalyticsFilterState = AnalyticsFilterState(),
    val productRankings: List<ProductPerformanceRow> = emptyList(),
    val previewReportId: Long? = null,
    val pendingDeleteReport: DailyReportWithItems? = null,
    val pendingDeleteInventory: InventoryRecordEntity? = null,
    val pendingDeleteProduct: ProductMasterEntity? = null,
    val pendingDeleteDelivery: DeliveryRecordEntity? = null,
    val isLoaded: Boolean = false
) {
    val previewReport: DailyReportWithItems?
        get() = previewReportId?.let { id -> allReports.firstOrNull { it.report.id == id } }
}
