package com.reguerta.user.presentation.shifts

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.MemberRole
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.notifications.NotificationAudience
import com.reguerta.user.domain.notifications.NotificationEvent
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftStatus
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapRequestStatus
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapResponse
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import com.reguerta.user.presentation.root.ShiftSwapTarget
import com.reguerta.user.domain.shifts.ShiftType
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@StringRes
internal fun ShiftType.labelRes(): Int = when (this) {
    ShiftType.DELIVERY -> R.string.shifts_type_delivery
    ShiftType.MARKET -> R.string.shifts_type_market
}

@StringRes
internal fun ShiftStatus.labelRes(): Int = when (this) {
    ShiftStatus.PLANNED -> R.string.shifts_status_planned
    ShiftStatus.SWAP_PENDING -> R.string.shifts_status_swap_pending
    ShiftStatus.CONFIRMED -> R.string.shifts_status_confirmed
}

internal fun ShiftAssignment.effectiveDateMillis(
    overrides: List<DeliveryCalendarOverride>,
    weekZone: ZoneId = ZoneId.systemDefault(),
): Long =
    if (type == ShiftType.DELIVERY) {
        overrides.firstOrNull { it.weekKey == dateMillis.toWeekKey(weekZone) }?.deliveryDateMillis ?: dateMillis
    } else {
        dateMillis
    }

fun ShiftAssignment.toSummaryLine(
    members: List<Member>,
    overrides: List<DeliveryCalendarOverride>,
): String = "${effectiveDateMillis(overrides).toLocalizedDateTime()} · ${assignedUserIds.toMemberNames(members)}"

