package com.reguerta.user

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.reguerta.user.presentation.settings.SettingsRoute
import com.reguerta.user.ui.theme.AppAppearance
import com.reguerta.user.ui.theme.ReguertaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsClockTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val changes = mutableListOf<Int?>()

    @Test
    fun clockWorksWithoutImpersonation() {
        render(true)
        node(R.string.settings_develop_impersonation_title).assertDoesNotExist()
        node(R.string.settings_develop_next_day).performScrollTo().performClick()
        node(R.string.settings_develop_previous_day).performScrollTo().performClick()
        node(R.string.settings_develop_reset).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(1, -1, null), changes) }
    }

    @Test
    fun disabledClockHidesControls() {
        render(false)
        node(R.string.settings_develop_clock_title).assertDoesNotExist()
        node(R.string.settings_develop_next_day).assertDoesNotExist()
    }

    private fun node(id: Int) = compose.onNodeWithText(context.getString(id))

    private fun render(enabled: Boolean) {
        compose.setContent {
            ReguertaTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SettingsRoute(
                        appAppearance = AppAppearance.SYSTEM,
                        currentMember = null,
                        authenticatedMember = null,
                        members = emptyList(),
                        shifts = emptyList(),
                        deliveryCalendarOverrides = emptyList(),
                        defaultDeliveryDayOfWeek = null,
                        isLoadingDeliveryCalendar = false,
                        isSavingDeliveryCalendar = false,
                        isSubmittingShiftPlanningRequest = false,
                        shiftPlanningObservation = null,
                        shiftPlanningCandidate = null,
                        isLoadingShiftPlanningCandidate = false,
                        isRefreshingShiftsAfterActivation = false,
                        isUpdatingProducerCatalogVisibility = false,
                        isTestClockEnabled = enabled,
                        isDevelopImpersonationEnabled = false,
                        nowOverrideMillis = null,
                        onImpersonateMember = { error("Unexpected impersonation") },
                        onClearImpersonation = {},
                        onSetNowOverrideMillis = { check(it == null); changes.add(null) },
                        onShiftNowByDays = { changes.add(it) },
                        onAppAppearanceChanged = {},
                        onSetProducerCatalogVisibility = { _, _ -> },
                        onSaveDeliveryCalendarOverride = { _, _, _, _ -> },
                        onSubmitShiftPlanningRequest = { _, _, _ -> },
                        onStageShiftPlanningPreview = {},
                    )
                }
            }
        }
    }
}
