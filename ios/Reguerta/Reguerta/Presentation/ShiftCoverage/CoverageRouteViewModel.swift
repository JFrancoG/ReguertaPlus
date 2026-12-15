import Foundation
import Observation

/// Shared presentation state for authenticated coverage and the isolated rehearsal. Credential handling
/// belongs to the rehearsal wrapper; normal access is admitted only for the application's current session.
@MainActor
@Observable
final class CoverageRouteViewModel {
    enum ReadFailureKind {
        case noticeOpen
        case detailRefresh
    }

    struct ReadFailureDialog: Identifiable {
        let id = UUID()
        let kind: ReadFailureKind
    }

    let coverage: ShiftCoverageViewModel
    var casePath: [String] = [] {
        didSet {
            guard casePath != oldValue else { return }
            caseVisitRevision &+= 1
            readFailureDialog = nil
        }
    }
    var draft: CoverageCommandDraft?
    var showsAdministration = false {
        didSet {
            if oldValue && !showsAdministration {
                coverage.leaveAdministration()
            }
        }
    }
    var administrationDraft: CoverageAdministrationDraft?
    private(set) var pendingPushEventID: String?
    private(set) var isResolvingAccess = false
    private(set) var access: ShiftCoverageAccess?
    private var readFailureDialog: ReadFailureDialog?
    @ObservationIgnored private let repository: any ShiftCoverageRepository
    @ObservationIgnored private let sessionProvider: (@MainActor () -> ShiftCoverageSession?)?
    @ObservationIgnored private var authorization: ShiftCoverageSession?
    @ObservationIgnored private var accessGeneration: UInt64 = 0
    @ObservationIgnored private var routeRevision: UInt64 = 0
    @ObservationIgnored private var caseVisitRevision: UInt64 = 0
    @ObservationIgnored private var preparedRouteRevision: UInt64?
    @ObservationIgnored private var draftSession: ShiftCoverageSession?
    @ObservationIgnored private var administrationDraftSession: ShiftCoverageSession?

    init(
        repository: any ShiftCoverageRepository,
        sessionProvider: (@MainActor () -> ShiftCoverageSession?)? = nil
    ) {
        self.repository = repository
        self.sessionProvider = sessionProvider
        coverage = ShiftCoverageViewModel(repository: repository)
    }

    var hasCurrentSession: Bool {
        guard let session = coverage.session else { return false }
        guard let sessionProvider else { return true }
        return sessionProvider() == session && access?.enabled == true
    }

    var isEnabled: Bool { hasCurrentSession }

    var hasResolvedCurrentAccess: Bool {
        access != nil && authorization != nil && sessionProvider?() == authorization
    }

    /// Clears old presentation synchronously, before any replacement authorization request suspends.
    func synchronizeSession() {
        guard let sessionProvider else { return }
        let latest = sessionProvider()
        guard latest != authorization else { return }
        accessGeneration &+= 1
        preparedRouteRevision = nil
        authorization = latest
        access = nil
        isResolvingAccess = false
        pendingPushEventID = nil
        bind(nil)
    }

    func bind(_ session: ShiftCoverageSession?) {
        guard coverage.session != session else { return }
        coverage.bind(session)
        readFailureDialog = nil
        casePath = []
        draft = nil
        draftSession = nil
        clearAdministrationPresentation()
    }

    func clear() {
        pendingPushEventID = nil
        coverage.bind(nil)
        leaveRoute()
    }

    func refreshAccess() async {
        guard sessionProvider != nil else { return }
        synchronizeSession()
        guard let authorization, !isResolvingAccess,
              !coverage.isBusy, !coverage.hasPendingCommand else { return }
        let owner = accessGeneration
        isResolvingAccess = true
        do {
            let result = try await repository.resolveAccess(session: authorization)
            guard owner == accessGeneration, sessionProvider?() == authorization else { return }
            try Task.checkCancellation()
            if access?.policyRevision != result.policyRevision {
                bind(nil)
            }
            access = result
            bind(result.enabled ? authorization : nil)
        } catch {
            guard owner == accessGeneration else { return }
            access = nil
            bind(nil)
        }
        guard owner == accessGeneration else { return }
        isResolvingAccess = false
    }

