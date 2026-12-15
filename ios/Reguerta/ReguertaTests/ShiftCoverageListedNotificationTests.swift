import Foundation
import Testing

@testable import Reguerta

@MainActor
struct ShiftCoverageListedNotificationTests {
    private let eventId = "coverage-fixture-event"

    @Test(arguments: [
        ShiftCoverageFailure.unavailable,
        .invalidResponse,
        .rejected(status: 409, code: "coverage_notification_unavailable")
    ])
    func listedNoticeKeepsOverviewAndReopensWithoutRefreshing(_ failure: ShiftCoverageFailure) async throws {
        let (harness, route) = try await preparedRoute()
        let overview = try #require(route.coverage.snapshot)
        harness.transport.notificationError = failure
        harness.transport.whileRequestPending = {
            #expect(route.coverage.snapshot == overview)
            #expect(route.coverage.isBusy)
            #expect(route.visibleReadFailureDialog == nil)
            #expect(route.casePath.isEmpty)
            let requests = harness.transport.requests
            await route.openListedNotification(eventId)
            #expect(harness.transport.requests == requests)
        }

        await route.openListedNotification(eventId)
        let dialog = try #require(route.visibleReadFailureDialog)
        #expect(dialog.kind == .noticeOpen)
        #expect(route.coverage.snapshot == overview)
        #expect(route.coverage.failure == nil)
        #expect(!route.coverage.isBusy)

        await route.refresh()
        route.present(.open)
        #expect(route.draft == nil)
        route.dismissReadFailure(id: UUID())
        #expect(route.visibleReadFailureDialog?.id == dialog.id)
        route.dismissReadFailure(id: dialog.id)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(harness.transport.requests == 2)

        harness.transport.notificationError = nil
        await route.openListedNotification(eventId)
        #expect(route.casePath == ["case-a"])
        #expect(route.coverage.snapshot?.notification?.eventId == eventId)
        #expect(harness.transport.requests == 3)
        #expect(harness.transport.commands.isEmpty)
    }

    @Test(arguments: [
        ShiftCoverageFailure.sessionChanged,
        .rejected(status: 401, code: "session_expired"),
        .rejected(status: 403, code: "coverage_actor_forbidden")
    ])
    func listedNoticeLosingAccessClearsOverviewWithoutARecoverableDialog(_ failure: ShiftCoverageFailure) async throws {
        let (harness, route) = try await preparedRoute()
        harness.transport.notificationError = failure

        await route.openListedNotification(eventId)
        #expect(!route.hasCurrentSession)
        #expect(route.coverage.snapshot == nil)
        #expect(route.coverage.failure == failure)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(route.casePath.isEmpty)
    }

    @Test(arguments: [false, true])
    func listedNoticeCannotOpenOrShowFailureAfterLeavingItsVisit(_ fails: Bool) async throws {
        let (harness, route) = try await preparedRoute()
        let overview = try #require(route.coverage.snapshot)
        harness.transport.notificationError = fails ? ShiftCoverageFailure.unavailable : nil
        harness.transport.whileRequestPending = { route.leaveRoute() }

        await route.openListedNotification(eventId)
        #expect(route.casePath.isEmpty)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(route.coverage.snapshot == overview)
        #expect(!route.coverage.isBusy)
        #expect(harness.transport.requests == 2)
    }

    @Test func aCancelledListedReadDoesNotShowADialog() async throws {
        let (harness, route) = try await preparedRoute()
        let overview = try #require(route.coverage.snapshot)
        harness.transport.notificationError = CancellationError()

        await route.openListedNotification(eventId)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(route.coverage.failure == nil)
        #expect(route.coverage.snapshot == overview)
        #expect(!route.coverage.isBusy)
    }

    @Test func aLocalOnlyDenialKeepsItsExistingFeedback() async throws {
        let (harness, route) = try await preparedRoute()
        harness.transport.notificationError = ShiftCoverageFailure.localOnly

        await route.openListedNotification(eventId)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(route.coverage.snapshot == nil)
        #expect(route.coverage.failure == .localOnly)
    }

