package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "eom_inventory_records",
    indices = [
        Index(value = ["branchCode", "yearMonth", "productCode"], unique = true),
        Index(value = ["branchCode", "yearMonth"]),
        Index(value = ["productCode"])
    ]
)
data class EomInventoryRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val branchCode: String,
    val yearMonth: String,
    val eomDate: String,
    val productCode: String,
    val itemDescription: String = "",
    val supplierCategory: String = "",
    val systemQty: Int = 0,
    val actualQty: Int,
    val varianceQty: Int = 0,
    val pastQty: Int = 0,
    val soldPcs: Int = 0,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)