@Composable
internal fun ShiftAssignment.leftBoardLines(overrides: List<DeliveryCalendarOverride>): List<ShiftBoardLine> = when (type) {
    ShiftType.DELIVERY -> {
        val localDate = effectiveDateMillis(overrides).toLocalDate()
        listOf(
            ShiftBoardLine(
                text = effectiveDateMillis(overrides).toWeekKey(),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            ShiftBoardLine(
                text = localDate.toLocalizedBoardDate(),
                style = MaterialTheme.typography.bodySmall,
            ),
        )
    }
    ShiftType.MARKET -> {
        val localDate = effectiveDateMillis(overrides).toLocalDate()
        listOf(
            ShiftBoardLine(
                text = localDate.toLocalizedMonthYearLabel(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            ShiftBoardLine(
                text = localDate.toLocalizedWeekdayLabel(),
                style = MaterialTheme.typography.labelMedium,
            ),
            ShiftBoardLine(
                text = localDate.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            ),
        )
    }
}

internal fun ShiftAssignment.primaryBoardNames(
    members: List<Member>,
    resolvedHelperUserId: String?,
): List<String> = when (type) {
    ShiftType.DELIVERY -> buildList {
        assignedUserIds.firstOrNull()?.let { add(members.displayNameFor(it)) }
        add(resolvedHelperUserId?.let { members.displayNameFor(it) } ?: "—")
    }.ifEmpty { listOf("—", "—") }
    ShiftType.MARKET -> assignedUserIds
        .map { memberId -> members.displayNameFor(memberId) }
        .let { names ->
            if (names.isEmpty()) {
                listOf("—", "—", "—")
            } else {
                (names + List(maxOf(0, 3 - names.size)) { "—" }).take(3)
            }
        }
}

internal fun List<ShiftAssignment>.resolvedHelperUserIdFor(shift: ShiftAssignment): String? {
    if (shift.type != ShiftType.DELIVERY) return null

    return asSequence()
        .filter { candidate ->
            candidate.type == ShiftType.DELIVERY && candidate.dateMillis > shift.dateMillis
        }
        .minByOrNull { candidate -> candidate.dateMillis }
        ?.assignedUserIds
        ?.firstOrNull()
}

internal fun ShiftAssignment.canBeRequestedBy(
    currentMemberId: String,
    overrides: List<DeliveryCalendarOverride>,
    nowMillis: Long,
): Boolean = canRequestSwapForAssignment(currentMemberId) && !hasStarted(overrides, nowMillis)

internal fun ShiftAssignment.hasStarted(overrides: List<DeliveryCalendarOverride>, nowMillis: Long): Boolean =
    effectiveDateMillis(overrides) <= nowMillis

internal fun List<ShiftAssignment>.hasShiftSwapResponseExpired(
    request: ShiftSwapRequest,
    candidate: ShiftSwapCandidate,
    overrides: List<DeliveryCalendarOverride>,
    nowMillis: Long,
    fallbackShifts: List<ShiftAssignment> = emptyList(),
): Boolean {
    fun hasStarted(shiftId: String): Boolean {
        val shift = firstOrNull { it.id == shiftId } ?: fallbackShifts.firstOrNull { it.id == shiftId }
        return shift?.hasStarted(overrides, nowMillis) == true
    }

    return hasStarted(request.requestedShiftId) || hasStarted(candidate.shiftId)
}

internal fun ShiftAssignment.canRequestSwapForAssignment(memberId: String): Boolean = when (type) {
    ShiftType.DELIVERY -> assignedUserIds.firstOrNull() == memberId
    ShiftType.MARKET -> memberId in assignedUserIds
}

internal fun ShiftAssignment.highlightedBoardNameIndex(
    currentMemberId: String,
    resolvedHelperUserId: String?,
): Int? = when (type) {
    ShiftType.DELIVERY -> when {
        assignedUserIds.firstOrNull() == currentMemberId -> 0
        resolvedHelperUserId == currentMemberId -> 1
        else -> null
    }
    ShiftType.MARKET -> assignedUserIds.indexOf(currentMemberId).takeIf { it >= 0 }
}

internal fun List<ShiftAssignment>.nextDeliveryLeadShift(
    memberId: String,
    overrides: List<DeliveryCalendarOverride>,
    nowMillis: Long,
): ShiftAssignment? =
    asSequence()
        .filter { shift ->
            shift.type == ShiftType.DELIVERY &&
                shift.assignedUserIds.firstOrNull() == memberId &&
                shift.isUpcomingEffectiveDay(overrides, nowMillis)
        }
        .minByOrNull { shift -> shift.effectiveDateMillis(overrides) }

internal fun List<ShiftAssignment>.nextDeliveryHelperShift(
    memberId: String,
    overrides: List<DeliveryCalendarOverride>,
    nowMillis: Long,
): ShiftAssignment? =
    nextDeliveryLeadShift(memberId, overrides, nowMillis)?.let { nextLeadShift ->
        asSequence()
            .filter { shift ->
                shift.type == ShiftType.DELIVERY && shift.dateMillis < nextLeadShift.dateMillis
            }
            .maxByOrNull { shift -> shift.dateMillis }
    }

internal fun List<ShiftAssignment>.nextMarketAssignedShift(
    memberId: String,
    overrides: List<DeliveryCalendarOverride>,
    nowMillis: Long,
): ShiftAssignment? =
    asSequence()
        .filter { shift ->
            shift.type == ShiftType.MARKET &&
                shift.assignedUserIds.contains(memberId) &&
                shift.isUpcomingEffectiveDay(overrides, nowMillis)
        }
        .minByOrNull { shift -> shift.effectiveDateMillis(overrides) }

internal data class ShiftBoardWindow(
    val highlightedShiftId: String?,
) {
    val targetShiftId: String?
        get() = highlightedShiftId

    fun highlights(shiftId: String): Boolean =
        shiftId == highlightedShiftId
}

internal fun List<ShiftAssignment>.shiftBoardWindow(
    overrides: List<DeliveryCalendarOverride>,
    nowMillis: Long,
): ShiftBoardWindow {
    val today = nowMillis.toLocalDate()
    val highlighted = filter { shift -> shift.effectiveDateMillis(overrides).toLocalDate() >= today }
        .minByOrNull { shift -> shift.effectiveDateMillis(overrides) }

    return ShiftBoardWindow(
        highlightedShiftId = highlighted?.id,
    )
}

internal data class ShiftSwapResponseOption(
    val request: ShiftSwapRequest,
    val candidate: ShiftSwapCandidate,
    val response: ShiftSwapResponse,
)

internal data class WaitingShiftSwapRequest(
    val request: ShiftSwapRequest,
    val eligibleCandidates: List<ShiftSwapCandidate>,
    val requestedShiftHasPassed: Boolean,
)

internal data class VisibleShiftSwapActivity(
    val incoming: List<Pair<ShiftSwapRequest, ShiftSwapCandidate>>,
    val availableResponses: List<ShiftSwapResponseOption>,
    val waiting: List<WaitingShiftSwapRequest>,
    val history: List<ShiftSwapRequest>,
) {
    val hasContent: Boolean
        get() = incoming.isNotEmpty() ||
            availableResponses.isNotEmpty() ||
            waiting.isNotEmpty() ||
            history.isNotEmpty()
}

internal fun List<ShiftAssignment>.excludesShiftSwapCandidate(candidate: ShiftSwapCandidate): Boolean =
    any { it.id == candidate.shiftId && candidate.userId !in it.assignedUserIds }

internal fun ShiftSwapRequest.canApplyShiftSwap(
    candidate: ShiftSwapCandidate,
    shifts: List<ShiftAssignment>,
    ineligibleTargets: Set<ShiftSwapTarget>,
): Boolean =
    ShiftSwapTarget.PassedRequestedShift(id) !in ineligibleTargets &&
        ShiftSwapTarget.Offer(id, candidate) !in ineligibleTargets &&
        ShiftSwapTarget.MemberOnRequest(id, candidate.userId) !in ineligibleTargets &&
        shifts.none { it.id == requestedShiftId && !it.isAssignedTo(requesterUserId) } &&
        shifts.none { it.id == candidate.shiftId && !it.isAssignedTo(candidate.userId) }

private const val DELIVERY_SWAP_LEAD_TIME_MILLIS = 14L * 24L * 60L * 60L * 1_000L

internal fun ShiftSwapRequest.hasRequestedShiftPassed(shifts: List<ShiftAssignment>, nowMillis: Long): Boolean =
    shifts.firstOrNull { it.id == requestedShiftId }?.let { it.dateMillis < nowMillis } == true

internal fun ShiftSwapRequest.applicationShiftType(
    candidate: ShiftSwapCandidate,
    shifts: List<ShiftAssignment>,
): ShiftType? = shifts.firstOrNull { it.id == requestedShiftId }?.type
    ?: shifts.firstOrNull { it.id == candidate.shiftId }?.type

internal fun ShiftSwapRequest.isOfferedShiftExpired(
    candidate: ShiftSwapCandidate,
    shifts: List<ShiftAssignment>,
    nowMillis: Long,
): Boolean {
    val requestedShift = shifts.firstOrNull { it.id == requestedShiftId }
    val offeredShift = shifts.firstOrNull { it.id == candidate.shiftId } ?: return false
    val type = requestedShift?.type ?: offeredShift.type
    val leadTime = if (type == ShiftType.DELIVERY) DELIVERY_SWAP_LEAD_TIME_MILLIS else 0L
    return nowMillis > Long.MAX_VALUE - leadTime || offeredShift.dateMillis < nowMillis + leadTime
}

internal fun List<ShiftSwapRequest>.visibleShiftSwapActivity(
    currentMemberId: String?,
    dismissedRequestIds: Set<String>,
    shifts: List<ShiftAssignment>,
    nowMillis: Long,
    ineligibleTargets: Set<ShiftSwapTarget> = emptySet(),
    closedRequestIds: Set<String> = emptySet(),
    requestedNowMillis: Long = nowMillis,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride> = emptyList(),
): VisibleShiftSwapActivity {
    if (currentMemberId == null) {
        return VisibleShiftSwapActivity(
            incoming = emptyList(),
            availableResponses = emptyList(),
            waiting = emptyList(),
            history = emptyList(),
        )
    }

    val openRequests = filter { request ->
        request.status == ShiftSwapRequestStatus.OPEN && request.id !in closedRequestIds
    }
    val incoming = openRequests.flatMap { request ->
        request.candidates
            .filter { candidate -> candidate.userId == currentMemberId }
            .filter { candidate ->
                ShiftSwapTarget.Offer(request.id, candidate) !in ineligibleTargets &&
                    !shifts.excludesShiftSwapCandidate(candidate) &&
                    request.responses.none { response ->
                        response.userId == candidate.userId && response.shiftId == candidate.shiftId
                    }
            }
            .map { candidate -> request to candidate }
    }
    val requesterOpen = openRequests.filter { it.requesterUserId == currentMemberId }
    val availableResponses = mutableListOf<ShiftSwapResponseOption>()
    val waiting = mutableListOf<WaitingShiftSwapRequest>()
    requesterOpen.forEach { request ->
        val rejectedAsPassed = ShiftSwapTarget.PassedRequestedShift(request.id) in ineligibleTargets
        val rawDateHasPassed = request.hasRequestedShiftPassed(shifts, nowMillis)
        val displayedShiftHasStarted = shifts.firstOrNull { it.id == request.requestedShiftId }
            ?.hasStarted(deliveryCalendarOverrides, requestedNowMillis) == true
        if (rejectedAsPassed || rawDateHasPassed || displayedShiftHasStarted) {
            waiting += WaitingShiftSwapRequest(
                request, emptyList(), requestedShiftHasPassed = rejectedAsPassed || displayedShiftHasStarted,
            )
            return@forEach
        }
        val eligibleCandidates = request.candidates.filter {
            request.canApplyShiftSwap(it, shifts, ineligibleTargets) && !request.isOfferedShiftExpired(it, shifts, nowMillis)
        }
        val responses = request.shiftSwapAvailableResponses().mapNotNull { response ->
            val candidate = eligibleCandidates.firstOrNull {
                it.userId == response.userId && it.shiftId == response.shiftId
            }
            candidate?.let { ShiftSwapResponseOption(request, it, response) }
        }
        if (responses.isEmpty()) {
            waiting += WaitingShiftSwapRequest(
                request,
                eligibleCandidates.filterNot(shifts::excludesShiftSwapCandidate),
                requestedShiftHasPassed = false,
            )
        } else {
            availableResponses += responses
        }
    }
    val history = filter { request ->
        request.status != ShiftSwapRequestStatus.OPEN &&
            request.id !in dismissedRequestIds &&
            (request.requesterUserId == currentMemberId ||
                request.candidates.any { candidate -> candidate.userId == currentMemberId })
    }

    return VisibleShiftSwapActivity(
        incoming = incoming,
        availableResponses = availableResponses,
        waiting = waiting,
        history = history,
    )
}

internal fun List<ShiftSwapRequest>.blockedShiftSwapRequestShiftIds(
    currentMemberId: String?,
    acknowledgedCreates: Map<String, String>,
): Set<String> = buildSet {
    addAll(acknowledgedCreates.values)
    if (currentMemberId != null) {
        this@blockedShiftSwapRequestShiftIds
            .filter { request ->
                request.requesterUserId == currentMemberId &&
                    request.status == ShiftSwapRequestStatus.OPEN
            }
            .mapTo(this) { request -> request.requestedShiftId }
    }
}

internal fun ShiftSwapRequest.shiftSwapAvailableResponses(): List<ShiftSwapResponse> =
    responses.filter { it.status == ShiftSwapResponseStatus.AVAILABLE }

internal fun ShiftSwapRequest.hasNoAvailableOrUnansweredCandidates(
    eligibleCandidates: List<ShiftSwapCandidate> = candidates,
): Boolean =
    eligibleCandidates.all { candidate ->
        responses.any { response ->
            response.status == ShiftSwapResponseStatus.UNAVAILABLE &&
                response.userId == candidate.userId && response.shiftId == candidate.shiftId
        }
    }

private fun List<String>.toMemberNames(members: List<Member>): String =
    map { memberId -> members.displayNameFor(memberId) }
        .joinToString(separator = ", ")
        .ifBlank { "—" }

private fun List<Member>.displayNameFor(memberId: String): String =
    firstOrNull { member -> member.id == memberId }?.displayName ?: memberId

@StringRes
internal fun ShiftSwapRequestStatus.labelRes(): Int = when (this) {
    ShiftSwapRequestStatus.OPEN -> R.string.shift_swap_request_status_open
    ShiftSwapRequestStatus.CANCELLED -> R.string.shift_swap_request_status_cancelled
    ShiftSwapRequestStatus.APPLIED -> R.string.shift_swap_request_status_applied
}

internal fun ShiftBoardSegment.toShiftType(): ShiftType = when (this) {
    ShiftBoardSegment.DELIVERY -> ShiftType.DELIVERY
    ShiftBoardSegment.MARKET -> ShiftType.MARKET
}

private fun Long.toLocalDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(this)
        .atZone(zone)
        .toLocalDate()

internal fun Long.toWeekKey(zone: ZoneId = ZoneId.systemDefault()): String {
    val localDate = toLocalDate(zone)
    val weekFields = WeekFields.ISO
    val week = localDate.get(weekFields.weekOfWeekBasedYear())
    val year = localDate.get(weekFields.weekBasedYear())
    return String.format(Locale.US, "%04d-W%02d", year, week)
}

private fun LocalDate.toLocalizedBoardDate(): String {
    val locale = Locale.getDefault()
    val weekday = dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').toTitleCase(locale)
    val month = month.getDisplayName(TextStyle.SHORT, locale).trimEnd('.')
    return "$weekday $dayOfMonth $month"
}

private fun ShiftAssignment.isUpcomingEffectiveDay(
    overrides: List<DeliveryCalendarOverride>,
    nowMillis: Long,
): Boolean =
    effectiveDateMillis(overrides).toLocalDate() >= nowMillis.toLocalDate()

private fun LocalDate.toLocalizedMonthYearLabel(): String {
    val locale = Locale.getDefault()
    val monthLabel = month
        .getDisplayName(TextStyle.SHORT, locale)
        .trimEnd('.')
        .take(3)
        .toTitleCase(locale)
    return "$monthLabel $year"
}

private fun LocalDate.toLocalizedWeekdayLabel(): String {
    val locale = Locale.getDefault()
    return dayOfWeek.getDisplayName(TextStyle.FULL, locale).toTitleCase(locale)
}

private fun String.toTitleCase(locale: Locale): String =
    replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

fun NotificationAudience.labelRes(): Int =
    when (this) {
        NotificationAudience.ALL -> R.string.notifications_target_all
        NotificationAudience.MEMBERS -> R.string.notifications_target_members
        NotificationAudience.PRODUCERS -> R.string.notifications_target_producers
        NotificationAudience.ADMINS -> R.string.notifications_target_admins
    }

fun NotificationEvent.audienceLabelRes(): Int =
    when {
        target == "all" -> R.string.notifications_target_all
        target == "users" -> R.string.notifications_target_users
        segmentType == "role" && targetRole == MemberRole.MEMBER -> R.string.notifications_target_members
        segmentType == "role" && targetRole == MemberRole.PRODUCER -> R.string.notifications_target_producers
        segmentType == "role" && targetRole == MemberRole.ADMIN -> R.string.notifications_target_admins
        else -> R.string.notifications_target_all
    }

fun Long.toLocalizedDateTime(): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(java.util.Date(this))

fun Long.toNotificationDateLabel(): String =
    SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(java.util.Date(this))

internal fun Long.toLocalizedDateOnly(zone: ZoneId = ZoneId.systemDefault()): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM)
        .apply { timeZone = java.util.TimeZone.getTimeZone(zone) }
        .format(java.util.Date(this))

internal fun Long.toShortDateOnly(): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(java.util.Date(this))

internal fun ShiftAssignment.toShiftSwapDisplayLabel(
    memberId: String?,
    overrides: List<DeliveryCalendarOverride>,
): String = effectiveDateMillis(overrides).toLocalizedDateOnly()
