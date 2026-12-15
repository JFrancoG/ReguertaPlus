struct ShiftCoverageSnapshot: Decodable, Equatable {
    let schemaVersion: Int
    let environment: String
    let memberId: String
    let isAdmin: Bool
    let eligible: Bool
    let serverTimeMillis: Int64
    let policyRevision: String
    let availableShifts: [AvailableShift]?
    let members: [MemberLabel]?
    let policy: Policy
    let cases: [Case]
    let credits: [Credit]
    let reserves: [Reserve]
    let notifications: [Notification]?
    let notification: NotificationReference?

    struct Notification: Decodable, Equatable, Identifiable {
        let eventId: String
        let sentAtMillis: Int64
        let offerExpiresAtMillis: Int64?
        var id: String { eventId }
    }

    struct NotificationReference: Decodable, Equatable {
        let eventId: String
        let caseId: String
        let caseRevision: Int64
    }

    enum Kind: String, Decodable { case delivery, market }
    enum Status: String, Decodable { case open, offered, accepted, completed, cancelled, failed }
    enum Phase: String, Decodable { case reserve, volunteers, drawRequired, draw, adminRequired }
    enum OfferSource: String, Decodable { case admin, reserve, volunteer, draw }
    enum CreditState: String, Decodable { case pending, consumed, cancelled }

    struct Policy: Decodable, Equatable {
        let maximumOfferWindowMillis: Int64
        let volunteerWindowMillis: Int64?
        var selectionRequired: Bool?
        let drawAvailable: Bool
    }

    struct Case: Decodable, Equatable, Identifiable {
        let caseId: String
        let shiftId: String
        let type: Kind
        let positionIndex: Int
        let status: Status
        let revision: Int64
        let shiftRevision: Int64
        let scheduledAtMillis: Int64
        let writable: Bool
        let absentUserId: String
        let acceptedUserId: String?
        let offer: Offer?
        let selectionPhase: Phase?
        let volunteerClosesAtMillis: Int64?
        let volunteered: Bool
        let updatedAtMillis: Int64
        let administration: Administration?
        let openedByMe: Bool?
        let canResumeAdmin: Bool?
        let hasVolunteered: Bool?
        let drawCommitted: Bool?
        var phaseClosesAtMillis: Int64?
        let drawAvailableAtMillis: Int64?

        var id: String { caseId }
    }

    struct Offer: Decodable, Equatable {
        let userId: String
        let source: OfferSource
        let expiresAtMillis: Int64
    }

    struct Administration: Decodable, Equatable {
        let openedByUserId: String
        let reason: String
        let volunteerCount: Int
        var drawFailure: DrawFailure?
    }

    struct DrawFailure: Decodable, Equatable {
        let code: String
        let reportedAtMillis: Int64
    }

    struct Credit: Decodable, Equatable {
        let creditId: String
        let shiftId: String
        let type: Kind
        let state: CreditState
        let earnedAtMillis: Int64
        let consumedAtMillis: Int64?
    }

    struct MemberLabel: Decodable, Equatable, Identifiable {
        let memberId: String
        let displayName: String
        let offerCandidate: Bool?
        var id: String { memberId }
    }

    struct AvailableShift: Decodable, Equatable, Identifiable {
        let shiftId: String
        let type: Kind
        let scheduledAtMillis: Int64
        let shiftRevision: Int64
        let writable: Bool
        let assignedUserIds: [String]
        var id: String { shiftId }
    }

    struct Reserve: Decodable, Equatable {
        let type: Kind
        let active: Bool
        let enteredAtMillis: Int64
    }
}

/// Authorization revisions must change on logout/relogin, UID, member, environment or role changes.
/// Tokens belong to the Data adapter and are never retained by presentation state.
struct ShiftCoverageSession: Equatable {
    let environment: SessionEnvironment
    let uid: String
    let memberId: String
    let authorizationRevision: UInt64
}

enum ShiftCoverageFailure: Error, Equatable {
    case sessionChanged
    case detailAccessRevoked
    case localOnly
    case invalidResponse
    case unavailable
    case rejected(status: Int, code: String)
}

/// Admission explicitly denied a coverage read, independently of transport availability.
struct ShiftCoverageReadAccessDenied: Error {}

@MainActor
protocol ShiftCoverageRepository {
    func resolveAccess(session: ShiftCoverageSession) async throws -> ShiftCoverageAccess
    func read(caseId: String?, session: ShiftCoverageSession) async throws -> ShiftCoverageSnapshot
    func readNotification(eventId: String, session: ShiftCoverageSession) async throws -> ShiftCoverageSnapshot
    func execute(_ command: ShiftCoverageCommand, session: ShiftCoverageSession) async throws
    func readAdministration(session: ShiftCoverageSession) async throws -> ShiftCoverageAdministrationSnapshot
    func executeAdministration(
        _ command: ShiftCoverageAdministrationCommand,
        session: ShiftCoverageSession
    ) async throws
}

extension ShiftCoverageRepository {
    func resolveAccess(session: ShiftCoverageSession) async throws -> ShiftCoverageAccess {
        ShiftCoverageAccess(
            schemaVersion: 1,
            environment: session.environment,
            memberId: session.memberId,
            enabled: false,
            policyRevision: nil
        )
    }

    func readAdministration(session: ShiftCoverageSession) async throws -> ShiftCoverageAdministrationSnapshot {
        throw ShiftCoverageFailure.unavailable
    }

    func executeAdministration(
        _ command: ShiftCoverageAdministrationCommand,
        session: ShiftCoverageSession
    ) async throws {
        throw ShiftCoverageFailure.unavailable
    }

    func readNotification(eventId: String, session: ShiftCoverageSession) async throws -> ShiftCoverageSnapshot {
        throw ShiftCoverageFailure.unavailable
    }
}
