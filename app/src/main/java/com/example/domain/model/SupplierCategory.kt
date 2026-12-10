package com.example.domain.model

import com.example.data.local.SupplierEntity

object SupplierCatalog {
    const val SOHO_CONSOLIDATED_CORP = "SOHO CONSOLIDATED CORP"
    const val ACCUPOINT_SYSTEM_INC = "ACCUPOINT SYSTEM INC"

    val allCategories: List<String> = listOf(
        SOHO_CONSOLIDATED_CORP,
        ACCUPOINT_SYSTEM_INC
    )

    fun initialSuppliers(nowMillis: Long = System.currentTimeMillis()): List<SupplierEntity> = listOf(
        SupplierEntity(name = ACCUPOINT_SYSTEM_INC, isDefault = true, createdAtMillis = nowMillis),
        SupplierEntity(name = SOHO_CONSOLIDATED_CORP, isDefault = true, createdAtMillis = nowMillis)
    )

    fun normalize(raw: String?): String {
        val trimmed = raw?.trim()?.uppercase().orEmpty()
        return when {
            trimmed == SOHO_CONSOLIDATED_CORP || trimmed == "SOHO CONSOLIDATED CORP." -> SOHO_CONSOLIDATED_CORP
            trimmed == ACCUPOINT_SYSTEM_INC || trimmed == "ACCUPOINT SYSTEM INC." -> ACCUPOINT_SYSTEM_INC
            else -> trimmed
        }
    }

    fun shortLabel(category: String): String {
        return when (normalize(category)) {
            SOHO_CONSOLIDATED_CORP -> "SOHO"
            ACCUPOINT_SYSTEM_INC -> "ACCUPOINT"
            else -> category.trim().ifEmpty { "—" }
        }
    }
}
