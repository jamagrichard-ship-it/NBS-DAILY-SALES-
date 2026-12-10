package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SalesDao {

    @Query("SELECT * FROM branches ORDER BY code ASC")
    fun observeBranches(): Flow<List<BranchEntity>>

    @Query("SELECT * FROM branches ORDER BY code ASC")
    suspend fun getBranchesOnce(): List<BranchEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBranches(branches: List<BranchEntity>)

    // --- Suppliers ---

    @Query("SELECT * FROM suppliers ORDER BY isDefault DESC, name ASC")
    fun observeSuppliers(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers ORDER BY isDefault DESC, name ASC")
    suspend fun getSuppliersOnce(): List<SupplierEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSuppliers(suppliers: List<SupplierEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Query("DELETE FROM suppliers WHERE name = :name AND isDefault = 0")
    suspend fun deleteCustomSupplierByName(name: String)

    @Query("DELETE FROM suppliers")
    suspend fun deleteAllSuppliers()

    // --- Daily Sales Reports ---

    @Transaction
    @Query("SELECT * FROM daily_reports ORDER BY reportDate DESC, updatedAtMillis DESC")
    fun observeAllReportsWithItems(): Flow<List<DailyReportWithItems>>

    @Transaction
    @Query("SELECT * FROM daily_reports ORDER BY reportDate DESC, updatedAtMillis DESC")
    suspend fun getAllReportsWithItemsOnce(): List<DailyReportWithItems>

    @Transaction
    @Query("SELECT * FROM daily_reports WHERE branchCode = :branchCode AND reportDate = :reportDate LIMIT 1")
    suspend fun getReportByBranchAndDate(branchCode: String, reportDate: String): DailyReportWithItems?

    @Transaction
    @Query("SELECT * FROM daily_reports WHERE id = :reportId LIMIT 1")
    suspend fun getReportById(reportId: Long): DailyReportWithItems?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReport(report: DailyReportEntity): Long

    @Update
    suspend fun updateReport(report: DailyReportEntity)

    @Insert
    suspend fun insertItems(items: List<DailySaleItemEntity>)

    @Query("DELETE FROM daily_sale_items WHERE reportId = :reportId")
    suspend fun deleteItemsForReport(reportId: Long)

    @Query("DELETE FROM daily_reports WHERE id = :reportId")
    suspend fun deleteReportById(reportId: Long)

    @Query("DELETE FROM daily_reports")
    suspend fun deleteAllReports()

    @Transaction
    suspend fun saveReportWithItems(
        report: DailyReportEntity,
        items: List<DailySaleItemEntity>
    ): Long {
        val targetId = if (report.id == 0L) {
            insertReport(report)
        } else {
            updateReport(report)
            deleteItemsForReport(report.id)
            report.id
        }
        val linkedItems = items.map { it.copy(id = 0L, reportId = targetId) }
        if (linkedItems.isNotEmpty()) {
            insertItems(linkedItems)
        }
        return targetId
    }

    // --- Shared Product Masterlist ---

    @Query("SELECT * FROM product_masterlist ORDER BY productCode ASC")
    fun observeProductMasterlist(): Flow<List<ProductMasterEntity>>

    @Query("SELECT * FROM product_masterlist ORDER BY productCode ASC")
    suspend fun getProductMasterlistOnce(): List<ProductMasterEntity>

    @Query("SELECT * FROM product_masterlist WHERE productCode = :productCode LIMIT 1")
    suspend fun getProductByCode(productCode: String): ProductMasterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductMasterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<ProductMasterEntity>)

    @Query("DELETE FROM product_masterlist WHERE productCode = :productCode")
    suspend fun deleteProductByCode(productCode: String)

    @Query("DELETE FROM product_masterlist")
    suspend fun deleteAllProducts()

    @Query("UPDATE inventory_records SET productCode = :newCode, itemDescription = :newDesc WHERE productCode = :oldCode")
    suspend fun renameProductInInventory(oldCode: String, newCode: String, newDesc: String)

    @Query("UPDATE inventory_records SET itemDescription = :newDesc WHERE productCode = :code")
    suspend fun syncDescriptionInInventory(code: String, newDesc: String)

    @Query("UPDATE daily_sale_items SET productCode = :newCode WHERE productCode = :oldCode")
    suspend fun renameProductInSales(oldCode: String, newCode: String)

    @Query("UPDATE delivery_records SET productCode = :newCode, itemDescription = :newDesc WHERE productCode = :oldCode")
    suspend fun renameProductInDeliveries(oldCode: String, newCode: String, newDesc: String)

    @Query("UPDATE eom_inventory_records SET productCode = :newCode, itemDescription = :newDesc WHERE productCode = :oldCode")
    suspend fun renameProductInEom(oldCode: String, newCode: String, newDesc: String)

    @Transaction
    suspend fun updateProductAndSync(
        oldCode: String,
        newCode: String,
        newDescription: String,
        newSupplierCategory: String,
        nowMillis: Long
    ) {
        val existingOld = getProductByCode(oldCode)
        val created = existingOld?.createdAtMillis ?: nowMillis
        val savedUnitPrice = existingOld?.lastUnitPriceCentavos ?: 0L
        if (oldCode != newCode) {
            deleteProductByCode(oldCode)
            renameProductInInventory(oldCode, newCode, newDescription)
            renameProductInSales(oldCode, newCode)
            renameProductInDeliveries(oldCode, newCode, newDescription)
            renameProductInEom(oldCode, newCode, newDescription)
        } else {
            syncDescriptionInInventory(newCode, newDescription)
        }
        upsertProduct(
            ProductMasterEntity(
                productCode = newCode,
                description = newDescription,
                supplierCategory = newSupplierCategory,
                lastUnitPriceCentavos = savedUnitPrice,
                createdAtMillis = created,
                updatedAtMillis = nowMillis
            )
        )
    }

    // --- Branch-Specific Inventory Records ---

    @Query("SELECT * FROM inventory_records ORDER BY recordedDate DESC, createdAtMillis DESC, id DESC")
    fun observeAllInventoryRecords(): Flow<List<InventoryRecordEntity>>

    @Query("SELECT * FROM inventory_records ORDER BY recordedDate DESC, createdAtMillis DESC, id DESC")
    suspend fun getAllInventoryRecordsOnce(): List<InventoryRecordEntity>

    @Query(
        "SELECT * FROM inventory_records WHERE branchCode = :branchCode AND productCode = :productCode " +
            "ORDER BY recordedDate DESC, createdAtMillis DESC, id DESC LIMIT 1"
    )
    suspend fun getLatestInventoryForBranchAndProduct(
        branchCode: String,
        productCode: String
    ): InventoryRecordEntity?

    @Insert
    suspend fun insertInventoryRecord(record: InventoryRecordEntity): Long

    @Update
    suspend fun updateInventoryRecord(record: InventoryRecordEntity)

    @Query("DELETE FROM inventory_records WHERE id = :id")
    suspend fun deleteInventoryRecordById(id: Long)

    @Query("DELETE FROM inventory_records")
    suspend fun deleteAllInventoryRecords()

    // --- Delivery (DR) Records ---

    @Query("SELECT * FROM delivery_records ORDER BY deliveryDate DESC, createdAtMillis DESC, id DESC")
    fun observeAllDeliveries(): Flow<List<DeliveryRecordEntity>>

    @Query("SELECT * FROM delivery_records ORDER BY deliveryDate DESC, createdAtMillis DESC, id DESC")
    suspend fun getAllDeliveriesOnce(): List<DeliveryRecordEntity>

    @Query("SELECT * FROM delivery_records WHERE id = :id LIMIT 1")
    suspend fun getDeliveryById(id: Long): DeliveryRecordEntity?

    @Insert
    suspend fun insertDeliveryRecord(record: DeliveryRecordEntity): Long

    @Query("DELETE FROM delivery_records WHERE id = :id")
    suspend fun deleteDeliveryRecordById(id: Long)

    @Query("DELETE FROM delivery_records")
    suspend fun deleteAllDeliveries()

    // --- End-of-Month (EOM) Inventory Records ---

    @Query("SELECT * FROM eom_inventory_records ORDER BY yearMonth DESC, branchCode ASC, productCode ASC")
    fun observeAllEomRecords(): Flow<List<EomInventoryRecordEntity>>

    @Query("SELECT * FROM eom_inventory_records ORDER BY yearMonth DESC, branchCode ASC, productCode ASC")
    suspend fun getAllEomRecordsOnce(): List<EomInventoryRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEomRecords(records: List<EomInventoryRecordEntity>)

    @Query("DELETE FROM eom_inventory_records WHERE branchCode = :branchCode AND yearMonth = :yearMonth")
    suspend fun deleteEomForBranchAndMonth(branchCode: String, yearMonth: String)

    @Query("DELETE FROM eom_inventory_records")
    suspend fun deleteAllEomRecords()

    @Transaction
    suspend fun replaceAllFromBackup(
        branches: List<BranchEntity>,
        suppliers: List<SupplierEntity>,
        entries: List<Pair<DailyReportEntity, List<DailySaleItemEntity>>>,
        products: List<ProductMasterEntity>,
        inventoryRecords: List<InventoryRecordEntity>,
        deliveryRecords: List<DeliveryRecordEntity>,
        eomRecords: List<EomInventoryRecordEntity>
    ) {
        deleteAllReports()
        deleteAllInventoryRecords()
        deleteAllDeliveries()
        deleteAllEomRecords()
        deleteAllProducts()
        deleteAllSuppliers()
        insertBranches(branches)
        if (suppliers.isNotEmpty()) {
            insertSuppliers(suppliers)
        }
        if (products.isNotEmpty()) {
            upsertProducts(products)
        }
        for ((report, items) in entries) {
            val newId = insertReport(report.copy(id = 0L))
            val linkedItems = items.map { it.copy(id = 0L, reportId = newId) }
            insertItems(linkedItems)
        }
        for (inv in inventoryRecords) {
            insertInventoryRecord(inv.copy(id = 0L))
        }
        for (del in deliveryRecords) {
            insertDeliveryRecord(del.copy(id = 0L))
        }
        if (eomRecords.isNotEmpty()) {
            upsertEomRecords(eomRecords.map { it.copy(id = 0L) })
        }
    }
}
