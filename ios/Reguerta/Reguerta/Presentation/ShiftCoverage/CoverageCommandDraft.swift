import Foundation
import Observation

@MainActor
@Observable
final class CoverageCommandDraft: Identifiable {
    private static let millisecondsPerMinute: Int64 = 60_000

    let id = UUID()
    let action: ShiftCoverageCommand.Action
    let item: ShiftCoverageSnapshot.Case?
    let snapshot: ShiftCoverageSnapshot
    let nowMillis: Int64
    private let phaseDeadlineMillis: Int64
    private let policyDeadlineMillis: Int64?
    private let latestOfferDeadlineMillis: Int64
    private let maximumDeadlineMinutes: Int64
    var shiftId: String
    var memberId = ""
    var reason = ""
    var deadline: Date
    var deadlineMinutes: String

    init(
        action: ShiftCoverageCommand.Action,
        item: ShiftCoverageSnapshot.Case?,
        snapshot: ShiftCoverageSnapshot,
        nowMillis: Int64
    ) {
        self.action = action
        self.item = item
        self.snapshot = snapshot
        self.nowMillis = nowMillis
        let phaseDeadline = action == .offerAdmin && item?.selectionPhase == .adminRequired
            ? Int64.max : item?.phaseClosesAtMillis ?? Int64.max
        phaseDeadlineMillis = phaseDeadline
        shiftId = snapshot.availableShifts?.first(where: \.writable)?.shiftId ?? ""
        let (policyEnd, policyOverflow) = nowMillis.addingReportingOverflow(snapshot.policy.maximumOfferWindowMillis)
        let (shiftDeadline, shiftOverflow) = (item?.scheduledAtMillis ?? Int64.max).subtractingReportingOverflow(1000)
        let latestDeadline = policyOverflow || shiftOverflow ? nowMillis : min(policyEnd, shiftDeadline, phaseDeadline)
        let (remaining, remainingOverflow) = latestDeadline.subtractingReportingOverflow(nowMillis)
        let availableMillis = remainingOverflow ? 0 : max(0, remaining)
        let minutes = availableMillis / Self.millisecondsPerMinute
            + (availableMillis % Self.millisecondsPerMinute == 0 ? 0 : 1)
        policyDeadlineMillis = policyOverflow ? nil : policyEnd
        latestOfferDeadlineMillis = latestDeadline
        maximumDeadlineMinutes = minutes
        deadline = Date(timeIntervalSince1970: Double(latestDeadline) / 1000)
        deadlineMinutes = String(minutes)
    }

    var shifts: [ShiftCoverageSnapshot.AvailableShift] { (snapshot.availableShifts ?? []).filter(\.writable) }
    var selectedShift: ShiftCoverageSnapshot.AvailableShift? { shifts.first { $0.shiftId == shiftId } }
    var needsReason: Bool { [.open, .offer, .offerAdmin, .resumeAdmin, .cancel, .fail].contains(action) }
    var needsMember: Bool { [.open, .offer, .offerAdmin].contains(action) }
    var needsDeadline: Bool { [.offer, .offerAdmin, .offerNext].contains(action) }
    var usesDeadlineMinutes: Bool { action == .offerNext || action == .offerAdmin }

    /// The last available minute can be partial. The offer must still end at the exact capped instant.
    var offerExpiresAtMillis: Int64? {
        guard usesDeadlineMinutes, let minutes = Int64(deadlineMinutes),
              minutes > 0, minutes <= maximumDeadlineMinutes else { return nil }
        if minutes == maximumDeadlineMinutes {
            return latestOfferDeadlineMillis
        }
        return nowMillis + minutes * Self.millisecondsPerMinute
    }

    var members: [ShiftCoverageSnapshot.MemberLabel] {
        let all = snapshot.members ?? []
        if action == .open {
            return all.filter { selectedShift?.assignedUserIds.contains($0.memberId) == true }
        }
        return all.filter { $0.offerCandidate == true }
    }

    var command: ShiftCoverageCommand? {
        let trimmed = reason.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !needsReason || (!trimmed.isEmpty && trimmed.count <= 500) else { return nil }
        guard !needsMember || members.contains(where: { $0.memberId == memberId }) else { return nil }
        let expires = needsDeadline ? (usesDeadlineMinutes ? offerExpiresAtMillis : selectedDeadlineMillis) : nil
        guard !needsDeadline || expires != nil else { return nil }
        guard action != .open || selectedShift != nil else { return nil }
        guard action == .open || item != nil else { return nil }
        guard let environment = SessionEnvironment(rawValue: snapshot.environment) else { return nil }
        return ShiftCoverageCommand(
            expectedPolicyRevision: snapshot.policyRevision,
            environment: environment,
            caseId: item?.caseId ?? id.uuidString,
            operationId: id.uuidString,
            expectedRevision: item?.revision ?? 0,
            expectedShiftRevision: item?.shiftRevision ?? selectedShift?.shiftRevision ?? 0,
            action: action,
            shiftId: action == .open ? shiftId : nil,
            absentUserId: action == .open ? memberId : nil,
            reason: needsReason ? trimmed : nil,
            userId: [.offer, .offerAdmin].contains(action) ? memberId : nil,
            expiresAtMillis: expires
        )
    }

    private var selectedDeadlineMillis: Int64? {
        guard let policyDeadlineMillis,
              let expires = Int64(exactly: (deadline.timeIntervalSince1970 * 1000).rounded(.towardZero)),
              expires > nowMillis, expires <= policyDeadlineMillis,
              expires < (item?.scheduledAtMillis ?? 0), expires <= phaseDeadlineMillis else { return nil }
        return expires
    }
}

extension ShiftCoverageCommand.Action {
    var confirmationDialogNoteKey: String? {
        switch self {
        case .accept: "accept_note"
        case .commitDraw: "commit_draw_note"
        case .complete: "complete_note"
        case .decline: "decline_note"
        case .expire: "expire_note"
        case .revealDraw: "reveal_draw_note"
        case .startSelection: "start_selection_note"
        default: nil
        }
    }
}
