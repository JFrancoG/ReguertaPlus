package com.reguerta.user.presentation.orders

import com.reguerta.user.domain.products.EcoBasketPriceSchedule
import com.reguerta.user.domain.products.MaxEcoBasketPriceCents
import com.reguerta.user.domain.products.toEcoBasketPriceCents
import kotlin.math.abs
import kotlin.math.roundToLong

internal fun Map<String, Any?>.savedOrderUnitPrice(): Double? {
    // Imported lines may have a catalogue price snapshot that differs from the amount actually paid.
    if (!containsKey("subtotal")) return this["priceAtOrder"].toSavedOrderNumber()?.canonicalSavedUnitPrice()
    val quantity = this["quantity"].toSavedOrderNumber()?.takeIf { it > 0.0 } ?: return null
    val subtotal = this["subtotal"].toSavedOrderNumber()?.takeIf { it >= 0.0 } ?: return null
    return (subtotal / quantity).canonicalSavedUnitPrice()
}

private fun Double.canonicalSavedUnitPrice(): Double? {
    val cents = this * 100.0
    if (!cents.isFinite() || cents !in 0.0..MaxEcoBasketPriceCents.toDouble()) return null
    val roundedCents = cents.roundToLong()
    return (roundedCents / 100.0).takeIf { abs(cents - roundedCents) < 0.000001 }
}

internal fun ecoBasketQuoteMatches(
    shownPrice: Double,
    previousLinePrices: List<Double?>,
    priceSchedule: EcoBasketPriceSchedule?,
    weekKey: String,
    legacyListingPrice: Double? = null,
): Boolean = when {
    previousLinePrices.isNotEmpty() -> previousLinePrices.all { it == shownPrice }
    priceSchedule != null -> priceSchedule.priceFor(weekKey) == shownPrice
    else -> legacyListingPrice?.toString()?.toEcoBasketPriceCents()?.let { cents ->
        cents == shownPrice.toString().toEcoBasketPriceCents()
    } == true
}

private fun Any?.toSavedOrderNumber(): Double? = when (this) {
    is Number -> toDouble()
    is String -> replace(',', '.').toDoubleOrNull()
    else -> null
}?.takeIf(Double::isFinite)
