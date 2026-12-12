enum ShiftSwapMutationUncertaintyKey: Hashable {
    case create(requestedShiftId: String)
    case request(requestId: String)
}

enum ShiftSwapCreateRejection: Equatable {
    case noCandidates
    case invalidDetails
}

struct ShiftSwapMutationUncertaintyReceipt {
    let operationId: UInt64
    let intent: ShiftSwapMutationIntent
}

struct ShiftSwapMutationReceipts {
    let acknowledgements: [String: ShiftSwapAcknowledgement]
    let uncertainties: [ShiftSwapMutationUncertaintyKey: ShiftSwapMutationUncertaintyReceipt]
    let candidateExclusions: [String: Set<ShiftSwapCandidateExclusion>]
    let closedRequests: [String: ShiftSwapClosedRequestResolution]
}

enum ShiftSwapMutationIntent {
    case create(ShiftSwapCreateSubmission)
    case respond(
        requestId: String,
        userId: String,
        candidateShiftId: String,
        response: ShiftSwapResponseStatus
    )
    case cancel(requestId: String)
    case apply(requestId: String, candidate: ShiftSwapCandidate)

    var command: ShiftSwapCommand {
        switch self {
        case .create(let submission):
            .create(requestedShiftId: submission.requestedShiftId, reason: submission.reason)
        case .respond(let requestId, _, let candidateShiftId, let response):
            .respond(requestId: requestId, candidateShiftId: candidateShiftId, response: response)
        case .cancel(let requestId):
            .cancel(requestId: requestId)
        case .apply(let requestId, let candidate):
            .apply(requestId: requestId, candidateShiftId: candidate.shiftId)
        }
    }

    var isCreate: Bool {
        if case .create = self { return true }
        return false
    }

    var uncertaintyKey: ShiftSwapMutationUncertaintyKey {
        switch self {
        case .create(let submission):
            .create(requestedShiftId: submission.requestedShiftId)
        case .respond(let requestId, _, _, _), .cancel(let requestId), .apply(let requestId, _):
            .request(requestId: requestId)
        }
    }

    func acknowledgement() -> ShiftSwapAcknowledgement {
        switch self {
        case .create(let submission):
            .create(requestedShiftId: submission.requestedShiftId)
        case .respond(_, let userId, let candidateShiftId, let response):
            .respond(userId: userId, candidateShiftId: candidateShiftId, response: response)
        case .cancel:
            .cancel
        case .apply:
            .apply
        }
    }
}

extension ShiftsFeatureViewModel {
    var shiftSwapMutationReceipts: ShiftSwapMutationReceipts {
        ShiftSwapMutationReceipts(
            acknowledgements: shiftSwapAcknowledgements,
            uncertainties: uncertainShiftSwapMutationIntents,
            candidateExclusions: shiftSwapCandidateExclusions,
            closedRequests: closedShiftSwapRequests
        )
    }

    func restoreShiftSwapMutationReceipts(_ receipts: ShiftSwapMutationReceipts) {
        shiftSwapAcknowledgements = receipts.acknowledgements
        uncertainShiftSwapMutationIntents = receipts.uncertainties
        shiftSwapCandidateExclusions = receipts.candidateExclusions
        closedShiftSwapRequests = receipts.closedRequests
    }

    func resetForShiftSwapBoundary(preserving receipts: ShiftSwapMutationReceipts, sameScope: Bool) {
        sessionIdentityEpoch += 1
        reset()
        guard sameScope else { return }
        restoreShiftSwapMutationReceipts(receipts)
    }

