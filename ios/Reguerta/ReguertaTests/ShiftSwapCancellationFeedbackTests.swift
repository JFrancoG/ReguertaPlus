import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapCancellationFeedbackTests {
    @Test(arguments: [ShiftSwapCommandError.permissionDenied, .conflict(code: "already_changed"), .invalidRequest])
    func definitiveRejectionLeavesTheRequestOpenAndRetryable(_ error: ShiftSwapCommandError) async throws {
        let fixture = makeFixture()
        let root = fixture.root
        let model = root.shiftsViewModel
        let task = try #require(root.startCancellingShiftSwap(requestId: fixture.requestId))
        try await fixture.repository.waitUntilTransitionStarts()
        #expect(root.visibleShiftSwapFeedback == nil)
        let readsBeforeRejection = fixture.repository.swapReadCount()
        await fixture.repository.completeTransition(with: .failure(error))
        #expect(await task.value == false)

        let dialog = try #require(root.visibleShiftSwapFeedback)
        #expect(dialog.feedback == .cancellationRejection)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(root.startCancellingShiftSwap(requestId: fixture.requestId) == nil)
        root.dismissShiftSwapFeedback(id: UUID())
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        root.dismissShiftSwapFeedback(id: dialog.id)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.homeDestination == .shifts)
        #expect(model.visibleShiftSwapActivity.outgoing.first?.status == .open)
        #expect(model.canSubmitShiftSwapRequestMutation(for: fixture.requestId))
        #expect(fixture.repository.swapReadCount() == readsBeforeRejection)
        #expect(fixture.repository.records().map(\.requestId) == [fixture.requestId])
    }

    @Test(arguments: [false, true], [ShiftSwapCommandError.permissionDenied, .unavailable])
    func lateCancellationFailureIsDiscarded(_ signsOut: Bool, _ error: ShiftSwapCommandError) async throws {
        let fixture = makeFixture()
        let root = fixture.root
        let task = try #require(root.startCancellingShiftSwap(requestId: fixture.requestId))
        try await fixture.repository.waitUntilTransitionStarts()
        if signsOut {
            root.sessionViewModel.mode = .signedOut
            root.shiftsViewModel.handleSessionModeChange(.signedOut)
        } else {
            root.homeDestination = .dashboard
            root.homeDestination = .shifts
        }
        await fixture.repository.completeTransition(with: .failure(error))
        #expect(await task.value == false)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.shiftsViewModel.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.records().count == 1)
    }

    @Test(arguments: [false, true])
    func checkCancellationOnlyReads(_ checksDuringReadBack: Bool) async throws {
        let fixture = makeFixture(reads: 2)
        let root = fixture.root
        let model = root.shiftsViewModel
        let initialRead = try await initiateUnconfirmedCancellation(fixture)
        let dialog = try #require(root.visibleShiftSwapFeedback)
        #expect(dialog.feedback == .cancellationUnconfirmed(requestID: fixture.requestId))
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(!model.canSubmitShiftSwapRequestMutation(for: fixture.requestId))

        if !checksDuringReadBack {
            await fixture.repository.completeSwapRead(with: .failure(.unavailable(resource: "swap request")))
            await initialRead.value
            #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
            #expect(model.hasShiftsLoadFailure)
            #expect(model.feedbackCenter.messageKey == nil)
        }

        root.refreshAfterShiftSwapFeedback(id: UUID())
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        root.refreshAfterShiftSwapFeedback(id: dialog.id)
        #expect(root.visibleShiftSwapFeedback == nil)
        let index = checksDuringReadBack ? 0 : 1
        try await fixture.repository.waitUntilSwapReadStarts(index)
        let checkedRead = try #require(model.shiftsRefreshTask)
        await fixture.repository.completeSwapRead(index, with: .success([fixture.cancelledRequest]))
        await checkedRead.value

        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(model.visibleShiftSwapActivity.historyCards == [fixture.cancelledRequest])
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == index + 1)
        #expect(fixture.repository.records().map(\.requestId) == [fixture.requestId])
    }

    @Test(arguments: [false, true])
    func onlyExactCanonicalCancellationUpdatesTheOpenDialog(_ hasExactRequest: Bool) async throws {
        let fixture = makeFixture(reads: 1)
        let root = fixture.root
        let model = root.shiftsViewModel
        let read = try await initiateUnconfirmedCancellation(fixture)
        let dialog = try #require(root.visibleShiftSwapFeedback)
        #expect(dialog.feedback == .cancellationUnconfirmed(requestID: fixture.requestId))

        let returnedRequest = hasExactRequest ? fixture.cancelledRequest : fixture.otherCancelledRequest
        await fixture.repository.completeSwapRead(with: .success([returnedRequest]))
        await read.value
        let current = try #require(root.visibleShiftSwapFeedback)
        #expect(current.id == dialog.id)
        let expected: ShiftSwapRouteFeedback = hasExactRequest
            ? .cancellationConfirmed : .cancellationUnconfirmed(requestID: fixture.requestId)
        #expect(current.feedback == expected)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(model.canSubmitShiftSwapRequestMutation(for: fixture.requestId) == hasExactRequest)
        root.dismissShiftSwapFeedback(id: current.id)
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(fixture.repository.records().map(\.requestId) == [fixture.requestId])
    }

    private func initiateUnconfirmedCancellation(_ fixture: CancellationFixture) async throws -> Task<Void, Never> {
        let root = fixture.root
        let model = root.shiftsViewModel
        let task = try #require(root.startCancellingShiftSwap(requestId: fixture.requestId))
        try await fixture.repository.waitUntilTransitionStarts()
        await fixture.repository.completeTransition(with: .failure(.unavailable))
        #expect(await task.value == false)
        try await fixture.repository.waitUntilSwapReadStarts()
        #expect(!model.canSubmitShiftSwapRequestMutation(for: fixture.requestId))
        return try #require(model.shiftsRefreshTask)
    }

    private func makeFixture(reads: Int = 0) -> CancellationFixture {
        let repository = ControlledShiftSwapMutationRepository(readOperationCount: reads)
        let member = shiftMember(id: "member_cancel_rejected", displayName: "Marta")
        let root = makeShiftSwapOwnershipRootViewModel(member: member, shiftSwapRequestRepository: repository)
        root.shellState = AuthShellState(backStack: [.home])
        root.homeDestination = .shifts
        let suffix = "_cancellation_feedback"
        seedControlledPublicMutationState(.cancel, viewModel: root.shiftsViewModel, member: member, suffix: suffix)
        return CancellationFixture(
            root: root,
            repository: repository,
            requestId: controlledShiftSwapRequestId(suffix),
            cancelledRequest: controlledReflectedShiftSwapRequest(.cancel, member: member, suffix: suffix),
            otherCancelledRequest: controlledWrongKeyShiftSwapRequest(.cancel, member: member, suffix: suffix)
        )
    }
}

private struct CancellationFixture {
    let root: AccessRootViewModel
    let repository: ControlledShiftSwapMutationRepository
    let requestId: String
    let cancelledRequest: ShiftSwapRequest
    let otherCancelledRequest: ShiftSwapRequest
}
