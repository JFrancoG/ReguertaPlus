import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapApplyExpiryFeedbackTests {
    enum AvailableSnapshot: CaseIterable {
        case requestedDelivery
        case deliveryRemovedDuringSend
        case onlyOfferedDelivery
        case market
        case neitherShift
        case leavesBoard

        var usesDeliveryCopy: Bool {
            self == .requestedDelivery || self == .deliveryRemovedDuringSend || self == .onlyOfferedDelivery
        }
    }

    @Test(arguments: AvailableSnapshot.allCases)
    func serverExpiryHidesOnlyTheRejectedOfferAndRefreshes(_ snapshot: AvailableSnapshot) async throws {
        let fixture = try makeFixture(includeAlternate: true)
        let root = fixture.root
        let model = root.shiftsViewModel
        model.shiftsFeed = switch snapshot {
        case .requestedDelivery, .deliveryRemovedDuringSend:
            [fixture.requestedShift(type: .delivery, dateMillis: 200)]
        case .onlyOfferedDelivery: [fixture.offeredShift(type: .delivery, dateMillis: 1_209_600_101)]
        case .market: [fixture.requestedShift(type: .market, dateMillis: 200)]
        case .neitherShift, .leavesBoard: []
        }
        let apply = try #require(root.startApplyingShiftSwap(requestId: fixture.request.id, candidate: fixture.candidate))
        try await fixture.repository.waitUntilTransitionStarts()
        if snapshot == .leavesBoard {
            root.homeDestination = .dashboard
        }
        if snapshot == .deliveryRemovedDuringSend {
            model.shiftsFeed = []
        }
        await fixture.repository.completeTransition(with: .failure(.applyCandidateExpired))
        #expect(await apply.value == false)
        try await fixture.repository.waitUntilSwapReadStarts()
        let refresh = try #require(model.shiftsRefreshTask)
        #expect(model.visibleShiftSwapActivity.availableResponses.map(\.candidate) == [fixture.alternate])
        if snapshot != .leavesBoard {
            let dialog = try #require(root.visibleShiftSwapFeedback)
            #expect(dialog.feedback == .applyCandidateExpired(isDelivery: snapshot.usesDeliveryCopy))
            root.dismissShiftSwapFeedback(id: dialog.id)
        }
        await fixture.repository.completeSwapRead(with: .success([fixture.request]))
        await refresh.value
        if snapshot == .leavesBoard {
            root.homeDestination = .shifts
        }
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(model.visibleShiftSwapActivity.availableResponses.map(\.candidate) == [fixture.alternate])
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(fixture.repository.records().map(\.kind) == [.apply])
    }

    enum LocalDeadline: CaseIterable {
        case deliveryAtThreshold
        case deliveryBelowThreshold
        case marketAtThreshold
        case marketInPast
        case requestedShiftAtDeadline
        case requestedShiftInPast
        case requestedAndOfferedExpired
        case candidateDateMissing

        var shouldShowOffer: Bool {
            switch self {
            case .deliveryBelowThreshold, .marketInPast, .requestedShiftAtDeadline,
                 .requestedShiftInPast, .requestedAndOfferedExpired: false
            default: true
            }
        }
    }

    @Test(arguments: LocalDeadline.allCases)
    func lookupUsesOriginalStartAndPreservesOfferedDeadlineRules(_ deadline: LocalDeadline) throws {
        let fixture = try makeFixture()
        let model = fixture.root.shiftsViewModel
        let type: ShiftType = deadline == .marketAtThreshold || deadline == .marketInPast ? .market : .delivery
        let requestIsPast = deadline == .requestedShiftInPast || deadline == .requestedAndOfferedExpired
        let requestedDate: Int64 = switch deadline {
        case .requestedShiftAtDeadline: 100
        case .requestedShiftInPast, .requestedAndOfferedExpired: 99
        default: 200
        }
        let offeredDate: Int64 = switch deadline {
        case .deliveryAtThreshold, .requestedShiftAtDeadline, .requestedShiftInPast: 1_209_600_100
        case .deliveryBelowThreshold, .requestedAndOfferedExpired: 1_209_600_099
        case .marketAtThreshold: 100
        case .marketInPast: 99
        case .candidateDateMissing: 0
        }
        model.shiftsFeed = [fixture.requestedShift(type: type, dateMillis: requestedDate)]
        if deadline != .candidateDateMissing {
            model.shiftsFeed.append(fixture.offeredShift(type: type, dateMillis: offeredDate))
        }
        let activity = model.visibleShiftSwapActivity
        #expect(model.hasRequestedShiftPassed(for: fixture.request) == requestIsPast)
        #expect(activity.availableResponses.map(\.candidate) == (deadline.shouldShowOffer ? [fixture.candidate] : []))
        #expect(activity.outgoing == (deadline.shouldShowOffer ? [] : [fixture.request]))
    }

    @Test func staleTapAfterLocalDeadlineSkipsTheCommandAndKeepsTheRequestOpen() async throws {
        let fixture = try makeFixture()
        let root = fixture.root
        let model = root.shiftsViewModel
        model.shiftsFeed = [
            fixture.requestedShift(type: .delivery, dateMillis: 200),
            fixture.offeredShift(type: .delivery, dateMillis: 1_209_600_100)
        ]
        #expect(model.visibleShiftSwapActivity.availableResponses.map(\.candidate) == [fixture.candidate])
        fixture.clock.nowMillis += 1
        #expect(root.startApplyingShiftSwap(requestId: fixture.request.id, candidate: fixture.candidate) == nil)
        try await fixture.repository.waitUntilSwapReadStarts()
        let refresh = try #require(model.shiftsRefreshTask)
        let dialog = try #require(root.visibleShiftSwapFeedback)
        #expect(dialog.feedback == .applyCandidateExpired(isDelivery: true))
        root.dismissShiftSwapFeedback(id: dialog.id)

        fixture.clock.nowMillis -= 1
        await fixture.repository.completeSwapRead(with: .success([fixture.request]))
        await refresh.value
        #expect(model.visibleShiftSwapActivity.availableResponses.isEmpty)
        #expect(model.visibleShiftSwapActivity.outgoing == [fixture.request])
        #expect(!model.awaitsEligibleShiftSwapResponse(for: fixture.request))
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(fixture.repository.records().isEmpty)
    }

    private func makeFixture(includeAlternate: Bool = false) throws -> ExpiryFixture {
        let repository = ControlledShiftSwapMutationRepository(readOperationCount: 1)
        let member = shiftMember(id: "member_expiry", displayName: "Marta")
        let clock = ExpiryClock()
        let root = makeShiftSwapOwnershipRootViewModel(
            member: member, shiftSwapRequestRepository: repository, nowMillisProvider: { clock.nowMillis }
        )
        seedControlledPublicMutationState(.apply, viewModel: root.shiftsViewModel, member: member, suffix: "_expiry")
        root.shellState = AuthShellState(backStack: [.home])
        root.homeDestination = .shifts
        let original = try #require(root.shiftsViewModel.shiftSwapRequests.first)
        let candidate = try #require(original.candidates.first)
        let alternate = ShiftSwapCandidate(userId: "another-candidate", shiftId: "another-shift")
        let reply = availableShiftSwapResponse(userId: alternate.userId, shiftId: alternate.shiftId)
        let request = includeAlternate ? shiftSwapRequest(
            id: original.id,
            requestedShiftId: original.requestedShiftId,
            requesterUserId: original.requesterUserId,
            candidates: original.candidates + [alternate],
            responses: original.responses + [reply]
        ) : original
        root.shiftsViewModel.shiftSwapRequests = [request]
        return ExpiryFixture(root: root, repository: repository, clock: clock, request: request,
                             candidate: candidate, alternate: alternate)
    }
}

@MainActor
private final class ExpiryClock {
    var nowMillis: Int64 = 100
}

@MainActor
private struct ExpiryFixture {
    let root: AccessRootViewModel
    let repository: ControlledShiftSwapMutationRepository
    let clock: ExpiryClock
    let request: ShiftSwapRequest
    let candidate: ShiftSwapCandidate
    let alternate: ShiftSwapCandidate

    func requestedShift(type: ShiftType, dateMillis: Int64) -> ShiftAssignment {
        shift(
            id: request.requestedShiftId,
            type: type,
            dateMillis: dateMillis,
            assignedUserIds: [request.requesterUserId]
        )
    }

    func offeredShift(type: ShiftType, dateMillis: Int64) -> ShiftAssignment {
        shift(id: candidate.shiftId, type: type, dateMillis: dateMillis, assignedUserIds: [candidate.userId])
    }
}
