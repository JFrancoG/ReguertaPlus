import Foundation
import SwiftUI

extension ShiftsFeatureViewModel {
    var nextDeliveryLeadShift: ShiftAssignment? {
        guard let memberId = currentMember?.id else { return nil }
        return deliveryShifts
            .filter {
                $0.assignedUserIds.first == memberId &&
                    isUpcomingEffectiveDay($0)
            }
            .min { effectiveDateMillis(for: $0) < effectiveDateMillis(for: $1) }
    }

    var nextDeliveryHelperShift: ShiftAssignment? {
        guard let nextLeadShift = nextDeliveryLeadShift else { return nil }
        return deliveryShifts
            .filter { $0.dateMillis < nextLeadShift.dateMillis }
            .max { $0.dateMillis < $1.dateMillis }
    }

    var nextMarketAssignedShift: ShiftAssignment? {
        guard let memberId = currentMember?.id else { return nil }
        return marketShifts
            .filter {
                $0.assignedUserIds.contains(memberId) &&
                    isUpcomingEffectiveDay($0)
            }
            .min { effectiveDateMillis(for: $0) < effectiveDateMillis(for: $1) }
    }

    var selectedBoardWindow: ShiftBoardWindow {
        shiftBoardWindow(for: selectedShiftSegment)
    }

    var visibleShiftIdsSignature: String {
        visibleShifts.map(\.id).joined(separator: "|")
    }

    var visibleShiftSwapActivity: VisibleShiftSwapActivity {
        applyingShiftSwapDeadlines(to: shiftSwapActivityBeforeDeadlines)
    }

    var shiftSwapActivityBeforeDeadlines: VisibleShiftSwapActivity {
        visibleShiftSwapRequests.visibleShiftSwapActivity(
            currentMemberId: currentMember?.id,
            dismissedRequestIds: dismissedShiftSwapRequestIds,
            hasAvailableCandidateShift: hasAvailableCandidateShift(_:requestID:),
            eligibleApplyCandidates: { eligibleShiftSwapApplyCandidates(for: $0, checksEffectiveStart: false) }
        )
    }

    func applyingShiftSwapDeadlines(to activity: VisibleShiftSwapActivity) -> VisibleShiftSwapActivity {
        let incoming = activity.incoming.filter { request, candidate in
            hasShiftSwapResponseTimeRemaining(for: request, candidate: candidate)
        }
        let startedRequestIDs = Set(activity.availableResponses.compactMap { offer in
            showsRequestedShiftPassedStatus(for: offer.request) ? offer.request.id : nil
        })
        let outgoingIDs = Set(activity.outgoing.map(\.id)).union(startedRequestIDs)
        return VisibleShiftSwapActivity(
            incoming: incoming,
            availableResponses: activity.availableResponses.filter { !startedRequestIDs.contains($0.request.id) },
            outgoing: startedRequestIDs.isEmpty ? activity.outgoing : visibleShiftSwapRequests.filter {
                $0.status == .open && outgoingIDs.contains($0.id)
            },
            history: activity.history
        )
    }

    private var visibleShiftSwapRequests: [ShiftSwapRequest] {
        shiftSwapRequests.filter { request in
            !acknowledgedShiftSwapRequestIds.contains(request.id) &&
                (request.status != .open || closedShiftSwapRequests[request.id] == nil)
        }
    }

    var hasVisibleShiftSwapActivity: Bool {
        visibleShiftSwapActivity.hasContent
    }

    func shiftBoardWindow(for segment: ShiftBoardSegment) -> ShiftBoardWindow {
        let shifts = segment == .delivery ? deliveryShifts : marketShifts
        let today = Calendar.current.startOfDay(
            for: Date(timeIntervalSince1970: TimeInterval(currentNowMillis) / 1_000)
        )
        let highlighted = shifts
            .filter { effectiveDate(for: $0) >= today }
            .min { effectiveDateMillis(for: $0) < effectiveDateMillis(for: $1) }

        return ShiftBoardWindow(
            highlightedShiftId: highlighted?.id
        )
    }

    func deliveryOverride(for shift: ShiftAssignment) -> DeliveryCalendarOverride? {
        guard shift.type == .delivery else { return nil }
        return deliveryCalendarOverrides.first(where: { $0.weekKey == shift.weekKey })
    }

    func effectiveDateMillis(for shift: ShiftAssignment) -> Int64 {
        deliveryOverride(for: shift)?.deliveryDateMillis ?? shift.dateMillis
    }

    func effectiveDate(for shift: ShiftAssignment) -> Date {
        Date(timeIntervalSince1970: TimeInterval(effectiveDateMillis(for: shift)) / 1_000)
    }

