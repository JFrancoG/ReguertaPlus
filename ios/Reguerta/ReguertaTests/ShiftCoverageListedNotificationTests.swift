import Foundation
import Testing

@testable import Reguerta

@MainActor
struct ShiftCoverageDetailRefreshTests {
    private let eventId = "coverage-fixture-event"

    @Test func refreshFailureKeepsTheOfferReadOnlyUntilThatNoticeIsReadAgain() async throws {
        let (harness, route) = try await preparedRoute()
        let confirmed = harness.transport.notification
        harness.transport.notification = confirmed.replacingOccurrences(of: "\"accepted\"", with: "\"offered\"")
            .replacingOccurrences(of: "\"revision\": 3", with: "\"revision\": 2")
        await route.openNotification(eventId)
        let offer = try #require(route.coverage.caseItem("case-a"))
        #expect(route.coverage.actions(for: offer) == [.accept, .decline])

        harness.transport.notificationError = URLError(.notConnectedToInternet)
        harness.transport.whileRequestPending = {
            #expect(route.coverage.caseItem("case-a") == offer)
            #expect(route.coverage.actions(for: offer, showDisabled: true) == [.accept, .decline])
            #expect(route.coverage.actions(for: offer).isEmpty)
            #expect(!route.canRefreshDetail)
        }
        await route.refreshDetail("case-a")
        let failure = try #require(route.visibleDetailRefreshFailure)
        #expect(route.coverage.caseItem("case-a") == offer)
        #expect(!route.canRefreshDetail)

        route.dismissDetailRefreshFailure(id: failure.id)
        #expect(route.canRefreshDetail)
        #expect(route.coverage.actions(for: offer, showDisabled: true) == [.accept, .decline])
        route.present(.accept, item: offer)
        #expect(route.draft == nil)
        await route.coverage.submit(harness.command)
        #expect(harness.transport.commands.isEmpty)

        harness.transport.whileRequestPending = nil
        harness.transport.notificationError = nil
        harness.transport.notification = confirmed
        await route.refreshDetail("case-a")
        #expect(route.casePath == ["case-a"])
        #expect(route.coverage.snapshot?.notification?.eventId == eventId)
        #expect(route.coverage.caseItem("case-a")?.status == .accepted)
        #expect(route.coverage.caseItem("case-a")?.revision == 3)
        #expect(route.visibleDetailRefreshFailure == nil)
        #expect(harness.transport.commands.isEmpty)
        #expect(harness.transport.requests == 4)
    }

    @Test(arguments: [false, true], [false, true])
    func deniedRefreshClearsEitherDetailWithoutTheRetryDialog(_ fromNotice: Bool, _ afterAdmission: Bool) async throws {
        let harness = try LiveCoverageHarness(environment: .develop)
        let route = try #require(harness.route)
        await route.prepareRoute()
        if fromNotice {
            await route.openNotification(LiveCoverageTransport.eventID)
        } else {
            route.casePath = ["case-a"]
        }
        #expect(route.coverage.caseItem("case-a") != nil)
        harness.transport.enabled = afterAdmission
        harness.transport.deniesSnapshotRead = afterAdmission

        await route.refreshDetail("case-a")
        #expect(route.coverage.snapshot == nil)
        #expect(route.coverage.failure == .unavailable)
        #expect(route.visibleDetailRefreshFailure == nil)
        #expect(!route.canRefreshDetail)
        await route.refreshDetail("case-a")
        let initialReads = ["access", "access", "overview"]
        let noticeReads = fromNotice ? ["access", "notification"] : []
        let deniedRead = afterAdmission ? ["access", fromNotice ? "notification" : "overview"] : ["access"]
        #expect(harness.transport.actions == initialReads + noticeReads + deniedRead)
        #expect(harness.transport.commandBodies.isEmpty)

        harness.transport.enabled = true
        harness.transport.deniesSnapshotRead = false
        route.casePath = []
        await route.reloadOverviewAfterNavigation()
        route.casePath = ["case-a"]
        #expect(route.canRefreshDetail)
        await route.refreshDetail("case-a")
        #expect(route.coverage.caseItem("case-a") != nil)
        #expect(harness.transport.actions == initialReads + noticeReads + deniedRead + [
            "access", "overview", "access", "overview"
        ])
        #expect(harness.transport.commandBodies.isEmpty)
    }

    @Test(arguments: [false, true])
    func anObsoleteDetailRefreshCannotShowAnErrorOrChangeTheReopenedCase(_ fails: Bool) async throws {
        let (harness, route) = try await preparedRoute()
        await route.openNotification(eventId)
        let original = try #require(route.coverage.snapshot)
        harness.transport.notification = harness.transport.notification.replacingOccurrences(
            of: "\"revision\": 3", with: "\"revision\": 4"
        )
        harness.transport.notificationError = fails ? ShiftCoverageFailure.unavailable : nil
        harness.transport.whileRequestPending = {
            route.casePath = []
            route.casePath = ["case-a"]
        }

        await route.refreshDetail("case-a")
        #expect(route.coverage.snapshot == original)
        #expect(route.visibleDetailRefreshFailure == nil)
        #expect(!route.coverage.isDetailActionBlocked(for: "case-a"))
        #expect(route.canRefreshDetail)
    }

    @Test func aNoticeThatIsNoLongerAvailableClearsItsCachedDetail() async throws {
        let (harness, route) = try await preparedRoute()
        await route.openNotification(eventId)
        #expect(route.coverage.caseItem("case-a") != nil)
        let failure = ShiftCoverageFailure.rejected(status: 409, code: "coverage_notification_unavailable")
        harness.transport.notificationError = failure

        await route.refreshDetail("case-a")
        #expect(route.coverage.snapshot == nil)
        #expect(route.coverage.failure == failure)
        #expect(route.visibleDetailRefreshFailure == nil)
        #expect(harness.transport.commands.isEmpty)
    }

    private func preparedRoute() async throws -> (CoverageClientHarness, CoverageRouteViewModel) {
        let harness = try CoverageClientHarness()
        let route = CoverageRouteViewModel(repository: harness.repository)
        route.bind(harness.current)
        await route.coverage.refresh()
        return (harness, route)
    }
}
