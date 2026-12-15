import Foundation

enum ShiftSwapSubmissionStatus: Equatable {
    case unconfirmed
    case checking
    case found
    case notFound
    case failed
}

enum ShiftSwapFormMode {
    case create
    case submissionStatus
}

struct ShiftSwapSubmissionCheck: Equatable {
    let id = UUID()
    let shiftId: String
    let receiptOperationId: UInt64
    let authorizationBoundaryRevision: UInt64
}

extension ShiftsFeatureViewModel {
    func shiftSwapSubmissionStatus(for shiftId: String) -> ShiftSwapSubmissionStatus? {
        guard authorizedSessionContext != nil, let receipt = uncertainCreateReceipt(for: shiftId) else { return nil }
        if activeShiftSwapSubmissionCheck?.receiptOperationId == receipt.operationId {
            return .checking
        }
        return shiftSwapSubmissionCheckResults[receipt.operationId] ?? .unconfirmed
    }

    func canInspectShiftSwapSubmission(for shift: ShiftAssignment) -> Bool {
        guard uncertainCreateReceipt(for: shift.id) != nil, let context = authorizedSessionContext else { return false }
        return !shiftSwapRequests.hasOpenSwap(requesterUserId: context.session.member.id, requestedShiftId: shift.id)
    }

    func prepareShiftSwapForm(for shiftId: String) -> ShiftSwapFormMode? {
        guard let context = authorizedSessionContext,
              let shift = shiftsFeed.first(where: { $0.id == shiftId }) else { return nil }
        if canInspectShiftSwapSubmission(for: shift), let receipt = uncertainCreateReceipt(for: shiftId),
           case .create(let submission) = receipt.intent {
            shiftSwapDraft = submission.draft
            return .submissionStatus
        }
        guard canRequestSwapForShift(shift, currentMemberId: context.session.member.id) else { return nil }
        startCreatingShiftSwap(shiftId: shiftId)
        return .create
    }

    func requestShiftSwapSubmissionCheck(for shiftId: String) -> Task<Void, Never>? {
        guard activeShiftSwapSubmissionCheck == nil, shiftSwapDraft.shiftId == shiftId, !isSavingShiftSwapRequest,
              let context = authorizedSessionContext, let receipt = uncertainCreateReceipt(for: shiftId) else {
            return nil
        }
        let check = ShiftSwapSubmissionCheck(
            shiftId: shiftId, receiptOperationId: receipt.operationId,
            authorizationBoundaryRevision: sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        )
        activeShiftSwapSubmissionCheck = check
        let repository = shiftSwapRequestRepository
        let task = Task { @MainActor [weak self] in
            var result: ShiftSwapSubmissionStatus?
            defer { self?.finishShiftSwapSubmissionCheck(check, context: context, result: result) }
            guard !Task.isCancelled, self?.ownsShiftSwapSubmissionCheck(check, context: context) == true else { return }
            do {
                let requests = try await repository.allShiftSwapRequests(environment: context.environment)
                try Task.checkCancellation()
                let found = requests.hasOpenSwap(requesterUserId: context.session.member.id, requestedShiftId: shiftId)
                result = found ? .found : .notFound
            } catch is CancellationError {
                return
            } catch {
                if !Task.isCancelled { result = .failed }
            }
        }
        shiftSwapSubmissionCheckTask = task
        return task
    }

    func resetShiftSwapSubmissionChecks() {
        activeShiftSwapSubmissionCheck = nil
        shiftSwapSubmissionCheckResults = [:]
        shiftSwapSubmissionCheckTask?.cancel()
        shiftSwapSubmissionCheckTask = nil
    }

    private func uncertainCreateReceipt(for shiftId: String) -> ShiftSwapMutationUncertaintyReceipt? {
        guard handledShiftSwapAuthorizationBoundaryRevision == sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        else { return nil }
        return uncertainShiftSwapMutationIntents[.create(requestedShiftId: shiftId)]
    }

    private func ownsShiftSwapSubmissionCheck(_ check: ShiftSwapSubmissionCheck, context: SessionContext) -> Bool {
        activeShiftSwapSubmissionCheck == check
            && check.authorizationBoundaryRevision == sessionViewModel.shiftSwapAuthorizationBoundaryRevision
            && isCurrentSession(context)
            && uncertainCreateReceipt(for: check.shiftId)?.operationId == check.receiptOperationId
    }

    private func finishShiftSwapSubmissionCheck(
        _ check: ShiftSwapSubmissionCheck, context: SessionContext, result: ShiftSwapSubmissionStatus?
    ) {
        guard activeShiftSwapSubmissionCheck == check else { return }
        defer {
            activeShiftSwapSubmissionCheck = nil
            shiftSwapSubmissionCheckTask = nil
        }
        // Existence is display evidence, not an acknowledgement of the original command.
        guard ownsShiftSwapSubmissionCheck(check, context: context), let result else { return }
        shiftSwapSubmissionCheckResults[check.receiptOperationId] = result
    }
}

extension Array where Element == ShiftSwapRequest {
    func hasOpenSwap(requesterUserId: String, requestedShiftId: String) -> Bool {
        contains { request in
            request.requesterUserId == requesterUserId && request.requestedShiftId == requestedShiftId
                && request.status == .open
        }
    }
}
