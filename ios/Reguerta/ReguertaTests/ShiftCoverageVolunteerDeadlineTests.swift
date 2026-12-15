import Foundation
import Testing

@testable import Reguerta

@MainActor
struct ShiftCoverageVolunteerDeadlineTests {
    private let volunteeringEndsAt: Int64 = 1_800_003_600_000
    private let nextPhaseEndsAt: Int64 = 1_800_007_200_000

    @Test(arguments: [
        (-1, "El plazo de voluntariado termina", "El plazo de esta fase termina", false),
        (0, "Voluntariado cerrado", "Voluntariado cerrado", true),
        (1, "Voluntariado cerrado", "Voluntariado cerrado", true)
    ])
    func volunteeringDeadlineChangesAtItsCutoff(
        millisFromCutoff: Int,
        untimedLabel: String,
        timedLabel: String,
        isClosed: Bool
    ) async throws {
        let untimedCase = try await caseWithDeadlines(phase: "volunteers", phaseClosesAt: nil)
        let timedCase = try await caseWithDeadlines(phase: "volunteers", phaseClosesAt: volunteeringEndsAt)
        let nowMillis = volunteeringEndsAt + Int64(millisFromCutoff)
        let untimed = try #require(CoverageCopy.caseDeadline(untimedCase, nowMillis: nowMillis))
        let timed = try #require(CoverageCopy.caseDeadline(timedCase, nowMillis: nowMillis))

        #expect(spanishLabel(untimed) == untimedLabel)
        #expect(spanishLabel(timed) == timedLabel)
        #expect(untimed.millis == volunteeringEndsAt && timed.millis == volunteeringEndsAt)
        #expect(untimed.isClosedVolunteering == isClosed && timed.isClosedVolunteering == isClosed)
    }

    @Test(arguments: [
        ("drawRequired", "El plazo de esta fase termina"),
        ("adminRequired", "Plazo previsto de gestión")
    ])
    func laterPhaseKeepsItsOwnDeadline(phase: String, expectedLabel: String) async throws {
        let item = try await caseWithDeadlines(phase: phase, phaseClosesAt: nextPhaseEndsAt)
        let deadline = try #require(CoverageCopy.caseDeadline(item, nowMillis: volunteeringEndsAt + 1))

        #expect(spanishLabel(deadline) == expectedLabel)
        #expect(deadline.millis == nextPhaseEndsAt)
        #expect(!deadline.isClosedVolunteering)
    }

    private func caseWithDeadlines(phase: String, phaseClosesAt: Int64?) async throws -> ShiftCoverageSnapshot.Case {
        let harness = try CoverageClientHarness()
        let phaseField = phaseClosesAt.map { ", \"phaseClosesAtMillis\": \($0)" } ?? ""
        harness.transport.overview = harness.transport.overview
            .replacingOccurrences(of: "\"status\": \"offered\"", with: "\"status\": \"open\"")
            .replacingOccurrences(of: "\"selectionPhase\": \"reserve\"", with: "\"selectionPhase\": \"\(phase)\"")
            .replacingOccurrences(
                of: "\"volunteerClosesAtMillis\": null",
                with: "\"volunteerClosesAtMillis\": \(volunteeringEndsAt)\(phaseField)"
            )
        await harness.model.refresh()
        return try #require(harness.model.snapshot?.cases.first)
    }

    private func spanishLabel(_ deadline: CoverageCopy.CaseDeadline) -> String {
        var label = deadline.label
        label.locale = Locale(identifier: "es")
        return String(localized: label)
    }
}
