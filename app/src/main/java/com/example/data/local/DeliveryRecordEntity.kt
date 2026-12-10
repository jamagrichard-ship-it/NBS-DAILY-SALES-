package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "delivery_records",
    indices = [
        Index(value = ["branchCode", "drNumber"]),
        Index(value = ["deliveryDate"]),
        Index(value = ["productCode"])
    ]
)
data class DeliveryRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val branchCode: String,
    val drNumber: String,
    val deliveryDate: String,
    val deliveryType: String = "INCOMING",
    val productCode: String,
    val itemDescription: String = "",
    val supplierCategory: String,
    val quantity: Int,
    val notes: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)