    /// SwiftUI can restart the entry task after a detail pops. The visit still owns its original overview load.
    func prepareRoute() async {
        guard !Task.isCancelled else { return }
        synchronizeSession()
        let revision = routeRevision
        let accessOwner = accessGeneration
        guard preparedRouteRevision != revision else { return }
        preparedRouteRevision = revision
        defer {
            if Task.isCancelled, routeRevision == revision, accessGeneration == accessOwner {
                preparedRouteRevision = nil
            }
        }
        await refreshAccess()
        guard !Task.isCancelled, routeRevision == revision, accessGeneration == accessOwner,
              hasCurrentSession, casePath.isEmpty, !coverage.isBusy, readyPushEventID == nil else { return }
        await coverage.refreshOverview()
    }

    var canRefresh: Bool {
        hasCurrentSession && !isResolvingAccess && !coverage.isBusy && readFailureDialog == nil
    }

    var refreshHeaderAction: ReguertaHeaderAction {
        ReguertaHeaderAction(
            systemImageName: "arrow.clockwise",
            accessibilityLabel: .localized("coverage.refresh"),
            accessibilityIdentifier: "coverage.refresh",
            isEnabled: canRefresh
        ) { [weak self] in
            Task { await self?.refresh() }
        }
    }

    func refresh() async {
        guard canRefresh else { return }
        guard let caseID = casePath.last, !showsAdministration, !coverage.hasPendingCommand,
              coverage.caseItem(caseID) != nil else {
            await coverage.refresh()
            return
        }
        guard draft == nil, administrationDraft == nil else { return }
        let session = coverage.session
        let visit = caseVisitRevision
        let isCurrent: @MainActor () -> Bool = {
            self.caseVisitRevision == visit && self.coverage.session == session && self.hasCurrentSession
                && !self.showsAdministration && self.draft == nil && self.administrationDraft == nil
        }
        if case .failed = await coverage.refreshVisibleDetail(caseID: caseID, isCurrent: isCurrent), isCurrent() {
            readFailureDialog = ReadFailureDialog(kind: .detailRefresh)
        }
    }

    func retryOverviewRead() async {
        guard casePath.isEmpty, !showsAdministration, canRefresh, coverage.canRetryOverviewRead else { return }
        await coverage.refreshOverview()
    }

    /// A push grants no access. Defer its authenticated read until login and command reconciliation finish.
    func acceptPush(_ reference: ShiftNotificationPushReference) {
        guard reference.isCoverage else { return }
        pendingPushEventID = reference.eventID
    }

    var readyPushEventID: String? {
        guard hasCurrentSession, !coverage.isBusy,
              !coverage.hasPendingCommand, draft == nil, administrationDraft == nil, readFailureDialog == nil,
              !showsAdministration else { return nil }
        return pendingPushEventID
    }

    func openPendingPush() async {
        guard let eventID = readyPushEventID else { return }
        pendingPushEventID = nil
        await openNotification(eventID)
    }

    func openNotification(_ eventId: String) async {
        guard draft == nil, administrationDraft == nil,
              !showsAdministration, readFailureDialog == nil else { return }
        if let caseId = await coverage.openNotification(eventId) {
            casePath = [caseId]
        }
    }

    var visibleReadFailureDialog: ReadFailureDialog? {
        hasCurrentSession ? readFailureDialog : nil
    }

    func openListedNotification(_ eventId: String) async {
        let session = coverage.session
        let revision = routeRevision
        let isCurrent: @MainActor () -> Bool = {
            self.routeRevision == revision && self.coverage.session == session && self.hasCurrentSession
                && self.casePath.isEmpty && self.draft == nil && self.administrationDraft == nil
                && !self.showsAdministration && self.readFailureDialog == nil
        }
        let outcome = await coverage.openListedNotification(eventId, isCurrent: isCurrent)
        guard isCurrent() else { return }
        switch outcome {
        case .loaded(.some(let caseId)):
            casePath = [caseId]
        case .failed:
            readFailureDialog = ReadFailureDialog(kind: .noticeOpen)
        case .loaded(nil), .ignored:
            break
        }
    }

    func dismissReadFailure(id: UUID) {
        guard visibleReadFailureDialog?.id == id else { return }
        readFailureDialog = nil
    }

    func reloadOverviewAfterNavigation() async {
        if let draft, draft.action.confirmationDialogNoteKey != nil, draft.item?.caseId != casePath.last {
            self.draft = nil
            draftSession = nil
        }
        guard casePath.isEmpty, coverage.session != nil else { return }
        await coverage.refreshOverview()
    }

