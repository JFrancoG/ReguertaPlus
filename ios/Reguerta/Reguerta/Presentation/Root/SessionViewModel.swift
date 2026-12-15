import Foundation
import Observation

struct AuthorizedSession: Equatable {
    var principal: AuthPrincipal
    var authenticatedMember: Member
    var member: Member
    var members: [Member]
    var environment: SessionEnvironment
}

extension AuthorizedSession {
    var representsActiveAuthorization: Bool {
        principal.uid == authenticatedMember.authUid &&
            authenticatedMember.isActive &&
            member.isActive &&
            (member.id == authenticatedMember.id || authenticatedMember.canManageMembers)
    }
}

struct SessionOperationContext {
    let generation: UInt64
    let predecessor: Task<Void, Never>?
    let principalEmail: String
}

enum SessionOperationState: Equatable, Sendable {
    case idle
    case active(generation: UInt64)
    case draining(generation: UInt64)
}

enum SessionMode: Equatable, Sendable {
    case signedOut
    case unauthorized(email: String, reason: UnauthorizedReason)
    case authorized(AuthorizedSession)
}

private struct ShiftSwapAuthorizationBoundarySignature: Equatable {
    let principalUID: String
    let authenticatedMemberID: String
    let authenticatedMemberAuthUID: String?
    let authenticatedMemberIsAdmin: Bool
    let selectedMemberID: String
    let selectedMemberAuthUID: String?
    let selectedMemberIsAdmin: Bool
    let environment: SessionEnvironment
}

private extension SessionMode {
    var shiftSwapAuthorizationBoundarySignature: ShiftSwapAuthorizationBoundarySignature? {
        guard case .authorized(let session) = self, session.representsActiveAuthorization else { return nil }
        return ShiftSwapAuthorizationBoundarySignature(
            principalUID: session.principal.uid,
            authenticatedMemberID: session.authenticatedMember.id,
            authenticatedMemberAuthUID: session.authenticatedMember.authUid,
            authenticatedMemberIsAdmin: session.authenticatedMember.isAdmin,
            selectedMemberID: session.member.id,
            selectedMemberAuthUID: session.member.authUid,
            selectedMemberIsAdmin: session.member.isAdmin,
            environment: session.environment
        )
    }
}

@MainActor
@Observable
final class SessionViewModel {
    var emailInput = "" {
        didSet {
            if oldValue != emailInput {
                emailErrorKey = nil
                invalidateSignInDraft()
            }
            if passwordErrorKey == AccessL10nKey.authErrorInvalidCredentials &&
                normalizeAccessEmail(oldValue) != normalizeAccessEmail(emailInput) {
                passwordErrorKey = nil
            }
        }
    }
    var passwordInput = "" {
        didSet {
            if oldValue != passwordInput {
                passwordErrorKey = nil
                invalidateSignInDraft()
            }
        }
    }
    var registerEmailInput = "" {
        didSet {
            if oldValue != registerEmailInput {
                registerEmailErrorKey = nil
            }
        }
    }
    var registerPasswordInput = "" {
        didSet {
            if oldValue != registerPasswordInput {
                registerPasswordErrorKey = nil
            }
        }
    }
    var registerRepeatPasswordInput = "" {
        didSet {
            if oldValue != registerRepeatPasswordInput {
                registerRepeatPasswordErrorKey = nil
            }
        }
    }
    var recoverEmailInput = "" {
        didSet {
            if oldValue != recoverEmailInput {
                recoverEmailErrorKey = nil
            }
        }
    }
    var emailErrorKey: String?
    var passwordErrorKey: String?
    var registerEmailErrorKey: String?
    var registerPasswordErrorKey: String?
    var registerRepeatPasswordErrorKey: String?
    var recoverEmailErrorKey: String?
    var signInFailureDialog: SignInFailureDialog?
    @ObservationIgnored var signInDraftRevision: UInt64 = 0
    var showsPasswordRecoveryNetworkFailure = false
    var isAuthenticating = false
    var isRegistering = false
    var isRecoveringPassword = false
    var showSessionExpiredDialog = false
    var showUnauthorizedDialog = false
    var mode: SessionMode = .signedOut {
        didSet {
            if oldValue != mode {
                sessionStateRevision &+= 1
                if oldValue.shiftSwapAuthorizationBoundarySignature != mode.shiftSwapAuthorizationBoundarySignature {
                    shiftSwapAuthorizationBoundaryRevision &+= 1
                }
            }
        }
    }
    @ObservationIgnored private(set) var sessionStateRevision: UInt64 = 0
    /// Advances synchronously when a hard authorization boundary can invalidate an accepted swap command.
    private(set) var shiftSwapAuthorizationBoundaryRevision: UInt64 = 0

