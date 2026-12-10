package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "daily_reports",
    indices = [
        Index(value = ["branchCode", "reportDate"], unique = true),
        Index(value = ["reportDate"])
    ]
)
data class DailyReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val branchCode: String,
    val reportDate: String,
    val totalQuantity: Int,
    val totalAmountCentavos: Long,
    val notes: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)
