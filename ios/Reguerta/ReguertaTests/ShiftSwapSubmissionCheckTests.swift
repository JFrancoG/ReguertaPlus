import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapSubmissionCheckTests {
    @Test(arguments: SubmissionCheckOutcome.allCases)
    func manualCheckDoesNotResendOrResolveTheReceipt(_ outcome: SubmissionCheckOutcome) async throws {
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: 0)
        let fixture = makeSubmission(nowMillisProvider: clock.nowMillis)
        try await finishCreate(in: fixture, with: .unavailable)
        let model = fixture.model
        let shiftId = fixture.shift.id
        clock.setOverrideNowMillis(fixture.shift.dateMillis)
        model.clearShiftSwapDraft()
        #expect(model.canInspectShiftSwapSubmission(for: fixture.shift))
        #expect(model.prepareShiftSwapForm(for: shiftId) == .submissionStatus)
        #expect(model.shiftSwapDraft.reason == "Compromiso personal")
        #expect(model.shiftSwapSubmissionStatus(for: shiftId) == .unconfirmed)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(fixture.repository.records().map(\.kind) == [.create])
        #expect(model.feedbackCenter.messageKey == nil)

        let check = try #require(model.requestShiftSwapSubmissionCheck(for: shiftId))
        try await fixture.repository.waitUntilSwapReadStarts(1)
        #expect(model.shiftSwapSubmissionStatus(for: shiftId) == .checking)
        #expect(model.requestShiftSwapSubmissionCheck(for: shiftId) == nil)
        await fixture.repository.completeSwapRead(1, with: outcome.read(fixture))
        await check.value

        #expect(model.shiftSwapSubmissionStatus(for: shiftId) == outcome.status)
        #expect(model.shiftSwapDraft.reason == "Compromiso personal")
        #expect(!model.canSubmitShiftSwapCreate(for: shiftId))
        #expect(model.shiftSwapRequests.isEmpty)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.records().map(\.kind) == [.create])
        #expect(fixture.repository.swapReadCount() == 2)

        model.shiftSwapRequests = [fixture.openRequest]
        #expect(!model.canInspectShiftSwapSubmission(for: fixture.shift))
        #expect(model.prepareShiftSwapForm(for: shiftId) == nil)
    }

    @Test(arguments: [false, true])
    func returningFromSubmissionStatusRefreshesBoardOnce(checksFirst: Bool) async throws {
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: 0)
        let repository = ControlledShiftSwapMutationRepository(readOperationCount: checksFirst ? 3 : 2)
        let member = shiftMember(id: "member_swap_status_back", displayName: "Marta")
        let assignment = shift(id: "market_W36", type: .market, dateMillis: 100, assignedUserIds: [member.id])
        let root = makeShiftSwapOwnershipRootViewModel(
            member: member,
            shiftRepository: InMemoryShiftRepository(items: [assignment]),
            shiftSwapRequestRepository: repository,
            nowMillisProvider: clock.nowMillis
        )
        let model = root.shiftsViewModel
        let fixture = SubmissionFixture(member: member, shift: assignment, repository: repository, model: model)
        root.homeDestination = .shifts
        model.selectedShiftSegment = .market
        model.shiftsFeed = [assignment]
        try await finishCreate(in: fixture, with: .unavailable)
        clock.setOverrideNowMillis(assignment.dateMillis + 1)
        root.openShiftSwapForm(for: assignment.id)
        #expect(root.homeDestination == .shiftSwapSubmissionStatus)
        #expect(repository.swapReadCount() == 1)

        if checksFirst {
            let check = try #require(model.requestShiftSwapSubmissionCheck(for: assignment.id))
            try await repository.waitUntilSwapReadStarts(1)
            await repository.completeSwapRead(1, with: .success([fixture.openRequest]))
            await check.value
            #expect(model.shiftSwapSubmissionStatus(for: assignment.id) == .found)
            #expect(model.shiftSwapRequests.isEmpty)
        }

        let readIndex = checksFirst ? 2 : 1
        let back = try #require(root.homeShellHeaderConfiguration.leadingAction)
        #expect(back.accessibilityIdentifier == "home.topBar.backButton" && back.isEnabled)
        back.action()
        #expect(root.homeDestination == .shifts && model.selectedShiftSegment == .market)
        #expect(model.shiftSwapDraft == ShiftSwapDraft())
        let refresh = try #require(model.shiftsRefreshTask)
        try await repository.waitUntilSwapReadStarts(readIndex)
        await repository.completeSwapRead(readIndex, with: .success([fixture.openRequest]))
        await refresh.value

        #expect(model.visibleShiftSwapActivity.outgoing == [fixture.openRequest])
        #expect(model.showsRequestedShiftPassedStatus(for: fixture.openRequest))
        #expect(!model.canInspectShiftSwapSubmission(for: assignment))
        #expect(repository.swapReadCount() == readIndex + 1)
        #expect(repository.records().map(\.kind) == [.create])
    }

    @Test func previousSessionCheckCannotPublishAfterSignOut() async throws {
        let fixture = makeSubmission()
        try await finishCreate(in: fixture, with: .unavailable)
        let model = fixture.model
        let shiftId = fixture.shift.id
        let check = try #require(model.requestShiftSwapSubmissionCheck(for: shiftId))
        try await fixture.repository.waitUntilSwapReadStarts(1)

        model.sessionViewModel.mode = .signedOut
        model.handleSessionModeChange(.signedOut)
        await fixture.repository.completeSwapRead(1, with: .success([fixture.openRequest]))
        await check.value

        #expect(fixture.repository.wasSwapReadCancelled(1))
        #expect(model.shiftSwapSubmissionStatus(for: shiftId) == nil)
        #expect(!model.canInspectShiftSwapSubmission(for: fixture.shift))
        #expect(model.shiftSwapRequests.isEmpty)
        #expect(fixture.repository.records().map(\.kind) == [.create])
    }

    @Test func explicitPayloadRejectionKeepsDraftEditableAndAvailable() async throws {
        let fixture = makeSubmission()
        try await finishCreate(in: fixture, with: .invalidRequest)

        #expect(fixture.model.shiftSwapSubmissionStatus(for: fixture.shift.id) == nil)
        #expect(fixture.model.canSubmitShiftSwapCreate(for: fixture.shift.id))
        #expect(fixture.model.shiftSwapDraft.reason == "Compromiso personal")
        #expect(fixture.model.feedbackCenter.messageKey == AccessL10nKey.feedbackShiftSwapInvalidData)
        #expect(fixture.repository.swapReadCount() == 0)
        #expect(fixture.repository.records().map(\.kind) == [.create])
    }

    @Test(arguments: ShiftCreateDeadlineScenario.allCases)
    func reachingShiftStartDoesNotDispatchCreate(_ scenario: ShiftCreateDeadlineScenario) async throws {
        let clock = DevelopmentTimeMachine.transient(initialOverrideNowMillis: 99)
        let fixture = makeSubmission(
            repository: ControlledShiftSwapMutationRepository(operationCount: 0),
            nowMillisProvider: clock.nowMillis
        )
        let model = fixture.model
        let shift = fixture.shift
        let shiftId = shift.id
        try #require(model.prepareShiftSwapForm(for: shiftId) == .create)
        model.updateShiftSwapDraft { $0.reason = "Compromiso personal" }
        #expect(model.canSubmitShiftSwapCreate(for: shiftId))

        let queuedSend = scenario == .direct ? nil : model.startSavingShiftSwapRequest(showsUncertainty: true)
        if scenario != .direct {
            #expect(queuedSend != nil)
        }
        clock.setOverrideNowMillis(shift.dateMillis)
        #expect(model.hasEffectiveShiftStarted(shift))
        #expect(model.startSavingShiftSwapRequest(showsUncertainty: true) == nil)
        if scenario == .queuedAfterFeedClears {
            model.shiftsFeed = []
        }
        if let queuedSend {
            #expect(await queuedSend.value == false)
        }
        model.shiftsFeed = [shift]

        #expect(!model.isSavingShiftSwapRequest)
        #expect(!model.canSubmitShiftSwapCreate(for: shiftId))
        #expect(model.shiftSwapDraft.reason == "Compromiso personal")
        #expect(model.shiftSwapSubmissionStatus(for: shiftId) == nil)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 0)
        #expect(fixture.repository.records().isEmpty)
    }

    private func makeSubmission(
        repository: ControlledShiftSwapMutationRepository = .init(readOperationCount: 2),
        nowMillisProvider: @escaping @MainActor () -> Int64 = { 0 }
    ) -> SubmissionFixture {
        let member = shiftMember(id: "member_swap_check", displayName: "Marta")
        let requestedShift = shift(id: "delivery_W36", type: .delivery, dateMillis: 100, assignedUserIds: [member.id])
        let model = makeShiftsViewModel(
            currentMember: member,
            members: [member],
            shiftRepository: InMemoryShiftRepository(items: [requestedShift]),
            shiftSwapRequestRepository: repository,
            nowMillisProvider: nowMillisProvider
        )
        model.shiftsFeed = [requestedShift]
        return SubmissionFixture(member: member, shift: requestedShift, repository: repository, model: model)
    }

    private func finishCreate(in fixture: SubmissionFixture, with failure: ShiftSwapCommandError) async throws {
        let model = fixture.model
        try #require(model.prepareShiftSwapForm(for: fixture.shift.id) == .create)
        model.updateShiftSwapDraft { $0.reason = "Compromiso personal" }
        let send = try #require(model.startSavingShiftSwapRequest(showsUncertainty: true))
        try await fixture.repository.waitUntilTransitionStarts(0)
        await fixture.repository.completeTransition(0, with: .failure(failure))
        #expect(await send.value == false)
        if failure == .unavailable {
            let automaticRead = try #require(model.shiftsRefreshTask)
            try await fixture.repository.waitUntilSwapReadStarts(0)
            await fixture.repository.completeSwapRead(0, with: .failure(.unavailable(resource: "shiftSwapRequests")))
            await automaticRead.value
        }
    }
}

