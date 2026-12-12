import Foundation

enum ShiftSwapCancellationFailure {
    case requestClosed
    case rejected
    case unconfirmed
}

enum ShiftSwapResponseFailure {
    case closed
    case shiftUnavailable
    case unconfirmed
}

enum ShiftSwapApplyFailure {
    case candidateUnavailable
    case assignmentsChanged
    case candidateExpired(isDelivery: Bool)
    case requestedShiftPassed
    case participantInactive
    case requestClosed
    case unconfirmed(operationID: UInt64)
}

private enum ShiftSwapApplyEligibility: Equatable {
    case eligible
    case unavailable
    case rejected(ShiftSwapOfferRejection)
}

enum ShiftSwapClosedRequestResolution: Equatable {
    case awaitingEvidence
    case cancelled
    case applied(ShiftSwapRequest)
}

enum ShiftSwapOfferRejection: Equatable {
    case expired
    case inactiveParticipant
    case requestedShiftPassed
    case effectiveRequestedShiftStarted
}

enum ShiftSwapCandidateExclusion: Hashable {
    case offer(ShiftSwapCandidate)
    case member(String)
    case requestedShiftPassed
}

enum ShiftSwapFailureHandler {
    case create(@MainActor (ShiftSwapCreateRejection) -> Void)
    case cancel(@MainActor (ShiftSwapCancellationFailure) -> Void)
    case response(@MainActor (ShiftSwapResponseFailure) -> Void)
    case apply(isDelivery: Bool, @MainActor (ShiftSwapApplyFailure) -> Void)
}

struct ShiftSwapTimedTarget {
    let id: String
    let shiftAtSubmission: ShiftAssignment?
}

extension ShiftSwapCommandError {
    var isUnconfirmed: Bool { self == .unavailable || self == .invalidData }

    var applyOfferRejection: ShiftSwapOfferRejection? {
        switch self {
        case .applyCandidateExpired: .expired
        case .applyParticipantInactive: .inactiveParticipant
        case .applyRequestedShiftPassed: .requestedShiftPassed
        default: nil
        }
    }

    var isDefinitive: Bool {
        switch self {
        case .noCandidates, .permissionDenied, .responseShiftUnavailable, .shiftAssignmentsChanged,
             .requestClosed, .applyCandidateExpired, .applyParticipantInactive, .applyRequestedShiftPassed,
             .conflict, .invalidRequest: true
        case .unavailable, .invalidData, .unknown: false
        }
    }
}

extension ShiftsFeatureViewModel {
    func updateShiftSwapDraft(_ update: (inout ShiftSwapDraft) -> Void) {
        var draft = shiftSwapDraft
        update(&draft)
        shiftSwapDraft = draft
    }

    func startCreatingShiftSwap(shiftId: String) {
        shiftSwapDraft = ShiftSwapDraft(
            shiftId: shiftId,
            reason: ""
        )
    }

    func clearShiftSwapDraft() {
        shiftSwapDraft = ShiftSwapDraft()
    }

    func dismissShiftSwapActivity(requestId: String) {
        dismissedShiftSwapRequestIds.insert(requestId)
    }

    func startSavingShiftSwapRequest(
        showsUncertainty: Bool = false,
        onDefinitiveCreateRejection: (@MainActor (ShiftSwapCreateRejection) -> Void)? = nil
    ) -> Task<Bool, Never>? {
        guard let context = authorizedSessionContext,
              let submission = shiftSwapCreateSubmission(for: context),
              let mutationTask = startShiftSwapMutation(
                  .create(submission),
                  context: context,
                  reportsUncertainCreateInline: showsUncertainty,
                  failureHandler: onDefinitiveCreateRejection.map { .create($0) }
              ) else { return nil }
        return mutationTask
    }

    @discardableResult
    func acceptShiftSwapRequest(requestId: String, candidateShiftId: String) -> Task<Bool, Never>? {
        respondToShiftSwapRequest(requestId: requestId, candidateShiftId: candidateShiftId, responseStatus: .available)
    }

    func rejectShiftSwapRequest(requestId: String, candidateShiftId: String) {
        _ = respondToShiftSwapRequest(
            requestId: requestId,
            candidateShiftId: candidateShiftId,
            responseStatus: .unavailable
        )
    }

    func startCancellingShiftSwapRequest(
        requestId: String,
        onFailure: (@MainActor (ShiftSwapCancellationFailure) -> Void)? = nil
    ) -> Task<Bool, Never>? {
        guard let context = authorizedSessionContext,
              !acknowledgedShiftSwapRequestIds.contains(requestId),
              shiftSwapRequests.contains(where: { $0.id == requestId }),
              let mutationTask = startShiftSwapMutation(
                  .cancel(requestId: requestId),
                  context: context,
                  failureHandler: onFailure.map { .cancel($0) }
              ) else { return nil }
        return mutationTask
    }

