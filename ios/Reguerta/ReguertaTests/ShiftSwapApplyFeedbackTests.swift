import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapApplyFeedbackTests {
    @Test(arguments: [false, true])
    func unavailableCandidateOnlyRefreshesWhenAsked(_ refresh: Bool) async throws {
        let fixture = try makeFixture(reads: refresh ? 1 : 0)
        let root = fixture.root
        let model = root.shiftsViewModel
        let dialog = try await rejectApply(in: fixture)
        #expect(dialog.feedback == .candidateUnavailable)
        #expect(fixture.repository.swapReadCount() == 0)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(model.visibleShiftSwapActivity.availableResponses.first?.request == fixture.availableRequest)
        root.refreshAfterShiftSwapFeedback(id: UUID())
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)

        if refresh {
            root.refreshAfterShiftSwapFeedback(id: dialog.id)
            #expect(root.visibleShiftSwapFeedback == nil)
            try await publishUnavailableCandidate(in: fixture)
            #expect(model.visibleShiftSwapActivity.availableResponses.isEmpty)
            #expect(model.visibleShiftSwapActivity.outgoing == [fixture.unavailableRequest])
        } else {
            root.dismissShiftSwapFeedback(id: dialog.id)
            #expect(model.visibleShiftSwapActivity.availableResponses.first?.request == fixture.availableRequest)
        }

        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == (refresh ? 1 : 0))
        verifySingleApply(in: fixture)
    }

    @Test
    func refreshDuringAnExistingReadKeepsTheDialog() async throws {
        let fixture = try makeFixture(reads: 2)
        let root = fixture.root
        let model = root.shiftsViewModel
        model.requestShiftBoardRefresh()
        try await fixture.repository.waitUntilSwapReadStarts()
        let currentRead = try #require(model.shiftsRefreshTask)
        let dialog = try await rejectApply(in: fixture)

        root.refreshAfterShiftSwapFeedback(id: dialog.id)
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(!fixture.repository.wasSwapReadCancelled())

        await fixture.repository.completeSwapRead(with: .success([fixture.availableRequest]))
        await currentRead.value
        root.refreshAfterShiftSwapFeedback(id: dialog.id)
        try await publishUnavailableCandidate(in: fixture, readIndex: 1)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(fixture.repository.swapReadCount() == 2)
        verifySingleApply(in: fixture)
    }

    @Test
    func unrelatedApplyConflictStillUsesExistingFeedback() async throws {
        let fixture = try makeFixture()
        let model = fixture.root.shiftsViewModel
        let task = try startApply(in: fixture)
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .failure(.conflict(code: "shift_swap_stale")))
        #expect(await task.value == false)
        #expect(fixture.root.visibleShiftSwapFeedback == nil)
        #expect(model.feedbackCenter.messageKey == AccessL10nKey.feedbackShiftSwapConflict)
        #expect(fixture.repository.swapReadCount() == 0)
        verifySingleApply(in: fixture)
    }

    @Test(arguments: [ShiftSwapCommandError.unavailable, .invalidData], [false, true])
    func automaticReadConfirmsTheSwapWithOrWithoutTheUncertaintyDialog(
        _ error: ShiftSwapCommandError,
        _ dismissUncertainty: Bool
    ) async throws {
        let fixture = try makeFixture(reads: 1)
        let root = fixture.root
        let (dialog, read) = try await beginUnconfirmedApply(in: fixture, error: error)
        root.refreshAfterShiftSwapFeedback(id: dialog.id)
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(!fixture.repository.wasSwapReadCancelled())
        if dismissUncertainty {
            root.dismissShiftSwapFeedback(id: dialog.id)
            #expect(root.visibleShiftSwapFeedback == nil)
            let requestId = fixture.availableRequest.id
            #expect(root.startApplyingShiftSwap(requestId: requestId, candidate: fixture.candidate) == nil)
        }

        await fixture.repository.completeSwapRead(with: .success([appliedRequest(in: fixture)]))
        await read.value
        try dismissVerifiedSwap(in: fixture)
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        #expect(fixture.repository.swapReadCount() == 1)
        verifySingleApply(in: fixture)
    }

    @Test
    func acknowledgedSwapUsesOnlyTheRetryCardAndDoesNotRestoreTheFailureAfterDismissal() async throws {
        let fixture = try makeFixture(reads: 2)
        let model = fixture.root.shiftsViewModel
        let task = try startApply(in: fixture)
        try await fixture.repository.waitUntilTransitionStarts()
        let result = ShiftSwapTransitionResult(requestId: fixture.availableRequest.id, candidateCount: nil)
        await fixture.repository.completeTransition(with: .success(result))
        #expect(await task.value)

        try await fixture.repository.waitUntilSwapReadStarts()
        let automaticRead = try #require(model.shiftsRefreshTask)
        await fixture.repository.completeSwapRead(with: .failure(.unavailable(resource: "shiftSwapRequests")))
        await automaticRead.value

        #expect(model.hasShiftsLoadFailure)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.root.visibleShiftSwapFeedback == nil)

        model.requestShiftBoardRefresh()
        try await fixture.repository.waitUntilSwapReadStarts(1)
        let retry = try #require(model.shiftsRefreshTask)
        await fixture.repository.completeSwapRead(1, with: .success([appliedRequest(in: fixture)]))
        await retry.value

        #expect(!model.hasShiftsLoadFailure)
        try dismissVerifiedSwap(in: fixture)
        #expect(fixture.root.visibleAppliedShiftSwapFeedback == nil)
        #expect(fixture.repository.swapReadCount() == 2)
        verifySingleApply(in: fixture)
    }

    @Test
    func checkReadsWithoutResendingAndHandsOffOnlyAfterExactConfirmation() async throws {
        let fixture = try makeFixture(reads: 3)
        let root = fixture.root
        let model = root.shiftsViewModel
        let (dialog, automaticRead) = try await beginUnconfirmedApply(in: fixture)
        await fixture.repository.completeSwapRead(with: .failure(.unavailable(resource: "shiftSwapRequests")))
        await automaticRead.value
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        #expect(model.hasShiftsLoadFailure)
        #expect(model.feedbackCenter.messageKey == nil)

        let otherApplied = appliedRequest(in: fixture, otherRequest: true)
        try await check(in: fixture, dialog: dialog, readIndex: 1, requests: [fixture.availableRequest, otherApplied])
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        let applied = appliedRequest(in: fixture)
        try await check(in: fixture, dialog: dialog, readIndex: 2, requests: [otherApplied, applied])
        try dismissVerifiedSwap(in: fixture)
        #expect(root.visibleAppliedShiftSwapFeedback?.requestID == otherApplied.id)
        #expect(fixture.repository.swapReadCount() == 3)
        verifySingleApply(in: fixture)
    }

    @Test
    func terminalUnappliedRequestDoesNotShowSuccessOrRestoreUncertainty() async throws {
        let fixture = try makeFixture(reads: 2)
        let root = fixture.root
        let (_, automaticRead) = try await beginUnconfirmedApply(in: fixture)
        let request = fixture.availableRequest
        let cancelled = shiftSwapRequest(
            id: request.id,
            requestedShiftId: request.requestedShiftId,
            requesterUserId: request.requesterUserId,
            candidates: request.candidates,
            responses: request.responses,
            status: .cancelled
        )
        await fixture.repository.completeSwapRead(with: .success([cancelled]))
        await automaticRead.value
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        #expect(root.shiftsViewModel.visibleShiftSwapActivity.historyCards == [cancelled])

        root.shiftsViewModel.requestShiftBoardRefresh()
        try await fixture.repository.waitUntilSwapReadStarts(1)
        let currentRead = try #require(root.shiftsViewModel.shiftsRefreshTask)
        await fixture.repository.completeSwapRead(1, with: .success([]))
        await currentRead.value

        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        verifySingleApply(in: fixture)
    }

    @Test(arguments: [false, true])
    func lateUnavailableCandidateCannotShowOnANewVisitOrAfterSignOut(_ signsOut: Bool) async throws {
        let fixture = try makeFixture()
        let root = fixture.root
        let task = try startApply(in: fixture)
        try await fixture.repository.waitUntilTransitionStarts()
        if signsOut {
            root.sessionViewModel.mode = .signedOut
            root.shiftsViewModel.handleSessionModeChange(.signedOut)
        } else {
            root.homeDestination = .dashboard
            root.homeDestination = .shifts
        }
        await fixture.repository.completeTransition(with: .failure(.conflict(code: "available_response_required")))
        #expect(await task.value == false)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 0)
        verifySingleApply(in: fixture)
    }

    private func rejectApply(in fixture: ApplyFixture) async throws -> ShiftSwapRouteFeedbackPresentation {
        let task = try startApply(in: fixture)
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .failure(.conflict(code: "available_response_required")))
        #expect(await task.value == false)
        return try #require(fixture.root.visibleShiftSwapFeedback)
    }

    private func beginUnconfirmedApply(
        in fixture: ApplyFixture,
        error: ShiftSwapCommandError = .unavailable
    ) async throws -> (ShiftSwapRouteFeedbackPresentation, Task<Void, Never>) {
        let root = fixture.root
        let task = try startApply(in: fixture)
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .failure(error))
        #expect(await task.value == false)
        try await fixture.repository.waitUntilSwapReadStarts()
        let read = try #require(root.shiftsViewModel.shiftsRefreshTask)
        let dialog = try #require(root.visibleShiftSwapFeedback)
        guard case .applyUnconfirmed(let requestID, _) = dialog.feedback else {
            throw ApplyFixtureError.expectedUnconfirmedApply
        }
        #expect(requestID == fixture.availableRequest.id)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        return (dialog, read)
    }

    private func check(
        in fixture: ApplyFixture,
        dialog: ShiftSwapRouteFeedbackPresentation,
        readIndex: Int,
        requests: [ShiftSwapRequest]
    ) async throws {
        let root = fixture.root
        root.refreshAfterShiftSwapFeedback(id: dialog.id)
        try await fixture.repository.waitUntilSwapReadStarts(readIndex)
        let read = try #require(root.shiftsViewModel.shiftsRefreshTask)
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        root.refreshAfterShiftSwapFeedback(id: dialog.id)
        await fixture.repository.completeSwapRead(readIndex, with: .success(requests))
        await read.value
    }

    private func dismissVerifiedSwap(in fixture: ApplyFixture) throws {
        let root = fixture.root
        #expect(root.visibleShiftSwapFeedback == nil)
        let verified = try #require(root.visibleAppliedShiftSwapFeedback)
        #expect(verified.requestID == fixture.availableRequest.id)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        root.dismissAppliedShiftSwapFeedback(verified)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
    }

    private func appliedRequest(in fixture: ApplyFixture, otherRequest: Bool = false) -> ShiftSwapRequest {
        let open = fixture.availableRequest
        return ShiftSwapRequest(
            id: otherRequest ? "different_applied_request" : open.id,
            requestedShiftId: open.requestedShiftId,
            requesterUserId: open.requesterUserId,
            reason: open.reason,
            status: .applied,
            candidates: open.candidates,
            responses: open.responses,
            selectedCandidateUserId: fixture.candidate.userId,
            selectedCandidateShiftId: fixture.candidate.shiftId,
            requestedAtMillis: otherRequest ? open.requestedAtMillis + 1 : open.requestedAtMillis,
            confirmedAtMillis: 20,
            appliedAtMillis: 20
        )
    }

    private func startApply(in fixture: ApplyFixture) throws -> Task<Bool, Never> {
        try #require(fixture.root.startApplyingShiftSwap(
            requestId: fixture.availableRequest.id,
            candidate: fixture.candidate
        ))
    }

    private func publishUnavailableCandidate(in fixture: ApplyFixture, readIndex: Int = 0) async throws {
        try await fixture.repository.waitUntilSwapReadStarts(readIndex)
        let read = try #require(fixture.root.shiftsViewModel.shiftsRefreshTask)
        await fixture.repository.completeSwapRead(readIndex, with: .success([fixture.unavailableRequest]))
        await read.value
    }

    private func verifySingleApply(in fixture: ApplyFixture) {
        let records = fixture.repository.records()
        #expect(records.map(\.kind) == [.apply])
        #expect(records.map(\.requestId) == [fixture.availableRequest.id])
        #expect(records.map(\.candidateShiftId) == [fixture.candidate.shiftId])
    }

    private func makeFixture(reads: Int = 0) throws -> ApplyFixture {
        let repository = ControlledShiftSwapMutationRepository(readOperationCount: reads)
        let member = shiftMember(id: "member_apply", displayName: "Marta")
        let root = makeShiftSwapOwnershipRootViewModel(member: member, shiftSwapRequestRepository: repository)
        seedControlledPublicMutationState(.apply, viewModel: root.shiftsViewModel, member: member, suffix: "_dialogue")
        root.shellState = AuthShellState(backStack: [.home])
        root.homeDestination = .shifts
        let option = try #require(root.shiftsViewModel.visibleShiftSwapActivity.availableResponses.first)
        let response = ShiftSwapResponse(
            userId: option.candidate.userId,
            shiftId: option.candidate.shiftId,
            status: .unavailable,
            respondedAtMillis: 20
        )
        return ApplyFixture(
            root: root,
            repository: repository,
            availableRequest: option.request,
            candidate: option.candidate,
            unavailableRequest: shiftSwapRequest(
                id: option.request.id,
                requestedShiftId: option.request.requestedShiftId,
                requesterUserId: member.id,
                candidates: option.request.candidates,
                responses: [response]
            )
        )
    }
}

