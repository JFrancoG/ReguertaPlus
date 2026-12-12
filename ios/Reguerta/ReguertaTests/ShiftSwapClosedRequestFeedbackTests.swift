import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct ShiftSwapClosedRequestFeedbackTests {
    enum ReadEvidence: CaseIterable {
        case cancelled
        case applied
        case appliedAlreadyDismissed
        case stillOpen
        case differentRequestCancelled
        case unavailable
        case cancelledAfterLeaving

        var returnsApplied: Bool { self == .applied || self == .appliedAlreadyDismissed }
    }

    @Test(arguments: [ShiftSwapClosedRequestAction.apply, .cancel], ReadEvidence.allCases)
    func closedRequestRefreshesOnceAndUsesOnlyCanonicalEvidence(
        _ action: ShiftSwapClosedRequestAction,
        evidence: ReadEvidence
    ) async throws {
        let fixture = try makeFixture(action: action, evidence: evidence)
        let (root, repository, request) = (fixture.root, fixture.repository, fixture.request)
        let model = root.shiftsViewModel
        model.requestShiftBoardRefresh()
        try await repository.waitUntilSwapReadStarts()
        let obsoleteRead = try #require(model.shiftsRefreshTask)
        let transition = action == .cancel
            ? root.startCancellingShiftSwap(requestId: request.id)
            : root.startApplyingShiftSwap(requestId: request.id, candidate: fixture.candidate)
        let task = try #require(transition)
        try await repository.waitUntilTransitionStarts()
        if evidence.returnsApplied {
            model.shiftSwapRequests.append(fixture.otherApplied)
        }
        await repository.completeTransition(with: .failure(.requestClosed))
        #expect(await task.value == false)
        try await repository.waitUntilSwapReadStarts(1)
        let freshRead = try #require(model.shiftsRefreshTask)
        #expect(repository.wasSwapReadCancelled())
        #expect(root.visibleShiftSwapFeedback == nil)
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        verifyRequestIsFenced(request, alternate: fixture.alternate, root: root)

        #expect(model.visibleShiftSwapActivity.outgoing.contains { $0.id == controlledShiftSwapRequestId("_safe") })
        await repository.completeSwapRead(with: .success([addingOffer(fixture.alternate, to: request)]))
        await obsoleteRead.value
        if evidence == .cancelledAfterLeaving {
            root.homeDestination = .dashboard
            root.homeDestination = .shifts
        }
        let (outcome, terminal) = readOutcome(
            evidence, request: request, member: fixture.member, otherApplied: fixture.otherApplied
        )
        await repository.completeSwapRead(1, with: outcome)
        await freshRead.value
        if evidence == .applied {
            try await replaceAppliedRead(in: model, repository: repository, with: [request, fixture.otherApplied])
        }
        try verifyFeedback(for: evidence, action: action, requestID: request.id, root: root)
        if terminal?.status == .cancelled, let terminal {
            #expect(model.visibleShiftSwapActivity.historyCards == [terminal])
        }
        verifyRequestIsFenced(request, alternate: fixture.alternate, root: root)
        #expect(model.feedbackCenter.messageKey == nil)
        #expect(repository.swapReadCount() == (evidence == .applied ? 3 : 2))
        #expect(repository.records().map(\.kind) == [fixture.kind])
    }

    private func makeFixture(
        action: ShiftSwapClosedRequestAction,
        evidence: ReadEvidence
    ) throws -> ClosedRequestFixture {
        let repository = ControlledShiftSwapMutationRepository(readOperationCount: evidence == .applied ? 3 : 2)
        let member = shiftMember(id: "member_apply", displayName: "Marta")
        let root = makeShiftSwapOwnershipRootViewModel(member: member, shiftSwapRequestRepository: repository)
        let model = root.shiftsViewModel
        let kind: ControlledShiftSwapMutationKind = action == .cancel ? .cancel : .apply
        seedControlledPublicMutationState(kind, viewModel: model, member: member, suffix: "_closed")
        root.shellState = AuthShellState(backStack: [.home])
        root.homeDestination = .shifts
        let original = try #require(model.shiftSwapRequests.first)
        let candidate = try #require(original.candidates.first)
        let alternate = ShiftSwapCandidate(userId: "another-candidate", shiftId: "another-shift")
        let request = action == .apply ? addingOffer(alternate, to: original) : original
        if evidence == .appliedAlreadyDismissed {
            model.dismissShiftSwapActivity(requestId: request.id)
        }
        let otherApplied = controlledReflectedShiftSwapRequest(.apply, member: member, suffix: "_other")
        model.shiftSwapRequests = [request, controlledOpenShiftSwapRequest(.cancel, member: member, suffix: "_safe")]

        return ClosedRequestFixture(
            root: root, repository: repository, member: member, kind: kind, request: request,
            candidate: candidate, alternate: alternate, otherApplied: otherApplied
        )
    }

    private func addingOffer(_ offer: ShiftSwapCandidate, to original: ShiftSwapRequest) -> ShiftSwapRequest {
        let reply = availableShiftSwapResponse(userId: offer.userId, shiftId: offer.shiftId)
        return shiftSwapRequest(
            id: original.id,
            requestedShiftId: original.requestedShiftId,
            requesterUserId: original.requesterUserId,
            candidates: original.candidates + [offer],
            responses: original.responses + [reply]
        )
    }

    private func verifyRequestIsFenced(
        _ request: ShiftSwapRequest,
        alternate: ShiftSwapCandidate,
        root: AccessRootViewModel
    ) {
        let model = root.shiftsViewModel
        let activity = model.visibleShiftSwapActivity
        #expect(!activity.availableResponses.contains { $0.request.id == request.id })
        #expect(!activity.outgoing.contains { $0.id == request.id })
        #expect(model.confirmShiftSwapRequest(requestId: request.id, candidate: alternate) == nil)
        #expect(model.startCancellingShiftSwapRequest(requestId: request.id) == nil)
    }

    private func verifyFeedback(
        for evidence: ReadEvidence,
        action: ShiftSwapClosedRequestAction,
        requestID: String,
        root: AccessRootViewModel
    ) throws {
        if evidence == .applied {
            #expect(root.visibleShiftSwapFeedback == nil)
            let normalApplied = try #require(root.visibleAppliedShiftSwapFeedback)
            #expect(normalApplied.requestID == requestID)
            root.dismissAppliedShiftSwapFeedback(normalApplied)
            #expect(root.visibleAppliedShiftSwapFeedback?.requestID != requestID)
            #expect(root.visibleAppliedShiftSwapFeedback != nil)
        } else if evidence == .appliedAlreadyDismissed {
            let unrelatedApplied = try #require(root.visibleAppliedShiftSwapFeedback)
            #expect(unrelatedApplied.requestID != requestID)
            root.dismissAppliedShiftSwapFeedback(unrelatedApplied)
            #expect(root.visibleAppliedShiftSwapFeedback == nil)
        } else if evidence != .cancelledAfterLeaving {
            let dialog = try #require(root.visibleShiftSwapFeedback)
            let expected = ShiftSwapRouteFeedback.requestClosed(
                requestID: requestID, action: action, isCancelled: evidence == .cancelled
            )
            #expect(dialog.feedback == expected)
            root.refreshAfterShiftSwapFeedback(id: dialog.id)
            #expect(root.visibleShiftSwapFeedback?.id == dialog.id)
            #expect(root.visibleAppliedShiftSwapFeedback == nil)
            root.dismissShiftSwapFeedback(id: dialog.id)
        }
        #expect(root.visibleShiftSwapFeedback == nil)
    }

    private func replaceAppliedRead(
        in model: ShiftsFeatureViewModel,
        repository: ControlledShiftSwapMutationRepository,
        with staleRequests: [ShiftSwapRequest]
    ) async throws {
        model.requestShiftBoardRefresh()
        try await repository.waitUntilSwapReadStarts(2)
        let read = try #require(model.shiftsRefreshTask)
        await repository.completeSwapRead(2, with: .success(staleRequests))
        await read.value
    }

    private func readOutcome(
        _ evidence: ReadEvidence,
        request: ShiftSwapRequest,
        member: Member,
        otherApplied: ShiftSwapRequest
    ) -> (ControlledShiftSwapReadOutcome, ShiftSwapRequest?) {
        switch evidence {
        case .unavailable:
            return (.failure(.unavailable(resource: "shiftSwapRequests")), nil)
        case .stillOpen:
            return (.success([request]), nil)
        case .differentRequestCancelled:
            let other = shiftSwapRequest(
                id: "other-request", requestedShiftId: "other-requested-shift", requesterUserId: member.id,
                candidates: request.candidates, status: .cancelled
            )
            return (.success([other]), nil)
        case .applied, .appliedAlreadyDismissed:
            let applied = controlledReflectedShiftSwapRequest(.apply, member: member, suffix: "_closed")
            return (.success([otherApplied, applied]), applied)
        case .cancelled, .cancelledAfterLeaving:
            let cancelled = shiftSwapRequest(
                id: request.id, requestedShiftId: request.requestedShiftId, requesterUserId: member.id,
                candidates: request.candidates, responses: request.responses, status: .cancelled
            )
            return (.success([cancelled]), cancelled)
        }
    }
}

@MainActor
private struct ClosedRequestFixture {
    let root: AccessRootViewModel
    let repository: ControlledShiftSwapMutationRepository
    let member: Member
    let kind: ControlledShiftSwapMutationKind
    let request: ShiftSwapRequest
    let candidate: ShiftSwapCandidate
    let alternate: ShiftSwapCandidate
    let otherApplied: ShiftSwapRequest
}
