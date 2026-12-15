import Testing

@testable import Reguerta

@Suite
@MainActor
struct RegistrationConfirmationTests {
    @Test func successfulRegistrationWaitsForCleanupAndAcknowledgment() async throws {
        let registrar = ControlledSessionCleanupRegistrar()
        let scenario = makeSessionTimeoutScenario(authorizedDeviceRegistrar: registrar)
        let root = startRegistration(in: scenario)
        let session = scenario.viewModel
        session.authorizedDeviceSessionLease = AuthorizedDeviceSessionLease()

        try #require(await scenario.provider.waitForSignUpRequestCount(1))
        let registration = try #require(session.sessionOperationTask)
        scenario.provider.completeSignUp(with: verificationResult())
        await registration.value
        try #require(await registrar.waitForClearRequest())
        let cleanup = try #require(session.sessionOperationTask)

        root.presentRegistrationConfirmationIfCompleted()
        #expect(!root.showsRegistrationSuccessDialog)

        await registrar.completeClear()
        await cleanup.value
        root.presentRegistrationConfirmationIfCompleted()
        #expect(root.showsRegistrationSuccessDialog)
        #expect(!root.areRegisterPasswordsVisible)
        #expect(session.feedbackCenter.messageKey == nil)

        root.dismissRegistrationSuccessDialog()
        root.presentRegistrationConfirmationIfCompleted()
        #expect(root.shellState.currentRoute == .register)
        #expect(!root.showsRegistrationSuccessDialog)
        #expect(session.registerEmailInput.isEmpty)
        #expect(session.registerPasswordInput.isEmpty)
        #expect(session.registerRepeatPasswordInput.isEmpty)
        #expect(scenario.provider.signUpRequestCount == 1)
    }

    @Test func lateRegistrationSuccessDoesNotPresentOnReentry() async throws {
        let scenario = makeSessionTimeoutScenario()
        let root = startRegistration(in: scenario)
        try #require(await scenario.provider.waitForSignUpRequestCount(1))
        let registration = try #require(scenario.viewModel.sessionOperationTask)
        root.dispatchShell(.back)
        root.dispatchShell(.openRegisterFromWelcome)

        scenario.provider.completeSignUp(with: verificationResult())
        await registration.value
        root.presentRegistrationConfirmationIfCompleted()

        #expect(root.shellState.currentRoute == .register)
        #expect(!root.showsRegistrationSuccessDialog)
    }

    @Test func unconfirmedVerificationKeepsItsPendingFeedback() async throws {
        let scenario = makeSessionTimeoutScenario()
        let root = startRegistration(in: scenario)
        try #require(await scenario.provider.waitForSignUpRequestCount(1))
        let registration = try #require(scenario.viewModel.sessionOperationTask)
        scenario.provider.completeSignUp(with: verificationResult(verificationSent: false))
        await registration.value
        root.presentRegistrationConfirmationIfCompleted()

        #expect(!root.showsRegistrationSuccessDialog)
        #expect(scenario.viewModel.feedbackCenter.messageKey == AccessL10nKey.authInfoVerificationPending)
    }

    private func startRegistration(in scenario: SessionTimeoutScenario) -> AccessRootViewModel {
        let session = scenario.viewModel
        let root = makeAuthFlowAccessRootViewModel(sessionViewModel: session)
        root.shellState = AuthShellState(backStack: [.welcome, .register])
        session.registerEmailInput = "new-member@example.com"
        session.registerPasswordInput = "secret12"
        session.registerRepeatPasswordInput = "secret12"
        root.areRegisterPasswordsVisible = true
        root.submitRegistration()
        return root
    }

    private func verificationResult(verificationSent: Bool = true) -> AuthSignUpResult {
        .verificationRequired(email: "new-member@example.com", verificationSent: verificationSent, signedOut: true)
    }
}
