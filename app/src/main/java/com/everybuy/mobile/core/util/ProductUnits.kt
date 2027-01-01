package com.everybuy.mobile.core.util

import com.everybuy.mobile.data.ProductDto

/** Unit labels are product data, not an application-wide enum. */
fun ProductDto.baseUnitLabel(): String = baseUnit.trim().ifBlank { "Pack" }

fun ProductDto.packUnitLabel(): String? = packName?.trim()?.takeIf { it.isNotEmpty() }

fun ProductDto.packUnitSize(): Int? = packUnitLabel()?.let { (packSize ?: packsPerBag).takeIf { size -> size > 0 } }

fun ProductDto.unitLabels(): List<String> = buildList {
    add(baseUnitLabel())
    packUnitLabel()?.let { label -> if (none { it.equals(label, ignoreCase = true) }) add(label) }
}

fun ProductDto.unitsPerStockUnit(label: String): Int {
    return when {
        label.equals(baseUnitLabel(), ignoreCase = true) -> 1
        packUnitLabel()?.equals(label, ignoreCase = true) == true -> packUnitSize() ?: 1
        label.equals("Bag", ignoreCase = true) && packUnitLabel() != null -> packUnitSize() ?: 1
        label.equals("Half Bag", ignoreCase = true) && packsPerBag > 0 && packsPerBag % 2 == 0 -> packsPerBag / 2
        label.equals("Pack", ignoreCase = true) && baseUnitLabel().equals("Pack", ignoreCase = true) -> 1
        else -> 0
    }
}

fun ProductDto.priceForUnit(label: String): String = when {
    label.equals("Half Bag", ignoreCase = true) -> halfBagPrice.orEmpty()
    packUnitLabel()?.equals(label, ignoreCase = true) == true || label.equals("Bag", ignoreCase = true) -> bagPrice
    else -> retailPrice
}

fun ProductDto.minimumPriceForUnit(label: String): String = when {
    label.equals("Half Bag", ignoreCase = true) -> minHalfBagPrice.orEmpty()
    packUnitLabel()?.equals(label, ignoreCase = true) == true || label.equals("Bag", ignoreCase = true) -> minBagPrice
    else -> minRetailPrice
}

fun ProductDto.formatStockCount(count: Int): String {
    val packSize = packUnitSize()
    val packLabel = packUnitLabel()
    if (packSize == null || packLabel == null) return "$count ${baseUnitLabel()}"
    val packs = count / packSize
    val loose = count % packSize
    return buildList {
        if (packs > 0) add("$packs $packLabel")
        if (loose > 0 || packs == 0) add("$loose ${baseUnitLabel()}")
    }.joinToString(" + ")
}

fun formatUnitCount(count: Int, label: String): String = "$count ${label.trim().ifBlank { "unit" }}"
