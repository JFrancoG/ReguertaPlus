package com.reguerta.user.presentation.shifts

import com.reguerta.user.presentation.root.ShiftSwapCreateRejection
import com.reguerta.user.presentation.root.ShiftSwapDraft
import com.reguerta.user.presentation.root.ShiftSwapSubmission
import com.reguerta.user.presentation.root.ShiftSwapSubmissionStatus

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftStatus
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapCreateRejected
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapRequestStatus
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejection
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import com.reguerta.user.domain.shifts.ShiftType
import com.reguerta.user.ui.components.ReguertaFeedbackCard
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaCard
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import com.reguerta.user.presentation.root.ShiftSwapApplication
import com.reguerta.user.presentation.root.AcknowledgedShiftSwapReadback
import com.reguerta.user.presentation.root.ShiftSwapAvailabilityCheck
import com.reguerta.user.presentation.root.ShiftSwapResponseInFlight
import com.reguerta.user.presentation.root.ShiftSwapTarget

@Composable
fun ShiftsRoute(
    shifts: List<ShiftAssignment>,
    shiftSwapRequests: List<ShiftSwapRequest>,
    dismissedShiftSwapRequestIds: Set<String>,
    acknowledgedShiftSwapCreates: Map<String, String>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    currentMember: Member?,
    members: List<Member>,
    isLoading: Boolean,
    isUpdatingShiftSwapRequest: Boolean,
    nowMillis: Long,
    selectedSegment: ShiftBoardSegment,
    onSegmentSelected: (ShiftBoardSegment) -> Unit,
    onRequestShiftSwap: (String) -> Unit,
    onAcceptShiftSwapRequest: (String, String) -> Unit,
    onRejectShiftSwapRequest: (String, String) -> Unit,
    onCancelShiftSwapRequest: (String) -> Unit,
    onConfirmShiftSwapRequest: (String, ShiftSwapCandidate) -> Unit,
    onDismissShiftSwapActivity: (String) -> Unit,
    onOpenCoverage: (() -> Unit)? = null,
    hasLoadFailure: Boolean = false,
    onRetryLoad: () -> Unit = {},
    shiftSwapSubmissionStatuses: Map<String, ShiftSwapSubmissionStatus> = emptyMap(),
    showAppliedSwapConfirmation: Boolean = true,
    cancellingShiftSwapRequestId: String? = null,
    confirmingShiftSwapApplication: ShiftSwapApplication? = null,
    sendingShiftSwapResponse: ShiftSwapResponseInFlight? = null,
    readbackFailure: AcknowledgedShiftSwapReadback? = null,
    pendingShiftSwapAvailabilityChecks: Set<ShiftSwapAvailabilityCheck> = emptySet(),
    ineligibleShiftSwapTargets: Set<ShiftSwapTarget> = emptySet(),
    closedShiftSwapRequestIds: Set<String> = emptySet(),
    pendingShiftSwapApplicationChecks: Set<String> = emptySet(),
    preferredAppliedSwapRequest: ShiftSwapRequest? = null,
    readForegroundNowMillis: () -> Long = { nowMillis },
    tracksShiftRequestClock: Boolean = false,
) {
    var offerNowMillis by remember(nowMillis) { mutableLongStateOf(nowMillis) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        offerNowMillis = readForegroundNowMillis()
    }
    val currentMemberId = currentMember?.id
    val deliveryShifts = remember(shifts, deliveryCalendarOverrides) {
        shifts
            .filter { it.type == ShiftType.DELIVERY }
            .sortedBy { it.effectiveDateMillis(deliveryCalendarOverrides) }
    }
    val marketShifts = remember(shifts, deliveryCalendarOverrides) {
        shifts
            .filter { it.type == ShiftType.MARKET }
            .sortedBy { it.effectiveDateMillis(deliveryCalendarOverrides) }
    }
    val hasLoadedShifts = shifts.isNotEmpty()
    val showsLoadFailure = hasLoadFailure || readbackFailure != null
    val requestedShifts = remember(shiftSwapRequests, currentMemberId, closedShiftSwapRequestIds, shifts) {
        val requestedShiftIds = shiftSwapRequests.filter { request ->
            request.requesterUserId == currentMemberId && request.status == ShiftSwapRequestStatus.OPEN &&
                request.id !in closedShiftSwapRequestIds
        }.mapTo(mutableSetOf(), ShiftSwapRequest::requestedShiftId)
        shifts.filter { it.id in requestedShiftIds }
    }
    val requestedNowMillis = rememberShiftRequestNowMillis(
        nowMillis = nowMillis,
        requestShifts = requestedShifts,
        deliveryCalendarOverrides = deliveryCalendarOverrides,
        tracksWallClock = tracksShiftRequestClock,
        readNowMillis = readForegroundNowMillis,
    )
    val shiftSwapActivity = remember(
        shiftSwapRequests,
        dismissedShiftSwapRequestIds,
        currentMemberId,
        shifts,
        ineligibleShiftSwapTargets,
        closedShiftSwapRequestIds,
        offerNowMillis,
        requestedNowMillis,
        deliveryCalendarOverrides,
    ) {
        shiftSwapRequests.visibleShiftSwapActivity(
            currentMemberId = currentMemberId,
            dismissedRequestIds = dismissedShiftSwapRequestIds,
            shifts = shifts,
            nowMillis = offerNowMillis,
            ineligibleTargets = ineligibleShiftSwapTargets,
            closedRequestIds = closedShiftSwapRequestIds,
            requestedNowMillis = requestedNowMillis,
            deliveryCalendarOverrides = deliveryCalendarOverrides,
        )
    }
    val (appliedHistory, otherHistory) = shiftSwapActivity.history.partition { it.status == ShiftSwapRequestStatus.APPLIED }
    val incomingShifts = remember(shiftSwapActivity.incoming, shifts) {
        val shiftIds = buildSet {
            shiftSwapActivity.incoming.forEach { (request, candidate) ->
                add(request.requestedShiftId)
                add(candidate.shiftId)
            }
        }
        shifts.filter { it.id in shiftIds }
    }
    val incomingNowMillis = rememberShiftRequestNowMillis(
        nowMillis = nowMillis,
        requestShifts = incomingShifts,
        deliveryCalendarOverrides = deliveryCalendarOverrides,
        tracksWallClock = tracksShiftRequestClock,
        readNowMillis = readForegroundNowMillis,
    )
    val activeIncoming = remember(shiftSwapActivity.incoming, incomingShifts, deliveryCalendarOverrides, incomingNowMillis) {
        shiftSwapActivity.incoming.filterNot { (request, candidate) ->
            incomingShifts.hasShiftSwapResponseExpired(request, candidate, deliveryCalendarOverrides, incomingNowMillis)
        }
    }
    val prioritizeIncomingRequests = activeIncoming.isNotEmpty()
    val checkableSubmissionShiftIds = remember(shiftSwapSubmissionStatuses) {
        shiftSwapSubmissionStatuses.filterValues { it != ShiftSwapSubmissionStatus.SENDING }.keys
    }
    val blockedShiftSwapShiftIds = remember(
        shiftSwapRequests,
        acknowledgedShiftSwapCreates,
        currentMemberId,
        shiftSwapSubmissionStatuses,
    ) {
        shiftSwapRequests.blockedShiftSwapRequestShiftIds(
            currentMemberId = currentMemberId,
            acknowledgedCreates = acknowledgedShiftSwapCreates,
        ) + shiftSwapSubmissionStatuses.filterValues { it == ShiftSwapSubmissionStatus.SENDING }.keys
    }

    ScrollableShiftsContent(
        keepSpaceForCachedShifts = hasLoadedShifts && (isLoading || showsLoadFailure),
        header = {
            if (!prioritizeIncomingRequests) ShiftCoverageShortcut(onOpenCoverage)

            ShiftSwapRequestsSection(
                activity = shiftSwapActivity.copy(incoming = activeIncoming, history = otherHistory),
                shifts = shifts,
                deliveryCalendarOverrides = deliveryCalendarOverrides,
                members = members,
                isUpdating = isUpdatingShiftSwapRequest,
                cancellingRequestId = cancellingShiftSwapRequestId,
                confirmingApplication = confirmingShiftSwapApplication,
                sendingResponse = sendingShiftSwapResponse,
                pendingAvailabilityChecks = pendingShiftSwapAvailabilityChecks,
                pendingApplicationChecks = pendingShiftSwapApplicationChecks,
                onAccept = onAcceptShiftSwapRequest,
                onReject = onRejectShiftSwapRequest,
                onCancel = onCancelShiftSwapRequest,
                onConfirm = onConfirmShiftSwapRequest,
            )

            if (prioritizeIncomingRequests) ShiftCoverageShortcut(onOpenCoverage)

            if (hasLoadedShifts) {
                MyNextShiftsSection(
                    shifts = shifts,
                    deliveryCalendarOverrides = deliveryCalendarOverrides,
                    currentMemberId = currentMemberId,
                    nowMillis = nowMillis,
                )
            }
        },
        board = {
            ShiftBoardSection(
                selectedSegment = selectedSegment,
                onSegmentSelected = onSegmentSelected,
                deliveryShifts = deliveryShifts,
                marketShifts = marketShifts,
                deliveryCalendarOverrides = deliveryCalendarOverrides,
                members = members,
                currentMemberId = currentMemberId,
                nowMillis = nowMillis,
                readNowMillis = readForegroundNowMillis,
                tracksShiftRequestClock = tracksShiftRequestClock,
                isLoading = isLoading,
                hasLoadedShifts = hasLoadedShifts,
                hasLoadFailure = showsLoadFailure,
                readbackFailure = readbackFailure,
                onRetryLoad = onRetryLoad,
                blockedShiftSwapShiftIds = blockedShiftSwapShiftIds,
                shiftSwapSubmissionShiftIds = checkableSubmissionShiftIds,
                onRequestShiftSwap = onRequestShiftSwap,
            )
        },
    )
    if (showAppliedSwapConfirmation) {
        val confirmedRequest = preferredAppliedSwapRequest ?: appliedHistory.maxByOrNull(ShiftSwapRequest::requestedAtMillis)
        confirmedRequest?.let { request ->
            AppliedShiftSwapConfirmation(
                request = request,
                shifts = shifts,
                deliveryCalendarOverrides = deliveryCalendarOverrides,
                members = members,
                currentMemberId = currentMemberId,
                onDismiss = onDismissShiftSwapActivity,
            )
        }
    }
}

