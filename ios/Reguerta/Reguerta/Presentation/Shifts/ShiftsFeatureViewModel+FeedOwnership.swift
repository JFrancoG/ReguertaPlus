import Foundation

enum ShiftsFeedLoadFailure: Equatable {
    case load
    case acknowledgedReadBack(requestIDs: Set<String>)

    var acknowledgedRequestIDs: Set<String> {
        guard case .acknowledgedReadBack(let requestIDs) = self else { return [] }
        return requestIDs
    }
}

enum ShiftsFeedFailurePresentation: Equatable {
    case global
    case inline
    case acknowledgedReadBack(requestIDs: Set<String>)

    var acknowledgedRequestIDs: Set<String> {
        guard case .acknowledgedReadBack(let requestIDs) = self else { return [] }
        return requestIDs
    }
}

extension ShiftsFeatureViewModel {
    func handleSessionModeChange(_ mode: SessionMode) {
        synchronizeAuthorizationBoundaries()
        let boundaryReceipts = shiftSwapMutationReceipts
        switch mode {
        case .authorized(let session):
            guard session.representsActiveAuthorization else {
                sessionIdentityEpoch += 1
                reset()
                return
            }
            let environment = session.environment
            let identityChanged = currentSession.map {
                $0.principal.uid != session.principal.uid ||
                    $0.authenticatedMember.id != session.authenticatedMember.id ||
                    $0.authenticatedMember.authUid != session.authenticatedMember.authUid ||
                    $0.member.id != session.member.id
            } ?? false
            let adminAccessChanged = currentSession.map {
                $0.authenticatedMember.isAdmin != session.authenticatedMember.isAdmin ||
                    $0.member.isAdmin != session.member.isAdmin
            } ?? false
            let authorizationChanged = currentSession.map {
                authorizationSignature(for: $0) != authorizationSignature(for: session)
            } ?? false
            let memberAuthorizationChanged = currentMember.map {
                memberAuthorizationSignature(for: $0) != memberAuthorizationSignature(for: session.member)
            } ?? false
            let environmentChanged = currentEnvironment.map { $0 != environment } ?? false
            let preservesShiftSwapReceipts = currentSession.map {
                hasSameShiftSwapResourceScope(from: $0, to: session)
            } ?? false
            let canRebaseShiftSwapMutation = currentSession.map {
                isBenignShiftSwapAuthorizationTransition(from: $0, to: session)
            } ?? false
            if identityChanged || adminAccessChanged || environmentChanged {
                resetForShiftSwapBoundary(preserving: boundaryReceipts, sameScope: preservesShiftSwapReceipts)
            } else if authorizationChanged || memberAuthorizationChanged {
                sessionIdentityEpoch += 1
                resetShiftsFeed()
            }
            currentSession = session
            currentMember = session.member
            currentEnvironment = environment
            if canRebaseShiftSwapMutation {
                rebaseShiftSwapMutationAuthorizationReceipt()
            }
            startAuthorizedShiftReads()
        case .signedOut, .unauthorized:
            sessionIdentityEpoch += 1
            reset()
        }
    }

    private func synchronizeAuthorizationBoundaries() {
        coverage.synchronizeSession()
        handleShiftSwapAuthorizationBoundaryChange()
    }

    private func startAuthorizedShiftReads() {
        startShiftPlanningObservation()
        _ = startShiftsRefresh(recoversInitialFailure: true, startsInitialCalendarHydration: true)
    }

    func handleNowOverrideChange() {
        guard currentSession != nil else { return }
        recomputeNextShifts()
    }

    func refreshShifts(recoversInitialFailure: Bool = false) async {
        guard !Task.isCancelled,
              let refreshTask = startShiftsRefresh(recoversInitialFailure: recoversInitialFailure) else { return }
        await withTaskCancellationHandler {
            _ = await refreshTask.value
        } onCancel: {
            refreshTask.cancel()
        }
    }

    func requestShiftsRefresh(
        recoversInitialFailure: Bool = false,
        afterPlanningActivation: Bool = false,
        failurePresentation: ShiftsFeedFailurePresentation = .global
    ) {
        _ = startShiftsRefresh(
            recoversInitialFailure: recoversInitialFailure,
            afterPlanningActivation: afterPlanningActivation,
            failurePresentation: failurePresentation
        )
    }

    func requestShiftBoardRefresh() {
        requestShiftsRefresh(failurePresentation: .inline)
    }

    func readBackPresentation(for requestID: String, intent: ShiftSwapMutationIntent) -> ShiftsFeedFailurePresentation {
        switch intent {
        case .cancel(let intendedID), .respond(let intendedID, _, _, _):
            intendedID == requestID ? .acknowledgedReadBack(requestIDs: [requestID]) : .global
        case .apply: .inline
        default: .global
        }
    }