@MainActor
private struct SubmissionFixture {
    let member: Member
    let shift: ShiftAssignment
    let repository: ControlledShiftSwapMutationRepository
    let model: ShiftsFeatureViewModel

    var openRequest: ShiftSwapRequest {
        shiftSwapRequest(id: "open", requestedShiftId: shift.id, requesterUserId: member.id, candidates: [])
    }
}

enum ShiftCreateDeadlineScenario: CaseIterable {
    case direct
    case queued
    case queuedAfterFeedClears
}

enum SubmissionCheckOutcome: CaseIterable {
    case matching
    case otherRequests
    case failed

    var status: ShiftSwapSubmissionStatus {
        switch self {
        case .matching: .found
        case .otherRequests: .notFound
        case .failed: .failed
        }
    }

    @MainActor fileprivate func read(_ fixture: SubmissionFixture) -> ControlledShiftSwapReadOutcome {
        switch self {
        case .matching:
            .success([fixture.openRequest])
        case .otherRequests:
            .success([
                shiftSwapRequest(
                    id: "foreign", requestedShiftId: fixture.shift.id, requesterUserId: "other", candidates: []
                ),
                shiftSwapRequest(
                    id: "other_shift", requestedShiftId: "other", requesterUserId: fixture.member.id, candidates: []
                ),
                shiftSwapRequest(
                    id: "closed", requestedShiftId: fixture.shift.id, requesterUserId: fixture.member.id,
                    candidates: [], status: .cancelled
                )
            ])
        case .failed:
            .failure(.unavailable(resource: "shiftSwapRequests"))
        }
    }
}
