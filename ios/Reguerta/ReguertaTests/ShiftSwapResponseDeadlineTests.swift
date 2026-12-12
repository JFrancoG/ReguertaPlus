import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapResponseDeadlineTests {
    enum ResponseTiming: CaseIterable {
        case tap
        case queued
        case queuedAfterRequestedShiftLeavesFeed
    }

    @Test(arguments: [ShiftSwapResponseStatus.available, .unavailable], [false, true])
    func responseAtShiftStartNeverReachesRepository(_ response: ShiftSwapResponseStatus, _ queued: Bool) async {
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: 99)
        let member = shiftMember(id: "member_candidate", displayName: "Ana")
        let startedShift = shift(id: "market_current", type: .market, dateMillis: 100, assignedUserIds: [member.id])
        let futureShift = shift(id: "market_next", type: .market, dateMillis: 150, assignedUserIds: [member.id])
        let repository = ControlledShiftSwapMutationRepository(operationCount: 0)
        let model = makeShiftsViewModel(
            currentMember: member,
            members: [member],
            shiftSwapRequestRepository: repository,
            nowMillisProvider: clock.nowMillis
        )
        let request = incomingRequest(for: member, shifts: [startedShift, futureShift])
        model.shiftsFeed = [startedShift, futureShift]
        model.shiftSwapRequests = [request]
        let activity = model.shiftSwapActivityBeforeDeadlines
        #expect(model.applyingShiftSwapDeadlines(to: activity).incoming.map { $0.1.shiftId }
            == [startedShift.id, futureShift.id])

        let send = queued ? model.respondToShiftSwapRequest(
            requestId: request.id, candidateShiftId: startedShift.id, responseStatus: response
        ) : nil
        if queued {
            #expect(send != nil)
        }
        clock.setOverrideNowMillis(startedShift.dateMillis)
        #expect(model.applyingShiftSwapDeadlines(to: activity).incoming.map { $0.1.shiftId } == [futureShift.id])
        #expect(model.respondToShiftSwapRequest(
            requestId: request.id, candidateShiftId: startedShift.id, responseStatus: response
        ) == nil)
        if let send {
            model.shiftsFeed = []
            #expect(await send.value == false)
            model.shiftsFeed = [startedShift, futureShift]
        }
        #expect(model.visibleShiftSwapActivity.incoming.map { $0.1.shiftId } == [futureShift.id])
        clock.setOverrideNowMillis(futureShift.dateMillis)
        #expect(!model.applyingShiftSwapDeadlines(to: activity).hasCardContent)
        #expect(model.shiftSwapRequests == [request])
        #expect(!model.isUpdatingShiftSwapRequest)
        #expect(model.shiftSwapAcknowledgements.isEmpty && model.uncertainShiftSwapMutationIntents.isEmpty)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(repository.records().isEmpty && repository.swapReadCount() == 0)
    }

    @Test(arguments: [ShiftSwapResponseStatus.available, .unavailable], ResponseTiming.allCases)
    func requestedShiftStartRemovesOnlyItsCardsAndPreventsDispatch(
        _ response: ShiftSwapResponseStatus,
        _ timing: ResponseTiming
    ) async {
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: 99)
        let member = shiftMember(id: "member_candidate", displayName: "Ana")
        let requestedShift = shift(id: "requested", type: .market, dateMillis: 100, assignedUserIds: ["requester"])
        let futureShift = shift(id: "market_next", type: .market, dateMillis: 150, assignedUserIds: [member.id])
        let alternate = shift(id: "market_alternate", type: .market, dateMillis: 200, assignedUserIds: [member.id])
        let repository = ControlledShiftSwapMutationRepository(operationCount: 0)
        let model = makeShiftsViewModel(
            currentMember: member, members: [member], shiftSwapRequestRepository: repository,
            nowMillisProvider: clock.nowMillis
        )
        let request = incomingRequest(for: member, shifts: [futureShift, alternate])
        let otherRequest = shiftSwapRequest(
            id: "other", requestedShiftId: "another-shift", requesterUserId: "another-member",
            candidates: [ShiftSwapCandidate(userId: member.id, shiftId: futureShift.id)]
        )
        model.shiftsFeed = [requestedShift, futureShift, alternate]
        model.shiftSwapRequests = [request, otherRequest]
        let activity = model.shiftSwapActivityBeforeDeadlines
        #expect(model.applyingShiftSwapDeadlines(to: activity).incoming.count == 3)
        let send = timing == .tap ? nil : model.respondToShiftSwapRequest(
            requestId: request.id, candidateShiftId: futureShift.id, responseStatus: response
        )
        #expect((send == nil) == (timing == .tap))

        clock.setOverrideNowMillis(requestedShift.dateMillis)
        #expect(model.applyingShiftSwapDeadlines(to: activity).incoming.map { $0.0.id } == [otherRequest.id])
        #expect(model.visibleShiftSwapActivity.incoming.map { $0.0.id } == [otherRequest.id])
        #expect(model.respondToShiftSwapRequest(
            requestId: request.id, candidateShiftId: futureShift.id, responseStatus: response
        ) == nil)
        if let send {
            if timing == .queuedAfterRequestedShiftLeavesFeed {
                model.shiftsFeed = [futureShift, alternate]
            }
            #expect(await send.value == false)
            model.shiftsFeed = [requestedShift, futureShift, alternate]
        }

        #expect(model.shiftSwapRequests == [request, otherRequest])
        #expect(model.shiftSwapCandidateExclusions.isEmpty && !model.isUpdatingShiftSwapRequest)
        #expect(model.shiftSwapAcknowledgements.isEmpty && model.uncertainShiftSwapMutationIntents.isEmpty)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(repository.records().isEmpty && repository.swapReadCount() == 0)
        clock.setOverrideNowMillis(requestedShift.dateMillis - 1)
        #expect(model.applyingShiftSwapDeadlines(to: activity).incoming.count == 3)
    }

    @Test(arguments: [false, true])
    func responseUsesEffectiveDeliveryStartAndAnInFlightResponseStillReconciles(_ originalStarts: Bool) async throws {
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: 199)
        let member = shiftMember(id: "member_candidate", displayName: "Ana")
        let futureMillis: Int64 = 7 * 24 * 60 * 60 * 1_000
        let original = shift(
            id: "requested", type: .delivery, dateMillis: originalStarts ? 100 : futureMillis,
            assignedUserIds: ["requester"]
        )
        let assignment = shift(
            id: "delivery", type: .delivery, dateMillis: originalStarts ? futureMillis : 100,
            assignedUserIds: [member.id]
        )
        let repository = ControlledShiftSwapMutationRepository(readOperationCount: 1)
        let model = makeShiftsViewModel(
            currentMember: member,
            members: [member],
            shiftSwapRequestRepository: repository,
            nowMillisProvider: clock.nowMillis
        )
        let request = incomingRequest(for: member, shifts: [assignment])
        model.shiftsFeed = [original, assignment]
        model.shiftSwapRequests = [request]
        model.deliveryCalendarOverrides = [DeliveryCalendarOverride(
            weekKey: originalStarts ? original.weekKey : assignment.weekKey,
            deliveryDateMillis: 200,
            ordersBlockedDateMillis: 200,
            ordersOpenAtMillis: 200,
            ordersCloseAtMillis: 200,
            updatedBy: "test",
            updatedAtMillis: 0
        )]

        #expect(model.visibleShiftSwapActivity.incoming.map { $0.1.shiftId } == [assignment.id])
        let send = try #require(model.respondToShiftSwapRequest(
            requestId: request.id, candidateShiftId: assignment.id, responseStatus: .available
        ))
        try await repository.waitUntilTransitionStarts()
        clock.setOverrideNowMillis(200)
        #expect(!model.visibleShiftSwapActivity.hasCardContent)
        await repository.completeTransition(with: .success(ShiftSwapTransitionResult(
            requestId: request.id, candidateCount: nil
        )))
        #expect(await send.value == true)
        let readBack = try #require(model.shiftsRefreshTask)
        try await repository.waitUntilSwapReadStarts()
        #expect(model.shiftSwapAcknowledgements[request.id] == .respond(
            userId: member.id, candidateShiftId: assignment.id, response: .available
        ))
        await repository.completeSwapRead(with: .success([]))
        await readBack.value
        #expect(repository.records().map(\.response) == [.available])
        #expect(repository.swapReadCount() == 1)
    }

    private func incomingRequest(for member: Member, shifts: [ShiftAssignment]) -> ShiftSwapRequest {
        shiftSwapRequest(
            id: "incoming", requestedShiftId: "requested", requesterUserId: "requester",
            candidates: shifts.map { ShiftSwapCandidate(userId: member.id, shiftId: $0.id) }
        )
    }
}
