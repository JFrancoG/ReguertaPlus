package com.reguerta.user.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reguerta.user.R
import com.reguerta.user.domain.products.EcoBasketPricingErrorReason
import com.reguerta.user.domain.products.EcoBasketPricingException
import com.reguerta.user.domain.products.EcoBasketPricingWeek
import com.reguerta.user.ui.theme.ReguertaTheme
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdminEcoBasketPriceSectionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun backKeepsPendingPriceVisibleAndClosesAfterFailedSave() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val programPrice = context.getString(R.string.settings_eco_basket_price_action)
        val applyFrom = context.getString(R.string.settings_eco_basket_price_apply_from)
        val saveFailure = context.getString(R.string.settings_eco_basket_price_save_failed)
        val week = EcoBasketPricingWeek("2026-W51", 1797591600000L, 1_300L, null)
        val releaseSave = CompletableDeferred<Unit>()
        var isSheetVisible by mutableStateOf(false)
        val requests = mutableListOf<Pair<String, Long>>()

        composeRule.setContent {
            ReguertaTheme {
                Column {
                    AdminEcoBasketPriceSection(
                        isSheetVisible = isSheetVisible,
                        onOpenSheet = { isSheetVisible = true },
                        onDismissSheet = { isSheetVisible = false },
                        onLoadWeeks = { listOf(week) },
                        onSchedule = { weekKey, priceCents ->
                            requests += weekKey to priceCents
                            releaseSave.await()
                            throw IOException("Simulated scheduling rejection")
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithText(programPrice).performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("14")
        val submit = composeRule.onAllNodesWithText(programPrice).onLast()
        submit.assertIsEnabled().performClick()
        pressBack()

        composeRule.onNodeWithText(applyFrom).assertIsDisplayed()
        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        submit.assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(listOf(week.weekKey to 1_400L), requests)
            releaseSave.complete(Unit)
        }

        composeRule.onNodeWithText(saveFailure).assertIsDisplayed()
        submit.assertIsEnabled()
        pressBack()
        composeRule.onAllNodesWithText(applyFrom).assertCountEquals(0)
        composeRule.onNodeWithText(programPrice).assertIsEnabled()
    }

    @Test
    fun showsSpecificLoadConflictAndClearsLoadErrorsAfterRetry() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val programPrice = context.getString(R.string.settings_eco_basket_price_action)
        val conflict = context.getString(R.string.settings_eco_basket_price_legacy_conflict)
        val loadFailure = context.getString(R.string.settings_eco_basket_price_load_failed)
        val applyFrom = context.getString(R.string.settings_eco_basket_price_apply_from)
        val retry = context.getString(R.string.products_retry)
        val week = EcoBasketPricingWeek("2026-W51", 1797591600000L, 1_300L, null)
        var loads = 0
        var isSheetVisible by mutableStateOf(false)

        composeRule.setContent {
            ReguertaTheme {
                Column {
                    AdminEcoBasketPriceSection(
                        isSheetVisible = isSheetVisible,
                        onOpenSheet = { isSheetVisible = true },
                        onDismissSheet = { isSheetVisible = false },
                        onLoadWeeks = {
                            loads += 1
                            when (loads) {
                                1 -> throw EcoBasketPricingException(EcoBasketPricingErrorReason.LEGACY_CONFLICT)
                                2 -> throw IOException("Simulated unavailable weeks")
                                else -> listOf(week)
                            }
                        },
                        onSchedule = { _, _ -> error("Loading weeks does not schedule a price") },
                    )
                }
            }
        }

        composeRule.onNodeWithText(programPrice).performClick()
        composeRule.onNodeWithText(conflict).assertIsDisplayed()
        composeRule.onAllNodesWithText(loadFailure).assertCountEquals(0)
        composeRule.onAllNodesWithText(applyFrom).assertCountEquals(0)

        composeRule.onNodeWithText(retry).assertIsEnabled().performClick()
        composeRule.onNodeWithText(loadFailure).assertIsDisplayed()
        composeRule.onAllNodesWithText(conflict).assertCountEquals(0)
        composeRule.onAllNodesWithText(applyFrom).assertCountEquals(0)

        composeRule.onNodeWithText(retry).assertIsEnabled().performClick()
        composeRule.onNodeWithText(applyFrom).assertIsDisplayed()
        composeRule.onAllNodesWithText(conflict).assertCountEquals(0)
        composeRule.onAllNodesWithText(loadFailure).assertCountEquals(0)
        composeRule.onAllNodesWithText(retry).assertCountEquals(0)
        composeRule.runOnIdle { assertEquals(3, loads) }
    }
}
