package com.example.data.repository

import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportEntity
import com.example.data.local.DailyReportWithItems
import com.example.data.local.DailySaleItemEntity
import com.example.data.local.DeliveryRecordEntity
import com.example.data.local.EomInventoryRecordEntity
import com.example.data.local.InventoryRecordEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.SalesDao
import com.example.data.local.SupplierEntity
import com.example.domain.model.BranchCatalog
import com.example.domain.model.Formatters
import com.example.domain.model.SaleItemDraft
import com.example.domain.model.SupplierCatalog
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

sealed interface SaveReportResult {
    data class Success(
        val reportId: Long,
        val isUpdate: Boolean,
        val deductedItemsCount: Int = 0
    ) : SaveReportResult
    data class DuplicateConflict(val existingReport: DailyReportWithItems) : SaveReportResult
    data class Error(val message: String) : SaveReportResult
}

sealed interface SaveProductResult {
    data class Success(val product: ProductMasterEntity) : SaveProductResult
    data class DuplicateCode(val existing: ProductMasterEntity) : SaveProductResult
    data class Error(val message: String) : SaveProductResult
}

sealed interface SaveInventoryResult {
    data class Success(val recordId: Long, val isUpdate: Boolean) : SaveInventoryResult
    data class Error(val message: String) : SaveInventoryResult
}

sealed interface SaveSupplierResult {
    data class Success(val supplier: SupplierEntity) : SaveSupplierResult
    data class Error(val message: String) : SaveSupplierResult
}

sealed interface SaveDeliveryResult {
    data class Success(
        val deliveryId: Long,
        val previousStock: Int,
        val updatedStock: Int
    ) : SaveDeliveryResult
    data class Error(val message: String) : SaveDeliveryResult
}

sealed interface SaveEomResult {
    data class Success(val savedCount: Int) : SaveEomResult
    data class Error(val message: String) : SaveEomResult
}

data class EomCountInput(
    val productCode: String,
    val itemDescription: String,
    val supplierCategory: String,
    val pastQty: Int,
    val actualQty: Int,
    val soldPcs: Int = maxOf(0, pastQty - actualQty)
)

sealed interface RestoreBackupResult {
    data class Success(
        val reportsRestored: Int,
        val productsRestored: Int = 0,
        val inventoryRestored: Int = 0,
        val deliveriesRestored: Int = 0,
        val eomRestored: Int = 0
    ) : RestoreBackupResult
    data class Error(val message: String) : RestoreBackupResult
}

class SalesRepository(private val salesDao: SalesDao) {

    val branches: Flow<List<BranchEntity>> = salesDao.observeBranches()

    val suppliers: Flow<List<SupplierEntity>> = salesDao.observeSuppliers()

    val reportsWithItems: Flow<List<DailyReportWithItems>> = salesDao.observeAllReportsWithItems()

    val productMasterlist: Flow<List<ProductMasterEntity>> = salesDao.observeProductMasterlist()

    val inventoryRecords: Flow<List<InventoryRecordEntity>> = salesDao.observeAllInventoryRecords()

    val deliveryRecords: Flow<List<DeliveryRecordEntity>> = salesDao.observeAllDeliveries()

    val eomInventoryRecords: Flow<List<EomInventoryRecordEntity>> = salesDao.observeAllEomRecords()

    suspend fun ensureInitialBranchesAndSuppliers() {
        salesDao.insertBranches(BranchCatalog.initialBranches)
        salesDao.insertSuppliers(SupplierCatalog.initialSuppliers())
    }

    suspend fun ensureInitialBranches() {
        ensureInitialBranchesAndSuppliers()
    }

    suspend fun addSupplier(rawName: String): SaveSupplierResult {
        val normalized = SupplierCatalog.normalize(rawName)
        if (normalized.isEmpty()) {
            return SaveSupplierResult.Error("Enter a supplier name.")
        }
        ensureInitialBranchesAndSuppliers()
        val existing = salesDao.getSuppliersOnce().firstOrNull { it.name.equals(normalized, ignoreCase = true) }
        if (existing != null) {
            return SaveSupplierResult.Error("Supplier \"$normalized\" already exists.")
        }
        val entity = SupplierEntity(
            name = normalized,
            isDefault = false,
            createdAtMillis = System.currentTimeMillis()
        )
        salesDao.upsertSupplier(entity)
        return SaveSupplierResult.Success(entity)
    }

    suspend fun deleteCustomSupplier(name: String) {
        salesDao.deleteCustomSupplierByName(name)
    }

    suspend fun findReportByBranchAndDate(
        branchCode: String,
        reportDate: String
    ): DailyReportWithItems? {
        return salesDao.getReportByBranchAndDate(branchCode, reportDate)
    }

    suspend fun getReportById(reportId: Long): DailyReportWithItems? {
        return salesDao.getReportById(reportId)
    }

