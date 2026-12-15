import Foundation
import Observation

/// Owns a single coverage inbox and serial mutation for one authorization revision.
/// A lost command response retains its exact intent for explicit replay; it never implies rollback.
@MainActor
@Observable
final class ShiftCoverageViewModel {
    enum ReadOutcome {
        case loaded(caseId: String?)
        case failed
        case ignored
    }

    private enum FailureSource: Equatable {
        case overviewRead
        case overviewReadWithoutAdministrationRecovery
        case administrationRead
        case administrationBootstrapRead
        case administrationConflict(AdministrationConflict)
        case authorizedSpacingReadback
    }

    private struct RetainedRead {
        let detailCaseID: String?
        let isCurrent: @MainActor () -> Bool
    }

    private(set) var session: ShiftCoverageSession?
    private(set) var snapshot: ShiftCoverageSnapshot?
    private(set) var pendingCommand: ShiftCoverageCommand?
    private(set) var administration: ShiftCoverageAdministrationSnapshot?
    private(set) var pendingAdministrationCommand: ShiftCoverageAdministrationCommand?
    private var failureDetails: (value: ShiftCoverageFailure, source: FailureSource?)?
    private(set) var acceptanceRejectedBySession = false
    private(set) var isBusy = false
    private(set) var isLoadingEmptyOverview = false
    private var refreshingDetailCaseID: String?
    private var staleDetailCaseID: String?
    @ObservationIgnored private let repository: any ShiftCoverageRepository
    @ObservationIgnored private var receivedAt = ContinuousClock.now
    @ObservationIgnored private var detailEventId: String?
    @ObservationIgnored private var overviewRequested = false
    @ObservationIgnored private var generation: UInt64 = 0
    @ObservationIgnored private var administrationVisit: UInt64 = 0
    @ObservationIgnored private var pendingAdministrationVisit: UInt64 = 0

    init(repository: any ShiftCoverageRepository) {
        self.repository = repository
    }

    func bind(_ session: ShiftCoverageSession?) {
        guard self.session != session else { return }
        generation &+= 1
        self.session = session
        detailEventId = nil
        overviewRequested = false
        snapshot = nil
        pendingCommand = nil
        administration = nil
        pendingAdministrationCommand = nil
        failureDetails = nil
        acceptanceRejectedBySession = false
        isBusy = false
        isLoadingEmptyOverview = false
        refreshingDetailCaseID = nil
        staleDetailCaseID = nil
    }

    var nowMillis: Int64 {
        guard let snapshot else { return 0 }
        let elapsed = receivedAt.duration(to: .now).components
        return snapshot.serverTimeMillis + elapsed.seconds * 1000 + elapsed.attoseconds / 1_000_000_000_000_000
    }

    var hasPendingCommand: Bool { pendingCommand != nil || pendingAdministrationCommand != nil }

    var failure: ShiftCoverageFailure? { failureDetails?.value }

    func refresh() async {
        _ = await load(notificationEventId: detailEventId)
    }

    /// Retain the current detail while re-reading its original source. Cached actions are read-only until success.
    func refreshVisibleDetail(caseID: String, isCurrent: @escaping @MainActor () -> Bool) async -> ReadOutcome {
        guard !hasPendingCommand, caseItem(caseID) != nil, isCurrent() else { return .ignored }
        return await load(notificationEventId: detailEventId, retaining: RetainedRead(
            detailCaseID: caseID, isCurrent: isCurrent
        ))
    }

    func isDetailActionBlocked(for caseID: String) -> Bool {
        refreshingDetailCaseID == caseID || staleDetailCaseID == caseID
    }

    func refreshOverview() async {
        overviewRequested = true
        if refreshingDetailCaseID != nil, detailEventId != nil {
            snapshot = nil
        }
        guard !isBusy else { return }
        overviewRequested = false
        detailEventId = nil
        _ = await load(notificationEventId: nil)
    }

    func openNotification(_ eventId: String) async -> String? {
        guard !hasPendingCommand else { return nil }
        guard case .loaded(let caseId) = await load(notificationEventId: eventId) else { return nil }
        return caseId
    }

