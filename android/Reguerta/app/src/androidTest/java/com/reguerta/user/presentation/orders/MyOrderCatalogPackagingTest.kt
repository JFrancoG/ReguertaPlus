package com.reguerta.user.presentation.orders

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.products.ProductStockMode
import com.reguerta.user.ui.theme.ReguertaTheme
import java.text.NumberFormat
import java.time.Instant
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MyOrderCatalogPackagingTest {
    @get:Rule val composeRule = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("reguerta_my_order_cart", Context.MODE_PRIVATE)

    @Before
    @After
    fun clearOrder() {
        preferences.edit()
            .remove("$StorageKey.quantities")
            .remove("$StorageKey.eco_options")
            .remove("$StorageKey.confirmed_quantities")
            .remove("$StorageKey.confirmed_eco_options")
            .commit()
    }

    @Test
    fun showsDescriptionBetweenTheNameAndTheSinglePackagingLine() {
        showOrders(Tomatoes)

        val name = composeRule.onNodeWithText("Tomates").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val description = composeRule.onNodeWithText("Tomates maduros").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val packaging = composeRule.onNodeWithText(packagingLine(1.0)).assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot

        assertTrue(name.bottom <= description.top && description.bottom <= packaging.top)
    }

    @Test
    fun suppressesDescriptionThatRepeatsLocalizedPackaging() {
        val description = " ${quantityText(2.0)}\tCAJAS   ${quantityText(0.5)} KG "
        showOrders(Tomatoes.copy(description = description, unitQty = 0.5))

        composeRule.onNodeWithText(packagingLine(0.5)).assertIsDisplayed()
        composeRule.onAllNodesWithText("CAJAS", substring = true).assertCountEquals(0)
    }

    @Test
    fun activeSavedOrderDisplaysTheSameLocalizedContainerAndMeasure() {
        preferences.edit().putString("$StorageKey.confirmed_quantities", "{\"tomatoes\":1}").commit()
        showOrders(Tomatoes.copy(unitQty = 0.5))

        composeRule.onNodeWithText(packagingLine(0.5)).assertIsDisplayed()
    }

    private fun showOrders(product: Product) {
        composeRule.setContent {
            ReguertaTheme {
                MyOrderRoute(
                    currentMember = null,
                    members = emptyList(),
                    catalogProducts = listOf(product),
                    seasonalCommitments = emptyList(),
                    defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
                    deliveryCalendarOverrides = emptyList(),
                    nowOverrideMillis = Instant.parse("2027-01-15T12:00:00Z").toEpochMilli(),
                    isLoading = false,
                    cartOpenRequests = 0,
                    routeEntryRequests = 0,
                    sessionEpoch = 0,
                    onRefresh = {},
                    onCartUnitsChange = {},
                    onCheckoutSuccessAcknowledge = { error("The catalogue must not submit an order") },
                )
            }
        }
    }

    private fun packagingLine(measure: Double): String = "${quantityText(2.0)} Cajas ${quantityText(measure)} kg"

    private fun quantityText(quantity: Double): String =
        NumberFormat.getNumberInstance(context.resources.configuration.locales[0]).format(quantity)

    private companion object {
        const val StorageKey = "member__week_2027-W02"
        val Tomatoes = Product(
            id = "tomatoes",
            vendorId = "producer",
            companyName = "Huerta Norte",
            name = "Tomates",
            description = "Tomates maduros",
            productImageUrl = null,
            price = 2.0,
            unitName = "kilogramo",
            unitAbbreviation = "kg",
            unitPlural = "kilogramos",
            unitQty = 1.0,
            packContainerName = "Caja",
            packContainerAbbreviation = null,
            packContainerPlural = "Cajas",
            packContainerQty = 2.0,
            isAvailable = true,
            stockMode = ProductStockMode.INFINITE,
            stockQty = null,
            isEcoBasket = false,
            isCommonPurchase = false,
            commonPurchaseType = null,
            archived = false,
            createdAtMillis = 0,
            updatedAtMillis = 0,
        )
    }
}
