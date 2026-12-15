import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapRequestedShiftPassedTests {
    enum Readback: CaseIterable {
        case stillOpen
        case failed
        case leftBoard
    }

    enum EffectiveStart: CaseIterable {
        case tap
        case queued
        case queuedAfterFeedClears
    }

    @Test(arguments: Readback.allCases)
    func serverRejectionKeepsTheRequestOpenAndFencesAllItsOffers(_ readback: Readback) async throws {
        let fixture = try makeFixture()
        let root = fixture.root
        let model = root.shiftsViewModel
        model.shiftsFeed = []
        #expect(model.visibleShiftSwapActivity.availableResponses.count == 3)
        let apply = try #require(root.startApplyingShiftSwap(requestId: fixture.request.id, candidate: fixture.selected))
        try await fixture.repository.waitUntilTransitionStarts()
        if readback == .leftBoard {
            root.homeDestination = .dashboard
        }
        await fixture.repository.completeTransition(with: .failure(.applyRequestedShiftPassed))
        #expect(await apply.value == false)
        try await fixture.repository.waitUntilSwapReadStarts()
        let read = try #require(model.shiftsRefreshTask)
        assertExpiredRequest(fixture)
        if readback != .leftBoard {
            try expectDismissOnlyFeedback(root)
        }
        let outcome: ControlledShiftSwapReadOutcome = if readback == .failed {
            .failure(.unavailable(resource: "shift swap requests"))
        } else {
            .success([fixture.request, fixture.otherRequest])
        }
        await fixture.repository.completeSwapRead(with: outcome)
        await read.value
        if readback == .leftBoard {
            root.homeDestination = .shifts
        }
        assertExpiredRequest(fixture)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(fixture.repository.records().map(\.kind) == [.apply])
    }

    @Test func staleTapAfterTheRequestedShiftSkipsTheCommandAndRefreshes() async throws {
        let fixture = try makeFixture()
        let root = fixture.root
        let model = root.shiftsViewModel
        let shift = try #require(model.shiftsFeed.first)
        model.deliveryCalendarOverrides = [deliveryOverride(for: shift, startMillis: shift.dateMillis + 100)]
        let activity = model.shiftSwapActivityBeforeDeadlines
        #expect(model.visibleShiftSwapActivity.availableResponses.count == 3)
        fixture.clock.nowMillis = shift.dateMillis + 1
        #expect(model.applyingShiftSwapDeadlines(to: activity).availableResponses.count == 3)
        #expect(!model.showsRequestedShiftPassedStatus(for: fixture.request))
        #expect(root.startApplyingShiftSwap(requestId: fixture.request.id, candidate: fixture.selected) == nil)
        try await fixture.repository.waitUntilSwapReadStarts()
        let read = try #require(model.shiftsRefreshTask)
        try expectDismissOnlyFeedback(root)
        await fixture.repository.completeSwapRead(with: .success([fixture.request, fixture.otherRequest]))
        await read.value

        #expect(!model.shiftsFeed.contains { $0.id == fixture.request.requestedShiftId })
        assertExpiredRequest(fixture)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(fixture.repository.records().isEmpty)
    }

    @Test(arguments: EffectiveStart.allCases)
    func effectiveStartReclassifiesTheRequestAndPreventsDispatch(_ scenario: EffectiveStart) async throws {
        let fixture = try makeFixture(operationCount: 0)
        let root = fixture.root
        let model = root.shiftsViewModel
        let shift = try #require(model.shiftsFeed.first)
        let activity = model.shiftSwapActivityBeforeDeadlines
        #expect(model.applyingShiftSwapDeadlines(to: activity).availableResponses.count == 3)
        let queuedApply = scenario == .tap ? nil : root.startApplyingShiftSwap(
            requestId: fixture.request.id, candidate: fixture.selected
        )
        if scenario != .tap {
            #expect(queuedApply != nil)
        }

        fixture.clock.nowMillis = shift.dateMillis
        let atStart = model.applyingShiftSwapDeadlines(to: activity)
        let recomputedBase = model.shiftSwapActivityBeforeDeadlines
        #expect(recomputedBase.availableResponses.count == 3)
        #expect(atStart.outgoing == [fixture.request])
        #expect(atStart.availableResponses.map(\.request.id) == [fixture.otherRequest.id])
        #expect(atStart.history.isEmpty)
        #expect(model.showsRequestedShiftPassedStatus(for: fixture.request))
        #expect(model.shiftsRefreshTask == nil)

        if let queuedApply {
            if scenario == .queuedAfterFeedClears {
                model.shiftsFeed = []
            }
            #expect(await queuedApply.value == false)
            model.shiftsFeed = [shift]
        } else {
            #expect(root.startApplyingShiftSwap(requestId: fixture.request.id, candidate: fixture.selected) == nil)
        }
        try expectDismissOnlyFeedback(root)
        #expect(model.canSubmitShiftSwapRequestMutation(for: fixture.request.id))
        #expect(model.shiftSwapCandidateExclusions.isEmpty && model.uncertainShiftSwapMutationIntents.isEmpty)
        #expect(fixture.repository.swapReadCount() == 0 && fixture.repository.records().isEmpty)
        fixture.clock.nowMillis = shift.dateMillis - 1
        #expect(model.applyingShiftSwapDeadlines(to: recomputedBase).availableResponses.count == 3)
        #expect(model.visibleShiftSwapActivity.outgoing.isEmpty)
    }

    @Test func effectiveStartDoesNotInterruptADispatchedApply() async throws {
        let fixture = try makeFixture()
        let root = fixture.root
        let model = root.shiftsViewModel
        let shift = try #require(model.shiftsFeed.first)
        let apply = try #require(root.startApplyingShiftSwap(requestId: fixture.request.id, candidate: fixture.selected))
        try await fixture.repository.waitUntilTransitionStarts()

        fixture.clock.nowMillis = shift.dateMillis
        #expect(model.visibleShiftSwapActivity.outgoing == [fixture.request])
        #expect(!model.canSubmitShiftSwapRequestMutation(for: fixture.request.id))
        await fixture.repository.completeTransition(with: .success(ShiftSwapTransitionResult(
            requestId: fixture.request.id, candidateCount: nil
        )))
        #expect(await apply.value)
        let read = try #require(model.shiftsRefreshTask)
        try await fixture.repository.waitUntilSwapReadStarts()
        #expect(model.shiftSwapAcknowledgements[fixture.request.id] == .apply)
        await fixture.repository.completeSwapRead(with: .success([fixture.request, fixture.otherRequest]))
        await read.value
        #expect(model.visibleShiftSwapActivity.outgoing.isEmpty)
        #expect(fixture.repository.records().map(\.kind) == [.apply])
        #expect(fixture.repository.swapReadCount() == 1)
    }

    @Test(arguments: [ShiftType.market, .delivery])
    func outgoingRequestStatusUsesTheEffectiveStartWithoutClosingTheRequest(_ type: ShiftType) {
        let member = shiftMember(id: "member_requester", displayName: "Marta")
        let effectiveStart: Int64 = 100
        let storedStart = type == .delivery ? effectiveStart - 50 : effectiveStart
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: effectiveStart - 1)
        let model = makeShiftsViewModel(currentMember: member, members: [member], nowMillisProvider: clock.nowMillis)
        let requestedShift = shift(id: "requested", type: type, dateMillis: storedStart, assignedUserIds: [member.id])
        let request = shiftSwapRequest(
            id: "waiting", requestedShiftId: requestedShift.id, requesterUserId: member.id,
            candidates: [ShiftSwapCandidate(userId: "candidate", shiftId: "future")]
        )
        model.shiftsFeed = [requestedShift]
        model.shiftSwapRequests = [request]
        if type == .delivery {
            model.deliveryCalendarOverrides = [deliveryOverride(for: requestedShift, startMillis: effectiveStart)]
        }

        #expect(!model.showsRequestedShiftPassedStatus(for: request))
        #expect(model.hasRequestedShiftPassed(for: request) == (type == .delivery))
        clock.setOverrideNowMillis(effectiveStart)
        #expect(model.showsRequestedShiftPassedStatus(for: request))
        #expect(model.hasRequestedShiftPassed(for: request) == (type == .delivery))
        #expect(model.visibleShiftSwapActivity.outgoing == [request])
        #expect(model.canSubmitShiftSwapRequestMutation(for: request.id))
        #expect(model.shiftsRefreshTask == nil)
    }

    private func assertExpiredRequest(_ fixture: RequestedShiftPassedFixture) {
        let model = fixture.root.shiftsViewModel
        let activity = model.visibleShiftSwapActivity
        #expect(model.hasRequestedShiftPassed(for: fixture.request))
        #expect(model.showsRequestedShiftPassedStatus(for: fixture.request))
        #expect(activity.outgoing == [fixture.request])
        #expect(activity.availableResponses.map(\.request.id) == [fixture.otherRequest.id])
        #expect(activity.history.isEmpty)
        #expect(model.canSubmitShiftSwapRequestMutation(for: fixture.request.id))
        #expect(model.confirmShiftSwapRequest(requestId: fixture.request.id, candidate: fixture.alternate) == nil)
    }

    private func expectDismissOnlyFeedback(_ root: AccessRootViewModel) throws {
        let dialog = try #require(root.visibleShiftSwapFeedback)
        #expect(dialog.feedback == .applyRequestedShiftPassed)
        #expect(!dialog.feedback.usesCloseAction)
        root.refreshAfterShiftSwapFeedback(id: dialog.id)
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        root.dismissShiftSwapFeedback(id: dialog.id)
    }

    private func deliveryOverride(for shift: ShiftAssignment, startMillis: Int64) -> DeliveryCalendarOverride {
        DeliveryCalendarOverride(
            weekKey: shift.weekKey,
            deliveryDateMillis: startMillis,
            ordersBlockedDateMillis: startMillis,
            ordersOpenAtMillis: startMillis,
            ordersCloseAtMillis: startMillis,
            updatedBy: "test",
            updatedAtMillis: 0
        )
    }

    private func makeFixture(operationCount: Int = 1) throws -> RequestedShiftPassedFixture {
        let repository = ControlledShiftSwapMutationRepository(
            operationCount: operationCount, readOperationCount: operationCount
        )
        let member = shiftMember(id: "member_requester", displayName: "Marta")
        let clock = TestNowProvider(nowMillis: 9)
        let root = makeShiftSwapOwnershipRootViewModel(
            member: member, shiftSwapRequestRepository: repository, nowMillisProvider: { clock.nowMillis }
        )
        seedControlledPublicMutationState(.apply, viewModel: root.shiftsViewModel, member: member, suffix: "_past")
        root.shellState = AuthShellState(backStack: [.home])
        root.homeDestination = .shifts
        let original = try #require(root.shiftsViewModel.shiftSwapRequests.first)
        let selected = try #require(original.candidates.first)
        let alternate = ShiftSwapCandidate(userId: "alternate-member", shiftId: "alternate-shift")
        let alternateReply = availableShiftSwapResponse(userId: alternate.userId, shiftId: alternate.shiftId)
        let request = shiftSwapRequest(
            id: original.id,
            requestedShiftId: original.requestedShiftId,
            requesterUserId: member.id,
            candidates: [selected, alternate],
            responses: original.responses + [alternateReply]
        )
        let otherRequest = controlledOpenShiftSwapRequest(.apply, member: member, suffix: "_other")
        root.shiftsViewModel.shiftSwapRequests = [request, otherRequest]
        return RequestedShiftPassedFixture(
            root: root, repository: repository, clock: clock, request: request,
            otherRequest: otherRequest, selected: selected, alternate: alternate
        )
    }
}

@MainActor
private struct RequestedShiftPassedFixture {
    let root: AccessRootViewModel
    let repository: ControlledShiftSwapMutationRepository
    let clock: TestNowProvider
    let request: ShiftSwapRequest
    let otherRequest: ShiftSwapRequest
    let selected: ShiftSwapCandidate
    let alternate: ShiftSwapCandidate
}
