package com.reguerta.user.presentation.orders

import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.products.ProductStockMode
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductPackagingLineTest {
    @Test
    fun packagingLineKeepsContainerAndMeasureQuantitiesSeparate() {
        val product = product(packContainerQty = 1.0)

        assertEquals("Caja 6 ud(s).", product.packagingLine())
        assertEquals("2 Cajas 6 ud(s).", product(packContainerQty = 2.0).packagingLine())
        assertEquals("Caja 6 ud(s).", product(packContainerQty = 0.5).packagingLine())
        assertEquals("2 Caja 6 ud(s).", product(packContainerQty = 2.0).copy(packContainerPlural = null).packagingLine())
        assertEquals(
            "Caja 0,5 kg",
            product.copy(unitQty = 0.5, unitAbbreviation = "kg").packagingLine(Locale.forLanguageTag("es-ES")),
        )
    }

    @Test
    fun packagingKeepsOneMeasureAndFormatsBothQuantitiesInTheSelectedLocale() {
        val product = product(packContainerQty = 2.5).copy(unitQty = 1.0, unitAbbreviation = "kg")

        assertEquals("2,5 Cajas 1 kg", product.packagingLine(Locale.forLanguageTag("es-ES")))
        assertEquals("2.5 Cajas 1 kg", product.packagingLine(Locale.US))
        assertEquals("2,5 Cajas 0,5 kg", product.copy(unitQty = 0.5).packagingLine(Locale.forLanguageTag("es-ES")))
    }

    @Test
    fun personalOrderPackagingLineLocalizesOnlyTheSingularUnitMeasure() {
        assertEquals("Ecocesta 1 ud.", localizedPersonalOrderPackagingLine("Ecocesta 1 ud(s).", "1 ud."))
        assertEquals("Box 1 unit", localizedPersonalOrderPackagingLine("Box 1 ud(s).", "1 unit"))
        assertEquals("Caja 11 ud(s).", localizedPersonalOrderPackagingLine("Caja 11 ud(s).", "1 ud."))
        assertEquals("Caja 1,1 ud(s).", localizedPersonalOrderPackagingLine("Caja 1,1 ud(s).", "1 ud."))
        assertEquals("Caja 1 kg", localizedPersonalOrderPackagingLine("Caja 1 kg", "1 ud."))
    }

    private fun product(packContainerQty: Double): Product = Product(
        id = "eggs",
        vendorId = "producer_even",
        companyName = "Yemaya",
        name = "Huevos media docena",
        description = "",
        productImageUrl = null,
        price = 2.25,
        unitName = "unidad",
        unitAbbreviation = null,
        unitPlural = "ud(s).",
        unitQty = 6.0,
        packContainerName = "Caja",
        packContainerAbbreviation = null,
        packContainerPlural = "Cajas",
        packContainerQty = packContainerQty,
        isAvailable = true,
        stockMode = ProductStockMode.INFINITE,
        stockQty = null,
        isEcoBasket = false,
        isCommonPurchase = false,
        commonPurchaseType = null,
        archived = false,
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
    )
}