    fileprivate func unresolvedAcknowledgedReadBackIDs(including requestIDs: Set<String> = []) -> Set<String> {
        (shiftsLoadFailure?.acknowledgedRequestIDs ?? [])
            .union(requestIDs)
            .filter {
                switch shiftSwapAcknowledgements[$0] {
                case .cancel?, .respond?: true
                default: false
                }
            }
    }

    private func resolvedPresentation(_ presentation: ShiftsFeedFailurePresentation) -> ShiftsFeedFailurePresentation {
        // A same-session read can replace an in-flight read-back or retry its visible failure.
        let requestIDs = unresolvedAcknowledgedReadBackIDs(
            including: activeShiftsRefreshAcknowledgementIDs.union(presentation.acknowledgedRequestIDs)
        )
        return requestIDs.isEmpty ? presentation : .acknowledgedReadBack(requestIDs: requestIDs)
    }

    private func startShiftsRefresh(
        recoversInitialFailure: Bool,
        startsInitialCalendarHydration: Bool = false,
        afterPlanningActivation: Bool = false,
        failurePresentation: ShiftsFeedFailurePresentation = .global
    ) -> Task<Void, Never>? {
        guard let context = authorizedSessionContext else {
            resetShiftsFeed()
            return nil
        }

        let presentation = resolvedPresentation(failurePresentation)
        let inheritedHydrationGeneration = pendingInitialCalendarHydration.flatMap { hydration in
            matchesSessionContext(hydration.context, context) ? hydration.generation : nil
        }
        let ownsActivation = context.session.member.isAdmin
            && shiftPlanningObservation?.requestedByUserId == context.session.member.id
        let activationID = ownsActivation ? completedShiftPlanningActivationID : nil
        let hasUnconfirmedActivation = activationID != nil && lastReadBackActivationID != activationID
        shiftsRefreshTask?.cancel()
        let refreshOperationId = beginShiftsRefreshOperation(readBackIDs: presentation.acknowledgedRequestIDs)
        // A replacement feed read also has to finish before the new shifts can appear.
        if afterPlanningActivation || isRefreshingShiftsAfterActivation || hasUnconfirmedActivation {
            activationShiftsRefreshOperationId = refreshOperationId
            if !isSubmittingShiftPlanningRequest, pendingShiftPlanningRequest != nil {
                dismissShiftPlanningRequest()
            }
        }
        let hydrationGeneration: UInt64?
        if startsInitialCalendarHydration {
            nextInitialCalendarHydrationGeneration += 1
            hydrationGeneration = nextInitialCalendarHydrationGeneration
        } else {
            hydrationGeneration = inheritedHydrationGeneration
        }
        pendingInitialCalendarHydration = hydrationGeneration.map {
            PendingInitialCalendarHydration(
                generation: $0,
                context: context,
                feedOperationId: refreshOperationId
            )
        }
        let owner = ShiftsFeedRefreshOwner(
            viewModel: self,
            context: context,
            operationId: refreshOperationId,
            activationID: activationID,
            recoversInitialFailure: recoversInitialFailure,
            failurePresentation: presentation,
            shiftRepository: shiftRepository,
            shiftSwapRequestRepository: shiftSwapRequestRepository,
            retrySleeper: shiftsRetrySleeper
        )
        let refreshTask = Task<Void, Never> { @MainActor in
            await owner.run()
        }
        shiftsRefreshTask = refreshTask
        return refreshTask
    }

    func schedulePendingInitialCalendarHydration(after operationId: UInt64, context: SessionContext) {
        guard let hydration = pendingInitialCalendarHydration,
              hydration.feedOperationId == operationId,
              matchesSessionContext(hydration.context, context),
              isCurrentShiftsRefresh(operationId, context: context) else { return }

        Task { @MainActor [weak self] in
            guard let self,
                  let hydrationContext = claimPendingInitialCalendarHydration(
                      after: operationId,
                      context: context
                  ) else { return }
            await refreshDeliveryCalendar(for: hydrationContext, recoversInitialFailure: true)
        }
    }

    private func claimPendingInitialCalendarHydration(
        after operationId: UInt64,
        context: SessionContext
    ) -> SessionContext? {
        guard activeShiftsRefreshOperationId == nil,
              nextShiftsRefreshOperationId == operationId,
              let hydration = pendingInitialCalendarHydration,
              hydration.feedOperationId == operationId,
              matchesSessionContext(hydration.context, context),
              isCurrentSession(hydration.context) else { return nil }
        pendingInitialCalendarHydration = nil
        return hydration.context
    }