    func startShiftSwapMutation(
        _ intent: ShiftSwapMutationIntent,
        context: SessionContext,
        reportsUncertainCreateInline: Bool = false,
        failureHandler: ShiftSwapFailureHandler? = nil
    ) -> Task<Bool, Never>? {
        guard activeShiftSwapMutationOperationId == nil,
              shiftSwapMutationTask == nil,
              pendingShiftSwapAuthorizationBoundaryReceipt == nil,
              uncertainShiftSwapMutationIntents[intent.uncertaintyKey] == nil,
              !blocksClosedShiftSwapMutation(intent.uncertaintyKey),
              !isSavingShiftSwapRequest,
              !isUpdatingShiftSwapRequest,
              handledShiftSwapAuthorizationBoundaryRevision ==
                  sessionViewModel.shiftSwapAuthorizationBoundaryRevision,
              context.generation == sessionIdentityEpoch,
              isCurrentShiftSwapSession(context) else { return nil }

        nextShiftSwapMutationOperationId += 1
        let operationId = nextShiftSwapMutationOperationId
        activeShiftSwapMutationOperationId = operationId
        activeShiftSwapMutationAuthorizationReceipt = ShiftSwapMutationAuthorizationReceipt(
            operationId: operationId,
            generation: context.generation,
            sessionStateRevision: context.sessionStateRevision,
            authorizationBoundaryRevision: sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        )
        activeShiftSwapMutationIntent = intent
        activeShiftSwapMutationDidStartTransition = false
        isSavingShiftSwapRequest = intent.isCreate
        isUpdatingShiftSwapRequest = !intent.isCreate
        let owner = ShiftSwapMutationOwner(
            viewModel: self,
            repository: shiftSwapRequestRepository,
            context: context,
            operationId: operationId,
            intent: intent,
            reportsUncertainCreateInline: reportsUncertainCreateInline,
            failureHandler: failureHandler
        )
        let mutationTask = Task<Bool, Never> { @MainActor in
            await owner.run()
        }
        shiftSwapMutationTask = mutationTask
        return mutationTask
    }

    /// Invalidates the local owner before cancellation so a non-cooperative result cannot affect a successor.
    func invalidateShiftSwapMutationOwner() {
        activeShiftSwapMutationOperationId = nil
        activeShiftSwapMutationAuthorizationReceipt = nil
        activeShiftSwapMutationIntent = nil
        activeShiftSwapMutationDidStartTransition = false
        pendingShiftSwapAuthorizationBoundaryReceipt = nil
        shiftSwapMutationTask?.cancel()
        shiftSwapMutationTask = nil
        isSavingShiftSwapRequest = false
        isUpdatingShiftSwapRequest = false
    }

    func isCurrentShiftSwapMutation(_ operationId: UInt64, context: SessionContext) -> Bool {
        guard activeShiftSwapMutationOperationId == operationId,
              var receipt = activeShiftSwapMutationAuthorizationReceipt,
              receipt.operationId == operationId,
              receipt.generation == sessionIdentityEpoch,
              receipt.authorizationBoundaryRevision == sessionViewModel.shiftSwapAuthorizationBoundaryRevision,
              isCurrentShiftSwapSession(context) else { return false }
        if receipt.sessionStateRevision != sessionViewModel.sessionStateRevision {
            receipt.sessionStateRevision = sessionViewModel.sessionStateRevision
            activeShiftSwapMutationAuthorizationReceipt = receipt
        }
        return true
    }

    func finishShiftSwapMutation(_ operationId: UInt64) {
        guard activeShiftSwapMutationOperationId == operationId else { return }
        if activeShiftSwapMutationDidStartTransition,
           activeShiftSwapMutationAuthorizationReceipt?.authorizationBoundaryRevision !=
               sessionViewModel.shiftSwapAuthorizationBoundaryRevision,
           handledShiftSwapAuthorizationBoundaryRevision !=
               sessionViewModel.shiftSwapAuthorizationBoundaryRevision {
            if let activeShiftSwapMutationIntent {
                pendingShiftSwapAuthorizationBoundaryReceipt = ShiftSwapMutationUncertaintyReceipt(
                    operationId: operationId,
                    intent: activeShiftSwapMutationIntent
                )
            }
        }
        activeShiftSwapMutationOperationId = nil
        activeShiftSwapMutationAuthorizationReceipt = nil
        activeShiftSwapMutationIntent = nil
        activeShiftSwapMutationDidStartTransition = false
        shiftSwapMutationTask = nil
        isSavingShiftSwapRequest = false
        isUpdatingShiftSwapRequest = false
    }

    func discardDefinitivelyResolvedShiftSwapMutation(_ operationId: UInt64, intent: ShiftSwapMutationIntent) {
        if activeShiftSwapMutationOperationId == operationId {
            activeShiftSwapMutationDidStartTransition = false
            activeShiftSwapMutationIntent = nil
        }
        if pendingShiftSwapAuthorizationBoundaryReceipt?.operationId == operationId {
            pendingShiftSwapAuthorizationBoundaryReceipt = nil
        }
        if uncertainShiftSwapMutationIntents[intent.uncertaintyKey]?.operationId == operationId {
            uncertainShiftSwapMutationIntents.removeValue(forKey: intent.uncertaintyKey)
        }
    }

