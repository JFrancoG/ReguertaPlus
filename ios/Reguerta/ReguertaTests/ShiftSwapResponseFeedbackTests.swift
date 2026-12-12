import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapResponseFeedbackTests {
    @Test(arguments: [true, false])
    func responseFeedbackSurvivesReadBackUntilDismissed(_ readBackSucceeds: Bool) async throws {
        let fixture = try makeResponseFixture(readOperationCount: 1)
        let root = fixture.root
        let model = root.shiftsViewModel
        let task = try #require(root.startRespondingToShiftSwap(
            requestId: fixture.requestId, candidateShiftId: fixture.candidateShiftId, response: .available
        ))
        try await fixture.repository.waitUntilTransitionStarts()
        #expect(root.visibleShiftSwapFeedback == nil)

        await fixture.repository.completeTransition(with: .success(fixture.acknowledgement))
        await task.value
        try await fixture.repository.waitUntilSwapReadStarts()
        let refresh = try #require(model.shiftsRefreshTask)
        let presentation = try #require(root.visibleShiftSwapFeedback)
        #expect(presentation.feedback == .responseRecorded(.available))

        if readBackSucceeds {
            await fixture.repository.completeSwapRead(with: .success([fixture.respondedRequest]))
        } else {
            await fixture.repository.completeSwapRead(with: .failure(.unavailable(resource: "shiftSwapRequests")))
        }
        await refresh.value
        #expect(root.visibleShiftSwapFeedback?.id == presentation.id)
        #expect(model.visibleShiftSwapActivity.incoming.isEmpty)
        let expectedFailure: ShiftsFeedLoadFailure? = readBackSucceeds
            ? nil : .acknowledgedReadBack(requestIDs: [fixture.requestId])
        #expect(model.shiftsLoadFailure == expectedFailure)
        #expect(model.feedbackCenter.messageKey == nil)

        root.dismissShiftSwapFeedback(id: presentation.id)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(model.shiftsLoadFailure == expectedFailure)
        #expect(model.feedbackCenter.messageKey == nil)
        root.homeDestination = .dashboard
        root.homeDestination = .shifts
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(fixture.repository.records().map(\.response) == [.available])
    }

    @Test(arguments: NonPresentingOutcome.allCases)
    func ignoresResponsesWithoutAnOwnedAvailableAcknowledgement(_ outcome: NonPresentingOutcome) async throws {
        let fixture = try makeResponseFixture()
        let root = fixture.root
        let model = root.shiftsViewModel
        let response: ShiftSwapResponseStatus = switch outcome {
        case .declined, .lateUnconfirmedDecline: .unavailable
        default: .available
        }
        let presentationTask = try #require(root.startRespondingToShiftSwap(
            requestId: fixture.requestId, candidateShiftId: fixture.candidateShiftId, response: response
        ))
        let mutation = try #require(model.shiftSwapMutationTask)
        try await fixture.repository.waitUntilTransitionStarts()

        switch outcome {
        case .unknownFailure:
            await fixture.repository.completeTransition(with: .failure(.unknown))
        case .lateUnconfirmed, .lateUnconfirmedDecline:
            root.homeDestination = .dashboard
            root.homeDestination = .shifts
            await fixture.repository.completeTransition(with: .failure(.unavailable))
        case .permissionDenied:
            await fixture.repository.completeTransition(with: .failure(.permissionDenied))
        case .unrelatedConflict:
            await fixture.repository.completeTransition(with: .failure(.conflict(code: "shift_swap_stale")))
        case .lateClosed:
            root.homeDestination = .dashboard
            root.homeDestination = .shifts
            await fixture.repository.completeTransition(with: .failure(.conflict(code: "shift_swap_closed")))
        case .returnedToRoute:
            root.homeDestination = .dashboard
            root.homeDestination = .shifts
            await fixture.repository.completeTransition(with: .success(fixture.acknowledgement))
        case .signedOut:
            root.sessionViewModel.mode = .signedOut
            model.handleSessionModeChange(.signedOut)
            await fixture.repository.completeTransition(with: .success(fixture.acknowledgement))
        case .declined:
            await fixture.repository.completeTransition(with: .success(fixture.acknowledgement))
        }
        _ = await mutation.value
        await presentationTask.value

        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(model.feedbackCenter.messageKey == outcome.expectedBanner)
        #expect(fixture.repository.records().map(\.response) == [response])
    }

    @Test(arguments: [ShiftSwapResponseStatus.available, .unavailable], [false, true])
    func closedFeedbackOnlyRefreshesWhenAsked(_ response: ShiftSwapResponseStatus, _ refresh: Bool) async throws {
        let fixture = try makeResponseFixture(readOperationCount: refresh ? 1 : 0)
        let root = fixture.root
        let model = root.shiftsViewModel
        let task = try #require(root.startRespondingToShiftSwap(
            requestId: fixture.requestId, candidateShiftId: fixture.candidateShiftId, response: response
        ))
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .failure(.conflict(code: "shift_swap_closed")))
        await task.value

        let presentation = try #require(root.visibleShiftSwapFeedback)
        #expect(presentation.feedback == .responseClosed)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 0)
        root.refreshAfterShiftSwapFeedback(id: UUID())
        #expect(root.visibleShiftSwapFeedback?.id == presentation.id)

        if refresh {
            root.refreshAfterShiftSwapFeedback(id: presentation.id)
            try await fixture.repository.waitUntilSwapReadStarts()
            let read = try #require(model.shiftsRefreshTask)
            await fixture.repository.completeSwapRead(with: .success([fixture.closedRequest]))
            await read.value
            #expect(model.visibleShiftSwapActivity.incoming.isEmpty)
            #expect(model.visibleShiftSwapActivity.historyCards == [fixture.closedRequest])
        } else {
            root.dismissShiftSwapFeedback(id: presentation.id)
            #expect(model.visibleShiftSwapActivity.incoming.first?.0.id == fixture.requestId)
        }
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(fixture.repository.swapReadCount() == (refresh ? 1 : 0))
        #expect(fixture.repository.records().map(\.response) == [response])
    }

    @Test(arguments: [ShiftSwapResponseStatus.available, .unavailable], [false, true])
    func automaticReadConfirmsAnOwnedResponseUnlessDismissed(
        _ response: ShiftSwapResponseStatus,
        _ dismissBeforeRead: Bool
    ) async throws {
        let fixture = try makeResponseFixture(response: response, readOperationCount: 1)
        let root = fixture.root
        let (presentation, read) = try await loseResponseAcknowledgement(in: fixture)
        root.refreshAfterShiftSwapFeedback(id: presentation.id)
        #expect(fixture.repository.swapReadCount() == 1)
        if dismissBeforeRead {
            root.dismissShiftSwapFeedback(id: presentation.id)
            #expect(root.visibleShiftSwapFeedback == nil)
            let opposite: ShiftSwapResponseStatus = response == .available ? .unavailable : .available
            #expect(root.startRespondingToShiftSwap(
                requestId: fixture.requestId,
                candidateShiftId: fixture.candidateShiftId,
                response: opposite
            ) == nil)
        }

        await fixture.repository.completeSwapRead(with: .success([ReadEvidence.exact.request(in: fixture)]))
        await read.value
        #expect(root.visibleShiftSwapFeedback?.feedback == (dismissBeforeRead ? nil : .responseRecorded(response)))
        if !dismissBeforeRead {
            #expect(root.visibleShiftSwapFeedback?.id == presentation.id)
        }
        #expect(root.shiftsViewModel.visibleShiftSwapActivity.incoming.isEmpty)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(fixture.repository.records().map(\.response) == [response])
    }

    @Test(arguments: [ShiftSwapResponseStatus.available, .unavailable], ReadEvidence.allCases)
    func checkReadsWithoutResendingAndRequiresExactOpenResponse(
        _ response: ShiftSwapResponseStatus,
        _ evidence: ReadEvidence
    ) async throws {
        let readOperationCount = evidence.hidesUnconfirmedFeedback ? 3 : 2
        let fixture = try makeResponseFixture(response: response, readOperationCount: readOperationCount)
        let root = fixture.root
        let (presentation, automaticRead) = try await loseResponseAcknowledgement(in: fixture)
        await fixture.repository.completeSwapRead(with: .failure(.unavailable(resource: "shiftSwapRequests")))
        await automaticRead.value
        #expect(root.visibleShiftSwapFeedback?.feedback == fixture.uncertainFeedback)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        #expect(root.shiftsViewModel.shiftsLoadFailure == .load)

        root.refreshAfterShiftSwapFeedback(id: presentation.id)
        try await fixture.repository.waitUntilSwapReadStarts(1)
        let manualRead = try #require(root.shiftsViewModel.shiftsRefreshTask)
        #expect(root.visibleShiftSwapFeedback?.id == presentation.id)
        root.refreshAfterShiftSwapFeedback(id: presentation.id)
        await fixture.repository.completeSwapRead(1, with: .success([evidence.request(in: fixture)]))
        await manualRead.value

        switch evidence {
        case .exact:
            #expect(root.visibleShiftSwapFeedback?.feedback == .responseRecorded(response))
        case .terminal:
            #expect(root.visibleShiftSwapFeedback == nil)
            #expect(root.shiftsViewModel.visibleShiftSwapActivity.history.first?.id == fixture.requestId)
        case .opposite:
            #expect(root.visibleShiftSwapFeedback == nil)
            #expect(root.shiftsViewModel.visibleShiftSwapActivity.incoming.isEmpty)
        default:
            #expect(root.visibleShiftSwapFeedback?.feedback == fixture.uncertainFeedback)
        }
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 2)
        #expect(fixture.repository.records().map(\.response) == [response])
        if evidence.hidesUnconfirmedFeedback {
            try await verifyResolvedResponseStaysDismissed(in: fixture)
        }
    }

    enum NonPresentingOutcome: CaseIterable {
        case declined
        case lateUnconfirmedDecline
        case unknownFailure
        case lateUnconfirmed
        case returnedToRoute
        case signedOut
        case unrelatedConflict
        case permissionDenied
        case lateClosed

        var expectedBanner: String? {
            switch self {
            case .unrelatedConflict: AccessL10nKey.feedbackShiftSwapConflict
            case .permissionDenied: AccessL10nKey.feedbackShiftSwapPermissionDenied
            case .unknownFailure: AccessL10nKey.feedbackUnableSaveChanges
            default: nil
            }
        }
    }

    enum ReadEvidence: CaseIterable {
        case exact
        case wrongRequest
        case wrongMember
        case wrongCandidateShift
        case opposite
        case terminal

        var hidesUnconfirmedFeedback: Bool { self == .opposite || self == .terminal }

        fileprivate func request(in fixture: ResponseFixture) -> ShiftSwapRequest {
            let request = fixture.respondedRequest
            let candidate = request.candidates[0]
            let opposite: ShiftSwapResponseStatus = fixture.response == .available ? .unavailable : .available
            let response = ShiftSwapResponse(
                userId: self == .wrongMember ? "different_member" : candidate.userId,
                shiftId: self == .wrongCandidateShift ? "different_shift" : candidate.shiftId,
                status: self == .opposite ? opposite : fixture.response,
                respondedAtMillis: 10
            )
            return shiftSwapRequest(
                id: self == .wrongRequest ? "different_request" : request.id,
                requestedShiftId: request.requestedShiftId,
                requesterUserId: request.requesterUserId,
                candidates: request.candidates,
                responses: [response],
                status: self == .terminal ? .cancelled : .open
            )
        }
    }

    private func verifyResolvedResponseStaysDismissed(in fixture: ResponseFixture) async throws {
        let root = fixture.root
        root.shiftsViewModel.requestShiftBoardRefresh()
        try await fixture.repository.waitUntilSwapReadStarts(2)
        let read = try #require(root.shiftsViewModel.shiftsRefreshTask)
        await fixture.repository.completeSwapRead(2, with: .success([]))
        await read.value
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(fixture.repository.records().map(\.response) == [fixture.response])
    }

    private func loseResponseAcknowledgement(
        in fixture: ResponseFixture
    ) async throws -> (ShiftSwapRouteFeedbackPresentation, Task<Void, Never>) {
        let root = fixture.root
        let task = try #require(root.startRespondingToShiftSwap(
            requestId: fixture.requestId,
            candidateShiftId: fixture.candidateShiftId,
            response: fixture.response
        ))
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .failure(.unavailable))
        await task.value
        try await fixture.repository.waitUntilSwapReadStarts()
        let read = try #require(root.shiftsViewModel.shiftsRefreshTask)
        let presentation = try #require(root.visibleShiftSwapFeedback)
        #expect(presentation.feedback == fixture.uncertainFeedback)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        return (presentation, read)
    }

    private func makeResponseFixture(
        response: ShiftSwapResponseStatus = .available,
        readOperationCount: Int = 0
    ) throws -> ResponseFixture {
        let repository = ControlledShiftSwapMutationRepository(readOperationCount: readOperationCount)
        let member = shiftMember(id: "member_response", displayName: "Pablo")
        let root = makeShiftSwapOwnershipRootViewModel(member: member, shiftSwapRequestRepository: repository)
        let suffix = "_feedback"
        seedControlledPublicMutationState(.respond, viewModel: root.shiftsViewModel, member: member, suffix: suffix)
        root.shellState = AuthShellState(backStack: [.home])
        root.homeDestination = .shifts
        let (request, candidate) = try #require(root.shiftsViewModel.visibleShiftSwapActivity.incoming.first)
        return ResponseFixture(
            root: root,
            repository: repository,
            requestId: request.id,
            candidateShiftId: candidate.shiftId,
            response: response,
            acknowledgement: controlledShiftSwapResult(.respond, suffix: suffix),
            respondedRequest: controlledReflectedShiftSwapRequest(.respond, member: member, suffix: suffix),
            closedRequest: shiftSwapRequest(
                id: request.id,
                requestedShiftId: request.requestedShiftId,
                requesterUserId: request.requesterUserId,
                candidates: request.candidates,
                status: .cancelled
            )
        )
    }
}

