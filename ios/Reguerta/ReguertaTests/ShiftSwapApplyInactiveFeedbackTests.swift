import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapApplyInactiveFeedbackTests {
    enum ReadResult: CaseIterable {
        case staleOffers
        case failed
        case leftBoard
    }

    @Test(arguments: ReadResult.allCases)
    func inactiveMemberIsExcludedOnlyForTheRejectedRequest(_ result: ReadResult) async throws {
        let fixture = try makeFixture()
        let root = fixture.root
        let model = root.shiftsViewModel
        let selected = try #require(fixture.request.candidates.first)
        let secondDate = try #require(fixture.request.candidates.dropFirst().first)
        let unaffected = Set(fixture.request.candidates.dropFirst(2) + fixture.otherRequest.candidates)
        #expect(Set(model.visibleShiftSwapActivity.availableResponses.map(\.candidate))
            == unaffected.union([selected, secondDate]))

        let apply = try #require(root.startApplyingShiftSwap(requestId: fixture.request.id, candidate: selected))
        try await fixture.repository.waitUntilTransitionStarts()
        if result == .leftBoard {
            root.homeDestination = .dashboard
        }
        await fixture.repository.completeTransition(with: .failure(.applyParticipantInactive))
        #expect(await apply.value == false)
        try await fixture.repository.waitUntilSwapReadStarts()
        let read = try #require(model.shiftsRefreshTask)
        #expect(Set(model.visibleShiftSwapActivity.availableResponses.map(\.candidate)) == unaffected)
        if result != .leftBoard {
            try expectDismissOnlyFeedback(root)
        }
        #expect(model.confirmShiftSwapRequest(requestId: fixture.request.id, candidate: secondDate) == nil)

        let outcome: ControlledShiftSwapReadOutcome = if result == .failed {
            .failure(.unavailable(resource: "shift swap requests"))
        } else {
            .success([fixture.request, fixture.otherRequest])
        }
        await fixture.repository.completeSwapRead(with: outcome)
        await read.value
        if result == .leftBoard {
            root.homeDestination = .shifts
        }
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(Set(model.visibleShiftSwapActivity.availableResponses.map(\.candidate)) == unaffected)
        #expect(model.confirmShiftSwapRequest(requestId: fixture.request.id, candidate: secondDate) == nil)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(fixture.repository.swapReadCount() == 1)
        #expect(fixture.repository.records().map(\.kind) == [.apply])
    }

    private func expectDismissOnlyFeedback(_ root: AccessRootViewModel) throws {
        let dialog = try #require(root.visibleShiftSwapFeedback)
        #expect(dialog.feedback == .applyParticipantInactive)
        #expect(!dialog.feedback.usesCloseAction)
        root.refreshAfterShiftSwapFeedback(id: dialog.id)
        #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
        root.dismissShiftSwapFeedback(id: dialog.id)
        #expect(root.visibleShiftSwapFeedback == nil)
    }

    private func makeFixture() throws -> InactiveCandidateFixture {
        let repository = ControlledShiftSwapMutationRepository(readOperationCount: 1)
        let member = shiftMember(id: "member_requester", displayName: "Marta")
        let root = makeShiftSwapOwnershipRootViewModel(member: member, shiftSwapRequestRepository: repository)
        seedControlledPublicMutationState(.apply, viewModel: root.shiftsViewModel, member: member, suffix: "_inactive")
        root.shellState = AuthShellState(backStack: [.home])
        root.homeDestination = .shifts
        let original = try #require(root.shiftsViewModel.shiftSwapRequests.first)
        let selected = try #require(original.candidates.first)
        let secondDate = ShiftSwapCandidate(userId: selected.userId, shiftId: "another-date")
        let otherCandidate = ShiftSwapCandidate(userId: "unaffected-candidate", shiftId: selected.shiftId)
        let sameMemberOnOtherRequest = ShiftSwapCandidate(userId: selected.userId, shiftId: "other-request-date")
        let request = offeredRequest(
            id: original.id,
            requestedShiftId: original.requestedShiftId,
            requesterUserId: member.id,
            candidates: [selected, secondDate, otherCandidate]
        )
        let other = offeredRequest(
            id: "another-request",
            requestedShiftId: "another-requested-shift",
            requesterUserId: member.id,
            candidates: [sameMemberOnOtherRequest]
        )
        root.shiftsViewModel.shiftSwapRequests = [request, other]
        return InactiveCandidateFixture(root: root, repository: repository, request: request, otherRequest: other)
    }

    private func offeredRequest(
        id: String,
        requestedShiftId: String,
        requesterUserId: String,
        candidates: [ShiftSwapCandidate]
    ) -> ShiftSwapRequest {
        shiftSwapRequest(
            id: id,
            requestedShiftId: requestedShiftId,
            requesterUserId: requesterUserId,
            candidates: candidates,
            responses: candidates.map { availableShiftSwapResponse(userId: $0.userId, shiftId: $0.shiftId) }
        )
    }
}

@MainActor
private struct InactiveCandidateFixture {
    let root: AccessRootViewModel
    let repository: ControlledShiftSwapMutationRepository
    let request: ShiftSwapRequest
    let otherRequest: ShiftSwapRequest
}
