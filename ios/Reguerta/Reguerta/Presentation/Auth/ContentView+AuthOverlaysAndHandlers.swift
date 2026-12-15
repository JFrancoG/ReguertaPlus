import SwiftUI

private enum SplashLayout {
    static let logoSize: CGFloat = 100
}

private struct StartupVersionGateCardContent {
    let titleKey: String
    let messageKey: String
    let primaryActionTitleKey: String
    let secondaryActionTitleKey: String?
    let onPrimaryAction: () -> Void
    let onSecondaryAction: (() -> Void)?
    var isDismissible = true
    var type: ReguertaDialogType = .info
}

extension RootOverlayView {
    @ViewBuilder
    var overlayDialogs: some View {
        if rootViewModel.visibleSignInVerificationDialog == .resent {
            reguertaDialog(
                type: .info,
                title: l10n(AccessL10nKey.signInVerificationDialogTitle),
                message: l10n(AccessL10nKey.authInfoVerificationResent),
                primaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.commonAccept),
                    action: rootViewModel.dismissSignInVerificationDialog
                ),
                keepsContentInsideSafeArea: true,
                onDismiss: rootViewModel.dismissSignInVerificationDialog
            )
            .accessibilityAction(.escape, rootViewModel.dismissSignInVerificationDialog)
        }
        if rootViewModel.visibleSignInVerificationDialog == .resendFailed {
            authFailureDialog(
                titleKey: AccessL10nKey.signInVerificationResendFailedTitle,
                messageKey: AccessL10nKey.signInVerificationResendFailedMessage,
                acceptIdentifier: "auth.login.verificationResendFailed.accept",
                onDismiss: rootViewModel.dismissSignInVerificationDialog
            )
        }
        if rootViewModel.showsRegistrationSuccessDialog {
            reguertaDialog(
                type: .info,
                title: l10n(AccessL10nKey.registerSuccessDialogTitle),
                message: l10n(AccessL10nKey.registerSuccessDialogMessage),
                primaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.commonAccept),
                    action: rootViewModel.dismissRegistrationSuccessDialog
                ),
                keepsContentInsideSafeArea: true,
                onDismiss: rootViewModel.dismissRegistrationSuccessDialog
            )
            .accessibilityAction(.escape, rootViewModel.dismissRegistrationSuccessDialog)
        }
        if rootViewModel.showsRecoverSuccessDialog {
            reguertaDialog(
                type: .info,
                title: l10n(AccessL10nKey.recoverSuccessDialogTitle),
                message: l10n(AccessL10nKey.recoverSuccessDialogMessage),
                primaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.commonAccept),
                    action: rootViewModel.handleRecoverSuccessDialogDismiss
                ),
                onDismiss: rootViewModel.handleRecoverSuccessDialogDismiss
            )
        }
        if let signInFailure = rootViewModel.visibleSignInFailureDialog {
            let presentation = signInFailure.presentation
            authFailureDialog(
                titleKey: AccessL10nKey.signInNetworkFailureDialogTitle,
                messageKey: presentation.messageKey,
                acceptIdentifier: presentation.acceptIdentifier,
                onDismiss: sessionViewModel.dismissSignInFailureDialog
            )
        }
        if rootViewModel.showsRecoverNetworkFailureDialog {
            authFailureDialog(
                titleKey: AccessL10nKey.recoverNetworkFailureDialogTitle,
                messageKey: AccessL10nKey.authErrorNetwork,
                acceptIdentifier: "auth.recoverPassword.networkFailure.accept",
                onDismiss: sessionViewModel.dismissPasswordRecoveryNetworkFailure
            )
        }
        if sessionViewModel.showSessionExpiredDialog {
            reguertaDialog(
                type: .error,
                title: l10n(AccessL10nKey.sessionExpiredTitle),
                message: l10n(AccessL10nKey.sessionExpiredMessage),
                primaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.sessionExpiredAction),
                    action: rootViewModel.handleSessionExpiredDialogAction
                ),
                onDismiss: rootViewModel.handleSessionExpiredDialogAction
            )
        }
        if sessionViewModel.showUnauthorizedDialog {
            reguertaDialog(
                type: .info,
                title: l10n(AccessL10nKey.unauthorizedDialogTitle),
                message: l10n(AccessL10nKey.unauthorizedDialogMessage),
                primaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.unauthorizedDialogAction),
                    action: rootViewModel.handleUnauthorizedDialogSignOut
                ),
                dismissible: false
            )
        }
    }

    private func authFailureDialog(
        titleKey: String,
        messageKey: String,
        acceptIdentifier: String,
        onDismiss: @escaping () -> Void
    ) -> some View {
        reguertaDialog(
            type: .error,
            title: l10n(titleKey),
            message: l10n(messageKey),
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.commonAccept),
                accessibilityIdentifier: acceptIdentifier,
                action: onDismiss
            ),
            keepsContentInsideSafeArea: true,
            onDismiss: onDismiss
        )
        .accessibilityAction(.escape, onDismiss)
    }
}

