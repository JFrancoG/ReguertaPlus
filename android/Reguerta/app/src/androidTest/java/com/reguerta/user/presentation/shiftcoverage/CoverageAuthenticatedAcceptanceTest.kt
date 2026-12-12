package com.reguerta.user.presentation.shiftcoverage

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.espresso.Espresso.pressBack
import com.reguerta.user.R
import com.reguerta.user.data.access.AuthenticatedFirebaseFunctionsClient
import com.reguerta.user.data.access.AuthenticatedFunctionException
import com.reguerta.user.data.access.FirebaseIdTokenProvider
import com.reguerta.user.data.access.FirebaseJsonPostTransport
import com.reguerta.user.data.access.FirebaseProjectIdProvider
import com.reguerta.user.data.shiftcoverage.FirebaseShiftCoverageRepository
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSession
import com.reguerta.user.domain.notifications.ShiftNotificationPushReference
import com.reguerta.user.presentation.shifts.ShiftBoardSegment
import com.reguerta.user.presentation.shifts.ShiftsRoute
import com.reguerta.user.ui.theme.ReguertaTheme
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Real normal route, shared client and repository; transport fixtures perform no external Auth or Firebase writes. */
class CoverageAuthenticatedAcceptanceTest {
    @get:Rule val compose = createComposeRule()
    private val session = ShiftCoverageSession("auth-a", "member-a", 4, "production")
    private val requests = mutableListOf<String>()
    private var enabled = true
    private var committed = false
    private var failOverview = false
    private var opened by mutableStateOf(false)
    private lateinit var model: CoverageRouteViewModel

    @Test fun normalShiftsEntryCanConfirmDepartureWithoutASecondLogin() {
        start()
        compose.waitUntil(10_000) { model.isAvailable }
        compose.onNodeWithTag("shifts.coverage").assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { model.coverage.state.value.snapshot != null && !model.coverage.state.value.isBusy }
        compose.onNodeWithTag("coverage.email").assertDoesNotExist()
        compose.onNodeWithTag("coverage.signOut").assertDoesNotExist()
        show("coverage.administration")
        compose.onNodeWithTag("coverage.administration").performClick()
        compose.waitUntil(10_000) { model.coverage.state.value.administration != null && !model.coverage.state.value.isBusy }
        show("coverage.admin.departure.departing-member")
        compose.onNodeWithTag("coverage.admin.departure.departing-member").performClick()
        compose.onNodeWithTag("coverage.admin.reason").performScrollTo().performTextInput("Permanent departure confirmed")
        compose.onNodeWithTag("coverage.admin.confirm").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(10_000) { !model.coverage.state.value.isBusy && model.coverage.state.value.administration?.members?.single()?.permanentDeparture == true }
        compose.runOnIdle {
            val member = model.coverage.state.value.administration!!.members.single()
            assertEquals(0, member.credits.single().pendingCount)
            assertEquals(5, member.credits.single().cancelledCount)
            assertNull(model.coverage.state.value.pendingAdministration)
            assertEquals(1, requests.count { it.contains("\"action\":\"reconcileMembership\"") })
            assertTrue(requests.none { it.contains("expectedPolicyRevision") || it.contains("actor") })
        }
    }

    @Test fun closedAdmissionShowsUnavailableAndCannotPresentPrivateForms() {
        enabled = false
        start()
        compose.waitUntil(10_000) { requests.isNotEmpty() }
        compose.onNodeWithTag("shifts.coverage").assertDoesNotExist()
        compose.runOnIdle {
            assertTrue(!model.isAvailable)
            assertEquals(1, requests.size)
            model.acceptPush(checkNotNull(ShiftNotificationPushReference.validated("coverage-" + "a".repeat(64), "shift_updated", "users")))
            opened = true
        }
        compose.waitUntil(10_000) { model.coverage.state.value.failure != null && !model.coverage.state.value.isBusy }
        show("coverage.failure")
        compose.onNodeWithTag("coverage.failure").assertIsDisplayed()
        show("coverage.open")
        compose.onNodeWithTag("coverage.open").assertIsNotEnabled()
        compose.onNodeWithTag("coverage.administration").assertDoesNotExist()
        compose.onNodeWithTag("coverage.email").assertDoesNotExist()
        compose.runOnIdle {
            assertNull(model.coverage.state.value.snapshot)
            assertNull(model.draft)
            assertEquals(2, requests.size)
            assertTrue(requests.none { it.contains("\"action\"") })
        }
    }