    /// Rebinds an accepted swap command only after the session owner classifies the change as role/capability-only.
    func rebaseShiftSwapMutationAuthorizationReceipt() {
        guard let operationId = activeShiftSwapMutationOperationId,
              var receipt = activeShiftSwapMutationAuthorizationReceipt,
              receipt.operationId == operationId,
              receipt.authorizationBoundaryRevision ==
                  sessionViewModel.shiftSwapAuthorizationBoundaryRevision else { return }
        receipt.generation = sessionIdentityEpoch
        receipt.sessionStateRevision = sessionViewModel.sessionStateRevision
        activeShiftSwapMutationAuthorizationReceipt = receipt
    }

    func markShiftSwapTransitionStarted(_ operationId: UInt64) -> Bool {
        guard activeShiftSwapMutationOperationId == operationId,
              activeShiftSwapMutationAuthorizationReceipt?.operationId == operationId else { return false }
        activeShiftSwapMutationDidStartTransition = true
        return true
    }

    /// Invalidates only swap/feed state when SwiftUI observes a hard boundary hidden by a coalesced mode value.
    func handleShiftSwapAuthorizationBoundaryChange() {
        let liveRevision = sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        guard handledShiftSwapAuthorizationBoundaryRevision != liveRevision else { return }

        let uncertainReceipt = pendingShiftSwapAuthorizationBoundaryReceipt ?? activeShiftSwapUncertaintyReceipt
        let existingReceipts = shiftSwapMutationReceipts
        let acceptedSession = currentSession
        invalidateShiftSwapMutationOwner()
        resetShifts()
        handledShiftSwapAuthorizationBoundaryRevision = liveRevision

        guard let acceptedSession,
              let latestSession = authorizedSession,
              hasSameShiftSwapResourceScope(from: acceptedSession, to: latestSession) else { return }
        restoreShiftSwapMutationReceipts(existingReceipts)
        if let uncertainReceipt {
            recordUncertainShiftSwapMutation(
                uncertainReceipt.intent,
                operationId: uncertainReceipt.operationId
            )
        } else {
            requestShiftSwapMutationReadBack()
        }
    }

    func publishConfirmedShiftSwapMutation(result: ShiftSwapTransitionResult, intent: ShiftSwapMutationIntent) {
        shiftSwapAcknowledgements[result.requestId] = intent.acknowledgement()
        if case .create(let submission) = intent, shiftSwapDraft == submission.draft {
            shiftSwapDraft = ShiftSwapDraft()
        }
        let presentation = readBackPresentation(for: result.requestId, intent: intent)
        requestShiftSwapMutationReadBack(failurePresentation: presentation)
    }

    func recordUncertainShiftSwapMutation(
        _ intent: ShiftSwapMutationIntent,
        operationId: UInt64,
        reportsReadBackInline: Bool = false
    ) {
        uncertainShiftSwapMutationIntents[intent.uncertaintyKey] = ShiftSwapMutationUncertaintyReceipt(
            operationId: operationId,
            intent: intent
        )
        let reportsFailureInline = intent.isCreate || reportsReadBackInline
        requestShiftSwapMutationReadBack(failurePresentation: reportsFailureInline ? .inline : .global)
    }

    private func requestShiftSwapMutationReadBack(failurePresentation: ShiftsFeedFailurePresentation = .global) {
        guard authorizedSessionContext != nil else { return }
        requestShiftsRefresh(failurePresentation: failurePresentation)
    }

    func reconcileUncertainShiftSwapMutation(with requests: [ShiftSwapRequest]) {
        uncertainShiftSwapMutationIntents = uncertainShiftSwapMutationIntents.filter { _, receipt in
            switch receipt.intent {
            case .create:
                // The backend does not expose a client operation key, so a same-shift request cannot prove correlation.
                return true
            case .respond(let requestId, _, _, _), .cancel(let requestId), .apply(let requestId, _):
                guard let request = requests.first(where: { $0.id == requestId }) else { return true }
                return request.status == .open && !receipt.intent.acknowledgement().resolvesUncertainty(in: request)
            }
        }
    }

    func canSubmitShiftSwapCreate(for requestedShiftId: String) -> Bool {
        let key = ShiftSwapMutationUncertaintyKey.create(requestedShiftId: requestedShiftId)
        guard canEnterShiftSwapMutationLane,
              !requestedShiftId.isEmpty, uncertainShiftSwapMutationIntents[key] == nil else { return false }
        guard let shift = shiftsFeed.first(where: { $0.id == requestedShiftId }) else { return true }
        return !hasEffectiveShiftStarted(shift)
    }

