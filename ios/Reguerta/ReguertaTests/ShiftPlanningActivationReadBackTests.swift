import Testing

@testable import Reguerta

@MainActor
struct ShiftPlanningActivationReadBackTests {
    @Test func completedActivationUpdatesBoardAndUpcomingShiftsOnceWithoutRestart() async {
        let admin = adminMember(id: "admin_1", displayName: "Admin")
        let previous = shift(id: "previous", type: .delivery, dateMillis: 1_000, assignedUserIds: [admin.id])
        let activatedDelivery = shift(
            id: "activated-delivery",
            type: .delivery,
            dateMillis: 2_000,
            assignedUserIds: [admin.id]
        )
        let activatedMarket = shift(
            id: "activated-market",
            type: .market,
            dateMillis: 3_000,
            assignedUserIds: [admin.id]
        )
        let shiftRepository = SequencedPlanningShiftRepository(
            reads: [[previous], [activatedDelivery, activatedMarket]]
        )
        let planningRepository = ActivationObservationRepository()
        let viewModel = makeShiftsViewModel(
            currentMember: admin,
            members: [admin],
            shiftRepository: shiftRepository,
            shiftPlanningRequestRepository: planningRepository,
            nowMillisProvider: { 100 }
        )
        viewModel.handleSessionModeChange(viewModel.sessionViewModel.mode)
        await planningRepository.waitUntilObserved()
        await awaitCurrentShiftsRefresh(in: viewModel)
        let initialReadCount = await shiftRepository.readCount
        #expect(viewModel.shiftsFeed == [previous])
        #expect(viewModel.nextDeliveryShift == previous)
        #expect(!viewModel.isShiftPlanningActivationReadBackConfirmed)

        await planningRepository.emit(completedActivationObservation())
        await waitForCondition {
            viewModel.isShiftPlanningActivationReadBackConfirmed && !viewModel.isRefreshingShiftsAfterActivation
        }
        #expect(viewModel.shiftsFeed == [activatedDelivery, activatedMarket])
        #expect(viewModel.deliveryShifts == [activatedDelivery])
        #expect(viewModel.marketShifts == [activatedMarket])
        #expect(viewModel.nextDeliveryShift == activatedDelivery)
        #expect(viewModel.nextMarketShift == activatedMarket)

        await planningRepository.emit(completedActivationObservation())
        await Task.yield()

        #expect(await shiftRepository.readCount == initialReadCount + 1)
    }

    @Test func activationReadFailureStaysPendingUntilTheBoardCanPublish() async throws {
        let admin = adminMember(id: "admin_1", displayName: "Admin")
        let previous = shift(id: "previous", type: .delivery, dateMillis: 1_000, assignedUserIds: [admin.id])
        let activated = shift(id: "activated", type: .delivery, dateMillis: 2_000, assignedUserIds: [admin.id])
        let shifts = ControlledShiftsFeedRepository(pairCount: 3)
        let planning = ActivationObservationRepository()
        let model = makeShiftsViewModel(
            currentMember: admin,
            members: [admin],
            shiftRepository: shifts,
            shiftSwapRequestRepository: shifts,
            shiftPlanningRequestRepository: planning
        )
        defer { model.reset() }
        model.handleSessionModeChange(model.sessionViewModel.mode)
        await planning.waitUntilObserved()
        try await shifts.waitUntilPairStarts(0)
        await shifts.completePair(0, shifts: [previous], requests: [])
        await awaitCurrentShiftsRefresh(in: model)
        await planning.emit(completedActivationObservation())
        try await shifts.waitUntilPairStarts(1)
        await shifts.completeRequests(1, requests: [])
        await shifts.failShifts(1)
        await awaitCurrentShiftsRefresh(in: model)

        #expect(model.shiftPlanningObservation?.status == .completed)
        #expect(!model.isRefreshingShiftsAfterActivation)
        #expect(!model.isShiftPlanningActivationReadBackConfirmed)
        #expect(model.shiftsFeed == [previous])
        #expect(model.feedbackCenter.messageKey == AccessL10nKey.feedbackUnableLoadData)

        let retry = Task { await model.refreshShifts() }
        try await shifts.waitUntilPairStarts(2)
        #expect(model.isRefreshingShiftsAfterActivation)
        #expect(!model.canStartShiftPlanningPreview)
        #expect(!model.isShiftPlanningActivationReadBackConfirmed)
        await shifts.completePair(2, shifts: [activated], requests: [])
        await retry.value
        #expect(!model.isRefreshingShiftsAfterActivation)
        #expect(model.isShiftPlanningActivationReadBackConfirmed)
        #expect(model.shiftsFeed == [activated])
    }

