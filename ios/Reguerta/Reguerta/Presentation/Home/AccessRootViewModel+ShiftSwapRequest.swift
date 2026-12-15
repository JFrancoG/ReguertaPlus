import Foundation

enum ShiftSwapClosedRequestAction: Equatable {
    case apply
    case cancel
}

enum ShiftSwapRouteFeedback: Equatable {
    case createRejection(ShiftSwapCreateRejection)
    case cancellationRejection
    case cancellationUnconfirmed(requestID: String)
    case cancellationConfirmed
    case responseClosed
    case responseShiftUnavailable
    case responseUnconfirmed(requestID: String, candidateShiftID: String, response: ShiftSwapResponseStatus)
    case responseRecorded(ShiftSwapResponseStatus)
    case candidateUnavailable
    case applyAssignmentsChanged
    case applyCandidateExpired(isDelivery: Bool)
    case applyRequestedShiftPassed
    case applyParticipantInactive
    case requestClosed(requestID: String, action: ShiftSwapClosedRequestAction, isCancelled: Bool)
    case applyUnconfirmed(requestID: String, operationID: UInt64)

    var destination: HomeDestination {
        switch self {
        case .createRejection: .shiftSwapRequest
        case .cancellationRejection, .cancellationUnconfirmed, .cancellationConfirmed,
             .responseClosed, .responseShiftUnavailable, .responseUnconfirmed, .responseRecorded,
             .candidateUnavailable, .applyAssignmentsChanged, .applyCandidateExpired,
             .applyRequestedShiftPassed, .applyParticipantInactive, .requestClosed, .applyUnconfirmed: .shifts
        }
    }

    var hidesGlobalFeedback: Bool {
        switch self {
        case .createRejection: false
        case .cancellationRejection, .cancellationUnconfirmed, .cancellationConfirmed,
             .responseClosed, .responseShiftUnavailable, .responseUnconfirmed, .responseRecorded,
             .candidateUnavailable, .applyAssignmentsChanged, .applyCandidateExpired,
             .applyRequestedShiftPassed, .applyParticipantInactive, .requestClosed, .applyUnconfirmed: true
        }
    }

    var usesCloseAction: Bool {
        switch self {
        case .cancellationRejection, .cancellationUnconfirmed, .cancellationConfirmed,
             .responseClosed, .responseUnconfirmed, .candidateUnavailable, .applyUnconfirmed: true
        case .createRejection, .responseRecorded, .responseShiftUnavailable,
             .applyAssignmentsChanged, .applyCandidateExpired, .applyRequestedShiftPassed,
             .applyParticipantInactive, .requestClosed: false
        }
    }

    var defersWhileDrawerIsOpen: Bool {
        switch self {
        case .createRejection, .responseRecorded: false
        default: true
        }
    }
}

struct ShiftSwapRouteState {
    var generation: UInt64 = 0
    var feedback: ShiftSwapRouteFeedbackPresentation?
}

struct ShiftSwapRouteFeedbackPresentation {
    let id = UUID()
    var feedback: ShiftSwapRouteFeedback
    let authorizationBoundaryRevision: UInt64
}

struct AppliedShiftSwapFeedbackPresentation {
    let requestID: String
    let message: String
    let routeGeneration: UInt64
    let authorizationBoundaryRevision: UInt64
}

private struct ShiftSwapRouteIntent {
    let destination: HomeDestination
    let routeGeneration: UInt64
    let authorizationBoundaryRevision: UInt64
}

extension AccessRootViewModel {
    var visibleShiftSwapFeedback: ShiftSwapRouteFeedbackPresentation? {
        guard let session = currentHomeSession, session.representsActiveAuthorization,
              var presentation = shiftSwapRouteState.feedback,
              presentation.feedback.destination == homeDestination,
              presentation.authorizationBoundaryRevision == sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        else { return nil }
        if presentation.feedback.defersWhileDrawerIsOpen, isHomeDrawerPresented || showsHomeSignOutDialog {
            return nil
        }
        if case .cancellationUnconfirmed(let requestID) = presentation.feedback,
           shiftsViewModel.shiftSwapRequests.contains(where: {
               $0.id == requestID && $0.requesterUserId == session.member.id && $0.status == .cancelled
           }) {
            presentation.feedback = .cancellationConfirmed
        }
        if case .responseUnconfirmed(let requestID, let candidateShiftID, let response) = presentation.feedback {
            if let request = shiftsViewModel.shiftSwapRequests.first(where: { $0.id == requestID }) {
                guard request.status == .open else { return nil }
                let expected = ShiftSwapAcknowledgement.respond(
                    userId: session.member.id,
                    candidateShiftId: candidateShiftID,
                    response: response
                )
                if expected.isReflected(in: request) {
                    presentation.feedback = .responseRecorded(response)
                    return presentation
                }
            }
            let key = ShiftSwapMutationUncertaintyKey.request(requestId: requestID)
            guard shiftsViewModel.uncertainShiftSwapMutationIntents[key] != nil else { return nil }
        }
        if case .requestClosed(let requestID, let action, _) = presentation.feedback {
            switch shiftsViewModel.closedShiftSwapRequests[requestID] {
            case .cancelled:
                presentation.feedback = .requestClosed(requestID: requestID, action: action, isCancelled: true)
            case .awaitingEvidence where !shiftsViewModel.isLoadingShifts:
                break
            default:
                return nil
            }
        }
        if case .applyUnconfirmed(let requestID, let operationID) = presentation.feedback {
            let key = ShiftSwapMutationUncertaintyKey.request(requestId: requestID)
            guard shiftsViewModel.uncertainShiftSwapMutationIntents[key]?.operationId == operationID else { return nil }
        }
        return presentation
    }

