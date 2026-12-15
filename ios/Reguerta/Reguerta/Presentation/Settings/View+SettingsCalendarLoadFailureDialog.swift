import SwiftUI

extension HomeShellView {
    var canPresentSettingsCalendarLoadFailure: Bool {
        canPresentSettingsFeedbackDialog &&
            rootViewModel.productsViewModel.visibleCatalogVisibilityConfirmation == nil &&
            !rootViewModel.shiftsViewModel.isDeliveryCalendarWeekPickerPresented
    }
}

extension View {
    @MainActor
    func settingsCalendarLoadFailureDialog(viewModel: ShiftsFeatureViewModel, isActive: Bool) -> some View {
        let failure = isActive ? viewModel.visibleSettingsCalendarLoadFailure : nil
        return allowsHitTesting(failure == nil)
            .disabled(failure != nil)
            .accessibilityHidden(failure != nil)
            .overlay {
                if let failure {
                    reguertaDialog(
                        type: .error,
                        title: l10n(AccessL10nKey.feedbackLoadFailureTitle),
                        message: l10n(AccessL10nKey.feedbackUnableLoadData),
                        primaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.commonAccept),
                            accessibilityIdentifier: "settings.deliveryCalendar.loadFailure.accept"
                        ) {
                            viewModel.dismissSettingsCalendarLoadFailure(id: failure.id)
                        },
                        keepsContentInsideSafeArea: true
                    )
                    .id(failure.id)
                }
            }
    }
}