    private func isUpcomingEffectiveDay(_ shift: ShiftAssignment) -> Bool {
        let calendar = Calendar.current
        let today = calendar.startOfDay(
            for: Date(timeIntervalSince1970: TimeInterval(currentNowMillis) / 1_000)
        )
        return calendar.startOfDay(for: effectiveDate(for: shift)) >= today
    }

    func localizedEffectiveDateTime(_ shift: ShiftAssignment) -> String {
        localizedDateTime(effectiveDateMillis(for: shift))
    }

    func localizedEffectiveDateOnly(_ shift: ShiftAssignment) -> String {
        localizedDateOnly(effectiveDateMillis(for: shift))
    }

    func localizedEffectiveShortDateOnly(_ shift: ShiftAssignment) -> String {
        localizedShortDateOnly(effectiveDateMillis(for: shift))
    }

    func shiftLeftBoardLines(_ shift: ShiftAssignment, tokens: ReguertaDesignTokens) -> [ShiftBoardLine] {
        switch shift.type {
        case .delivery:
            return [
                ShiftBoardLine(
                    text: effectiveDateMillis(for: shift).isoWeekKey,
                    font: tokens.typography.label,
                    weight: .semibold,
                    color: tokens.colors.textPrimary
                ),
                ShiftBoardLine(
                    text: effectiveDate(for: shift).boardDateLabel,
                    font: tokens.typography.bodySecondary,
                    weight: .regular,
                    color: tokens.colors.textSecondary
                )
            ]
        case .market:
            let date = effectiveDate(for: shift)
            let weekdayFormatter = DateFormatter()
            weekdayFormatter.locale = Locale.current
            weekdayFormatter.dateFormat = "EEEE"
            return [
                ShiftBoardLine(
                    text: date.shortMonthYearLabel,
                    font: tokens.typography.bodySecondary,
                    weight: .semibold,
                    color: tokens.colors.textPrimary
                ),
                ShiftBoardLine(
                    text: weekdayFormatter.string(from: date).capitalized,
                    font: tokens.typography.label,
                    weight: .regular,
                    color: tokens.colors.textSecondary
                ),
                ShiftBoardLine(
                    text: date.dayNumberLabel,
                    font: tokens.typography.titleCard,
                    weight: .semibold,
                    color: tokens.colors.textPrimary
                )
            ]
        }
    }

    func resolvedHelperUserId(for shift: ShiftAssignment) -> String? {
        guard shift.type == .delivery else { return nil }

        let followingLead = deliveryShifts
            .filter { $0.dateMillis > shift.dateMillis }
            .min { $0.dateMillis < $1.dateMillis }

        return followingLead?.assignedUserIds.first
    }

    func boardNames(for shift: ShiftAssignment) -> [String] {
        switch shift.type {
        case .delivery:
            let leadName = shift.assignedUserIds.first.map {
                boardDisplayName(for: $0)
            } ?? "—"
            let helperName = resolvedHelperUserId(for: shift).map {
                boardDisplayName(for: $0)
            } ?? "—"
            return [leadName, helperName]
        case .market:
            return shift.boardNames(session: currentSession)
        }
    }

    private func boardDisplayName(for memberId: String) -> String {
        guard let currentSession else { return memberId }
        return displayName(for: memberId, in: currentSession)
    }

    func highlightedBoardNameIndex(for shift: ShiftAssignment, currentMemberId: String) -> Int? {
        switch shift.type {
        case .delivery:
            if shift.assignedUserIds.first == currentMemberId {
                return 0
            }
            return resolvedHelperUserId(for: shift) == currentMemberId ? 1 : nil
        case .market:
            return shift.highlightedBoardNameIndex(for: currentMemberId)
        }
    }

    func canRequestSwapForShift(_ shift: ShiftAssignment, currentMemberId: String) -> Bool {
        let hasCanonicalOpenRequest = shiftSwapRequests.hasOpenSwap(
            requesterUserId: currentMemberId, requestedShiftId: shift.id
        )
        let hasUnreconciledCreate = shiftSwapAcknowledgements.values.contains {
            $0.blocksCreate(for: shift.id)
        }
        let hasUncertainCreate = uncertainShiftSwapMutationIntents[.create(requestedShiftId: shift.id)] != nil
        guard !hasCanonicalOpenRequest, !hasUnreconciledCreate, !hasUncertainCreate,
              !hasEffectiveShiftStarted(shift) else { return false }
        return switch shift.type {
        case .delivery: shift.assignedUserIds.first == currentMemberId
        case .market: shift.assignedUserIds.contains(currentMemberId)
        }
    }

