package com.reguerta.user.domain.products

import com.reguerta.user.domain.orders.toIsoWeekStartDate
import java.math.BigDecimal

internal const val MaxEcoBasketPriceCents = 99_999_999L

internal data class EcoBasketPriceSchedule(
    val baselinePriceCents: Long?,
    val changes: Map<String, Long>,
) {
    init {
        require(baselinePriceCents == null || baselinePriceCents in 1..MaxEcoBasketPriceCents)
        require(changes.all { (key, price) -> key.toIsoWeekStartDate() != null && price in 1..MaxEcoBasketPriceCents })
    }

    fun priceFor(weekKey: String): Double? = (
        changes.keys.filter { it <= weekKey }.maxOrNull()?.let(changes::get) ?: baselinePriceCents
    )?.toEuroPrice()
}

internal data class EcoBasketPricingWeek(
    val weekKey: String,
    val ordersOpenAtMillis: Long,
    val priceCents: Long?,
    val scheduledPriceCents: Long?,
)

internal interface EcoBasketPricingRepository {
    suspend fun getSchedule(): EcoBasketPriceSchedule?
    suspend fun getEligibleWeeks(session: EcoBasketPricingAdminSession): List<EcoBasketPricingWeek>
    suspend fun schedule(session: EcoBasketPricingAdminSession, weekKey: String, priceCents: Long): List<EcoBasketPricingWeek>
}

internal class EcoBasketPricingAdminSession(
    val uid: String,
    val environment: String,
    val requireCurrent: () -> Unit,
)

internal enum class EcoBasketPricingErrorReason { WEEK_OPEN, LEGACY_CONFLICT }

internal class EcoBasketPricingException(val reason: EcoBasketPricingErrorReason) : Exception()

internal fun Long.toEuroPrice(): Double = this / 100.0

internal fun String.toEcoBasketPriceCents(): Long? {
    val amount = trim().replace(',', '.')
    if (!Regex("[0-9]{1,6}(\\.[0-9]{1,2})?").matches(amount)) return null
    return BigDecimal(amount).movePointRight(2).longValueExact().takeIf { it in 1..MaxEcoBasketPriceCents }
}

internal fun agreedLegacyEcoBasketPrice(products: List<Product>): Double? {
    val prices = products.filter { it.isEcoBasket && !it.archived }.map { product ->
        product.price.toString().toEcoBasketPriceCents() ?: return null
    }
    return prices.distinct().singleOrNull()?.toEuroPrice()
}