    @Test func aReplacedReadCannotConfirmTheNewerActivation() async throws {
        let admin = adminMember(id: "admin_1", displayName: "Admin")
        let stale = shift(id: "stale", type: .delivery, dateMillis: 1_000, assignedUserIds: [admin.id])
        let current = shift(id: "current", type: .delivery, dateMillis: 2_000, assignedUserIds: [admin.id])
        let shifts = ControlledShiftsFeedRepository(pairCount: 3)
        let planning = ActivationObservationRepository()
        let model = makeShiftsViewModel(
            currentMember: admin,
            members: [admin],
            shiftRepository: shifts,
            shiftSwapRequestRepository: shifts,
            shiftPlanningRequestRepository: planning
        )
        defer { model.reset() }
        model.handleSessionModeChange(model.sessionViewModel.mode)
        await planning.waitUntilObserved()
        try await shifts.waitUntilPairStarts(0)
        await shifts.completePair(0, shifts: [], requests: [])
        await awaitCurrentShiftsRefresh(in: model)
        await planning.emit(completedActivationObservation())
        try await shifts.waitUntilPairStarts(1)
        let oldRead = model.shiftsRefreshTask
        await planning.emit(completedActivationObservation(id: "later-activation"))
        try await shifts.waitUntilPairStarts(2)
        #expect(model.shiftPlanningObservation?.id == "later-activation")

        await shifts.completePair(1, shifts: [stale], requests: [])
        await oldRead?.value
        #expect(model.isRefreshingShiftsAfterActivation)
        #expect(!model.isShiftPlanningActivationReadBackConfirmed)
        #expect(model.shiftsFeed.isEmpty)
        await shifts.completePair(2, shifts: [current], requests: [])
        await awaitCurrentShiftsRefresh(in: model)
        #expect(!model.isRefreshingShiftsAfterActivation)
        #expect(model.isShiftPlanningActivationReadBackConfirmed)
        #expect(model.shiftsFeed == [current])
    }

    @Test(arguments: [false, true])
    func activationGuardFollowsTheOwningFeedRead(replacesReadBack: Bool) async throws {
        let admin = adminMember(id: "admin_1", displayName: "Admin")
        let shifts = ControlledShiftsFeedRepository(pairCount: replacesReadBack ? 3 : 2)
        let planning = ActivationObservationRepository()
        let model = makeShiftsViewModel(
            currentMember: admin,
            members: [admin],
            shiftRepository: shifts,
            shiftSwapRequestRepository: shifts,
            shiftPlanningRequestRepository: planning
        )
        defer { model.reset() }
        model.handleSessionModeChange(model.sessionViewModel.mode)
        await planning.waitUntilObserved()
        try await shifts.waitUntilPairStarts(0)
        await shifts.completePair(0, shifts: [], requests: [])
        await awaitCurrentShiftsRefresh(in: model)
        model.shiftPlanningDeliverySeasonInput = "2027"
        model.shiftPlanningMarketSeasonInput = "2027"
        model.requestShiftPlanningPreview()
        _ = try #require(model.pendingShiftPlanningRequest)
        await planning.emit(completedActivationObservation())
        try await shifts.waitUntilPairStarts(1)
        let activationRead = model.shiftsRefreshTask
        #expect(model.pendingShiftPlanningRequest == nil)
        model.requestShiftPlanningPreview()
        #expect(model.pendingShiftPlanningRequest == nil)
        await model.confirmShiftPlanningRequest()
        #expect(await planning.submittedRequestIDs.isEmpty)

        model.startShiftPlanningObservation()
        await planning.waitUntilObserved(2)
        await planning.emit(completedActivationObservation(id: "later-preview", mode: .preview))
        await waitForCondition { model.shiftPlanningObservation?.id == "later-preview" }
        #expect(!shifts.wasShiftReadCancelled(1))
        let replacement: Task<Void, Never>? = replacesReadBack ? Task { await model.refreshShifts() } : nil
        if replacement != nil {
            try await shifts.waitUntilPairStarts(2)
        }
        #expect(!model.canStartShiftPlanningPreview)
        await shifts.completePair(1, shifts: [], requests: [])
        await activationRead?.value
        if let replacement {
            #expect(!model.canStartShiftPlanningPreview)
            await shifts.completePair(2, shifts: [], requests: [])
            await replacement.value
        }
        #expect(model.canStartShiftPlanningPreview)
        model.requestShiftPlanningPreview()
        let id = try #require(model.pendingShiftPlanningRequest?.id)
        await model.confirmShiftPlanningRequest()
        #expect(await planning.submittedRequestIDs == [id])
    }