    var visibleAppliedShiftSwapFeedback: AppliedShiftSwapFeedbackPresentation? {
        guard isHomeRoute, homeDestination == .shifts,
              shiftsViewModel.authorizedSessionContext != nil,
              visibleShiftSwapFeedback == nil,
              !isHomeDrawerPresented, !showsHomeSignOutDialog,
              !showsRecoverSuccessDialog, !sessionViewModel.showSessionExpiredDialog,
              !sessionViewModel.showUnauthorizedDialog,
              newsNotificationsViewModel.pendingNewsDeletion == nil
        else { return nil }

        guard let request = appliedShiftSwapFeedbackRequest else { return nil }
        return AppliedShiftSwapFeedbackPresentation(
            requestID: request.id,
            message: shiftsViewModel.appliedShiftSwapDialogMessage(request),
            routeGeneration: shiftSwapRouteState.generation,
            authorizationBoundaryRevision: sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        )
    }

    func dismissAppliedShiftSwapFeedback(_ presentation: AppliedShiftSwapFeedbackPresentation) {
        guard presentation.routeGeneration == shiftSwapRouteState.generation,
              presentation.authorizationBoundaryRevision == sessionViewModel.shiftSwapAuthorizationBoundaryRevision,
              visibleAppliedShiftSwapFeedback?.requestID == presentation.requestID else { return }
        shiftsViewModel.dismissShiftSwapActivity(requestId: presentation.requestID)
        if appliedFeedbackRequestID == presentation.requestID {
            shiftSwapRouteState.feedback = nil
        }
    }

    func advanceShiftSwapRoute(from previous: HomeDestination, to destination: HomeDestination) {
        let shiftSwapDestinations: Set<HomeDestination> = [.shifts, .shiftSwapRequest, .shiftSwapSubmissionStatus]
        guard shiftSwapDestinations.contains(previous) || shiftSwapDestinations.contains(destination) else { return }
        shiftSwapRouteState.generation &+= 1
        shiftSwapRouteState.feedback = nil
    }

    func openShiftSwapForm(for shiftId: String) {
        guard homeDestination == .shifts, let mode = shiftsViewModel.prepareShiftSwapForm(for: shiftId) else { return }
        homeDestination = switch mode {
        case .create: .shiftSwapRequest
        case .submissionStatus: .shiftSwapSubmissionStatus
        }
    }

    func startShiftSwapRequestSave() -> Task<Void, Never>? {
        guard homeDestination == .shiftSwapRequest, visibleShiftSwapFeedback == nil else { return nil }
        let intent = shiftSwapRouteIntent
        let task = shiftsViewModel.startSavingShiftSwapRequest(showsUncertainty: true) { [weak self] rejection in
            self?.presentSwapFeedback(.createRejection(rejection), intent: intent)
        }
        guard let task else { return nil }
        return Task { @MainActor [weak self] in
            let didSave = await task.value
            guard let self, didSave, ownsShiftSwapPresentation(intent) else { return }
            homeDestination = .shifts
        }
    }

    func startRespondingToShiftSwap(
        requestId: String,
        candidateShiftId: String,
        response: ShiftSwapResponseStatus
    ) -> Task<Void, Never>? {
        guard isHomeRoute, homeDestination == .shifts, visibleShiftSwapFeedback == nil else { return nil }
        let intent = shiftSwapRouteIntent
        let task = shiftsViewModel.respondToShiftSwapRequest(
            requestId: requestId,
            candidateShiftId: candidateShiftId,
            responseStatus: response
        ) { [weak self] failure in
            guard let self, isHomeRoute else { return }
            let feedback: ShiftSwapRouteFeedback = switch failure {
            case .closed: .responseClosed
            case .shiftUnavailable: .responseShiftUnavailable
            case .unconfirmed:
                .responseUnconfirmed(requestID: requestId, candidateShiftID: candidateShiftId, response: response)
            }
            presentSwapFeedback(feedback, intent: intent)
        }
        guard let task else { return nil }
        return Task { @MainActor [weak self] in
            guard await task.value, response == .available else { return }
            self?.presentSwapFeedback(.responseRecorded(response), intent: intent)
        }
    }

