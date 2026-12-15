import Foundation
import Testing
@testable import Reguerta

@MainActor
struct ShiftCoverageSpacingReadbackTests {
    @Test(arguments: [false, true], [false, true])
    func authorizedSpacingSurvivesFailedReads(_ failsOverview: Bool, retryFailsOverview: Bool) async throws {
        let harness = try CoverageAdministrationHarness()
        let route = try await prepareAuthorization(harness)
        harness.transport.failReadBack = failsOverview
        harness.transport.failNextAdministrationRead = !failsOverview
        await route.confirmAdministration()
        #expect(route.coverage.canRefreshAuthorizedSpacingReadback)
        #expect(!route.coverage.canRetryAdministrationRead)
        #expect(!route.coverage.hasPendingCommand)
        #expect(route.coverage.administration == nil)
        #expect(harness.transport.sent.count == 1)

        harness.transport.failReadBack = retryFailsOverview
        harness.transport.failNextAdministrationRead = !retryFailsOverview
        await route.reloadAdministrationAfterFailure()
        #expect(route.coverage.canRefreshAuthorizedSpacingReadback)
        #expect(!route.coverage.hasPendingCommand)
        #expect(harness.transport.sent.count == 1)

        harness.transport.failReadBack = false
        harness.transport.afterCommand = try removingCandidates(from: harness.transport.administration)
        await route.reloadAdministrationAfterFailure()
        #expect(route.coverage.administration?.spacingCandidates.isEmpty == true)
        #expect(!route.coverage.canReloadAdministrationAfterFailure)
        #expect(route.coverage.failure == nil)
        #expect(harness.transport.overviewReads == (retryFailsOverview ? 4 : 3))
        #expect(harness.transport.administrationReads == (failsOverview ? 0 : 1) + (retryFailsOverview ? 0 : 1) + 2)
        #expect(harness.transport.sent.count == 1)
    }

    @Test func acknowledgmentNoticeDoesNotOutliveItsAdministrationVisit() async throws {
        let harness = try CoverageAdministrationHarness()
        let route = try await prepareAuthorization(harness)
        harness.transport.failNextAdministrationRead = true
        await route.confirmAdministration()
        #expect(route.coverage.canRefreshAuthorizedSpacingReadback)

        route.showsAdministration = false
        #expect(!route.coverage.canRefreshAuthorizedSpacingReadback)
        #expect(route.coverage.failure == nil)
        await route.reloadAdministrationAfterFailure()
        #expect(harness.transport.administrationReads == 2)
        #expect(harness.transport.sent.count == 1)
    }

    private func prepareAuthorization(_ harness: CoverageAdministrationHarness) async throws -> CoverageRouteViewModel {
        let route = CoverageRouteViewModel(repository: harness.repository)
        route.bind(harness.current)
        await route.coverage.refresh()
        route.openAdministration()
        await route.coverage.refreshAdministration()
        let candidate = try #require(route.coverage.administration?.spacingCandidates.first)
        route.presentAdministration(.spacing(candidate))
        route.administrationDraft?.reason = "Change in availability"
        return route
    }

    private func removingCandidates(from fixture: String) throws -> String {
        let json = try JSONSerialization.jsonObject(with: Data(fixture.utf8))
        var envelope = try #require(json as? [String: Any])
        var administration = try #require(envelope["data"] as? [String: Any])
        administration["spacingCandidates"] = []
        envelope["data"] = administration
        let data = try JSONSerialization.data(withJSONObject: envelope)
        return try #require(String(data: data, encoding: .utf8))
    }
}