@Composable
internal fun ShiftSwapActionFeedback(
    visitKey: Any,
    allowDialogs: () -> Boolean,
    currentMemberId: String?,
    shiftSwapRequests: List<ShiftSwapRequest>,
    dismissedShiftSwapRequestIds: Set<String>,
    isLoadingShifts: Boolean,
    onAcceptShiftSwapRequest: (String, String, (ShiftSwapResponseRejection) -> Unit, (ShiftSwapAvailabilityCheck) -> Unit, () -> Unit) -> Unit,
    onRejectShiftSwapRequest: (String, String, (ShiftSwapResponseRejection) -> Unit, (ShiftSwapAvailabilityCheck) -> Unit) -> Unit,
    onCancelShiftSwapRequest: (String, (ShiftSwapCancellationFailure) -> Unit) -> Unit,
    onConfirmShiftSwapRequest: (String, ShiftSwapCandidate, () -> Unit, (ShiftSwapApplyFeedback) -> Unit) -> Unit,
    onReadShiftBoard: (retryOnFailure: Boolean) -> Unit,
    content: @Composable (
        accept: (String, String) -> Unit,
        reject: (String, String) -> Unit,
        cancel: (String) -> Unit,
        confirm: (String, ShiftSwapCandidate) -> Unit,
        canShowApplied: Boolean,
        preferredAppliedRequest: ShiftSwapRequest?,
    ) -> Unit,
) {
    var feedback by remember(visitKey) { mutableStateOf<ShiftSwapFeedback?>(null) }
    var nextAction by remember(visitKey) { mutableLongStateOf(0L) }
    var latestPresentedAction by remember(visitKey) { mutableLongStateOf(0L) }
    fun ownFeedback(): (ShiftSwapFeedback) -> Unit {
        val action = ++nextAction
        return { result ->
            if (action >= latestPresentedAction) {
                latestPresentedAction = action
                feedback = result
            }
        }
    }

    val canShowDialogs = allowDialogs()
    val visibleFeedback = feedback
    val availabilityCheck = (visibleFeedback as? ShiftSwapFeedback.AvailabilityUnconfirmed)?.check
    val availabilityConfirmed = availabilityCheck != null && shiftSwapRequests.any(availabilityCheck::isConfirmedBy)
    val declineConfirmed = availabilityConfirmed && availabilityCheck.expectedStatus == ShiftSwapResponseStatus.UNAVAILABLE
    val availabilityResolvedWithoutConfirmation = availabilityCheck != null && !availabilityConfirmed &&
        shiftSwapRequests.any(availabilityCheck::isResolvedBy)
    val applicationCheck = (visibleFeedback as? ShiftSwapFeedback.ApplicationUnconfirmed)?.requestId
    val rejectedApplication = visibleFeedback as? ShiftSwapFeedback.ApplicationRejected
    val closedRequest = visibleFeedback as? ShiftSwapFeedback.ClosedRequest
    val unresolvedClosedRequest = closedRequest?.takeIf {
        it.outcome == ShiftSwapClosedRequestFeedback.Unresolved
    }
    val resolvedApplication = (applicationCheck ?: unresolvedClosedRequest?.requestId)?.let { requestId ->
        shiftSwapRequests.firstOrNull {
            it.id == requestId && it.status != ShiftSwapRequestStatus.OPEN &&
                (unresolvedClosedRequest == null || it.requesterUserId == currentMemberId)
        }
    }
    val appliedRequest = (visibleFeedback as? ShiftSwapFeedback.ApplicationConfirmed)?.request
        ?: resolvedApplication?.takeIf { it.status == ShiftSwapRequestStatus.APPLIED }
    val closedRequestNowCancelled = unresolvedClosedRequest != null &&
        resolvedApplication?.status == ShiftSwapRequestStatus.CANCELLED
    val resolvesWithoutDialog = availabilityResolvedWithoutConfirmation ||
        (applicationCheck != null && resolvedApplication != null && appliedRequest == null) ||
        (appliedRequest != null && appliedRequest.id in dismissedShiftSwapRequestIds)
    LaunchedEffect(visibleFeedback, resolvesWithoutDialog, appliedRequest, declineConfirmed, closedRequestNowCancelled) {
        if (feedback === visibleFeedback) {
            if (resolvesWithoutDialog) {
                feedback = null
            } else if (declineConfirmed) {
                feedback = ShiftSwapFeedback.DeclineRecorded()
            } else if (appliedRequest != null && (applicationCheck != null || unresolvedClosedRequest != null)) {
                feedback = ShiftSwapFeedback.ApplicationConfirmed(appliedRequest)
            } else if (closedRequestNowCancelled) {
                feedback = unresolvedClosedRequest.copy(outcome = ShiftSwapClosedRequestFeedback.Cancelled)
            }
        }
    }
    content(
        { requestId, candidateShiftId ->
            val present = ownFeedback()
            onAcceptShiftSwapRequest(
                requestId,
                candidateShiftId,
                { present(ShiftSwapFeedback.ResponseRejected(it)) },
                { present(ShiftSwapFeedback.AvailabilityUnconfirmed(it)) },
                { present(ShiftSwapFeedback.ResponseRecorded) },
            )
        },
        { requestId, candidateShiftId ->
            val present = ownFeedback()
            onRejectShiftSwapRequest(
                requestId,
                candidateShiftId,
                { present(ShiftSwapFeedback.ResponseRejected(it)) },
                { present(ShiftSwapFeedback.AvailabilityUnconfirmed(it)) },
            )
        },
        { requestId ->
            val present = ownFeedback()
            onCancelShiftSwapRequest(requestId) { failure ->
                if (failure is ShiftSwapClosedRequestFeedback) {
                    present(failure.toDialogFeedback(requestId, isCancellation = true))
                } else {
                    present(ShiftSwapFeedback.Cancellation(requestId, failure))
                }
            }
        },
        { requestId, candidate ->
            val present = ownFeedback()
            onConfirmShiftSwapRequest(
                requestId,
                candidate,
                { present(ShiftSwapFeedback.ApplicationUnconfirmed(requestId)) },
                { outcome ->
                    if (outcome is ShiftSwapClosedRequestFeedback) {
                        present(outcome.toDialogFeedback(requestId, isCancellation = false))
                    } else {
                        present(ShiftSwapFeedback.ApplicationRejected(outcome))
                    }
                },
            )
        },
        canShowDialogs && (visibleFeedback == null || resolvesWithoutDialog || appliedRequest != null),
        appliedRequest?.takeUnless { it.id in dismissedShiftSwapRequestIds },
    )
    if (canShowDialogs && visibleFeedback != null && !resolvesWithoutDialog && appliedRequest == null) {
        val cancellation = visibleFeedback as? ShiftSwapFeedback.Cancellation
        val isRejected = cancellation?.failure == ShiftSwapCancellationFailure.Rejected
        val responseRejection = (visibleFeedback as? ShiftSwapFeedback.ResponseRejected)?.reason
        val requestClosed = responseRejection == ShiftSwapResponseRejection.REQUEST_CLOSED
        val applyRejection = rejectedApplication?.outcome
        val shiftUnavailable = responseRejection == ShiftSwapResponseRejection.SHIFT_UNAVAILABLE ||
            applyRejection == ShiftSwapApplyFeedback.ShiftUnavailable
        val expiredCandidate = applyRejection as? ShiftSwapApplyFeedback.CandidateExpired
        val candidateUnavailable = applyRejection == ShiftSwapApplyFeedback.CandidateUnavailable
        val participantUnavailable = applyRejection == ShiftSwapApplyFeedback.ParticipantUnavailable
        val alreadyCancelled = closedRequestNowCancelled || closedRequest?.outcome == ShiftSwapClosedRequestFeedback.Cancelled
        val needsAvailabilityCheck = availabilityCheck != null && !availabilityConfirmed
        val needsApplicationCheck = applicationCheck != null
        val keepsDialogWhileReading = needsAvailabilityCheck || needsApplicationCheck
        val needsCheck = cancellation?.failure == ShiftSwapCancellationFailure.Unconfirmed &&
            shiftSwapRequests.none { it.id == cancellation.requestId && it.status == ShiftSwapRequestStatus.CANCELLED }
        val offersRefresh = requestClosed || candidateUnavailable
        val offersRead = needsCheck || keepsDialogWhileReading || offersRefresh
        val titleRes = when {
            candidateUnavailable || participantUnavailable -> R.string.shift_swap_candidate_unavailable_title
            applyRejection == ShiftSwapApplyFeedback.RequestedShiftPassed -> R.string.shift_swap_requested_shift_passed_title
            expiredCandidate != null -> R.string.shift_swap_candidate_expired_title
            alreadyCancelled -> R.string.coverage_status_cancelled
            requestClosed || closedRequest != null -> R.string.shift_swap_closed_title
            shiftUnavailable -> R.string.shift_swap_shift_unavailable_title
            needsApplicationCheck -> R.string.shift_swap_application_unconfirmed_title
            needsAvailabilityCheck -> R.string.shift_swap_response_unconfirmed_title
            isRejected -> R.string.shift_swap_cancellation_rejected_title
            needsCheck -> R.string.shift_swap_cancellation_unconfirmed_title
            cancellation != null -> R.string.coverage_status_cancelled
            else -> R.string.shift_swap_response_recorded_title
        }
        val messageRes = when {
            candidateUnavailable || participantUnavailable -> R.string.shift_swap_candidate_unavailable_message
            applyRejection == ShiftSwapApplyFeedback.RequestedShiftPassed -> R.string.shift_swap_requested_shift_passed_message
            expiredCandidate?.shiftType == ShiftType.DELIVERY -> R.string.shift_swap_delivery_candidate_expired_message
            expiredCandidate != null -> R.string.shift_swap_candidate_expired_message
            requestClosed -> R.string.shift_swap_response_closed_message
            alreadyCancelled -> R.string.shift_swap_already_cancelled_message
            closedRequest?.isCancellation == true -> R.string.shift_swap_cancellation_closed_message
            closedRequest != null -> R.string.shift_swap_application_closed_message
            applyRejection == ShiftSwapApplyFeedback.ShiftUnavailable ->
                R.string.shift_swap_application_shift_unavailable_message
            shiftUnavailable -> R.string.shift_swap_response_shift_unavailable_message
            needsApplicationCheck -> R.string.shift_swap_application_unconfirmed_message
            needsAvailabilityCheck -> R.string.shift_swap_response_unconfirmed_message
            needsCheck -> R.string.shift_swap_cancellation_unconfirmed_message
            declineConfirmed || visibleFeedback is ShiftSwapFeedback.DeclineRecorded ->
                R.string.shift_swap_decline_recorded_message
            cancellation == null -> R.string.shift_swap_response_recorded_message
            else -> null
        }
        val primaryLabelRes = when {
            offersRefresh -> R.string.coverage_refresh
            needsCheck || keepsDialogWhileReading -> R.string.shift_swap_cancellation_check
            cancellation != null -> R.string.common_action_close
            else -> R.string.shift_swap_request_acknowledge
        }
        val canUsePrimaryAction = !isLoadingShifts || !(keepsDialogWhileReading || candidateUnavailable)
        val dismiss = { if (feedback === visibleFeedback) feedback = null }
        ReguertaDialog(
            type = if (isRejected) ReguertaDialogType.ERROR else ReguertaDialogType.INFO,
            title = stringResource(titleRes),
            message = messageRes?.let { stringResource(it) },
            primaryAction = ReguertaDialogAction(
                label = stringResource(primaryLabelRes),
                enabled = canUsePrimaryAction,
                onClick = {
                    if (feedback === visibleFeedback && canUsePrimaryAction) {
                        if (keepsDialogWhileReading) {
                            onReadShiftBoard(false)
                        } else {
                            dismiss()
                            if (offersRead) onReadShiftBoard(true)
                        }
                    }
                },
            ),
            secondaryAction = if (offersRead) {
                ReguertaDialogAction(label = stringResource(R.string.common_action_close), onClick = dismiss)
            } else null,
            equalWidthActionsAtStandardTextSize = offersRead,
            dismissible = true,
            onDismissRequest = dismiss,
        )
    }
}

