package com.everybuy.mobile.ui.inventory

import java.math.BigDecimal

data class ProductDraft(
    val name: String = "", val brandId: String = "", val categoryId: String = "",
    val baseUnit: String = "", val packName: String = "", val packSize: String = "", val size: String = "", val piecesPerPack: String = "",
    val packsPerBag: String = "", val retailPrice: String = "", val minRetailPrice: String = "",
    val bagPrice: String = "", val minBagPrice: String = "", val halfBagPrice: String = "",
    val minHalfBagPrice: String = "", val costPerPack: String = "", val active: Boolean = true,
)

fun validateProductDraft(draft: ProductDraft): Map<String, String> {
    val errors = mutableMapOf<String, String>()
    if (draft.name.trim().isEmpty()) errors["name"] = "Product name is required."
    if (draft.brandId.isBlank()) errors["brandId"] = "Choose a brand."
    if (draft.categoryId.isBlank()) errors["categoryId"] = "Choose a category."
    val legacyDraft = draft.baseUnit.isBlank() && draft.packsPerBag.isNotBlank()
    if (!legacyDraft && draft.baseUnit.trim().length !in 1..40) errors["baseUnit"] = "Enter a base stock unit label (1–40 characters)."
    val packLabel = draft.packName.trim()
    val packs = draft.packSize.toIntOrNull() ?: draft.packsPerBag.toIntOrNull()
    if (packLabel.isNotEmpty() && (packs == null || packs <= 0)) errors["packSize"] = "Enter a positive whole number for the pack size."
    if (packLabel.isEmpty() && draft.packSize.isNotBlank()) errors["packSize"] = "Clear the pack label or enter a positive pack size."
    if (draft.piecesPerPack.isNotBlank() && (draft.piecesPerPack.toIntOrNull() ?: 0) <= 0) errors["piecesPerPack"] = "Pieces per pack must be a positive whole number."
    validatePrice(draft.retailPrice, "retailPrice", "Pack price", errors)
    validateMinimum(draft.minRetailPrice, "minRetailPrice", "Minimum pack price", draft.retailPrice, errors)
    if (packLabel.isNotEmpty()) {
        validatePrice(draft.bagPrice, "bagPrice", "${packLabel} price", errors)
        validateMinimum(draft.minBagPrice, "minBagPrice", "Minimum $packLabel price", draft.bagPrice, errors)
    }
    val hasHalfValue = draft.halfBagPrice.isNotBlank() || draft.minHalfBagPrice.isNotBlank()
    if (hasHalfValue) {
        validatePrice(draft.halfBagPrice, "halfBagPrice", "Half-bag price", errors)
        validateMinimum(draft.minHalfBagPrice, "minHalfBagPrice", "Minimum half-bag price", draft.halfBagPrice, errors)
        if (packs != null && packs % 2 != 0) errors[if (legacyDraft) "packsPerBag" else "packSize"] = if (legacyDraft) "Half Bag requires an even number of packs per bag." else "Half Bag requires an even number of base units."
    }
    if (draft.costPerPack.isNotBlank() && !Regex("^(?=.*[1-9])\\d{1,10}(\\.\\d{1,4})?$").matches(draft.costPerPack.trim())) {
        errors["costPerPack"] = "Enter a purchase cost above ₦0, with up to 4 decimal places."
    }
    return errors
}

private fun validatePrice(value: String, field: String, label: String, errors: MutableMap<String, String>): BigDecimal? {
    val parsed = value.trim().toBigDecimalOrNull()
    if (parsed == null || parsed <= BigDecimal.ZERO) {
        errors[field] = "$label must be greater than zero."
        return null
    }
    return parsed
}

private fun validateMinimum(value: String, field: String, label: String, defaultValue: String, errors: MutableMap<String, String>) {
    val minimum = value.trim().toBigDecimalOrNull()
    val price = defaultValue.trim().toBigDecimalOrNull()
    if (minimum == null || minimum <= BigDecimal.ZERO || price == null || minimum > price) {
        errors[field] = "$label must be positive and no higher than the default price."
    }
}