    #if DEBUG
    let accessDiagnostic: (any AccessDiagnosticReporting)?
    #endif
    let feedbackCenter: GlobalFeedbackCenter
    let repository: any MemberRepository
    let authSessionProvider: any AuthSessionProvider
    let resolveAuthorizedSession: ResolveAuthorizedSessionUseCase
    let authorizedDeviceRegistrar: any AuthorizedDeviceRegistrar
    let criticalDataFreshnessLocalRepository: any CriticalDataFreshnessLocalRepository
    let environmentRouter: any SessionEnvironmentRouting
    let sessionRefreshPolicy: SessionRefreshPolicy
    let nowMillisProvider: @MainActor @Sendable () -> Int64
    let sessionOperationTimeout: Duration
    let sessionOperationSleeper: @Sendable (Duration) async throws -> Void
    let developImpersonationEnabled: Bool
    var lastSessionRefreshAtMillis: Int64?
    var isSessionRefreshInFlight = false
    var sessionOperationState: SessionOperationState = .idle
    @ObservationIgnored var sessionOperationTask: Task<Void, Never>?
    @ObservationIgnored var sessionOperationTimeoutTask: Task<Void, Never>?
    @ObservationIgnored var sessionTerminationCleanupTask: Task<Bool, Never>?
    @ObservationIgnored var sessionTerminationCleanupGeneration: UInt64 = 0
    @ObservationIgnored var sessionOperationGeneration: UInt64 = 0
    @ObservationIgnored var sessionOperationPrincipalEmail = ""
    @ObservationIgnored var passwordRecoveryOperationTask: Task<Void, Never>?
    @ObservationIgnored var passwordRecoveryOperationGeneration: UInt64 = 0
    @ObservationIgnored var authorizedDeviceRegistrationTask: Task<Void, Never>?
    @ObservationIgnored var authorizedDeviceRegistrationRevision: UInt64 = 0
    @ObservationIgnored var authorizedEnvironmentLease: SessionEnvironmentLease?
    @ObservationIgnored var authorizedDeviceSessionLease: AuthorizedDeviceSessionLease?

    var isDevelopImpersonationEnabled: Bool {
        developImpersonationEnabled
    }

    var isSessionOperationDraining: Bool {
        if case .draining = sessionOperationState {
            return true
        }
        return false
    }

    var canSubmitSignIn: Bool {
        let normalizedEmail = normalizeAccessEmail(emailInput)
        return sessionOperationState == .idle &&
            !isAuthenticating &&
            signInFailureDialog == nil &&
            !normalizedEmail.isEmpty &&
            isValidAccessEmail(normalizedEmail) &&
            isValidAccessPassword(passwordInput) &&
            emailErrorKey == nil &&
            passwordErrorKey == nil
    }

    var canSubmitSignUp: Bool {
        let normalizedEmail = normalizeAccessEmail(registerEmailInput)
        return sessionOperationState == .idle &&
            !isRegistering &&
            !normalizedEmail.isEmpty &&
            isValidAccessEmail(normalizedEmail) &&
            isValidAccessPassword(registerPasswordInput) &&
            isValidAccessPassword(registerRepeatPasswordInput) &&
            registerPasswordInput == registerRepeatPasswordInput &&
            registerEmailErrorKey == nil &&
            registerPasswordErrorKey == nil &&
            registerRepeatPasswordErrorKey == nil
    }

    var canSubmitPasswordReset: Bool {
        let normalizedEmail = normalizeAccessEmail(recoverEmailInput)
        return !isRecoveringPassword &&
            !showsPasswordRecoveryNetworkFailure &&
            !normalizedEmail.isEmpty &&
            isValidAccessEmail(normalizedEmail) &&
            recoverEmailErrorKey == nil
    }

    init(dependencies: SessionViewModelDependencies) {
        #if DEBUG
        self.accessDiagnostic = dependencies.accessDiagnostic
        #endif
        self.feedbackCenter = dependencies.feedbackCenter
        self.repository = dependencies.repository
        self.authSessionProvider = dependencies.authSessionProvider
        self.resolveAuthorizedSession = dependencies.resolveAuthorizedSession
        self.authorizedDeviceRegistrar = dependencies.authorizedDeviceRegistrar
        self.criticalDataFreshnessLocalRepository = dependencies.criticalDataFreshnessLocalRepository
        self.environmentRouter = dependencies.environmentRouter
        self.sessionRefreshPolicy = dependencies.sessionRefreshPolicy
        self.nowMillisProvider = dependencies.nowMillisProvider
        self.sessionOperationTimeout = dependencies.sessionOperationTimeout
        self.sessionOperationSleeper = dependencies.sessionOperationSleeper
        self.developImpersonationEnabled = dependencies.developImpersonationEnabled
    }

}
