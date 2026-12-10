package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "branches")
data class BranchEntity(
    @PrimaryKey val code: String,
    val name: String,
    val shortName: String,
    val accentKey: String
)
