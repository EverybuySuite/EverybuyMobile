package com.everybuy.mobile.core.util

import com.everybuy.mobile.data.ProductDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductUnitsTest {
    @Test fun `custom base and pack labels convert and format stock`() {
        val product = ProductDto(id = "p1", name = "Water", baseUnit = "bottle", packName = "crate", packSize = 12, stockPacks = 25)

        assertEquals(listOf("bottle", "crate"), product.unitLabels())
        assertEquals(1, product.unitsPerStockUnit("Bottle"))
        assertEquals(12, product.unitsPerStockUnit("CRATE"))
        assertEquals("2 crate + 1 bottle", product.formatStockCount(25))
    }

    @Test fun `single unit product has no larger pack and uses its chosen label`() {
        val product = ProductDto(id = "p2", name = "Egg", baseUnit = "egg", packName = null, packSize = null, stockPacks = 6)

        assertEquals(listOf("egg"), product.unitLabels())
        assertEquals("6 egg", product.formatStockCount(6))
        assertTrue(product.packUnitLabel() == null)
        assertEquals(0, product.unitsPerStockUnit("Box"))
    }
}
