package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems
import com.example.data.local.DeliveryRecordEntity
import com.example.data.local.EomInventoryRecordEntity
import com.example.data.local.InventoryRecordEntity
import com.example.data.local.NbsSalesDatabase
import com.example.data.local.ProductMasterEntity
import com.example.data.local.SupplierEntity
import com.example.data.repository.EomCountInput
import com.example.data.repository.RestoreBackupResult
import com.example.data.repository.SalesRepository
import com.example.data.repository.SaveDeliveryResult
import com.example.data.repository.SaveEomResult
import com.example.data.repository.SaveInventoryResult
import com.example.data.repository.SaveProductResult
import com.example.data.repository.SaveReportResult
import com.example.data.repository.SaveSupplierResult
import com.example.domain.analytics.ProductSortBy
import com.example.domain.analytics.ProductTimeframe
import com.example.domain.analytics.SalesAnalyticsEngine
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.SaleItemDraft
import com.example.domain.model.SupplierCatalog
import com.example.export.EomExportRow
import com.example.export.ExportManager
import com.example.export.InventoryExportRow
import com.example.export.SalesPdfCategory
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SalesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SalesRepository = SalesRepository(
        NbsSalesDatabase.getInstance(application).salesDao()
    )

    private val _draft = MutableStateFlow(DraftReportState())
    private val _inventoryDraft = MutableStateFlow(InventoryDraftState())
    private val _inventorySearchQuery = MutableStateFlow("")
    private val _inventoryCategoryFilter = MutableStateFlow<String?>(null)
    private val _eomDraft = MutableStateFlow(EomDraftState())
    private val _deliveryDraft = MutableStateFlow(DeliveryDraftState())
    private val _deliveryFilter = MutableStateFlow(DeliveryFilterState())
    private val _productSearchQuery = MutableStateFlow("")
    private val _productCategoryFilter = MutableStateFlow<String?>(null)
    private val _historyFilter = MutableStateFlow(HistoryFilterState())
    private val _inventoryHistoryFilter = MutableStateFlow(InventoryHistoryFilterState())
    private val _analyticsFilter = MutableStateFlow(AnalyticsFilterState())
    private val _previewReportId = MutableStateFlow<Long?>(null)
    private val _pendingDeleteReport = MutableStateFlow<DailyReportWithItems?>(null)
    private val _pendingDeleteInventory = MutableStateFlow<InventoryRecordEntity?>(null)
    private val _pendingDeleteProduct = MutableStateFlow<ProductMasterEntity?>(null)
    private val _pendingDeleteDelivery = MutableStateFlow<DeliveryRecordEntity?>(null)

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _pendingFileSave = MutableStateFlow<PendingFileSave?>(null)
    val pendingFileSave: StateFlow<PendingFileSave?> = _pendingFileSave.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialBranchesAndSuppliers()
            checkDuplicateForDraft(_draft.value.selectedBranchCode, _draft.value.reportDateIso, null)
        }
    }

    private data class CoreDataFlows(
        val branches: List<BranchEntity>,
        val suppliers: List<SupplierEntity>,
        val reports: List<DailyReportWithItems>,
        val products: List<ProductMasterEntity>,
        val inventoryRecords: List<InventoryRecordEntity>,
        val deliveries: List<DeliveryRecordEntity>,
        val eomRecords: List<EomInventoryRecordEntity>
    )

    private data class UiControlFlows(
        val draft: DraftReportState,
        val inventoryDraft: InventoryDraftState,
        val inventorySearch: String,
        val inventoryCategoryFilter: String?,
        val eomDraft: EomDraftState,
        val deliveryDraft: DeliveryDraftState,
        val deliveryFilter: DeliveryFilterState,
        val productSearch: String,
        val productCategoryFilter: String?,
        val historyFilter: HistoryFilterState,
        val inventoryHistoryFilter: InventoryHistoryFilterState,
        val analyticsFilter: AnalyticsFilterState
    )

    private data class ModalStateFlows(
        val previewId: Long?,
        val deleteReport: DailyReportWithItems?,
        val deleteInventory: InventoryRecordEntity?,
        val deleteProduct: ProductMasterEntity?,
        val deleteDelivery: DeliveryRecordEntity?
    )

    private val corePart1 = combine(
        repository.branches,
        repository.suppliers,
        repository.reportsWithItems,
        repository.productMasterlist
    ) { branches, suppliers, reports, products ->
        arrayOf<Any?>(branches, suppliers, reports, products)
    }

    private val corePart2 = combine(
        repository.inventoryRecords,
        repository.deliveryRecords,
        repository.eomInventoryRecords
    ) { inv, del, eom ->
        arrayOf<Any?>(inv, del, eom)
    }

    @Suppress("UNCHECKED_CAST")
    private val coreDataFlow = combine(corePart1, corePart2) { p1, p2 ->
        CoreDataFlows(
            branches = p1[0] as List<BranchEntity>,
            suppliers = p1[1] as List<SupplierEntity>,
            reports = p1[2] as List<DailyReportWithItems>,
            products = p1[3] as List<ProductMasterEntity>,
            inventoryRecords = p2[0] as List<InventoryRecordEntity>,
            deliveries = p2[1] as List<DeliveryRecordEntity>,
            eomRecords = p2[2] as List<EomInventoryRecordEntity>
        )
    }

    private val uiPart1 = combine(
        _draft,
        _inventoryDraft,
        _inventorySearchQuery,
        _inventoryCategoryFilter,
        _eomDraft
    ) { draft, invDraft, invSearch, invCat, eomDraft ->
        arrayOf<Any?>(draft, invDraft, invSearch, invCat, eomDraft)
    }

    private val uiPart2 = combine(
        _deliveryDraft,
        _deliveryFilter,
        _productSearchQuery,
        _productCategoryFilter
    ) { delDraft, delFilter, prodSearch, prodCat ->
        arrayOf<Any?>(delDraft, delFilter, prodSearch, prodCat)
    }

    private val uiPart3 = combine(
        _historyFilter,
        _inventoryHistoryFilter,
        _analyticsFilter
    ) { histFilter, invHistFilter, analyticsFilter ->
        arrayOf<Any?>(histFilter, invHistFilter, analyticsFilter)
    }

    private val uiControlFlow = combine(uiPart1, uiPart2, uiPart3) { p1, p2, p3 ->
        UiControlFlows(
            draft = p1[0] as DraftReportState,
            inventoryDraft = p1[1] as InventoryDraftState,
            inventorySearch = p1[2] as String,
            inventoryCategoryFilter = p1[3] as String?,
            eomDraft = p1[4] as EomDraftState,
            deliveryDraft = p2[0] as DeliveryDraftState,
            deliveryFilter = p2[1] as DeliveryFilterState,
            productSearch = p2[2] as String,
            productCategoryFilter = p2[3] as String?,
            historyFilter = p3[0] as HistoryFilterState,
            inventoryHistoryFilter = p3[1] as InventoryHistoryFilterState,
            analyticsFilter = p3[2] as AnalyticsFilterState
        )
    }

    private val modalFlow = combine(
        _previewReportId,
        _pendingDeleteReport,
        _pendingDeleteInventory,
        _pendingDeleteProduct,
        _pendingDeleteDelivery
    ) { previewId, delReport, delInv, delProd, delDel ->
        ModalStateFlows(previewId, delReport, delInv, delProd, delDel)
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreDataFlow,
        uiControlFlow,
        modalFlow
    ) { core, ui, modals ->
        val branches = core.branches.ifEmpty { BranchCatalog.initialBranches }
        val branchesByCode = branches.associateBy { it.code }
        val suppliers = core.suppliers.ifEmpty { SupplierCatalog.initialSuppliers() }
        val todayIso = Formatters.todayIsoManila()
        val dashboard = SalesAnalyticsEngine.computeDashboard(branches, core.reports, todayIso)

        val currentYm = Formatters.yearMonthOf(todayIso)
        val availableMonths = (
            core.reports.map { Formatters.yearMonthOf(it.report.reportDate) } +
                core.inventoryRecords.map { Formatters.yearMonthOf(it.recordedDate) } +
                core.deliveries.map { Formatters.yearMonthOf(it.deliveryDate) } +
                currentYm
            )
            .distinct()
            .sortedDescending()

        val productsByCode = core.products.associateBy { it.productCode }
        val unitPriceStatsByCode = computeUnitPriceStats(core.reports, core.products)

        // Resolve item descriptions from Masterlist where available
        val resolvedInventory = core.inventoryRecords.map { rec ->
            val masterDesc = productsByCode[rec.productCode]?.description
            if (!masterDesc.isNullOrBlank() && rec.itemDescription != masterDesc) {
                rec.copy(itemDescription = masterDesc)
            } else {
                rec
            }
        }

        // Latest inventory per (branchCode, productCode)
        val latestByBranchAndCode = linkedMapOf<Pair<String, String>, InventoryRecordEntity>()
        for (rec in resolvedInventory) {
            val key = rec.branchCode to rec.productCode
            if (!latestByBranchAndCode.containsKey(key)) {
                latestByBranchAndCode[key] = rec
            }
        }

        val activeBranchCode = ui.inventoryDraft.selectedBranchCode
        val invQuery = ui.inventorySearch.trim().lowercase()
        val invCategory = ui.inventoryCategoryFilter
        val activeBranchTable = latestByBranchAndCode.values
            .filter { it.branchCode == activeBranchCode }
            .sortedBy { it.productCode }
            .map { rec ->
                val category = productsByCode[rec.productCode]?.supplierCategory.orEmpty()
                InventoryTableRow(
                    latestRecord = rec,
                    itemCode = rec.productCode,
                    itemDescription = rec.itemDescription,
                    supplierCategory = category,
                    pastInventory = rec.pastInventory,
                    newInventory = rec.newInventory,
                    soldPcs = rec.soldPcs
                )
            }
            .filter { row ->
                val catMatch = invCategory == null || row.supplierCategory == invCategory
                val queryMatch = if (invQuery.isEmpty()) true else {
                    row.itemCode.lowercase().contains(invQuery) ||
                        row.itemDescription.lowercase().contains(invQuery) ||
                        row.supplierCategory.lowercase().contains(invQuery)
                }
                catMatch && queryMatch
            }
        val latestStockByBranchAndCode = latestByBranchAndCode.mapValues { it.value.newInventory }

        // EOM Display Rows for selected branch + month + optional supplier filter
        val eomBranch = ui.eomDraft.selectedBranchCode
        val eomMonth = ui.eomDraft.selectedYearMonth
        val eomSavedMap = core.eomRecords
            .filter { it.branchCode == eomBranch && it.yearMonth == eomMonth }
            .associateBy { it.productCode }
        val allCodesForEom = (
            latestByBranchAndCode.values.filter { it.branchCode == eomBranch }.map { it.productCode } +
                eomSavedMap.keys +
                core.products.map { it.productCode }
            ).distinct().sorted()
        val eomRows = allCodesForEom.mapNotNull { code ->
            val master = productsByCode[code]
            val inv = latestByBranchAndCode[eomBranch to code]
            val savedEom = eomSavedMap[code]
            // Only include items that exist in this branch inventory, EOM saved records, or masterlist
            if (inv == null && savedEom == null && master == null) return@mapNotNull null
            val supplier = master?.supplierCategory?.takeIf { it.isNotBlank() }
                ?: savedEom?.supplierCategory.orEmpty()
            if (ui.eomDraft.supplierFilter != null && supplier != ui.eomDraft.supplierFilter) {
                return@mapNotNull null
            }
            val desc = master?.description?.takeIf { it.isNotBlank() }
                ?: inv?.itemDescription?.takeIf { it.isNotBlank() }
                ?: savedEom?.itemDescription.orEmpty()
            val pastBaseline = when {
                savedEom != null -> if (savedEom.pastQty != 0 || savedEom.soldPcs != 0 || savedEom.systemQty == 0) savedEom.pastQty else savedEom.systemQty
                else -> inv?.newInventory ?: 0
            }
            EomDisplayRow(
                productCode = code,
                itemDescription = desc,
                supplierCategory = supplier,
                pastQty = pastBaseline,
                savedActualQty = savedEom?.actualQty,
                savedSoldPcs = savedEom?.soldPcs
            )
        }

        // Delivery (DR) filtering by Branch and DR No./SKU
        val delQuery = ui.deliveryFilter.drSearchQuery.trim().lowercase()
        val delBranchFilter = ui.deliveryFilter.branchCodeFilter
        val filteredDeliveries = core.deliveries.filter { del ->
            val branchMatch = delBranchFilter == null || del.branchCode == delBranchFilter
            val searchMatch = if (delQuery.isEmpty()) true else {
                del.drNumber.lowercase().contains(delQuery) ||
                    del.productCode.lowercase().contains(delQuery) ||
                    del.supplierCategory.lowercase().contains(delQuery) ||
                    del.itemDescription.lowercase().contains(delQuery) ||
                    del.notes.lowercase().contains(delQuery)
            }
            branchMatch && searchMatch
        }

        // Masterlist views with independent branch stock indicators + learned unit price
        val soldQtyByProduct = mutableMapOf<String, Int>()
        for (rep in core.reports) {
            for (item in rep.items) {
                val code = item.productCode.trim().uppercase()
                soldQtyByProduct[code] = (soldQtyByProduct[code] ?: 0) + item.quantity
            }
        }
        val prodQuery = ui.productSearch.trim().lowercase()
        val prodCategory = ui.productCategoryFilter
        val productViews = core.products
            .filter { p ->
                val catMatch = prodCategory == null || p.supplierCategory == prodCategory
                val queryMatch = if (prodQuery.isEmpty()) true else {
                    p.productCode.lowercase().contains(prodQuery) ||
                        p.description.lowercase().contains(prodQuery) ||
                        p.supplierCategory.lowercase().contains(prodQuery)
                }
                catMatch && queryMatch
            }
            .map { p ->
                val learnedPrice = unitPriceStatsByCode[p.productCode]?.lastUnitPriceCentavos
                    ?: p.lastUnitPriceCentavos
                ProductMasterView(
                    product = p,
                    stock2249 = latestByBranchAndCode[BranchCatalog.BRANCH_ROBINSON_CODE to p.productCode]?.newInventory,
                    stock2381 = latestByBranchAndCode[BranchCatalog.BRANCH_SM_PUERTO_CODE to p.productCode]?.newInventory,
                    totalSoldQty = soldQtyByProduct[p.productCode] ?: 0,
                    learnedUnitPriceCentavos = learnedPrice
                )
            }

        val filteredHistory = filterReports(
            reports = core.reports,
            branchesByCode = branchesByCode,
            filter = ui.historyFilter
        )

        val filteredInvHistory = filterInventoryHistory(
            records = resolvedInventory,
            branchesByCode = branchesByCode,
            filter = ui.inventoryHistoryFilter
        )

        val productRankings = SalesAnalyticsEngine.computeProductPerformance(
            reports = core.reports,
            branchCodeFilter = ui.analyticsFilter.branchCodeFilter,
            timeframe = ui.analyticsFilter.timeframe,
            sortBy = ui.analyticsFilter.sortBy,
            todayIso = todayIso
        )

        val existingMtdExcludingDraft = core.reports
            .filter {
                it.report.branchCode == ui.draft.selectedBranchCode &&
                    it.report.reportDate >= Formatters.monthStartIso(ui.draft.reportDateIso) &&
                    it.report.reportDate <= ui.draft.reportDateIso &&
                    it.report.id != ui.draft.editingReportId
            }
            .sumOf { it.report.totalAmountCentavos }
        val projectedMtd = existingMtdExcludingDraft + ui.draft.totalAmountCentavos

        MainUiState(
            branches = branches,
            branchesByCode = branchesByCode,
            suppliers = suppliers,
            allReports = core.reports,
            dashboard = dashboard,
            draft = ui.draft,
            draftProjectedMtdCentavos = projectedMtd,
            unitPriceStatsByCode = unitPriceStatsByCode,
            productMasterlist = core.products,
            productsByCode = productsByCode,
            productMasterViews = productViews,
            productSearchQuery = ui.productSearch,
            productCategoryFilter = ui.productCategoryFilter,
            inventoryDraft = ui.inventoryDraft,
            inventorySearchQuery = ui.inventorySearch,
            inventoryCategoryFilter = ui.inventoryCategoryFilter,
            activeBranchInventoryTable = activeBranchTable,
            latestStockByBranchAndCode = latestStockByBranchAndCode,
            allInventoryRecordsResolved = resolvedInventory,
            inventoryHistoryFilter = ui.inventoryHistoryFilter,
            filteredInventoryHistory = filteredInvHistory,
            eomDraft = ui.eomDraft,
            eomDisplayRows = eomRows,
            allEomRecords = core.eomRecords,
            deliveryDraft = ui.deliveryDraft,
            deliveryFilter = ui.deliveryFilter,
            allDeliveries = core.deliveries,
            filteredDeliveries = filteredDeliveries,
            historyFilter = ui.historyFilter,
            filteredHistoryReports = filteredHistory,
            availableYearMonths = availableMonths,
            analyticsFilter = ui.analyticsFilter,
            productRankings = productRankings,
            previewReportId = modals.previewId,
            pendingDeleteReport = modals.deleteReport,
            pendingDeleteInventory = modals.deleteInventory,
            pendingDeleteProduct = modals.deleteProduct,
            pendingDeleteDelivery = modals.deleteDelivery,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    private fun computeUnitPriceStats(
        reports: List<DailyReportWithItems>,
        products: List<ProductMasterEntity>
    ): Map<String, UnitPriceInfo> {
        val sortedReports = reports.sortedWith(
            compareByDescending<DailyReportWithItems> { it.report.reportDate }
                .thenByDescending { it.report.updatedAtMillis }
        )
        val totalAmountByCode = mutableMapOf<String, Long>()
        val totalQtyByCode = mutableMapOf<String, Int>()
        val countByCode = mutableMapOf<String, Int>()
        val lastPriceByCode = mutableMapOf<String, Long>()

        for (entry in sortedReports) {
            for (item in entry.items) {
                if (item.quantity <= 0 || item.amountCentavos <= 0L) continue
                val code = item.productCode.trim().uppercase()
                val unit = Math.round(item.amountCentavos.toDouble() / item.quantity.toDouble())
                if (!lastPriceByCode.containsKey(code)) {
                    lastPriceByCode[code] = unit
                }
                totalAmountByCode[code] = (totalAmountByCode[code] ?: 0L) + item.amountCentavos
                totalQtyByCode[code] = (totalQtyByCode[code] ?: 0) + item.quantity
                countByCode[code] = (countByCode[code] ?: 0) + 1
            }
        }

        val masterMap = products.associateBy { it.productCode.trim().uppercase() }
        val allCodes = (lastPriceByCode.keys + masterMap.keys).distinct()
        val result = mutableMapOf<String, UnitPriceInfo>()
        for (code in allCodes) {
            val masterPrice = masterMap[code]?.lastUnitPriceCentavos ?: 0L
            val lastFromSales = lastPriceByCode[code] ?: 0L
            val last = if (lastFromSales > 0L) lastFromSales else masterPrice
            if (last <= 0L) continue
            val sumQty = totalQtyByCode[code] ?: 0
            val sumAmt = totalAmountByCode[code] ?: 0L
            val avg = if (sumQty > 0) Math.round(sumAmt.toDouble() / sumQty.toDouble()) else last
            val obs = countByCode[code] ?: if (masterPrice > 0L) 1 else 0
            result[code] = UnitPriceInfo(
                lastUnitPriceCentavos = last,
                averageUnitPriceCentavos = avg,
                salesObservations = obs
            )
        }
        return result
    }

    private fun filterReports(
        reports: List<DailyReportWithItems>,
        branchesByCode: Map<String, BranchEntity>,
        filter: HistoryFilterState
    ): List<DailyReportWithItems> {
        val q = filter.searchQuery.trim().lowercase()
        return reports.filter { entry ->
            val r = entry.report
            val branchMatch = filter.branchCodeFilter == null || r.branchCode == filter.branchCodeFilter
            val monthMatch = filter.yearMonthFilter == null ||
                Formatters.yearMonthOf(r.reportDate) == filter.yearMonthFilter
            val exactDateMatch = filter.exactDateIsoFilter == null ||
                r.reportDate == filter.exactDateIsoFilter
            val searchMatch = if (q.isEmpty()) {
                true
            } else {
                val branchName = branchesByCode[r.branchCode]?.name?.lowercase().orEmpty()
                val formattedDate = Formatters.formatDisplayDate(r.reportDate).lowercase()
                r.reportDate.contains(q) ||
                    formattedDate.contains(q) ||
                    r.branchCode.lowercase().contains(q) ||
                    branchName.contains(q) ||
                    entry.items.any {
                        it.productCode.lowercase().contains(q) ||
                            it.supplierCategory.lowercase().contains(q)
                    }
            }
            branchMatch && monthMatch && exactDateMatch && searchMatch
        }
    }

    private fun filterInventoryHistory(
        records: List<InventoryRecordEntity>,
        branchesByCode: Map<String, BranchEntity>,
        filter: InventoryHistoryFilterState
    ): List<InventoryRecordEntity> {
        val q = filter.searchQuery.trim().lowercase()
        return records.filter { rec ->
            val branchMatch = filter.branchCodeFilter == null || rec.branchCode == filter.branchCodeFilter
            val monthMatch = filter.yearMonthFilter == null ||
                Formatters.yearMonthOf(rec.recordedDate) == filter.yearMonthFilter
            val exactDateMatch = filter.exactDateIsoFilter == null ||
                rec.recordedDate == filter.exactDateIsoFilter
            val searchMatch = if (q.isEmpty()) {
                true
            } else {
                val branchName = branchesByCode[rec.branchCode]?.name?.lowercase().orEmpty()
                val formattedDate = Formatters.formatDisplayDate(rec.recordedDate).lowercase()
                rec.productCode.lowercase().contains(q) ||
                    rec.itemDescription.lowercase().contains(q) ||
                    rec.recordedDate.contains(q) ||
                    formattedDate.contains(q) ||
                    rec.branchCode.lowercase().contains(q) ||
                    branchName.contains(q)
            }
            branchMatch && monthMatch && exactDateMatch && searchMatch
        }
    }

    // --- Supplier Management ---

    fun addSupplier(rawName: String, onError: (String) -> Unit, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.addSupplier(rawName)) {
                is SaveSupplierResult.Success -> {
                    onSuccess(res.supplier.name)
                    _events.emit(UiEvent.ShowMessage("Added supplier ${res.supplier.name}."))
                }
                is SaveSupplierResult.Error -> onError(res.message)
            }
        }
    }

    fun deleteCustomSupplier(name: String) {
        viewModelScope.launch {
            repository.deleteCustomSupplier(name)
            _events.emit(UiEvent.ShowMessage("Removed custom supplier $name."))
        }
    }

    // --- Draft Sales Report Actions ---

    fun startNewReport(branchCode: String? = null) {
        val targetBranch = branchCode ?: _draft.value.selectedBranchCode
        val today = Formatters.todayIsoManila()
        _draft.value = DraftReportState(
            reportDateIso = today,
            selectedBranchCode = targetBranch
        )
        viewModelScope.launch {
            checkDuplicateForDraft(targetBranch, today, null)
        }
    }

    fun selectDraftBranch(branchCode: String) {
        _draft.update {
            it.copy(
                selectedBranchCode = branchCode,
                formValidationError = null
            )
        }
        viewModelScope.launch {
            val d = _draft.value
            checkDuplicateForDraft(branchCode, d.reportDateIso, d.editingReportId)
        }
    }

    fun selectDraftDate(isoDate: String) {
        _draft.update {
            it.copy(
                reportDateIso = isoDate,
                formValidationError = null
            )
        }
        viewModelScope.launch {
            val d = _draft.value
            checkDuplicateForDraft(d.selectedBranchCode, isoDate, d.editingReportId)
        }
    }

    private suspend fun checkDuplicateForDraft(
        branchCode: String,
        reportDate: String,
        editingReportId: Long?
    ) {
        val existing = repository.findReportByBranchAndDate(branchCode, reportDate)
        val conflict = if (existing != null && existing.report.id != editingReportId) existing else null
        _draft.update { it.copy(duplicateConflict = conflict) }
    }

    fun loadReportForEditing(reportWithItems: DailyReportWithItems) {
        val products = uiState.value.productsByCode
        _draft.value = DraftReportState(
            editingReportId = reportWithItems.report.id,
            reportDateIso = reportWithItems.report.reportDate,
            selectedBranchCode = reportWithItems.report.branchCode,
            items = reportWithItems.items.map {
                val resolvedSup = it.supplierCategory.ifBlank {
                    products[it.productCode]?.supplierCategory.orEmpty()
                }
                SaleItemDraft(
                    productCode = it.productCode,
                    quantity = it.quantity,
                    amountCentavos = it.amountCentavos,
                    supplierCategory = resolvedSup
                )
            },
            notesInput = reportWithItems.report.notes
        )
        _previewReportId.value = null
        viewModelScope.launch {
            _events.emit(UiEvent.NavigateToTab("report"))
        }
    }

    fun onProductCodeChanged(value: String) {
        val normalized = value.uppercase()
        val trimmed = normalized.trim()
        val state = uiState.value
        val master = state.productsByCode[trimmed]
        val priceInfo = state.unitPriceStatsByCode[trimmed]

        _draft.update { current ->
            val recognizedPrice = priceInfo?.lastUnitPriceCentavos?.takeIf { it > 0L }
                ?: master?.lastUnitPriceCentavos?.takeIf { it > 0L }
            val nextUnitInput = when {
                trimmed.isEmpty() -> ""
                recognizedPrice != null -> Formatters.centavosToInputString(recognizedPrice)
                else -> current.unitPriceInput
            }
            val nextSupplier = when {
                current.supplierTouched -> current.supplierCategoryInput
                master != null && master.supplierCategory.isNotBlank() -> master.supplierCategory
                trimmed.isEmpty() -> ""
                else -> current.supplierCategoryInput
            }
            val qty = current.quantityInput.trim().toIntOrNull()
            val unitCentavos = Formatters.parsePesoToCentavos(nextUnitInput)
            val nextAmount = if (!current.amountManuallyEdited && qty != null && qty > 0 && unitCentavos != null && unitCentavos > 0L) {
                Formatters.centavosToInputString(qty * unitCentavos)
            } else {
                current.amountInput
            }
            current.copy(
                productCodeInput = normalized,
                supplierCategoryInput = nextSupplier,
                unitPriceInput = nextUnitInput,
                amountInput = nextAmount,
                recognizedLastUnitPriceCentavos = recognizedPrice,
                recognizedAvgUnitPriceCentavos = priceInfo?.averageUnitPriceCentavos ?: recognizedPrice,
                itemValidationError = null
            )
        }
    }

    fun onDraftSupplierSelected(supplier: String) {
        val normalized = SupplierCatalog.normalize(supplier)
        _draft.update { current ->
            val next = if (current.supplierCategoryInput == normalized) "" else normalized
            current.copy(
                supplierCategoryInput = next,
                supplierTouched = true,
                itemValidationError = null
            )
        }
    }

    fun onQuantityChanged(value: String) {
        val filtered = value.filter { it.isDigit() }
        _draft.update { current ->
            val qty = filtered.toIntOrNull()
            val unitCentavos = Formatters.parsePesoToCentavos(current.unitPriceInput)
            val nextAmount = if (!current.amountManuallyEdited && qty != null && qty > 0 && unitCentavos != null && unitCentavos > 0L) {
                Formatters.centavosToInputString(qty * unitCentavos)
            } else {
                current.amountInput
            }
            current.copy(
                quantityInput = filtered,
                amountInput = nextAmount,
                itemValidationError = null
            )
        }
    }

    fun onUnitPriceChanged(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }
        _draft.update { current ->
            val qty = current.quantityInput.trim().toIntOrNull()
            val unitCentavos = Formatters.parsePesoToCentavos(filtered)
            val nextAmount = if (qty != null && qty > 0 && unitCentavos != null && unitCentavos > 0L) {
                Formatters.centavosToInputString(qty * unitCentavos)
            } else if (filtered.isBlank() && !current.amountManuallyEdited) {
                ""
            } else {
                current.amountInput
            }
            current.copy(
                unitPriceInput = filtered,
                amountInput = nextAmount,
                amountManuallyEdited = false,
                itemValidationError = null
            )
        }
    }

    fun onAmountChanged(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }
        _draft.update { current ->
            current.copy(
                amountInput = filtered,
                amountManuallyEdited = filtered.isNotEmpty(),
                itemValidationError = null
            )
        }
    }

    fun addOrUpdateDraftItem() {
        val current = _draft.value
        val code = current.productCodeInput.trim().uppercase()
        val supplier = SupplierCatalog.normalize(current.supplierCategoryInput)
        val qty = current.quantityInput.trim().toIntOrNull()
        val directAmount = Formatters.parsePesoToCentavos(current.amountInput)
        val unitCentavos = Formatters.parsePesoToCentavos(current.unitPriceInput)
        val amountCentavos = when {
            directAmount != null && directAmount > 0L -> directAmount
            qty != null && qty > 0 && unitCentavos != null && unitCentavos > 0L -> qty * unitCentavos
            else -> null
        }

        if (code.isEmpty()) {
            _draft.update { it.copy(itemValidationError = "Enter an Item Unit / Product Code (e.g. K3511-BK).") }
            return
        }
        if (supplier.isEmpty()) {
            _draft.update {
                it.copy(itemValidationError = "Supplier is required! Select Accupoint System Inc, SOHO Consolidated Corp, or another supplier.")
            }
            return
        }
        if (qty == null || qty <= 0) {
            _draft.update { it.copy(itemValidationError = "Enter a valid quantity in PCS.") }
            return
        }
        if (amountCentavos == null || amountCentavos <= 0L) {
            _draft.update { it.copy(itemValidationError = "Enter a valid Total Sold amount in ₱ (or Unit Price × Qty).") }
            return
        }

        val learnedUnitPrice = Math.round(amountCentavos.toDouble() / qty.toDouble())
        viewModelScope.launch {
            repository.autoRegisterProductInMasterlist(
                rawCode = code,
                rawDescription = null,
                rawSupplierCategory = supplier,
                unitPriceCentavos = learnedUnitPrice
            )
        }

        val updatedItems = if (current.editingItemLocalId != null) {
            current.items.map { item ->
                if (item.localId == current.editingItemLocalId) {
                    item.copy(
                        productCode = code,
                        quantity = qty,
                        amountCentavos = amountCentavos,
                        supplierCategory = supplier
                    )
                } else {
                    item
                }
            }
        } else {
            current.items + SaleItemDraft(
                productCode = code,
                quantity = qty,
                amountCentavos = amountCentavos,
                supplierCategory = supplier
            )
        }

        _draft.update {
            it.copy(
                items = updatedItems,
                editingItemLocalId = null,
                productCodeInput = "",
                supplierCategoryInput = "",
                supplierTouched = false,
                quantityInput = "",
                unitPriceInput = "",
                amountInput = "",
                amountManuallyEdited = false,
                recognizedLastUnitPriceCentavos = null,
                recognizedAvgUnitPriceCentavos = null,
                itemValidationError = null,
                formValidationError = null
            )
        }
    }

    fun startEditingDraftItem(item: SaleItemDraft) {
        val unitCentavos = item.unitPriceCentavos
        _draft.update {
            it.copy(
                editingItemLocalId = item.localId,
                productCodeInput = item.productCode,
                supplierCategoryInput = item.supplierCategory,
                supplierTouched = item.supplierCategory.isNotBlank(),
                quantityInput = item.quantity.toString(),
                unitPriceInput = if (unitCentavos > 0L) Formatters.centavosToInputString(unitCentavos) else "",
                amountInput = Formatters.centavosToInputString(item.amountCentavos),
                amountManuallyEdited = true,
                recognizedLastUnitPriceCentavos = unitCentavos.takeIf { p -> p > 0L },
                recognizedAvgUnitPriceCentavos = unitCentavos.takeIf { p -> p > 0L },
                itemValidationError = null
            )
        }
    }

    fun cancelEditingDraftItem() {
        _draft.update {
            it.copy(
                editingItemLocalId = null,
                productCodeInput = "",
                supplierCategoryInput = "",
                supplierTouched = false,
                quantityInput = "",
                unitPriceInput = "",
                amountInput = "",
                amountManuallyEdited = false,
                recognizedLastUnitPriceCentavos = null,
                recognizedAvgUnitPriceCentavos = null,
                itemValidationError = null
            )
        }
    }

    fun deleteDraftItem(localId: String) {
        _draft.update { state ->
            val remaining = state.items.filterNot { it.localId == localId }
            val clearedEditing = state.editingItemLocalId == localId
            state.copy(
                items = remaining,
                editingItemLocalId = if (clearedEditing) null else state.editingItemLocalId,
                productCodeInput = if (clearedEditing) "" else state.productCodeInput,
                supplierCategoryInput = if (clearedEditing) "" else state.supplierCategoryInput,
                supplierTouched = if (clearedEditing) false else state.supplierTouched,
                quantityInput = if (clearedEditing) "" else state.quantityInput,
                unitPriceInput = if (clearedEditing) "" else state.unitPriceInput,
                amountInput = if (clearedEditing) "" else state.amountInput,
                amountManuallyEdited = if (clearedEditing) false else state.amountManuallyEdited
            )
        }
    }

    fun saveCurrentDraftReport() {
        val current = _draft.value
        if (current.items.isEmpty()) {
            _draft.update {
                it.copy(formValidationError = "Please add at least one product item before saving.")
            }
            return
        }
        val products = uiState.value.productsByCode
        val missingSupplier = current.items.firstOrNull { item ->
            item.supplierCategory.isBlank() && products[item.productCode]?.supplierCategory.isNullOrBlank()
        }
        if (missingSupplier != null) {
            _draft.update {
                it.copy(
                    formValidationError = "Supplier selection is required for ${missingSupplier.productCode}. Edit that item and pick a Supplier before saving."
                )
            }
            return
        }

        viewModelScope.launch {
            _draft.update { it.copy(isSaving = true, formValidationError = null) }
            when (
                val result = repository.saveReport(
                    editingReportId = current.editingReportId,
                    branchCode = current.selectedBranchCode,
                    reportDate = current.reportDateIso,
                    items = current.items,
                    notes = current.notesInput
                )
            ) {
                is SaveReportResult.Success -> {
                    _draft.value = DraftReportState(
                        reportDateIso = Formatters.todayIsoManila(),
                        selectedBranchCode = current.selectedBranchCode
                    )
                    checkDuplicateForDraft(
                        current.selectedBranchCode,
                        Formatters.todayIsoManila(),
                        null
                    )
                    _previewReportId.value = result.reportId
                    val baseMsg = if (result.isUpdate) "Daily sales report updated." else "Daily sales report saved."
                    val stockMsg = if (result.deductedItemsCount > 0) {
                        " Updated inventory for ${result.deductedItemsCount} item(s)."
                    } else {
                        ""
                    }
                    _events.emit(UiEvent.ShowMessage(baseMsg + stockMsg))
                }

                is SaveReportResult.DuplicateConflict -> {
                    _draft.update {
                        it.copy(
                            isSaving = false,
                            duplicateConflict = result.existingReport,
                            formValidationError = "A report for this branch and date already exists. Load it to edit instead of creating a duplicate."
                        )
                    }
                }

                is SaveReportResult.Error -> {
                    _draft.update {
                        it.copy(isSaving = false, formValidationError = result.message)
                    }
                }
            }
        }
    }

    fun saveNoSoldItemReport() {
        val current = _draft.value
        if (current.isSaving) return

        viewModelScope.launch {
            _draft.update { it.copy(isSaving = true, formValidationError = null, itemValidationError = null) }
            when (
                val result = repository.saveNoSoldItemReport(
                    editingReportId = current.editingReportId,
                    branchCode = current.selectedBranchCode,
                    reportDate = current.reportDateIso
                )
            ) {
                is SaveReportResult.Success -> {
                    _draft.value = DraftReportState(
                        reportDateIso = Formatters.todayIsoManila(),
                        selectedBranchCode = current.selectedBranchCode
                    )
                    checkDuplicateForDraft(
                        current.selectedBranchCode,
                        Formatters.todayIsoManila(),
                        null
                    )
                    _previewReportId.value = result.reportId
                    _events.emit(
                        UiEvent.ShowMessage(
                            if (result.isUpdate) "Updated as No Sold Item for Today." else "Saved No Sold Item report."
                        )
                    )
                }

                is SaveReportResult.DuplicateConflict -> {
                    _draft.update {
                        it.copy(
                            isSaving = false,
                            duplicateConflict = result.existingReport,
                            formValidationError = "A report for this branch and date already exists. Load it to edit instead of creating a duplicate."
                        )
                    }
                }

                is SaveReportResult.Error -> {
                    _draft.update {
                        it.copy(isSaving = false, formValidationError = result.message)
                    }
                }
            }
        }
    }

    // --- Inventory Management & Automatic Masterlist Actions ---

    fun selectInventoryBranch(branchCode: String) {
        val currentCode = _inventoryDraft.value.itemCodeInput
        _inventoryDraft.update {
            it.copy(
                selectedBranchCode = branchCode,
                editingRecordId = null,
                validationError = null
            )
        }
        viewModelScope.launch {
            resolveMasterAndPastInventory(branchCode, currentCode, overwriteDescription = false)
        }
    }

    fun selectInventoryDate(isoDate: String) {
        _inventoryDraft.update { it.copy(recordedDateIso = isoDate, validationError = null) }
    }

    fun onInventoryItemCodeChanged(rawValue: String) {
        val normalized = rawValue.uppercase()
        _inventoryDraft.update {
            it.copy(
                itemCodeInput = normalized,
                validationError = null
            )
        }
        val branchCode = _inventoryDraft.value.selectedBranchCode
        viewModelScope.launch {
            resolveMasterAndPastInventory(branchCode, normalized, overwriteDescription = true)
        }
    }

    fun onBarcodeScanned(rawBarcode: String) {
        val code = rawBarcode.trim().uppercase()
        if (code.isEmpty()) return
        val branchCode = _inventoryDraft.value.selectedBranchCode
        val alreadyInDraft = _inventoryDraft.value.itemCodeInput.trim().uppercase() == code
        _inventoryDraft.update {
            it.copy(
                editingRecordId = null,
                itemCodeInput = code,
                newInventoryInput = if (alreadyInDraft) it.newInventoryInput else "",
                soldPcsInput = if (alreadyInDraft) it.soldPcsInput else "",
                validationError = null
            )
        }
        viewModelScope.launch {
            resolveMasterAndPastInventory(branchCode, code, overwriteDescription = true)
            val master = repository.getProductByCode(code)
            val msg = if (master != null) {
                "Scanned $code (${master.description.ifBlank { "Saved item" }}). Enter Qty Actual or Sold Pcs."
            } else {
                "Scanned new barcode $code. Select Supplier & enter Qty Actual or Sold Pcs."
            }
            _events.emit(UiEvent.ShowMessage(msg))
        }
    }

    private suspend fun resolveMasterAndPastInventory(
        branchCode: String,
        rawCode: String,
        overwriteDescription: Boolean
    ) {
        val trimmed = rawCode.trim().uppercase()
        if (trimmed.isEmpty()) {
            _inventoryDraft.update {
                it.copy(
                    recognizedProduct = null,
                    autoRetrievedPastInventory = null,
                    supplierCategoryInput = if (it.editingRecordId == null && !it.categoryTouched) "" else it.supplierCategoryInput,
                    pastInventoryInput = if (it.editingRecordId == null) "0" else it.pastInventoryInput
                )
            }
            return
        }
        val master = repository.getProductByCode(trimmed)
        val lastNew = repository.getLastNewInventoryForBranch(branchCode, trimmed)

        _inventoryDraft.update { current ->
            val updatedDesc = if (overwriteDescription && master != null) {
                master.description
            } else {
                current.itemDescriptionInput
            }
            val updatedCategory = if (overwriteDescription && master != null && master.supplierCategory.isNotBlank()) {
                master.supplierCategory
            } else {
                current.supplierCategoryInput
            }
            val updatedPast = if (current.editingRecordId == null) {
                (lastNew ?: 0).toString()
            } else {
                current.pastInventoryInput
            }
            val pastNum = updatedPast.toIntOrNull()
            val actualNum = current.newInventoryInput.trim().toIntOrNull()
            val updatedSold = if (current.editingRecordId == null && pastNum != null && actualNum != null) {
                maxOf(0, pastNum - actualNum).toString()
            } else {
                current.soldPcsInput
            }
            current.copy(
                recognizedProduct = master,
                itemDescriptionInput = updatedDesc,
                supplierCategoryInput = updatedCategory,
                categoryTouched = if (overwriteDescription && master != null) false else current.categoryTouched,
                autoRetrievedPastInventory = lastNew,
                pastInventoryInput = updatedPast,
                soldPcsInput = updatedSold
            )
        }
    }

    fun onInventoryDescriptionChanged(value: String) {
        _inventoryDraft.update { it.copy(itemDescriptionInput = value, validationError = null) }
    }

    fun onInventorySupplierCategorySelected(category: String) {
        val normalized = SupplierCatalog.normalize(category)
        _inventoryDraft.update { current ->
            val next = if (current.supplierCategoryInput == normalized) "" else normalized
            current.copy(
                supplierCategoryInput = next,
                categoryTouched = true,
                validationError = null
            )
        }
    }

    fun onInventoryPastChanged(value: String) {
        val cleaned = filterSignedInt(value)
        _inventoryDraft.update { current ->
            val pastNum = cleaned.toIntOrNull()
            val actualNum = current.newInventoryInput.trim().toIntOrNull()
            val soldNum = current.soldPcsInput.trim().toIntOrNull()
            val nextSold = if (pastNum != null && actualNum != null) {
                maxOf(0, pastNum - actualNum).toString()
            } else {
                current.soldPcsInput
            }
            val nextActual = if (actualNum == null && pastNum != null && soldNum != null) {
                (pastNum - soldNum).toString()
            } else {
                current.newInventoryInput
            }
            current.copy(
                pastInventoryInput = cleaned,
                newInventoryInput = nextActual,
                soldPcsInput = nextSold,
                validationError = null
            )
        }
    }

    fun onInventoryNewChanged(value: String) {
        val cleaned = filterSignedInt(value)
        _inventoryDraft.update { current ->
            val pastNum = current.pastInventoryInput.trim().toIntOrNull()
            val actualNum = cleaned.toIntOrNull()
            val nextSold = when {
                cleaned.isEmpty() -> ""
                pastNum != null && actualNum != null -> maxOf(0, pastNum - actualNum).toString()
                else -> current.soldPcsInput
            }
            current.copy(
                newInventoryInput = cleaned,
                soldPcsInput = nextSold,
                validationError = null
            )
        }
    }

    fun onInventorySoldPcsChanged(value: String) {
        val digits = value.filter { it.isDigit() }
        _inventoryDraft.update { current ->
            val pastNum = current.pastInventoryInput.trim().toIntOrNull() ?: 0
            val soldNum = digits.toIntOrNull()
            val nextActual = when {
                digits.isEmpty() -> ""
                soldNum != null -> (pastNum - soldNum).toString()
                else -> current.newInventoryInput
            }
            current.copy(
                soldPcsInput = digits,
                newInventoryInput = nextActual,
                validationError = null
            )
        }
    }

    private fun filterSignedInt(raw: String): String {
        return buildString {
            raw.forEachIndexed { index, ch ->
                if (ch.isDigit() || (ch == '-' && index == 0)) append(ch)
            }
        }
    }

    fun startNewCountForRow(row: InventoryTableRow) {
        _inventoryDraft.update {
            it.copy(
                editingRecordId = null,
                selectedBranchCode = row.latestRecord.branchCode,
                recordedDateIso = Formatters.todayIsoManila(),
                itemCodeInput = row.itemCode,
                itemDescriptionInput = row.itemDescription,
                supplierCategoryInput = row.supplierCategory,
                categoryTouched = false,
                pastInventoryInput = row.newInventory.toString(),
                newInventoryInput = "",
                soldPcsInput = "",
                recognizedProduct = uiState.value.productsByCode[row.itemCode],
                autoRetrievedPastInventory = row.newInventory,
                validationError = null
            )
        }
    }

    fun loadInventoryRecordForEditing(record: InventoryRecordEntity) {
        val master = uiState.value.productsByCode[record.productCode]
        _inventoryDraft.value = InventoryDraftState(
            editingRecordId = record.id,
            selectedBranchCode = record.branchCode,
            recordedDateIso = record.recordedDate,
            itemCodeInput = record.productCode,
            itemDescriptionInput = record.itemDescription,
            supplierCategoryInput = master?.supplierCategory.orEmpty(),
            categoryTouched = false,
            pastInventoryInput = record.pastInventory.toString(),
            newInventoryInput = record.newInventory.toString(),
            soldPcsInput = record.soldPcs.toString(),
            recognizedProduct = master,
            autoRetrievedPastInventory = null
        )
        viewModelScope.launch {
            _events.emit(UiEvent.NavigateToTab("inventory"))
        }
    }

    fun cancelInventoryEditing() {
        val branch = _inventoryDraft.value.selectedBranchCode
        _inventoryDraft.value = InventoryDraftState(selectedBranchCode = branch)
    }

    fun saveInventoryEntry() {
        val d = _inventoryDraft.value
        val code = d.itemCodeInput.trim().uppercase()
        val supplier = SupplierCatalog.normalize(d.supplierCategoryInput)
        val past = d.pastInventoryInput.trim().toIntOrNull()
        val soldInputNum = d.soldPcsInput.trim().toIntOrNull()
        val actualInputNum = d.newInventoryInput.trim().toIntOrNull()

        if (code.isEmpty()) {
            _inventoryDraft.update { it.copy(validationError = "Enter an Item Code (e.g. K3511-BK).") }
            return
        }
        if (supplier.isEmpty()) {
            _inventoryDraft.update {
                it.copy(validationError = "Supplier is required! Select Accupoint System Inc, SOHO Consolidated Corp, or another supplier.")
            }
            return
        }
        if (past == null) {
            _inventoryDraft.update { it.copy(validationError = "Enter a valid Past Quantity integer.") }
            return
        }
        val finalActual = actualInputNum ?: soldInputNum?.let { past - it }
        if (finalActual == null) {
            _inventoryDraft.update { it.copy(validationError = "Enter Qty Actual or Sold Pcs.") }
            return
        }
        val finalSold = soldInputNum ?: maxOf(0, past - finalActual)

        viewModelScope.launch {
            _inventoryDraft.update { it.copy(isSaving = true, validationError = null) }
            when (
                val res = repository.saveInventoryEntry(
                    editingRecordId = d.editingRecordId,
                    branchCode = d.selectedBranchCode,
                    rawProductCode = code,
                    rawDescription = d.itemDescriptionInput,
                    rawSupplierCategory = supplier,
                    allowClearCategory = d.categoryTouched,
                    recordedDate = d.recordedDateIso,
                    pastInventory = past,
                    newInventory = finalActual,
                    soldPcs = finalSold
                )
            ) {
                is SaveInventoryResult.Success -> {
                    _inventoryDraft.value = InventoryDraftState(
                        selectedBranchCode = d.selectedBranchCode,
                        recordedDateIso = d.recordedDateIso
                    )
                    _events.emit(
                        UiEvent.ShowMessage(
                            if (res.isUpdate) {
                                "Updated $code: Qty Actual $finalActual is now baseline Past Quantity."
                            } else {
                                "Saved $code (Qty Actual: $finalActual • Sold: $finalSold pcs)."
                            }
                        )
                    )
                }

                is SaveInventoryResult.Error -> {
                    _inventoryDraft.update { it.copy(isSaving = false, validationError = res.message) }
                }
            }
        }
    }

    fun updateInventorySearchQuery(query: String) {
        _inventorySearchQuery.value = query
    }

    fun updateInventoryCategoryFilter(category: String?) {
        _inventoryCategoryFilter.value = category
    }

    fun requestDeleteInventory(record: InventoryRecordEntity) {
        _pendingDeleteInventory.value = record
    }

    fun cancelDeleteInventory() {
        _pendingDeleteInventory.value = null
    }

    fun confirmDeleteInventory() {
        val target = _pendingDeleteInventory.value ?: return
        _pendingDeleteInventory.value = null
        viewModelScope.launch {
            repository.deleteInventoryRecord(target.id)
            if (_inventoryDraft.value.editingRecordId == target.id) {
                cancelInventoryEditing()
            }
            _events.emit(UiEvent.ShowMessage("Inventory record deleted."))
        }
    }

    // --- End-of-Month (EOM) Inventory Actions (Blanko & Pass Inventory Qty) ---

    fun selectEomBranch(branchCode: String) {
        _eomDraft.update {
            it.copy(selectedBranchCode = branchCode, actualCountsByCode = emptyMap(), soldPcsByCode = emptyMap())
        }
    }

    fun selectEomMonth(yearMonth: String) {
        _eomDraft.update {
            it.copy(selectedYearMonth = yearMonth, actualCountsByCode = emptyMap(), soldPcsByCode = emptyMap())
        }
    }

    fun selectEomDate(isoDate: String) {
        _eomDraft.update {
            it.copy(
                eomDateIso = isoDate,
                selectedYearMonth = Formatters.yearMonthOf(isoDate)
            )
        }
    }

    fun selectEomSupplierFilter(supplier: String?) {
        _eomDraft.update { it.copy(supplierFilter = supplier) }
    }

    fun onEomActualCountChanged(productCode: String, rawValue: String) {
        val cleaned = filterSignedInt(rawValue)
        val past = uiState.value.eomDisplayRows.firstOrNull { it.productCode == productCode }?.pastQty ?: 0
        val parsedActual = cleaned.toIntOrNull()
        _eomDraft.update { current ->
            val nextSoldMap = if (cleaned.isEmpty()) {
                current.soldPcsByCode - productCode
            } else if (parsedActual != null) {
                current.soldPcsByCode + (productCode to maxOf(0, past - parsedActual).toString())
            } else {
                current.soldPcsByCode
            }
            current.copy(
                actualCountsByCode = current.actualCountsByCode + (productCode to cleaned),
                soldPcsByCode = nextSoldMap
            )
        }
    }

    fun onEomSoldPcsChanged(productCode: String, rawValue: String) {
        val digits = rawValue.filter { it.isDigit() }
        val past = uiState.value.eomDisplayRows.firstOrNull { it.productCode == productCode }?.pastQty ?: 0
        val parsedSold = digits.toIntOrNull()
        _eomDraft.update { current ->
            val nextActualMap = if (digits.isEmpty()) {
                current.actualCountsByCode - productCode
            } else if (parsedSold != null) {
                current.actualCountsByCode + (productCode to (past - parsedSold).toString())
            } else {
                current.actualCountsByCode
            }
            current.copy(
                soldPcsByCode = current.soldPcsByCode + (productCode to digits),
                actualCountsByCode = nextActualMap
            )
        }
    }

    fun prefillEomActualsFromPast() {
        val rows = uiState.value.eomDisplayRows
        val filledActuals = mutableMapOf<String, String>()
        val filledSold = mutableMapOf<String, String>()
        for (row in rows) {
            val currentActual = _eomDraft.value.actualCountsByCode[row.productCode]
            val currentSold = _eomDraft.value.soldPcsByCode[row.productCode]
            val actual = currentActual?.toIntOrNull()
                ?: currentSold?.toIntOrNull()?.let { row.pastQty - it }
                ?: row.savedActualQty
                ?: row.pastQty
            val sold = currentSold?.toIntOrNull()
                ?: row.savedSoldPcs
                ?: maxOf(0, row.pastQty - actual)
            filledActuals[row.productCode] = actual.toString()
            filledSold[row.productCode] = sold.toString()
        }
        _eomDraft.update {
            it.copy(actualCountsByCode = filledActuals, soldPcsByCode = filledSold)
        }
    }

    fun exportEomBlankoPdf(context: Context, shareDirectly: Boolean) {
        val state = uiState.value
        val d = state.eomDraft
        val rows = state.eomDisplayRows.map {
            EomExportRow(
                itemCode = it.productCode,
                itemDescription = it.itemDescription,
                supplierCategory = it.supplierCategory,
                pastQty = it.pastQty,
                actualQty = null,
                soldPcs = 0
            )
        }
        if (rows.isEmpty()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("No items available to export Blanko sheet.", isError = true))
            }
            return
        }
        val branch = state.branchesByCode[d.selectedBranchCode] ?: BranchCatalog.defaultByCode(d.selectedBranchCode)
        val bytes = ExportManager.buildEomBlankoPdfBytes(
            branch = branch,
            yearMonth = d.selectedYearMonth,
            asOfDateIso = d.eomDateIso,
            supplierFilter = d.supplierFilter,
            rows = rows
        )
        val fileName = "MY_SALE_REPORT_EOM_Blanko_${branch.code}_${d.selectedYearMonth}.pdf"
        if (shareDirectly) {
            ExportManager.shareFileBytes(context, fileName, "application/pdf", bytes, "Share EOM Blanko Sheet PDF")
        } else {
            _pendingFileSave.value = PendingFileSave(fileName, "application/pdf", bytes)
        }
    }

    fun saveAndExportEomPassPdf(context: Context, shareDirectly: Boolean, alsoExportPdf: Boolean = true) {
        val state = uiState.value
        val d = state.eomDraft
        val rows = state.eomDisplayRows
        if (rows.isEmpty()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("No items available for End-of-Month count.", isError = true))
            }
            return
        }
        val inputs = rows.map { row ->
            val enteredActual = d.actualCountsByCode[row.productCode]?.trim()?.toIntOrNull()
            val enteredSold = d.soldPcsByCode[row.productCode]?.trim()?.toIntOrNull()
            val actual = enteredActual ?: enteredSold?.let { row.pastQty - it } ?: row.savedActualQty ?: row.pastQty
            val sold = enteredSold ?: maxOf(0, row.pastQty - actual)
            EomCountInput(
                productCode = row.productCode,
                itemDescription = row.itemDescription,
                supplierCategory = row.supplierCategory,
                pastQty = row.pastQty,
                actualQty = actual,
                soldPcs = sold
            )
        }
        viewModelScope.launch {
            _eomDraft.update { it.copy(isSaving = true) }
            when (
                val res = repository.saveEomInventorySnapshot(
                    branchCode = d.selectedBranchCode,
                    yearMonth = d.selectedYearMonth,
                    eomDate = d.eomDateIso,
                    items = inputs
                )
            ) {
                is SaveEomResult.Success -> {
                    _eomDraft.update { it.copy(isSaving = false) }
                    if (alsoExportPdf) {
                        val branch = state.branchesByCode[d.selectedBranchCode]
                            ?: BranchCatalog.defaultByCode(d.selectedBranchCode)
                        val exportRows = inputs.map {
                            EomExportRow(
                                itemCode = it.productCode,
                                itemDescription = it.itemDescription,
                                supplierCategory = it.supplierCategory,
                                pastQty = it.pastQty,
                                actualQty = it.actualQty,
                                soldPcs = it.soldPcs
                            )
                        }
                        val bytes = ExportManager.buildEomPassInventoryPdfBytes(
                            branch = branch,
                            yearMonth = d.selectedYearMonth,
                            asOfDateIso = d.eomDateIso,
                            supplierFilter = d.supplierFilter,
                            rows = exportRows
                        )
                        val fileName = "MY_SALE_REPORT_EOM_Pass_Inventory_${branch.code}_${d.selectedYearMonth}.pdf"
                        if (shareDirectly) {
                            ExportManager.shareFileBytes(
                                context,
                                fileName,
                                "application/pdf",
                                bytes,
                                "Share EOM Pass Inventory Qty PDF"
                            )
                        } else {
                            _pendingFileSave.value = PendingFileSave(fileName, "application/pdf", bytes)
                        }
                    }
                    _events.emit(UiEvent.ShowMessage("Saved EOM counts for ${res.savedCount} item(s). Qty Actual is now the next Past Quantity."))
                }

                is SaveEomResult.Error -> {
                    _eomDraft.update { it.copy(isSaving = false) }
                    _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                }
            }
        }
    }

    // --- Delivery (DR) Actions ---

    fun selectDeliveryBranch(branchCode: String) {
        _deliveryDraft.update { it.copy(selectedBranchCode = branchCode, validationError = null) }
    }

    fun selectDeliveryDate(isoDate: String) {
        _deliveryDraft.update { it.copy(deliveryDateIso = isoDate, validationError = null) }
    }

    fun selectDeliveryType(type: String) {
        _deliveryDraft.update { it.copy(deliveryType = type, validationError = null) }
    }

    fun onDrNumberChanged(value: String) {
        _deliveryDraft.update { it.copy(drNumberInput = value.uppercase(), validationError = null) }
    }

    fun onDeliveryProductCodeChanged(value: String) {
        val normalized = value.uppercase()
        val trimmed = normalized.trim()
        val master = uiState.value.productsByCode[trimmed]
        _deliveryDraft.update { current ->
            current.copy(
                productCodeInput = normalized,
                itemDescriptionInput = if (master != null && master.description.isNotBlank()) master.description else current.itemDescriptionInput,
                supplierCategoryInput = if (!current.supplierTouched && master != null && master.supplierCategory.isNotBlank()) {
                    master.supplierCategory
                } else if (trimmed.isEmpty() && !current.supplierTouched) {
                    ""
                } else {
                    current.supplierCategoryInput
                },
                validationError = null
            )
        }
    }

    fun onDeliveryBarcodeScanned(rawBarcode: String) {
        val code = rawBarcode.trim().uppercase()
        if (code.isNotEmpty()) {
            onDeliveryProductCodeChanged(code)
        }
    }

    fun onDeliveryDescriptionChanged(value: String) {
        _deliveryDraft.update { it.copy(itemDescriptionInput = value, validationError = null) }
    }

    fun onDeliverySupplierSelected(supplier: String) {
        val normalized = SupplierCatalog.normalize(supplier)
        _deliveryDraft.update { current ->
            val next = if (current.supplierCategoryInput == normalized) "" else normalized
            current.copy(
                supplierCategoryInput = next,
                supplierTouched = true,
                validationError = null
            )
        }
    }

    fun onDeliveryQuantityChanged(value: String) {
        val digits = value.filter { it.isDigit() }
        _deliveryDraft.update { it.copy(quantityInput = digits, validationError = null) }
    }

    fun onDeliveryNotesChanged(value: String) {
        _deliveryDraft.update { it.copy(notesInput = value, validationError = null) }
    }

    fun saveDeliveryEntry() {
        val d = _deliveryDraft.value
        val drNo = d.drNumberInput.trim().uppercase()
        val code = d.productCodeInput.trim().uppercase()
        val supplier = SupplierCatalog.normalize(d.supplierCategoryInput)
        val qty = d.quantityInput.trim().toIntOrNull()

        if (drNo.isEmpty()) {
            _deliveryDraft.update { it.copy(validationError = "Enter the Delivery Receipt (DR No.).") }
            return
        }
        if (code.isEmpty()) {
            _deliveryDraft.update { it.copy(validationError = "Enter the delivered Item Code / SKU.") }
            return
        }
        if (supplier.isEmpty()) {
            _deliveryDraft.update {
                it.copy(validationError = "Supplier selection is required (Accupoint System Inc or SOHO Consolidated Corp).")
            }
            return
        }
        if (qty == null || qty <= 0) {
            _deliveryDraft.update { it.copy(validationError = "Enter a valid delivered quantity (> 0).") }
            return
        }

        viewModelScope.launch {
            _deliveryDraft.update { it.copy(isSaving = true, validationError = null) }
            when (
                val res = repository.saveDeliveryEntry(
                    branchCode = d.selectedBranchCode,
                    rawDrNumber = drNo,
                    deliveryDate = d.deliveryDateIso,
                    deliveryType = d.deliveryType,
                    rawProductCode = code,
                    rawDescription = d.itemDescriptionInput,
                    rawSupplierCategory = supplier,
                    quantity = qty,
                    notes = d.notesInput
                )
            ) {
                is SaveDeliveryResult.Success -> {
                    // Keep DR No., branch, date, and type so multi-item DR encoding is fast!
                    _deliveryDraft.value = DeliveryDraftState(
                        selectedBranchCode = d.selectedBranchCode,
                        drNumberInput = drNo,
                        deliveryDateIso = d.deliveryDateIso,
                        deliveryType = d.deliveryType
                    )
                    _events.emit(
                        UiEvent.ShowMessage(
                            "DR $drNo saved for ${d.selectedBranchCode}: $code stock ${res.previousStock} → ${res.updatedStock}."
                        )
                    )
                }

                is SaveDeliveryResult.Error -> {
                    _deliveryDraft.update { it.copy(isSaving = false, validationError = res.message) }
                }
            }
        }
    }

    fun updateDeliveryFilterBranch(branchCode: String?) {
        _deliveryFilter.update { it.copy(branchCodeFilter = branchCode) }
    }

    fun updateDeliverySearchQuery(query: String) {
        _deliveryFilter.update { it.copy(drSearchQuery = query) }
    }

    fun requestDeleteDelivery(delivery: DeliveryRecordEntity) {
        _pendingDeleteDelivery.value = delivery
    }

    fun cancelDeleteDelivery() {
        _pendingDeleteDelivery.value = null
    }

    fun confirmDeleteDelivery() {
        val target = _pendingDeleteDelivery.value ?: return
        _pendingDeleteDelivery.value = null
        viewModelScope.launch {
            repository.deleteDeliveryRecord(target.id)
            _events.emit(UiEvent.ShowMessage("Deleted DR ${target.drNumber} entry and adjusted branch stock."))
        }
    }

    fun exportDeliveryLogPdf(context: Context, shareDirectly: Boolean) {
        val state = uiState.value
        val entries = state.filteredDeliveries
        if (entries.isEmpty()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("No DR entries match the current filter.", isError = true))
            }
            return
        }
        val branch = state.deliveryFilter.branchCodeFilter?.let {
            state.branchesByCode[it] ?: BranchCatalog.defaultByCode(it)
        }
        val bytes = ExportManager.buildDeliveryLogPdfBytes(
            branchFilter = branch,
            drSearchQuery = state.deliveryFilter.drSearchQuery,
            deliveries = entries,
            branchesByCode = state.branchesByCode
        )
        val scope = state.deliveryFilter.branchCodeFilter ?: "ALL"
        val fileName = "MY_SALE_REPORT_Delivery_DR_Log_${scope}_${Formatters.todayIsoManila()}.pdf"
        if (shareDirectly) {
            ExportManager.shareFileBytes(context, fileName, "application/pdf", bytes, "Share Delivery DR Log PDF")
        } else {
            _pendingFileSave.value = PendingFileSave(fileName, "application/pdf", bytes)
        }
    }

    // --- Shared Product Masterlist Actions ---

    fun updateProductSearchQuery(query: String) {
        _productSearchQuery.value = query
    }

    fun updateProductCategoryFilter(category: String?) {
        _productCategoryFilter.value = category
    }

    fun addManualMasterProduct(
        code: String,
        description: String,
        supplierCategory: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repository.addProductManually(code, description, supplierCategory)) {
                is SaveProductResult.Success -> {
                    onSuccess()
                    _events.emit(UiEvent.ShowMessage("Added ${res.product.productCode} to Masterlist."))
                }
                is SaveProductResult.DuplicateCode -> {
                    onError("Item Code ${res.existing.productCode} already exists in Masterlist.")
                }
                is SaveProductResult.Error -> {
                    onError(res.message)
                }
            }
        }
    }

    fun editMasterProduct(
        originalCode: String,
        newCode: String,
        newDescription: String,
        supplierCategory: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (
                val res = repository.editProductInMasterlist(
                    originalCode = originalCode,
                    newRawCode = newCode,
                    newRawDescription = newDescription,
                    newRawSupplierCategory = supplierCategory
                )
            ) {
                is SaveProductResult.Success -> {
                    onSuccess()
                    _events.emit(UiEvent.ShowMessage("Updated ${res.product.productCode} in Masterlist."))
                }
                is SaveProductResult.DuplicateCode -> {
                    onError("Item Code ${res.existing.productCode} already exists.")
                }
                is SaveProductResult.Error -> {
                    onError(res.message)
                }
            }
        }
    }

    fun requestDeleteProduct(product: ProductMasterEntity) {
        _pendingDeleteProduct.value = product
    }

    fun cancelDeleteProduct() {
        _pendingDeleteProduct.value = null
    }

    fun confirmDeleteProduct() {
        val target = _pendingDeleteProduct.value ?: return
        _pendingDeleteProduct.value = null
        viewModelScope.launch {
            repository.deleteProductFromMasterlist(target.productCode)
            _events.emit(UiEvent.ShowMessage("Removed ${target.productCode} from Masterlist."))
        }
    }

    // --- Report Preview & Deletion ---

    fun openReportPreview(reportId: Long) {
        _previewReportId.value = reportId
    }

    fun closeReportPreview() {
        _previewReportId.value = null
    }

    fun requestDeleteReport(reportWithItems: DailyReportWithItems) {
        _pendingDeleteReport.value = reportWithItems
    }

    fun cancelDeleteReport() {
        _pendingDeleteReport.value = null
    }

    fun confirmDeleteReport() {
        val target = _pendingDeleteReport.value ?: return
        _pendingDeleteReport.value = null
        viewModelScope.launch {
            repository.deleteReport(target.report.id)
            if (_previewReportId.value == target.report.id) {
                _previewReportId.value = null
            }
            if (_draft.value.editingReportId == target.report.id) {
                startNewReport(target.report.branchCode)
            }
            checkDuplicateForDraft(
                _draft.value.selectedBranchCode,
                _draft.value.reportDateIso,
                _draft.value.editingReportId
            )
            _events.emit(UiEvent.ShowMessage("Sales report deleted and inventory adjusted."))
        }
    }

    // --- History & Analytics Filters ---

    fun updateHistorySearch(query: String) {
        _historyFilter.update { it.copy(searchQuery = query) }
    }

    fun updateHistoryBranchFilter(branchCode: String?) {
        _historyFilter.update { it.copy(branchCodeFilter = branchCode) }
    }

    fun updateHistoryMonthFilter(yearMonth: String?) {
        _historyFilter.update { it.copy(yearMonthFilter = yearMonth) }
    }

    fun updateHistoryExactDateFilter(isoDate: String?) {
        _historyFilter.update { it.copy(exactDateIsoFilter = isoDate) }
    }

    fun clearHistoryFilters() {
        _historyFilter.value = HistoryFilterState()
    }

    fun updateInventoryHistorySearch(query: String) {
        _inventoryHistoryFilter.update { it.copy(searchQuery = query) }
    }

    fun updateInventoryHistoryBranch(branchCode: String?) {
        _inventoryHistoryFilter.update { it.copy(branchCodeFilter = branchCode) }
    }

    fun updateInventoryHistoryMonth(yearMonth: String?) {
        _inventoryHistoryFilter.update { it.copy(yearMonthFilter = yearMonth) }
    }

    fun updateInventoryHistoryExactDate(isoDate: String?) {
        _inventoryHistoryFilter.update { it.copy(exactDateIsoFilter = isoDate) }
    }

    fun clearInventoryHistoryFilters() {
        _inventoryHistoryFilter.value = InventoryHistoryFilterState()
    }

    fun updateAnalyticsBranchFilter(branchCode: String?) {
        _analyticsFilter.update { it.copy(branchCodeFilter = branchCode) }
    }

    fun updateAnalyticsTimeframe(timeframe: ProductTimeframe) {
        _analyticsFilter.update { it.copy(timeframe = timeframe) }
    }

    fun updateAnalyticsSortBy(sortBy: ProductSortBy) {
        _analyticsFilter.update { it.copy(sortBy = sortBy) }
    }

    // --- Exports, Sharing & JSON Backup/Restore ---

    fun copyFormattedReport(context: Context, reportWithItems: DailyReportWithItems) {
        val state = uiState.value
        val branch = state.branchesByCode[reportWithItems.report.branchCode]
            ?: BranchCatalog.defaultByCode(reportWithItems.report.branchCode)
        val mtd = state.dashboard.mtdByReportId[reportWithItems.report.id]
            ?: SalesAnalyticsEngine.computeBranchMtdCentavos(
                state.allReports,
                branch.code,
                reportWithItems.report.reportDate
            )
        val text = Formatters.generateDailyReportText(reportWithItems, branch, mtd)
        ExportManager.copyTextToClipboard(context, "MY SALE REPORT - Daily Sales", text)
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Report copied! Ready to paste in Messenger or Viber."))
        }
    }

    fun shareFormattedReportText(context: Context, reportWithItems: DailyReportWithItems) {
        val state = uiState.value
        val branch = state.branchesByCode[reportWithItems.report.branchCode]
            ?: BranchCatalog.defaultByCode(reportWithItems.report.branchCode)
        val mtd = state.dashboard.mtdByReportId[reportWithItems.report.id]
            ?: SalesAnalyticsEngine.computeBranchMtdCentavos(
                state.allReports,
                branch.code,
                reportWithItems.report.reportDate
            )
        val text = Formatters.generateDailyReportText(reportWithItems, branch, mtd)
        ExportManager.sharePlainText(
            context = context,
            title = "MY SALE REPORT - ${branch.code}",
            text = text
        )
    }

    fun exportDailyReportPdf(
        context: Context,
        reportWithItems: DailyReportWithItems,
        shareDirectly: Boolean
    ) {
        val state = uiState.value
        val branch = state.branchesByCode[reportWithItems.report.branchCode]
            ?: BranchCatalog.defaultByCode(reportWithItems.report.branchCode)
        val mtd = state.dashboard.mtdByReportId[reportWithItems.report.id]
            ?: SalesAnalyticsEngine.computeBranchMtdCentavos(
                state.allReports,
                branch.code,
                reportWithItems.report.reportDate
            )
        val bytes = ExportManager.buildDailyReportPdfBytes(
            reportWithItems = reportWithItems,
            branch = branch,
            mtdSalesCentavos = mtd,
            productsByCode = state.productsByCode
        )
        val fileName = "MY_SALE_REPORT_Daily_${branch.code}_${reportWithItems.report.reportDate}.pdf"
        if (shareDirectly) {
            ExportManager.shareFileBytes(
                context = context,
                fileName = fileName,
                mimeType = "application/pdf",
                bytes = bytes,
                chooserTitle = "Share Daily Sales Report PDF"
            )
        } else {
            _pendingFileSave.value = PendingFileSave(fileName, "application/pdf", bytes)
        }
    }

    fun exportMonthlySummaryPdf(
        context: Context,
        yearMonth: String,
        branchCode: String?,
        shareDirectly: Boolean
    ) {
        exportCategoryPdf(
            context = context,
            category = SalesPdfCategory.MTD,
            yearMonth = yearMonth,
            exactDateIso = null,
            branchCode = branchCode,
            shareDirectly = shareDirectly
        )
    }

    fun exportCategoryPdf(
        context: Context,
        category: SalesPdfCategory,
        yearMonth: String,
        exactDateIso: String? = null,
        branchCode: String? = null,
        shareDirectly: Boolean = false
    ) {
        val state = uiState.value
        val branch = branchCode?.let { state.branchesByCode[it] ?: BranchCatalog.defaultByCode(it) }
        val bytes = ExportManager.buildCategoryPdfBytes(
            category = category,
            yearMonth = yearMonth,
            exactDateIso = exactDateIso,
            branchFilter = branch,
            allReports = state.allReports,
            branchesByCode = state.branchesByCode,
            productsByCode = state.productsByCode
        )
        val scopeSuffix = branchCode ?: "ALL"
        val dateSuffix = exactDateIso ?: yearMonth
        val fileName = "MY_SALE_REPORT_${category.fileSlug}_${scopeSuffix}_$dateSuffix.pdf"
        if (shareDirectly) {
            ExportManager.shareFileBytes(
                context = context,
                fileName = fileName,
                mimeType = "application/pdf",
                bytes = bytes,
                chooserTitle = "Share ${category.label} PDF"
            )
        } else {
            _pendingFileSave.value = PendingFileSave(fileName, "application/pdf", bytes)
        }
    }

    fun exportCsv(context: Context, shareDirectly: Boolean) {
        val state = uiState.value
        if (state.allReports.isEmpty()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("No sales reports to export yet.", isError = true))
            }
            return
        }
        val bytes = ExportManager.buildCsvBytes(
            reports = state.allReports,
            branchesByCode = state.branchesByCode,
            mtdByReportId = state.dashboard.mtdByReportId
        )
        val fileName = "MY_SALE_REPORT_Sales_${Formatters.todayIsoManila()}.csv"
        if (shareDirectly) {
            ExportManager.shareFileBytes(
                context = context,
                fileName = fileName,
                mimeType = "text/csv",
                bytes = bytes,
                chooserTitle = "Share Sales CSV"
            )
        } else {
            _pendingFileSave.value = PendingFileSave(fileName, "text/csv", bytes)
        }
    }

    fun exportInventorySheet(
        context: Context,
        format: InventoryExportFormat,
        shareDirectly: Boolean
    ) {
        val state = uiState.value
        val rows = state.activeBranchInventoryTable.map {
            InventoryExportRow(
                itemCode = it.itemCode,
                itemDescription = it.itemDescription,
                pastInventory = it.pastInventory,
                newInventory = it.newInventory,
                soldPcs = it.soldPcs,
                supplierCategory = it.supplierCategory
            )
        }
        if (rows.isEmpty()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("No inventory items to export for this branch.", isError = true))
            }
            return
        }
        val branchCode = state.inventoryDraft.selectedBranchCode
        val branch = state.branchesByCode[branchCode] ?: BranchCatalog.defaultByCode(branchCode)
        val dateIso = state.inventoryDraft.recordedDateIso

        val (fileName, mimeType, bytes) = when (format) {
            InventoryExportFormat.PDF -> Triple(
                "MY_SALE_REPORT_Inventory_${branchCode}_$dateIso.pdf",
                "application/pdf",
                ExportManager.buildInventoryPdfBytes(branch, dateIso, rows)
            )
            InventoryExportFormat.XLSX -> Triple(
                "MY_SALE_REPORT_Inventory_${branchCode}_$dateIso.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                ExportManager.buildInventoryXlsxBytes(branch, rows)
            )
            InventoryExportFormat.CSV -> Triple(
                "MY_SALE_REPORT_Inventory_${branchCode}_$dateIso.csv",
                "text/csv",
                ExportManager.buildInventoryCsvBytes(rows)
            )
        }

        if (shareDirectly) {
            ExportManager.shareFileBytes(
                context = context,
                fileName = fileName,
                mimeType = mimeType,
                bytes = bytes,
                chooserTitle = "Share Inventory Sheet (${format.name})"
            )
        } else {
            _pendingFileSave.value = PendingFileSave(fileName, mimeType, bytes)
        }
    }

    fun requestBackupJsonSave() {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            val bytes = json.toByteArray(Charsets.UTF_8)
            val fileName = "MY_SALE_REPORT_Backup_${Formatters.todayIsoManila()}.json"
            _pendingFileSave.value = PendingFileSave(fileName, "application/json", bytes)
        }
    }

    fun shareBackupJson(context: Context) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            val bytes = json.toByteArray(Charsets.UTF_8)
            val fileName = "MY_SALE_REPORT_Backup_${Formatters.todayIsoManila()}.json"
            ExportManager.shareFileBytes(
                context = context,
                fileName = fileName,
                mimeType = "application/json",
                bytes = bytes,
                chooserTitle = "Share MY SALE REPORT Backup JSON"
            )
        }
    }

    fun completePendingFileSave(context: Context, uri: Uri?) {
        val pending = _pendingFileSave.value
        _pendingFileSave.value = null
        if (pending == null || uri == null) return
        viewModelScope.launch {
            val result = ExportManager.writeBytesToUri(context, uri, pending.bytes)
            if (result.isSuccess) {
                _events.emit(UiEvent.ShowMessage("Saved ${pending.suggestedFileName}"))
            } else {
                _events.emit(
                    UiEvent.ShowMessage(
                        result.exceptionOrNull()?.message ?: "Failed to save file.",
                        isError = true
                    )
                )
            }
        }
    }

    fun restoreFromBackupUri(context: Context, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val readResult = ExportManager.readTextFromUri(context, uri)
            val jsonText = readResult.getOrElse {
                _events.emit(UiEvent.ShowMessage("Unable to read backup file.", isError = true))
                return@launch
            }
            when (val restoreResult = repository.restoreBackupJson(jsonText)) {
                is RestoreBackupResult.Success -> {
                    checkDuplicateForDraft(
                        _draft.value.selectedBranchCode,
                        _draft.value.reportDateIso,
                        _draft.value.editingReportId
                    )
                    _events.emit(
                        UiEvent.ShowMessage(
                            "Restored ${restoreResult.reportsRestored} reports, ${restoreResult.productsRestored} products, ${restoreResult.inventoryRestored} inventory, ${restoreResult.deliveriesRestored} DRs."
                        )
                    )
                }

                is RestoreBackupResult.Error -> {
                    _events.emit(UiEvent.ShowMessage(restoreResult.message, isError = true))
                }
            }
        }
    }
}
