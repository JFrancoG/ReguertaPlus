import SwiftUI

extension HomeShellView {
    var canPresentSettingsFeedbackDialog: Bool {
        rootViewModel.isHomeRoute && rootViewModel.homeDestination == .settings &&
            !rootViewModel.isHomeDrawerPresented && !rootViewModel.showsHomeSignOutDialog &&
            rootViewModel.shiftsViewModel.visibleShiftPlanningConfirmation(for: currentHomeSession) == nil
    }
}

extension View {
    @MainActor
    func catalogVisibilityConfirmation(viewModel: ProductsRouteViewModel, isActive: Bool) -> some View {
        let confirmation = isActive ? viewModel.visibleCatalogVisibilityConfirmation : nil
        return allowsHitTesting(confirmation == nil)
            .disabled(confirmation != nil)
            .accessibilityHidden(confirmation != nil)
            .overlay {
                if let confirmation {
                    let presentation = confirmation.outcome.dialogPresentation
                    reguertaDialog(
                        type: presentation.type,
                        title: l10n(presentation.titleKey),
                        message: l10n(presentation.messageKey),
                        primaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.commonAccept),
                            accessibilityIdentifier: presentation.acceptID
                        ) {
                            viewModel.dismissCatalogVisibilityConfirmation(id: confirmation.id)
                        },
                        keepsContentInsideSafeArea: true
                    )
                    .id(confirmation.id)
                }
            }
    }
}

private struct CatalogVisibilityDialogPresentation {
    let type: ReguertaDialogType
    let titleKey: String
    let messageKey: String
    let acceptID: String
}

private extension CatalogVisibilityConfirmation.Outcome {
    var dialogPresentation: CatalogVisibilityDialogPresentation {
        switch self {
        case .saved(catalogEnabled: true):
            CatalogVisibilityDialogPresentation(
                type: .info,
                titleKey: AccessL10nKey.settingsCatalogVisibleTitle,
                messageKey: AccessL10nKey.settingsCatalogVisibleMessage,
                acceptID: "settings.catalogVisible.accept"
            )
        case .saved(catalogEnabled: false):
            CatalogVisibilityDialogPresentation(
                type: .info,
                titleKey: AccessL10nKey.settingsCatalogPausedTitle,
                messageKey: AccessL10nKey.settingsCatalogPausedMessage,
                acceptID: "settings.catalogPaused.accept"
            )
        case .failed(let requestedEnabled):
            CatalogVisibilityDialogPresentation(
                type: .error,
                titleKey: AccessL10nKey.settingsCatalogVisibilityFailedTitle,
                messageKey: requestedEnabled
                    ? AccessL10nKey.settingsCatalogReactivationFailedMessage
                    : AccessL10nKey.settingsCatalogPauseFailedMessage,
                acceptID: requestedEnabled
                    ? "settings.catalogReactivationFailed.accept"
                    : "settings.catalogPauseFailed.accept"
            )
        }
    }
}