    func canSubmitShiftSwapRequestMutation(for requestId: String) -> Bool {
        canEnterShiftSwapMutationLane && closedShiftSwapRequests[requestId] == nil &&
            uncertainShiftSwapMutationIntents[.request(requestId: requestId)] == nil
    }

    private var canEnterShiftSwapMutationLane: Bool {
        authorizedSessionContext != nil &&
            activeShiftSwapMutationOperationId == nil &&
            shiftSwapMutationTask == nil &&
            pendingShiftSwapAuthorizationBoundaryReceipt == nil &&
            !isSavingShiftSwapRequest &&
            !isUpdatingShiftSwapRequest &&
            handledShiftSwapAuthorizationBoundaryRevision ==
                sessionViewModel.shiftSwapAuthorizationBoundaryRevision
    }

    private var activeShiftSwapUncertaintyReceipt: ShiftSwapMutationUncertaintyReceipt? {
        guard activeShiftSwapMutationDidStartTransition,
              let operationId = activeShiftSwapMutationOperationId,
              let intent = activeShiftSwapMutationIntent else { return nil }
        return ShiftSwapMutationUncertaintyReceipt(operationId: operationId, intent: intent)
    }

    /// Swap commands remain valid across role-only drift.
    /// Identity, admin-access, and environment drift invalidate them.
    private func isCurrentShiftSwapSession(_ context: SessionContext) -> Bool {
        guard context.session.representsActiveAuthorization,
              let currentSession,
              currentSession.representsActiveAuthorization,
              let currentMember,
              currentMember.isActive,
              let latestSession = authorizedSession,
              latestSession.representsActiveAuthorization else { return false }

        return isBenignShiftSwapAuthorizationTransition(from: context.session, to: currentSession) &&
            isBenignShiftSwapAuthorizationTransition(from: context.session, to: latestSession) &&
            sameShiftSwapMemberIdentity(currentMember, context.session.member) &&
            currentMember.isAdmin == context.session.member.isAdmin &&
            currentEnvironment == context.environment &&
            environmentProvider() == context.environment
    }

    func isBenignShiftSwapAuthorizationTransition(
        from acceptedSession: AuthorizedSession,
        to latestSession: AuthorizedSession
    ) -> Bool {
        hasSameShiftSwapResourceScope(from: acceptedSession, to: latestSession) &&
            acceptedSession.authenticatedMember.isAdmin == latestSession.authenticatedMember.isAdmin &&
            acceptedSession.member.isAdmin == latestSession.member.isAdmin
    }

    func hasSameShiftSwapResourceScope(
        from acceptedSession: AuthorizedSession,
        to latestSession: AuthorizedSession
    ) -> Bool {
        acceptedSession.representsActiveAuthorization &&
            latestSession.representsActiveAuthorization &&
            acceptedSession.principal.uid == latestSession.principal.uid &&
            sameShiftSwapMemberIdentity(acceptedSession.authenticatedMember, latestSession.authenticatedMember) &&
            sameShiftSwapMemberIdentity(acceptedSession.member, latestSession.member) &&
            acceptedSession.environment == latestSession.environment
    }

    private func sameShiftSwapMemberIdentity(_ lhs: Member, _ rhs: Member) -> Bool {
        lhs.id == rhs.id && lhs.authUid == rhs.authUid && lhs.isActive && rhs.isActive
    }
}

@MainActor
private final class ShiftSwapMutationOwner {
    private weak var viewModel: ShiftsFeatureViewModel?
    private let repository: any ShiftSwapRequestRepository
    private let context: ShiftsFeatureViewModel.SessionContext
    private let operationId: UInt64
    private let intent: ShiftSwapMutationIntent
    private let timedTargets: [ShiftSwapTimedTarget]
    private let reportsUncertainCreateInline: Bool
    private let failureHandler: ShiftSwapFailureHandler?

    init(
        viewModel: ShiftsFeatureViewModel,
        repository: any ShiftSwapRequestRepository,
        context: ShiftsFeatureViewModel.SessionContext,
        operationId: UInt64,
        intent: ShiftSwapMutationIntent,
        reportsUncertainCreateInline: Bool,
        failureHandler: ShiftSwapFailureHandler?
    ) {
        self.viewModel = viewModel
        self.repository = repository
        self.context = context
        self.operationId = operationId
        self.intent = intent
        self.timedTargets = viewModel.shiftSwapTimedTargets(for: intent)
        self.reportsUncertainCreateInline = reportsUncertainCreateInline
        self.failureHandler = failureHandler
    }

