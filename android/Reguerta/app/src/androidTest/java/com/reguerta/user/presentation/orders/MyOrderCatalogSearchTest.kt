package com.reguerta.user.presentation.orders

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reguerta.user.R
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.products.ProductStockMode
import com.reguerta.user.ui.theme.ReguertaTheme
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MyOrderCatalogSearchTest {
    @get:Rule val composeRule = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun catalogExtendsBehindSearchAndLastAddControlScrollsAboveIt() {
        val products = (1..6).map { index ->
            Tomatoes.copy(
                id = "tomatoes-$index",
                name = "Tomates $index",
                stockMode = if (index == 6) ProductStockMode.FINITE else ProductStockMode.INFINITE,
                stockQty = if (index == 6) 7.0 else null,
            )
        }
        showOrders(products)

        val list = composeRule.onAllNodes(hasScrollAction()).onFirst()
        val search = composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        val searchTop = search.fetchSemanticsNode().boundsInRoot.top
        assertTrue(list.fetchSemanticsNode().boundsInRoot.bottom > searchTop)

        // The producer heading is the first item in this fixture.
        list.performScrollToIndex(products.size)
        composeRule.onNodeWithText("Tomates 6").assertIsDisplayed()
        val lastAdd = composeRule.onAllNodesWithText(label(R.string.my_order_add_action)).onLast().assertIsDisplayed()
        val stock = composeRule.onNodeWithText(context.getString(R.string.my_order_stock_remaining_format, "7"))
            .assertIsDisplayed()
        assertTrue(lastAdd.fetchSemanticsNode().boundsInRoot.bottom <= searchTop)
        assertTrue(stock.fetchSemanticsNode().boundsInRoot.bottom <= searchTop)
    }

    @Test
    fun focusedSearchKeepsNoticeAndClearReachableUntilTheCatalogMatchesAgain() {
        showOrders(listOf(Tomatoes))

        val search = composeRule.onNode(hasSetTextAction()).performClick().assertIsFocused()
        search.performTextReplacement("manzanas")
        val noMatches = composeRule.onNodeWithText(label(R.string.my_order_products_no_search_matches))
            .assertIsDisplayed()
        val clear = composeRule.onNodeWithContentDescription(label(R.string.common_action_clear)).assertIsDisplayed()
        assertTrue(noMatches.fetchSemanticsNode().boundsInRoot.bottom <= search.fetchSemanticsNode().boundsInRoot.top)
        composeRule.onAllNodesWithText(label(R.string.products_refresh_action)).assertCountEquals(0)

        clear.performClick()
        search.assertIsFocused()
        composeRule.onNodeWithText(Tomatoes.name).assertIsDisplayed()
        composeRule.onAllNodesWithText(label(R.string.my_order_products_no_search_matches)).assertCountEquals(0)
    }

    @Test
    fun emptyCatalogRetainsItsMessageAndRefreshEvenAfterTyping() {
        showOrders(emptyList())

        composeRule.onNode(hasSetTextAction()).performTextReplacement("manzanas")
        composeRule.onNodeWithText(label(R.string.my_order_products_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(label(R.string.products_refresh_action)).assertIsDisplayed()
        composeRule.onAllNodesWithText(label(R.string.my_order_products_no_search_matches)).assertCountEquals(0)
    }

    private fun showOrders(products: List<Product>) {
        composeRule.setContent {
            ReguertaTheme {
                Box(
                    modifier = Modifier.fillMaxSize().imePadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                ) {
                    MyOrderRoute(
                        currentMember = null,
                        members = emptyList(),
                        catalogProducts = products,
                        seasonalCommitments = emptyList(),
                        defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
                        deliveryCalendarOverrides = emptyList(),
                        nowOverrideMillis = Instant.parse("2027-01-22T12:00:00Z").toEpochMilli(),
                        isLoading = false,
                        cartOpenRequests = 0,
                        routeEntryRequests = 0,
                        sessionEpoch = 0,
                        onRefresh = {},
                        onCartUnitsChange = {},
                        onEditConfirmedOrderActionChange = {},
                        onReturnToConfirmedOrderActionChange = {},
                        onCheckoutSuccessAcknowledge = { error("Searching must not submit an order") },
                    )
                }
            }
        }
    }

    private fun label(id: Int) = context.getString(id)

    private companion object {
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
            packContainerQty = 1.0,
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