private extension SignInFailureDialog {
    var presentation: (messageKey: String, acceptIdentifier: String) {
        switch self {
        case .network: (AccessL10nKey.authErrorNetwork, "auth.login.networkFailure.accept")
        case .timeout: (AccessL10nKey.signInTimeoutDialogMessage, "auth.login.timeout.accept")
        case .accountData: (AccessL10nKey.authErrorSessionData, "auth.login.accountData.accept")
        }
    }
}

extension AuthShellView {
    var splashRoute: some View {
        ZStack {
            VStack {
                Spacer(minLength: 0)
                Image("brand_logo")
                    .resizable()
                    .scaledToFit()
                    .frame(width: SplashLayout.logoSize, height: SplashLayout.logoSize)
                    .scaleEffect(motionPolicy.materialScale(rootViewModel.splashScale))
                    .rotationEffect(
                        .degrees(motionPolicy.allowsMaterialAnimation ? rootViewModel.splashRotation : 0)
                    )
                    .opacity(motionPolicy.allowsMaterialAnimation ? rootViewModel.splashOpacity : 1)
                    .task(id: rootViewModel.shellState.currentRoute) {
                        withAnimation(splashMaterialAnimation) {
                            rootViewModel.startSplashAnimationIfNeeded()
                        }
                    }
                Spacer(minLength: 0)
            }

            startupVersionGateOverlay
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    @ViewBuilder
    var startupVersionGateOverlay: some View {
        switch rootViewModel.startupGateState {
        case .optionalUpdate(let storeURL):
            startupVersionGateCard(
                StartupVersionGateCardContent(
                    titleKey: AccessL10nKey.startupUpdateOptionalTitle,
                    messageKey: AccessL10nKey.startupUpdateMessage,
                    primaryActionTitleKey: AccessL10nKey.startupUpdateActionUpdate,
                    secondaryActionTitleKey: AccessL10nKey.startupUpdateActionLater,
                    onPrimaryAction: {
                        openStoreURL(storeURL)
                        rootViewModel.dismissOptionalStartupUpdate()
                    },
                    onSecondaryAction: {
                        rootViewModel.dismissOptionalStartupUpdate()
                    }
                )
            )
        case .forcedUpdate(let storeURL):
            startupVersionGateCard(
                StartupVersionGateCardContent(
                    titleKey: AccessL10nKey.startupUpdateForcedTitle,
                    messageKey: AccessL10nKey.startupUpdateMessage,
                    primaryActionTitleKey: AccessL10nKey.startupUpdateActionUpdate,
                    secondaryActionTitleKey: nil,
                    onPrimaryAction: {
                        openStoreURL(storeURL)
                    },
                    onSecondaryAction: nil,
                    type: .error
                )
            )
        case .timedOut:
            startupVersionGateCard(
                StartupVersionGateCardContent(
                    titleKey: AccessL10nKey.startupValidationTimedOutTitle,
                    messageKey: AccessL10nKey.startupValidationTimedOutMessage,
                    primaryActionTitleKey: AccessL10nKey.startupValidationActionRetry,
                    secondaryActionTitleKey: AccessL10nKey.startupValidationActionContinue,
                    onPrimaryAction: rootViewModel.retryStartupGate,
                    onSecondaryAction: rootViewModel.continueAfterStartupGateFailure,
                    isDismissible: false,
                    type: .error
                )
            )
        case .unavailable:
            startupVersionGateCard(
                StartupVersionGateCardContent(
                    titleKey: AccessL10nKey.startupValidationUnavailableTitle,
                    messageKey: AccessL10nKey.startupValidationUnavailableMessage,
                    primaryActionTitleKey: AccessL10nKey.startupValidationActionRetry,
                    secondaryActionTitleKey: AccessL10nKey.startupValidationActionContinue,
                    onPrimaryAction: rootViewModel.retryStartupGate,
                    onSecondaryAction: rootViewModel.continueAfterStartupGateFailure,
                    isDismissible: false,
                    type: .error
                )
            )
        case .checking, .ready, .optionalDismissed:
            EmptyView()
        }
    }

    @ViewBuilder private func startupVersionGateCard(_ content: StartupVersionGateCardContent) -> some View {
        reguertaDialog(
            type: content.type,
            title: l10n(content.titleKey),
            message: l10n(content.messageKey),
            primaryAction: ReguertaDialogAction(
                title: l10n(content.primaryActionTitleKey),
                action: content.onPrimaryAction
            ),
            secondaryAction: {
                guard let secondaryActionTitleKey = content.secondaryActionTitleKey,
                      let onSecondaryAction = content.onSecondaryAction else { return nil }
                return ReguertaDialogAction(
                    title: l10n(secondaryActionTitleKey),
                    action: onSecondaryAction
                )
            }(),
            keepsContentInsideSafeArea: true,
            dismissible: content.isDismissible,
            onDismiss: content.isDismissible ? content.onSecondaryAction : nil
        )
    }

    func openStoreURL(_ rawURL: String) {
        guard let url = URL(string: rawURL.trimmingCharacters(in: .whitespacesAndNewlines)) else { return }
        openURL(url)
    }
}

#Preview("Startup version unavailable", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    MainView()
        .reguertaAppEnvironment(startupGatePreviewEnvironment(.unavailable))
}

#Preview("Startup version timed out", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    MainView()
        .reguertaAppEnvironment(startupGatePreviewEnvironment(.timedOut))
}