private sealed interface ShiftSwapFeedback {
    data object ResponseRecorded : ShiftSwapFeedback
    class DeclineRecorded : ShiftSwapFeedback
    data class ResponseRejected(val reason: ShiftSwapResponseRejection) : ShiftSwapFeedback
    data class ApplicationRejected(val outcome: ShiftSwapApplyFeedback) : ShiftSwapFeedback
    data class ClosedRequest(
        val requestId: String,
        val isCancellation: Boolean,
        val outcome: ShiftSwapClosedRequestFeedback,
    ) : ShiftSwapFeedback
    data class AvailabilityUnconfirmed(val check: ShiftSwapAvailabilityCheck) : ShiftSwapFeedback
    data class ApplicationUnconfirmed(val requestId: String) : ShiftSwapFeedback
    data class ApplicationConfirmed(val request: ShiftSwapRequest) : ShiftSwapFeedback
    data class Cancellation(val requestId: String, val failure: ShiftSwapCancellationFailure) : ShiftSwapFeedback
}

private fun ShiftSwapClosedRequestFeedback.toDialogFeedback(requestId: String, isCancellation: Boolean): ShiftSwapFeedback =
    when (this) {
        is ShiftSwapClosedRequestFeedback.Applied -> ShiftSwapFeedback.ApplicationConfirmed(request)
        else -> ShiftSwapFeedback.ClosedRequest(requestId, isCancellation, this)
    }

