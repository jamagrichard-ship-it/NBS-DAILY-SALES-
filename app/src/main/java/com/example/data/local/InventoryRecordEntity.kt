package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "inventory_records",
    indices = [
        Index(value = ["branchCode", "productCode", "recordedDate"]),
        Index(value = ["branchCode", "recordedDate"]),
        Index(value = ["productCode"])
    ]
)
data class InventoryRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val branchCode: String,
    val productCode: String,
    val itemDescription: String = "",
    val recordedDate: String,
    val pastInventory: Int,
    val newInventory: Int,
    val soldPcs: Int = 0,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)
