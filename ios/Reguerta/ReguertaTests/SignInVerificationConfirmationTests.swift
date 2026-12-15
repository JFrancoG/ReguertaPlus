import SwiftUI
import Testing

@testable import Reguerta

@MainActor
struct SignInVerificationConfirmationTests {
    @Test(arguments: [true, false], [true, false])
    func resendWaitsForSuccessfulSessionCleanup(cleanupSucceeds: Bool, verificationResent: Bool) async throws {
        let registrar = ControlledSessionCleanupRegistrar()
        let scenario = makeSessionTimeoutScenario(authorizedDeviceRegistrar: registrar)
        let session = scenario.viewModel
        let root = prepareLogin(in: session)
        session.authorizedDeviceSessionLease = AuthorizedDeviceSessionLease()
        root.submitSignIn()

        try #require(await scenario.provider.waitForSignInRequestCount(1))
        let attempt = try #require(session.sessionOperationTask)
        scenario.provider.completeSignIn(with: verificationResult(verificationResent: verificationResent))
        await attempt.value
        try #require(await registrar.waitForClearRequest())
        let cleanup = try #require(session.sessionOperationTask)

        root.handleOwnedSignInVerificationFeedback()
        #expect(!root.showsSignInVerificationDialog)
        #expect(session.emailInput.isEmpty)

        if cleanupSucceeds {
            await registrar.completeClear()
        } else {
            await registrar.failClear()
        }
        await cleanup.value
        root.handleScenePhaseChange(.active)

        if cleanupSucceeds {
            try #require(await scenario.provider.waitForRefreshRequestCount(1))
            let refresh = try #require(session.sessionOperationTask)
            scenario.provider.completeRefresh(with: .noSession)
            await refresh.value
        }

        let outcome = verificationResent ? SignInVerificationOutcome.resent : .resendFailed
        #expect(root.visibleSignInVerificationDialog == (cleanupSucceeds ? outcome : nil))
        #expect(session.feedbackCenter.messageKey == (cleanupSucceeds ? nil : AccessL10nKey.authErrorUnknown))
        root.dismissSignInVerificationDialog()
        root.handleOwnedSignInVerificationFeedback()

        #expect(root.shellState.currentRoute == .login)
        #expect(!root.showsSignInVerificationDialog)
        #expect(session.emailInput == (cleanupSucceeds ? "  REVISION-UI@EXAMPLE.TEST  " : ""))
        #expect(session.passwordInput.isEmpty)
        #expect(!session.canSubmitSignIn)
        #expect(scenario.provider.signInRequestCount == 1)
    }

    @Test func lateResendIsConsumedWithoutFillingAReopenedLogin() async throws {
        let scenario = makeSessionTimeoutScenario()
        let session = scenario.viewModel
        let root = prepareLogin(in: session)
        root.submitSignIn()
        try #require(await scenario.provider.waitForSignInRequestCount(1))
        let attempt = try #require(session.sessionOperationTask)
        root.dispatchShell(.back)
        root.dispatchShell(.continueFromWelcome)

        scenario.provider.completeSignIn(with: verificationResult())
        await attempt.value
        #expect(root.hasOwnedSignInVerificationResendFeedback)
        root.handleOwnedSignInVerificationFeedback()

        #expect(!root.showsSignInVerificationDialog)
        #expect(session.feedbackCenter.messageKey == nil)
        #expect(session.emailInput.isEmpty)
        #expect(session.passwordInput.isEmpty)
    }

    @Test(arguments: [true, false])
    func verificationWithFailedSignOutKeepsExistingFeedback(verificationResent: Bool) async throws {
        let scenario = makeSessionTimeoutScenario()
        let session = scenario.viewModel
        let root = prepareLogin(in: session)
        root.submitSignIn()
        try #require(await scenario.provider.waitForSignInRequestCount(1))
        let attempt = try #require(session.sessionOperationTask)

        scenario.provider.completeSignIn(with: verificationResult(
            verificationResent: verificationResent,
            signedOut: false
        ))
        await attempt.value
        root.handleOwnedSignInVerificationFeedback()

        let existingFeedback = verificationResent ? AccessL10nKey.authInfoVerificationResent
            : AccessL10nKey.authInfoVerificationPending
        #expect(!root.showsSignInVerificationDialog)
        #expect(!root.hasOwnedSignInVerificationResendFeedback)
        #expect(session.feedbackCenter.messageKey == existingFeedback)
        #expect(session.emailInput.isEmpty)
        #expect(session.passwordInput.isEmpty)
    }

    @Test(arguments: [true, false])
    func staleResendFailureLeavesNewDraftAlone(reopensLogin: Bool) async throws {
        let scenario = makeSessionTimeoutScenario()
        let session = scenario.viewModel
        let root = prepareLogin(in: session)
        root.submitSignIn()
        try #require(await scenario.provider.waitForSignInRequestCount(1))
        let attempt = try #require(session.sessionOperationTask)

        if reopensLogin {
            root.dispatchShell(.back)
            root.dispatchShell(.continueFromWelcome)
        }
        session.emailInput = "new@example.test"
        session.passwordInput = "new-secret12"
        session.feedbackCenter.show(AccessL10nKey.authInfoPasswordResetSent)

        scenario.provider.completeSignIn(with: verificationResult(verificationResent: false))
        await attempt.value
        root.handleOwnedSignInVerificationFeedback()

        #expect(root.visibleSignInVerificationDialog == nil)
        #expect(session.feedbackCenter.messageKey == AccessL10nKey.authInfoPasswordResetSent)
        #expect(session.emailInput == "new@example.test")
        #expect(session.passwordInput == "new-secret12")
        #expect(session.canSubmitSignIn)
    }

    private func prepareLogin(in session: SessionViewModel) -> AccessRootViewModel {
        let root = makeAuthFlowAccessRootViewModel(sessionViewModel: session)
        root.shellState = AuthShellState(backStack: [.welcome, .login])
        session.emailInput = "  REVISION-UI@EXAMPLE.TEST  "
        session.passwordInput = "sample123"
        return root
    }

    private func verificationResult(verificationResent: Bool = true, signedOut: Bool = true) -> AuthSignInResult {
        .emailVerificationRequired(
            email: "revision-ui@example.test",
            verificationResent: verificationResent,
            signedOut: signedOut
        )
    }
}
