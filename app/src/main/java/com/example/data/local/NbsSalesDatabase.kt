package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.BranchCatalog
import com.example.domain.model.SupplierCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        BranchEntity::class,
        DailyReportEntity::class,
        DailySaleItemEntity::class,
        ProductMasterEntity::class,
        InventoryRecordEntity::class,
        SupplierEntity::class,
        DeliveryRecordEntity::class,
        EomInventoryRecordEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class NbsSalesDatabase : RoomDatabase() {

    abstract fun salesDao(): SalesDao

    companion object {
        @Volatile
        private var INSTANCE: NbsSalesDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `product_masterlist` (
                        `productCode` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`productCode`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `inventory_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `branchCode` TEXT NOT NULL,
                        `productCode` TEXT NOT NULL,
                        `itemDescription` TEXT NOT NULL,
                        `recordedDate` TEXT NOT NULL,
                        `pastInventory` INTEGER NOT NULL,
                        `newInventory` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_inventory_records_branchCode_productCode_recordedDate` ON `inventory_records` (`branchCode`, `productCode`, `recordedDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_inventory_records_branchCode_recordedDate` ON `inventory_records` (`branchCode`, `recordedDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_inventory_records_productCode` ON `inventory_records` (`productCode`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `product_masterlist` ADD COLUMN `supplierCategory` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `product_masterlist` ADD COLUMN `lastUnitPriceCentavos` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `daily_sale_items` ADD COLUMN `supplierCategory` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `suppliers` (
                        `name` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL DEFAULT 0,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`name`)
                    )
                    """.trimIndent()
                )
                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT OR IGNORE INTO `suppliers` (`name`, `isDefault`, `createdAtMillis`) VALUES ('${SupplierCatalog.ACCUPOINT_SYSTEM_INC}', 1, $now)"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `suppliers` (`name`, `isDefault`, `createdAtMillis`) VALUES ('${SupplierCatalog.SOHO_CONSOLIDATED_CORP}', 1, $now)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `delivery_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `branchCode` TEXT NOT NULL,
                        `drNumber` TEXT NOT NULL,
                        `deliveryDate` TEXT NOT NULL,
                        `deliveryType` TEXT NOT NULL,
                        `productCode` TEXT NOT NULL,
                        `itemDescription` TEXT NOT NULL,
                        `supplierCategory` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_delivery_records_branchCode_drNumber` ON `delivery_records` (`branchCode`, `drNumber`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_delivery_records_deliveryDate` ON `delivery_records` (`deliveryDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_delivery_records_productCode` ON `delivery_records` (`productCode`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `eom_inventory_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `branchCode` TEXT NOT NULL,
                        `yearMonth` TEXT NOT NULL,
                        `eomDate` TEXT NOT NULL,
                        `productCode` TEXT NOT NULL,
                        `itemDescription` TEXT NOT NULL,
                        `supplierCategory` TEXT NOT NULL,
                        `systemQty` INTEGER NOT NULL,
                        `actualQty` INTEGER NOT NULL,
                        `varianceQty` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_eom_inventory_records_branchCode_yearMonth_productCode` ON `eom_inventory_records` (`branchCode`, `yearMonth`, `productCode`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_eom_inventory_records_branchCode_yearMonth` ON `eom_inventory_records` (`branchCode`, `yearMonth`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_eom_inventory_records_productCode` ON `eom_inventory_records` (`productCode`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `inventory_records` ADD COLUMN `soldPcs` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "UPDATE `inventory_records` SET `soldPcs` = CASE WHEN `pastInventory` > `newInventory` THEN `pastInventory` - `newInventory` ELSE 0 END"
                )
                db.execSQL(
                    "ALTER TABLE `eom_inventory_records` ADD COLUMN `pastQty` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `eom_inventory_records` ADD COLUMN `soldPcs` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "UPDATE `eom_inventory_records` SET `pastQty` = `systemQty`, `soldPcs` = CASE WHEN `systemQty` > `actualQty` THEN `systemQty` - `actualQty` ELSE 0 END"
                )
            }
        }

        fun getInstance(context: Context): NbsSalesDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): NbsSalesDatabase {
            return Room.databaseBuilder(
                appContext,
                NbsSalesDatabase::class.java,
                "nbs_sales_database"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            INSTANCE?.salesDao()?.let { dao ->
                                dao.insertBranches(BranchCatalog.initialBranches)
                                dao.insertSuppliers(SupplierCatalog.initialSuppliers())
                            }
                        }
                    }
                })
                .build()
        }
    }
}