    var cancellingShiftSwapRequestID: String? {
        guard isUpdatingShiftSwapRequest,
              case .cancel(let requestId)? = activeShiftSwapMutationIntent else { return nil }
        return requestId
    }

    func isConfirmingShiftSwap(requestId: String, candidate: ShiftSwapCandidate) -> Bool {
        guard isUpdatingShiftSwapRequest,
              case .apply(let activeRequestId, let activeCandidate)? = activeShiftSwapMutationIntent else {
            return false
        }
        return activeRequestId == requestId && activeCandidate == candidate
    }

    @discardableResult
    func confirmShiftSwapRequest(
        requestId: String,
        candidate: ShiftSwapCandidate,
        onFailure: (@MainActor (ShiftSwapApplyFailure) -> Void)? = nil
    ) -> Task<Bool, Never>? {
        guard let context = authorizedSessionContext,
              !acknowledgedShiftSwapRequestIds.contains(requestId),
              let request = shiftSwapRequests.first(where: { $0.id == requestId }),
              request.requesterUserId == context.session.member.id,
              request.status == .open,
              request.candidates.contains(candidate),
              request.availableResponses.contains(where: {
                  $0.userId == candidate.userId && $0.shiftId == candidate.shiftId
              }) else { return nil }

        let shiftType = shiftsFeed.first { $0.id == request.requestedShiftId }?.type
            ?? shiftsFeed.first { $0.id == candidate.shiftId }?.type
        let handler = onFailure.map { ShiftSwapFailureHandler.apply(isDelivery: shiftType == .delivery, $0) }
        switch shiftSwapApplyEligibility(candidate, request: request, nowMillis: currentNowMillis) {
        case .unavailable:
            return nil
        case .rejected(let reason):
            guard canSubmitShiftSwapRequestMutation(for: requestId) else { return nil }
            handleRejectedSwapOffer(candidate, requestID: requestId, reason: reason, handler: handler)
            return nil
        case .eligible:
            return startShiftSwapMutation(
                .apply(requestId: requestId, candidate: candidate),
                context: context,
                failureHandler: handler
            )
        }
    }

    private func shiftSwapCreateSubmission(for context: SessionContext) -> ShiftSwapCreateSubmission? {
        let draft = shiftSwapDraft
        guard !draft.shiftId.isEmpty,
              let shift = shiftsFeed.first(where: { $0.id == draft.shiftId }),
              canRequestSwapForShift(shift, currentMemberId: context.session.member.id) else { return nil }
        return ShiftSwapCreateSubmission(
            draft: draft,
            requestedShiftId: shift.id,
            reason: draft.reason.trimmingCharacters(in: .whitespacesAndNewlines)
        )
    }

    func shiftSwapTimedTargets(for intent: ShiftSwapMutationIntent) -> [ShiftSwapTimedTarget] {
        let shiftIDs: [String]
        switch intent {
        case .create(let submission): shiftIDs = [submission.requestedShiftId]
        case .respond(let requestID, _, let candidateShiftID, _):
            let requestedShiftID = shiftSwapRequests.first { $0.id == requestID }?.requestedShiftId
            shiftIDs = [requestedShiftID, candidateShiftID].compactMap { $0 }
        case .apply(let requestID, _):
            guard let request = shiftSwapRequests.first(where: { $0.id == requestID }) else { return [] }
            shiftIDs = [request.requestedShiftId]
        case .cancel: return []
        }
        return shiftIDs.map { id in
            ShiftSwapTimedTarget(id: id, shiftAtSubmission: shiftsFeed.first { $0.id == id })
        }
    }

    func canDispatchSwap(
        _ intent: ShiftSwapMutationIntent,
        targets: [ShiftSwapTimedTarget],
        handler: ShiftSwapFailureHandler?
    ) -> Bool {
        let assignments = targets.compactMap { target in
            shiftsFeed.first { $0.id == target.id } ?? target.shiftAtSubmission
        }
        guard case .apply(let requestID, let candidate) = intent else {
            return hasTimeBeforeEffectiveStarts(assignments)
        }
        if let rejection = requestedShiftRejection(assignments.first, nowMillis: currentNowMillis) {
            handleRejectedSwapOffer(candidate, requestID: requestID, reason: rejection, handler: handler)
            return false
        }
        return true
    }

    func sendingShiftSwapResponse(requestId: String, candidate: ShiftSwapCandidate) -> ShiftSwapResponseStatus? {
        guard isUpdatingShiftSwapRequest,
              case .respond(let activeId, let userId, let shiftId, let response)? = activeShiftSwapMutationIntent,
              activeId == requestId,
              candidate.userId == userId,
              candidate.shiftId == shiftId else { return nil }
        return response
    }

