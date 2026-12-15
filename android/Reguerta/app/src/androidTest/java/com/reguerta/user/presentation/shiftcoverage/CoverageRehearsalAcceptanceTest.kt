package com.reguerta.user.presentation.shiftcoverage

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.Density
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.platform.app.InstrumentationRegistry
import com.reguerta.user.R
import com.reguerta.user.data.shiftcoverage.LocalCoverageRehearsalAccess
import com.reguerta.user.domain.shiftcoverage.CoverageRehearsalAccess
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageCommand
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageFailure
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageRepository
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSession
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSnapshot
import com.reguerta.user.ui.theme.ReguertaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Opt-in real emulator transport with production Compose; cancelling must not mutate either case. */
class CoverageRehearsalAcceptanceTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var model: CoverageRehearsalViewModel

    @Test fun absenceCanBeCancelledWithKeyboardOpenAtLargeText() {
        start("a")
        val before = compose.runOnIdle { model.coverage.state.value.snapshot }
        show("coverage.open")
        compose.onNodeWithTag("coverage.open").performClick()
        compose.onNodeWithTag("coverage.reason").performScrollTo().performClick().performTextInput("Keyboard cancellation check")
        lateinit var dialogView: android.view.View
        onView(isRoot()).inRoot(isDialog()).check { view, _ -> dialogView = view }
        compose.waitUntil(5_000) {
            compose.runOnIdle {
                ViewCompat.getRootWindowInsets(dialogView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
            }
        }
        val close = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.common_action_close)
        compose.onNode(hasTestTag("coverage.dismiss") and hasContentDescription(close))
            .assertIsDisplayed()
            .performTouchInput { click() }
        compose.onNodeWithTag("coverage.dismiss").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(null, model.draft)
            assertEquals(null, model.coverage.state.value.pendingCommand)
            assertEquals(before, model.coverage.state.value.snapshot)
        }
        signOut()
    }

    @Test fun memberNotificationAndBackKeepTheOfferAndOtherCasesAtLargeText() {
        start("d")
        var eventId = ""
        compose.runOnIdle { eventId = model.coverage.state.value.snapshot!!.notifications.first().eventId }
        show("coverage.notification.$eventId")
        compose.onNodeWithTag("coverage.notification.$eventId").performClick()
        compose.waitUntil(15_000) { model.selectedCaseId == "native-market" && !model.coverage.state.value.isBusy }
        val offerLabel = compose.runOnIdle {
            val offer = requireNotNull(model.coverage.state.value.snapshot!!.cases.single().offer)
            InstrumentationRegistry.getInstrumentation().targetContext.getString(
                R.string.coverage_offered_to, model.coverage.memberName(offer.userId),
            )
        }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(offerLabel))
        compose.onNodeWithText(offerLabel).assertIsDisplayed()
        compose.onNodeWithTag("coverage.refresh").assertIsDisplayed().assertIsEnabled().performClick()
        compose.waitUntil(15_000) { model.selectedCaseId == "native-market" && !model.coverage.state.value.isBusy }
        show("coverage.action.accept")
        compose.onNodeWithTag("coverage.action.accept").assertIsEnabled().performClick()
        compose.onNodeWithTag("coverage.confirm").performScrollTo().assertIsDisplayed().assertIsEnabled()
        pressBack()
        compose.onNodeWithTag("coverage.confirm").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(ShiftCoverageSnapshot.Status.offered, model.coverage.state.value.snapshot!!.cases.single().status)
            assertEquals(null, model.coverage.state.value.pendingCommand)
        }
        returnToOverview()
        show("coverage.case.native-next-delivery")
        compose.onNodeWithTag("coverage.case.native-next-delivery").assertIsDisplayed()
        compose.runOnIdle {
            val current = model.coverage.state.value.snapshot!!.cases.first { it.caseId == "native-market" }
            assertEquals(ShiftCoverageSnapshot.Status.offered, current.status)
            assertEquals(2L, current.revision)
        }
        signOut()
    }

    @Test fun rejectedAcceptanceIdentifiesTheActionWhenTheMemberReturnsToSignIn() {
        val local = LocalCoverageRehearsalAccess()
        val access = object : CoverageRehearsalAccess by local {
            override val repository = object : ShiftCoverageRepository by local.repository {
                override suspend fun execute(command: ShiftCoverageCommand, session: ShiftCoverageSession) {
                    assertEquals(ShiftCoverageCommand.Action.accept, command.action)
                    throw ShiftCoverageFailure.Rejected(403, "auth_invalid")
                }
            }
        }
        start("d", access)
        show("coverage.case.native-market")
        compose.onNodeWithTag("coverage.case.native-market").performClick()
        show("coverage.action.accept")
        compose.onNodeWithTag("coverage.action.accept").performClick()
        compose.onNodeWithTag("coverage.confirm").performScrollTo().performClick()
        compose.waitUntil(5_000) { model.coverage.state.value.acceptanceRejectedBySession }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.onNodeWithText(context.getString(R.string.coverage_acceptance_rejected_title)).assertIsDisplayed()
        val notice = context.getString(R.string.coverage_acceptance_rejected_sign_in)
        compose.onNodeWithText(notice).assertIsDisplayed()
        val feedback = compose.onNodeWithTag("coverage.failure").assertIsDisplayed()
        val email = compose.onNodeWithTag("coverage.email").performScrollTo().assertIsDisplayed()
        assertTrue(feedback.getUnclippedBoundsInRoot().bottom < email.getUnclippedBoundsInRoot().top)
        compose.onNodeWithTag("coverage.action.accept").assertDoesNotExist()
    }

    @Test fun adminCompletionCanBeCancelledWithoutGrantingMemberControlsAtLargeText() {
        start("admin")
        show("coverage.case.native-delivery")
        compose.onNodeWithTag("coverage.case.native-delivery").performClick()
        show("coverage.action.complete")
        compose.onNodeWithTag("coverage.action.complete").assertIsEnabled().performClick()
        compose.onNodeWithTag("coverage.confirm").assertIsDisplayed().assertIsEnabled()
        pressBack()
        compose.onNodeWithTag("coverage.confirm").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(ShiftCoverageSnapshot.Status.accepted,
                model.coverage.state.value.snapshot!!.cases.first { it.caseId == "native-delivery" }.status)
        }
        signOut()
        signIn("e")
        show("coverage.case.native-delivery")
        compose.onNodeWithTag("coverage.case.native-delivery").performClick()
        show("coverage.status")
        compose.onNodeWithTag("coverage.status").assertIsDisplayed()
        compose.onNodeWithTag("coverage.action.complete").assertDoesNotExist()
        compose.onNodeWithTag("coverage.action.fail").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(null, model.coverage.state.value.snapshot!!.cases.first { it.caseId == "native-delivery" }.administration)
        }
        signOut()
    }

    private fun start(member: String, access: CoverageRehearsalAccess = LocalCoverageRehearsalAccess()) {
        assumeTrue(InstrumentationRegistry.getArguments().getString("hu084Acceptance") == "true")
        compose.runOnIdle { model = CoverageRehearsalViewModel(access) }
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                ReguertaTheme { CoverageScreen(model, onReturnToRehearsalSignIn = model::signOut) }
            }
        }
        signIn(member)
    }

    private fun signIn(member: String) {
        compose.onNodeWithTag("coverage.email").performScrollTo().performTextInput("$member@example.test")
        compose.onNodeWithTag("coverage.password").performScrollTo().performTextInput("local-fixture-password")
        compose.onNodeWithTag("coverage.signIn").performScrollTo().performClick()
        compose.waitUntil(15_000) { model.coverage.state.value.snapshot != null && !model.coverage.state.value.isBusy }
    }

    private fun signOut() {
        if (compose.runOnIdle { model.selectedCaseId != null }) returnToOverview()
        val back = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.coverage_back_to_rehearsal_sign_in)
        compose.onNodeWithContentDescription(back).assertIsDisplayed().performClick()
        compose.waitUntil(5_000) { model.coverage.state.value.session == null }
        show("coverage.email")
        compose.onNodeWithTag("coverage.email").assertIsDisplayed()
        // The form intentionally retains the address; prepare the next explicit account switch.
        compose.runOnIdle { model.email = "" }
    }

    private fun returnToOverview() {
        val back = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.common_action_back)
        compose.onNodeWithContentDescription(back).assertIsDisplayed().performClick()
        compose.waitUntil(15_000) { model.selectedCaseId == null && !model.coverage.state.value.isBusy }
    }

    private fun show(tag: String) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasTestTag(tag))
    }
}
