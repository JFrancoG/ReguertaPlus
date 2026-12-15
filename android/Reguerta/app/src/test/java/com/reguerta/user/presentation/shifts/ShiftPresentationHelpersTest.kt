package com.reguerta.user.presentation.shifts

import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftStatus
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.presentation.root.ShiftSwapTarget
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapRequestStatus
import com.reguerta.user.domain.shifts.ShiftSwapResponse
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import com.reguerta.user.domain.shifts.ShiftType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftPresentationHelpersTest {
    private val zone = ZoneId.of("Europe/Madrid")

    @Test
    fun nextShiftHelpersResolveDeliveryRolesAndMarketAssignment() {
        val memberId = "member_1"
        val shifts = listOf(
            deliveryShift(
                id = "helper_for_next_lead",
                date = LocalDate.of(2026, 5, 1),
                assignedUserIds = listOf("member_2"),
            ),
            deliveryShift(
                id = "next_lead",
                date = LocalDate.of(2026, 5, 8),
                assignedUserIds = listOf(memberId),
            ),
            deliveryShift(
                id = "following_delivery",
                date = LocalDate.of(2026, 5, 15),
                assignedUserIds = listOf("member_2"),
            ),
            marketShift(
                id = "next_market",
                date = LocalDate.of(2026, 5, 10),
                assignedUserIds = listOf("member_3", memberId),
            ),
        )
        val nowMillis = millis(LocalDate.of(2026, 5, 2))

        assertEquals("next_lead", shifts.nextDeliveryLeadShift(memberId, emptyList(), nowMillis)?.id)
        assertEquals("helper_for_next_lead", shifts.nextDeliveryHelperShift(memberId, emptyList(), nowMillis)?.id)
        assertEquals("next_market", shifts.nextMarketAssignedShift(memberId, emptyList(), nowMillis)?.id)
    }

    @Test
    fun nextDeliveryHelperStaysPairedWithFollowingLeadAfterHelperDate() {
        val memberId = "nohemi"
        val helperDelivery = deliveryShift(
            id = "delivery_2026_w28",
            date = LocalDate.of(2026, 7, 8),
            assignedUserIds = listOf("mercedes"),
        )
        val leadDelivery = deliveryShift(
            id = "delivery_2026_w29",
            date = LocalDate.of(2026, 7, 15),
            assignedUserIds = listOf(memberId),
        )
        val shifts = listOf(helperDelivery, leadDelivery)
        val nowMillis = millis(LocalDate.of(2026, 7, 10)) + 15L * 60L * 60L * 1_000L

        assertEquals("delivery_2026_w28", shifts.nextDeliveryHelperShift(memberId, emptyList(), nowMillis)?.id)
        assertEquals("delivery_2026_w29", shifts.nextDeliveryLeadShift(memberId, emptyList(), nowMillis)?.id)
    }

    @Test
    fun deliveryBoardDerivesHelperFromFollowingLeadInsteadOfStoredHelper() {
        val helperDelivery = deliveryShift(
            id = "delivery_2026_w29",
            date = LocalDate.of(2026, 7, 15),
            assignedUserIds = listOf("nohemi"),
            helperUserId = "stale_helper",
        )
        val followingLead = deliveryShift(
            id = "delivery_2026_w30",
            date = LocalDate.of(2026, 7, 22),
            assignedUserIds = listOf("pedro"),
            helperUserId = "stale_last_helper",
        )
        val shifts = listOf(helperDelivery, followingLead)

        val resolvedHelperUserId = shifts.resolvedHelperUserIdFor(helperDelivery)

        assertEquals("pedro", resolvedHelperUserId)
        assertEquals(1, helperDelivery.highlightedBoardNameIndex("pedro", resolvedHelperUserId))
        assertEquals(null, shifts.resolvedHelperUserIdFor(followingLead))
    }

    @Test
    fun nextShiftHelpersAndBoardWindowUseDeliveryOverrides() {
        val memberId = "member_1"
        val shiftedDelivery = deliveryShift(
            id = "shifted_delivery",
            date = LocalDate.of(2026, 5, 6),
            assignedUserIds = listOf(memberId),
        )
        val previousDelivery = deliveryShift(
            id = "previous_delivery",
            date = LocalDate.of(2026, 4, 29),
            assignedUserIds = listOf("member_2"),
        )
        val override = DeliveryCalendarOverride(
            weekKey = shiftedDelivery.dateMillis.toWeekKey(),
            deliveryDateMillis = millis(LocalDate.of(2026, 5, 12)),
            ordersBlockedDateMillis = millis(LocalDate.of(2026, 5, 13)),
            ordersOpenAtMillis = millis(LocalDate.of(2026, 5, 14)),
            ordersCloseAtMillis = millis(LocalDate.of(2026, 5, 17)),
            updatedBy = "admin",
            updatedAtMillis = 10,
        )
        val shifts = listOf(previousDelivery, shiftedDelivery)
        val nowMillis = millis(LocalDate.of(2026, 5, 8))

        assertEquals("shifted_delivery", shifts.nextDeliveryLeadShift(memberId, listOf(override), nowMillis)?.id)
        assertTrue(shiftedDelivery.canBeRequestedBy(memberId, listOf(override), override.deliveryDateMillis - 1))
        assertFalse(shiftedDelivery.canBeRequestedBy(memberId, listOf(override), override.deliveryDateMillis))
        assertFalse(shiftedDelivery.canBeRequestedBy("member_2", listOf(override), nowMillis))

        val window = shifts.shiftBoardWindow(
            overrides = listOf(override),
            nowMillis = nowMillis,
        )
        assertEquals("shifted_delivery", window.highlightedShiftId)
        assertFalse(window.highlights("previous_delivery"))
        assertTrue(window.highlights("shifted_delivery"))
        assertEquals("shifted_delivery", window.targetShiftId)

        val todayDelivery = deliveryShift(
            id = "today_delivery",
            date = LocalDate.of(2026, 5, 8),
            assignedUserIds = listOf(memberId),
        )
        val tomorrowDelivery = deliveryShift(
            id = "tomorrow_delivery",
            date = LocalDate.of(2026, 5, 9),
            assignedUserIds = listOf(memberId),
        )
        val todayWindow = listOf(todayDelivery, tomorrowDelivery).shiftBoardWindow(
            overrides = emptyList(),
            nowMillis = millis(LocalDate.of(2026, 5, 8)) + 15L * 60L * 60L * 1_000L,
        )
        assertEquals("today_delivery", todayWindow.highlightedShiftId)
        assertTrue(todayWindow.highlights("today_delivery"))
        assertFalse(todayWindow.highlights("tomorrow_delivery"))
    }

    @Test
    fun visibleShiftSwapActivityIncludesAllTypesAndSkipsDismissedEmptyState() {
        val memberId = "member_1"
        val incoming = shiftSwapRequest(
            id = "incoming",
            requesterUserId = "member_2",
            requestedShiftId = "delivery_1",
            candidates = listOf(ShiftSwapCandidate(userId = memberId, shiftId = "delivery_2")),
        )
        val waiting = shiftSwapRequest(
            id = "waiting",
            requesterUserId = memberId,
            requestedShiftId = "market_1",
            candidates = listOf(ShiftSwapCandidate(userId = "member_3", shiftId = "market_2")),
        )
        val response = shiftSwapRequest(
            id = "response",
            requesterUserId = memberId,
            requestedShiftId = "delivery_3",
            candidates = listOf(ShiftSwapCandidate(userId = "member_4", shiftId = "delivery_4")),
            responses = listOf(
                ShiftSwapResponse(
                    userId = "member_4",
                    shiftId = "delivery_4",
                    status = ShiftSwapResponseStatus.AVAILABLE,
                    respondedAtMillis = 20,
                ),
            ),
        )
        val dismissedHistory = shiftSwapRequest(
            id = "dismissed_history",
            requesterUserId = memberId,
            requestedShiftId = "market_3",
            candidates = emptyList(),
            status = ShiftSwapRequestStatus.APPLIED,
        )
        val unrelatedHistory = shiftSwapRequest(
            id = "unrelated_history",
            requesterUserId = "member_5",
            requestedShiftId = "market_4",
            candidates = listOf(ShiftSwapCandidate(userId = "member_6", shiftId = "market_5")),
            status = ShiftSwapRequestStatus.APPLIED,
        )

        val activity = listOf(incoming, waiting, response, dismissedHistory, unrelatedHistory).visibleShiftSwapActivity(
            currentMemberId = memberId,
            dismissedRequestIds = setOf("dismissed_history"),
            shifts = emptyList(),
            nowMillis = 0L,
        )

        assertTrue(activity.hasContent)
        assertEquals(listOf("incoming"), activity.incoming.map { it.first.id })
        assertEquals(listOf("response"), activity.availableResponses.map { it.request.id })
        assertEquals(listOf("waiting"), activity.waiting.map { it.request.id })
        assertTrue(activity.history.isEmpty())
        assertFalse(
            listOf(dismissedHistory).visibleShiftSwapActivity(
                currentMemberId = memberId,
                dismissedRequestIds = setOf("dismissed_history"),
                shifts = emptyList(),
                nowMillis = 0L,
            ).hasContent,
        )
    }

    @Test
    fun unrelatedOutgoingAndHistoricalRequestsSurviveIncomingIneligibility() {
        val memberId = "ana"
        val blocked = ShiftSwapCandidate(memberId, "blocked")
        val reassigned = ShiftSwapCandidate(memberId, "reassigned")
        val unknown = ShiftSwapCandidate(memberId, "unknown")
        val incoming = shiftSwapRequest(
            id = "incoming",
            requesterUserId = "marta",
            requestedShiftId = "requester-shift",
            candidates = listOf(blocked, reassigned, unknown),
        )
        val otherIncoming = incoming.copy(id = "other")
        val history = incoming.copy(id = "history", status = ShiftSwapRequestStatus.CANCELLED)
        val outgoing = incoming.copy(
            id = "outgoing",
            requesterUserId = memberId,
            candidates = listOf(reassigned.copy(userId = "luisa")),
            responses = listOf(ShiftSwapResponse("luisa", reassigned.shiftId, ShiftSwapResponseStatus.AVAILABLE, 1L)),
        )
        val date = LocalDate.of(2027, 9, 15)
        val activity = listOf(incoming, otherIncoming, outgoing, history).visibleShiftSwapActivity(
            currentMemberId = memberId,
            dismissedRequestIds = emptySet(),
            shifts = listOf(
                deliveryShift(blocked.shiftId, date, assignedUserIds = listOf(memberId)),
                deliveryShift(reassigned.shiftId, date, assignedUserIds = listOf("luisa")).copy(helperUserId = memberId),
            ),
            nowMillis = 0L,
            ineligibleTargets = setOf(ShiftSwapTarget.Offer(incoming.id, blocked)),
        )
        assertEquals(listOf(incoming to unknown, otherIncoming to blocked, otherIncoming to unknown), activity.incoming)
        assertEquals(listOf(outgoing), activity.availableResponses.map { it.request })
        assertEquals(listOf(history), activity.history)
    }

    @Test
    fun outgoingChoicesFollowLoadedAssignmentsAndKeepTheOriginalRequestWhenWaiting() {
        val memberId = "marta"
        val ana = ShiftSwapCandidate("ana", "ana-shift")
        val pablo = ShiftSwapCandidate("pablo", "pablo-shift")
        val pending = ShiftSwapCandidate("lola", "lola-shift")
        val offered = ShiftSwapResponse(ana.userId, ana.shiftId, ShiftSwapResponseStatus.AVAILABLE, 1L)
        val alsoOffered = offered.copy(userId = pablo.userId, shiftId = pablo.shiftId)
        val request = shiftSwapRequest(
            id = "outgoing",
            requesterUserId = memberId,
            requestedShiftId = "requested",
            candidates = listOf(ana, pablo, pending),
            responses = listOf(offered, alsoOffered),
        )
        val date = LocalDate.of(2027, 9, 15)
        val requested = deliveryShift(request.requestedShiftId, date, assignedUserIds = listOf("luisa"))
            .copy(helperUserId = memberId)
        val anaShift = deliveryShift(ana.shiftId, date, assignedUserIds = listOf("luisa"))
        val pabloShift = deliveryShift(pablo.shiftId, date, assignedUserIds = listOf("luisa")).copy(helperUserId = pablo.userId)
        val blocked = ShiftSwapTarget.Offer(request.id, pablo)

        val activity = listOf(request).visibleShiftSwapActivity(memberId, emptySet(), listOf(requested, anaShift, pabloShift), nowMillis = 0L)
        assertEquals(listOf(pablo), activity.availableResponses.map { it.candidate })
        assertTrue(activity.waiting.isEmpty())

        val waiting = listOf(request).visibleShiftSwapActivity(
            memberId,
            emptySet(),
            listOf(requested, anaShift, pabloShift),
            nowMillis = 0L,
            ineligibleTargets = setOf(blocked),
        ).waiting.single()
        assertEquals(request, waiting.request)
        assertEquals(listOf(pending), waiting.eligibleCandidates)
        assertFalse(waiting.request.hasNoAvailableOrUnansweredCandidates(waiting.eligibleCandidates))

        val waitingWithoutPending = listOf(request).visibleShiftSwapActivity(
            memberId,
            emptySet(),
            listOf(
                requested,
                anaShift,
                pabloShift,
                deliveryShift(pending.shiftId, date, assignedUserIds = listOf("luisa")).copy(helperUserId = pending.userId),
            ),
            nowMillis = 0L,
            ineligibleTargets = setOf(blocked),
        ).waiting.single()
        assertTrue(waitingWithoutPending.eligibleCandidates.isEmpty())
        assertTrue(waitingWithoutPending.request.hasNoAvailableOrUnansweredCandidates(waitingWithoutPending.eligibleCandidates))

        val allClosed = listOf(request).visibleShiftSwapActivity(
            memberId,
            emptySet(),
            listOf(requested.copy(helperUserId = null), anaShift, pabloShift),
            nowMillis = 0L,
        ).waiting.single()
        assertEquals(request, allClosed.request)
        assertTrue(allClosed.eligibleCandidates.isEmpty())
        assertTrue(allClosed.request.hasNoAvailableOrUnansweredCandidates(allClosed.eligibleCandidates))
    }

    @Test
    fun inactiveParticipantExcludesTheirOffersOnlyWithinTheAffectedRequest() {
        val ana = ShiftSwapCandidate("ana", "first")
        val otherDate = ana.copy(shiftId = "second")
        val paula = ShiftSwapCandidate("paula", "third")
        val candidates = listOf(ana, otherDate, paula)
        val request = shiftSwapRequest(
            id = "target",
            requesterUserId = "marta",
            requestedShiftId = "requested",
            candidates = candidates,
            responses = candidates.map { ShiftSwapResponse(it.userId, it.shiftId, ShiftSwapResponseStatus.AVAILABLE, 1L) },
        )
        val otherRequest = request.copy(id = "other")
        val blocked = ShiftSwapTarget.MemberOnRequest(request.id, ana.userId)
        val activity = listOf(request, otherRequest).visibleShiftSwapActivity(
            "marta", emptySet(), emptyList(), nowMillis = 0L, ineligibleTargets = setOf(blocked),
        )
        assertEquals(
            listOf(request to paula, otherRequest to ana, otherRequest to otherDate, otherRequest to paula),
            activity.availableResponses.map { it.request to it.candidate },
        )
        assertTrue(activity.waiting.isEmpty())

        val onlyAna = request.copy(candidates = listOf(ana, otherDate))
        val waiting = listOf(onlyAna).visibleShiftSwapActivity(
            "marta", emptySet(), emptyList(), nowMillis = 0L, ineligibleTargets = setOf(blocked),
        ).waiting.single()
        assertEquals(onlyAna, waiting.request)
        assertTrue(waiting.eligibleCandidates.isEmpty())
    }

    @Test
    fun requesterOfferUsesRawLeadTimeAndKeepsTheOriginalRequestWhenTheOfferExpires() {
        val ana = ShiftSwapCandidate("ana", "offered")
        val marta = "marta"
        val response = ShiftSwapResponse(ana.userId, ana.shiftId, ShiftSwapResponseStatus.AVAILABLE, 1L)
        val request = shiftSwapRequest(
            id = "target",
            requesterUserId = marta,
            requestedShiftId = "requested",
            candidates = listOf(ana),
            responses = listOf(response),
        )
        val day = LocalDate.of(2027, 9, 1)
        val now = millis(day) + java.time.Duration.ofHours(12).toMillis()
        val leadTime = java.time.Duration.ofDays(14).toMillis()
        for (type in ShiftType.entries) {
            val requested = deliveryShift(request.requestedShiftId, day, assignedUserIds = listOf(marta))
                .copy(type = type, dateMillis = now + 60_000L)
            val limit = if (type == ShiftType.DELIVERY) now + leadTime else now
            val offered = deliveryShift(ana.shiftId, day, assignedUserIds = listOf(ana.userId))
                .copy(type = type, dateMillis = limit)
            val exactlyEligible = listOf(request).visibleShiftSwapActivity(marta, emptySet(), listOf(requested, offered), now)
            assertEquals(listOf(ana), exactlyEligible.availableResponses.map { it.candidate })

            val expired = offered.copy(dateMillis = limit - 1L)
            val activity = listOf(request).visibleShiftSwapActivity(marta, emptySet(), listOf(requested, expired), now)
            assertTrue(activity.availableResponses.isEmpty())
            assertEquals(request, activity.waiting.single().request)
            assertTrue(activity.waiting.single().eligibleCandidates.isEmpty())
            assertTrue(request.isOfferedShiftExpired(ana, listOf(expired), now))
            assertFalse(request.isOfferedShiftExpired(ana, listOf(requested), now))

            val alternative = ShiftSwapCandidate("paula", "alternative")
            val otherShift = offered.copy(id = alternative.shiftId, assignedUserIds = listOf(alternative.userId))
            val withAlternative = request.copy(
                candidates = listOf(ana, alternative),
                responses = listOf(response, response.copy(userId = alternative.userId, shiftId = alternative.shiftId)),
            )
            val active = listOf(withAlternative).visibleShiftSwapActivity(marta, emptySet(), listOf(requested, expired, otherShift), now)
            assertEquals(listOf(alternative), active.availableResponses.map { it.candidate })
            assertEquals(
                type == ShiftType.DELIVERY,
                request.isOfferedShiftExpired(ana, listOf(offered.copy(dateMillis = Long.MAX_VALUE)), Long.MAX_VALUE),
            )

            val requestedPast = requested.copy(dateMillis = now - 1L)
            assertFalse(request.isOfferedShiftExpired(ana, listOf(requestedPast, offered), now))
            assertTrue(request.isOfferedShiftExpired(ana, listOf(requestedPast, expired), now))
            val unresponded = request.copy(responses = emptyList())
            val incoming = listOf(unresponded).visibleShiftSwapActivity(ana.userId, emptySet(), listOf(requested, expired), now)
            assertEquals(listOf(unresponded to ana), incoming.incoming)
        }
        assertEquals(null, request.applicationShiftType(ana, emptyList()))
        assertFalse(request.isOfferedShiftExpired(ana, emptyList(), now))
    }

    @Test
    fun aPassedRequestedShiftRemovesAllItsOffersButKeepsTheRequestOpenAndIncomingResponsesUnaffected() {
        val candidates = listOf(ShiftSwapCandidate("ana", "offered"), ShiftSwapCandidate("paula", "alternative"))
        val marta = "marta"
        val request = shiftSwapRequest(
            id = "target",
            requesterUserId = marta,
            requestedShiftId = "requested",
            candidates = candidates,
            responses = candidates.map { ShiftSwapResponse(it.userId, it.shiftId, ShiftSwapResponseStatus.AVAILABLE, 1L) },
        )
        val other = request.copy(id = "other", requestedShiftId = "other-shift")
        val day = LocalDate.of(2027, 9, 8)
        val requested = deliveryShift(request.requestedShiftId, day, assignedUserIds = listOf(marta))
        val shifts = listOf(requested) + candidates.map {
            deliveryShift(it.shiftId, day.plusWeeks(3), assignedUserIds = listOf(it.userId))
        }
        val before = listOf(request).visibleShiftSwapActivity(marta, emptySet(), shifts, requested.dateMillis - 1L)
        assertEquals(candidates, before.availableResponses.map { it.candidate })
        val atStart = listOf(request, other).visibleShiftSwapActivity(marta, emptySet(), shifts, requested.dateMillis)
        assertEquals(candidates, atStart.availableResponses.map { it.candidate })
        assertTrue(atStart.availableResponses.all { it.request == other })
        assertEquals(WaitingShiftSwapRequest(request, emptyList(), requestedShiftHasPassed = true), atStart.waiting.single())

        val marker = setOf(ShiftSwapTarget.PassedRequestedShift(request.id))
        val partialBoard = shifts - requested
        val stillOpen = listOf(request).visibleShiftSwapActivity(marta, emptySet(), partialBoard, requested.dateMillis)
        assertEquals(candidates, stillOpen.availableResponses.map { it.candidate })
        val rejected = listOf(request).visibleShiftSwapActivity(marta, emptySet(), partialBoard, requested.dateMillis, marker)
        assertTrue(rejected.availableResponses.isEmpty())
        assertEquals(atStart.waiting, rejected.waiting)

        val cancelled = request.copy(status = ShiftSwapRequestStatus.CANCELLED)
        val afterCancellation = listOf(cancelled).visibleShiftSwapActivity(
            marta, emptySet(), partialBoard, requested.dateMillis, marker,
        )
        assertEquals(listOf(cancelled), afterCancellation.history)
        assertTrue(afterCancellation.waiting.isEmpty())
        val incoming = request.copy(responses = emptyList())
        assertEquals(
            listOf(incoming to candidates.first()),
            listOf(incoming).visibleShiftSwapActivity(
                "ana", emptySet(), shifts, requested.dateMillis + 1, marker,
            ).incoming,
        )
    }

    @Test
    fun requesterEligibilityUsesTheEffectiveStartAndPreservesTheStoredDateBarrier() {
        val marta = "marta"
        val ana = ShiftSwapCandidate("ana", "offered")
        val day = LocalDate.of(2027, 9, 8)
        val requested = deliveryShift("requested", day, assignedUserIds = listOf(marta))
        val offered = deliveryShift(ana.shiftId, day.plusWeeks(3), assignedUserIds = listOf(ana.userId))
        val shifts = listOf(requested, offered)
        val request = shiftSwapRequest("swap", marta, requested.id, candidates = listOf(ana))
        val laterStart = requested.dateMillis + 3_600_000L
        val override = DeliveryCalendarOverride(
            weekKey = requested.dateMillis.toWeekKey(),
            deliveryDateMillis = laterStart,
            ordersBlockedDateMillis = 0L,
            ordersOpenAtMillis = 0L,
            ordersCloseAtMillis = 0L,
            updatedBy = "admin",
            updatedAtMillis = 0L,
        )
        val confirmationNow = requested.dateMillis + 1L
        fun activityAt(waitingNow: Long, targets: Set<ShiftSwapTarget> = emptySet()) =
            listOf(request).visibleShiftSwapActivity(
                marta, emptySet(), shifts, confirmationNow, targets,
                requestedNowMillis = waitingNow,
                deliveryCalendarOverrides = listOf(override),
            )

        assertEquals(WaitingShiftSwapRequest(request, emptyList(), false), activityAt(laterStart - 1L).waiting.single())
        val passed = WaitingShiftSwapRequest(request, emptyList(), true)
        assertEquals(passed, activityAt(laterStart).waiting.single())
        assertEquals(passed, activityAt(laterStart + 1L).waiting.single())
        assertEquals(
            passed,
            activityAt(laterStart - 1L, setOf(ShiftSwapTarget.PassedRequestedShift(request.id))).waiting.single(),
        )

        val withOffer = request.copy(responses = listOf(
            ShiftSwapResponse(ana.userId, ana.shiftId, ShiftSwapResponseStatus.AVAILABLE, 1L),
        ))
        val beforeEffectiveStart = listOf(withOffer).visibleShiftSwapActivity(
            marta, emptySet(), shifts, requested.dateMillis,
            requestedNowMillis = laterStart - 1L,
            deliveryCalendarOverrides = listOf(override),
        )
        assertEquals(listOf(ana), beforeEffectiveStart.availableResponses.map { it.candidate })
        val atEffectiveStart = listOf(withOffer).visibleShiftSwapActivity(
            marta, emptySet(), shifts, requested.dateMillis,
            requestedNowMillis = laterStart,
            deliveryCalendarOverrides = listOf(override),
        )
        assertTrue(atEffectiveStart.availableResponses.isEmpty())
        assertEquals(passed.copy(request = withOffer), atEffectiveStart.waiting.single())
    }

    @Test
    fun closedRequestFenceHidesEveryOpenActionButKeepsTerminalHistory() {
        val candidate = ShiftSwapCandidate("ana", "candidate-shift")
        val other = ShiftSwapCandidate("pablo", "other-shift")
        val open = shiftSwapRequest(
            id = "target",
            requesterUserId = "marta",
            requestedShiftId = "requested-shift",
            candidates = listOf(candidate, other),
            responses = listOf(ShiftSwapResponse(candidate.userId, candidate.shiftId, ShiftSwapResponseStatus.AVAILABLE, 1L)),
        )
        val remaining = open.copy(id = "remaining")
        val cancelled = open.copy(status = ShiftSwapRequestStatus.CANCELLED)
        val unrelatedApplied = remaining.copy(id = "other-applied", status = ShiftSwapRequestStatus.APPLIED)
        val closed = setOf(open.id)
        val offers = listOf(open, remaining).visibleShiftSwapActivity("marta", emptySet(), emptyList(), nowMillis = 0L, closedRequestIds = closed)
        assertEquals(listOf(remaining), offers.availableResponses.map { it.request })
        assertTrue(offers.waiting.isEmpty())

        val waiting = listOf(open.copy(responses = emptyList())).visibleShiftSwapActivity(
            "marta", emptySet(), emptyList(), nowMillis = 0L, closedRequestIds = closed,
        )
        assertFalse(waiting.hasContent)
        val terminal = listOf(cancelled, unrelatedApplied).visibleShiftSwapActivity(
            "marta", emptySet(), emptyList(), nowMillis = 0L, closedRequestIds = closed,
        )
        assertEquals(listOf(cancelled, unrelatedApplied), terminal.history)
    }

    @Test
    fun outgoingSwapRunsOutOfOptionsOnlyWhenEveryCandidateShiftIsDeclined() {
        val candidate = ShiftSwapCandidate(userId = "pablo", shiftId = "delivery_2")
        val otherShift = candidate.copy(shiftId = "delivery_3")
        val decline = ShiftSwapResponse(
            userId = candidate.userId,
            shiftId = candidate.shiftId,
            status = ShiftSwapResponseStatus.UNAVAILABLE,
            respondedAtMillis = 20,
        )
        val open = shiftSwapRequest(
            id = "outgoing",
            requesterUserId = "marta",
            requestedShiftId = "delivery_1",
            candidates = listOf(candidate),
            responses = listOf(decline),
        )

        assertTrue(open.hasNoAvailableOrUnansweredCandidates())
        assertTrue(open.copy(candidates = emptyList(), responses = emptyList()).hasNoAvailableOrUnansweredCandidates())
        assertFalse(open.copy(responses = emptyList()).hasNoAvailableOrUnansweredCandidates())
        assertFalse(open.copy(responses = listOf(decline.copy(userId = "another_member"))).hasNoAvailableOrUnansweredCandidates())
        assertFalse(open.copy(responses = listOf(decline.copy(status = ShiftSwapResponseStatus.AVAILABLE))).hasNoAvailableOrUnansweredCandidates())

        val partial = open.copy(candidates = listOf(candidate, otherShift))
        assertFalse(partial.hasNoAvailableOrUnansweredCandidates())
        assertTrue(
            partial.copy(responses = listOf(decline, decline.copy(shiftId = otherShift.shiftId)))
                .hasNoAvailableOrUnansweredCandidates(),
        )
    }

    @Test
    fun blockedSwapShiftIdsCombineLocalCreateAckAndCanonicalOpenRequest() {
        val memberId = "member_1"
        val ownOpen = shiftSwapRequest(
            id = "open",
            requesterUserId = memberId,
            requestedShiftId = "remote_shift",
            candidates = emptyList(),
        )
        val ownApplied = shiftSwapRequest(
            id = "applied",
            requesterUserId = memberId,
            requestedShiftId = "finished_shift",
            candidates = emptyList(),
            status = ShiftSwapRequestStatus.APPLIED,
        )
        val otherOpen = shiftSwapRequest(
            id = "other",
            requesterUserId = "member_2",
            requestedShiftId = "other_shift",
            candidates = emptyList(),
        )

        val blocked = listOf(ownOpen, ownApplied, otherOpen).blockedShiftSwapRequestShiftIds(
            currentMemberId = memberId,
            acknowledgedCreates = mapOf("local_request" to "local_shift"),
        )

        assertEquals(setOf("local_shift", "remote_shift"), blocked)
    }

    private fun deliveryShift(
        id: String,
        date: LocalDate,
        assignedUserIds: List<String>,
        helperUserId: String? = null,
    ): ShiftAssignment =
        ShiftAssignment(
            id = id,
            type = ShiftType.DELIVERY,
            dateMillis = millis(date),
            assignedUserIds = assignedUserIds,
            helperUserId = helperUserId,
            status = ShiftStatus.CONFIRMED,
            source = "test",
            createdAtMillis = 0,
            updatedAtMillis = 0,
        )

    private fun marketShift(
        id: String,
        date: LocalDate,
        assignedUserIds: List<String>,
    ): ShiftAssignment =
        ShiftAssignment(
            id = id,
            type = ShiftType.MARKET,
            dateMillis = millis(date),
            assignedUserIds = assignedUserIds,
            helperUserId = null,
            status = ShiftStatus.CONFIRMED,
            source = "test",
            createdAtMillis = 0,
            updatedAtMillis = 0,
        )

    private fun shiftSwapRequest(
        id: String,
        requesterUserId: String,
        requestedShiftId: String,
        candidates: List<ShiftSwapCandidate>,
        responses: List<ShiftSwapResponse> = emptyList(),
        status: ShiftSwapRequestStatus = ShiftSwapRequestStatus.OPEN,
    ): ShiftSwapRequest =
        ShiftSwapRequest(
            id = id,
            requestedShiftId = requestedShiftId,
            requesterUserId = requesterUserId,
            reason = "",
            status = status,
            candidates = candidates,
            responses = responses,
            selectedCandidateUserId = null,
            selectedCandidateShiftId = null,
            requestedAtMillis = 1,
            confirmedAtMillis = null,
            appliedAtMillis = null,
        )

    private fun millis(date: LocalDate): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()
}
