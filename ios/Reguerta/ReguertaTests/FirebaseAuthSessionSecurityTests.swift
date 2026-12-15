import Foundation
import Testing

@testable import Reguerta

@Suite(.timeLimit(.minutes(1)))
@MainActor
struct FirebaseAuthSessionSecurityTests {
    @Test func signUpKeepsSessionLockedWhenFirebaseSignOutFails() async {
        let feedbackCenter = GlobalFeedbackCenter()
        let viewModel = SessionViewModel(
            repository: InMemoryMemberRepository(),
            feedbackCenter: feedbackCenter,
            authSessionProvider: TestAuthSessionProvider(
                signUpResult: .verificationRequired(
                    email: "new.member@example.com",
                    verificationSent: true,
                    signedOut: false
                )
            )
        )
        viewModel.registerEmailInput = "new.member@example.com"
        viewModel.registerPasswordInput = "secret12"
        viewModel.registerRepeatPasswordInput = "secret12"

        viewModel.signUp()
        await waitForCondition { !viewModel.isRegistering }

        #expect(
            viewModel.mode == .unauthorized(
                email: "new.member@example.com",
                reason: .emailVerificationRequired
            )
        )
        #expect(feedbackCenter.messageKey == AccessL10nKey.authInfoVerificationSent)
    }

    @Test func verificationResendKeepsSessionLockedWhenFirebaseSignOutFails() async {
        let repository = InMemoryMemberRepository()
        let environmentRouter = FixedSessionEnvironmentRouter()
        let provider = TestAuthSessionProvider(
            signInResult: .success(
                AuthPrincipal(uid: "auth_1", email: "member@example.com")
            ),
            verificationSent: true,
            signOutSucceeds: false
        )
        let viewModel = SessionViewModel(
            repository: repository,
            feedbackCenter: GlobalFeedbackCenter(),
            authSessionProvider: provider,
            resolveAuthorizedSession: ResolveAuthorizedSessionUseCase(
                repository: repository,
                resolver: VerificationRequiredResolver()
            ),
            environmentRouter: environmentRouter
        )
        viewModel.emailInput = "member@example.com"
        viewModel.passwordInput = "secret12"

        viewModel.signIn()
        await waitForCondition { !viewModel.isAuthenticating }

        #expect(
            viewModel.mode == .unauthorized(
                email: "member@example.com",
                reason: .emailVerificationRequired
            )
        )
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.authInfoVerificationResent)
    }

    @Test func failedVerificationResendUsesOwnedLoginDialogAfterActualResolution() async throws {
        let repository = InMemoryMemberRepository()
        let provider = ControlledSessionAuthProvider()
        let session = SessionViewModel(
            repository: repository,
            authSessionProvider: provider,
            resolveAuthorizedSession: ResolveAuthorizedSessionUseCase(
                repository: repository,
                resolver: VerificationRequiredResolver()
            )
        )
        let root = makeAuthFlowAccessRootViewModel(sessionViewModel: session)
        root.shellState = AuthShellState(backStack: [.welcome, .login])
        session.emailInput = "socia@example.test"
        session.passwordInput = "secret12"
        root.submitSignIn()

        try #require(await provider.waitForSignInRequestCount(1))
        let operation = try #require(session.sessionOperationTask)
        provider.completeSignIn(with: .success(AuthPrincipal(uid: "synthetic", email: "socia@example.test")))
        await operation.value
        root.handleOwnedSignInVerificationFeedback()

        #expect(root.visibleSignInVerificationDialog == .resendFailed)
        #expect(session.mode == .signedOut)
        #expect(!provider.isAuthenticated)
        #expect(session.emailInput == "socia@example.test")
        #expect(session.passwordInput.isEmpty)
        #expect(session.emailErrorKey == nil)
        #expect(session.passwordErrorKey == nil)
        #expect(session.feedbackCenter.messageKey == nil)

        root.dismissSignInVerificationDialog()
        #expect(root.visibleSignInVerificationDialog == nil)
        #expect(root.shellState.currentRoute == .login)
        #expect(session.emailInput == "socia@example.test")
        #expect(!session.canSubmitSignIn)
        #expect(provider.signInRequestCount == 1)
    }

    @Test func expiredSessionFailsClosedWhenFirebaseSignOutFails() async {
        let member = authenticatedMember()
        let viewModel = SessionViewModel(
            repository: InMemoryMemberRepository(items: [member]),
            authSessionProvider: TestAuthSessionProvider(signOutSucceeds: false)
        )
        viewModel.mode = authorizedMode(member: member)

        await viewModel.handleExpiredSession()

        #expect(
            viewModel.mode == .unauthorized(
                email: member.normalizedEmail,
                reason: .userAccessRestricted
            )
        )
        #expect(viewModel.showSessionExpiredDialog)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.authErrorUnknown)
    }

    @Test func expiredDomainResolutionFailsClosedWithoutADataError() async {
        let member = authenticatedMember()
        let repository = InMemoryMemberRepository(items: [member])
        let environmentRouter = FixedSessionEnvironmentRouter()
        let viewModel = SessionViewModel(
            repository: repository,
            authSessionProvider: TestAuthSessionProvider(signOutSucceeds: false),
            resolveAuthorizedSession: ResolveAuthorizedSessionUseCase(
                repository: repository,
                resolver: ExpiredAuthorizedMemberResolver()
            ),
            environmentRouter: environmentRouter
        )
        viewModel.mode = authorizedMode(member: member)

        await viewModel.applyAuthorizedSession(
            principal: AuthPrincipal(uid: "auth_1", email: member.normalizedEmail)
        )

        #expect(
            viewModel.mode == .unauthorized(
                email: member.normalizedEmail,
                reason: .userAccessRestricted
            )
        )
        #expect(viewModel.showSessionExpiredDialog)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.authErrorUnknown)
    }

    @Test func staleExpiredDomainResolutionDoesNotTerminateTheSuccessorSession() async throws {
        let member = authenticatedMember()
        let repository = InMemoryMemberRepository(items: [member])
        let environmentRouter = FixedSessionEnvironmentRouter()
        let resolver = ControlledExpiredMemberResolver()
        defer { resolver.cancelAll() }
        let viewModel = SessionViewModel(
            repository: repository,
            authSessionProvider: TestAuthSessionProvider(signOutSucceeds: false),
            resolveAuthorizedSession: ResolveAuthorizedSessionUseCase(
                repository: repository,
                resolver: resolver
            ),
            environmentRouter: environmentRouter
        )
        let successorMode = authorizedMode(member: member)
        let staleOperation = Task { @MainActor in
            await viewModel.applyAuthorizedSession(
                principal: AuthPrincipal(uid: "stale_auth", email: "stale@example.com"),
                generation: 0
            )
        }

        try await resolver.waitForRequest()
        viewModel.sessionOperationGeneration = 1
        viewModel.mode = successorMode
        resolver.completeWithExpiredSession()
        await staleOperation.value

        #expect(viewModel.mode == successorMode)
        #expect(viewModel.showSessionExpiredDialog == false)
        #expect(viewModel.showUnauthorizedDialog == false)
    }

    @Test func manualSignOutFailsClosedWhenFirebaseSignOutFails() {
        let member = authenticatedMember()
        let viewModel = SessionViewModel(
            repository: InMemoryMemberRepository(items: [member]),
            authSessionProvider: TestAuthSessionProvider(signOutSucceeds: false)
        )
        viewModel.mode = authorizedMode(member: member)

        viewModel.signOut()

        #expect(
            viewModel.mode == .unauthorized(
                email: member.normalizedEmail,
                reason: .userAccessRestricted
            )
        )
        #expect(viewModel.showUnauthorizedDialog)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.authErrorUnknown)
    }

    @Test func deviceRegistrationFailureIsAnExplicitBestEffortPolicy() async {
        let member = authenticatedMember()
        let repository = InMemoryMemberRepository(items: [member])
        let environmentRouter = FixedSessionEnvironmentRouter()
        let viewModel = SessionViewModel(
            repository: repository,
            authSessionProvider: TestAuthSessionProvider(),
            resolveAuthorizedSession: ResolveAuthorizedSessionUseCase(
                repository: repository,
                resolver: SuccessfulAuthorizedMemberResolver(member: member)
            ),
            authorizedDeviceRegistrar: FailingAuthorizedDeviceRegistrar(),
            environmentRouter: environmentRouter
        )

        await viewModel.applyAuthorizedSession(
            principal: AuthPrincipal(uid: "auth_1", email: member.normalizedEmail)
        )

        guard case .authorized(let session) = viewModel.mode else {
            Issue.record("Device registration is best-effort and must not reject an authorized member")
            return
        }
        #expect(session.authenticatedMember == member)
    }

    private func authenticatedMember() -> Member {
        Member(
            id: "member_1",
            displayName: "Member",
            normalizedEmail: "member@example.com",
            authUid: "auth_1",
            roles: [.member],
            isActive: true,
            producerCatalogEnabled: true
        )
    }

    private func authorizedMode(member: Member) -> SessionMode {
        .authorized(
            AuthorizedSession(
                principal: AuthPrincipal(uid: "auth_1", email: member.normalizedEmail),
                authenticatedMember: member,
                member: member,
                members: [member],
                environment: .develop
            )
        )
    }
}

