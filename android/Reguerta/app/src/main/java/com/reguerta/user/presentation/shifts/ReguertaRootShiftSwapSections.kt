package com.reguerta.user.presentation.shifts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapRequestStatus
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import com.reguerta.user.presentation.root.ShiftSwapApplication
import com.reguerta.user.presentation.root.ShiftSwapAvailabilityCheck
import com.reguerta.user.presentation.root.ShiftSwapResponseInFlight
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaCard
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import com.reguerta.user.ui.theme.disabledActionContainerColor

@Composable
internal fun ShiftSwapRequestsSection(
    activity: VisibleShiftSwapActivity,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
    isUpdating: Boolean,
    cancellingRequestId: String?,
    confirmingApplication: ShiftSwapApplication?,
    sendingResponse: ShiftSwapResponseInFlight?,
    pendingAvailabilityChecks: Set<ShiftSwapAvailabilityCheck>,
    pendingApplicationChecks: Set<String>,
    onAccept: (String, String) -> Unit,
    onReject: (String, String) -> Unit,
    onCancel: (String) -> Unit,
    onConfirm: (String, ShiftSwapCandidate) -> Unit,
) {
    if (!activity.hasContent) return

    val spacing = ReguertaThemeTokens.spacing
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        ShiftSectionHeading(stringResource(R.string.shift_swap_requests_title))
        Text(
            text = stringResource(R.string.shift_swap_requests_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (activity.incoming.isNotEmpty()) {
            IncomingShiftSwapSection(
                title = stringResource(R.string.shift_swap_requests_incoming),
                pendingCandidates = activity.incoming,
                shifts = shifts,
                deliveryCalendarOverrides = deliveryCalendarOverrides,
                members = members,
                isUpdating = isUpdating,
                sendingResponse = sendingResponse,
                pendingAvailabilityChecks = pendingAvailabilityChecks,
                onAccept = onAccept,
                onReject = onReject,
            )
        }

        if (activity.availableResponses.isNotEmpty()) {
            RequesterResponsesSection(
                title = stringResource(R.string.shift_swap_requests_responses),
                responseOptions = activity.availableResponses,
                shifts = shifts,
                deliveryCalendarOverrides = deliveryCalendarOverrides,
                members = members,
                isUpdating = isUpdating,
                confirmingApplication = confirmingApplication,
                pendingApplicationChecks = pendingApplicationChecks,
                onConfirm = onConfirm,
            )
        }

        if (activity.waiting.isNotEmpty()) {
            WaitingShiftSwapSection(
                title = stringResource(R.string.shift_swap_requests_outgoing),
                requests = activity.waiting,
                shifts = shifts,
                deliveryCalendarOverrides = deliveryCalendarOverrides,
                isUpdating = isUpdating,
                cancellingRequestId = cancellingRequestId,
                onCancel = onCancel,
            )
        }

        if (activity.history.isNotEmpty()) {
            HistoryShiftSwapSection(
                title = stringResource(R.string.shift_swap_requests_history),
                requests = activity.history,
                shifts = shifts,
                deliveryCalendarOverrides = deliveryCalendarOverrides,
                members = members,
            )
        }
    }
}

@Composable
private fun <T> ShiftSwapCardGroup(
    title: String,
    entries: List<T>,
    key: (T) -> String,
    standardCardWidth: Dp = 180.dp,
    card: @Composable (T) -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        ShiftSwapCardGroupTitle(title)
        if (entries.size == 1) {
            card(entries.single())
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = spacing.md
                val cardWidth = shiftSwapCarouselCardWidth(maxWidth, gap, standardCardWidth)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    items(entries, key = key) { entry ->
                        Box(Modifier.width(cardWidth)) { card(entry) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftSwapCardGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun shiftSwapCarouselCardWidth(availableWidth: Dp, gap: Dp, standardCardWidth: Dp = 180.dp): Dp {
    val preferredWidth = if (LocalDensity.current.fontScale >= 1.3f) {
        ((availableWidth - gap) / 1.5f).coerceIn(maxOf(220.dp, standardCardWidth), 320.dp)
    } else {
        standardCardWidth
    }
    return preferredWidth.coerceAtMost(availableWidth)
}

@Composable
private fun IncomingShiftSwapSection(
    title: String,
    pendingCandidates: List<Pair<ShiftSwapRequest, ShiftSwapCandidate>>,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
    isUpdating: Boolean,
    sendingResponse: ShiftSwapResponseInFlight?,
    pendingAvailabilityChecks: Set<ShiftSwapAvailabilityCheck>,
    onAccept: (String, String) -> Unit,
    onReject: (String, String) -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    val acceptLabel = stringResource(R.string.shift_swap_request_accept_short)
    val rejectLabel = stringResource(R.string.shift_swap_request_reject_short)
    val disabledActionColor = MaterialTheme.colorScheme.disabledActionContainerColor
    val sendingLabel = stringResource(R.string.shift_swap_response_sending)
    val sendingDescription = stringResource(R.string.shift_swap_response_sending_accessibility)
    val sendingSemantics = Modifier.semantics {
        contentDescription = sendingDescription
        liveRegion = LiveRegionMode.Polite
    }
    val preferredButtonWidth = if (pendingCandidates.size == 1) 140.dp else 96.dp
    val actionTypography = MaterialTheme.typography.titleMedium
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val widestLabel = with(density) {
        maxOf(
            textMeasurer.measure(acceptLabel, style = actionTypography, maxLines = 1).size.width,
            textMeasurer.measure(rejectLabel, style = actionTypography, maxLines = 1).size.width,
        ).toDp()
    }
    ShiftSwapCardGroup(
        title = title,
        entries = pendingCandidates.sortedByDescending { it.first.requestedAtMillis },
        key = { (request, candidate) -> "${request.id}/${candidate.userId}/${candidate.shiftId}" },
        standardCardWidth = 240.dp,
    ) { (request, candidate) ->
        val canRespond = !isUpdating && pendingAvailabilityChecks.none { it.matches(request.id, candidate) }
        val sendingStatus = sendingResponse?.takeIf {
            isUpdating && it.requestId == request.id && it.candidate == candidate
        }?.status
        val isSendingAccept = sendingStatus == ShiftSwapResponseStatus.AVAILABLE
        val isSendingReject = sendingStatus == ShiftSwapResponseStatus.UNAVAILABLE
        val requestedShift = shifts.firstOrNull { it.id == request.requestedShiftId }
        val candidateShift = shifts.firstOrNull { it.id == candidate.shiftId }
        ReguertaCard(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = members.shiftSwapDisplayNameFor(request.requesterUserId),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(
                        R.string.shift_swap_request_incoming_shift_format,
                        requestedShift?.toShiftSwapDisplayLabel(request.requesterUserId, deliveryCalendarOverrides).orEmpty().ifBlank { request.requestedShiftId },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = stringResource(
                        R.string.shift_swap_request_offer_shift_format,
                        candidateShift?.toShiftSwapDisplayLabel(candidate.userId, deliveryCalendarOverrides).orEmpty().ifBlank { candidate.shiftId },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (request.reason.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.shift_swap_request_reason_format, request.reason),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val padding = spacing.xs
                    val widestVisibleLabel = if (sendingStatus == null) widestLabel else maxOf(
                        widestLabel,
                        with(density) {
                            textMeasurer.measure(sendingLabel, style = actionTypography, maxLines = 1).size.width.toDp()
                        },
                    )
                    val minButtonWidth = maxOf(48.dp, widestVisibleLabel + padding * 2)
                    val buttonWidth = with(density) {
                        val availableWidth = (constraints.maxWidth - spacing.md.roundToPx()) / 2
                        val preferredWidth = if (sendingStatus == null) preferredButtonWidth
                            else maxOf(preferredButtonWidth, minButtonWidth)
                        minOf(preferredWidth.roundToPx(), availableWidth).coerceAtLeast(0).toDp()
                    }
                    val stacksButtons = density.fontScale >= 1.3f || buttonWidth < minButtonWidth
                    val action = (if (stacksButtons) Modifier.fillMaxWidth() else Modifier.width(buttonWidth))
                        .heightIn(min = 48.dp)
                    FlowRow(
                        modifier = if (stacksButtons) Modifier.fillMaxWidth() else Modifier,
                        maxItemsInEachRow = if (stacksButtons) 1 else 2,
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReguertaButton(
                            label = if (isSendingAccept) sendingLabel else acceptLabel,
                            modifier = if (isSendingAccept) action.then(sendingSemantics) else action,
                            variant = ReguertaButtonVariant.PRIMARY,
                            textStyle = actionTypography,
                            horizontalPadding = padding,
                            verticalPadding = spacing.xs,
                            fullWidth = false,
                            enabled = canRespond,
                            disabledContainerColor = disabledActionColor,
                            onClick = { onAccept(request.id, candidate.shiftId) },
                        )
                        ReguertaButton(
                            label = if (isSendingReject) sendingLabel else rejectLabel,
                            modifier = if (isSendingReject) action.then(sendingSemantics) else action,
                            variant = ReguertaButtonVariant.SECONDARY,
                            textStyle = actionTypography,
                            horizontalPadding = padding,
                            verticalPadding = spacing.xs,
                            fullWidth = false,
                            enabled = canRespond,
                            disabledContainerColor = disabledActionColor,
                            onClick = { onReject(request.id, candidate.shiftId) },
                        )
                    }
                }
            }
        }
    }
}

private val requesterActionMinWidth = 140.dp

@Composable
private fun RequesterResponsesSection(
    title: String,
    responseOptions: List<ShiftSwapResponseOption>,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
    isUpdating: Boolean,
    confirmingApplication: ShiftSwapApplication?,
    pendingApplicationChecks: Set<String>,
    onConfirm: (String, ShiftSwapCandidate) -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    ShiftSwapCardGroup(
        title = title,
        entries = responseOptions.sortedByDescending { it.request.requestedAtMillis },
        key = { option -> "${option.request.id}/${option.candidate.userId}/${option.candidate.shiftId}" },
        standardCardWidth = 240.dp,
    ) { option ->
        val request = option.request
        val candidate = option.candidate
        val requestedShift = shifts.firstOrNull { it.id == request.requestedShiftId }
        val candidateShift = shifts.firstOrNull { it.id == candidate.shiftId }
        val isConfirming = isUpdating && confirmingApplication == ShiftSwapApplication(request.id, candidate)
        val labelRes = if (isConfirming) R.string.shift_swap_request_confirming else R.string.common_action_confirm
        val descriptionRes = if (isConfirming) R.string.shift_swap_request_confirming_accessibility
            else R.string.shift_swap_request_confirm
        val actionDescription = stringResource(descriptionRes)
        ReguertaCard(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = members.shiftSwapDisplayNameFor(candidate.userId),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(
                        R.string.shift_swap_request_confirm_before_after_format,
                        requestedShift?.toShiftSwapDisplayLabel(request.requesterUserId, deliveryCalendarOverrides).orEmpty().ifBlank { request.requestedShiftId },
                        candidateShift?.toShiftSwapDisplayLabel(candidate.userId, deliveryCalendarOverrides).orEmpty().ifBlank { candidate.shiftId },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                ReguertaButton(
                    label = stringResource(labelRes),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(min = requesterActionMinWidth)
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = actionDescription
                            if (isConfirming) liveRegion = LiveRegionMode.Polite
                        },
                    variant = ReguertaButtonVariant.PRIMARY,
                    textStyle = MaterialTheme.typography.titleMedium,
                    horizontalPadding = if (isConfirming) spacing.sm else spacing.lg,
                    verticalPadding = spacing.sm,
                    fullWidth = false,
                    enabled = !isUpdating && request.id !in pendingApplicationChecks,
                    disabledContainerColor = if (isConfirming) MaterialTheme.colorScheme.disabledActionContainerColor
                        else null,
                    onClick = { onConfirm(request.id, candidate) },
                )
            }
        }
    }
}

@Composable
private fun WaitingShiftSwapSection(
    title: String,
    requests: List<WaitingShiftSwapRequest>,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    isUpdating: Boolean,
    cancellingRequestId: String?,
    onCancel: (String) -> Unit,
) {
    val entries = requests.sortedByDescending { it.request.requestedAtMillis }
    val spacing = ReguertaThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        ShiftSwapCardGroupTitle(title)
        if (entries.size == 1) {
            WaitingShiftSwapCard(entries.single(), shifts, deliveryCalendarOverrides, isUpdating, cancellingRequestId, onCancel)
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cardWidth = shiftSwapCarouselCardWidth(maxWidth, spacing.md)
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    entries.forEach { entry ->
                        key(entry.request.id) {
                            WaitingShiftSwapCard(
                                entry, shifts, deliveryCalendarOverrides, isUpdating, cancellingRequestId, onCancel,
                                carouselWidth = cardWidth,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaitingShiftSwapCard(
    entry: WaitingShiftSwapRequest,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    isUpdating: Boolean,
    cancellingRequestId: String?,
    onCancel: (String) -> Unit,
    carouselWidth: Dp? = null,
) {
    val (request, eligibleCandidates, requestedShiftHasPassed) = entry
    val requestedShift = shifts.firstOrNull { it.id == request.requestedShiftId }
    val shiftLabel = requestedShift?.toShiftSwapDisplayLabel(request.requesterUserId, deliveryCalendarOverrides)
        ?: request.requestedShiftId
    val isCancelling = cancellingRequestId == request.id
    val labelRes = if (isCancelling) R.string.shift_swap_request_cancelling else R.string.common_action_cancel
    val cancelLabel = stringResource(labelRes)
    val cancelDescription = if (requestedShift == null) {
        if (isCancelling) cancelLabel else stringResource(R.string.shift_swap_request_cancel)
    } else {
        val descriptionRes = if (isCancelling) R.string.shift_swap_request_cancelling_for_shift
            else R.string.shift_swap_request_cancel_for_shift
        stringResource(descriptionRes, shiftLabel)
    }
    val responseStatus = when {
        requestedShiftHasPassed -> stringResource(R.string.shift_swap_requested_shift_passed_title)
        request.hasNoAvailableOrUnansweredCandidates(eligibleCandidates) ->
            stringResource(R.string.shift_swap_request_no_available_members)
        else -> {
            val recipientCount = request.candidates.distinctBy(ShiftSwapCandidate::userId).size
            pluralStringResource(R.plurals.shift_swap_request_waiting_count, recipientCount, recipientCount)
        }
    }
    val cardModifier = if (carouselWidth == null) Modifier else Modifier.width(carouselWidth).fillMaxHeight()
    val contentModifier = if (carouselWidth == null) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().fillMaxHeight()
    ReguertaCard(
        modifier = cardModifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Column(
            modifier = contentModifier,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = shiftLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = responseStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ReguertaButton(
                label = cancelLabel,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(min = requesterActionMinWidth)
                    .semantics {
                        contentDescription = cancelDescription
                        if (isCancelling) liveRegion = LiveRegionMode.Polite
                    },
                variant = ReguertaButtonVariant.SECONDARY,
                enabled = !isUpdating,
                disabledContainerColor = MaterialTheme.colorScheme.disabledActionContainerColor,
                horizontalPadding = if (isCancelling) ReguertaThemeTokens.spacing.md else null,
                fullWidth = false,
                onClick = { onCancel(request.id) },
            )
        }
    }
}

@Composable
private fun HistoryShiftSwapSection(
    title: String,
    requests: List<ShiftSwapRequest>,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
) {
    ShiftSwapCardGroup(
        title = title,
        entries = requests.sortedByDescending { it.requestedAtMillis },
        key = ShiftSwapRequest::id,
    ) { request ->
        ShiftSwapRequestHistoryItem(
            request = request,
            shift = shifts.firstOrNull { it.id == request.requestedShiftId },
            deliveryCalendarOverrides = deliveryCalendarOverrides,
            members = members,
        )
    }
}

@Composable
private fun ShiftSwapRequestHistoryItem(
    request: ShiftSwapRequest,
    shift: ShiftAssignment?,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
) {
    val spacing = ReguertaThemeTokens.spacing
    val requesterName = members.shiftSwapDisplayNameFor(request.requesterUserId)
    ReguertaCard(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = shift?.toShiftSwapDisplayLabel(request.requesterUserId, deliveryCalendarOverrides) ?: request.requestedShiftId,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.shift_swap_request_requested_by_format, requesterName),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = stringResource(
                    R.string.shift_swap_request_reason_format,
                    request.reason.ifBlank { stringResource(R.string.shift_swap_request_reason_empty) },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(request.status.labelRes()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
internal fun AppliedShiftSwapConfirmation(
    request: ShiftSwapRequest,
    shifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    members: List<Member>,
    currentMemberId: String?,
    onDismiss: (String) -> Unit,
) {
    val selectedId = request.selectedCandidateUserId?.takeIf {
        it.isNotBlank() && request.requesterUserId.isNotBlank() && it != request.requesterUserId
    }
    val newShiftId = selectedId?.let {
        when (currentMemberId) {
            request.requesterUserId -> request.selectedCandidateShiftId
            selectedId -> request.requestedShiftId
            else -> null
        }
    }
    val newShift = shifts.firstOrNull { it.id == newShiftId && it.id.isNotBlank() }?.let {
        stringResource(
            R.string.shift_swap_request_new_shift_format,
            it.effectiveDateMillis(deliveryCalendarOverrides).toLocalizedDateOnly(),
        )
    }
    val requesterName = members.knownShiftSwapDisplayName(request.requesterUserId)
    val outcome = selectedId?.let {
        appliedShiftSwapOutcome(request, currentMemberId, requesterName, it, members)
    }
    val message = listOfNotNull(newShift, outcome).joinToString("\n").ifEmpty {
        requesterName?.let { stringResource(R.string.shift_swap_request_requested_by_format, it) }.orEmpty()
    }
    val dismiss = { onDismiss(request.id) }
    key(request.id) {
        ReguertaDialog(
            type = ReguertaDialogType.INFO,
            title = stringResource(R.string.shift_swap_request_status_applied),
            message = message,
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
private fun appliedShiftSwapOutcome(
    request: ShiftSwapRequest,
    currentMemberId: String?,
    requesterName: String?,
    selectedId: String,
    members: List<Member>,
): String? {
    val selectedName = members.knownShiftSwapDisplayName(selectedId)
    return when (currentMemberId) {
        request.requesterUserId ->
            selectedName?.let { stringResource(R.string.shift_swap_request_swapped_with, it) }
        selectedId ->
            requesterName?.let { stringResource(R.string.shift_swap_request_swapped_with, it) }
        else -> if (requesterName != null && selectedName != null &&
            request.candidates.any { it.userId == currentMemberId }
        ) {
            stringResource(R.string.shift_swap_request_swapped_members, requesterName, selectedName)
        } else {
            null
        }
    }
}

private fun List<Member>.knownShiftSwapDisplayName(memberId: String): String? =
    firstOrNull { it.id == memberId }?.displayName?.trim()?.takeIf(String::isNotEmpty)

private fun List<Member>.shiftSwapDisplayNameFor(memberId: String): String =
    firstOrNull { member -> member.id == memberId }?.displayName ?: memberId
