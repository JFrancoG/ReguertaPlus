import SwiftUI

private enum HomeSignOutDialogL10n {
    static let confirm = "common.action.confirm"
    static let message = "access.action.sign_out.confirm.message"
}

extension HomeShellView {
    @ViewBuilder
    var homeRoute: some View {
        GeometryReader { proxy in
            homeRoute(containerWidth: proxy.size.width)
        }
        .receivedOrderStatusFailureDialog(
            viewModel: rootViewModel.receivedOrdersViewModel,
            isActive: rootViewModel.isHomeRoute && rootViewModel.homeDestination == .receivedOrders
        )
        .catalogVisibilityConfirmation(
            viewModel: rootViewModel.productsViewModel,
            isActive: canPresentSettingsFeedbackDialog
        )
        .settingsCalendarLoadFailureDialog(
            viewModel: rootViewModel.shiftsViewModel,
            isActive: canPresentSettingsCalendarLoadFailure
        )
        .sharedProfileDeletionConfirmation(
            viewModel: rootViewModel.sharedProfileViewModel,
            isActive: rootViewModel.canPresentSharedProfileDialog
        )
        .sharedProfileFeedbackDialog(
            viewModel: rootViewModel.sharedProfileViewModel,
            isActive: rootViewModel.canPresentSharedProfileDialog
        )
        .sharedProfileImageSourceDialog(
            viewModel: rootViewModel.sharedProfileViewModel,
            isActive: rootViewModel.canPresentSharedProfileDialog
        )
        .newsFeedbackDialog(rootViewModel.visibleNewsFeedbackDialog, onClose: rootViewModel.closeNewsFeedbackDialog)
        .usersFeedbackDialog(rootViewModel.visibleUsersFeedbackDialog, onClose: rootViewModel.closeUsersFeedbackDialog)
        .onChange(of: rootViewModel.homeDestination) {
            rootViewModel.discardOffRouteNewsConfirmations()
        }
    }

    @ViewBuilder
    private func homeRoute(containerWidth: CGFloat) -> some View {
        let swapFeedback = rootViewModel.visibleShiftSwapFeedback
        let notificationFailureID = rootViewModel.visibleNotificationDetailFailureID
        let appliedSwapFeedback = rootViewModel.visibleAppliedShiftSwapFeedback
        let showsNotificationSent = rootViewModel.isNotificationSendConfirmationVisible
        let notificationSendFailureID = rootViewModel.visibleNotificationSendFailureID
        let showsFeedbackDialog = swapFeedback != nil || notificationFailureID != nil || appliedSwapFeedback != nil
            || showsNotificationSent || notificationSendFailureID != nil
        let drawerWidth = HomeShellLayoutContract.drawerWidth(
            containerWidth: containerWidth,
            minimumEdgeReveal: tokens.layout.minimumTouchTarget
        )
        ZStack(alignment: .topLeading) {
            homeDrawerPanel(drawerWidth: drawerWidth)
                .zIndex(1)
            homeScaffold(drawerWidth: drawerWidth, containerWidth: containerWidth)
        }
        .shiftPlanningConfirmation(shifts: rootViewModel.shiftsViewModel) {
            rootViewModel.homeDestination == .settings ? currentHomeSession : nil
        }
        .coverageNoticeOpenFailureDialog(
            model: rootViewModel.shiftsViewModel.coverage,
            isActive: rootViewModel.homeDestination == .shiftCoverage
        )
        .productDialogs(viewModel: rootViewModel.productsViewModel) {
            rootViewModel.homeDestination == .products
        }
        .usersAccessConfirmation(viewModel: rootViewModel.usersViewModel, isActive: showsUsersAccessActions)
        .bylawsConsultationDialog(viewModel: rootViewModel.bylawsViewModel, isActive: isBylawsRouteActive)
        .newsPublicationConfirmation(viewModel: rootViewModel.newsNotificationsViewModel, isActive: showsNewsActions)
        .newsDeletionConfirmation(
            viewModel: rootViewModel.newsNotificationsViewModel,
            isActive: showsNewsActions,
            onDeleted: rootViewModel.closeDeletedNewsEditor
        )
        .allowsHitTesting(!showsFeedbackDialog)
        .disabled(showsFeedbackDialog)
        .accessibilityHidden(showsFeedbackDialog)
        .overlay {
            if let swapFeedback {
                shiftSwapFeedbackDialog(swapFeedback)
            } else if let notificationFailureID {
                notificationDetailFailureDialog(id: notificationFailureID)
            } else if let appliedSwapFeedback {
                appliedShiftSwapFeedbackDialog(appliedSwapFeedback)
            } else if let notificationSendFailureID {
                notificationSendFailureDialog(id: notificationSendFailureID)
            } else if showsNotificationSent {
                notificationSendSuccessDialog
            }
        }
    }