extension ShiftSwapApplyFeedbackTests {
    @Test(arguments: [false, true])
    func changedAssignmentsHideOnlyTheRejectedOfferAcrossRefresh(_ hasAlternateOffer: Bool) async throws {
        let fixture = try makeFixture(reads: 2)
        let root = fixture.root
        let model = root.shiftsViewModel
        let original = fixture.availableRequest
        let alternate = ShiftSwapCandidate(userId: "alternate-member", shiftId: fixture.candidate.shiftId)
        let alternateReply = availableShiftSwapResponse(userId: alternate.userId, shiftId: alternate.shiftId)
        let request = hasAlternateOffer ? shiftSwapRequest(
            id: original.id,
            requestedShiftId: original.requestedShiftId,
            requesterUserId: original.requesterUserId,
            candidates: original.candidates + [alternate],
            responses: original.responses + [alternateReply]
        ) : original
        model.shiftSwapRequests = [request]
        model.requestShiftBoardRefresh()
        try await fixture.repository.waitUntilSwapReadStarts()
        let staleRead = try #require(model.shiftsRefreshTask)
        let task = try startApply(in: fixture)
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .failure(.shiftAssignmentsChanged))
        #expect(await task.value == false)
        try await fixture.repository.waitUntilSwapReadStarts(1)
        let refresh = try #require(model.shiftsRefreshTask)
        let dialog = try #require(root.visibleShiftSwapFeedback)
        #expect(dialog.feedback == .applyAssignmentsChanged)
        #expect(fixture.repository.wasSwapReadCancelled())
        verifyRemainingOffers(in: fixture, request: request, alternate: hasAlternateOffer ? alternate : nil)