    private func matchesSessionContext(_ lhs: SessionContext, _ rhs: SessionContext) -> Bool {
        lhs.generation == rhs.generation &&
            lhs.sessionStateRevision == rhs.sessionStateRevision &&
            lhs.environment == rhs.environment &&
            authorizationSignature(for: lhs.session) == authorizationSignature(for: rhs.session)
    }
}

@MainActor
private final class ShiftsFeedRefreshOwner {
    private weak var viewModel: ShiftsFeatureViewModel?
    private let context: ShiftsFeatureViewModel.SessionContext
    private let operationId: UInt64
    private let activationID: String?
    private let recoversInitialFailure: Bool
    private let failurePresentation: ShiftsFeedFailurePresentation
    private let shiftRepository: any ShiftRepository
    private let shiftSwapRequestRepository: any ShiftSwapRequestRepository
    private let retrySleeper: @MainActor (Duration) async throws -> Void

    init(
        viewModel: ShiftsFeatureViewModel,
        context: ShiftsFeatureViewModel.SessionContext,
        operationId: UInt64,
        activationID: String?,
        recoversInitialFailure: Bool,
        failurePresentation: ShiftsFeedFailurePresentation,
        shiftRepository: any ShiftRepository,
        shiftSwapRequestRepository: any ShiftSwapRequestRepository,
        retrySleeper: @escaping @MainActor (Duration) async throws -> Void
    ) {
        self.viewModel = viewModel
        self.context = context
        self.operationId = operationId
        self.activationID = activationID
        self.recoversInitialFailure = recoversInitialFailure
        self.failurePresentation = failurePresentation
        self.shiftRepository = shiftRepository
        self.shiftSwapRequestRepository = shiftSwapRequestRepository
        self.retrySleeper = retrySleeper
    }

    func run() async {
        defer {
            viewModel?.schedulePendingInitialCalendarHydration(after: operationId, context: context)
            viewModel?.finishShiftsRefreshOperation(operationId)
        }
        do {
            try Task.checkCancellation()
            let (loadedShifts, loadedRequests) = try await performInitialLoadWithRecovery(
                enabled: recoversInitialFailure,
                shouldRetry: { [weak self] in
                    guard let self else { return false }
                    return viewModel?.isCurrentShiftsRefresh(operationId, context: context) == true
                },
                sleeper: retrySleeper,
                operation: {
                    async let shifts = shiftRepository.allShifts(environment: context.environment)
                    async let requests = shiftSwapRequestRepository.allShiftSwapRequests(
                        environment: context.environment
                    )
                    return try await (shifts, requests)
                }
            )
            try Task.checkCancellation()
            guard let viewModel,
                  viewModel.isCurrentShiftsRefresh(operationId, context: context) else { return }
            viewModel.shiftsFeed = loadedShifts
            viewModel.shiftSwapRequests = loadedRequests.visible(to: context.session.member.id)
            viewModel.reconcileShiftSwapAcknowledgements(with: loadedRequests)
            viewModel.reconcileClosedShiftSwapRequests(with: loadedRequests, requesterID: context.session.member.id)
            clearResolvedLoadFailure(in: viewModel)
            viewModel.reconcileUncertainShiftSwapMutation(with: loadedRequests)
            viewModel.recomputeNextShifts()
            if let activationID {
                viewModel.lastReadBackActivationID = activationID
            }
        } catch is CancellationError {
            return
        } catch {
            guard !Task.isCancelled,
                  let viewModel,
                  viewModel.isCurrentShiftsRefresh(operationId, context: context) else { return }
            showLoadFailure(in: viewModel)
        }
    }

    private func clearResolvedLoadFailure(in viewModel: ShiftsFeatureViewModel) {
        // A successful read may still omit a request or return its pre-ACK state.
        let unresolvedIDs = viewModel.unresolvedAcknowledgedReadBackIDs()
        viewModel.shiftsLoadFailure = unresolvedIDs.isEmpty ? nil : .acknowledgedReadBack(requestIDs: unresolvedIDs)
    }

    private func showLoadFailure(in viewModel: ShiftsFeatureViewModel) {
        let unresolvedIDs = viewModel.unresolvedAcknowledgedReadBackIDs(
            including: failurePresentation.acknowledgedRequestIDs
        )
        if !unresolvedIDs.isEmpty {
            viewModel.shiftsLoadFailure = .acknowledgedReadBack(requestIDs: unresolvedIDs)
            return
        }
        viewModel.shiftsLoadFailure = .load
        if failurePresentation == .global {
            viewModel.feedbackCenter.show(AccessL10nKey.feedbackUnableLoadData)
        }
    }
}
