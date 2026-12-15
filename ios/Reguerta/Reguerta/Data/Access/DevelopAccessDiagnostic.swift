#if DEBUG
import Foundation
import Synchronization

/// Keeps the last real Develop sign-in and the latest version check in the app's private cache.
/// A late SDK callback can only write to its original attempt. Diagnostic I/O never changes the session result.
final class DevelopAccessDiagnostic: AccessDiagnosticReporting {
    static let live: DevelopAccessDiagnostic? = Bundle.main.bundleIdentifier == "com.plusprojects.Reguerta.debug"
        ? DevelopAccessDiagnostic(directory: .cachesDirectory) : nil
    private struct Code: Encodable {
        let domain: String
        let code: Int

        static func sanitized(_ error: NSError) -> Self? {
            switch error.domain {
            case "FIRAuthErrorDomain", "FIRAuthInternalErrorDomain", "FIRFirestoreErrorDomain",
                 "com.google.HTTPStatus", "com.google.GTMSessionFetcher",
                 NSURLErrorDomain, NSPOSIXErrorDomain, NSOSStatusErrorDomain:
                Self(domain: error.domain, code: error.code)
            default:
                nil
            }
        }
    }

    private struct Event: Encodable {
        let at: Date
        let phase: AccessDiagnosticPhase
        let error: Code?
        let underlying: [Code]
        let httpStatus: Int?
    }

    private struct VersionSnapshot: Encodable {
        var sdk: Event?
        var decision: Event?
    }

    private struct State {
        var activeAttempt: UUID?
        var events: [Event] = []
        var version = VersionSnapshot()
    }

    private let loginURL: URL
    private let versionURL: URL
    private let state = Mutex(State())

    init(directory: URL) {
        self.loginURL = directory.appending(path: "develop-access-diagnostic.json")
        self.versionURL = directory.appending(path: "develop-version-diagnostic.json")
    }

    func begin(_ attempt: UUID) {
        state.withLock {
            $0.activeAttempt = attempt
            $0.events.removeAll()
            $0.events.append(event(.signIn))
            persist($0.events, to: loginURL)
        }
    }

    func record(
        _ phase: AccessDiagnosticPhase,
        error: (any Error)? = nil,
        httpStatus: Int? = nil,
        attempt: UUID? = AccessDiagnosticContext.attempt
    ) {
        guard let attempt else { return }
        let next = event(phase, error: error, httpStatus: httpStatus)
        state.withLock {
            guard $0.activeAttempt == attempt else { return }
            if $0.events.count == 32 {
                $0.events.removeFirst()
            }
            $0.events.append(next)
            persist($0.events, to: loginURL)
        }
    }

    func recordSession(_ phase: AccessDiagnosticPhase, error: (any Error)?) {
        record(phase, error: error)
    }

    func recordVersion(_ phase: AccessDiagnosticPhase, error: (any Error)? = nil) {
        let next = event(phase, error: error)
        state.withLock {
            $0.version.sdk = next
            persist($0.version, to: versionURL)
        }
    }

    func recordVersionDecision(_ phase: AccessDiagnosticPhase) {
        state.withLock {
            if phase == .versionChecking {
                $0.version.sdk = nil
            }
            $0.version.decision = event(phase)
            persist($0.version, to: versionURL)
        }
    }

    private func event(_ phase: AccessDiagnosticPhase, error: (any Error)? = nil, httpStatus: Int? = nil) -> Event {
        let raw = error.map { $0 as NSError }
        let cause = raw?.userInfo[NSUnderlyingErrorKey] as? NSError
        let nestedCause = cause?.userInfo[NSUnderlyingErrorKey] as? NSError
        return Event(
            at: .now,
            phase: phase,
            error: raw.flatMap(Code.sanitized),
            underlying: [cause, nestedCause].compactMap { $0.flatMap(Code.sanitized) },
            httpStatus: httpStatus.flatMap { (100...599).contains($0) ? $0 : nil }
        )
    }

    private func persist(_ snapshot: some Encodable, to fileURL: URL) {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        guard let data = try? encoder.encode(snapshot) else { return }
        try? data.write(to: fileURL, options: [.atomic, .completeFileProtection])
    }
}
#endif
