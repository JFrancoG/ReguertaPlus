import Testing

@testable import Reguerta

@MainActor
struct SignInRejectionTests {
    @Test func rejectedCredentialsRequireAMeaningfulEdit() async throws {
        let scenario = makeSessionTimeoutScenario()
        let session = scenario.viewModel
        populateSignInDraft(session)
        session.signIn()
        try #require(await scenario.provider.waitForSignInRequestCount(1))
        let attempt = try #require(session.sessionOperationTask)
        scenario.provider.completeSignIn(with: .failure(.invalidCredentials))
        await attempt.value

        #expect(session.passwordErrorKey == AccessL10nKey.authErrorInvalidCredentials)
        #expect(!session.canSubmitSignIn)
        session.signIn()
        #expect(session.sessionOperationTask == nil)
        #expect(scenario.provider.signInRequestCount == 1)

        session.emailInput = "  REVISION-UI@EXAMPLE.TEST  "
        #expect(!session.canSubmitSignIn)
        session.signIn()
        #expect(session.sessionOperationTask == nil)
        #expect(scenario.provider.signInRequestCount == 1)

        session.emailInput = "corrected@example.test"
        #expect(session.passwordErrorKey == nil)
        #expect(session.passwordInput == "sample123")
        #expect(session.canSubmitSignIn)
        session.signIn()
        try #require(await scenario.provider.waitForSignInRequestCount(2))
        let retry = try #require(session.sessionOperationTask)
        scenario.provider.completeSignIn(at: 1, with: .failure(.invalidCredentials))
        await retry.value

        #expect(!session.canSubmitSignIn)
        session.passwordInput = "sample124"
        #expect(session.canSubmitSignIn)
    }

    @Test(
        arguments: [SignInDraftChange.correctEmail, .reopenLogin],
        [AuthSignInFailureReason.invalidCredentials, .network]
    )
    func staleRejectionLeavesNewDraftUsable(change: SignInDraftChange, reason: AuthSignInFailureReason) async throws {
        let scenario = makeSessionTimeoutScenario()
        let session = scenario.viewModel
        let root = makeAuthFlowAccessRootViewModel(sessionViewModel: session)
        root.shellState = AuthShellState(backStack: [.welcome, .login])
        populateSignInDraft(session)
        session.signIn()
        try #require(await scenario.provider.waitForSignInRequestCount(1))
        let attempt = try #require(session.sessionOperationTask)

        switch change {
        case .correctEmail:
            session.emailInput = "corrected@example.test"
        case .reopenLogin:
            root.dispatchShell(.back)
            root.dispatchShell(.continueFromWelcome)
            populateSignInDraft(session)
        }

        scenario.provider.completeSignIn(with: .failure(reason))
        await attempt.value
        #expect(session.passwordErrorKey == nil)
        #expect(root.visibleSignInFailureDialog == nil)
        #expect(session.feedbackCenter.messageKey == nil)
        #expect(session.canSubmitSignIn)
    }

    @Test func networkFailureRetainsCredentialsAndRequiresDismissalBeforeRetry() async throws {
        let scenario = makeSessionTimeoutScenario()
        let session = scenario.viewModel
        let root = makeAuthFlowAccessRootViewModel(sessionViewModel: session)
        root.shellState = AuthShellState(backStack: [.welcome, .login])
        populateSignInDraft(session)
        root.submitSignIn()
        try #require(await scenario.provider.waitForSignInRequestCount(1))
        let attempt = try #require(session.sessionOperationTask)
        scenario.provider.completeSignIn(with: .failure(.network))
        await attempt.value

        #expect(root.visibleSignInFailureDialog == .network)
        #expect(session.feedbackCenter.messageKey == nil)
        #expect(session.emailErrorKey == nil)
        #expect(session.passwordErrorKey == nil)
        #expect(!session.canSubmitSignIn)
        root.submitSignIn()
        #expect(session.sessionOperationTask == nil)

        session.dismissSignInFailureDialog()

        #expect(root.visibleSignInFailureDialog == nil)
        #expect(root.shellState.currentRoute == .login)
        #expect(session.emailInput == "revision-ui@example.test")
        #expect(session.passwordInput == "sample123")
        #expect(session.canSubmitSignIn)
        #expect(scenario.provider.signInRequestCount == 1)
    }

    private func populateSignInDraft(_ session: SessionViewModel) {
        session.emailInput = "revision-ui@example.test"
        session.passwordInput = "sample123"
    }

    enum SignInDraftChange {
        case correctEmail
        case reopenLogin
    }
}