    var canOpen: Bool {
        hasCurrentSession && !coverage.isBusy && !coverage.hasPendingCommand && readFailureDialog == nil &&
            coverage.snapshot?.availableShifts?.contains(where: \.writable) == true
    }

    func present(_ action: ShiftCoverageCommand.Action, item: ShiftCoverageSnapshot.Case? = nil) {
        guard hasCurrentSession, let snapshot = coverage.snapshot, !coverage.isBusy, !coverage.hasPendingCommand,
              administrationDraft == nil, readFailureDialog == nil else { return }
        if let item, coverage.isDetailActionBlocked(for: item.caseId) {
            return
        }
        draftSession = coverage.session
        draft = CoverageCommandDraft(
            action: action,
            item: item,
            snapshot: snapshot,
            nowMillis: coverage.nowMillis
        )
    }

    var confirmationDraft: CoverageCommandDraft? {
        guard let draft, draft.action.confirmationDialogNoteKey != nil, let item = draft.item,
              item.caseId == casePath.last,
              hasCurrentSession, draftSession == coverage.session else { return nil }
        return draft
    }

    var canConfirmDraft: Bool {
        guard hasCurrentSession, let draft, let command = draft.command, let snapshot = coverage.snapshot,
              draftSession == coverage.session, !coverage.isBusy, !coverage.hasPendingCommand else { return false }
        if let expires = command.expiresAtMillis, expires <= coverage.nowMillis {
            return false
        }
        if command.action == .open {
            return snapshot.availableShifts?.contains {
                $0.shiftId == command.shiftId && $0.shiftRevision == command.expectedShiftRevision &&
                    $0.writable && $0.scheduledAtMillis > coverage.nowMillis
            } == true
        }
        guard let item = coverage.caseItem(command.caseId), item.revision == command.expectedRevision,
              item.shiftRevision == command.expectedShiftRevision else { return false }
        return coverage.actions(for: item).contains(command.action)
    }

    func confirmDraft() async {
        guard canConfirmDraft, let draft, let command = draft.command else { return }
        self.draft = nil
        await coverage.submit(command)
    }

    var canAdminister: Bool {
        hasCurrentSession && coverage.snapshot?.isAdmin == true &&
            !coverage.isBusy && !coverage.hasPendingCommand && draft == nil && readFailureDialog == nil
    }

    func leaveRoute() {
        routeRevision &+= 1
        readFailureDialog = nil
        casePath = []
        draft = nil
        draftSession = nil
        clearAdministrationPresentation()
    }

    func openAdministration() {
        guard canAdminister else { return }
        showsAdministration = true
    }

    func presentAdministration(_ subject: CoverageAdministrationDraft.Subject) {
        guard canAdminister, administrationDraft == nil, let snapshot = coverage.administration,
              let environment = SessionEnvironment(rawValue: snapshot.environment) else { return }
        let candidate = CoverageAdministrationDraft(
            subject: subject, environment: environment, expectedPolicyRevision: snapshot.policyRevision
        )
        guard candidate.isCurrent(in: snapshot, nowMillis: coverage.nowMillis) else { return }
        administrationDraftSession = coverage.session
        administrationDraft = candidate
    }

    var canConfirmAdministration: Bool {
        guard let administrationDraft, administrationDraft.command != nil, canAdminister,
              administrationDraftSession == coverage.session,
              let snapshot = coverage.administration else { return false }
        return administrationDraft.isCurrent(in: snapshot, nowMillis: coverage.nowMillis)
    }

    func confirmAdministration() async {
        guard canConfirmAdministration, let command = administrationDraft?.command else { return }
        administrationDraft = nil
        await coverage.submitAdministration(command)
    }

    func clearAdministrationPresentation() {
        administrationDraft = nil
        administrationDraftSession = nil
        showsAdministration = false
    }
}

extension CoverageRouteViewModel {
    func reloadAdministrationAfterFailure() async {
        guard showsAdministration, hasCurrentSession, coverage.canReloadAdministrationAfterFailure else { return }
        let visit = routeRevision
        let session = coverage.session
        await coverage.refreshAdministration {
            self.routeRevision == visit && self.showsAdministration && self.coverage.session == session
                && self.hasCurrentSession
        }
    }
}