    func handleClosedShiftSwapRequest(requestID: String, handler: ShiftSwapFailureHandler?) {
        closedShiftSwapRequests[requestID] = .awaitingEvidence
        requestShiftBoardRefresh()
        switch handler {
        case .apply(_, let present): present(.requestClosed)
        case .cancel(let present): present(.requestClosed)
        default: break
        }
    }

    func blocksClosedShiftSwapMutation(_ key: ShiftSwapMutationUncertaintyKey) -> Bool {
        guard case .request(let requestID) = key else { return false }
        return closedShiftSwapRequests[requestID] != nil
    }

    func reconcileClosedShiftSwapRequests(with requests: [ShiftSwapRequest], requesterID: String) {
        for request in requests where request.requesterUserId == requesterID &&
            closedShiftSwapRequests[request.id] == .awaitingEvidence {
            switch request.status {
            case .cancelled: closedShiftSwapRequests[request.id] = .cancelled
            case .applied: closedShiftSwapRequests[request.id] = .applied(request)
            case .open: break
            }
        }
    }

    func handleUnavailableSwapShift(_ intent: ShiftSwapMutationIntent, handler: ShiftSwapFailureHandler?) {
        switch intent {
        case .respond(let requestID, let userID, let shiftID, _):
            excludeShiftSwapCandidate(.offer(.init(userId: userID, shiftId: shiftID)), requestID: requestID)
        case .apply(let requestID, let candidate):
            excludeShiftSwapCandidate(.offer(candidate), requestID: requestID)
        default:
            return
        }
        switch handler {
        case .response(let present): present(.shiftUnavailable)
        case .apply(_, let present): present(.assignmentsChanged)
        default: break
        }
    }

    func showShiftSwapError(_ error: any Error) {
        let messageKey: String
        switch error as? ShiftSwapCommandError {
        case .noCandidates:
            messageKey = AccessL10nKey.feedbackShiftSwapNoCandidates
        case .permissionDenied, .responseShiftUnavailable:
            messageKey = AccessL10nKey.feedbackShiftSwapPermissionDenied
        case .conflict, .shiftAssignmentsChanged, .requestClosed,
             .applyCandidateExpired, .applyParticipantInactive, .applyRequestedShiftPassed:
            messageKey = AccessL10nKey.feedbackShiftSwapConflict
        case .unavailable:
            messageKey = AccessL10nKey.feedbackShiftSwapUnavailable
        case .invalidRequest, .invalidData:
            messageKey = AccessL10nKey.feedbackShiftSwapInvalidData
        case .unknown, .none:
            messageKey = AccessL10nKey.feedbackUnableSaveChanges
        }
        feedbackCenter.show(messageKey)
    }

    func handleRejectedSwapOffer(
        _ candidate: ShiftSwapCandidate,
        requestID: String,
        reason: ShiftSwapOfferRejection,
        handler: ShiftSwapFailureHandler?
    ) {
        let exclusion: ShiftSwapCandidateExclusion? = switch reason {
        case .expired: .offer(candidate)
        case .inactiveParticipant: .member(candidate.userId)
        case .requestedShiftPassed: .requestedShiftPassed
        case .effectiveRequestedShiftStarted: nil
        }
        if let exclusion {
            excludeShiftSwapCandidate(exclusion, requestID: requestID)
        }
        if case .apply(let isDelivery, let present) = handler {
            let feedback: ShiftSwapApplyFailure = switch reason {
            case .expired: .candidateExpired(isDelivery: isDelivery)
            case .inactiveParticipant: .participantInactive
            case .requestedShiftPassed, .effectiveRequestedShiftStarted: .requestedShiftPassed
            }
            present(feedback)
        }
    }

    private func excludeShiftSwapCandidate(_ exclusion: ShiftSwapCandidateExclusion, requestID: String) {
        shiftSwapCandidateExclusions[requestID, default: []].insert(exclusion)
        requestShiftBoardRefresh()
    }

    func eligibleShiftSwapApplyCandidates(
        for request: ShiftSwapRequest,
        checksEffectiveStart: Bool = true
    ) -> [ShiftSwapCandidate] {
        let nowMillis = currentNowMillis
        return request.candidates.filter { candidate in
            shiftSwapApplyEligibility(
                candidate, request: request, nowMillis: nowMillis, checksEffectiveStart: checksEffectiveStart
            ) == .eligible
        }
    }

    func awaitsEligibleShiftSwapResponse(for request: ShiftSwapRequest) -> Bool {
        eligibleShiftSwapApplyCandidates(for: request).contains { candidate in
            hasAvailableCandidateShift(candidate, requestID: request.id) &&
                !request.responses.contains { $0.userId == candidate.userId && $0.shiftId == candidate.shiftId }
        }
    }

