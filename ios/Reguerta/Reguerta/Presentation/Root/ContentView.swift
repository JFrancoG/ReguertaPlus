import SwiftUI

struct MainView: View {
    @Environment(\.reguertaAppEnvironment) private var appEnvironment
    @Environment(\.openURL) private var openURL
    @Environment(\.reguertaMotionPolicy) private var motionPolicy
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityVoiceOverEnabled) private var isVoiceOverEnabled

    var body: some View {
        let rootViewModel = appEnvironment.accessRootViewModel
        let sessionViewModel = appEnvironment.sessionViewModel
        let feedbackCenter = appEnvironment.feedbackCenter
        let showsBlockingAuthDialog = rootViewModel.showsRegistrationSuccessDialog
            || rootViewModel.showsSignInVerificationDialog
            || rootViewModel.visibleSignInFailureDialog != nil
            || rootViewModel.showsRecoverNetworkFailureDialog
        let hidesGlobalFeedback = rootViewModel.shellState.currentRoute == .splash
            || rootViewModel.visibleShiftSwapFeedback?.feedback.hidesGlobalFeedback == true
            || rootViewModel.visibleNotificationDetailFailureID != nil
            || (rootViewModel.homeDestination == .shiftCoverage
                && rootViewModel.shiftsViewModel.coverage.visibleReadFailureDialog != nil)
            || rootViewModel.isNotificationSendConfirmationVisible
            || rootViewModel.visibleNotificationSendFailureID != nil
            || rootViewModel.visibleNewsFeedbackDialog != nil
            || rootViewModel.visibleUsersFeedbackDialog != nil
            || rootViewModel.hidesGlobalFeedbackForSharedProfileDialog
            || rootViewModel.isSharedProfileImageSourceDialogVisible
            || rootViewModel.visibleAppliedShiftSwapFeedback != nil
            || rootViewModel.hasSignedOutVerificationFeedback
            || rootViewModel.hasOwnedSignInVerificationResendFeedback
            || showsBlockingAuthDialog
        let pendingPushReference = appEnvironment.shiftNotificationPushOpenStore.pendingReference
        let pushOpenTaskID = ShiftNotificationPushOpenTaskID(
            eventID: pendingPushReference?.eventID,
            route: rootViewModel.shellState.currentRoute,
            sessionIdentityEpoch: rootViewModel.newsNotificationsViewModel.sessionIdentityEpoch,
            coverageEnabled: rootViewModel.shiftsViewModel.coverage.isEnabled
        )

        NavigationStack {
            RootRouteView(
                rootViewModel: rootViewModel,
                sessionViewModel: sessionViewModel,
                tokens: tokens,
                openURL: openURL,
                loadNewsImageData: appEnvironment.loadNewsImageData
            )
            .padding(rootViewModel.shellState.currentRoute.contentPaddingEdges, tokens.spacing.lg)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .background(tokens.colors.surfacePrimary.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
            .allowsHitTesting(!showsBlockingAuthDialog)
            .disabled(showsBlockingAuthDialog)
            .accessibilityHidden(showsBlockingAuthDialog)
        }
        .overlay(alignment: .bottom) {
            GlobalFeedbackRouteView(
                tokens: tokens,
                isVoiceOverEnabled: isVoiceOverEnabled,
                messageKey: hidesGlobalFeedback ? nil : feedbackCenter.messageKey,
                dismissTitle: LocalizedStringKey(AccessL10nKey.dismissMessage)
            ) { feedbackKey in
                if feedbackCenter.messageKey == feedbackKey {
                    feedbackCenter.clear()
                }
            }
        }
        .animation(
            motionPolicy.materialAnimation(.easeInOut(duration: tokens.motion.quickDuration)),
            value: feedbackCenter.messageKey
        )
        .overlay {
            RootOverlayView(
                rootViewModel: rootViewModel,
                sessionViewModel: sessionViewModel
            )
        }
        .task(id: rootViewModel.shellState.currentRoute) {
            await rootViewModel.handleSplashIfNeeded()
        }
        .task {
            rootViewModel.refreshSessionAndEvaluateStartupGate()
        }
        .task(id: pushOpenTaskID) {
            guard let pendingPushReference else { return }
            guard await rootViewModel.openShiftNotificationPush(eventID: pendingPushReference.eventID) else {
                return
            }
            appEnvironment.shiftNotificationPushOpenStore.consume(pendingPushReference)
        }
        .onChange(of: sessionViewModel.mode) { previousMode, mode in
            rootViewModel.handleSessionModeChange(from: previousMode, to: mode)
        }
        .onChange(of: sessionViewModel.shiftSwapAuthorizationBoundaryRevision) { _, _ in
            rootViewModel.handleShiftSwapAuthorizationBoundaryChange()
        }
        .onChange(of: rootViewModel.nowOverrideMillis) { _, _ in
            rootViewModel.handleNowOverrideChange()
        }
        .onChange(of: scenePhase) { _, newPhase in
            rootViewModel.handleScenePhaseChange(newPhase)
        }
        .onChange(of: rootViewModel.startupGateState) { _, _ in
            rootViewModel.continueFromSplashIfAllowed()
        }
        .onChange(of: rootViewModel.splashDelayCompleted) { _, _ in
            rootViewModel.continueFromSplashIfAllowed()
        }
        .onChange(of: feedbackCenter.messageKey) { _, feedbackKey in
            rootViewModel.handleFeedbackMessageChange(feedbackKey)
        }
        .onChange(of: rootViewModel.canPresentRegistrationConfirmation) {
            rootViewModel.presentRegistrationConfirmationIfCompleted()
        }
        .onChange(of: rootViewModel.needsSignInVerificationFeedbackHandling) {
            rootViewModel.handleOwnedSignInVerificationFeedback()
        }
    }
}

private struct ShiftNotificationPushOpenTaskID: Equatable {
    let eventID: String?
    let route: AuthShellRoute
    let sessionIdentityEpoch: UInt64
    let coverageEnabled: Bool
}

#Preview("Main shell", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    MainView()
        .reguertaAppEnvironment(startupGatePreviewEnvironment(.unavailable))
}

@MainActor
func startupGatePreviewEnvironment(_ state: StartupGateUIState) -> ReguertaAppEnvironment {
    let environment = ReguertaAppEnvironment.preview()
    environment.accessRootViewModel.didEvaluateStartupGate = true
    environment.accessRootViewModel.startupGateState = state
    return environment
}

@MainActor
func routePreviewEnvironment(_ route: AuthShellRoute) -> ReguertaAppEnvironment {
    let environment = startupGatePreviewEnvironment(.ready)
    environment.accessRootViewModel.shellState = AuthShellState(backStack: [route])
    return environment
}

@MainActor
func rootOverlayPreviewEnvironment() -> ReguertaAppEnvironment {
    let environment = routePreviewEnvironment(.welcome)
    environment.accessRootViewModel.showsRecoverSuccessDialog = true
    return environment
}

@MainActor
func sessionExpiredOverlayPreviewEnvironment() -> ReguertaAppEnvironment {
    let environment = routePreviewEnvironment(.login)
    environment.sessionViewModel.showSessionExpiredDialog = true
    return environment
}

@MainActor
func unauthorizedOverlayPreviewEnvironment() -> ReguertaAppEnvironment {
    let environment = routePreviewEnvironment(.login)
    environment.sessionViewModel.showUnauthorizedDialog = true
    return environment
}