    @Test func theSameActivationCanBeConfirmedAfterSigningInAgain() async {
        let admin = adminMember(id: "admin_1", displayName: "Admin")
        let current = shift(id: "current", type: .delivery, dateMillis: 2_000, assignedUserIds: [admin.id])
        let shifts = SequencedPlanningShiftRepository(reads: [[], [current], [], [current]])
        let planning = ActivationObservationRepository()
        let model = makeShiftsViewModel(
            currentMember: admin,
            members: [admin],
            shiftRepository: shifts,
            shiftPlanningRequestRepository: planning
        )
        defer { model.reset() }
        let authorizedMode = model.sessionViewModel.mode
        model.handleSessionModeChange(authorizedMode)
        await planning.waitUntilObserved()
        await awaitCurrentShiftsRefresh(in: model)
        await planning.emit(completedActivationObservation())
        await waitForCondition { model.isShiftPlanningActivationReadBackConfirmed }
        #expect(model.shiftsFeed == [current])

        model.sessionViewModel.mode = .signedOut
        model.handleSessionModeChange(.signedOut)
        model.sessionViewModel.mode = authorizedMode
        model.handleSessionModeChange(authorizedMode)
        await planning.waitUntilObserved(2)
        await awaitCurrentShiftsRefresh(in: model)
        #expect(!model.isShiftPlanningActivationReadBackConfirmed)
        #expect(model.shiftsFeed.isEmpty)

        await planning.emit(completedActivationObservation())
        await waitForCondition { model.isShiftPlanningActivationReadBackConfirmed }
        #expect(model.shiftsFeed == [current])
        #expect(await shifts.readCount == 4)
    }

    private func completedActivationObservation(
        id: String = "activate-request",
        mode: ShiftPlanningMode = .activate
    ) -> ShiftPlanningRequestObservation {
        ShiftPlanningRequestObservation(
            id: id,
            bundleId: "bundle-2026",
            requestedByUserId: "admin_1",
            requestedAtMillis: 1,
            mode: mode,
            status: .completed,
            completedSummary: nil,
            failure: nil,
            candidateReference: nil
        )
    }
}

private actor ActivationObservationRepository: ShiftPlanningRequestRepository {
    private var continuation: AsyncThrowingStream<ShiftPlanningRequestObservation?, any Error>.Continuation?
    private var observationWaiters: [(Int, CheckedContinuation<Void, Never>)] = []
    private var observationCount = 0
    private(set) var submittedRequestIDs: [String] = []

    func submit(request: ShiftPlanningRequest, environment _: SessionEnvironment) async -> ShiftPlanningRequest {
        submittedRequestIDs.append(request.id)
        return request
    }

    func observeV2Request(
        environment _: SessionEnvironment,
        requestedByUserID _: String,
        requestID _: String?
    ) async -> AsyncThrowingStream<ShiftPlanningRequestObservation?, any Error> {
        let pair = AsyncThrowingStream<ShiftPlanningRequestObservation?, any Error>.makeStream()
        continuation = pair.continuation
        observationCount += 1
        let ready = observationWaiters.filter { $0.0 <= observationCount }
        observationWaiters.removeAll { $0.0 <= observationCount }
        ready.forEach { $0.1.resume() }
        return pair.stream
    }

    func emit(_ observation: ShiftPlanningRequestObservation?) {
        continuation?.yield(observation)
    }

    func waitUntilObserved(_ count: Int = 1) async {
        guard observationCount < count else { return }
        await withCheckedContinuation { continuation in
            observationWaiters.append((count, continuation))
        }
    }
}

private actor SequencedPlanningShiftRepository: ShiftRepository {
    private var reads: [[ShiftAssignment]]
    private(set) var readCount = 0

    init(reads: [[ShiftAssignment]]) {
        self.reads = reads
    }

    func allShifts(environment _: SessionEnvironment) -> [ShiftAssignment] {
        readCount += 1
        return reads.isEmpty ? [] : reads.removeFirst()
    }
}