    @Test fun anAdminCanCheckTheSameRoundAndResolveCoverageWhenTheDrawPhaseEnds() {
        fun drawCase(id: String, phase: String, code: String) = """{"caseId":"$id","shiftId":"shift-$id","type":"market",
            "positionIndex":0,"status":"open","revision":4,"shiftRevision":2,"scheduledAtMillis":1900000000000,
            "writable":true,"absentUserId":"member-b","acceptedUserId":null,"offer":null,"selectionPhase":"$phase",
            "volunteerClosesAtMillis":null,"volunteered":false,"updatedAtMillis":1799999900000,"drawCommitted":true,
            "drawAvailableAtMillis":1799999900000,"administration":{"openedByUserId":"member-b","reason":"Away",
            "volunteerCount":0,"drawFailure":{"code":"$code","reportedAtMillis":1799999900000}}}"""
        val cases = listOf(drawCase("retry", "drawRequired", "coverage_draw_provider_unavailable"),
            drawCase("admin", "adminRequired", "coverage_draw_provider_invalid"))
        start(cases.joinToString(prefix = "[", postfix = "]"))
        compose.waitUntil(10_000) { model.isAvailable }
        compose.onNodeWithTag("shifts.coverage").performClick()
        compose.waitUntil(10_000) { model.coverage.state.value.snapshot != null && !model.coverage.state.value.isBusy }

        fun verifyText(resourceId: Int) {
            val message = InstrumentationRegistry.getInstrumentation().targetContext.getString(resourceId)
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(message))
            compose.onNodeWithText(message).assertIsDisplayed()
        }
        show("coverage.case.retry")
        compose.onNodeWithTag("coverage.case.retry").performClick()
        verifyText(R.string.coverage_draw_provider_unavailable)
        verifyText(R.string.coverage_draw_retry)
        show("coverage.action.revealDraw")
        compose.onNodeWithTag("coverage.action.revealDraw").assertIsEnabled()
        compose.onNodeWithTag("coverage.action.commitDraw").assertDoesNotExist()
        pressBack()
        show("coverage.case.admin")
        compose.onNodeWithTag("coverage.case.admin").performClick()
        verifyText(R.string.coverage_draw_provider_invalid)
        verifyText(R.string.coverage_draw_admin_resolution)
        show("coverage.action.offerAdmin")
        compose.onNodeWithTag("coverage.action.offerAdmin").assertIsEnabled()
        compose.onNodeWithTag("coverage.action.revealDraw").assertDoesNotExist()
    }

    @Test fun failedDetailRefreshKeepsTheCaseVisibleAndLocksOfferActionsUntilRetry() {
        fun cases(accepted: Boolean): String {
            val status = if (accepted) "accepted" else "offered"
            val replacement = if (accepted) "\"member-a\"" else "null"
            val offer = if (accepted) "null" else """{"userId":"member-a","source":"reserve","expiresAtMillis":1800003600000}"""
            return """[{"caseId":"offer","shiftId":"market-offer","type":"market","positionIndex":0,"status":"$status",
                "revision":${if (accepted) 5 else 4},"shiftRevision":2,"scheduledAtMillis":1900000000000,"writable":true,
                "absentUserId":"member-b","acceptedUserId":$replacement,"offer":$offer,"selectionPhase":"reserve",
                "volunteerClosesAtMillis":null,"volunteered":false,"updatedAtMillis":1800000000000,"administration":null}]"""
        }
        var accepted = false
        start(overviewCases = { cases(accepted) })
        compose.waitUntil(10_000) { model.isAvailable }
        compose.onNodeWithTag("shifts.coverage").performClick()
        compose.waitUntil(10_000) { model.coverage.state.value.snapshot != null && !model.coverage.state.value.isBusy }
        show("coverage.case.offer")
        compose.onNodeWithTag("coverage.case.offer").performClick()
        show("coverage.action.accept")
        compose.onNodeWithTag("coverage.action.accept").assertIsEnabled()

        compose.runOnIdle { failOverview = true }
        show("coverage.refresh")
        compose.onNodeWithTag("coverage.refresh").performClick()
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val errorTitle = resources.getString(R.string.coverage_detail_refresh_failure_title)
        compose.onNodeWithText(errorTitle).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals("offer", model.coverage.state.value.snapshot?.cases?.single()?.caseId)
            failOverview = false
            accepted = true
        }
        compose.onNodeWithText(resources.getString(R.string.common_action_close)).performClick()
        compose.onNodeWithText(errorTitle).assertDoesNotExist()
        show("coverage.status")
        compose.onNodeWithTag("coverage.status").assertIsDisplayed()
        for (action in listOf("accept", "decline")) {
            show("coverage.action.$action")
            compose.onNodeWithTag("coverage.action.$action").assertIsNotEnabled()
        }
        show("coverage.refresh")
        compose.onNodeWithTag("coverage.refresh").assertIsEnabled().performClick()
        show("coverage.status")
        compose.onNodeWithText(resources.getString(R.string.coverage_status_accepted)).assertIsDisplayed()
        compose.onNodeWithTag("coverage.action.accept").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(3, requests.count { it.contains("\"action\":\"overview\"") })
            assertTrue(requests.none { it.contains("operationId") })
        }
    }

    private fun start(drawCases: String = "[]", overviewCases: () -> String = { drawCases }) {
        val caller = AuthenticatedFirebaseFunctionsClient(
            FirebaseIdTokenProvider { token() }, FirebaseProjectIdProvider { "reguerta-acceptance" },
            FirebaseJsonPostTransport { url, _, body ->
                requests += body.toString()
                val action = body["action"]?.jsonPrimitive?.content
                val response = when {
                    url.endsWith("/resolveShiftCoverageAccess") -> """{"schemaVersion":1,"environment":"production","memberId":"member-a",
                        "enabled":$enabled,"policyRevision":${if (enabled) "\"hu084-provisional-v1\"" else "null"}}"""
                    action == "administration" -> administration()
                    action == "overview" -> {
                        if (failOverview) throw AuthenticatedFunctionException(503, "{}")
                        """{"ok":true,"data":{"schemaVersion":1,"environment":"production","memberId":"member-a",
                        "isAdmin":true,"eligible":true,"serverTimeMillis":1800000000000,"policyRevision":"hu084-provisional-v1",
                        "policy":{"maximumOfferWindowMillis":86400000,"volunteerWindowMillis":null,"drawAvailable":${drawCases != "[]"}},
                        "cases":${overviewCases()},"credits":[],"reserves":[]}}"""
                    }
                    action == "reconcileMembership" -> {
                        committed = true
                        """{"ok":true,"data":{"schemaVersion":1,"environment":"production","operationId":${body.getValue("operationId")},
                            "action":"reconcileMembership","userId":"departing-member","membershipRevision":6,"exceptionId":null,"replayed":false}}"""
                    }
                    else -> error("Unexpected request $action")
                }
                Json.parseToJsonElement(response).jsonObject
            },
        )
        model = CoverageRouteViewModel(FirebaseShiftCoverageRepository(caller, { session }))
        compose.setContent {
            ReguertaTheme {
                if (opened) CoverageScreen(model, expectedSession = session) else ShiftsRoute(
                    shifts = emptyList(), shiftSwapRequests = emptyList(), dismissedShiftSwapRequestIds = emptySet(),
                    acknowledgedShiftSwapCreates = emptyMap(), deliveryCalendarOverrides = emptyList(), currentMember = null,
                    members = emptyList(), isLoading = false, isUpdatingShiftSwapRequest = false, nowMillis = 1800000000000,
                    selectedSegment = ShiftBoardSegment.DELIVERY, onSegmentSelected = {},
                    onRequestShiftSwap = {}, onAcceptShiftSwapRequest = { _, _ -> }, onRejectShiftSwapRequest = { _, _ -> },
                    onCancelShiftSwapRequest = {}, onConfirmShiftSwapRequest = { _, _ -> }, onDismissShiftSwapActivity = {},
                    onOpenCoverage = if (model.isAvailableFor(session)) ({ model.refresh(); opened = true }) else null,
                )
            }
        }
        compose.runOnIdle { model.bindSession(session) }
    }

    private fun administration(): String {
        var value = InstrumentationRegistry.getInstrumentation().context.assets.open("coverage-administration.json")
            .bufferedReader().use { it.readText() }.replace("\"develop\"", "\"production\"")
        if (committed) value = value.replace("\"permanentDeparture\":false", "\"permanentDeparture\":true")
            .replace("\"pendingCount\":2", "\"pendingCount\":0").replace("\"cancelledCount\":3", "\"cancelledCount\":5")
            .replace("\"membershipRevision\":5", "\"membershipRevision\":6")
        return value
    }

    private fun show(tag: String) { compose.onNode(hasScrollAction()).performScrollToNode(hasTestTag(tag)) }
    private fun token(): String = listOf("""{"alg":"RS256"}""", """{"aud":"reguerta-acceptance",
        "iss":"https://securetoken.google.com/reguerta-acceptance","sub":"auth-a"}""")
        .joinToString(".") { Base64.getUrlEncoder().withoutPadding().encodeToString(it.toByteArray()) } + ".fixture-signature"
}