nonisolated private struct VerificationRequiredResolver: AuthorizedMemberResolving {
    func resolve(
        authPrincipal _: AuthPrincipal,
        requestedEnvironment _: SessionEnvironment
    ) async throws -> AuthorizedMemberResolution {
        throw AuthorizedMemberResolutionError.unauthorized(.emailVerificationRequired)
    }
}

nonisolated private struct SuccessfulAuthorizedMemberResolver: AuthorizedMemberResolving {
    let member: Member

    func resolve(
        authPrincipal _: AuthPrincipal,
        requestedEnvironment: SessionEnvironment
    ) async throws -> AuthorizedMemberResolution {
        AuthorizedMemberResolution(
            memberId: member.id,
            roles: member.roles,
            isActive: member.isActive,
            environment: requestedEnvironment,
            firstLoginLinked: false
        )
    }
}

private struct ExpiredAuthorizedMemberResolver: AuthorizedMemberResolving {
    func resolve(
        authPrincipal _: AuthPrincipal,
        requestedEnvironment _: SessionEnvironment
    ) async throws -> AuthorizedMemberResolution {
        throw AuthorizedMemberResolutionError.sessionExpired
    }
}

nonisolated private struct FailingAuthorizedDeviceRegistrar: AuthorizedDeviceRegistrar {
    func register(
        command: AuthorizedDeviceRegistrationCommand,
        isSessionCurrent: @escaping @MainActor @Sendable () -> Bool
    ) async throws -> AuthorizedDeviceRegistrationResult {
        .failed
    }

    func updateRegistrationToken(_ token: String?) async throws {}

    func clearAuthorization(ifOwnedBy lease: AuthorizedDeviceSessionLease) async throws {}
}
