package com.reguerta.user.presentation.shifts

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftStatus
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapRequestStatus
import com.reguerta.user.domain.shifts.ShiftSwapResponse
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import com.reguerta.user.domain.shifts.ShiftType
import com.reguerta.user.presentation.home.HomeShellTopBar
import com.reguerta.user.presentation.home.rememberShiftBoardSegment
import com.reguerta.user.presentation.root.ShiftSwapDraft
import com.reguerta.user.presentation.root.ShiftSwapSubmission
import com.reguerta.user.presentation.root.ShiftSwapSubmissionStatus
import com.reguerta.user.ui.theme.ReguertaTheme
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ShiftBoardAccessibilityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun outgoingCardsAlignToTheTallestOffscreenRequestAndResizeWhenItsStatusChanges() {
        val now = 1_800_000_000_000L
        val marta = "marta"
        val shifts = (0..2).map { index ->
            ShiftAssignment("market-$index", ShiftType.MARKET, now + index * 7 * 24 * 60 * 60 * 1_000L,
                listOf(marta), null, ShiftStatus.PLANNED, "fixture", now, now)
        }
        val candidates = (1..150).map { ShiftSwapCandidate("candidate-$it", "offered") }
        val requests = shifts.mapIndexed { index, shift ->
            ShiftSwapRequest(
                id = "request-$index", requestedShiftId = shift.id, requesterUserId = marta,
                reason = "Compromiso personal", status = ShiftSwapRequestStatus.OPEN,
                candidates = candidates, responses = emptyList(),
                selectedCandidateUserId = null, selectedCandidateShiftId = null,
                requestedAtMillis = now - index, confirmedAtMillis = null, appliedAtMillis = null,
            )
        }
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var fontScale by mutableStateOf(1f)
        var lastRequestHasPassed by mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                ReguertaTheme {
                    ShiftSwapRequestsSection(
                        activity = VisibleShiftSwapActivity(
                            incoming = emptyList(), availableResponses = emptyList(), history = emptyList(),
                            waiting = requests.mapIndexed { index, request ->
                                WaitingShiftSwapRequest(request, candidates, index < 2 || lastRequestHasPassed)
                            },
                        ),
                        shifts = shifts,
                        deliveryCalendarOverrides = emptyList(),
                        members = emptyList(),
                        isUpdating = false,
                        cancellingRequestId = null,
                        confirmingApplication = null,
                        sendingResponse = null,
                        pendingAvailabilityChecks = emptySet(),
                        pendingApplicationChecks = emptySet(),
                        onAccept = { _, _ -> },
                        onReject = { _, _ -> },
                        onCancel = { error("Measuring the cards must not cancel a request") },
                        onConfirm = { _, _ -> },
                    )
                }
            }
        }

        val labels = shifts.map { it.toShiftSwapDisplayLabel(marta, emptyList()) }
        val dates = labels.map { compose.onNodeWithText(it) }
        val cancel = labels.map {
            compose.onNodeWithContentDescription(resources.getString(R.string.shift_swap_request_cancel_for_shift, it))
        }
        fun alignedCancelBottom(): Dp {
            val dateTops = dates.map { it.getUnclippedBoundsInRoot().top }
            assertEquals(1, dateTops.distinct().size)
            val top = cancel.map { it.getUnclippedBoundsInRoot().top }
            val bottom = cancel.map { it.getUnclippedBoundsInRoot().bottom }
            assertEquals(1, top.distinct().size)
            return bottom.distinct().single()
        }

        for (scale in listOf(1f, 2f)) {
            compose.runOnIdle {
                fontScale = scale
                lastRequestHasPassed = false
            }
            cancel.first().assertIsDisplayed().assertIsEnabled()
            cancel.last().assertIsNotDisplayed()
            val withWaitingRequest = alignedCancelBottom()

            compose.runOnIdle { lastRequestHasPassed = true }
            val allPassed = alignedCancelBottom()
            assertTrue(allPassed < withWaitingRequest)
        }
    }

    @Test fun anOpenRequestFormExpiresWithoutLosingItsReasonOrBlockingExistingSubmissionChecks() {
        val now = 1_800_000_000_000L
        val clockStart = compose.mainClock.currentTime
        val market = ShiftAssignment("market", ShiftType.MARKET, now + 1_000L, listOf("ana"), null,
            ShiftStatus.PLANNED, "fixture", 0L, 0L)
        val draft = ShiftSwapDraft(market.id, "Compromiso personal")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var priorSubmission by mutableStateOf<ShiftSwapSubmission?>(null)
        val checkedReceipts = mutableListOf<Long>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ReguertaTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ShiftSwapRequestRoute(
                        draft = draft,
                        shifts = listOf(market),
                        deliveryCalendarOverrides = emptyList(),
                        members = emptyList(),
                        isSaving = false,
                        nowMillis = now,
                        onDraftChanged = {},
                        onSave = { error("This test must not submit a request") },
                        submission = priorSubmission,
                        onCheckSubmission = checkedReceipts::add,
                        tracksShiftRequestClock = true,
                        readNowMillis = { now + (compose.mainClock.currentTime - clockStart) },
                    )
                }
            }
        }

        val notice = compose.onNodeWithText(context.getString(R.string.shift_swap_requested_shift_passed_title))
        val send = compose.onNodeWithText(context.getString(R.string.shift_swap_request_save))
        val reason = compose.onNodeWithText(draft.reason)
        compose.mainClock.advanceTimeBy(150L)
        send.assertIsEnabled()
        notice.assertDoesNotExist()
        reason.assertIsDisplayed()

        compose.mainClock.advanceTimeBy(1_000L)
        notice.assertIsDisplayed()
        send.assertIsNotEnabled()
        reason.assertIsDisplayed()

        compose.runOnIdle { priorSubmission = ShiftSwapSubmission(17L, draft, ShiftSwapSubmissionStatus.UNCONFIRMED) }
        compose.mainClock.advanceTimeByFrame()
        send.assertIsNotEnabled()
        compose.onNodeWithText(context.getString(R.string.shift_swap_submission_check))
            .performScrollTo().assertIsEnabled().performClick()
        assertEquals(listOf(17L), checkedReceipts)
    }

    @Test fun requestStatusIsReadOnlyAndKeepsTheSameReceiptAfterEveryCheckResult() {
        val now = 1_800_000_000_000L
        val market = ShiftAssignment("market", ShiftType.MARKET, now, listOf("ana"), null,
            ShiftStatus.PLANNED, "fixture", now, now)
        val draft = ShiftSwapDraft(market.id, "Compromiso personal")
        val receipt = ShiftSwapSubmission(17L, draft, ShiftSwapSubmissionStatus.UNCONFIRMED)
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var submission by mutableStateOf(receipt)
        val checks = mutableListOf<Long>()
        compose.setContent {
            ReguertaTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ShiftSwapRequestStatusRoute(submission, listOf(market), emptyList(), onCheck = checks::add)
                }
            }
        }

        fun text(id: Int) = compose.onNodeWithText(resources.getString(id))
        val date = resources.getString(R.string.shift_swap_request_shift_format, market.toShiftSwapDisplayLabel("ana", emptyList()))
        val reason = resources.getString(R.string.shift_swap_request_reason_format, draft.reason)
        text(R.string.shift_swap_request_screen_subtitle).assertDoesNotExist()
        text(R.string.shift_swap_request_save).assertDoesNotExist()
        text(R.string.shift_swap_request_reason_label).assertDoesNotExist()
        compose.onNodeWithText(date).assertIsDisplayed()
        compose.onNodeWithText(reason).assertIsDisplayed()
        text(R.string.shift_swap_submission_unconfirmed).assertIsDisplayed()
        val uncertainTitle = text(R.string.coverage_uncertain_title)
        val foundTitle = text(R.string.shift_swap_submission_found_title)
        uncertainTitle.assertIsDisplayed()
        foundTitle.assertDoesNotExist()
        assertEquals(emptyList<Long>(), checks)

        text(R.string.shift_swap_submission_check).assertIsEnabled().performClick()
        compose.runOnIdle { submission = receipt.copy(status = ShiftSwapSubmissionStatus.CHECKING) }
        text(R.string.shift_swap_submission_checking).assertIsDisplayed().assertIsNotEnabled()
        uncertainTitle.assertIsDisplayed()
        foundTitle.assertDoesNotExist()
        val outcomes = mapOf(
            ShiftSwapSubmissionStatus.FOUND to R.string.shift_swap_submission_found,
            ShiftSwapSubmissionStatus.NOT_FOUND to R.string.shift_swap_submission_not_found,
            ShiftSwapSubmissionStatus.CHECK_FAILED to R.string.shift_swap_submission_check_failed,
        )
        for ((status, message) in outcomes) {
            compose.runOnIdle { submission = receipt.copy(status = status) }
            text(message).assertIsDisplayed()
            if (status == ShiftSwapSubmissionStatus.FOUND) {
                foundTitle.assertIsDisplayed()
                uncertainTitle.assertDoesNotExist()
            } else {
                uncertainTitle.assertIsDisplayed()
                foundTitle.assertDoesNotExist()
            }
            compose.onNodeWithText(reason).assertIsDisplayed()
            text(R.string.shift_swap_request_save).assertDoesNotExist()
            text(R.string.shift_swap_submission_check).assertIsDisplayed().assertIsEnabled()
        }
        assertEquals(listOf(receipt.receiptId), checks)

        compose.runOnIdle { submission = receipt.copy(draft = draft.copy(reason = "")) }
        compose.onNodeWithText(reason).assertDoesNotExist()
        compose.onNodeWithText(date).assertIsDisplayed()
    }

    @Test fun anOpenMarketBoardRemovesOnlyTheRequestActionAtTheShiftStart() {
        val member = Member("fixture-member", "Luz del Mercado", normalizedEmail = "luz@example.test",
            authUid = null, roles = emptySet(), isActive = true, producerCatalogEnabled = false)
        val now = 1_800_000_000_000L
        val clockStart = compose.mainClock.currentTime
        val market = ShiftAssignment("market", ShiftType.MARKET, now + 1_000L, listOf(member.id), null,
            ShiftStatus.PLANNED, "fixture", 0L, 0L)
        val submitted = market.copy(id = "submitted", dateMillis = now - 1L)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val knownSubmissions = mapOf(submitted.id to ShiftSwapSubmissionStatus.UNCONFIRMED)
        var submissionStatuses by mutableStateOf(knownSubmissions)
        var actions = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ReguertaTheme {
                ShiftsRoute(
                    shifts = listOf(submitted, market),
                    shiftSwapRequests = emptyList(),
                    dismissedShiftSwapRequestIds = emptySet(),
                    acknowledgedShiftSwapCreates = emptyMap(),
                    deliveryCalendarOverrides = emptyList(),
                    currentMember = member,
                    members = listOf(member),
                    isLoading = false,
                    isUpdatingShiftSwapRequest = false,
                    nowMillis = now,
                    selectedSegment = ShiftBoardSegment.MARKET,
                    onSegmentSelected = {},
                    onRequestShiftSwap = { actions++ },
                    onAcceptShiftSwapRequest = { _, _ -> },
                    onRejectShiftSwapRequest = { _, _ -> },
                    onCancelShiftSwapRequest = {},
                    onConfirmShiftSwapRequest = { _, _ -> },
                    onDismissShiftSwapActivity = {},
                    shiftSwapSubmissionStatuses = submissionStatuses,
                    tracksShiftRequestClock = true,
                    readForegroundNowMillis = { now + (compose.mainClock.currentTime - clockStart) },
                )
            }
        }

        val request = compose.onNodeWithText(context.getString(R.string.shift_swap_request_button_label))
        val checkSubmission = compose.onNodeWithText(context.getString(R.string.shift_swap_view_submission))
        compose.mainClock.advanceTimeBy(150L)
        request.assertExists().assertIsEnabled()
        checkSubmission.assertExists().assertIsEnabled()
        compose.runOnIdle { submissionStatuses = knownSubmissions + (market.id to ShiftSwapSubmissionStatus.SENDING) }
        compose.mainClock.advanceTimeByFrame()
        request.assertDoesNotExist()
        checkSubmission.assertExists().assertIsEnabled()
        compose.runOnIdle { submissionStatuses = knownSubmissions }
        compose.mainClock.advanceTimeByFrame()
        request.assertExists().assertIsEnabled()
        compose.mainClock.advanceTimeBy(1_000L)
        request.assertDoesNotExist()
        checkSubmission.assertExists().assertIsEnabled()
        assertEquals(0, actions)
    }

    @Test fun incomingMarketOptionsExpireAtTheirOwnStartOrTheOriginalShiftStart() {
        val ana = Member("ana", "Ana Socia", normalizedEmail = "ana@example.test",
            authUid = null, roles = emptySet(), isActive = true, producerCatalogEnabled = false)
        val marta = ana.copy(id = "marta", displayName = "Marta Socia", normalizedEmail = "marta@example.test")
        val now = 1_800_000_000_000L
        val clockStart = compose.mainClock.currentTime
        val offered = ShiftAssignment("offered", ShiftType.MARKET, now + 1_000L, listOf(ana.id), null,
            ShiftStatus.PLANNED, "fixture", now, now)
        val alternative = offered.copy(id = "later", dateMillis = offered.dateMillis + 7 * 24 * 60 * 60 * 1_000L)
        val requested = offered.copy(id = "requested", dateMillis = now + 2_000L, assignedUserIds = listOf(marta.id))
        val swap = ShiftSwapRequest(
            id = "swap", requestedShiftId = requested.id, requesterUserId = marta.id,
            reason = "Compromiso personal", status = ShiftSwapRequestStatus.OPEN,
            candidates = listOf(ShiftSwapCandidate(ana.id, offered.id), ShiftSwapCandidate(ana.id, alternative.id)),
            responses = emptyList(), selectedCandidateUserId = null, selectedCandidateShiftId = null,
            requestedAtMillis = now, confirmedAtMillis = null, appliedAtMillis = null,
        )
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ReguertaTheme {
                ShiftsRoute(
                    shifts = listOf(offered, alternative, requested),
                    shiftSwapRequests = listOf(swap),
                    dismissedShiftSwapRequestIds = emptySet(),
                    acknowledgedShiftSwapCreates = emptyMap(),
                    deliveryCalendarOverrides = emptyList(),
                    currentMember = ana,
                    members = listOf(ana, marta),
                    isLoading = false,
                    isUpdatingShiftSwapRequest = false,
                    nowMillis = now,
                    selectedSegment = ShiftBoardSegment.DELIVERY,
                    onSegmentSelected = {},
                    onRequestShiftSwap = {},
                    onAcceptShiftSwapRequest = { _, _ -> error("Expiry does not dispatch a response") },
                    onRejectShiftSwapRequest = { _, _ -> error("Expiry does not dispatch a response") },
                    onCancelShiftSwapRequest = {},
                    onConfirmShiftSwapRequest = { _, _ -> },
                    onDismissShiftSwapActivity = {},
                    onRetryLoad = { error("Expiry does not reread the board") },
                    tracksShiftRequestClock = true,
                    readForegroundNowMillis = { now + (compose.mainClock.currentTime - clockStart) },
                )
            }
        }

        fun candidateDate(shift: ShiftAssignment) = compose.onNodeWithText(resources.getString(
            R.string.shift_swap_request_offer_shift_format, shift.toShiftSwapDisplayLabel(ana.id, emptyList()),
        ))
        compose.mainClock.advanceTimeBy(150L)
        candidateDate(offered).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_000L)
        candidateDate(offered).assertDoesNotExist()
        candidateDate(alternative).assertIsDisplayed()
        val accept = compose.onNodeWithText(resources.getString(R.string.shift_swap_request_accept_short))
        val reject = compose.onNodeWithText(resources.getString(R.string.shift_swap_request_reject_short))
        accept.assertIsEnabled()
        reject.assertIsEnabled()

        compose.mainClock.advanceTimeBy(1_000L)
        candidateDate(alternative).assertDoesNotExist()
        accept.assertDoesNotExist()
        reject.assertDoesNotExist()
    }

    @Test fun openWaitingCardChangesAtTheShiftStartAndKeepsItsCancelAction() {
        val marta = Member("marta", "Marta Socia", normalizedEmail = "marta@example.test",
            authUid = null, roles = emptySet(), isActive = true, producerCatalogEnabled = false)
        val ana = marta.copy(id = "ana", displayName = "Ana Socia", normalizedEmail = "ana@example.test")
        val now = 1_800_000_000_000L
        val clockStart = compose.mainClock.currentTime
        val requested = ShiftAssignment("requested", ShiftType.MARKET, now + 1_000L, listOf(marta.id), null,
            ShiftStatus.PLANNED, "fixture", now, now)
        val offered = requested.copy(id = "offered", dateMillis = now + 7 * 24 * 60 * 60 * 1_000L, assignedUserIds = listOf(ana.id))
        val swap = ShiftSwapRequest(
            id = "swap", requestedShiftId = requested.id, requesterUserId = marta.id,
            reason = "Compromiso personal", status = ShiftSwapRequestStatus.OPEN,
            candidates = listOf(ShiftSwapCandidate(ana.id, offered.id)),
            responses = emptyList(), selectedCandidateUserId = null, selectedCandidateShiftId = null,
            requestedAtMillis = now, confirmedAtMillis = null, appliedAtMillis = null,
        )
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val cancelled = mutableListOf<String>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ReguertaTheme {
                ShiftsRoute(
                    shifts = listOf(requested, offered),
                    shiftSwapRequests = listOf(swap),
                    dismissedShiftSwapRequestIds = emptySet(),
                    acknowledgedShiftSwapCreates = emptyMap(),
                    deliveryCalendarOverrides = emptyList(),
                    currentMember = marta,
                    members = listOf(marta, ana),
                    isLoading = false,
                    isUpdatingShiftSwapRequest = false,
                    nowMillis = now,
                    selectedSegment = ShiftBoardSegment.MARKET,
                    onSegmentSelected = {},
                    onRequestShiftSwap = {},
                    onAcceptShiftSwapRequest = { _, _ -> },
                    onRejectShiftSwapRequest = { _, _ -> },
                    onCancelShiftSwapRequest = { cancelled += it },
                    onConfirmShiftSwapRequest = { _, _ -> },
                    onDismissShiftSwapActivity = {},
                    onRetryLoad = { error("Expiry does not reread the board") },
                    tracksShiftRequestClock = true,
                    readForegroundNowMillis = { now + (compose.mainClock.currentTime - clockStart) },
                )
            }
        }

        val waiting = compose.onNodeWithText(resources.getQuantityString(R.plurals.shift_swap_request_waiting_count, 1, 1))
        val passed = compose.onNodeWithText(resources.getString(R.string.shift_swap_requested_shift_passed_title))
        val cancel = compose.onNodeWithText(resources.getString(R.string.common_action_cancel))
        compose.mainClock.advanceTimeBy(150L)
        waiting.assertIsDisplayed()
        passed.assertDoesNotExist()
        cancel.assertIsDisplayed().assertIsEnabled()

        compose.mainClock.advanceTimeBy(1_000L)
        waiting.assertDoesNotExist()
        passed.assertIsDisplayed()
        assertEquals(emptyList<String>(), cancelled)
        cancel.assertIsDisplayed().assertIsEnabled().performClick()
        assertEquals(listOf(swap.id), cancelled)
    }

    @Test fun nextShiftsBoardAndSwapRemainReachableWithLargeText() {
        val member = Member("fixture-member", "Luz del Mercado", normalizedEmail = "luz@example.test",
            authUid = null, roles = emptySet(), isActive = true, producerCatalogEnabled = false)
        val date = LocalDate.now().plusWeeks(2).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val delivery = ShiftAssignment("delivery", ShiftType.DELIVERY, date, listOf(member.id), null,
            ShiftStatus.PLANNED, "fixture", 0, 0)
        val shifts = listOf(delivery, delivery.copy(id = "market", type = ShiftType.MARKET))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var sessionEpoch by mutableStateOf(0L)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                ReguertaTheme {
                    var draft by remember { mutableStateOf<ShiftSwapDraft?>(null) }
                    val segment = rememberShiftBoardSegment(member.id, sessionEpoch)
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).systemBarsPadding()) {
                        Surface(Modifier.size(width = 320.dp, height = 480.dp)) {
                            val current = draft
                            if (current == null) {
                                ShiftsRoute(shifts, emptyList(), emptySet(), emptyMap(), emptyList(), member, listOf(member),
                                    isLoading = false, isUpdatingShiftSwapRequest = false, nowMillis = System.currentTimeMillis(),
                                    selectedSegment = segment.value, onSegmentSelected = { segment.value = it },
                                    onRequestShiftSwap = { draft = ShiftSwapDraft(it) }, onAcceptShiftSwapRequest = { _, _ -> },
                                    onRejectShiftSwapRequest = { _, _ -> }, onCancelShiftSwapRequest = {},
                                    onConfirmShiftSwapRequest = { _, _ -> }, onDismissShiftSwapActivity = {}, onOpenCoverage = {})
                            } else {
                                Column {
                                    HomeShellTopBar(
                                        title = stringResource(R.string.shift_swap_request_screen_title),
                                        canNavigateBack = true,
                                        showsNotificationsAction = false,
                                        hasNotificationIndicator = false,
                                        showsCartAction = false,
                                        cartUnits = 0,
                                        onBack = { draft = null },
                                        onOpenMenu = {},
                                        onOpenNotifications = {},
                                        onOpenCart = {},
                                    )
                                    Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                        ShiftSwapRequestRoute(current, shifts, emptyList(), listOf(member), isSaving = false,
                                            nowMillis = System.currentTimeMillis(),
                                            onDraftChanged = { draft = it },
                                            onSave = { error("This review must not submit a swap") })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        compose.onNodeWithText(context.getString(R.string.shifts_next_title)).assertIsDisplayed()
        val lead = context.getString(R.string.shifts_next_delivery_lead)
        compose.onNode(hasText("$lead:", substring = true), useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val market = compose.onNode(hasText(context.getString(R.string.shifts_type_market)) and hasClickAction())
        market.performScrollTo().assertIsDisplayed().performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollTo().assertIsDisplayed()
        val swap = compose.onNodeWithText(context.getString(R.string.shift_swap_request_button_label))
        swap.performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText(context.getString(R.string.shift_swap_request_screen_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.shift_swap_request_screen_subtitle)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.shift_swap_request_save))
            .performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithContentDescription(context.getString(R.string.common_action_back))
            .assertIsDisplayed().performClick()
        compose.onNodeWithText(context.getString(R.string.shifts_next_title)).assertIsDisplayed()
        market.performScrollTo().assertIsSelected()
        compose.runOnIdle { sessionEpoch++ }
        val deliverySegment = compose.onNode(hasText(context.getString(R.string.shifts_type_delivery)) and hasClickAction())
        deliverySegment.performScrollTo().assertIsSelected()
    }

    @Test fun cancellationDialogOnlyConfirmsTheSameRequest() {
        val request = ShiftSwapRequest(
            id = "requested-cancellation",
            requestedShiftId = "delivery",
            requesterUserId = "member",
            reason = "Test",
            status = ShiftSwapRequestStatus.OPEN,
            candidates = emptyList(),
            responses = emptyList(),
            selectedCandidateUserId = null,
            selectedCandidateShiftId = null,
            requestedAtMillis = 0L,
            confirmedAtMillis = null,
            appliedAtMillis = null,
        )
        val otherCancellation = request.copy(id = "other-cancellation", status = ShiftSwapRequestStatus.CANCELLED)
        var snapshot by mutableStateOf(listOf(request, otherCancellation))
        var checks = 0
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        compose.setContent {
            ReguertaTheme {
                ShiftSwapActionFeedback(
                    visitKey = Unit,
                    allowDialogs = { true },
                    currentMemberId = "member",
                    shiftSwapRequests = snapshot,
                    dismissedShiftSwapRequestIds = emptySet(),
                    isLoadingShifts = false,
                    onAcceptShiftSwapRequest = { _, _, _, _, _ -> },
                    onRejectShiftSwapRequest = { _, _, _, _ -> },
                    onCancelShiftSwapRequest = { requestId, onFailure ->
                        assertEquals(request.id, requestId)
                        onFailure(ShiftSwapCancellationFailure.Unconfirmed)
                    },
                    onConfirmShiftSwapRequest = { _, _, _, _ -> },
                    onReadShiftBoard = { checks++ },
                ) { _, _, cancel, _, _, _ ->
                    Button(onClick = { cancel(request.id) }) { Text("Cancel test request") }
                }
            }
        }

        compose.onNodeWithText("Cancel test request").performClick()
        compose.onNodeWithText(resources.getString(R.string.shift_swap_cancellation_unconfirmed_title)).assertIsDisplayed()
        val check = compose.onNodeWithText(resources.getString(R.string.shift_swap_cancellation_check))
        check.assertIsDisplayed()
        compose.runOnIdle { snapshot = listOf(request.copy(status = ShiftSwapRequestStatus.CANCELLED), otherCancellation) }
        val confirmed = compose.onNodeWithText(resources.getString(R.string.coverage_status_cancelled))
        confirmed.assertIsDisplayed()
        check.assertDoesNotExist()
        compose.onNodeWithText(resources.getString(R.string.shift_swap_cancellation_unconfirmed_message)).assertDoesNotExist()
        compose.onNodeWithText(resources.getString(R.string.common_action_close)).performClick()
        confirmed.assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, checks) }
    }

    @Test fun applicationDialogHandsOffToTheExactAppliedRequestWithoutReopeningUncertainty() {
        val request = ShiftSwapRequest(
            id = "requested-application",
            requestedShiftId = "delivery",
            requesterUserId = "member",
            reason = "Test",
            status = ShiftSwapRequestStatus.OPEN,
            candidates = emptyList(),
            responses = emptyList(),
            selectedCandidateUserId = null,
            selectedCandidateShiftId = null,
            requestedAtMillis = 0L,
            confirmedAtMillis = null,
            appliedAtMillis = null,
        )
        val applied = request.copy(status = ShiftSwapRequestStatus.APPLIED)
        val otherApplied = applied.copy(id = "other-application", requestedAtMillis = 2L)
        var snapshot by mutableStateOf(listOf(request))
        var dismissed by mutableStateOf(emptySet<String>())
        var reads = 0
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        compose.setContent {
            ReguertaTheme {
                ShiftSwapActionFeedback(
                    visitKey = Unit,
                    allowDialogs = { true },
                    currentMemberId = "member",
                    shiftSwapRequests = snapshot,
                    dismissedShiftSwapRequestIds = dismissed,
                    isLoadingShifts = false,
                    onAcceptShiftSwapRequest = { _, _, _, _, _ -> },
                    onRejectShiftSwapRequest = { _, _, _, _ -> },
                    onCancelShiftSwapRequest = { _, _ -> },
                    onConfirmShiftSwapRequest = { id, _, onUnconfirmed, _ ->
                        assertEquals(request.id, id)
                        onUnconfirmed()
                    },
                    onReadShiftBoard = { retry ->
                        assertEquals(false, retry)
                        reads++
                    },
                ) { _, _, _, confirm, canShowApplied, preferredRequest ->
                    Column {
                        Button(onClick = { confirm(request.id, ShiftSwapCandidate("candidate-user", "candidate")) }) {
                            Text("Send test application")
                        }
                        if (canShowApplied && preferredRequest != null) Text(preferredRequest.id)
                    }
                }
            }
        }
        compose.onNodeWithText("Send test application").performClick()
        val uncertain = compose.onNodeWithText(resources.getString(R.string.shift_swap_application_unconfirmed_title))
        uncertain.assertIsDisplayed()
        compose.runOnIdle { snapshot = listOf(request, otherApplied) }
        uncertain.assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.shift_swap_cancellation_check)).performClick()
        uncertain.assertIsDisplayed()

        compose.runOnIdle { snapshot = listOf(applied, otherApplied) }
        uncertain.assertDoesNotExist()
        compose.onNodeWithText(request.id).assertIsDisplayed()
        compose.runOnIdle { snapshot = listOf(otherApplied) }
        uncertain.assertDoesNotExist()
        compose.onNodeWithText(request.id).assertIsDisplayed()

        compose.runOnIdle { dismissed = setOf(request.id) }
        compose.onNodeWithText(request.id).assertDoesNotExist()
        uncertain.assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, reads) }
    }

    @Test fun delayedClosedCancellationRespectsNewerFeedbackAndKeepsItsOwnAppliedSnapshot() {
        val request = ShiftSwapRequest(
            id = "target-application",
            requestedShiftId = "delivery",
            requesterUserId = "member",
            reason = "Test",
            status = ShiftSwapRequestStatus.OPEN,
            candidates = emptyList(),
            responses = emptyList(),
            selectedCandidateUserId = null,
            selectedCandidateShiftId = null,
            requestedAtMillis = 0L,
            confirmedAtMillis = null,
            appliedAtMillis = null,
        )
        val applied = request.copy(status = ShiftSwapRequestStatus.APPLIED)
        val unrelated = applied.copy(id = "other-application", requestedAtMillis = 1L)
        val candidate = ShiftSwapCandidate("candidate-user", "candidate")
        var snapshot by mutableStateOf(listOf(request))
        var dismissed by mutableStateOf(emptySet<String>())
        var delayedResult: ((ShiftSwapCancellationFailure) -> Unit)? = null
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        compose.setContent {
            ReguertaTheme {
                ShiftSwapActionFeedback(
                    visitKey = Unit,
                    allowDialogs = { true },
                    currentMemberId = "member",
                    shiftSwapRequests = snapshot,
                    dismissedShiftSwapRequestIds = dismissed,
                    isLoadingShifts = false,
                    onAcceptShiftSwapRequest = { _, _, _, _, _ -> },
                    onRejectShiftSwapRequest = { _, _, _, _ -> },
                    onCancelShiftSwapRequest = { _, report -> delayedResult = report },
                    onConfirmShiftSwapRequest = { id, _, _, report ->
                        if (id == unrelated.id) report(ShiftSwapApplyFeedback.CandidateUnavailable)
                    },
                    onReadShiftBoard = { error("Entendido never starts another read") },
                ) { _, _, cancel, confirm, canShowApplied, preferredRequest ->
                    Column {
                        Button(onClick = { cancel(request.id) }) { Text("Test cancellation") }
                        Button(onClick = { confirm(unrelated.id, candidate) }) { Text("Other test application") }
                        Button(onClick = { confirm("stale", candidate) }) { Text("Old test callback") }
                        if (canShowApplied && preferredRequest != null) Text(preferredRequest.id)
                    }
                }
            }
        }

        val first = compose.onNodeWithText("Test cancellation")
        val closed = compose.onNodeWithText(resources.getString(R.string.shift_swap_closed_title))
        val closedBody = compose.onNodeWithText(resources.getString(R.string.shift_swap_cancellation_closed_message))
        val otherNotice = compose.onNodeWithText(resources.getString(R.string.shift_swap_candidate_unavailable_title))
        first.performClick()
        compose.onNodeWithText("Other test application").performClick()
        otherNotice.assertIsDisplayed()
        compose.runOnIdle { checkNotNull(delayedResult)(ShiftSwapClosedRequestFeedback.Unresolved) }
        closed.assertDoesNotExist()
        otherNotice.assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.common_action_close)).performClick()
        otherNotice.assertDoesNotExist()

        first.performClick()
        compose.onNodeWithText("Old test callback").performClick()
        compose.runOnIdle { checkNotNull(delayedResult)(ShiftSwapClosedRequestFeedback.Unresolved) }
        closed.assertIsDisplayed()
        closedBody.assertIsDisplayed()
        compose.runOnIdle { snapshot = listOf(applied.copy(requesterUserId = "other-member"), unrelated) }
        closed.assertIsDisplayed()
        compose.onNodeWithText(request.id).assertDoesNotExist()
        compose.runOnIdle { snapshot = listOf(applied, unrelated) }
        closed.assertDoesNotExist()
        compose.onNodeWithText(request.id).assertIsDisplayed()
        compose.runOnIdle { snapshot = listOf(unrelated) }
        compose.onNodeWithText(request.id).assertIsDisplayed()
        compose.runOnIdle { dismissed = setOf(request.id) }
        compose.onNodeWithText(request.id).assertDoesNotExist()
        closed.assertDoesNotExist()
    }

    @Test fun expiredSwapOfferShowsTheDeliveryLeadTimeOnlyForDelivery() {
        var type by mutableStateOf<ShiftType?>(null)
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        compose.setContent {
            ReguertaTheme {
                ShiftSwapActionFeedback(
                    visitKey = Unit,
                    allowDialogs = { true },
                    currentMemberId = "member",
                    shiftSwapRequests = emptyList(),
                    dismissedShiftSwapRequestIds = emptySet(),
                    isLoadingShifts = false,
                    onAcceptShiftSwapRequest = { _, _, _, _, _ -> },
                    onRejectShiftSwapRequest = { _, _, _, _ -> },
                    onCancelShiftSwapRequest = { _, _ -> },
                    onConfirmShiftSwapRequest = { _, _, _, report ->
                        report(ShiftSwapApplyFeedback.CandidateExpired(type))
                    },
                    onReadShiftBoard = { error("Entendido never starts another read") },
                ) { _, _, _, confirm, _, _ ->
                    Button(onClick = { confirm("request", ShiftSwapCandidate("candidate-user", "candidate")) }) {
                        Text("Confirm test offer")
                    }
                }
            }
        }

        val title = compose.onNodeWithText(resources.getString(R.string.shift_swap_candidate_expired_title))
        val delivery = compose.onNodeWithText(resources.getString(R.string.shift_swap_delivery_candidate_expired_message))
        val generic = compose.onNodeWithText(resources.getString(R.string.shift_swap_candidate_expired_message))
        val done = compose.onNodeWithText(resources.getString(R.string.shift_swap_request_acknowledge))
        for (shiftType in listOf(ShiftType.DELIVERY, ShiftType.MARKET, null)) {
            compose.runOnIdle { type = shiftType }
            compose.onNodeWithText("Confirm test offer").performClick()
            title.assertIsDisplayed()
            if (shiftType == ShiftType.DELIVERY) {
                delivery.assertIsDisplayed()
                generic.assertDoesNotExist()
            } else {
                generic.assertIsDisplayed()
                delivery.assertDoesNotExist()
            }
            done.assertIsEnabled().performClick()
            title.assertDoesNotExist()
        }
    }

    @Test fun resumingTheSameBoardRemovesAnExpiredOfferWithoutRetryingOrSubmitting() {
        val member = Member("marta", "Marta Socia", normalizedEmail = "marta@example.test",
            authUid = null, roles = emptySet(), isActive = true, producerCatalogEnabled = false)
        val candidate = ShiftSwapCandidate("ana", "offered")
        val madrid = ZoneId.of("Europe/Madrid")
        fun september(day: Int, hour: Int = 12, minute: Int = 0): Long =
            ZonedDateTime.of(2027, 9, day, hour, minute, 0, 0, madrid).toInstant().toEpochMilli()
        val before = september(1, hour = 11, minute = 59)
        val clock = AtomicLong(before)
        val requested = ShiftAssignment("requested", ShiftType.DELIVERY, september(8), listOf(member.id), null,
            ShiftStatus.PLANNED, "fixture", before, before)
        val offered = requested.copy(id = candidate.shiftId, dateMillis = september(15), assignedUserIds = listOf(candidate.userId))
        val request = ShiftSwapRequest(
            id = "target-application",
            requestedShiftId = requested.id,
            requesterUserId = member.id,
            reason = "Test",
            status = ShiftSwapRequestStatus.OPEN,
            candidates = listOf(candidate),
            responses = listOf(ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.AVAILABLE, before)),
            selectedCandidateUserId = null,
            selectedCandidateShiftId = null,
            requestedAtMillis = before,
            confirmedAtMillis = null,
            appliedAtMillis = null,
        )
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var retries = 0
        var applies = 0
        compose.setContent {
            ReguertaTheme {
                ShiftsRoute(
                    shifts = listOf(requested, offered),
                    shiftSwapRequests = listOf(request),
                    dismissedShiftSwapRequestIds = emptySet(),
                    acknowledgedShiftSwapCreates = emptyMap(),
                    deliveryCalendarOverrides = emptyList(),
                    currentMember = member,
                    members = listOf(member),
                    isLoading = false,
                    isUpdatingShiftSwapRequest = false,
                    nowMillis = before,
                    selectedSegment = ShiftBoardSegment.DELIVERY,
                    onSegmentSelected = {},
                    onRequestShiftSwap = {},
                    onAcceptShiftSwapRequest = { _, _ -> },
                    onRejectShiftSwapRequest = { _, _ -> },
                    onCancelShiftSwapRequest = {},
                    onConfirmShiftSwapRequest = { _, _ -> applies++ },
                    onDismissShiftSwapActivity = {},
                    onRetryLoad = { retries++ },
                    readForegroundNowMillis = clock::get,
                )
            }
        }

        val confirm = compose.onNodeWithContentDescription(resources.getString(R.string.shift_swap_request_confirm))
        confirm.assertIsDisplayed().assertIsEnabled()
        val activity = compose.activity
        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        clock.set(september(1, minute = 1))
        scenario.moveToState(Lifecycle.State.RESUMED)

        confirm.assertDoesNotExist()
        compose.onNodeWithText(resources.getString(R.string.shift_swap_request_no_available_members)).assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.common_action_cancel)).assertIsEnabled()
        assertEquals(activity, compose.activity)
        compose.runOnIdle {
            assertEquals(0, retries)
            assertEquals(0, applies)
        }
    }
}
