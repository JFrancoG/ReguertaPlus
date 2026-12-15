package com.reguerta.user.presentation.settings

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
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.MemberRole
import com.reguerta.user.domain.calendar.DeliveryCalendarZoneId
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftStatus
import com.reguerta.user.domain.shifts.ShiftType
import com.reguerta.user.ui.theme.ReguertaTheme
import java.time.Duration
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeliveryCalendarWeekPickerDialogTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun savingKeepsSheetOpenAndDisablesWeekSelection() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val nextDay = context.getString(R.string.delivery_calendar_editor_action_next)
        val save = context.getString(R.string.delivery_calendar_editor_action_save_exception)
        val weekKey = "2026-W51"
        val nextWeekKey = "2026-W52"
        val millisPerWeek = Duration.ofDays(7).toMillis()
        val dayOfDelivery = LocalDate.of(2026, 12, 16).atStartOfDay(DeliveryCalendarZoneId).toInstant().toEpochMilli()
        val member = Member(
            id = "admin",
            displayName = "Ana Admin",
            normalizedEmail = "ana@example.test",
            authUid = "test-admin",
            roles = setOf(MemberRole.MEMBER, MemberRole.ADMIN),
            isActive = true,
            producerCatalogEnabled = false,
        )
        val shift = ShiftAssignment(
            id = "december-delivery",
            type = ShiftType.DELIVERY,
            dateMillis = dayOfDelivery,
            assignedUserIds = listOf(member.id),
            helperUserId = null,
            status = ShiftStatus.PLANNED,
            source = "test",
            createdAtMillis = 0L,
            updatedAtMillis = 0L,
        )
        var isOpen by mutableStateOf(true)
        var isSaving by mutableStateOf(false)
        var saveRequests = 0

        composeRule.setContent {
            ReguertaTheme {
                if (isOpen) {
                    DeliveryCalendarWeekPickerDialog(
                        currentMember = member,
                        futureWeeks = listOf(
                            shift,
                            shift.copy(id = "next-delivery", dateMillis = dayOfDelivery + millisPerWeek),
                        ),
                        overrides = emptyList(),
                        defaultDeliveryDayOfWeek = DeliveryWeekday.WEDNESDAY,
                        nowMillis = dayOfDelivery - millisPerWeek,
                        isSaving = isSaving,
                        isLoading = false,
                        onDismiss = { isOpen = false },
                        onSaveOverride = { _, _, _, _ ->
                            saveRequests++
                            isSaving = true
                        },
                    )
                }
            }
        }

        val week = composeRule.onNodeWithText(weekKey, substring = true)
        composeRule.onNodeWithContentDescription(nextDay).performClick()
        composeRule.onNodeWithText(save).performClick()
        week.assertIsNotEnabled().performTouchInput { click(center) }
        composeRule.onAllNodesWithText(weekKey, substring = true).assertCountEquals(1)
        composeRule.onAllNodesWithText(nextWeekKey, substring = true).assertCountEquals(0)
        pressBack()
        week.assertIsDisplayed()
        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(1, saveRequests)
            isSaving = false
        }

        week.assertIsEnabled().performTouchInput { click(center) }
        composeRule.onAllNodesWithText(weekKey, substring = true).assertCountEquals(2)
        val nextWeek = composeRule.onNodeWithText(nextWeekKey, substring = true)
        nextWeek.assertIsDisplayed().performClick()
        nextWeek.assertIsDisplayed()
    }
}