    /// Keeps the authorized overview available while opening one of its notices.
    /// Revalidate the originating visit before installing detail or returning a presentation failure.
    func openListedNotification(_ eventId: String, isCurrent: @escaping @MainActor () -> Bool) async -> ReadOutcome {
        guard !hasPendingCommand, detailEventId == nil, isCurrent(),
              snapshot?.notifications?.contains(where: { $0.eventId == eventId }) == true else { return .ignored }
        let retainedRead = RetainedRead(detailCaseID: nil, isCurrent: isCurrent)
        return await load(notificationEventId: eventId, retaining: retainedRead)
    }

    private func load(notificationEventId: String?, retaining retainedRead: RetainedRead? = nil) async -> ReadOutcome {
        guard let session, !isBusy else { return .ignored }
        let owner = generation
        isBusy = true
        let isOverview = notificationEventId == nil && retainedRead == nil
        isLoadingEmptyOverview = isOverview && snapshot == nil && !hasPendingCommand
        refreshingDetailCaseID = retainedRead?.detailCaseID
        if retainedRead == nil {
            snapshot = nil
            staleDetailCaseID = nil
        }
        administration = nil
        failureDetails = nil
        var outcome = ReadOutcome.ignored
        do {
            let result: ShiftCoverageSnapshot
            if let notificationEventId {
                result = try await repository.readNotification(eventId: notificationEventId, session: session)
            } else {
                result = try await repository.read(caseId: nil, session: session)
            }
            guard generation == owner else { return .ignored }
            try Task.checkCancellation()
            if retainedRead.map({ $0.isCurrent() && !overviewRequested }) ?? true {
                receivedAt = .now
                snapshot = result
                detailEventId = notificationEventId
                staleDetailCaseID = nil
                outcome = .loaded(caseId: result.notification?.caseId)
            }
        } catch {
            guard generation == owner else { return .ignored }
            outcome = finishLoadFailure(error, notificationEventId: notificationEventId, retaining: retainedRead)
        }
        guard generation == owner else { return .ignored }
        refreshingDetailCaseID = nil
        isLoadingEmptyOverview = false
        isBusy = false
        if overviewRequested {
            await refreshOverview()
            return .ignored
        }
        return outcome
    }

    private func finishLoadFailure(
        _ error: any Error,
        notificationEventId: String?,
        retaining retainedRead: RetainedRead?
    ) -> ReadOutcome {
        let failure = error as? ShiftCoverageFailure ?? .unavailable
        if let retainedRead, error is ShiftCoverageReadAccessDenied {
            let isVisibleDetail = retainedRead.detailCaseID != nil && retainedRead.isCurrent()
            record(isVisibleDetail ? ShiftCoverageFailure.detailAccessRevoked : .sessionChanged)
            return .ignored
        }
        let isRecoverableDetailRead = failure == .unavailable || failure == .invalidResponse
        guard let retainedRead, !failure.endsSession, failure != .localOnly,
              retainedRead.detailCaseID == nil || isRecoverableDetailRead else {
            snapshot = nil
            staleDetailCaseID = nil
            let overviewSource: FailureSource = Self.isRecoverableAdministrationReadFailure(error)
                ? .overviewRead : .overviewReadWithoutAdministrationRecovery
            record(error, source: notificationEventId == nil ? overviewSource : nil)
            return .ignored
        }
        guard !Task.isCancelled, !(error is CancellationError), !overviewRequested, retainedRead.isCurrent() else {
            return .ignored
        }
        staleDetailCaseID = retainedRead.detailCaseID
        return .failed
    }

    func submit(_ command: ShiftCoverageCommand) async {
        guard let session, !isBusy, snapshot != nil, !hasPendingCommand,
              !isDetailActionBlocked(for: command.caseId) else { return }
        pendingCommand = command
        await executePending(session: session, isRetry: false)
    }

    func retryPending() async {
        guard let session, !isBusy else { return }
        if pendingCommand != nil {
            await executePending(session: session, isRetry: true)
        } else if pendingAdministrationCommand != nil {
            await executePendingAdministration(session: session)
        }
    }

    func submitAdministration(_ command: ShiftCoverageAdministrationCommand) async {
        guard let session, !isBusy, snapshot?.isAdmin == true, administration != nil,
              !hasPendingCommand else { return }
        pendingAdministrationVisit = administrationVisit
        pendingAdministrationCommand = command
        await executePendingAdministration(session: session)
    }