        root.dismissShiftSwapFeedback(id: dialog.id)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.startApplyingShiftSwap(requestId: request.id, candidate: fixture.candidate) == nil)
        await fixture.repository.completeSwapRead(with: .success([request]))
        await staleRead.value
        let outcome: ControlledShiftSwapReadOutcome = hasAlternateOffer
            ? .success([request]) : .failure(.unavailable(resource: "shiftSwapRequests"))
        await fixture.repository.completeSwapRead(1, with: outcome)
        await refresh.value
        root.homeDestination = .dashboard
        root.homeDestination = .shifts
        verifyRemainingOffers(in: fixture, request: request, alternate: hasAlternateOffer ? alternate : nil)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(model.shiftsLoadFailure == (hasAlternateOffer ? nil : .load))
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 2)
        verifySingleApply(in: fixture)
    }

    @Test(arguments: [false, true])
    func applyRequiresBothKnownAssignmentsButAcceptsPersistedHelpers(_ reassignsRequester: Bool) throws {
        let fixture = try makeFixture()
        let model = fixture.root.shiftsViewModel
        let request = fixture.availableRequest
        let shifts = [
            (request.requestedShiftId, request.requesterUserId),
            (fixture.candidate.shiftId, fixture.candidate.userId)
        ]
        model.shiftsFeed = shifts.enumerated().map { index, assignment in
            shift(
                id: assignment.0,
                type: .delivery,
                dateMillis: 1_800_000_000 + Int64(index),
                assignedUserIds: ["other-member"],
                helperUserId: assignment.1
            )
        }
        #expect(model.visibleShiftSwapActivity.availableResponses.map(\.candidate) == [fixture.candidate])
        model.shiftSwapRequests = [fixture.unavailableRequest]
        #expect(fixture.root.startApplyingShiftSwap(requestId: request.id, candidate: fixture.candidate) == nil)
        model.shiftSwapRequests = [request]
        let changed = reassignsRequester ? 0 : 1
        model.shiftsFeed[changed] = shift(
            id: shifts[changed].0,
            type: .delivery,
            dateMillis: 1_800_000_000 + Int64(changed),
            assignedUserIds: ["other-member"]
        )
        verifyRemainingOffers(in: fixture, request: request, alternate: nil)
        #expect(fixture.root.startApplyingShiftSwap(requestId: request.id, candidate: fixture.candidate) == nil)
        #expect(fixture.repository.records().isEmpty)
    }

    private func verifyRemainingOffers(
        in fixture: ApplyFixture,
        request: ShiftSwapRequest,
        alternate: ShiftSwapCandidate?
    ) {
        let model = fixture.root.shiftsViewModel
        let activity = model.visibleShiftSwapActivity
        #expect(activity.availableResponses.map(\.candidate) == [alternate].compactMap { $0 })
        #expect(activity.outgoing == (alternate == nil ? [request] : []))
        if alternate == nil {
            let awaitsResponse = model.awaitsEligibleShiftSwapResponse(for: request)
            let status = ShiftSwapCopy.localized.outgoingStatus(request, awaitsResponse)
            #expect(["No hay socios disponibles", "No members are available"].contains(status))
        }
    }
}

private enum ApplyFixtureError: Error {
    case expectedUnconfirmedApply
}

private struct ApplyFixture {
    let root: AccessRootViewModel
    let repository: ControlledShiftSwapMutationRepository
    let availableRequest: ShiftSwapRequest
    let candidate: ShiftSwapCandidate
    let unavailableRequest: ShiftSwapRequest
}