    func hasRequestedShiftPassed(for request: ShiftSwapRequest) -> Bool {
        shiftSwapCandidateExclusions[request.id]?.contains(.requestedShiftPassed) == true ||
            hasRequestedShiftPassed(shiftsFeed.first { $0.id == request.requestedShiftId }, nowMillis: currentNowMillis)
    }

    func showsRequestedShiftPassedStatus(for request: ShiftSwapRequest) -> Bool {
        if shiftSwapCandidateExclusions[request.id]?.contains(.requestedShiftPassed) == true {
            return true
        }
        guard let shift = shiftsFeed.first(where: { $0.id == request.requestedShiftId }) else { return false }
        return hasEffectiveShiftStarted(shift)
    }

    private func hasRequestedShiftPassed(_ shift: ShiftAssignment?, nowMillis: Int64) -> Bool {
        guard let shift else { return false }
        return shift.dateMillis < nowMillis
    }

    private func requestedShiftRejection(
        _ shift: ShiftAssignment?,
        nowMillis: Int64,
        checksEffectiveStart: Bool = true
    ) -> ShiftSwapOfferRejection? {
        if hasRequestedShiftPassed(shift, nowMillis: nowMillis) {
            return .requestedShiftPassed
        }
        guard checksEffectiveStart, let shift, effectiveDateMillis(for: shift) <= nowMillis else { return nil }
        return .effectiveRequestedShiftStarted
    }

    private func shiftSwapApplyEligibility(
        _ candidate: ShiftSwapCandidate,
        request: ShiftSwapRequest,
        nowMillis: Int64,
        checksEffectiveStart: Bool = true
    ) -> ShiftSwapApplyEligibility {
        let requested = shiftsFeed.first { $0.id == request.requestedShiftId }
        let offered = shiftsFeed.first { $0.id == candidate.shiftId }
        let exclusions = shiftSwapCandidateExclusions[request.id]
        guard exclusions?.contains(.requestedShiftPassed) != true,
              exclusions?.contains(.offer(candidate)) != true,
              exclusions?.contains(.member(candidate.userId)) != true,
              requested?.isAssigned(to: request.requesterUserId) != false,
              offered?.isAssigned(to: candidate.userId) != false else { return .unavailable }
        if let rejection = requestedShiftRejection(
            requested, nowMillis: nowMillis, checksEffectiveStart: checksEffectiveStart
        ) {
            return .rejected(rejection)
        }
        guard let offered else { return .eligible }
        let minimumLead: Int64 = (requested?.type ?? offered.type) == .delivery ? 14 * 24 * 60 * 60 * 1_000 : 0
        let (deadline, overflow) = nowMillis.addingReportingOverflow(minimumLead)
        return overflow || offered.dateMillis < deadline ? .rejected(.expired) : .eligible
    }

    func hasAvailableCandidateShift(_ candidate: ShiftSwapCandidate, requestID: String) -> Bool {
        guard shiftSwapCandidateExclusions[requestID]?.contains(.offer(candidate)) != true else { return false }
        let shift = shiftsFeed.first { $0.id == candidate.shiftId }
        return shift?.assignedUserIds.contains(candidate.userId) != false
    }

    func hasShiftSwapResponseTimeRemaining(for request: ShiftSwapRequest, candidate: ShiftSwapCandidate) -> Bool {
        let assignments = [request.requestedShiftId, candidate.shiftId].compactMap { id in
            shiftsFeed.first { $0.id == id }
        }
        return hasTimeBeforeEffectiveStarts(assignments)
    }

    private func hasTimeBeforeEffectiveStarts(_ assignments: [ShiftAssignment]) -> Bool {
        guard !assignments.isEmpty else { return true }
        let nowMillis = currentNowMillis
        return assignments.allSatisfy { !hasEffectiveShiftStarted($0, nowMillis: nowMillis) }
    }

    func respondToShiftSwapRequest(
        requestId: String,
        candidateShiftId: String,
        responseStatus: ShiftSwapResponseStatus,
        onFailure: (@MainActor (ShiftSwapResponseFailure) -> Void)? = nil
    ) -> Task<Bool, Never>? {
        guard let context = authorizedSessionContext,
              !acknowledgedShiftSwapRequestIds.contains(requestId),
              let request = shiftSwapRequests.first(where: { $0.id == requestId }),
              let candidate = request.candidates.first(where: {
                  $0.userId == context.session.member.id && $0.shiftId == candidateShiftId
              }), hasAvailableCandidateShift(candidate, requestID: requestId),
              hasShiftSwapResponseTimeRemaining(for: request, candidate: candidate) else { return nil }

        return startShiftSwapMutation(
            .respond(
                requestId: requestId,
                userId: candidate.userId,
                candidateShiftId: candidate.shiftId,
                response: responseStatus
            ),
            context: context,
            failureHandler: onFailure.map { .response($0) }
        )
    }
}
