package com.example.domain.model

import java.util.UUID

data class SaleItemDraft(
    val localId: String = UUID.randomUUID().toString(),
    val productCode: String,
    val quantity: Int,
    val amountCentavos: Long,
    val supplierCategory: String = ""
) {
    val unitPriceCentavos: Long
        get() = if (quantity > 0) {
            Math.round(amountCentavos.toDouble() / quantity.toDouble())
        } else {
            0L
        }
}