    /**
     * Automatically saves or updates a Product Code in the shared Product Masterlist,
     * preserving existing description, supplier category, and learned unit price unless updated.
     */
    suspend fun autoRegisterProductInMasterlist(
        rawCode: String,
        rawDescription: String? = null,
        rawSupplierCategory: String? = null,
        allowClearCategory: Boolean = false,
        unitPriceCentavos: Long? = null
    ): ProductMasterEntity? {
        val code = rawCode.trim().uppercase()
        if (code.isEmpty()) return null
        val desc = rawDescription?.trim().orEmpty()
        val cat = SupplierCatalog.normalize(rawSupplierCategory)
        val now = System.currentTimeMillis()
        val existing = salesDao.getProductByCode(code)
        val finalDesc = when {
            existing == null -> desc
            desc.isNotEmpty() -> desc
            else -> existing.description
        }
        val finalCat = when {
            existing == null -> cat
            allowClearCategory && rawSupplierCategory != null -> cat
            cat.isNotEmpty() -> cat
            else -> existing.supplierCategory
        }
        val finalUnitPrice = when {
            unitPriceCentavos != null && unitPriceCentavos > 0L -> unitPriceCentavos
            existing != null -> existing.lastUnitPriceCentavos
            else -> 0L
        }
        val entity = ProductMasterEntity(
            productCode = code,
            description = finalDesc,
            supplierCategory = finalCat,
            lastUnitPriceCentavos = finalUnitPrice,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        if (existing == null ||
            finalDesc != existing.description ||
            finalCat != existing.supplierCategory ||
            finalUnitPrice != existing.lastUnitPriceCentavos
        ) {
            salesDao.upsertProduct(entity)
        }
        return entity
    }

    suspend fun addProductManually(
        rawCode: String,
        rawDescription: String,
        rawSupplierCategory: String = ""
    ): SaveProductResult {
        val code = rawCode.trim().uppercase()
        val supplier = SupplierCatalog.normalize(rawSupplierCategory)
        if (code.isEmpty()) {
            return SaveProductResult.Error("Item Code cannot be empty.")
        }
        if (supplier.isEmpty()) {
            return SaveProductResult.Error("Supplier selection is required (Accupoint System Inc or SOHO Consolidated Corp).")
        }
        val existing = salesDao.getProductByCode(code)
        if (existing != null) {
            return SaveProductResult.DuplicateCode(existing)
        }
        val now = System.currentTimeMillis()
        val entity = ProductMasterEntity(
            productCode = code,
            description = rawDescription.trim(),
            supplierCategory = supplier,
            lastUnitPriceCentavos = 0L,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        salesDao.upsertProduct(entity)
        return SaveProductResult.Success(entity)
    }

    suspend fun editProductInMasterlist(
        originalCode: String,
        newRawCode: String,
        newRawDescription: String,
        newRawSupplierCategory: String? = null
    ): SaveProductResult {
        val newCode = newRawCode.trim().uppercase()
        val newDesc = newRawDescription.trim()
        if (newCode.isEmpty()) {
            return SaveProductResult.Error("Item Code cannot be empty.")
        }
        if (originalCode != newCode) {
            val conflict = salesDao.getProductByCode(newCode)
            if (conflict != null) {
                return SaveProductResult.DuplicateCode(conflict)
            }
        }
        val existing = salesDao.getProductByCode(originalCode)
        val resolvedCat = if (newRawSupplierCategory != null) {
            SupplierCatalog.normalize(newRawSupplierCategory)
        } else {
            existing?.supplierCategory.orEmpty()
        }
        if (resolvedCat.isEmpty()) {
            return SaveProductResult.Error("Supplier selection is required (Accupoint System Inc or SOHO Consolidated Corp).")
        }
        val now = System.currentTimeMillis()
        salesDao.updateProductAndSync(
            oldCode = originalCode,
            newCode = newCode,
            newDescription = newDesc,
            newSupplierCategory = resolvedCat,
            nowMillis = now
        )
        val updated = salesDao.getProductByCode(newCode)
            ?: ProductMasterEntity(
                productCode = newCode,
                description = newDesc,
                supplierCategory = resolvedCat,
                lastUnitPriceCentavos = existing?.lastUnitPriceCentavos ?: 0L,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        return SaveProductResult.Success(updated)
    }

    suspend fun deleteProductFromMasterlist(productCode: String) {
        salesDao.deleteProductByCode(productCode)
    }

    suspend fun getProductByCode(rawCode: String): ProductMasterEntity? {
        val code = rawCode.trim().uppercase()
        if (code.isEmpty()) return null
        return salesDao.getProductByCode(code)
    }

    suspend fun getLastNewInventoryForBranch(branchCode: String, rawCode: String): Int? {
        val code = rawCode.trim().uppercase()
        if (code.isEmpty()) return null
        return salesDao.getLatestInventoryForBranchAndProduct(branchCode, code)?.newInventory
    }

    suspend fun saveInventoryEntry(
        editingRecordId: Long?,
        branchCode: String,
        rawProductCode: String,
        rawDescription: String,
        rawSupplierCategory: String? = null,
        allowClearCategory: Boolean = false,
        recordedDate: String,
        pastInventory: Int,
        newInventory: Int,
        soldPcs: Int = maxOf(0, pastInventory - newInventory)
    ): SaveInventoryResult {
        val code = rawProductCode.trim().uppercase()
        if (code.isEmpty()) {
            return SaveInventoryResult.Error("Item Code is required.")
        }
        val resolvedSupplier = SupplierCatalog.normalize(rawSupplierCategory)
        if (resolvedSupplier.isEmpty()) {
            return SaveInventoryResult.Error("Please select a Supplier before saving this inventory item.")
        }

        ensureInitialBranchesAndSuppliers()

        val master = autoRegisterProductInMasterlist(
            rawCode = code,
            rawDescription = rawDescription,
            rawSupplierCategory = resolvedSupplier,
            allowClearCategory = allowClearCategory
        )
        val resolvedDesc = master?.description ?: rawDescription.trim()

        val now = System.currentTimeMillis()
        return if (editingRecordId == null) {
            val entity = InventoryRecordEntity(
                branchCode = branchCode,
                productCode = code,
                itemDescription = resolvedDesc,
                recordedDate = recordedDate,
                pastInventory = pastInventory,
                newInventory = newInventory,
                soldPcs = soldPcs,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            val id = salesDao.insertInventoryRecord(entity)
            SaveInventoryResult.Success(recordId = id, isUpdate = false)
        } else {
            val existing = salesDao.getAllInventoryRecordsOnce().firstOrNull { it.id == editingRecordId }
            val updated = InventoryRecordEntity(
                id = editingRecordId,
                branchCode = branchCode,
                productCode = code,
                itemDescription = resolvedDesc,
                recordedDate = recordedDate,
                pastInventory = pastInventory,
                newInventory = newInventory,
                soldPcs = soldPcs,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
            salesDao.updateInventoryRecord(updated)
            SaveInventoryResult.Success(recordId = editingRecordId, isUpdate = true)
        }
    }

    suspend fun deleteInventoryRecord(recordId: Long) {
        salesDao.deleteInventoryRecordById(recordId)
    }

    suspend fun saveNoSoldItemReport(
        editingReportId: Long?,
        branchCode: String,
        reportDate: String
    ): SaveReportResult {
        ensureInitialBranchesAndSuppliers()

        val conflict = salesDao.getReportByBranchAndDate(branchCode, reportDate)
        if (conflict != null && conflict.report.id != editingReportId) {
            return SaveReportResult.DuplicateConflict(conflict)
        }

        val now = System.currentTimeMillis()
        val existing = editingReportId?.let { salesDao.getReportById(it) }
        val oldBranchCode = existing?.report?.branchCode
        val oldSoldByCode = existing?.items
            ?.groupBy { it.productCode.trim().uppercase() }
            ?.mapValues { (_, list) -> list.sumOf { it.quantity } }
            .orEmpty()

        val entity = DailyReportEntity(
            id = editingReportId ?: 0L,
            branchCode = branchCode,
            reportDate = reportDate,
            totalQuantity = 0,
            totalAmountCentavos = 0L,
            notes = Formatters.NO_SOLD_ITEM_NOTE,
            createdAtMillis = existing?.report?.createdAtMillis ?: now,
            updatedAtMillis = now
        )

        return try {
            val savedId = salesDao.saveReportWithItems(entity, emptyList())
            val adjusted = if (oldSoldByCode.isNotEmpty() && oldBranchCode != null) {
                applyInventorySalesDelta(
                    branchCode = oldBranchCode,
                    effectiveDate = reportDate,
                    oldSoldByCode = oldSoldByCode,
                    newSoldByCode = emptyMap()
                )
            } else {
                0
            }
            SaveReportResult.Success(
                reportId = savedId,
                isUpdate = editingReportId != null,
                deductedItemsCount = adjusted
            )
        } catch (e: Exception) {
            SaveReportResult.Error(e.message ?: "Unable to save no-sold-item report.")
        }
    }

    suspend fun saveReport(
        editingReportId: Long?,
        branchCode: String,
        reportDate: String,
        items: List<SaleItemDraft>,
        notes: String = ""
    ): SaveReportResult {
        if (items.isEmpty()) {
            return SaveReportResult.Error("Add at least one product before saving the report.")
        }

        val normalizedItems = items.map { draft ->
            val code = draft.productCode.trim().uppercase()
            val explicitSupplier = SupplierCatalog.normalize(draft.supplierCategory)
            val resolvedSupplier = explicitSupplier.ifEmpty {
                SupplierCatalog.normalize(salesDao.getProductByCode(code)?.supplierCategory)
            }
            DailySaleItemEntity(
                reportId = editingReportId ?: 0L,
                productCode = code,
                quantity = draft.quantity,
                amountCentavos = draft.amountCentavos,
                supplierCategory = resolvedSupplier
            )
        }

        if (normalizedItems.any { it.productCode.isBlank() || it.quantity <= 0 || it.amountCentavos <= 0L }) {
            return SaveReportResult.Error("All items must have a valid product code, quantity, and amount.")
        }
        val missingSupplierItem = normalizedItems.firstOrNull { it.supplierCategory.isBlank() }
        if (missingSupplierItem != null) {
            return SaveReportResult.Error(
                "Supplier selection is required for ${missingSupplierItem.productCode} before saving."
            )
        }

        ensureInitialBranchesAndSuppliers()

        val conflict = salesDao.getReportByBranchAndDate(branchCode, reportDate)
        if (conflict != null && conflict.report.id != editingReportId) {
            return SaveReportResult.DuplicateConflict(conflict)
        }

        val now = System.currentTimeMillis()
        val existing = editingReportId?.let { salesDao.getReportById(it) }
        val oldBranchCode = existing?.report?.branchCode
        val oldSoldByCode = existing?.items
            ?.groupBy { it.productCode.trim().uppercase() }
            ?.mapValues { (_, list) -> list.sumOf { it.quantity } }
            .orEmpty()
        val newSoldByCode = normalizedItems
            .groupBy { it.productCode }
            .mapValues { (_, list) -> list.sumOf { it.quantity } }

        val totalQty = normalizedItems.sumOf { it.quantity }
        val totalAmount = normalizedItems.sumOf { it.amountCentavos }

        val entity = DailyReportEntity(
            id = editingReportId ?: 0L,
            branchCode = branchCode,
            reportDate = reportDate,
            totalQuantity = totalQty,
            totalAmountCentavos = totalAmount,
            notes = notes.trim(),
            createdAtMillis = existing?.report?.createdAtMillis ?: now,
            updatedAtMillis = now
        )

        return try {
            val savedId = salesDao.saveReportWithItems(entity, normalizedItems)
            // Save product codes, supplier categories, and learned unit prices (totalSold / quantity)
            for (item in normalizedItems) {
                val computedUnitPrice = if (item.quantity > 0) {
                    Math.round(item.amountCentavos.toDouble() / item.quantity.toDouble())
                } else {
                    0L
                }
                autoRegisterProductInMasterlist(
                    rawCode = item.productCode,
                    rawDescription = null,
                    rawSupplierCategory = item.supplierCategory,
                    unitPriceCentavos = computedUnitPrice
                )
            }
            // Deduct sold quantities from matching branch inventory (auto-creating missing items & allowing negative stock)
            val adjustedCount = if (oldBranchCode != null && oldBranchCode != branchCode) {
                val restored = applyInventorySalesDelta(
                    branchCode = oldBranchCode,
                    effectiveDate = existing.report.reportDate,
                    oldSoldByCode = oldSoldByCode,
                    newSoldByCode = emptyMap()
                )
                val deducted = applyInventorySalesDelta(
                    branchCode = branchCode,
                    effectiveDate = reportDate,
                    oldSoldByCode = emptyMap(),
                    newSoldByCode = newSoldByCode
                )
                restored + deducted
            } else {
                applyInventorySalesDelta(
                    branchCode = branchCode,
                    effectiveDate = reportDate,
                    oldSoldByCode = oldSoldByCode,
                    newSoldByCode = newSoldByCode
                )
            }
            SaveReportResult.Success(
                reportId = savedId,
                isUpdate = editingReportId != null,
                deductedItemsCount = adjustedCount
            )
        } catch (e: Exception) {
            SaveReportResult.Error(e.message ?: "Unable to save sales report.")
        }
    }

    suspend fun deleteReport(reportId: Long) {
        val existing = salesDao.getReportById(reportId)
        salesDao.deleteReportById(reportId)
        if (existing != null && existing.items.isNotEmpty()) {
            val oldSoldByCode = existing.items
                .groupBy { it.productCode.trim().uppercase() }
                .mapValues { (_, list) -> list.sumOf { it.quantity } }
            applyInventorySalesDelta(
                branchCode = existing.report.branchCode,
                effectiveDate = existing.report.reportDate,
                oldSoldByCode = oldSoldByCode,
                newSoldByCode = emptyMap()
            )
        }
    }

    /**
     * Automatically deducts (when delta > 0) or restores (when delta < 0) sold quantities
     * from the branch's inventory. Auto-creates missing items starting at 0 and allows negative stock.
     */
    private suspend fun applyInventorySalesDelta(
        branchCode: String,
        effectiveDate: String,
        oldSoldByCode: Map<String, Int>,
        newSoldByCode: Map<String, Int>
    ): Int {
        val allCodes = (oldSoldByCode.keys + newSoldByCode.keys).distinct()
        var adjustedCount = 0
        for (code in allCodes) {
            val delta = (newSoldByCode[code] ?: 0) - (oldSoldByCode[code] ?: 0)
            if (delta == 0) continue

            val latestInv = salesDao.getLatestInventoryForBranchAndProduct(branchCode, code)
            if (latestInv == null && delta < 0) continue

            val previousStock = latestInv?.newInventory ?: 0
            val nextStock = previousStock - delta

            val recordedDate = if (latestInv != null && effectiveDate < latestInv.recordedDate) {
                latestInv.recordedDate
            } else {
                effectiveDate
            }
            val now = maxOf(System.currentTimeMillis(), (latestInv?.createdAtMillis ?: 0L) + 1L)
            val resolvedDesc = salesDao.getProductByCode(code)?.description
                ?.takeIf { it.isNotBlank() }
                ?: latestInv?.itemDescription.orEmpty()

            salesDao.insertInventoryRecord(
                InventoryRecordEntity(
                    branchCode = branchCode,
                    productCode = code,
                    itemDescription = resolvedDesc,
                    recordedDate = recordedDate,
                    pastInventory = previousStock,
                    newInventory = nextStock,
                    soldPcs = maxOf(0, previousStock - nextStock),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            adjustedCount++
        }
        return adjustedCount
    }

    // --- Delivery (DR) Operations ---

    suspend fun saveDeliveryEntry(
        branchCode: String,
        rawDrNumber: String,
        deliveryDate: String,
        deliveryType: String,
        rawProductCode: String,
        rawDescription: String,
        rawSupplierCategory: String,
        quantity: Int,
        notes: String = ""
    ): SaveDeliveryResult {
        val drNo = rawDrNumber.trim().uppercase()
        val code = rawProductCode.trim().uppercase()
        val supplier = SupplierCatalog.normalize(rawSupplierCategory)

        if (drNo.isEmpty()) {
            return SaveDeliveryResult.Error("Enter a Delivery Receipt (DR No.).")
        }
        if (code.isEmpty()) {
            return SaveDeliveryResult.Error("Enter an Item Code for this delivery.")
        }
        if (supplier.isEmpty()) {
            return SaveDeliveryResult.Error("Select a Supplier before saving the delivery.")
        }
        if (quantity <= 0) {
            return SaveDeliveryResult.Error("Delivered quantity must be greater than 0.")
        }

        ensureInitialBranchesAndSuppliers()

        val master = autoRegisterProductInMasterlist(
            rawCode = code,
            rawDescription = rawDescription,
            rawSupplierCategory = supplier
        )
        val resolvedDesc = master?.description ?: rawDescription.trim()

        val latestInv = salesDao.getLatestInventoryForBranchAndProduct(branchCode, code)
        val previousStock = latestInv?.newInventory ?: 0
        val updatedStock = previousStock + quantity

        val now = maxOf(System.currentTimeMillis(), (latestInv?.createdAtMillis ?: 0L) + 1L)
        val deliveryId = salesDao.insertDeliveryRecord(
            DeliveryRecordEntity(
                branchCode = branchCode,
                drNumber = drNo,
                deliveryDate = deliveryDate,
                deliveryType = if (deliveryType.uppercase() == "TRANSFER") "TRANSFER" else "INCOMING",
                productCode = code,
                itemDescription = resolvedDesc,
                supplierCategory = supplier,
                quantity = quantity,
                notes = notes.trim(),
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        val invDate = if (latestInv != null && deliveryDate < latestInv.recordedDate) {
            latestInv.recordedDate
        } else {
            deliveryDate
        }
        salesDao.insertInventoryRecord(
            InventoryRecordEntity(
                branchCode = branchCode,
                productCode = code,
                itemDescription = resolvedDesc,
                recordedDate = invDate,
                pastInventory = previousStock,
                newInventory = updatedStock,
                soldPcs = 0,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        return SaveDeliveryResult.Success(
            deliveryId = deliveryId,
            previousStock = previousStock,
            updatedStock = updatedStock
        )
    }

    suspend fun deleteDeliveryRecord(deliveryId: Long) {
        val existing = salesDao.getDeliveryById(deliveryId) ?: return
        salesDao.deleteDeliveryRecordById(deliveryId)
        val latestInv = salesDao.getLatestInventoryForBranchAndProduct(existing.branchCode, existing.productCode)
        val previousStock = latestInv?.newInventory ?: 0
        val revertedStock = previousStock - existing.quantity
        val now = maxOf(System.currentTimeMillis(), (latestInv?.createdAtMillis ?: 0L) + 1L)
        salesDao.insertInventoryRecord(
            InventoryRecordEntity(
                branchCode = existing.branchCode,
                productCode = existing.productCode,
                itemDescription = existing.itemDescription,
                recordedDate = latestInv?.recordedDate ?: existing.deliveryDate,
                pastInventory = previousStock,
                newInventory = revertedStock,
                soldPcs = 0,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    // --- End-of-Month (EOM) Persistence ---

    suspend fun saveEomInventorySnapshot(
        branchCode: String,
        yearMonth: String,
        eomDate: String,
        items: List<EomCountInput>
    ): SaveEomResult {
        if (items.isEmpty()) {
            return SaveEomResult.Error("No inventory items found to record for End-of-Month.")
        }
        ensureInitialBranchesAndSuppliers()
        val now = System.currentTimeMillis()
        val entities = items.map { input ->
            val code = input.productCode.trim().uppercase()
            val supplier = SupplierCatalog.normalize(input.supplierCategory)
            EomInventoryRecordEntity(
                branchCode = branchCode,
                yearMonth = yearMonth,
                eomDate = eomDate,
                productCode = code,
                itemDescription = input.itemDescription.trim(),
                supplierCategory = supplier,
                systemQty = input.pastQty,
                actualQty = input.actualQty,
                varianceQty = input.actualQty - input.pastQty,
                pastQty = input.pastQty,
                soldPcs = input.soldPcs,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        }
        salesDao.deleteEomForBranchAndMonth(branchCode, yearMonth)
        salesDao.upsertEomRecords(entities)

        // Carry forward saved Qty Actual so it becomes the new Past Quantity for the next cycle
        var seqOffset = 1L
        for (input in items) {
            val code = input.productCode.trim().uppercase()
            val latestInv = salesDao.getLatestInventoryForBranchAndProduct(branchCode, code)
            if (latestInv == null || latestInv.newInventory != input.actualQty) {
                val ts = maxOf(now + seqOffset, (latestInv?.createdAtMillis ?: 0L) + 1L)
                seqOffset++
                salesDao.insertInventoryRecord(
                    InventoryRecordEntity(
                        branchCode = branchCode,
                        productCode = code,
                        itemDescription = input.itemDescription.trim(),
                        recordedDate = if (latestInv != null && eomDate < latestInv.recordedDate) latestInv.recordedDate else eomDate,
                        pastInventory = input.pastQty,
                        newInventory = input.actualQty,
                        soldPcs = input.soldPcs,
                        createdAtMillis = ts,
                        updatedAtMillis = ts
                    )
                )
            }
        }
        return SaveEomResult.Success(entities.size)
    }

    // --- JSON Backup & Restore (Schema v4, backwards-compatible with v1/v2/v3) ---

    suspend fun exportBackupJson(): String {
        val branches = salesDao.getBranchesOnce().ifEmpty { BranchCatalog.initialBranches }
        val suppliers = salesDao.getSuppliersOnce().ifEmpty { SupplierCatalog.initialSuppliers() }
        val reports = salesDao.getAllReportsWithItemsOnce()
        val products = salesDao.getProductMasterlistOnce()
        val inventory = salesDao.getAllInventoryRecordsOnce()
        val deliveries = salesDao.getAllDeliveriesOnce()
        val eomRecords = salesDao.getAllEomRecordsOnce()

        val root = JSONObject()
        root.put("schemaVersion", 4)
        root.put("app", "MY_SALE_REPORT")
        root.put("exportedAtIso", Formatters.todayIsoManila())
        root.put("exportedAtMillis", System.currentTimeMillis())

        val branchesJson = JSONArray()
        for (b in branches) {
            branchesJson.put(
                JSONObject().apply {
                    put("code", b.code)
                    put("name", b.name)
                    put("shortName", b.shortName)
                    put("accentKey", b.accentKey)
                }
            )
        }
        root.put("branches", branchesJson)

        val suppliersJson = JSONArray()
        for (s in suppliers) {
            suppliersJson.put(
                JSONObject().apply {
                    put("name", s.name)
                    put("isDefault", s.isDefault)
                    put("createdAtMillis", s.createdAtMillis)
                }
            )
        }
        root.put("suppliers", suppliersJson)

        val productsJson = JSONArray()
        for (p in products) {
            productsJson.put(
                JSONObject().apply {
                    put("productCode", p.productCode)
                    put("description", p.description)
                    put("supplierCategory", p.supplierCategory)
                    put("lastUnitPriceCentavos", p.lastUnitPriceCentavos)
                    put("createdAtMillis", p.createdAtMillis)
                    put("updatedAtMillis", p.updatedAtMillis)
                }
            )
        }
        root.put("productMasterlist", productsJson)

        val inventoryJson = JSONArray()
        for (inv in inventory) {
            inventoryJson.put(
                JSONObject().apply {
                    put("branchCode", inv.branchCode)
                    put("productCode", inv.productCode)
                    put("itemDescription", inv.itemDescription)
                    put("recordedDate", inv.recordedDate)
                    put("pastInventory", inv.pastInventory)
                    put("newInventory", inv.newInventory)
                    put("soldPcs", inv.soldPcs)
                    put("createdAtMillis", inv.createdAtMillis)
                    put("updatedAtMillis", inv.updatedAtMillis)
                }
            )
        }
        root.put("inventoryRecords", inventoryJson)

        val deliveriesJson = JSONArray()
        for (del in deliveries) {
            deliveriesJson.put(
                JSONObject().apply {
                    put("branchCode", del.branchCode)
                    put("drNumber", del.drNumber)
                    put("deliveryDate", del.deliveryDate)
                    put("deliveryType", del.deliveryType)
                    put("productCode", del.productCode)
                    put("itemDescription", del.itemDescription)
                    put("supplierCategory", del.supplierCategory)
                    put("quantity", del.quantity)
                    put("notes", del.notes)
                    put("createdAtMillis", del.createdAtMillis)
                    put("updatedAtMillis", del.updatedAtMillis)
                }
            )
        }
        root.put("deliveryRecords", deliveriesJson)

        val eomJson = JSONArray()
        for (eom in eomRecords) {
            eomJson.put(
                JSONObject().apply {
                    put("branchCode", eom.branchCode)
                    put("yearMonth", eom.yearMonth)
                    put("eomDate", eom.eomDate)
                    put("productCode", eom.productCode)
                    put("itemDescription", eom.itemDescription)
                    put("supplierCategory", eom.supplierCategory)
                    put("pastQty", eom.pastQty)
                    put("actualQty", eom.actualQty)
                    put("soldPcs", eom.soldPcs)
                    put("createdAtMillis", eom.createdAtMillis)
                    put("updatedAtMillis", eom.updatedAtMillis)
                }
            )
        }
        root.put("eomInventoryRecords", eomJson)

        val reportsJson = JSONArray()
        for (entry in reports) {
            val r = entry.report
            val itemsJson = JSONArray()
            for (item in entry.items) {
                itemsJson.put(
                    JSONObject().apply {
                        put("productCode", item.productCode)
                        put("quantity", item.quantity)
                        put("amountCentavos", item.amountCentavos)
                        put("supplierCategory", item.supplierCategory)
                    }
                )
            }
            reportsJson.put(
                JSONObject().apply {
                    put("branchCode", r.branchCode)
                    put("reportDate", r.reportDate)
                    put("totalQuantity", r.totalQuantity)
                    put("totalAmountCentavos", r.totalAmountCentavos)
                    put("notes", r.notes)
                    put("createdAtMillis", r.createdAtMillis)
                    put("updatedAtMillis", r.updatedAtMillis)
                    put("items", itemsJson)
                }
            )
        }
        root.put("reports", reportsJson)
        return root.toString(2)
    }

    suspend fun restoreBackupJson(rawJson: String): RestoreBackupResult {
        return try {
            val root = JSONObject(rawJson)
            if (!root.has("reports")) {
                return RestoreBackupResult.Error("Invalid backup file: missing reports data.")
            }

            val now = System.currentTimeMillis()
            val parsedBranches = mutableListOf<BranchEntity>()
            val branchesArray = root.optJSONArray("branches")
            if (branchesArray != null) {
                for (i in 0 until branchesArray.length()) {
                    val obj = branchesArray.getJSONObject(i)
                    val code = obj.optString("code").trim()
                    if (code.isNotEmpty()) {
                        val fallback = BranchCatalog.defaultByCode(code)
                        parsedBranches.add(
                            BranchEntity(
                                code = code,
                                name = obj.optString("name", fallback.name),
                                shortName = obj.optString("shortName", fallback.shortName),
                                accentKey = obj.optString("accentKey", fallback.accentKey)
                            )
                        )
                    }
                }
            }
            val finalBranches = if (parsedBranches.isEmpty()) {
                BranchCatalog.initialBranches
            } else {
                (parsedBranches + BranchCatalog.initialBranches).distinctBy { it.code }
            }

            val supplierMap = linkedMapOf<String, SupplierEntity>()
            for (def in SupplierCatalog.initialSuppliers(now)) {
                supplierMap[def.name] = def
            }
            val suppliersArray = root.optJSONArray("suppliers")
            if (suppliersArray != null) {
                for (i in 0 until suppliersArray.length()) {
                    val sObj = suppliersArray.getJSONObject(i)
                    val name = SupplierCatalog.normalize(sObj.optString("name"))
                    if (name.isNotEmpty() && !supplierMap.containsKey(name)) {
                        supplierMap[name] = SupplierEntity(
                            name = name,
                            isDefault = sObj.optBoolean("isDefault", false),
                            createdAtMillis = sObj.optLong("createdAtMillis", now)
                        )
                    }
                }
            }

            val productMap = linkedMapOf<String, ProductMasterEntity>()
            val productsArray = root.optJSONArray("productMasterlist")
            if (productsArray != null) {
                for (i in 0 until productsArray.length()) {
                    val pObj = productsArray.getJSONObject(i)
                    val code = pObj.optString("productCode").trim().uppercase()
                    val cat = SupplierCatalog.normalize(pObj.optString("supplierCategory", ""))
                    if (code.isNotEmpty()) {
                        productMap[code] = ProductMasterEntity(
                            productCode = code,
                            description = pObj.optString("description", "").trim(),
                            supplierCategory = cat,
                            lastUnitPriceCentavos = pObj.optLong("lastUnitPriceCentavos", 0L),
                            createdAtMillis = pObj.optLong("createdAtMillis", now),
                            updatedAtMillis = pObj.optLong("updatedAtMillis", now)
                        )
                        if (cat.isNotEmpty() && !supplierMap.containsKey(cat)) {
                            supplierMap[cat] = SupplierEntity(cat, isDefault = false, createdAtMillis = now)
                        }
                    }
                }
            }

            val reportsArray = root.getJSONArray("reports")
            val parsedEntries = mutableListOf<Pair<DailyReportEntity, List<DailySaleItemEntity>>>()
            val seenKeys = mutableSetOf<String>()

            for (i in 0 until reportsArray.length()) {
                val rObj = reportsArray.getJSONObject(i)
                val branchCode = rObj.getString("branchCode").trim()
                val reportDate = rObj.getString("reportDate").trim()
                if (Formatters.parseIsoDate(reportDate) == null) {
                    return RestoreBackupResult.Error("Invalid report date found in backup: $reportDate")
                }
                val uniqueKey = "$branchCode|$reportDate"
                if (!seenKeys.add(uniqueKey)) continue

                val itemsArray = rObj.getJSONArray("items")
                val itemsList = mutableListOf<DailySaleItemEntity>()
                for (j in 0 until itemsArray.length()) {
                    val iObj = itemsArray.getJSONObject(j)
                    val code = iObj.getString("productCode").trim().uppercase()
                    val qty = iObj.getInt("quantity")
                    val centavos = iObj.getLong("amountCentavos")
                    val itemSupplier = SupplierCatalog.normalize(iObj.optString("supplierCategory", ""))
                        .ifEmpty { productMap[code]?.supplierCategory.orEmpty() }
                    if (code.isNotEmpty() && qty > 0 && centavos > 0L) {
                        itemsList.add(
                            DailySaleItemEntity(
                                reportId = 0L,
                                productCode = code,
                                quantity = qty,
                                amountCentavos = centavos,
                                supplierCategory = itemSupplier
                            )
                        )
                        val existingProd = productMap[code]
                        val unitPrice = Math.round(centavos.toDouble() / qty.toDouble())
                        if (existingProd == null) {
                            productMap[code] = ProductMasterEntity(code, "", itemSupplier, unitPrice, now, now)
                        } else if (existingProd.lastUnitPriceCentavos == 0L) {
                            productMap[code] = existingProd.copy(lastUnitPriceCentavos = unitPrice)
                        }
                        if (itemSupplier.isNotEmpty() && !supplierMap.containsKey(itemSupplier)) {
                            supplierMap[itemSupplier] = SupplierEntity(itemSupplier, isDefault = false, createdAtMillis = now)
                        }
                    }
                }
                val notes = rObj.optString("notes", "")
                if (itemsList.isEmpty() && notes != Formatters.NO_SOLD_ITEM_NOTE) continue

                val totalQty = itemsList.sumOf { it.quantity }
                val totalAmount = itemsList.sumOf { it.amountCentavos }
                val reportEntity = DailyReportEntity(
                    id = 0L,
                    branchCode = branchCode,
                    reportDate = reportDate,
                    totalQuantity = totalQty,
                    totalAmountCentavos = totalAmount,
                    notes = notes,
                    createdAtMillis = rObj.optLong("createdAtMillis", now),
                    updatedAtMillis = rObj.optLong("updatedAtMillis", now)
                )
                parsedEntries.add(reportEntity to itemsList)
            }

            val parsedInventory = mutableListOf<InventoryRecordEntity>()
            val invArray = root.optJSONArray("inventoryRecords")
            if (invArray != null) {
                for (i in 0 until invArray.length()) {
                    val obj = invArray.getJSONObject(i)
                    val branchCode = obj.optString("branchCode").trim()
                    val code = obj.optString("productCode").trim().uppercase()
                    val date = obj.optString("recordedDate").trim()
                    val pastInv = obj.optInt("pastInventory", 0)
                    val newInv = obj.optInt("newInventory", 0)
                    val soldPcs = if (obj.has("soldPcs")) obj.optInt("soldPcs", 0) else maxOf(0, pastInv - newInv)
                    val desc = obj.optString("itemDescription", "").trim()
                    if (branchCode.isNotEmpty() && code.isNotEmpty() && Formatters.parseIsoDate(date) != null) {
                        parsedInventory.add(
                            InventoryRecordEntity(
                                branchCode = branchCode,
                                productCode = code,
                                itemDescription = desc,
                                recordedDate = date,
                                pastInventory = pastInv,
                                newInventory = newInv,
                                soldPcs = soldPcs,
                                createdAtMillis = obj.optLong("createdAtMillis", now),
                                updatedAtMillis = obj.optLong("updatedAtMillis", now)
                            )
                        )
                        if (!productMap.containsKey(code)) {
                            productMap[code] = ProductMasterEntity(code, desc, "", 0L, now, now)
                        }
                    }
                }
            }

            val parsedDeliveries = mutableListOf<DeliveryRecordEntity>()
            val delArray = root.optJSONArray("deliveryRecords")
            if (delArray != null) {
                for (i in 0 until delArray.length()) {
                    val obj = delArray.getJSONObject(i)
                    val branchCode = obj.optString("branchCode").trim()
                    val drNumber = obj.optString("drNumber").trim().uppercase()
                    val date = obj.optString("deliveryDate").trim()
                    val code = obj.optString("productCode").trim().uppercase()
                    val supplier = SupplierCatalog.normalize(obj.optString("supplierCategory", ""))
                    val qty = obj.optInt("quantity", 0)
                    if (branchCode.isNotEmpty() && drNumber.isNotEmpty() && code.isNotEmpty() && qty > 0) {
                        parsedDeliveries.add(
                            DeliveryRecordEntity(
                                branchCode = branchCode,
                                drNumber = drNumber,
                                deliveryDate = date,
                                deliveryType = obj.optString("deliveryType", "INCOMING"),
                                productCode = code,
                                itemDescription = obj.optString("itemDescription", "").trim(),
                                supplierCategory = supplier,
                                quantity = qty,
                                notes = obj.optString("notes", "").trim(),
                                createdAtMillis = obj.optLong("createdAtMillis", now),
                                updatedAtMillis = obj.optLong("updatedAtMillis", now)
                            )
                        )
                        if (supplier.isNotEmpty() && !supplierMap.containsKey(supplier)) {
                            supplierMap[supplier] = SupplierEntity(supplier, isDefault = false, createdAtMillis = now)
                        }
                    }
                }
            }

            val parsedEom = mutableListOf<EomInventoryRecordEntity>()
            val eomArray = root.optJSONArray("eomInventoryRecords")
            if (eomArray != null) {
                for (i in 0 until eomArray.length()) {
                    val obj = eomArray.getJSONObject(i)
                    val branchCode = obj.optString("branchCode").trim()
                    val ym = obj.optString("yearMonth").trim()
                    val code = obj.optString("productCode").trim().uppercase()
                    if (branchCode.isNotEmpty() && ym.isNotEmpty() && code.isNotEmpty()) {
                        val past = if (obj.has("pastQty")) obj.optInt("pastQty", 0) else obj.optInt("systemQty", 0)
                        val actual = obj.optInt("actualQty", 0)
                        val sold = if (obj.has("soldPcs")) obj.optInt("soldPcs", 0) else maxOf(0, past - actual)
                        parsedEom.add(
                            EomInventoryRecordEntity(
                                branchCode = branchCode,
                                yearMonth = ym,
                                eomDate = obj.optString("eomDate", "$ym-01"),
                                productCode = code,
                                itemDescription = obj.optString("itemDescription", "").trim(),
                                supplierCategory = SupplierCatalog.normalize(obj.optString("supplierCategory", "")),
                                systemQty = past,
                                actualQty = actual,
                                varianceQty = actual - past,
                                pastQty = past,
                                soldPcs = sold,
                                createdAtMillis = obj.optLong("createdAtMillis", now),
                                updatedAtMillis = obj.optLong("updatedAtMillis", now)
                            )
                        )
                    }
                }
            }

            salesDao.replaceAllFromBackup(
                branches = finalBranches,
                suppliers = supplierMap.values.toList(),
                entries = parsedEntries,
                products = productMap.values.toList(),
                inventoryRecords = parsedInventory,
                deliveryRecords = parsedDeliveries,
                eomRecords = parsedEom
            )
            RestoreBackupResult.Success(
                reportsRestored = parsedEntries.size,
                productsRestored = productMap.size,
                inventoryRestored = parsedInventory.size,
                deliveriesRestored = parsedDeliveries.size,
                eomRestored = parsedEom.size
            )
        } catch (e: Exception) {
            RestoreBackupResult.Error("Failed to restore backup: ${e.message ?: "Invalid JSON format"}")
        }
    }
}
