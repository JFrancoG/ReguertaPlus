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
        case accessDenied
        case ignored
    }

    private struct RetainedRead {
        let detailCaseID: String
        let isCurrent: @MainActor () -> Bool
    }

    private(set) var session: ShiftCoverageSession?
    private(set) var snapshot: ShiftCoverageSnapshot?
    private(set) var pendingCommand: ShiftCoverageCommand?
    private(set) var administration: ShiftCoverageAdministrationSnapshot?
    private(set) var pendingAdministrationCommand: ShiftCoverageAdministrationCommand?
    private(set) var failure: ShiftCoverageFailure?
    private(set) var acceptanceRejectedBySession = false
    private(set) var isBusy = false
    private var refreshingDetailCaseID: String?
    private var staleDetailCaseID: String?
    @ObservationIgnored private let repository: any ShiftCoverageRepository
    @ObservationIgnored private var receivedAt = ContinuousClock.now
    @ObservationIgnored private var detailEventId: String?
    @ObservationIgnored private var overviewRequested = false
    @ObservationIgnored private var generation: UInt64 = 0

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
        failure = nil
        acceptanceRejectedBySession = false
        isBusy = false
        refreshingDetailCaseID = nil
        staleDetailCaseID = nil
    }

    var nowMillis: Int64 {
        guard let snapshot else { return 0 }
        let elapsed = receivedAt.duration(to: .now).components
        return snapshot.serverTimeMillis + elapsed.seconds * 1000 + elapsed.attoseconds / 1_000_000_000_000_000
    }

    var hasPendingCommand: Bool { pendingCommand != nil || pendingAdministrationCommand != nil }

    func refreshAdministration() async {
        guard session != nil, !isBusy else { return }
        if snapshot == nil {
            await refresh()
        }
        guard let session, !isBusy, snapshot?.isAdmin == true else { return }
        let owner = generation
        isBusy = true
        administration = nil
        failure = nil
        do {
            let result = try await repository.readAdministration(session: session)
            guard generation == owner else { return }
            try Task.checkCancellation()
            administration = result
        } catch {
            guard generation == owner else { return }
            record(error)
        }
        guard generation == owner else { return }
        isBusy = false
        if overviewRequested {
            await refreshOverview()
        }
    }

    func refresh() async {
        _ = await load(notificationEventId: detailEventId)
    }

    /// Re-read the visible case from its original source. Cached actions are read-only until success.
    func refreshVisibleDetail(
        caseID: String,
        isCurrent: @escaping @MainActor () -> Bool
    ) async -> ReadOutcome {
        guard !hasPendingCommand, caseItem(caseID) != nil, isCurrent() else { return .ignored }
        let retainedRead = RetainedRead(detailCaseID: caseID, isCurrent: isCurrent)
        return await load(notificationEventId: detailEventId, retaining: retainedRead)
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

    private func load(notificationEventId: String?, retaining retainedRead: RetainedRead? = nil) async -> ReadOutcome {
        guard let session, !isBusy else { return .ignored }
        let owner = generation
        isBusy = true
        refreshingDetailCaseID = retainedRead?.detailCaseID
        if retainedRead == nil {
            snapshot = nil
            staleDetailCaseID = nil
        }
        administration = nil
        failure = nil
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
            outcome = finishLoadFailure(error, retaining: retainedRead)
        }
        guard generation == owner else { return .ignored }
        refreshingDetailCaseID = nil
        isBusy = false
        if overviewRequested {
            await refreshOverview()
            return .ignored
        }
        return outcome
    }

    private func finishLoadFailure(_ error: any Error, retaining retainedRead: RetainedRead?) -> ReadOutcome {
        let failure = error as? ShiftCoverageFailure ?? .unavailable
        let accessDenied = error is ShiftCoverageReadAccessDenied ||
            failure == .rejected(status: 409, code: "coverage_unavailable")
        guard let retainedRead, !accessDenied, failure == .unavailable || failure == .invalidResponse else {
            snapshot = nil
            staleDetailCaseID = nil
            record(error)
            return accessDenied ? .accessDenied : .ignored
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
        pendingAdministrationCommand = command
        await executePendingAdministration(session: session)
    }

    private func executePendingAdministration(session: ShiftCoverageSession) async {
        guard let command = pendingAdministrationCommand else { return }
        let owner = generation
        isBusy = true
        snapshot = nil
        administration = nil
        failure = nil
        do {
            try await repository.executeAdministration(command, session: session)
            guard generation == owner else { return }
            // Acknowledgment ends replay even if either subsequent read is unavailable.
            pendingAdministrationCommand = nil
            try Task.checkCancellation()
            let overview = try await repository.read(caseId: nil, session: session)
            guard generation == owner else { return }
            let result = try await repository.readAdministration(session: session)
            guard generation == owner else { return }
            try Task.checkCancellation()
            receivedAt = .now
            snapshot = overview
            administration = result
        } catch {
            guard generation == owner else { return }
            if case .rejected(let status, _) = error as? ShiftCoverageFailure,
               [400, 401, 403, 409].contains(status) {
                pendingAdministrationCommand = nil
            }
            record(error)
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
        failure = nil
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

    private func record(_ error: any Error, initialAcceptance: Bool = false) {
        failure = (error as? ShiftCoverageFailure) ?? .unavailable
        if failure == .sessionChanged {
            bind(nil)
            failure = .sessionChanged
        } else if case .rejected(let status, _) = failure, [401, 403].contains(status) {
            let rejection = failure
            bind(nil)
            failure = rejection
            acceptanceRejectedBySession = initialAcceptance
        }
    }
}
