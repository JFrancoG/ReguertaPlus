import Foundation

/// All coverage UI strings share the catalog; status/action wire values are never displayed directly.
enum CoverageCopy {
    struct CaseDeadline {
        let label: LocalizedStringResource
        let millis: Int64
        var isClosedVolunteering = false

        var value: String { CoverageCopy.date(millis) }
    }

    private static let ordinaryDateStyle = Date.ISO8601FormatStyle(timeZone: .gmt)
        .year().month().day().dateSeparator(.dash)
    static func text(_ key: String) -> String {
        let catalogKey = "coverage.\(key)"
        return String(localized: String.LocalizationValue(catalogKey))
    }

    static func creditState(_ state: ShiftCoverageSnapshot.CreditState) -> LocalizedStringResource {
        switch state {
        case .pending: "coverage.credit_pending"
        case .consumed: "coverage.credit_consumed"
        case .cancelled: "coverage.credit_cancelled"
        }
    }

    static func notificationTitle(expiresAtMillis: Int64?, nowMillis: Int64) -> LocalizedStringResource {
        if let expiresAtMillis, nowMillis > 0, nowMillis < expiresAtMillis {
            return "coverage.notification_offer_title"
        }
        return "coverage.notification_title"
    }

    /// The current phase owns its deadline unless it is the volunteering cutoff that has just elapsed.
    static func caseDeadline(_ item: ShiftCoverageSnapshot.Case, nowMillis: Int64) -> CaseDeadline? {
        if item.status == .open, let closes = item.phaseClosesAtMillis {
            let closesVolunteering = item.selectionPhase == .volunteers && closes == item.volunteerClosesAtMillis
            if !closesVolunteering || nowMillis < closes {
                let label: LocalizedStringResource = item.selectionPhase == .adminRequired
                    ? "coverage.admin_deadline" : "coverage.phase_deadline"
                return CaseDeadline(label: label, millis: closes)
            }
        }
        guard let closes = item.volunteerClosesAtMillis else { return nil }
        switch item.status {
        case .accepted, .cancelled:
            guard closes <= item.updatedAtMillis else { return nil }
        case .completed, .failed:
            // Untimed volunteer selection only offers after registration closes.
            let wasUntimedVolunteerSelection = item.selectionPhase == .volunteers && item.phaseClosesAtMillis == nil
            let followedVolunteerSignup = item.selectionPhase == .draw || item.selectionPhase == .adminRequired
            guard closes <= item.updatedAtMillis,
                  wasUntimedVolunteerSelection || followedVolunteerSignup else { return nil }
        default:
            break
        }
        let isClosed = nowMillis >= closes
        return CaseDeadline(
            label: isClosed ? "coverage.volunteering_closed" : "coverage.volunteer_deadline",
            millis: closes,
            isClosedVolunteering: isClosed
        )
    }

    static func shiftLabel(_ shift: ShiftCoverageSnapshot.AvailableShift) -> String {
        "\(text(shift.type.rawValue)) · \(shiftDate(shift.scheduledAtMillis))"
    }

    static func membershipStatus(_ member: ShiftCoverageAdministrationSnapshot.Member) -> String {
        if member.permanentDeparture {
            return text("admin_departure_recorded")
        }
        guard let active = member.sourceActive else { return text("admin_member_missing") }
        return text(
            !active ? "admin_member_inactive" : member.eligible ? "admin_member_eligible" : "admin_member_ineligible"
        )
    }

    static func administrationAccountStatus(_ active: Bool?) -> LocalizedStringResource {
        switch active {
        case .some(true): "coverage.admin_account_active"
        case .some(false): "coverage.admin_account_inactive"
        case nil: "coverage.admin_account_unavailable"
        }
    }

    static func ordinaryDate(_ value: String) -> Date? {
        guard let date = try? ordinaryDateStyle.parse(value),
              ordinaryDateStyle.format(date) == value else { return nil }
        return date
    }

    static func ordinaryDateLabel(_ value: String) -> String {
        ordinaryDate(value)?.formatted(Date.FormatStyle(date: .abbreviated, time: .omitted, timeZone: .gmt)) ?? value
    }

    static func shiftDate(_ millis: Int64) -> String {
        Date(timeIntervalSince1970: Double(millis) / 1000).formatted(Date.FormatStyle(
            date: .abbreviated,
            time: .omitted,
            timeZone: TimeZone(identifier: "Europe/Madrid") ?? .gmt
        ))
    }

    static func date(_ millis: Int64) -> String {
        Date(timeIntervalSince1970: Double(millis) / 1000).formatted(Date.FormatStyle(
            date: .abbreviated,
            time: .shortened,
            timeZone: TimeZone(identifier: "Europe/Madrid") ?? .gmt
        ))
    }

    static func drawFailure(_ code: String) -> LocalizedStringResource? {
        switch code {
        case "coverage_draw_provider_unavailable": "coverage.draw_provider_unavailable"
        case "coverage_draw_provider_invalid": "coverage.draw_provider_invalid"
        case "coverage_draw_commit_too_late": "coverage.draw_commit_too_late"
        case "coverage_draw_window_too_short": "coverage.draw_window_too_short"
        default: nil
        }
    }

    static func failure(_ failure: ShiftCoverageFailure) -> String {
        switch failure {
        case .sessionChanged: text("access_lost")
        case .detailAccessRevoked: text("detail_access_revoked")
        case .rejected(409, let code): drawFailure(code).map { String(localized: $0) } ?? text("conflict")
        case .rejected(let status, _): text([401, 403].contains(status) ? "access_lost" : "conflict")
        case .localOnly: text("local_note")
        case .invalidResponse, .unavailable: text("unavailable")
        }
    }
}
