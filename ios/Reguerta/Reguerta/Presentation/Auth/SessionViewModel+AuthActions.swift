import Foundation

enum SignInFailureDialog: Equatable {
    case network
    case timeout
    case accountData

    var resetsFieldValidation: Bool { self != .network }
}

extension SessionViewModel {
    func signIn() {
        guard sessionOperationState == .idle,
              signInFailureDialog == nil,
              passwordErrorKey != AccessL10nKey.authErrorInvalidCredentials else { return }
        let email = normalizeAccessEmail(emailInput)
        let password = passwordInput
        feedbackCenter.clear()
        emailErrorKey = nil
        passwordErrorKey = nil

        guard validateSignInInputs(email: email, password: password) else { return }

        guard let operation = beginSessionOperation(principalEmail: email) else { return }
        let draftRevision = signInDraftRevision
        let provider = authSessionProvider
        isAuthenticating = true
        let performSignIn: @MainActor () async -> Void = { [weak self, provider] in
            defer {
                self?.finishSessionOperationAfterProviderReturn(operation.generation)
            }
            await operation.predecessor?.value
            guard self?.isCurrentSessionOperation(operation.generation) == true else { return }
            self?.startSessionOperationTimeout(operation.generation, signInDraftRevision: draftRevision)

            let authResult = await provider.signIn(email: email, password: password)
            guard let self else {
                _ = provider.signOut()
                return
            }
            guard isCurrentSessionOperation(operation.generation) else {
                if !isDrainingSessionOperation(operation.generation) {
                    _ = provider.signOut()
                }
                return
            }

            if case .failure(let reason) = authResult, reason == .invalidCredentials || reason == .network {
                guard isAuthenticating, email == normalizeAccessEmail(emailInput), password == passwordInput else {
                    return
                }
            }

            await applySignInResult(authResult, generation: operation.generation, draftRevision: draftRevision)
        }
        #if DEBUG
        sessionOperationTask = Task {
            await AccessDiagnosticContext.$attempt.withValue(UUID(), operation: performSignIn)
        }
        #else
        sessionOperationTask = Task(operation: performSignIn)
        #endif
    }

    func signUp() {
        guard sessionOperationState == .idle else { return }
        let email = normalizeAccessEmail(registerEmailInput)
        let password = registerPasswordInput
        let repeatedPassword = registerRepeatPasswordInput
        feedbackCenter.clear()
        registerEmailErrorKey = nil
        registerPasswordErrorKey = nil
        registerRepeatPasswordErrorKey = nil

        guard validateSignUpInputs(email: email, password: password, repeatedPassword: repeatedPassword) else { return }

        guard let operation = beginSessionOperation(principalEmail: email) else { return }
        let provider = authSessionProvider
        isRegistering = true
        sessionOperationTask = Task { @MainActor [weak self, provider] in
            defer {
                self?.finishSessionOperationAfterProviderReturn(operation.generation)
            }
            await operation.predecessor?.value
            guard self?.isCurrentSessionOperation(operation.generation) == true else { return }
            self?.startSessionOperationTimeout(operation.generation)

            let authResult = await provider.signUp(email: email, password: password)
            guard let self else {
                _ = provider.signOut()
                return
            }
            guard isCurrentSessionOperation(operation.generation) else {
                if !isDrainingSessionOperation(operation.generation) {
                    _ = provider.signOut()
                }
                return
            }

            applySignUpResult(authResult)
        }
    }

    private func applySignInResult(_ result: AuthSignInResult, generation: UInt64, draftRevision: UInt64) async {
        switch result {
        case .success(let principal):
            await applyAuthorizedSession(
                principal: principal,
                generation: generation,
                signInDraftRevision: draftRevision
            )
        case .emailVerificationRequired(let email, let verificationResent, let signedOut):
            applyVerificationResendResult(
                email: email,
                verificationResent: verificationResent,
                signedOut: signedOut,
                signInDraftRevision: draftRevision
            )
        case .failure(.network):
            signInFailureDialog = .network
        case .failure(let reason):
            applySignInFailure(reason)
        case .failureAfterAuthenticationMutation(let reason, let signedOut):
            applyLocalSessionTermination(
                firebaseSignOutSucceeded: signedOut,
                showsExpiredDialog: false
            )
            applySignInFailure(reason)
        }
    }

