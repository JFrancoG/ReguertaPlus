#if DEBUG
import Foundation

/// Child tasks keep the identity of the sign-in that started them, including its timeout and cleanup.
enum AccessDiagnosticContext {
    @TaskLocal static var attempt: UUID?
}

enum AccessDiagnosticPhase: String, Encodable {
    case signIn, reload, refreshToken, authenticationSucceeded, authenticationFailed
    case resolvingMember, resolverReload, resolverToken, resolverTransport, resolverResponse, resolutionFailed
    case timeout, signedOut, signOutFailed, authorized, denied, expired
    case versionReading, versionLoaded, versionFailed
    case versionChecking, versionEvaluated, versionUnavailable, versionTimedOut
}

/// Presentation reports decisions through this port. Only the live Develop composition installs a recorder.
protocol AccessDiagnosticReporting: Sendable {
    func recordSession(_ phase: AccessDiagnosticPhase, error: (any Error)?)
    func recordVersionDecision(_ phase: AccessDiagnosticPhase)
}

extension AccessDiagnosticReporting {
    func recordResolution(_ result: AccessResolutionResult) {
        switch result {
        case .authorized: recordSession(.authorized, error: nil)
        case .unauthorized: recordSession(.denied, error: nil)
        case .sessionExpired: recordSession(.expired, error: nil)
        }
    }
}
#endif