    func run() async -> Bool {
        defer { viewModel?.finishShiftSwapMutation(operationId) }
        var didStartTransition = false
        do {
            try Task.checkCancellation()
            guard viewModel?.isCurrentShiftSwapMutation(operationId, context: context) == true else { return false }
            guard viewModel?.canDispatchSwap(intent, targets: timedTargets, handler: failureHandler) == true else {
                return false
            }
            guard viewModel?.markShiftSwapTransitionStarted(operationId) == true else { return false }
            didStartTransition = true
            let result = try await repository.transition(intent.command, environment: context.environment)
            try Task.checkCancellation()
            guard let viewModel,
                  viewModel.isCurrentShiftSwapMutation(operationId, context: context) else { return false }
            viewModel.publishConfirmedShiftSwapMutation(result: result, intent: intent)
            return true
        } catch is CancellationError {
            if didStartTransition,
               let viewModel,
               viewModel.isCurrentShiftSwapMutation(operationId, context: context) {
                viewModel.recordUncertainShiftSwapMutation(intent, operationId: operationId)
            }
            return false
        } catch {
            return handleTransitionFailure(error)
        }
    }

    private func handleTransitionFailure(_ error: any Error) -> Bool {
        guard let viewModel else { return false }
        let isDefinitiveFailure = (error as? ShiftSwapCommandError)?.isDefinitive == true
        guard viewModel.isCurrentShiftSwapMutation(operationId, context: context) else {
            if isDefinitiveFailure {
                viewModel.discardDefinitivelyResolvedShiftSwapMutation(operationId, intent: intent)
            }
            return false
        }
        if Task.isCancelled || !isDefinitiveFailure {
            let reportsReadBackInline = switch (intent, failureHandler) {
            case (.cancel, .cancel): !Task.isCancelled
            case (.respond, .response), (.apply, .apply):
                !Task.isCancelled && (error as? ShiftSwapCommandError)?.isUnconfirmed == true
            default: false
            }
            viewModel.recordUncertainShiftSwapMutation(
                intent,
                operationId: operationId,
                reportsReadBackInline: reportsReadBackInline
            )
            if intent.isCreate, reportsUncertainCreateInline { return false }
        }
        guard !Task.isCancelled else { return false }
        presentTransitionFailure(error, isDefinitiveFailure: isDefinitiveFailure, in: viewModel)
        return false
    }

    private func presentTransitionFailure(
        _ error: any Error,
        isDefinitiveFailure: Bool,
        in viewModel: ShiftsFeatureViewModel
    ) {
        let commandError = error as? ShiftSwapCommandError
        if case .apply(let requestID, let candidate) = intent, let rejection = commandError?.applyOfferRejection {
            viewModel.handleRejectedSwapOffer(
                candidate, requestID: requestID, reason: rejection, handler: failureHandler
            )
            return
        }
        switch (intent, failureHandler) {
        case (.create, .create(let present)) where isDefinitiveFailure:
            present(commandError == .noCandidates ? .noCandidates : .invalidDetails)
        case (.apply(let requestID, _), _) where commandError == .requestClosed,
             (.cancel(let requestID), _) where commandError == .requestClosed:
            viewModel.handleClosedShiftSwapRequest(requestID: requestID, handler: failureHandler)
        case (.cancel, .cancel(let present)):
            present(isDefinitiveFailure ? .rejected : .unconfirmed)
        case (.respond, _) where commandError == .responseShiftUnavailable,
             (.apply, _) where commandError == .shiftAssignmentsChanged:
            viewModel.handleUnavailableSwapShift(intent, handler: failureHandler)
        case (.respond, .response(let present))
            where commandError == .conflict(code: "shift_swap_closed"):
            present(.closed)
        case (.respond, .response(let present))
            where commandError?.isUnconfirmed == true:
            present(.unconfirmed)
        case (.apply, .apply(_, let present))
            where commandError == .conflict(code: "available_response_required"):
            present(.candidateUnavailable)
        case (.apply, .apply(_, let present)) where commandError?.isUnconfirmed == true:
            present(.unconfirmed(operationID: operationId))
        default:
            viewModel.showShiftSwapError(error)
        }
    }
}