    private func notificationSendFailureDialog(id: UInt64) -> some View {
        reguertaDialog(
            type: .error,
            title: l10n(AccessL10nKey.notificationsSendFailureDialogTitle),
            message: l10n(AccessL10nKey.notificationsSendFailureDialogMessage),
            primaryAction: ReguertaDialogAction(title: AccessL10nKey.commonActionClose) {
                rootViewModel.newsNotificationsViewModel.dismissNotificationSendFailure(id: id)
            }
        )
    }

    private var notificationSendSuccessDialog: some View {
        reguertaDialog(
            type: .info,
            title: l10n(AccessL10nKey.notificationsSendSuccessDialogTitle),
            message: l10n(AccessL10nKey.notificationsSendSuccessDialogMessage),
            primaryAction: ReguertaDialogAction(
                title: AccessL10nKey.commonActionClose,
                action: rootViewModel.closeNotificationSendDialog
            )
        )
    }

    private func showsNewsActions(fromEditor: Bool) -> Bool {
        rootViewModel.isHomeRoute && rootViewModel.homeDestination == (fromEditor ? .publishNews : .news)
    }

    private func showsUsersAccessActions() -> Bool {
        rootViewModel.isHomeRoute && rootViewModel.homeDestination == .users
    }

    private var isBylawsRouteActive: Bool {
        rootViewModel.isHomeRoute && rootViewModel.homeDestination == .bylaws
    }