@Composable
private fun ScrollableShiftsContent(
    keepSpaceForCachedShifts: Boolean,
    header: @Composable () -> Unit,
    board: @Composable () -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing.lg
    Layout(
        contents = listOf(
            { Column(verticalArrangement = Arrangement.spacedBy(spacing)) { header() } },
            board,
        ),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) { (headerContent, boardContent), constraints ->
        val headerPlaceable = headerContent.single().measure(constraints.copy(minHeight = 0))
        val boardTop = headerPlaceable.height + spacing.roundToPx()
        // The scroll modifier keeps the viewport as the minimum height. The lazy board needs finite bounds.
        val viewportHeight = constraints.minHeight
        val minimumBoardHeight = if (keepSpaceForCachedShifts) viewportHeight else viewportHeight / 2
        val boardHeight = maxOf(viewportHeight - boardTop, minimumBoardHeight)
        val boardPlaceable = boardContent.single().measure(
            constraints.copy(minHeight = boardHeight, maxHeight = boardHeight),
        )
        layout(constraints.maxWidth, boardTop + boardHeight) {
            headerPlaceable.placeRelative(0, 0)
            boardPlaceable.placeRelative(0, boardTop)
        }
    }
}

@Composable
private fun ShiftCoverageShortcut(onOpenCoverage: (() -> Unit)?) {
    if (onOpenCoverage == null) return
    ReguertaButton(
        label = stringResource(R.string.coverage_title),
        modifier = Modifier.testTag("shifts.coverage"),
        variant = ReguertaButtonVariant.SECONDARY,
        onClick = onOpenCoverage,
    )
}

