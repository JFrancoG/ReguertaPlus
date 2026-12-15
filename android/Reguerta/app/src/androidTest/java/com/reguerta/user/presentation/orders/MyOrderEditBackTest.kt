package com.reguerta.user.presentation.orders

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reguerta.user.R
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.products.ProductStockMode
import com.reguerta.user.presentation.home.HomeShellTopBar
import com.reguerta.user.presentation.home.MyOrderEditToolbarButton
import com.reguerta.user.ui.theme.ReguertaTheme
import java.time.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MyOrderEditBackTest {
    @get:Rule val composeRule = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("reguerta_my_order_cart", Context.MODE_PRIVATE)

    @Before
    fun seedSavedOrder() {
        clearOrder()
        preferences.edit().putString(ConfirmedQuantities, SavedSelection).commit()
    }

    @After
    fun clearOrder() {
        preferences.edit()
            .remove(ConfirmedQuantities)
            .remove(DraftQuantities)
            .remove("member__week_2026-W51.eco_options")
            .remove("member__week_2026-W51.confirmed_eco_options")
            .commit()
    }

    @Test
    fun unchangedEditReturnsFromCatalogueAndCartBeforeLeavingTheOrder() {
        showOrders()

        editOrder()
        toolbarBack()
        composeRule.onNodeWithContentDescription(label(R.string.my_order_edit_confirmed_action)).assertIsDisplayed()

        editOrder()
        composeRule.onNodeWithContentDescription(label(R.string.my_order_view_cart_action)).performClick()
        composeRule.onNodeWithText(label(R.string.my_order_finalize_action)).assertIsNotEnabled()
        pressBack()
        composeRule.onNodeWithContentDescription(label(R.string.my_order_edit_confirmed_action)).assertIsDisplayed()

        toolbarBack()
        composeRule.onNodeWithText("Open order").assertIsDisplayed()
        assertEquals(SavedSelection, preferences.getString(ConfirmedQuantities, null))
    }

    @Test
    fun clearingAllItemsSurvivesLeavingAsADraftAndUndoReturnsToSavedSummary() {
        showOrders()

        editOrder()
        val removeLast = composeRule.onAllNodesWithContentDescription(label(R.string.my_order_decrease_action))
            .onFirst().assertIsDisplayed().fetchSemanticsNode().config[SemanticsActions.OnClick].action
        val back = composeRule.onNodeWithContentDescription(label(R.string.common_action_back))
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action
        composeRule.runOnIdle {
            checkNotNull(removeLast).invoke()
            checkNotNull(back).invoke()
        }
        composeRule.onNodeWithText("Open order").performClick()
        val add = composeRule.onAllNodesWithText(label(R.string.my_order_add_action)).onFirst().assertIsDisplayed()
        assertEquals("{}", preferences.getString(DraftQuantities, null))
        assertEquals(SavedSelection, preferences.getString(ConfirmedQuantities, null))

        add.performClick()
        toolbarBack()
        composeRule.onNodeWithContentDescription(label(R.string.my_order_edit_confirmed_action)).assertIsDisplayed()
        assertEquals(SavedSelection, preferences.getString(ConfirmedQuantities, null))
    }

    private fun showOrders() {
        composeRule.setContent {
            ReguertaTheme {
                var isOrderVisible by remember { mutableStateOf(true) }
                if (isOrderVisible) {
                    var cartUnits by remember { mutableIntStateOf(0) }
                    var cartOpenRequests by remember { mutableIntStateOf(0) }
                    var isReadOnly by remember { mutableStateOf(false) }
                    var editAction by remember { mutableStateOf<(() -> Unit)?>(null) }
                    var returnAction by remember { mutableStateOf<(() -> Boolean)?>(null) }
                    Column {
                        HomeShellTopBar(
                            title = "",
                            canNavigateBack = true,
                            showsNotificationsAction = false,
                            hasNotificationIndicator = false,
                            showsCartAction = !isReadOnly,
                            cartUnits = cartUnits,
                            onBack = { if (returnAction?.invoke() != true) isOrderVisible = false },
                            onOpenMenu = {},
                            onOpenNotifications = {},
                            onOpenCart = { cartOpenRequests++ },
                            trailingContent = editAction?.let { action -> { MyOrderEditToolbarButton(onClick = action) } },
                        )
                        MyOrderRoute(
                            currentMember = null,
                            members = emptyList(),
                            catalogProducts = listOf(Basket),
                            seasonalCommitments = emptyList(),
                            defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
                            deliveryCalendarOverrides = emptyList(),
                            nowOverrideMillis = Instant.parse("2026-12-18T12:00:00Z").toEpochMilli(),
                            isLoading = false,
                            cartOpenRequests = cartOpenRequests,
                            routeEntryRequests = 0,
                            sessionEpoch = 0,
                            onRefresh = {},
                            onCartUnitsChange = { cartUnits = it },
                            onReadOnlyModeChange = { isReadOnly = it },
                            onEditConfirmedOrderActionChange = { editAction = it },
                            onReturnToConfirmedOrderActionChange = { returnAction = it },
                            onCheckoutSuccessAcknowledge = { error("The edit must not submit an order") },
                        )
                    }
                } else {
                    Button(onClick = { isOrderVisible = true }) { Text("Open order") }
                }
            }
        }
    }

    private fun editOrder() =
        composeRule.onNodeWithContentDescription(label(R.string.my_order_edit_confirmed_action)).performClick()

    private fun toolbarBack() =
        composeRule.onNodeWithContentDescription(label(R.string.common_action_back)).performClick()

    private fun label(id: Int) = context.getString(id)

    private companion object {
        const val ConfirmedQuantities = "member__week_2026-W51.confirmed_quantities"
        const val DraftQuantities = "member__week_2026-W51.quantities"
        const val SavedSelection = "{\"basket\":1}"
        val Basket = Product(
            id = "basket",
            vendorId = "producer",
            companyName = "Huerta Norte",
            name = "Ecocesta",
            description = "",
            productImageUrl = null,
            price = 13.0,
            unitName = "unit",
            unitAbbreviation = "ud.",
            unitPlural = "units",
            unitQty = 1.0,
            packContainerName = "Ecocesta",
            packContainerAbbreviation = null,
            packContainerPlural = "Ecocestas",
            packContainerQty = 1.0,
            isAvailable = true,
            stockMode = ProductStockMode.INFINITE,
            stockQty = null,
            isEcoBasket = true,
            isCommonPurchase = false,
            commonPurchaseType = null,
            archived = false,
            createdAtMillis = 0,
            updatedAtMillis = 0,
        )
    }
}