    private func applySignUpResult(_ result: AuthSignUpResult) {
        switch result {
        case .verificationRequired(let email, let verificationSent, let signedOut):
            applyEmailVerificationRequiredSession(
                email: email,
                firebaseSignOutSucceeded: signedOut,
                feedbackMessageKey: verificationSent
                    ? AccessL10nKey.authInfoVerificationSent
                    : AccessL10nKey.authInfoVerificationPending
            )
        case .failure(let reason):
            applySignUpFailure(reason)
        case .failureAfterAuthenticationMutation(let reason, let signedOut):
            applyLocalSessionTermination(
                firebaseSignOutSucceeded: signedOut,
                showsExpiredDialog: false
            )
            applySignUpFailure(reason)
        }
    }

    func signOut() {
        applyLocalSessionTermination(
            firebaseSignOutSucceeded: authSessionProvider.signOut(),
            showsExpiredDialog: false
        )
    }

    func dismissSessionExpiredDialog() {
        showSessionExpiredDialog = false
    }

    func dismissUnauthorizedDialog() {
        showUnauthorizedDialog = false
    }

    func impersonate(memberId: String) {
        guard developImpersonationEnabled else { return }
        guard case .authorized(let session) = mode else { return }
        guard let target = session.members.first(where: { $0.id == memberId && $0.isActive }) else { return }

        mode = .authorized(
            AuthorizedSession(
                principal: session.principal,
                authenticatedMember: session.authenticatedMember,
                member: target,
                members: session.members,
                environment: session.environment
            )
        )
    }

    func clearImpersonation() {
        guard developImpersonationEnabled else { return }
        guard case .authorized(let session) = mode else { return }
        guard session.member.id != session.authenticatedMember.id else { return }

        mode = .authorized(
            AuthorizedSession(
                principal: session.principal,
                authenticatedMember: session.authenticatedMember,
                member: session.authenticatedMember,
                members: session.members,
                environment: session.environment
            )
        )
    }

    func refreshSession(trigger: SessionRefreshTrigger) {
        guard canStartSessionRefresh(trigger: trigger) else { return }

        guard let operation = beginSessionOperation(
            principalEmail: currentPrincipalEmail
        ) else { return }
        let provider = authSessionProvider
        isSessionRefreshInFlight = true
        let hadAuthenticatedSession = mode.isAuthenticatedSession
        sessionOperationTask = Task { @MainActor [weak self, provider] in
            defer {
                self?.finishSessionOperationAfterProviderReturn(operation.generation)
            }
            await operation.predecessor?.value
            guard self?.isCurrentSessionOperation(operation.generation) == true else { return }
            self?.startSessionOperationTimeout(operation.generation)

            let result = await provider.refreshCurrentSession()
            guard let self else {
                _ = provider.signOut()
                return
            }
            guard isCurrentSessionOperation(operation.generation) else {
                if !isDrainingSessionOperation(operation.generation) {
                    _ = provider.signOut()
                }
                return
            }
            await applySessionRefreshResult(
                result,
                hadAuthenticatedSession: hadAuthenticatedSession,
                generation: operation.generation
            )

            guard isCurrentSessionOperation(operation.generation) else { return }
            lastSessionRefreshAtMillis = nowMillisProvider()
        }
    }

    func resetSignInDraft() {
        emailInput = ""
        passwordInput = ""
        emailErrorKey = nil
        passwordErrorKey = nil
        isAuthenticating = false
        invalidateSignInDraft()
    }

    func invalidateSignInDraft() {
        signInDraftRevision &+= 1
        dismissSignInFailureDialog()
    }

    func dismissSignInFailureDialog() {
        signInFailureDialog = nil
    }

    func resetSignUpDraft() {
        registerEmailInput = ""
        registerPasswordInput = ""
        registerRepeatPasswordInput = ""
        registerEmailErrorKey = nil
        registerPasswordErrorKey = nil
        registerRepeatPasswordErrorKey = nil
        isRegistering = false
    }

}