    func startCancellingShiftSwap(requestId: String) -> Task<Bool, Never>? {
        guard isHomeRoute, homeDestination == .shifts, visibleShiftSwapFeedback == nil,
              shiftsViewModel.visibleShiftSwapActivity.outgoing.contains(where: { $0.id == requestId }) else { return nil }
        let intent = shiftSwapRouteIntent
        return shiftsViewModel.startCancellingShiftSwapRequest(requestId: requestId) { [weak self] failure in
            guard let self, isHomeRoute else { return }
            let feedback: ShiftSwapRouteFeedback = switch failure {
            case .requestClosed: .requestClosed(requestID: requestId, action: .cancel, isCancelled: false)
            case .rejected: .cancellationRejection
            case .unconfirmed: .cancellationUnconfirmed(requestID: requestId)
            }
            presentSwapFeedback(feedback, intent: intent)
        }
    }

    func startApplyingShiftSwap(requestId: String, candidate: ShiftSwapCandidate) -> Task<Bool, Never>? {
        guard isHomeRoute, homeDestination == .shifts, visibleShiftSwapFeedback == nil else { return nil }
        let intent = shiftSwapRouteIntent
        return shiftsViewModel.confirmShiftSwapRequest(
            requestId: requestId,
            candidate: candidate
        ) { [weak self] failure in
            guard let self, isHomeRoute else { return }
            let feedback: ShiftSwapRouteFeedback = switch failure {
            case .candidateUnavailable: .candidateUnavailable
            case .assignmentsChanged: .applyAssignmentsChanged
            case .candidateExpired(let isDelivery): .applyCandidateExpired(isDelivery: isDelivery)
            case .requestedShiftPassed: .applyRequestedShiftPassed
            case .participantInactive: .applyParticipantInactive
            case .requestClosed: .requestClosed(requestID: requestId, action: .apply, isCancelled: false)
            case .unconfirmed(let operationID): .applyUnconfirmed(requestID: requestId, operationID: operationID)
            }
            presentSwapFeedback(feedback, intent: intent)
        }
    }

    func refreshAfterShiftSwapFeedback(id: UUID) {
        guard let presentation = visibleShiftSwapFeedback, presentation.id == id else { return }
        switch presentation.feedback {
        case .cancellationUnconfirmed, .responseClosed:
            shiftSwapRouteState.feedback = nil
            if !shiftsViewModel.isLoadingShifts {
                shiftsViewModel.requestShiftBoardRefresh()
            }
        case .candidateUnavailable:
            guard !shiftsViewModel.isLoadingShifts else { return }
            shiftSwapRouteState.feedback = nil
            shiftsViewModel.requestShiftBoardRefresh()
        case .responseUnconfirmed, .applyUnconfirmed:
            guard !shiftsViewModel.isLoadingShifts else { return }
            shiftsViewModel.requestShiftBoardRefresh()
        default:
            break
        }
    }

    func dismissShiftSwapFeedback(id: UUID) {
        guard visibleShiftSwapFeedback?.id == id else { return }
        shiftSwapRouteState.feedback = nil
    }

    private var appliedShiftSwapFeedbackRequest: ShiftSwapRequest? {
        if case .requestClosed(let requestID, _, _) = ownedShiftSwapFeedback {
            guard case .applied(let request)? = shiftsViewModel.closedShiftSwapRequests[requestID] else { return nil }
            if !shiftsViewModel.dismissedShiftSwapRequestIds.contains(requestID) {
                return request
            }
        }
        let history = shiftsViewModel.visibleShiftSwapActivity.history
        let confirmedRequest = appliedFeedbackRequestID.flatMap { requestID in
            history.first { $0.id == requestID && $0.status == .applied }
        }
        return confirmedRequest ?? history.first { $0.status == .applied }
    }

    private var appliedFeedbackRequestID: String? {
        switch ownedShiftSwapFeedback {
        case .applyUnconfirmed(let requestID, _), .requestClosed(let requestID, _, _): requestID
        default: nil
        }
    }

    private var ownedShiftSwapFeedback: ShiftSwapRouteFeedback? {
        guard let presentation = shiftSwapRouteState.feedback,
              presentation.authorizationBoundaryRevision == sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        else { return nil }
        return presentation.feedback
    }

    private var shiftSwapRouteIntent: ShiftSwapRouteIntent {
        ShiftSwapRouteIntent(
            destination: homeDestination,
            routeGeneration: shiftSwapRouteState.generation,
            authorizationBoundaryRevision: sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        )
    }

    private func presentSwapFeedback(_ feedback: ShiftSwapRouteFeedback, intent: ShiftSwapRouteIntent) {
        guard ownsShiftSwapPresentation(intent) else { return }
        shiftSwapRouteState.feedback = ShiftSwapRouteFeedbackPresentation(
            feedback: feedback,
            authorizationBoundaryRevision: intent.authorizationBoundaryRevision
        )
    }

    private func ownsShiftSwapPresentation(_ intent: ShiftSwapRouteIntent) -> Bool {
        homeDestination == intent.destination && shiftSwapRouteState.generation == intent.routeGeneration
            && sessionViewModel.shiftSwapAuthorizationBoundaryRevision == intent.authorizationBoundaryRevision
    }
}