extension ShiftSwapResponseFeedbackTests {
    @Test(arguments: [ShiftSwapResponseStatus.available, .unavailable])
    func ineligibleResponseHidesOnlyThatCandidateWhileRefreshing(_ response: ShiftSwapResponseStatus) async throws {
        let fixture = try makeResponseFixture(readOperationCount: 2)
        let root = fixture.root
        let model = root.shiftsViewModel
        let (original, candidate) = try #require(model.visibleShiftSwapActivity.incoming.first)
        let alternate = ShiftSwapCandidate(userId: candidate.userId, shiftId: "alternate-candidate-shift")
        let request = shiftSwapRequest(
            id: original.id,
            requestedShiftId: original.requestedShiftId,
            requesterUserId: original.requesterUserId,
            candidates: [candidate, alternate]
        )
        model.shiftSwapRequests = [request]
        let task = try #require(root.startRespondingToShiftSwap(
            requestId: request.id, candidateShiftId: candidate.shiftId, response: response
        ))
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .failure(.responseShiftUnavailable))
        await task.value
        try await fixture.repository.waitUntilSwapReadStarts()
        let refresh = try #require(model.shiftsRefreshTask)
        let presentation = try #require(root.visibleShiftSwapFeedback)
        #expect(presentation.feedback == .responseShiftUnavailable)
        #expect(model.visibleShiftSwapActivity.incoming.map { $0.1 } == [alternate])
        root.dismissShiftSwapFeedback(id: presentation.id)
        #expect(root.visibleShiftSwapFeedback == nil)

        for status in [ShiftSwapResponseStatus.available, .unavailable] {
            #expect(root.startRespondingToShiftSwap(
                requestId: request.id, candidateShiftId: candidate.shiftId, response: status
            ) == nil)
        }
        await fixture.repository.completeSwapRead(with: .failure(.unavailable(resource: "shiftSwapRequests")))
        await refresh.value
        #expect(model.shiftsLoadFailure == .load)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(model.visibleShiftSwapActivity.incoming.map { $0.1 } == [alternate])
        root.homeDestination = .dashboard
        root.homeDestination = .shifts
        model.requestShiftBoardRefresh()
        try await fixture.repository.waitUntilSwapReadStarts(1)
        let retry = try #require(model.shiftsRefreshTask)
        await fixture.repository.completeSwapRead(1, with: .success([request]))
        await retry.value
        #expect(model.visibleShiftSwapActivity.incoming.map { $0.1 } == [alternate])
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(model.shiftsLoadFailure == nil)
        #expect(fixture.repository.swapReadCount() == 2)
        #expect(fixture.repository.records().map(\.response) == [response])
    }

    @Test func candidateInRequestCannotRespondWithAShiftAssignedToSomeoneElse() throws {
        let fixture = try makeResponseFixture()
        let model = fixture.root.shiftsViewModel
        let (_, candidate) = try #require(model.visibleShiftSwapActivity.incoming.first)
        model.shiftsFeed = [
            shift(id: candidate.shiftId, type: .delivery, dateMillis: 100, assignedUserIds: ["another-member"])
        ]
        #expect(model.visibleShiftSwapActivity.incoming.isEmpty)
        #expect(fixture.root.startRespondingToShiftSwap(
            requestId: fixture.requestId, candidateShiftId: candidate.shiftId, response: .available
        ) == nil)
        #expect(fixture.repository.records().isEmpty)
    }

    @Test(arguments: [ShiftSwapResponseStatus.available, .unavailable])
    func acknowledgedResponseKeepsItsReadBackFailureUntilTheExactResponseArrives(
        _ response: ShiftSwapResponseStatus
    ) async throws {
        let fixture = try makeResponseFixture(response: response, readOperationCount: 5)
        let root = fixture.root
        let model = root.shiftsViewModel
        let task = try #require(root.startRespondingToShiftSwap(
            requestId: fixture.requestId, candidateShiftId: fixture.candidateShiftId, response: response
        ))
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .success(fixture.acknowledgement))
        await task.value
        try await fixture.repository.waitUntilSwapReadStarts()
        let initialRead = try #require(model.shiftsRefreshTask)
        model.requestShiftsRefresh()
        await fixture.repository.completeSwapRead(with: .failure(.unavailable(resource: "superseded")))
        await initialRead.value
        #expect(model.shiftsLoadFailure == nil)
        if let presentation = root.visibleShiftSwapFeedback {
            root.dismissShiftSwapFeedback(id: presentation.id)
        }

        let failedRead = ControlledShiftSwapReadOutcome.failure(.unavailable(resource: "shiftSwapRequests"))
        let outcomes: [ControlledShiftSwapReadOutcome] = [
            failedRead, failedRead,
            .success([ReadEvidence.wrongCandidateShift.request(in: fixture)]),
            .success([ReadEvidence.exact.request(in: fixture)])
        ]
        for (index, outcome) in outcomes.enumerated() {
            if index > 0 {
                model.requestShiftBoardRefresh()
            }
            try await fixture.repository.waitUntilSwapReadStarts(index + 1)
            let refresh = try #require(model.shiftsRefreshTask)
            await fixture.repository.completeSwapRead(index + 1, with: outcome)
            await refresh.value

            let expectedFailure: ShiftsFeedLoadFailure? = index < outcomes.count - 1
                ? .acknowledgedReadBack(requestIDs: [fixture.requestId]) : nil
            #expect(model.shiftsLoadFailure == expectedFailure)
            #expect(model.visibleShiftSwapActivity.incoming.isEmpty)
            #expect(root.visibleShiftSwapFeedback == nil)
            #expect(model.feedbackCenter.messageKey == nil)
        }
        #expect(fixture.repository.swapReadCount() == 5)
        #expect(fixture.repository.records().map(\.response) == [response])
    }
}

private struct ResponseFixture {
    let root: AccessRootViewModel
    let repository: ControlledShiftSwapMutationRepository
    let requestId: String
    let candidateShiftId: String
    let response: ShiftSwapResponseStatus
    let acknowledgement: ShiftSwapTransitionResult
    let respondedRequest: ShiftSwapRequest
    let closedRequest: ShiftSwapRequest

    var uncertainFeedback: ShiftSwapRouteFeedback {
        .responseUnconfirmed(requestID: requestId, candidateShiftID: candidateShiftId, response: response)
    }
}
