package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.BranchCatalog
import com.example.ui.SalesViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AddSupplierDialog
import com.example.ui.components.DataToolsBottomSheet
import com.example.ui.components.DeleteDeliveryConfirmDialog
import com.example.ui.components.DeleteInventoryConfirmDialog
import com.example.ui.components.DeleteProductConfirmDialog
import com.example.ui.components.DeleteReportConfirmDialog
import com.example.ui.components.ReportOutputBottomSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BranchesScreen
import com.example.ui.screens.DailyReportScreen
import com.example.ui.screens.DeliveryCallbacks
import com.example.ui.screens.EomCallbacks
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ProductsMasterScreen
import com.example.ui.theme.CardInk
import com.example.ui.theme.CardLime
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NbsSalesMonitorTheme
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

sealed class NbsTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Home : NbsTab("home", "Home", Icons.Filled.Home, Icons.Outlined.Home)
    data object DailySales : NbsTab("report", "Sales", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline)
    data object Inventory : NbsTab("inventory", "Inventory", Icons.Filled.Inventory2, Icons.Outlined.Inventory2)
    data object Products : NbsTab("products", "Products", Icons.Filled.Category, Icons.Outlined.Category)
    data object Analytics : NbsTab("analytics", "Analytics", Icons.Filled.Analytics, Icons.Outlined.Analytics)
    data object History : NbsTab("history", "History", Icons.Filled.History, Icons.Outlined.History)

    companion object {
        val all = listOf(Home, DailySales, Inventory, Products, Analytics, History)
        const val ROUTE_BRANCHES = "branches"
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: SalesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            NbsSalesMonitorTheme {
                NbsSalesMonitorApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun NbsSalesMonitorApp(viewModel: SalesViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingFileSave by viewModel.pendingFileSave.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDataToolsSheet by remember { mutableStateOf(false) }
    var showAddSupplierDialog by remember { mutableStateOf(false) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        viewModel.completePendingFileSave(context, uri)
    }

    val restoreDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.restoreFromBackupUri(context, uri)
    }

    LaunchedEffect(pendingFileSave) {
        val pending = pendingFileSave
        if (pending != null) {
            createDocumentLauncher.launch(pending.suggestedFileName)
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short
                    )
                }
                is UiEvent.NavigateToTab -> {
                    navigateToTab(event.route)
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = NavyBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = NavySurface,
                    contentColor = TextPrimary,
                    actionColor = CardLime
                )
            }
        },
        bottomBar = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry?.destination
            NbsSixTabBottomBar(
                tabs = NbsTab.all,
                currentRouteHierarchy = { route ->
                    currentDestination?.hierarchy?.any { it.route == route } == true
                },
                onSelectTab = { tab -> navigateToTab(tab.route) }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = NbsTab.Home.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(NbsTab.Home.route) {
                    HomeScreen(
                        uiState = uiState,
                        onAddNewReport = {
                            viewModel.startNewReport()
                            navigateToTab(NbsTab.DailySales.route)
                        },
                        onOpenToolsSheet = { showDataToolsSheet = true },
                        onNavigateBranches = { navController.navigate(NbsTab.ROUTE_BRANCHES) },
                        onNavigateAnalytics = { navigateToTab(NbsTab.Analytics.route) },
                        onNavigateHistory = { navigateToTab(NbsTab.History.route) },
                        onViewReport = { viewModel.openReportPreview(it.report.id) },
                        onEditReport = { viewModel.loadReportForEditing(it) },
                        onDeleteReport = { viewModel.requestDeleteReport(it) }
                    )
                }

                composable(NbsTab.DailySales.route) {
                    DailyReportScreen(
                        uiState = uiState,
                        onSelectDate = viewModel::selectDraftDate,
                        onSelectBranch = viewModel::selectDraftBranch,
                        onProductCodeChanged = viewModel::onProductCodeChanged,
                        onSupplierSelected = viewModel::onDraftSupplierSelected,
                        onAddSupplierClick = { showAddSupplierDialog = true },
                        onQuantityChanged = viewModel::onQuantityChanged,
                        onUnitPriceChanged = viewModel::onUnitPriceChanged,
                        onAmountChanged = viewModel::onAmountChanged,
                        onAddOrUpdateItem = viewModel::addOrUpdateDraftItem,
                        onEditItem = viewModel::startEditingDraftItem,
                        onCancelEditItem = viewModel::cancelEditingDraftItem,
                        onDeleteItem = viewModel::deleteDraftItem,
                        onLoadExistingReport = viewModel::loadReportForEditing,
                        onResetNewReport = { viewModel.startNewReport() },
                        onNoSoldItemToday = viewModel::saveNoSoldItemReport,
                        onSaveReport = viewModel::saveCurrentDraftReport
                    )
                }

                composable(NbsTab.Inventory.route) {
                    InventoryScreen(
                        uiState = uiState,
                        onSelectBranch = viewModel::selectInventoryBranch,
                        onSelectDate = viewModel::selectInventoryDate,
                        onItemCodeChanged = viewModel::onInventoryItemCodeChanged,
                        onBarcodeScanned = viewModel::onBarcodeScanned,
                        onDescriptionChanged = viewModel::onInventoryDescriptionChanged,
                        onCategorySelected = viewModel::onInventorySupplierCategorySelected,
                        onAddSupplierClick = { showAddSupplierDialog = true },
                        onPastInventoryChanged = viewModel::onInventoryPastChanged,
                        onNewInventoryChanged = viewModel::onInventoryNewChanged,
                        onSoldPcsChanged = viewModel::onInventorySoldPcsChanged,
                        onSaveInventoryEntry = viewModel::saveInventoryEntry,
                        onCancelEdit = viewModel::cancelInventoryEditing,
                        onSearchChanged = viewModel::updateInventorySearchQuery,
                        onCategoryFilterChanged = viewModel::updateInventoryCategoryFilter,
                        onStartNewCountForRow = viewModel::startNewCountForRow,
                        onEditRecord = viewModel::loadInventoryRecordForEditing,
                        onDeleteRecord = viewModel::requestDeleteInventory,
                        onExportInventory = { format, shareDirectly ->
                            viewModel.exportInventorySheet(context, format, shareDirectly)
                        },
                        eomCallbacks = EomCallbacks(
                            onSelectBranch = viewModel::selectEomBranch,
                            onSelectMonth = viewModel::selectEomMonth,
                            onSelectDate = viewModel::selectEomDate,
                            onSelectSupplierFilter = viewModel::selectEomSupplierFilter,
                            onActualCountChanged = viewModel::onEomActualCountChanged,
                            onSoldPcsChanged = viewModel::onEomSoldPcsChanged,
                            onPrefillFromPast = viewModel::prefillEomActualsFromPast,
                            onExportBlankoPdf = { share -> viewModel.exportEomBlankoPdf(context, share) },
                            onSaveAndExportPassPdf = { share, alsoPdf ->
                                viewModel.saveAndExportEomPassPdf(context, share, alsoPdf)
                            }
                        ),
                        deliveryCallbacks = DeliveryCallbacks(
                            onSelectBranch = viewModel::selectDeliveryBranch,
                            onSelectDate = viewModel::selectDeliveryDate,
                            onSelectType = viewModel::selectDeliveryType,
                            onDrNumberChanged = viewModel::onDrNumberChanged,
                            onProductCodeChanged = viewModel::onDeliveryProductCodeChanged,
                            onDescriptionChanged = viewModel::onDeliveryDescriptionChanged,
                            onSupplierSelected = viewModel::onDeliverySupplierSelected,
                            onAddSupplierClick = { showAddSupplierDialog = true },
                            onQuantityChanged = viewModel::onDeliveryQuantityChanged,
                            onNotesChanged = viewModel::onDeliveryNotesChanged,
                            onSaveDelivery = viewModel::saveDeliveryEntry,
                            onFilterBranchChanged = viewModel::updateDeliveryFilterBranch,
                            onSearchQueryChanged = viewModel::updateDeliverySearchQuery,
                            onDeleteDelivery = viewModel::requestDeleteDelivery,
                            onExportDeliveryPdf = { share -> viewModel.exportDeliveryLogPdf(context, share) }
                        ),
                        onDeliveryBarcodeScanned = viewModel::onDeliveryBarcodeScanned
                    )
                }

                composable(NbsTab.Products.route) {
                    ProductsMasterScreen(
                        uiState = uiState,
                        onSearchChanged = viewModel::updateProductSearchQuery,
                        onCategoryFilterChanged = viewModel::updateProductCategoryFilter,
                        onAddSupplierClick = { showAddSupplierDialog = true },
                        onAddManualProduct = viewModel::addManualMasterProduct,
                        onEditProduct = viewModel::editMasterProduct,
                        onDeleteProduct = viewModel::requestDeleteProduct
                    )
                }

                composable(NbsTab.ROUTE_BRANCHES) {
                    BranchesScreen(
                        uiState = uiState,
                        onCreateReportForBranch = { branchCode ->
                            viewModel.startNewReport(branchCode)
                            navigateToTab(NbsTab.DailySales.route)
                        },
                        onExportBranchMonthlyPdf = { ym, branchCode ->
                            viewModel.exportMonthlySummaryPdf(
                                context = context,
                                yearMonth = ym,
                                branchCode = branchCode,
                                shareDirectly = false
                            )
                        },
                        onViewReport = { viewModel.openReportPreview(it.report.id) },
                        onEditReport = { viewModel.loadReportForEditing(it) },
                        onDeleteReport = { viewModel.requestDeleteReport(it) }
                    )
                }

                composable(NbsTab.Analytics.route) {
                    AnalyticsScreen(
                        uiState = uiState,
                        onSelectBranchFilter = viewModel::updateAnalyticsBranchFilter,
                        onSelectTimeframe = viewModel::updateAnalyticsTimeframe,
                        onSelectSortBy = viewModel::updateAnalyticsSortBy,
                        onExportCategoryPdf = { category, ym, exactDate, branchCode, share ->
                            viewModel.exportCategoryPdf(
                                context = context,
                                category = category,
                                yearMonth = ym,
                                exactDateIso = exactDate,
                                branchCode = branchCode,
                                shareDirectly = share
                            )
                        },
                        onExportCsv = {
                            viewModel.exportCsv(context = context, shareDirectly = false)
                        }
                    )
                }

                composable(NbsTab.History.route) {
                    HistoryScreen(
                        uiState = uiState,
                        onSearchChanged = viewModel::updateHistorySearch,
                        onBranchFilterChanged = viewModel::updateHistoryBranchFilter,
                        onMonthFilterChanged = viewModel::updateHistoryMonthFilter,
                        onExactDateFilterChanged = viewModel::updateHistoryExactDateFilter,
                        onClearFilters = viewModel::clearHistoryFilters,
                        onInvSearchChanged = viewModel::updateInventoryHistorySearch,
                        onInvBranchFilterChanged = viewModel::updateInventoryHistoryBranch,
                        onInvMonthFilterChanged = viewModel::updateInventoryHistoryMonth,
                        onInvExactDateFilterChanged = viewModel::updateInventoryHistoryExactDate,
                        onClearInvFilters = viewModel::clearInventoryHistoryFilters,
                        onOpenDataTools = { showDataToolsSheet = true },
                        onViewReport = { viewModel.openReportPreview(it.report.id) },
                        onEditReport = { viewModel.loadReportForEditing(it) },
                        onDeleteReport = { viewModel.requestDeleteReport(it) },
                        onEditInventory = viewModel::loadInventoryRecordForEditing,
                        onDeleteInventory = viewModel::requestDeleteInventory,
                        onAddNewReport = {
                            viewModel.startNewReport()
                            navigateToTab(NbsTab.DailySales.route)
                        },
                        onNavigateInventory = { navigateToTab(NbsTab.Inventory.route) }
                    )
                }
            }
        }
    }

    val previewReport = uiState.previewReport
    if (previewReport != null) {
        val branch = uiState.branchesByCode[previewReport.report.branchCode]
            ?: BranchCatalog.defaultByCode(previewReport.report.branchCode)
        val mtd = uiState.dashboard.mtdByReportId[previewReport.report.id]
            ?: previewReport.report.totalAmountCentavos
        ReportOutputBottomSheet(
            reportWithItems = previewReport,
            branch = branch,
            mtdCentavos = mtd,
            onDismiss = viewModel::closeReportPreview,
            onCopyText = { viewModel.copyFormattedReport(context, previewReport) },
            onShareText = { viewModel.shareFormattedReportText(context, previewReport) },
            onSharePdf = { viewModel.exportDailyReportPdf(context, previewReport, shareDirectly = true) },
            onSavePdf = { viewModel.exportDailyReportPdf(context, previewReport, shareDirectly = false) },
            onEdit = { viewModel.loadReportForEditing(previewReport) },
            onDelete = { viewModel.requestDeleteReport(previewReport) }
        )
    }

    if (showDataToolsSheet) {
        DataToolsBottomSheet(
            availableMonths = uiState.availableYearMonths,
            branches = uiState.branches,
            onDismiss = { showDataToolsSheet = false },
            onExportCategoryPdf = { category, ym, exactDate, branchCode, share ->
                viewModel.exportCategoryPdf(
                    context = context,
                    category = category,
                    yearMonth = ym,
                    exactDateIso = exactDate,
                    branchCode = branchCode,
                    shareDirectly = share
                )
            },
            onExportCsv = { share ->
                viewModel.exportCsv(context, shareDirectly = share)
            },
            onSaveBackupJson = { viewModel.requestBackupJsonSave() },
            onShareBackupJson = { viewModel.shareBackupJson(context) },
            onRestoreBackupJson = {
                restoreDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        )
    }

    if (showAddSupplierDialog) {
        AddSupplierDialog(
            onDismiss = { showAddSupplierDialog = false },
            onConfirmAdd = viewModel::addSupplier
        )
    }

    val pendingDelete = uiState.pendingDeleteReport
    if (pendingDelete != null) {
        val branch = uiState.branchesByCode[pendingDelete.report.branchCode]
            ?: BranchCatalog.defaultByCode(pendingDelete.report.branchCode)
        DeleteReportConfirmDialog(
            reportWithItems = pendingDelete,
            branch = branch,
            onConfirm = viewModel::confirmDeleteReport,
            onDismiss = viewModel::cancelDeleteReport
        )
    }

    val pendingDeleteInv = uiState.pendingDeleteInventory
    if (pendingDeleteInv != null) {
        val branch = uiState.branchesByCode[pendingDeleteInv.branchCode]
            ?: BranchCatalog.defaultByCode(pendingDeleteInv.branchCode)
        DeleteInventoryConfirmDialog(
            record = pendingDeleteInv,
            branch = branch,
            onConfirm = viewModel::confirmDeleteInventory,
            onDismiss = viewModel::cancelDeleteInventory
        )
    }

    val pendingDeleteProd = uiState.pendingDeleteProduct
    if (pendingDeleteProd != null) {
        DeleteProductConfirmDialog(
            product = pendingDeleteProd,
            onConfirm = viewModel::confirmDeleteProduct,
            onDismiss = viewModel::cancelDeleteProduct
        )
    }

    val pendingDeleteDel = uiState.pendingDeleteDelivery
    if (pendingDeleteDel != null) {
        val branch = uiState.branchesByCode[pendingDeleteDel.branchCode]
            ?: BranchCatalog.defaultByCode(pendingDeleteDel.branchCode)
        DeleteDeliveryConfirmDialog(
            delivery = pendingDeleteDel,
            branch = branch,
            onConfirm = viewModel::confirmDeleteDelivery,
            onDismiss = viewModel::cancelDeleteDelivery
        )
    }
}

@Composable
private fun NbsSixTabBottomBar(
    tabs: List<NbsTab>,
    currentRouteHierarchy: (String) -> Boolean,
    onSelectTab: (NbsTab) -> Unit
) {
    Surface(
        color = NavySurface,
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = currentRouteHierarchy(tab.route)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp)
                        .testTag("nav_${tab.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) CardLime else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) CardInk else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = tab.label,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) CardLime else TextMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}
