import SwiftUI

extension AccessRootViewModel {
    var isSharedProfileImageSourceDialogVisible: Bool {
        canPresentSharedProfileDialog && sharedProfileViewModel.visibleProfileImageSourceDialog != nil
    }
}

extension View {
    @MainActor
    func sharedProfileImageSourceDialog(viewModel: SharedProfileFeatureViewModel, isActive: Bool) -> some View {
        let request = isActive ? viewModel.visibleProfileImageSourceDialog : nil
        return allowsHitTesting(request == nil)
            .disabled(request != nil)
            .accessibilityHidden(request != nil)
            .overlay {
                if let request {
                    let dismiss = { viewModel.dismissProfileImageSourceDialog(id: request.id) }
                    reguertaDialog(
                        type: .info,
                        title: l10n(AccessL10nKey.imageSourceDialogTitle),
                        message: l10n(AccessL10nKey.imageSourceDialogMessage),
                        primaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.imageSourceActionGallery),
                            accessibilityIdentifier: "profile.image.source.gallery"
                        ) {
                            viewModel.chooseProfileImageSource(.gallery, id: request.id)
                        },
                        secondaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.imageSourceActionCamera),
                            accessibilityIdentifier: "profile.image.source.camera"
                        ) {
                            viewModel.chooseProfileImageSource(.camera, id: request.id)
                        },
                        keepsSecondaryActionFirst: true,
                        keepsContentInsideSafeArea: true,
                        onDismiss: dismiss
                    )
                    .accessibilityAction(.escape, dismiss)
                    .id(request.id)
                }
            }
    }
}
