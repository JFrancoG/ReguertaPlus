enum SignInVerificationOutcome: Equatable {
    case resent
    case resendFailed
}

enum SignInVerificationConfirmation: Equatable {
    case awaitingCompletion(generation: UInt64, email: String)
    case abandoned(generation: UInt64)
    case ready(SignInVerificationOutcome)

    var pendingGeneration: UInt64? {
        switch self {
        case .awaitingCompletion(let generation, _), .abandoned(let generation): generation
        case .ready: nil
        }
    }
}

extension AccessRootViewModel {
    private var ownedSignInVerificationOutcome: SignInVerificationOutcome? {
        guard signInVerificationConfirmation?.pendingGeneration == sessionViewModel.sessionOperationGeneration,
              sessionViewModel.mode == .signedOut else { return nil }
        switch feedbackCenter.messageKey {
        case AccessL10nKey.authInfoVerificationResent: return .resent
        case AccessL10nKey.signInVerificationResendFailedMessage: return .resendFailed
        default: return nil
        }
    }

    var hasOwnedSignInVerificationResendFeedback: Bool {
        ownedSignInVerificationOutcome != nil
    }

    var needsSignInVerificationFeedbackHandling: Bool {
        guard hasOwnedSignInVerificationResendFeedback else { return false }
        if case .abandoned = signInVerificationConfirmation { return true }
        return shellState.currentRoute == .login && sessionViewModel.sessionOperationState == .idle
    }

    var showsSignInVerificationDialog: Bool {
        visibleSignInVerificationDialog != nil
    }

    var visibleSignInVerificationDialog: SignInVerificationOutcome? {
        guard shellState.currentRoute == .login, sessionViewModel.mode == .signedOut,
              case .ready(let outcome) = signInVerificationConfirmation else { return nil }
        return outcome
    }

    var visibleSignInFailureDialog: SignInFailureDialog? {
        guard shellState.currentRoute == .login, sessionViewModel.mode == .signedOut else { return nil }
        return sessionViewModel.signInFailureDialog
    }

    func submitSignIn() {
        guard shellState.currentRoute == .login, sessionViewModel.canSubmitSignIn else { return }
        let email = sessionViewModel.emailInput
        sessionViewModel.signIn()
        signInVerificationConfirmation = .awaitingCompletion(
            generation: sessionViewModel.sessionOperationGeneration,
            email: email
        )
    }

    func handleOwnedSignInVerificationFeedback() {
        guard needsSignInVerificationFeedbackHandling, let outcome = ownedSignInVerificationOutcome else { return }
        let draftIsEmpty = sessionViewModel.emailInput.isEmpty && sessionViewModel.passwordInput.isEmpty
        if case .awaitingCompletion(_, let email) = signInVerificationConfirmation, outcome == .resent || draftIsEmpty {
            sessionViewModel.emailInput = email
            sessionViewModel.passwordInput = ""
            signInVerificationConfirmation = .ready(outcome)
        } else {
            signInVerificationConfirmation = nil
        }
        feedbackCenter.clear()
    }

    func dismissSignInVerificationDialog() {
        guard showsSignInVerificationDialog else { return }
        signInVerificationConfirmation = nil
    }

    func leaveSignInVerificationConfirmation() {
        if let generation = signInVerificationConfirmation?.pendingGeneration {
            signInVerificationConfirmation = .abandoned(generation: generation)
        } else {
            signInVerificationConfirmation = nil
        }
    }
}