@Composable
internal fun ShiftSectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() },
    )
}

@Composable
private fun MyNextShiftsSection(
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    currentMemberId: String?,
    nowMillis: Long,
) {
    val leadShift = remember(shifts, deliveryCalendarOverrides, currentMemberId, nowMillis) {
        currentMemberId?.let {
            shifts.nextDeliveryLeadShift(
                memberId = it,
                overrides = deliveryCalendarOverrides,
                nowMillis = nowMillis,
            )
        }
    }
    val helperShift = remember(shifts, deliveryCalendarOverrides, currentMemberId, nowMillis) {
        currentMemberId?.let {
            shifts.nextDeliveryHelperShift(
                memberId = it,
                overrides = deliveryCalendarOverrides,
                nowMillis = nowMillis,
            )
        }
    }
    val marketShift = remember(shifts, deliveryCalendarOverrides, currentMemberId, nowMillis) {
        currentMemberId?.let {
            shifts.nextMarketAssignedShift(
                memberId = it,
                overrides = deliveryCalendarOverrides,
                nowMillis = nowMillis,
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShiftSectionHeading(stringResource(R.string.shifts_next_title))

        ReguertaCard(
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ShiftInfoRow(spacing = 16.dp) {
                    Text(
                        text = stringResource(R.string.shifts_type_delivery),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Column(
                        modifier = Modifier.weight(2f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        NextShiftDateLine(
                            label = stringResource(R.string.shifts_next_delivery_helper),
                            value = helperShift.shiftShortDateLabel(deliveryCalendarOverrides),
                            prominent = false,
                        )
                        NextShiftDateLine(
                            label = stringResource(R.string.shifts_next_delivery_lead),
                            value = leadShift.shiftShortDateLabel(deliveryCalendarOverrides),
                            prominent = true,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ShiftInfoRow(spacing = 16.dp) {
                    Text(
                        text = stringResource(R.string.shifts_type_market),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = marketShift.shiftShortDateLabel(deliveryCalendarOverrides),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(2f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShiftInfoRow(spacing: Dp, content: @Composable FlowRowScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stackColumns = maxWidth < 240.dp * LocalDensity.current.fontScale
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = if (stackColumns) 1 else 2,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun NextShiftDateLine(
    label: String,
    value: String,
    prominent: Boolean,
    modifier: Modifier = Modifier,
): Unit = Text(
    text = stringResource(R.string.shifts_next_role_assignment, label, value),
    modifier = modifier.fillMaxWidth(),
    style = if (prominent) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
    fontWeight = FontWeight.Normal,
    color = MaterialTheme.colorScheme.onSurface,
    textAlign = TextAlign.Center,
)

@Composable
private fun ShiftAssignment?.shiftShortDateLabel(
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
): String =
    this?.effectiveDateMillis(deliveryCalendarOverrides)?.toShortDateOnly()
        ?: stringResource(R.string.shifts_next_pending)

@Composable
private fun ShiftBoardSection(
    selectedSegment: ShiftBoardSegment,
    onSegmentSelected: (ShiftBoardSegment) -> Unit,
    deliveryShifts: List<ShiftAssignment>,
    marketShifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
    currentMemberId: String?,
    nowMillis: Long,
    readNowMillis: () -> Long,
    tracksShiftRequestClock: Boolean,
    isLoading: Boolean,
    hasLoadedShifts: Boolean,
    hasLoadFailure: Boolean,
    readbackFailure: AcknowledgedShiftSwapReadback?,
    onRetryLoad: () -> Unit,
    blockedShiftSwapShiftIds: Set<String>,
    shiftSwapSubmissionShiftIds: Set<String>,
    onRequestShiftSwap: (String) -> Unit,
) {
    val boardShifts = when (selectedSegment) {
        ShiftBoardSegment.DELIVERY -> deliveryShifts
        ShiftBoardSegment.MARKET -> marketShifts
    }
    val requestShifts = remember(boardShifts, currentMemberId, blockedShiftSwapShiftIds, shiftSwapSubmissionShiftIds) {
        currentMemberId?.let { memberId ->
            boardShifts.filter { shift ->
                shift.id !in blockedShiftSwapShiftIds && shift.id !in shiftSwapSubmissionShiftIds &&
                    shift.canRequestSwapForAssignment(memberId)
            }
        }.orEmpty()
    }
    val requestNowMillis = rememberShiftRequestNowMillis(
        nowMillis = nowMillis,
        requestShifts = requestShifts,
        deliveryCalendarOverrides = deliveryCalendarOverrides,
        tracksWallClock = tracksShiftRequestClock,
        readNowMillis = readNowMillis,
    )
    val boardWindow = remember(boardShifts, deliveryCalendarOverrides, nowMillis) {
        boardShifts.shiftBoardWindow(
            overrides = deliveryCalendarOverrides,
            nowMillis = nowMillis,
        )
    }
    val statusLabel = when {
        isLoading -> if (hasLoadedShifts) R.string.shifts_refreshing else R.string.shifts_loading
        boardShifts.isEmpty() && !hasLoadFailure -> when (selectedSegment) {
            ShiftBoardSegment.DELIVERY -> R.string.shifts_empty_delivery
            ShiftBoardSegment.MARKET -> R.string.shifts_empty_market
        }
        else -> null
    }
    val listState = rememberLazyListState()

    LaunchedEffect(selectedSegment, boardWindow.targetShiftId, boardShifts.size) {
        val targetIndex = boardShifts.indexOfFirst { shift -> shift.id == boardWindow.targetShiftId }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShiftBoardSegmentSelector(
            selectedSegment = selectedSegment,
            onSegmentSelected = onSegmentSelected,
        )

        if (!isLoading && hasLoadFailure) {
            ShiftBoardLoadFailure(
                showsLoadedShifts = boardShifts.isNotEmpty(),
                readbackFailure = readbackFailure,
                onRetryLoad = onRetryLoad,
            )
        }

        if (statusLabel != null) {
            ReguertaCard {
                Text(
                    text = stringResource(statusLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (boardShifts.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = boardShifts,
                    key = { shift -> shift.id },
                ) { shift ->
                    ShiftBoardCard(
                        shift = shift,
                        deliveryShifts = deliveryShifts,
                        deliveryCalendarOverrides = deliveryCalendarOverrides,
                        members = members,
                        currentMemberId = currentMemberId,
                        blockedShiftSwapShiftIds = blockedShiftSwapShiftIds,
                        hasSwapSubmission = shift.id in shiftSwapSubmissionShiftIds,
                        requestNowMillis = requestNowMillis,
                        actionsEnabled = !isLoading,
                        containerColor = shift.boardCardContainerColor(boardWindow),
                        onRequestShiftSwap = onRequestShiftSwap,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShiftBoardLoadFailure(
    showsLoadedShifts: Boolean,
    readbackFailure: AcknowledgedShiftSwapReadback?,
    onRetryLoad: () -> Unit,
) {
    val titleRes = when (readbackFailure) {
        AcknowledgedShiftSwapReadback.CANCELLATION -> R.string.coverage_status_cancelled
        AcknowledgedShiftSwapReadback.RESPONSE -> R.string.shift_swap_response_recorded_title
        null -> if (showsLoadedShifts) R.string.shifts_refresh_failure else R.string.shifts_load_failure
    }
    val messageRes = when {
        readbackFailure != null -> R.string.coverage_admin_list_refresh_failed
        showsLoadedShifts -> R.string.shifts_previously_loaded
        else -> null
    }
    val spacing = ReguertaThemeTokens.spacing
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val actionWidth = maxWidth / 2
        ReguertaFeedbackCard(
            title = stringResource(titleRes),
            message = messageRes?.let { stringResource(it) },
            actionsSpacing = spacing.xxl,
        ) {
            ReguertaButton(
                label = stringResource(R.string.shifts_retry_load),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(actionWidth)
                    .heightIn(min = 48.dp)
                    .testTag("shifts.retry"),
                fullWidth = false,
                textStyle = MaterialTheme.typography.titleMedium,
                horizontalPadding = spacing.lg,
                verticalPadding = spacing.sm,
                onClick = onRetryLoad,
            )
        }
    }
}

@Composable
private fun ShiftBoardSegmentSelector(
    selectedSegment: ShiftBoardSegment,
    onSegmentSelected: (ShiftBoardSegment) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ShiftBoardSegment.entries.forEach { segment ->
            val isSelected = selectedSegment == segment
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .semantics { selected = isSelected }
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                        }
                    )
                    .clickable { onSegmentSelected(segment) }
                    .padding(vertical = 7.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(segment.labelRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun ShiftBoardCard(
    shift: ShiftAssignment,
    deliveryShifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
    currentMemberId: String?,
    blockedShiftSwapShiftIds: Set<String>,
    hasSwapSubmission: Boolean,
    requestNowMillis: Long,
    actionsEnabled: Boolean,
    containerColor: Color,
    onRequestShiftSwap: (String) -> Unit,
) {
    val resolvedHelperUserId = remember(shift, deliveryShifts) {
        deliveryShifts.resolvedHelperUserIdFor(shift)
    }
    val primaryNames = shift.primaryBoardNames(members, resolvedHelperUserId)
    val leftLines = shift.leftBoardLines(deliveryCalendarOverrides)
    val leftAlignment = if (shift.type == ShiftType.MARKET) Alignment.CenterHorizontally else Alignment.Start
    val canRequestShiftSwap = currentMemberId != null &&
        shift.id !in blockedShiftSwapShiftIds &&
        shift.canBeRequestedBy(currentMemberId, deliveryCalendarOverrides, requestNowMillis)
    val canCheckShiftSwap = hasSwapSubmission && shift.id !in blockedShiftSwapShiftIds
    val highlightedIndex = remember(shift, currentMemberId, resolvedHelperUserId) {
        currentMemberId?.let { shift.highlightedBoardNameIndex(it, resolvedHelperUserId) }
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShiftInfoRow(spacing = 12.dp) {
                Column(
                    modifier = Modifier.weight(0.30f),
                    horizontalAlignment = leftAlignment,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    leftLines.forEach { line ->
                        Text(
                            text = line.text,
                            style = line.style,
                            fontWeight = line.fontWeight,
                            color = line.color ?: MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = if (shift.type == ShiftType.MARKET) TextAlign.Center else TextAlign.Start,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(0.70f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    primaryNames.forEachIndexed { index, name ->
                        val marketStyle = MaterialTheme.typography.bodyMedium
                        Text(
                            text = name,
                            style = if (shift.type == ShiftType.MARKET) {
                                marketStyle
                            } else if (index == 0) {
                                MaterialTheme.typography.bodyLarge
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            fontWeight = if (shift.type == ShiftType.MARKET) FontWeight.Normal else if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (shift.type != ShiftType.MARKET && highlightedIndex == index) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                    if (shift.status != ShiftStatus.PLANNED) {
                        Text(
                            text = stringResource(shift.status.labelRes()),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (highlightedIndex != null && (canCheckShiftSwap || canRequestShiftSwap)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    ReguertaButton(
                        label = stringResource(
                            if (canCheckShiftSwap) R.string.shift_swap_view_submission
                            else R.string.shift_swap_request_button_label,
                        ),
                        variant = ReguertaButtonVariant.SECONDARY,
                        modifier = Modifier.widthIn(min = 192.dp),
                        cornerRadius = 999.dp,
                        enabled = actionsEnabled,
                        fullWidth = false,
                        onClick = { onRequestShiftSwap(shift.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShiftAssignment.boardCardContainerColor(window: ShiftBoardWindow): Color {
    val colors = MaterialTheme.colorScheme
    val tint = if (window.highlights(id)) colors.tertiary else colors.primary
    return tint.copy(alpha = 0.10f).compositeOver(colors.surface)
}

enum class ShiftBoardSegment(@param:StringRes val labelRes: Int) {
    DELIVERY(R.string.shifts_type_delivery),
    MARKET(R.string.shifts_type_market),
}

data class ShiftBoardLine(
    val text: String,
    val style: androidx.compose.ui.text.TextStyle,
    val fontWeight: FontWeight = FontWeight.Normal,
    val color: androidx.compose.ui.graphics.Color? = null,
)

@Composable
@Suppress("UNUSED_PARAMETER")
fun ShiftSwapRequestRoute(
    draft: ShiftSwapDraft,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
    isSaving: Boolean,
    nowMillis: Long,
    onDraftChanged: (ShiftSwapDraft) -> Unit,
    onSave: () -> Unit,
    submission: ShiftSwapSubmission? = null,
    onCheckSubmission: (Long) -> Unit = {},
    createRejection: ShiftSwapCreateRejection? = null,
    onDismissCreateRejection: (Long) -> Unit = {},
    tracksShiftRequestClock: Boolean = false,
    readNowMillis: () -> Long = { nowMillis },
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val shift = shifts.firstOrNull { it.id == draft.shiftId }
    val requestNowMillis = rememberShiftRequestNowMillis(
        nowMillis = nowMillis,
        requestShifts = if (submission == null) listOfNotNull(shift) else emptyList(),
        deliveryCalendarOverrides = deliveryCalendarOverrides,
        tracksWallClock = tracksShiftRequestClock,
        readNowMillis = readNowMillis,
    )
    val hasStarted = submission == null && shift?.hasStarted(deliveryCalendarOverrides, requestNowMillis) == true
    val spacing = ReguertaThemeTokens.spacing
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        Text(
            text = stringResource(R.string.shift_swap_request_screen_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ShiftSwapRequestDate(shift, draft.shiftId, deliveryCalendarOverrides)
        if (shift != null) {
            Text(
                text = stringResource(
                    R.string.shift_swap_request_broadcast_scope_format,
                    stringResource(shift.type.labelRes()),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = draft.reason,
            onValueChange = { onDraftChanged(draft.copy(reason = it)) },
            readOnly = submission != null,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium,
            label = {
                Text(stringResource(R.string.shift_swap_request_reason_label), style = MaterialTheme.typography.bodyMedium)
            },
            placeholder = {
                Text(stringResource(R.string.shift_swap_request_reason_placeholder), style = MaterialTheme.typography.bodySmall)
            },
            minLines = 3,
        )
        if (hasStarted) {
            ReguertaFeedbackCard(title = stringResource(R.string.shift_swap_requested_shift_passed_title))
        }
        ReguertaButton(
            label = stringResource(if (isSaving) R.string.shift_swap_request_saving else R.string.shift_swap_request_save),
            modifier = Modifier.padding(top = spacing.md).heightIn(min = 48.dp),
            textStyle = MaterialTheme.typography.titleMedium,
            horizontalPadding = spacing.lg,
            verticalPadding = spacing.sm,
            loading = isSaving,
            enabled = !isSaving && !hasStarted && submission == null && draft.shiftId.isNotBlank(),
            onClick = {
                focusManager.clearFocus(force = true)
                onSave()
            },
        )
        if (submission != null && submission.status != ShiftSwapSubmissionStatus.SENDING) {
            ShiftSwapSubmissionCard(
                status = submission.status,
                onCheck = { onCheckSubmission(submission.receiptId) },
            )
        }
    }

    if (createRejection != null) {
        val dismiss = { onDismissCreateRejection(createRejection.id) }
        val message = if (createRejection.code == ShiftSwapCreateRejected.NO_CANDIDATES) {
            R.string.shift_swap_request_rejected_no_candidates
        } else {
            R.string.shift_swap_request_rejected_generic
        }
        ReguertaDialog(
            type = ReguertaDialogType.ERROR,
            title = stringResource(R.string.shift_swap_request_rejected_title),
            message = stringResource(message),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.shift_swap_request_acknowledge),
                onClick = dismiss,
            ),
            dismissible = true,
            onDismissRequest = dismiss,
        )
    }
}

@Composable
internal fun ShiftSwapRequestStatusRoute(
    submission: ShiftSwapSubmission,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    onCheck: (Long) -> Unit,
) {
    val draft = submission.draft
    val shift = shifts.firstOrNull { it.id == draft.shiftId }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.md)) {
        ShiftSwapRequestDate(shift, draft.shiftId, deliveryCalendarOverrides)
        if (draft.reason.isNotBlank()) {
            Text(
                text = stringResource(R.string.shift_swap_request_reason_format, draft.reason),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        ShiftSwapSubmissionCard(
            status = submission.status,
            onCheck = { onCheck(submission.receiptId) },
        )
    }
}

@Composable
private fun ShiftSwapRequestDate(
    shift: ShiftAssignment?,
    shiftId: String,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
) {
    val label = shift?.toShiftSwapDisplayLabel(
        shift.assignedUserIds.firstOrNull() ?: shift.helperUserId,
        deliveryCalendarOverrides,
    ).orEmpty().ifBlank { shiftId }
    Text(
        text = stringResource(R.string.shift_swap_request_shift_format, label),
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun ShiftSwapSubmissionCard(status: ShiftSwapSubmissionStatus, onCheck: () -> Unit) {
    val spacing = ReguertaThemeTokens.spacing
    val checking = status == ShiftSwapSubmissionStatus.CHECKING
    val title = if (status == ShiftSwapSubmissionStatus.FOUND) {
        R.string.shift_swap_submission_found_title
    } else {
        R.string.coverage_uncertain_title
    }
    val message = when (status) {
        ShiftSwapSubmissionStatus.SENDING,
        ShiftSwapSubmissionStatus.UNCONFIRMED,
        ShiftSwapSubmissionStatus.CHECKING,
            -> R.string.shift_swap_submission_unconfirmed
        ShiftSwapSubmissionStatus.FOUND -> R.string.shift_swap_submission_found
        ShiftSwapSubmissionStatus.NOT_FOUND -> R.string.shift_swap_submission_not_found
        ShiftSwapSubmissionStatus.CHECK_FAILED -> R.string.shift_swap_submission_check_failed
    }
    ReguertaFeedbackCard(
        title = stringResource(title),
        message = stringResource(message),
    ) {
        ReguertaButton(
            label = stringResource(
                if (checking) R.string.shift_swap_submission_checking else R.string.shift_swap_submission_check,
            ),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .heightIn(min = 48.dp)
                .testTag("shifts.swap.checkSubmission"),
            enabled = !checking,
            fullWidth = false,
            textStyle = MaterialTheme.typography.titleMedium,
            horizontalPadding = spacing.lg,
            verticalPadding = spacing.sm,
            onClick = onCheck,
        )
    }
}
