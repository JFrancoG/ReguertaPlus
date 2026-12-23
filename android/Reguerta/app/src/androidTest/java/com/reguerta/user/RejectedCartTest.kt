package com.reguerta.user

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reguerta.user.presentation.orders.RejectedCart
import com.reguerta.user.ui.theme.ReguertaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RejectedCartTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun soldOutHasNoDraftTotalOrCheckoutAction() {
        composeRule.setContent { ReguertaTheme { RejectedCart("Manzana de ensayo") } }
        composeRule.onNodeWithText("Compra rechazada").assertIsDisplayed()
        composeRule.onNodeWithText("A pagar · 0,00 €").assertIsDisplayed()
        composeRule.onNodeWithText("2,50", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Finalizar pedido").assertDoesNotExist()
    }
}