    @Test(arguments: [false, true])
    func explicitDenialClearsTheListedOverviewWithoutChangingPushFeedback(_ fromList: Bool) async throws {
        let harness = try LiveCoverageHarness(environment: .develop)
        harness.transport.includesOverviewNotice = true
        await harness.route.prepareRoute()
        let route = try #require(harness.route)
        let eventId = LiveCoverageTransport.eventID
        #expect(route.coverage.snapshot?.notifications?.first?.eventId == eventId)
        harness.transport.enabled = false

        if fromList {
            await route.openListedNotification(eventId)
        } else {
            route.acceptPush(ShiftNotificationPushReference(eventID: eventId))
            await route.openPendingPush()
        }
        #expect(route.coverage.snapshot == nil)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(route.coverage.failure == (fromList ? .sessionChanged : .unavailable))
        #expect(harness.transport.actions == ["access", "access", "overview", "access"])
        #expect(harness.transport.commandBodies.isEmpty)
    }

    @Test func aPendingPushWaitsUntilTheListFailureIsDismissed() async throws {
        let (harness, route) = try await preparedRoute()
        harness.transport.notificationError = ShiftCoverageFailure.unavailable
        await route.openListedNotification(eventId)
        let failureID = try #require(route.visibleReadFailureDialog?.id)

        let pushId = "coverage-" + String(repeating: "aa", count: 32)
        route.acceptPush(ShiftNotificationPushReference(eventID: pushId))
        #expect(route.readyPushEventID == nil)
        await route.openPendingPush()
        #expect(harness.transport.requests == 2)
        #expect(route.pendingPushEventID == pushId)

        route.dismissReadFailure(id: failureID)
        #expect(route.readyPushEventID == pushId)
        #expect(harness.transport.requests == 2)
    }

    @Test func aNewCoverageVisitLoadsOverviewAfterLeavingAnOpenNotice() async throws {
        let (harness, route) = try await preparedRoute()
        await route.openListedNotification(eventId)
        #expect(route.coverage.snapshot?.notification?.eventId == eventId)
        #expect(route.casePath == ["case-a"])
        route.leaveRoute()

        await route.prepareRoute()
        await route.prepareRoute()

        #expect(route.casePath.isEmpty)
        #expect(route.coverage.snapshot?.notification == nil)
        #expect(route.coverage.snapshot?.notifications?.first?.eventId == eventId)
        #expect(harness.transport.requests == 3)
    }

    @Test func preparingCoverageWhileAPushIsOpeningDoesNotSupersedeTheDetail() async throws {
        let (harness, route) = try await preparedRoute()
        harness.transport.whileRequestPending = {
            harness.transport.whileRequestPending = nil
            await route.prepareRoute()
        }

        await route.openNotification(eventId)

        #expect(route.casePath == ["case-a"])
        #expect(route.coverage.snapshot?.notification?.eventId == eventId)
        #expect(harness.transport.requests == 2)
    }

    @Test func refreshFailureKeepsTheOfferReadOnlyUntilThatNoticeIsReadAgain() async throws {
        let (harness, route) = try await preparedRoute()
        let confirmed = harness.transport.notification
        harness.transport.notification = confirmed.replacingOccurrences(of: "\"accepted\"", with: "\"offered\"")
            .replacingOccurrences(of: "\"revision\": 3", with: "\"revision\": 2")
        await route.openListedNotification(eventId)
        let offer = try #require(route.coverage.caseItem("case-a"))
        #expect(route.coverage.actions(for: offer) == [.accept, .decline])

        harness.transport.notificationError = URLError(.notConnectedToInternet)
        harness.transport.whileRequestPending = {
            #expect(route.coverage.caseItem("case-a") == offer)
            #expect(route.coverage.actions(for: offer, showDisabled: true) == [.accept, .decline])
            #expect(route.coverage.actions(for: offer).isEmpty)
            #expect(!route.canRefresh)
        }
        await route.refresh()
        let failure = try #require(route.visibleReadFailureDialog)
        #expect(failure.kind == .detailRefresh)
        #expect(route.coverage.caseItem("case-a") == offer)
        #expect(!route.canRefresh)

        route.dismissReadFailure(id: failure.id)
        #expect(route.canRefresh)
        #expect(route.coverage.actions(for: offer, showDisabled: true) == [.accept, .decline])
        route.present(.accept, item: offer)
        #expect(route.draft == nil)
        await route.coverage.submit(harness.command)
        #expect(harness.transport.commands.isEmpty)

        harness.transport.whileRequestPending = nil
        harness.transport.notificationError = nil
        harness.transport.notification = confirmed
        await route.refresh()
        #expect(route.casePath == ["case-a"])
        #expect(route.coverage.snapshot?.notification?.eventId == eventId)
        #expect(route.coverage.caseItem("case-a")?.status == .accepted)
        #expect(route.coverage.caseItem("case-a")?.revision == 3)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(harness.transport.commands.isEmpty)
        #expect(harness.transport.requests == 4)
    }