    func hasEffectiveShiftStarted(_ shift: ShiftAssignment, nowMillis: Int64? = nil) -> Bool {
        effectiveDateMillis(for: shift) <= (nowMillis ?? currentNowMillis)
    }

    func memberNames(for userIds: [String]) -> String {
        guard let currentSession else {
            return userIds.joined(separator: ", ")
        }
        let names = userIds.map { displayName(for: $0, in: currentSession) }
        return names.isEmpty ? "—" : names.joined(separator: ", ")
    }

    func shiftSummary(_ shift: ShiftAssignment) -> String {
        "\(localizedEffectiveDateTime(shift)) · \(memberNames(for: shift.assignedUserIds))"
    }

    func shiftSwapDisplayLabel(_ shift: ShiftAssignment, memberId _: String?) -> String {
        localizedEffectiveDateOnly(shift)
    }

    func displayNameForSwap(_ userId: String) -> String {
        guard let currentSession else { return userId }
        return displayName(for: userId, in: currentSession)
    }

    func knownDisplayNameForSwap(_ userId: String) -> String? {
        let name = currentSession?.members.first { $0.id == userId }?.displayName
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return name.flatMap { $0.isEmpty ? nil : $0 }
    }

    func appliedShiftSwapHistoryDescription(_ request: ShiftSwapRequest) -> String? {
        guard let (requesterId, selectedId) = appliedShiftSwapParticipants(request),
              let memberId = currentSession?.member.id else { return nil }

        if memberId == requesterId || memberId == selectedId {
            let otherMemberId = memberId == requesterId ? selectedId : requesterId
            return knownDisplayNameForSwap(otherMemberId).map {
                l10n(AccessL10nKey.shiftSwapRequestHistoryOwnSwap, $0)
            }
        }
        guard request.candidates.contains(where: { $0.userId == memberId }),
              let requester = knownDisplayNameForSwap(requesterId),
              let selected = knownDisplayNameForSwap(selectedId) else { return nil }
        return l10n(AccessL10nKey.shiftSwapRequestHistoryOthersSwapped, requester, selected)
    }

    func appliedShiftSwapDialogMessage(_ request: ShiftSwapRequest) -> String {
        let date = newShiftAfterSwap(request).map {
            l10n(AccessL10nKey.shiftSwapRequestHistoryNewShift, localizedEffectiveDateOnly($0))
        }
        let outcome = appliedShiftSwapHistoryDescription(request)
        let lines = [date, outcome].compactMap { $0 }
        if !lines.isEmpty {
            return lines.joined(separator: "\n")
        }
        return knownDisplayNameForSwap(request.requesterUserId).map(ShiftSwapCopy.localized.requestedBy) ?? ""
    }

    private func newShiftAfterSwap(_ request: ShiftSwapRequest) -> ShiftAssignment? {
        guard let (requesterId, selectedId) = appliedShiftSwapParticipants(request),
              let memberId = currentSession?.member.id else { return nil }
        switch memberId {
        case requesterId:
            return shiftsFeed.first { $0.id == request.selectedCandidateShiftId }
        case selectedId:
            return shiftsFeed.first { $0.id == request.requestedShiftId }
        default:
            return nil
        }
    }

    private func appliedShiftSwapParticipants(_ request: ShiftSwapRequest) -> (String, String)? {
        let requesterId = request.requesterUserId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard request.status == .applied,
              let selectedId = request.selectedCandidateUserId?.trimmingCharacters(in: .whitespacesAndNewlines),
              !requesterId.isEmpty, !selectedId.isEmpty, requesterId != selectedId else { return nil }
        return (requesterId, selectedId)
    }

    func shiftSwapStatusLabel(_ status: ShiftSwapRequestStatus) -> String {
        switch status {
        case .open:
            return ShiftSwapCopy.localized.open
        case .cancelled:
            return ShiftSwapCopy.localized.cancelled
        case .applied:
            return ShiftSwapCopy.localized.applied
        }
    }

    func localizedDateTime(_ millis: Int64) -> String {
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        formatter.timeStyle = .short
        return formatter.string(from: Date(timeIntervalSince1970: TimeInterval(millis) / 1_000))
    }

    func localizedDateOnly(_ millis: Int64) -> String {
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        formatter.timeStyle = .none
        return formatter.string(from: Date(timeIntervalSince1970: TimeInterval(millis) / 1_000))
    }

    func localizedShortDateOnly(_ millis: Int64) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale.current
        formatter.dateFormat = "dd MMM yyyy"
        return formatter.string(from: Date(timeIntervalSince1970: TimeInterval(millis) / 1_000))
    }
}
