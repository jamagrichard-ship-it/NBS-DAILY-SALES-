package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey val name: String,
    val isDefault: Boolean = false,
    val createdAtMillis: Long
)