    private func homeScaffold(drawerWidth: CGFloat, containerWidth: CGFloat) -> some View {
        ReguertaScreenScaffold(
            contentWidth: tokens.layout.readableContentMaximumWidth,
            headerConfiguration: homeShellHeaderConfiguration,
            headerHorizontalPadding: homeShellTopBarHorizontalPadding,
            headerContentSpacing: homeShellRouteSpacing
        ) {
            homeRouteContent
                .environment(\.reguertaCoverageViewportWidth, containerWidth > 0 ? containerWidth : nil)
                .frame(maxHeight: .infinity, alignment: .topLeading)
        }
        .disabled(rootViewModel.isHomeDrawerPresented)
        .overlay(alignment: .topLeading) {
            if rootViewModel.isHomeDrawerPresented {
                homeDrawerHomeScrim(drawerWidth: drawerWidth)
            }
        }
        .overlay {
            homeCheckoutDialogOverlay
        }
        .overlay {
            homePushNotificationPermissionDialogOverlay
        }
        .overlay {
            homeSignOutConfirmationDialogOverlay
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .offset(x: rootViewModel.homeLayerOffset(drawerWidth: drawerWidth))
        .zIndex(2)
        .simultaneousGesture(openHomeDrawerDragGesture(drawerWidth: drawerWidth))
        .animation(homeDrawerAnimation, value: rootViewModel.isHomeDrawerOpen)
        .animation(
            homeDrawerDragAnimation,
            value: rootViewModel.homeDrawerDragOffset
        )
    }

    private var homeShellHeaderConfiguration: ReguertaScreenHeaderConfiguration? {
        let coverage = rootViewModel.shiftsViewModel.coverage
        let showsCoverageDestination = rootViewModel.homeDestination == .shiftCoverage
            && (!coverage.casePath.isEmpty || coverage.showsAdministration)
        return showsCoverageDestination ? nil : rootViewModel.homeShellHeaderConfiguration
    }

    private var homeShellRouteSpacing: CGFloat {
        if rootViewModel.isMyOrderCartOverlayVisible {
            return 0
        }
        if rootViewModel.homeDestination == .myOrder {
            return tokens.spacing.lg + tokens.spacing.xs / 2
        }
        return tokens.spacing.md
    }

    private var homeShellTopBarHorizontalPadding: CGFloat {
        rootViewModel.homeDestination == .myOrder ? tokens.spacing.sm : 0
    }

    @ViewBuilder
    var homeSignOutConfirmationDialogOverlay: some View {
        if rootViewModel.showsHomeSignOutDialog {
            reguertaDialog(
                type: .info,
                title: l10n(AccessL10nKey.signOut),
                message: l10n(HomeSignOutDialogL10n.message),
                primaryAction: ReguertaDialogAction(
                    title: l10n(HomeSignOutDialogL10n.confirm),
                    action: rootViewModel.confirmHomeDrawerSignOut
                ),
                secondaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.commonBack),
                    action: rootViewModel.dismissHomeDrawerSignOutDialog
                ),
                onDismiss: rootViewModel.dismissHomeDrawerSignOutDialog
            )
        }
    }

    @ViewBuilder
    var homePushNotificationPermissionDialogOverlay: some View {
        if rootViewModel.homeDestination == .notifications,
           rootViewModel.newsNotificationsViewModel.showsPushNotificationPermissionDialog {
            reguertaDialog(
                type: .info,
                title: l10n(AccessL10nKey.notificationsPushPermissionDialogTitle),
                message: l10n(AccessL10nKey.notificationsPushPermissionDialogMessage),
                primaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.notificationsPushPermissionDialogSettings),
                    action: rootViewModel.newsNotificationsViewModel.openPushNotificationSettings
                ),
                secondaryAction: ReguertaDialogAction(
                    title: l10n(AccessL10nKey.commonClose),
                    action: rootViewModel.newsNotificationsViewModel.dismissPushNotificationPermissionDialog
                ),
                onDismiss: rootViewModel.newsNotificationsViewModel.dismissPushNotificationPermissionDialog
            )
        }
    }

    @ViewBuilder
    var homeCheckoutDialogOverlay: some View {
        if rootViewModel.homeDestination == .myOrder,
           let checkoutAlert = rootViewModel.myOrderViewModel.checkoutAlert {
            homeCheckoutDialog(checkoutAlert)
        }
    }

    @ViewBuilder func homeCheckoutDialog(_ alert: MyOrderCheckoutAlert) -> some View {
        switch alert {
        case .missingCommitments(let names):
            homeCheckoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutMissingTitle),
                message: l10n(
                    AccessL10nKey.myOrderCheckoutMissingMessage,
                    names.formatted(.list(type: .and))
                )
            )
        case .exceededCommitments(let names):
            homeCheckoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutExceededTitle),
                message: l10n(
                    AccessL10nKey.myOrderCheckoutExceededMessage,
                    names.formatted(.list(type: .and))
                )
            )
        case .incompatibleCommitments(let names):
            homeCheckoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutIncompatibleTitle),
                message: l10n(
                    AccessL10nKey.myOrderCheckoutIncompatibleMessage,
                    names.formatted(.list(type: .and))
                )
            )
        case .ecoBasketPriceMismatch:
            homeCheckoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutEcoPriceTitle),
                message: l10n(AccessL10nKey.myOrderCheckoutEcoPriceMessage)
            )
        case .ecocestaPriceChanged:
            ecocestaPriceChangedDialog(onDismiss: rootViewModel.myOrderViewModel.dismissCheckoutAlert)
        case .orderWindowClosed:
            orderWindowClosedDialog(onDismiss: rootViewModel.myOrderViewModel.dismissCheckoutAlert)
        case .submitFailed:
            homeCheckoutErrorDialog(
                title: l10n(AccessL10nKey.myOrderCheckoutSubmitErrorTitle),
                message: l10n(AccessL10nKey.myOrderCheckoutSubmitErrorMessage)
            )
        case .readyToSubmit(let total, let noPickupEcoBaskets):
            homeReadyToSubmitDialog(total: total, noPickupEcoBaskets: noPickupEcoBaskets)
        }
    }

    func homeReadyToSubmitDialog(total: Double, noPickupEcoBaskets: Int) -> some View {
        reguertaDialog(
            type: .info,
            title: l10n(AccessL10nKey.myOrderCheckoutSuccessTitle),
            message: noPickupEcoBaskets > 0
                ? l10n(
                    AccessL10nKey.myOrderCheckoutSuccessWithNoPickupMessage,
                    total.euroCurrencyText()
                )
                : l10n(
                    AccessL10nKey.myOrderCheckoutSuccessMessage,
                    total.euroCurrencyText()
                ),
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.commonAccept),
                action: handleHomeCheckoutSuccessAcknowledged
            ),
            dismissible: false
        )
    }

    func homeCheckoutErrorDialog(title: String, message: String) -> some View {
        reguertaDialog(
            type: .error,
            title: title,
            message: message,
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.commonAccept),
                action: rootViewModel.myOrderViewModel.dismissCheckoutAlert
            ),
            onDismiss: rootViewModel.myOrderViewModel.dismissCheckoutAlert
        )
    }

    func handleHomeCheckoutSuccessAcknowledged() {
        rootViewModel.myOrderViewModel.acknowledgeCheckoutSuccess()
        rootViewModel.homeDestination = .dashboard
    }

    func homeDrawerPanel(drawerWidth: CGFloat) -> some View {
        HomeDrawerContentView(
            tokens: tokens,
            currentMember: rootViewModel.currentHomeMember,
            sharedProfile: rootViewModel.currentHomeSharedProfile,
            currentDestination: rootViewModel.homeDestination,
            installedVersion: rootViewModel.installedVersion,
            isDevelopBuild: sessionViewModel.isDevelopImpersonationEnabled,
            isOpen: rootViewModel.isHomeDrawerOpen,
            onNavigate: rootViewModel.handleHomeDrawerNavigation,
            onCloseDrawer: rootViewModel.closeHomeDrawer,
            onSignOut: rootViewModel.handleHomeDrawerSignOut
        )
        .padding(.horizontal, tokens.layout.compactHorizontalPadding)
        .safeAreaPadding(.top, tokens.spacing.sm)
        .safeAreaPadding(.bottom, tokens.spacing.lg)
        .frame(width: drawerWidth)
        .frame(maxHeight: .infinity, alignment: .topLeading)
        .background(tokens.colors.surfacePrimary.ignoresSafeArea())
        .offset(x: rootViewModel.homeDrawerOffset(drawerWidth: drawerWidth))
        .gesture(closeHomeDrawerDragGesture)
        .allowsHitTesting(rootViewModel.isHomeDrawerPresented)
        .accessibilityHidden(!rootViewModel.isHomeDrawerPresented)
        .animation(homeDrawerAnimation, value: rootViewModel.isHomeDrawerOpen)
        .animation(homeDrawerDragAnimation, value: rootViewModel.homeDrawerDragOffset)
    }

    func homeDrawerHomeScrim(drawerWidth: CGFloat) -> some View {
        Color.black
            .opacity(0.10 * Double(rootViewModel.homeDrawerProgress(drawerWidth: drawerWidth)))
            .ignoresSafeArea()
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
            .onTapGesture(perform: rootViewModel.closeHomeDrawer)
            .gesture(closeHomeDrawerDragGesture)
    }

    func openHomeDrawerDragGesture(drawerWidth: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 12)
            .onChanged { gesture in
                guard HomeShellLayoutContract.shouldRecognizeDrawerOpeningGesture(
                    startLocationX: gesture.startLocation.x,
                    edgeWidth: tokens.layout.minimumTouchTarget
                ) else { return }
                rootViewModel.handleHomeOpenDrawerDragChanged(
                    gesture.translation.width,
                    drawerWidth: drawerWidth
                )
            }
            .onEnded { gesture in
                guard HomeShellLayoutContract.shouldRecognizeDrawerOpeningGesture(
                    startLocationX: gesture.startLocation.x,
                    edgeWidth: tokens.layout.minimumTouchTarget
                ) else { return }
                rootViewModel.handleHomeOpenDrawerDragEnded(gesture.translation.width)
            }
    }

    var closeHomeDrawerDragGesture: some Gesture {
        DragGesture(minimumDistance: 12)
            .onChanged { gesture in
                rootViewModel.handleHomeCloseDrawerDragChanged(gesture.translation.width)
            }
            .onEnded { gesture in
                rootViewModel.handleHomeCloseDrawerDragEnded(gesture.translation.width)
            }
    }
}
