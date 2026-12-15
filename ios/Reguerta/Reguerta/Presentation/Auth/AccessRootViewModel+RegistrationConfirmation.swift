enum RegistrationConfirmation: Equatable {
    case awaitingCompletion(generation: UInt64)
    case ready
}

extension AccessRootViewModel {
    var hasSignedOutVerificationFeedback: Bool {
        sessionViewModel.mode == .signedOut && feedbackCenter.messageKey == AccessL10nKey.authInfoVerificationSent
    }

    var canPresentRegistrationConfirmation: Bool {
        shellState.currentRoute == .register &&
            registrationConfirmation == .awaitingCompletion(generation: sessionViewModel.sessionOperationGeneration) &&
            sessionViewModel.sessionOperationState == .idle && hasSignedOutVerificationFeedback
    }

    var showsRegistrationSuccessDialog: Bool {
        shellState.currentRoute == .register &&
            sessionViewModel.mode == .signedOut && registrationConfirmation == .ready
    }

    func submitRegistration() {
        guard shellState.currentRoute == .register, sessionViewModel.canSubmitSignUp else { return }
        sessionViewModel.signUp()
        registrationConfirmation = .awaitingCompletion(generation: sessionViewModel.sessionOperationGeneration)
    }

    func presentRegistrationConfirmationIfCompleted() {
        guard canPresentRegistrationConfirmation else { return }
        registrationConfirmation = .ready
        areRegisterPasswordsVisible = false
        feedbackCenter.clear()
    }

    func dismissRegistrationSuccessDialog() {
        guard showsRegistrationSuccessDialog else { return }
        registrationConfirmation = nil
    }
}
