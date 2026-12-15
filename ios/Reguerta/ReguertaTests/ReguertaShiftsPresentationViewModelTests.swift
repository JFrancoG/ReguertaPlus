import Testing

@testable import Reguerta

@MainActor
struct ReguertaShiftsPresentationViewModelTests {
    @Test func shiftsViewModelComputesNextShiftPresentationByRoleAndMarketAssignment() async {
        let currentMember = shiftMember(id: "member_1", displayName: "Carmen")
        let leadDelivery = shift(
            id: "lead_delivery",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 5, day: 8),
            assignedUserIds: [currentMember.id]
        )
        let helperDelivery = shift(
            id: "helper_delivery",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 5, day: 1),
            assignedUserIds: ["member_2"]
        )
        let market = shift(
            id: "market_assigned",
            type: .market,
            dateMillis: testMillis(year: 2026, month: 5, day: 10),
            assignedUserIds: ["member_3", currentMember.id]
        )
        let viewModel = makeShiftsViewModel(
            currentMember: currentMember,
            members: [currentMember],
            shiftRepository: InMemoryShiftRepository(items: [leadDelivery, helperDelivery, market]),
            nowMillisProvider: { testMillis(year: 2026, month: 5, day: 2) }
        )

        await viewModel.refreshShifts()

        #expect(viewModel.nextDeliveryLeadShift?.id == leadDelivery.id)
        #expect(viewModel.nextDeliveryHelperShift?.id == helperDelivery.id)
        #expect(viewModel.nextMarketAssignedShift?.id == market.id)
    }

    @Test func shiftsViewModelDerivesTodayHelperFromFollowingLeadShift() async {
        let currentMember = shiftMember(id: "nohemi", displayName: "Nohemi")
        let helperDelivery = shift(
            id: "delivery_2026_w28",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 7, day: 8),
            assignedUserIds: ["mercedes"]
        )
        let leadDelivery = shift(
            id: "delivery_2026_w29",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 7, day: 15),
            assignedUserIds: [currentMember.id]
        )
        let viewModel = makeShiftsViewModel(
            currentMember: currentMember,
            members: [currentMember],
            shiftRepository: InMemoryShiftRepository(items: [helperDelivery, leadDelivery]),
            nowMillisProvider: { testMillis(year: 2026, month: 7, day: 10) + 15 * 60 * 60 * 1_000 }
        )

        await viewModel.refreshShifts()

        #expect(viewModel.nextDeliveryHelperShift?.id == helperDelivery.id)
        #expect(viewModel.nextDeliveryLeadShift?.id == leadDelivery.id)
        #expect(viewModel.resolvedHelperUserId(for: helperDelivery) == currentMember.id)
        #expect(viewModel.boardNames(for: helperDelivery).last == currentMember.displayName)
        #expect(viewModel.highlightedBoardNameIndex(for: helperDelivery, currentMemberId: currentMember.id) == 1)
    }

    @Test func shiftsViewModelUsesFollowingLeadOverPersistedHelperForBoardNames() async {
        let currentMember = shiftMember(id: "nohemi", displayName: "Nohemi")
        let followingLead = shiftMember(id: "pedro", displayName: "Pedro")
        let delivery = shift(
            id: "delivery_2026_w29",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 7, day: 15),
            assignedUserIds: [currentMember.id],
            helperUserId: "stale_helper"
        )
        let nextDelivery = shift(
            id: "delivery_2026_w30",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 7, day: 22),
            assignedUserIds: [followingLead.id],
            helperUserId: "stale_last_helper"
        )
        let viewModel = makeShiftsViewModel(
            currentMember: currentMember,
            members: [currentMember, followingLead],
            shiftRepository: InMemoryShiftRepository(items: [delivery, nextDelivery]),
            nowMillisProvider: { testMillis(year: 2026, month: 7, day: 10) }
        )

        await viewModel.refreshShifts()

        #expect(viewModel.resolvedHelperUserId(for: delivery) == followingLead.id)
        #expect(viewModel.boardNames(for: delivery).last == followingLead.displayName)
        #expect(viewModel.resolvedHelperUserId(for: nextDelivery) == nil)
    }

    @Test func shiftsViewModelBoardWindowUsesEffectiveDeliveryDates() async {
        let currentMember = adminMember(id: "admin_1", displayName: "Admin")
        let previousDelivery = shift(
            id: "previous_delivery",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 4, day: 29),
            assignedUserIds: [currentMember.id]
        )
        let shiftedDelivery = shift(
            id: "shifted_delivery",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 5, day: 6),
            assignedUserIds: [currentMember.id]
        )
        let override = DeliveryCalendarOverride.weeklyException(
            weekKey: shiftedDelivery.weekKey,
            weekday: .friday,
            updatedByUserId: currentMember.id,
            updatedAtMillis: 10
        )
        let calendarRepository = InMemoryDeliveryCalendarRepository(defaultDay: .wednesday)
        if let override {
            _ = await calendarRepository.upsertOverride(override, environment: .develop)
        }
        let viewModel = makeShiftsViewModel(
            currentMember: currentMember,
            members: [currentMember],
            shiftRepository: InMemoryShiftRepository(items: [previousDelivery, shiftedDelivery]),
            deliveryCalendarRepository: calendarRepository,
            nowMillisProvider: { testMillis(year: 2026, month: 5, day: 7) }
        )

        await viewModel.refreshShifts()
        await viewModel.refreshDeliveryCalendar()

        #expect(viewModel.nextDeliveryLeadShift?.id == shiftedDelivery.id)
        #expect(viewModel.shiftBoardWindow(for: .delivery).highlightedShiftId == shiftedDelivery.id)
        #expect(!viewModel.shiftBoardWindow(for: .delivery).highlights(previousDelivery))
        #expect(viewModel.shiftBoardWindow(for: .delivery).highlights(shiftedDelivery))
        #expect(viewModel.shiftBoardWindow(for: .delivery).targetShiftId == shiftedDelivery.id)

        await assertTodayDeliveryWinsBoardWindow(for: currentMember)
    }

    private func assertTodayDeliveryWinsBoardWindow(for currentMember: Member) async {
        let todayDelivery = shift(
            id: "today_delivery",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 5, day: 8),
            assignedUserIds: [currentMember.id]
        )
        let tomorrowDelivery = shift(
            id: "tomorrow_delivery",
            type: .delivery,
            dateMillis: testMillis(year: 2026, month: 5, day: 9),
            assignedUserIds: [currentMember.id]
        )
        let todayViewModel = makeShiftsViewModel(
            currentMember: currentMember,
            members: [currentMember],
            shiftRepository: InMemoryShiftRepository(items: [todayDelivery, tomorrowDelivery]),
            nowMillisProvider: { testMillis(year: 2026, month: 5, day: 8) + 15 * 60 * 60 * 1_000 }
        )

        await todayViewModel.refreshShifts()

        #expect(todayViewModel.shiftBoardWindow(for: .delivery).highlightedShiftId == todayDelivery.id)
        #expect(todayViewModel.shiftBoardWindow(for: .delivery).highlights(todayDelivery))
        #expect(!todayViewModel.shiftBoardWindow(for: .delivery).highlights(tomorrowDelivery))
    }

    @Test(arguments: [ShiftType.market, .delivery])
    func shiftBoardDisallowsOpeningSwapAtEffectiveStart(_ type: ShiftType) {
        let member = shiftMember(id: "member_1", displayName: "Ana")
        let shiftDay = testMillis(year: 2027, month: 9, day: 8)
        let startingShift = shift(id: "starts", type: type, dateMillis: shiftDay, assignedUserIds: [member.id])
        let futureShift = shift(
            id: "future",
            type: type,
            dateMillis: testMillis(year: 2027, month: 9, day: 15),
            assignedUserIds: [member.id]
        )
        let effectiveStart = type == .delivery ? shiftDay + 3_600_000 : shiftDay
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: effectiveStart - 1)
        let model = makeShiftsViewModel(currentMember: member, members: [member], nowMillisProvider: clock.nowMillis)
        model.shiftsFeed = [startingShift, futureShift]
        model.selectedShiftSegment = type == .delivery ? .delivery : .market
        if type == .delivery {
            model.deliveryCalendarOverrides = [DeliveryCalendarOverride(
                weekKey: startingShift.weekKey,
                deliveryDateMillis: effectiveStart,
                ordersBlockedDateMillis: effectiveStart,
                ordersOpenAtMillis: effectiveStart,
                ordersCloseAtMillis: effectiveStart,
                updatedBy: "test",
                updatedAtMillis: 0
            )]
        }

        #expect(model.canRequestSwapForShift(startingShift, currentMemberId: member.id))
        #expect(model.prepareShiftSwapForm(for: startingShift.id) == .create)
        model.clearShiftSwapDraft()

        clock.setOverrideNowMillis(effectiveStart)
        #expect(!model.canRequestSwapForShift(startingShift, currentMemberId: member.id))
        #expect(model.prepareShiftSwapForm(for: startingShift.id) == nil)
        #expect(model.visibleShifts.map(\.id) == [startingShift.id, futureShift.id])
        #expect(model.canRequestSwapForShift(futureShift, currentMemberId: member.id))
        #expect(model.prepareShiftSwapForm(for: futureShift.id) == .create)
    }

    @Test func shiftsViewModelShowsSwapActivityAcrossDeliveryAndMarket() async {
        let currentMember = shiftMember(id: "member_1", displayName: "Carmen")
        let otherMember = shiftMember(id: "member_2", displayName: "Javier")
        let requestRepository = InMemoryShiftSwapRequestRepository()
        let requests = [
            shiftSwapRequest(
                id: "incoming_delivery",
                requestedShiftId: "delivery_1",
                requesterUserId: otherMember.id,
                candidates: [ShiftSwapCandidate(userId: currentMember.id, shiftId: "delivery_2")]
            ),
            shiftSwapRequest(
                id: "outgoing_market",
                requestedShiftId: "market_1",
                requesterUserId: currentMember.id,
                candidates: [ShiftSwapCandidate(userId: otherMember.id, shiftId: "market_2")]
            ),
            shiftSwapRequest(
                id: "dismissed_history",
                requestedShiftId: "market_3",
                requesterUserId: currentMember.id,
                candidates: [],
                status: .applied
            ),
            shiftSwapRequest(
                id: "unrelated_history",
                requestedShiftId: "market_4",
                requesterUserId: "member_5",
                candidates: [ShiftSwapCandidate(userId: "member_6", shiftId: "market_5")],
                status: .applied
            )
        ]
        for request in requests {
            _ = await requestRepository.upsert(request: request, environment: .develop)
        }
        let viewModel = makeShiftsViewModel(
            currentMember: currentMember,
            members: [currentMember, otherMember],
            shiftSwapRequestRepository: requestRepository
        )

        await viewModel.refreshShifts()
        viewModel.dismissedShiftSwapRequestIds = ["dismissed_history"]

        #expect(viewModel.hasVisibleShiftSwapActivity)
        #expect(viewModel.visibleShiftSwapActivity.incoming.map { $0.0.id } == ["incoming_delivery"])
        #expect(viewModel.visibleShiftSwapActivity.outgoing.map(\.id) == ["outgoing_market"])
        #expect(viewModel.visibleShiftSwapActivity.history.isEmpty)
    }

    @Test func outgoingSwapStatusWaitsForTheExactCandidateAndShift() async throws {
        let member = shiftMember(id: "requester", displayName: "Carmen")
        let candidate = ShiftSwapCandidate(userId: "candidate", shiftId: "delivery_first")
        let alternateShift = ShiftSwapCandidate(userId: "candidate", shiftId: "delivery_second")
        let decline = ShiftSwapResponse(
            userId: "candidate", shiftId: "delivery_first", status: .unavailable, respondedAtMillis: 10
        )
        let unrelatedDecline = ShiftSwapResponse(
            userId: "different_member", shiftId: "delivery_second", status: .unavailable, respondedAtMillis: 20
        )
        let requests = [
            shiftSwapRequest(
                id: "declined", requestedShiftId: "delivery_1", requesterUserId: member.id,
                candidates: [candidate], responses: [decline]
            ),
            shiftSwapRequest(
                id: "waiting", requestedShiftId: "delivery_2", requesterUserId: member.id,
                candidates: [candidate, alternateShift], responses: [decline, unrelatedDecline]
            ),
            shiftSwapRequest(id: "empty", requestedShiftId: "delivery_3", requesterUserId: member.id, candidates: [])
        ]
        let repository = InMemoryShiftSwapRequestRepository()
        for request in requests {
            _ = await repository.upsert(request: request, environment: .develop)
        }
        let model = makeShiftsViewModel(
            currentMember: member,
            members: [member],
            shiftSwapRequestRepository: repository
        )
        await model.refreshShifts()

        let copy = ShiftSwapCopy.localized
        let outgoing = Dictionary(uniqueKeysWithValues: model.visibleShiftSwapActivity.outgoing.map { ($0.id, $0) })
        let declined = try #require(outgoing["declined"])
        let waiting = try #require(outgoing["waiting"])
        let empty = try #require(outgoing["empty"])
        let declinedStatus = copy.outgoingStatus(declined, model.awaitsEligibleShiftSwapResponse(for: declined))
        let waitingStatus = copy.outgoingStatus(waiting, model.awaitsEligibleShiftSwapResponse(for: waiting))
        #expect(["No hay socios disponibles", "No members are available"].contains(declinedStatus))
        #expect(["Enviada a 1 socio. Esperando respuesta.", "Sent to 1 member. Waiting for a response."]
            .contains(waitingStatus))
        #expect(copy.outgoingStatus(empty, model.awaitsEligibleShiftSwapResponse(for: empty)) == declinedStatus)
    }
}
