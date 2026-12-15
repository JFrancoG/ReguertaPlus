import Foundation
import Testing

@testable import Reguerta

@MainActor
struct ShiftSwapHistoryOutcomeTests {
    @Test(arguments: [Viewer.requester, .selected, .unselected])
    func appliedDialogShowsTheNewShiftAndOutcomeForEachViewer(_ viewer: Viewer) async throws {
        let people = Self.people()
        let repository = InMemoryShiftSwapRequestRepository()
        _ = await repository.upsert(request: historyRequest(selectedId: "selected"), environment: .develop)
        let originalShift = shift(
            id: "delivery_requested",
            type: .delivery,
            dateMillis: testMillis(year: 2027, month: 9, day: 8),
            assignedUserIds: ["selected"]
        )
        let candidateShift = shift(
            id: "delivery_selected",
            type: .delivery,
            dateMillis: testMillis(year: 2027, month: 9, day: 15),
            assignedUserIds: ["requester"]
        )
        let model = makeShiftsViewModel(
            currentMember: people[viewer.rawValue],
            members: people,
            shiftRepository: InMemoryShiftRepository(items: [originalShift, candidateShift]),
            shiftSwapRequestRepository: repository
        )
        await model.refreshShifts()

        let request = try #require(model.visibleShiftSwapActivity.history.first)
        #expect(!model.visibleShiftSwapActivity.hasCardContent)
        let message = model.appliedShiftSwapDialogMessage(request)
        let status = model.shiftSwapStatusLabel(request.status)
        #expect(["Cambio confirmado", "Swap confirmed"].contains(status))
        switch viewer {
        case .requester:
            let date = expectedDateLine(candidateShift.dateMillis)
            #expect(["Tu nuevo turno: \(date)\nIntercambiaste tu turno con Ana.",
                     "Your new shift: \(date)\nYou swapped your shift with Ana."].contains(message))
        case .selected:
            let date = expectedDateLine(originalShift.dateMillis)
            #expect(["Tu nuevo turno: \(date)\nIntercambiaste tu turno con Marta.",
                     "Your new shift: \(date)\nYou swapped your shift with Marta."].contains(message))
        case .unselected:
            let expected = ["Marta y Ana intercambiaron sus turnos.", "Marta and Ana swapped their shifts."]
            #expect(expected.contains(message))
        }
    }

    @Test func incompleteHistoryOnlyShowsOutcomesThatTheRecordedSelectionSupports() {
        let people = Self.people()
        let model = makeShiftsViewModel(currentMember: people[2], members: [people[0], people[2]])

        for selectedId in [nil, "", "   ", "requester"] as [String?] {
            let description = model.appliedShiftSwapHistoryDescription(historyRequest(selectedId: selectedId))
            #expect(description == nil)
        }
        let unavailableName = model.appliedShiftSwapHistoryDescription(historyRequest(selectedId: "selected"))
        #expect(unavailableName == nil)
    }

    @Test func appliedDialogKeepsTheKnownOutcomeWhenTheNewShiftIsMissing() {
        let people = Self.people()
        let model = makeShiftsViewModel(currentMember: people[1], members: people)

        let message = model.appliedShiftSwapDialogMessage(historyRequest(selectedId: "selected"))

        #expect(["Intercambiaste tu turno con Marta.", "You swapped your shift with Marta."].contains(message))
    }

    @Test func appliedDialogFallsBackToTheRequesterWhenDateAndOutcomeAreUnknown() {
        let people = Self.people()
        let model = makeShiftsViewModel(currentMember: people[2], members: [people[0], people[2]])

        let message = model.appliedShiftSwapDialogMessage(historyRequest(selectedId: "selected"))

        #expect(["Solicita: Marta", "Requested by: Marta"].contains(message))
    }

    @Test func appliedFeedbackQueuesInTurnosAndRejectsStaleAcknowledgements() async throws {
        let member = Self.people()[1]
        let repository = InMemoryShiftSwapRequestRepository()
        let older = historyRequest(selectedId: member.id, id: "older", requestedAt: 1)
        let newer = historyRequest(selectedId: member.id, id: "newer", requestedAt: 2)
        let cancelled = historyRequest(selectedId: nil, id: "cancelled", requestedAt: 3, status: .cancelled)
        for request in [older, newer, cancelled] {
            _ = await repository.upsert(request: request, environment: .develop)
        }
        let session = authorizedShiftsSession(member: member)
        let root = makeShiftSwapOwnershipRootViewModel(
            member: member,
            session: session,
            shiftSwapRequestRepository: repository
        )
        root.shellState = AuthShellState(backStack: [.home])
        root.shiftsViewModel.handleSessionModeChange(.authorized(session))
        await root.shiftsViewModel.refreshShifts()

        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        root.homeDestination = .shifts
        #expect(root.shiftsViewModel.visibleShiftSwapActivity.historyCards.map(\.id) == ["cancelled"])
        let original = try #require(root.visibleAppliedShiftSwapFeedback)
        #expect(original.requestID == "newer")

        root.homeDestination = .dashboard
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        root.homeDestination = .shifts
        root.dismissAppliedShiftSwapFeedback(original)
        let reentered = try #require(root.visibleAppliedShiftSwapFeedback)
        #expect(reentered.requestID == "newer")

        root.dismissAppliedShiftSwapFeedback(reentered)
        let next = try #require(root.visibleAppliedShiftSwapFeedback)
        #expect(next.requestID == "older")
        root.dismissAppliedShiftSwapFeedback(reentered)
        #expect(root.visibleAppliedShiftSwapFeedback?.requestID == "older")
        root.dismissAppliedShiftSwapFeedback(next)
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        #expect(root.shiftsViewModel.visibleShiftSwapActivity.historyCards.map(\.id) == ["cancelled"])
    }

    @Test func appliedFeedbackWaitsForExistingFeedbackAndRequiresTheCurrentSession() async throws {
        let member = Self.people()[1]
        let repository = InMemoryShiftSwapRequestRepository()
        _ = await repository.upsert(request: historyRequest(selectedId: member.id), environment: .develop)
        let session = authorizedShiftsSession(member: member)
        let root = makeShiftSwapOwnershipRootViewModel(
            member: member,
            session: session,
            shiftSwapRequestRepository: repository
        )
        root.shellState = AuthShellState(backStack: [.home])
        root.shiftsViewModel.handleSessionModeChange(.authorized(session))
        await root.shiftsViewModel.refreshShifts()
        root.homeDestination = .shifts

        let feedback = ShiftSwapRouteFeedbackPresentation(
            feedback: .responseRecorded(.available),
            authorizationBoundaryRevision: root.sessionViewModel.shiftSwapAuthorizationBoundaryRevision
        )
        root.shiftSwapRouteState.feedback = feedback
        #expect(root.visibleAppliedShiftSwapFeedback == nil)

        root.dismissShiftSwapFeedback(id: feedback.id)
        let applied = try #require(root.visibleAppliedShiftSwapFeedback)
        #expect(applied.requestID == "applied")
        root.sessionViewModel.mode = .signedOut
        #expect(root.visibleAppliedShiftSwapFeedback == nil)
        root.dismissAppliedShiftSwapFeedback(applied)
        #expect(root.shiftsViewModel.visibleShiftSwapActivity.history.map(\.id) == ["applied"])
    }

    enum Viewer: Int {
        case requester
        case selected
        case unselected
    }

    private func expectedDateLine(_ millis: Int64) -> String {
        let date = Date(timeIntervalSince1970: Double(millis) / 1_000)
        return DateFormatter.localizedString(from: date, dateStyle: .medium, timeStyle: .none)
    }

    private static func people() -> [Member] {
        [
            shiftMember(id: "requester", displayName: "Marta"),
            shiftMember(id: "selected", displayName: "Ana"),
            shiftMember(id: "unselected", displayName: "Pablo")
        ]
    }

    private func historyRequest(
        selectedId: String?,
        id: String = "applied",
        requestedAt: Int64 = 1,
        reason: String = "Compromiso personal",
        status: ShiftSwapRequestStatus = .applied
    ) -> ShiftSwapRequest {
        ShiftSwapRequest(
            id: id,
            requestedShiftId: "delivery_requested",
            requesterUserId: "requester",
            reason: reason,
            status: status,
            candidates: [
                ShiftSwapCandidate(userId: "unselected", shiftId: "delivery_unselected"),
                ShiftSwapCandidate(userId: "selected", shiftId: "delivery_selected")
            ],
            responses: [
                availableShiftSwapResponse(userId: "selected", shiftId: "delivery_selected"),
                availableShiftSwapResponse(userId: "unselected", shiftId: "delivery_unselected")
            ],
            selectedCandidateUserId: selectedId,
            selectedCandidateShiftId: selectedId == nil ? nil : "delivery_selected",
            requestedAtMillis: requestedAt,
            confirmedAtMillis: status == .applied ? 20 : nil,
            appliedAtMillis: status == .applied ? 20 : nil
        )
    }
}
