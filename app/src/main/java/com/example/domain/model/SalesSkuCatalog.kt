package com.example.domain.model

import com.example.data.local.ProductMasterEntity

data class SkuSuggestion(
    val code: String,
    val description: String = "",
    val supplierCategory: String = "",
    val isFromSavedMasterlist: Boolean = false
)

/**
 * Configurable Master SKU List for the Daily Sales ("Sold") autocomplete field.
 *
 * Add or edit default SKU codes directly inside [ITEM_MASTER_LIST] below.
 * Newly entered custom SKUs are automatically saved to the persistent database
 * Product Masterlist when added and merged into suggestions on future entries.
 */
object SalesSkuCatalog {

    val ITEM_MASTER_LIST: List<String> = listOf(
        "K3511-DBL",
        "K3511-BK",
        "GBP20034"
    )

    fun filterSuggestions(
        query: String,
        savedProducts: List<ProductMasterEntity>,
        masterList: List<String> = ITEM_MASTER_LIST,
        maxResults: Int = 8
    ): List<SkuSuggestion> {
        val normalizedQuery = query.trim().uppercase()
        if (normalizedQuery.isEmpty()) return emptyList()

        val merged = LinkedHashMap<String, SkuSuggestion>()

        masterList.forEach { rawCode ->
            val code = rawCode.trim().uppercase()
            if (code.isNotEmpty() && !merged.containsKey(code)) {
                merged[code] = SkuSuggestion(
                    code = code,
                    isFromSavedMasterlist = false
                )
            }
        }

        savedProducts.forEach { product ->
            val code = product.productCode.trim().uppercase()
            if (code.isNotEmpty()) {
                merged[code] = SkuSuggestion(
                    code = code,
                    description = product.description.trim(),
                    supplierCategory = product.supplierCategory.trim(),
                    isFromSavedMasterlist = true
                )
            }
        }

        return merged.values
            .filter { suggestion -> suggestion.code.contains(normalizedQuery) }
            .sortedWith(
                compareBy<SkuSuggestion>(
                    { !it.code.startsWith(normalizedQuery) },
                    { it.code }
                )
            )
            .take(maxResults)
    }
}