    private func executePendingAdministration(session: ShiftCoverageSession) async {
        guard let command = pendingAdministrationCommand else { return }
        let owner = generation
        let visit = pendingAdministrationVisit
        var lostAdministrationAccess = false
        isBusy = true
        snapshot = nil
        administration = nil
        failureDetails = nil
        do {
            try await repository.executeAdministration(command, session: session)
            guard generation == owner else { return }
            // Acknowledgment ends replay even if either subsequent read is unavailable.
            pendingAdministrationCommand = nil
            try Task.checkCancellation()
            let overview = try await repository.read(caseId: nil, session: session)
            guard generation == owner else { return }
            lostAdministrationAccess = !overview.isAdmin
            let result = try await repository.readAdministration(session: session)
            guard generation == owner else { return }
            try Task.checkCancellation()
            receivedAt = .now
            snapshot = overview
            administration = result
        } catch {
            guard generation == owner else { return }
            let source = administrationFailureSource(
                error,
                command: command,
                canShowAcknowledgment: !lostAdministrationAccess && visit == administrationVisit
            )
            if case .rejected(let status, _) = error as? ShiftCoverageFailure,
               [400, 401, 403, 409].contains(status) {
                pendingAdministrationCommand = nil
            }
            record(error, source: source)
        }
        guard generation == owner else { return }
        isBusy = false
        if overviewRequested {
            await refreshOverview()
        }
    }

    private func executePending(session: ShiftCoverageSession, isRetry: Bool) async {
        guard let command = pendingCommand else { return }
        let owner = generation
        isBusy = true
        snapshot = nil
        administration = nil
        failureDetails = nil
        do {
            try await repository.execute(command, session: session)
            guard generation == owner else { return }
            // An acknowledged write stays acknowledged even if read-back fails or the task is cancelled.
            pendingCommand = nil
            try Task.checkCancellation()
            let result: ShiftCoverageSnapshot
            if let detailEventId {
                result = try await repository.readNotification(eventId: detailEventId, session: session)
            } else {
                result = try await repository.read(caseId: nil, session: session)
            }
            guard generation == owner else { return }
            try Task.checkCancellation()
            receivedAt = .now
            snapshot = result
        } catch {
            guard generation == owner else { return }
            // A read-back or a replay can fail after the original acceptance was committed.
            let initialAcceptance = command.action == .accept && !isRetry && pendingCommand != nil
            if case .rejected(let status, _) = error as? ShiftCoverageFailure,
               [400, 401, 403, 409].contains(status) {
                pendingCommand = nil
            }
            record(error, initialAcceptance: initialAcceptance)
        }
        guard generation == owner else { return }
        isBusy = false
        if overviewRequested {
            await refreshOverview()
        }
    }

    private func record(_ error: any Error, initialAcceptance: Bool = false, source: FailureSource? = nil) {
        let failure = (error as? ShiftCoverageFailure) ?? .unavailable
        if failure.endsSession {
            bind(nil)
            acceptanceRejectedBySession = initialAcceptance && failure != .sessionChanged
        }
        failureDetails = (failure, source)
    }
}

extension ShiftCoverageViewModel {
    enum AdministrationConflict: Equatable {
        case membership
        case spacingProposal
    }

    func refreshAdministration(
        while isCurrent: @MainActor () -> Bool = { true }
    ) async {
        guard let session, !isBusy, isCurrent() else { return }
        let owner = generation
        let visit = administrationVisit
        let retainsAcknowledgment = failureDetails?.source == .authorizedSpacingReadback
        func ownsVisit() -> Bool { visit == administrationVisit && isCurrent() }
        if snapshot == nil {
            await bootstrapAdministration(retainingAcknowledgment: retainsAcknowledgment, while: ownsVisit)
        }
        guard generation == owner, !Task.isCancelled, !isBusy, snapshot?.isAdmin == true, ownsVisit() else { return }
        isBusy = true
        administration = nil
        failureDetails = nil
        do {
            let result = try await repository.readAdministration(session: session)
            guard generation == owner else { return }
            if ownsVisit() {
                try Task.checkCancellation()
                administration = result
            }
        } catch {
            guard generation == owner else { return }
            let source: FailureSource = retainsAcknowledgment ? .authorizedSpacingReadback : .administrationRead
            recordAdministrationReadFailure(error, ownsVisit: ownsVisit(), source: source)
        }
        guard generation == owner else { return }
        isBusy = false
        if overviewRequested {
            await refreshOverview()
        }
    }