    @Test(arguments: [false, true], [false, true])
    func deniedRefreshClearsEitherDetailWithoutTheRetryDialog(_ fromNotice: Bool, _ afterAdmission: Bool) async throws {
        let harness = try LiveCoverageHarness(environment: .develop)
        harness.transport.includesOverviewNotice = true
        let route = try #require(harness.route)
        await route.prepareRoute()
        if fromNotice {
            await route.openListedNotification(LiveCoverageTransport.eventID)
        } else {
            route.casePath = ["case-a"]
        }
        #expect(route.coverage.caseItem("case-a") != nil)
        harness.transport.enabled = afterAdmission
        harness.transport.removesReadAccessAfterAdmission = afterAdmission

        await route.refresh()
        #expect(!route.hasCurrentSession)
        #expect(route.coverage.snapshot == nil)
        #expect(route.coverage.failure == .detailAccessRevoked)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(!route.canRefresh)
        let initialReads = ["access", "access", "overview"]
        let noticeReads = fromNotice ? ["access", "notification"] : []
        let deniedRead = afterAdmission ? ["access", fromNotice ? "notification" : "overview"] : ["access"]
        #expect(harness.transport.actions == initialReads + noticeReads + deniedRead)
        #expect(harness.transport.commandBodies.isEmpty)
    }

    @Test(arguments: [
        ShiftCoverageFailure.sessionChanged,
        .rejected(status: 401, code: "session_expired"),
        .rejected(status: 403, code: "coverage_actor_forbidden")
    ])
    func otherDetailAuthorizationFailuresKeepTheSessionFeedback(_ failure: ShiftCoverageFailure) async throws {
        let (harness, route) = try await preparedRoute()
        await route.openListedNotification(eventId)
        #expect(route.coverage.caseItem("case-a") != nil)
        harness.transport.notificationError = failure

        await route.refresh()
        #expect(!route.hasCurrentSession)
        #expect(route.coverage.snapshot == nil)
        #expect(route.coverage.failure == failure)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(!route.canRefresh)
        #expect(harness.transport.requests == 3)
        #expect(harness.transport.commands.isEmpty)
    }

    @Test(arguments: [false, true])
    func anObsoleteDetailRefreshCannotShowAnErrorOrChangeTheReopenedCase(_ fails: Bool) async throws {
        let (harness, route) = try await preparedRoute()
        await route.openListedNotification(eventId)
        let original = try #require(route.coverage.snapshot)
        harness.transport.notification = harness.transport.notification.replacingOccurrences(
            of: "\"revision\": 3", with: "\"revision\": 4"
        )
        harness.transport.notificationError = fails ? ShiftCoverageFailure.unavailable : nil
        harness.transport.whileRequestPending = {
            route.casePath = []
            route.casePath = ["case-a"]
        }

        await route.refresh()
        #expect(route.coverage.snapshot == original)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(!route.coverage.isDetailActionBlocked(for: "case-a"))
        #expect(route.canRefresh)
    }

    @Test func aNoticeThatIsNoLongerAvailableClearsItsCachedDetail() async throws {
        let (harness, route) = try await preparedRoute()
        await route.openListedNotification(eventId)
        #expect(route.coverage.caseItem("case-a") != nil)
        let failure = ShiftCoverageFailure.rejected(status: 409, code: "coverage_notification_unavailable")
        harness.transport.notificationError = failure

        await route.refresh()
        #expect(route.coverage.snapshot == nil)
        #expect(route.coverage.failure == failure)
        #expect(route.visibleReadFailureDialog == nil)
        #expect(harness.transport.commands.isEmpty)
    }

    private func preparedRoute() async throws -> (CoverageClientHarness, CoverageRouteViewModel) {
        let harness = try CoverageClientHarness()
        let notifications = """
        "notifications": [{"eventId":"\(eventId)","sentAtMillis":1799999000000}], "cases":
        """
        harness.transport.overview = harness.transport.overview.replacingOccurrences(
            of: "\"cases\":",
            with: notifications
        )
        let route = CoverageRouteViewModel(repository: harness.repository)
        route.bind(harness.current)
        await route.coverage.refresh()
        let entries = try #require(route.coverage.snapshot?.notifications)
        #expect(entries.map(\.eventId) == [eventId])
        return (harness, route)
    }
}
