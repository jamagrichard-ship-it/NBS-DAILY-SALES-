package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "product_masterlist")
data class ProductMasterEntity(
    @PrimaryKey val productCode: String,
    val description: String = "",
    val supplierCategory: String = "",
    val lastUnitPriceCentavos: Long = 0L,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)