    var canRetryOverviewRead: Bool {
        guard let failureDetails, session != nil, snapshot == nil,
              !isBusy, !hasPendingCommand, !acceptanceRejectedBySession else { return false }
        guard failureDetails.source == .overviewRead
            || failureDetails.source == .overviewReadWithoutAdministrationRecovery else {
            return false
        }
        return failureDetails.value == .unavailable || failureDetails.value == .invalidResponse
    }

    var canRetryAdministrationRead: Bool {
        guard let failureDetails, session != nil, administration == nil,
              !isBusy, !hasPendingCommand, !acceptanceRejectedBySession else { return false }
        let isAdministrationRead = failureDetails.source == .administrationRead && snapshot?.isAdmin == true
        let isBootstrapRead = failureDetails.source == .administrationBootstrapRead && snapshot == nil
        guard isAdministrationRead || isBootstrapRead else { return false }
        return failureDetails.value == .unavailable || failureDetails.value == .invalidResponse
    }

    var administrationConflict: AdministrationConflict? {
        guard session != nil, !isBusy, !hasPendingCommand,
              case .administrationConflict(let conflict)? = failureDetails?.source else { return nil }
        return conflict
    }

    var canReloadAdministrationAfterFailure: Bool {
        canRetryAdministrationRead || administrationConflict != nil || canRefreshAuthorizedSpacingReadback
    }

    var canRefreshAuthorizedSpacingReadback: Bool {
        failureDetails?.source == .authorizedSpacingReadback && session != nil && !isBusy && !hasPendingCommand
    }

    func leaveAdministration() {
        administrationVisit &+= 1
        if failureDetails?.source == .authorizedSpacingReadback {
            failureDetails = nil
        }
    }

    private func bootstrapAdministration(
        retainingAcknowledgment: Bool,
        while isCurrent: @MainActor () -> Bool
    ) async {
        let owner = generation
        let isRecoveringAdministration = canReloadAdministrationAfterFailure
        await refresh()
        guard generation == owner, isRecoveringAdministration, !Task.isCancelled, isCurrent(), canRetryOverviewRead,
              let failureDetails, failureDetails.source == .overviewRead else { return }
        let source: FailureSource = retainingAcknowledgment ? .authorizedSpacingReadback : .administrationBootstrapRead
        self.failureDetails = (failureDetails.value, source)
    }

    private func recordAdministrationReadFailure(_ error: any Error, ownsVisit: Bool, source: FailureSource) {
        guard ownsVisit || (error as? ShiftCoverageFailure)?.endsSession == true else { return }
        let isRecoverable = ownsVisit && Self.isRecoverableAdministrationReadFailure(error)
        record(error, source: isRecoverable ? source : nil)
    }

    private func administrationFailureSource(
        _ error: any Error,
        command: ShiftCoverageAdministrationCommand,
        canShowAcknowledgment: Bool
    ) -> FailureSource? {
        if pendingAdministrationCommand == nil {
            guard canShowAcknowledgment, case .spacing = command.intent,
                  Self.isRecoverableAdministrationReadFailure(error) else { return nil }
            return .authorizedSpacingReadback
        }
        guard case .rejected(409, let code) = error as? ShiftCoverageFailure else { return nil }
        return switch command.intent {
        case .membership(_, _, nil)
            where ["membership_revision_conflict", "administration_context_changed"].contains(code):
            .administrationConflict(.membership)
        case .spacing where code == "coverage_administration_context_changed":
            .administrationConflict(.spacingProposal)
        default:
            nil
        }
    }

    private static func isRecoverableAdministrationReadFailure(_ error: any Error) -> Bool {
        guard !Task.isCancelled, !(error is CancellationError), !(error is ShiftCoverageReadAccessDenied),
              (error as? URLError)?.code != .cancelled else { return false }
        let failure = error as? ShiftCoverageFailure ?? .unavailable
        return failure == .unavailable || failure == .invalidResponse
    }
}

private extension ShiftCoverageFailure {
    var endsSession: Bool {
        switch self {
        case .sessionChanged, .detailAccessRevoked: true
        case .rejected(let status, _): [401, 403].contains(status)
        default: false
        }
    }
}
