import SwiftUI

extension AccessRootViewModel {
    var canPresentSharedProfileDialog: Bool {
        isHomeRoute && homeDestination == .profile && !isHomeDrawerPresented && !showsHomeSignOutDialog
    }
}

extension SharedProfileFeatureViewModel {
    var profileEditHeaderAction: ReguertaHeaderAction? {
        guard let ownership = ownProfileDetailOwnership, selectedDetailProfile != nil else { return nil }
        return ReguertaHeaderAction(
            systemImageName: "pencil",
            accessibilityLabel: .localized(AccessL10nKey.profileSharedActionEdit),
            accessibilityIdentifier: "profile.detail.edit",
            isEnabled: canChangeOwnProfileFromDetail
        ) { [weak self] in
            self?.editOwnProfile(ownership: ownership)
        }
    }

    var profileDeleteHeaderAction: ReguertaHeaderAction? {
        guard let ownership = ownProfileDetailOwnership, selectedDetailProfile != nil else { return nil }
        return ReguertaHeaderAction(
            systemImageName: "trash",
            accessibilityLabel: .localized(AccessL10nKey.profileSharedActionDelete),
            accessibilityIdentifier: "profile.detail.delete",
            isEnabled: canChangeOwnProfileFromDetail
        ) { [weak self] in
            self?.requestProfileDeletion(ownership: ownership)
        }
    }
}

extension View {
    @MainActor
    func sharedProfileDeletionConfirmation(viewModel: SharedProfileFeatureViewModel, isActive: Bool) -> some View {
        let request = isActive ? viewModel.visibleProfileDeletion : nil
        return allowsHitTesting(request == nil)
            .disabled(request != nil)
            .accessibilityHidden(request != nil)
            .overlay {
                if let request {
                    let cancel = { viewModel.cancelProfileDeletion(id: request.id) }
                    reguertaDialog(
                        type: .error,
                        title: l10n(AccessL10nKey.profileSharedDeleteTitle),
                        message: l10n(AccessL10nKey.profileSharedDeleteMessage),
                        primaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.profileSharedDeleteConfirm),
                            accessibilityIdentifier: "profile.delete.confirm",
                            isEnabled: viewModel.canChangeOwnProfileFromDetail
                        ) {
                            Task { await viewModel.confirmProfileDeletion(id: request.id) }
                        },
                        secondaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.commonActionCancel),
                            accessibilityIdentifier: "profile.delete.cancel",
                            action: cancel
                        ),
                        keepsSecondaryActionFirst: true,
                        keepsContentInsideSafeArea: true,
                        onDismiss: cancel
                    )
                    .accessibilityAction(.escape, cancel)
                    .id(request.id)
                }
            }
    }
}
