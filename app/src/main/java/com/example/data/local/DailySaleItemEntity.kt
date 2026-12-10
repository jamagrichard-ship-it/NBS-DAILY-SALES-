package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "daily_sale_items",
    foreignKeys = [
        ForeignKey(
            entity = DailyReportEntity::class,
            parentColumns = ["id"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["reportId"]),
        Index(value = ["productCode"])
    ]
)
data class DailySaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reportId: Long,
    val productCode: String,
    val quantity: Int,
    val amountCentavos: Long,
    val supplierCategory: String = ""
)
