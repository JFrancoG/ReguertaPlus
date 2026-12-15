import SwiftUI

extension View {
    @MainActor
    func productDialogs(
        viewModel: ProductsRouteViewModel,
        isActive: @escaping @MainActor () -> Bool
    ) -> some View {
        let isProductsRoute = isActive()
        let confirmation = isProductsRoute ? viewModel.productArchiveConfirmation : nil
        let archiveFailureID = isProductsRoute ? viewModel.productArchiveFailureID : nil
        let saveFailureID = isProductsRoute ? viewModel.productSaveFailureID : nil
        let photoFailureID = isProductsRoute ? viewModel.productPhotoUploadFailureID : nil
        let saveConfirmation = isProductsRoute ? viewModel.productSaveConfirmation : nil
        let showsDialog = confirmation != nil || archiveFailureID != nil || saveFailureID != nil
            || photoFailureID != nil || saveConfirmation != nil
        return allowsHitTesting(!showsDialog)
            .disabled(showsDialog)
            .accessibilityHidden(showsDialog)
            .overlay {
                if let saveFailureID {
                    productFailureDialog(titleKey: AccessL10nKey.feedbackUnableSaveChanges) {
                        viewModel.dismissProductSaveFailure(id: saveFailureID)
                    }
                    .id(saveFailureID)
                } else if let photoFailureID {
                    productPhotoUploadFailureDialog {
                        guard isActive() else { return }
                        viewModel.dismissProductPhotoUploadFailure(id: photoFailureID)
                    }
                    .id(photoFailureID)
                } else if let archiveFailureID {
                    productFailureDialog(titleKey: AccessL10nKey.productsArchiveFailureTitle) {
                        viewModel.dismissProductArchiveFailure(id: archiveFailureID)
                    }
                    .id(archiveFailureID)
                } else if let saveConfirmation {
                    productSaveDialog(saveConfirmation, viewModel: viewModel, isActive: isActive)
                } else if let confirmation {
                    productArchiveConfirmationDialog(confirmation, viewModel: viewModel, isActive: isActive)
                }
            }
    }

    @MainActor
    private func productArchiveConfirmationDialog(
        _ confirmation: (id: UUID, name: String),
        viewModel: ProductsRouteViewModel,
        isActive: @escaping @MainActor () -> Bool
    ) -> some View {
        let cancel = { viewModel.dismissProductArchive(id: confirmation.id) }
        return reguertaDialog(
            type: .error,
            title: l10n(AccessL10nKey.productsArchiveConfirmTitle),
            message: l10n(AccessL10nKey.productsArchiveConfirmMessage, confirmation.name),
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.productsArchiveConfirmAction),
                accessibilityIdentifier: "products.archive.confirm",
                buttonVariant: .archive
            ) {
                Task {
                    guard isActive() else { return }
                    await viewModel.confirmProductArchive(id: confirmation.id)
                }
            },
            secondaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.commonActionCancel),
                accessibilityIdentifier: "products.archive.cancel",
                action: cancel
            ),
            keepsSecondaryActionFirst: true,
            keepsContentInsideSafeArea: true,
            onDismiss: cancel
        )
        .accessibilityAction(.escape, cancel)
        .id(confirmation.id)
    }

    @MainActor
    private func productSaveDialog(
        _ confirmation: ProductSaveConfirmation,
        viewModel: ProductsRouteViewModel,
        isActive: @escaping @MainActor () -> Bool
    ) -> some View {
        let presentation = switch confirmation.kind {
        case .created:
            (
                title: AccessL10nKey.productsCreationTitle,
                message: AccessL10nKey.productsCreationMessage,
                acceptIdentifier: "products.creation.accept"
            )
        case .updated:
            (
                title: AccessL10nKey.productsUpdateTitle,
                message: AccessL10nKey.productsUpdateMessage,
                acceptIdentifier: "products.update.accept"
            )
        }
        let close = {
            guard isActive() else { return }
            viewModel.acknowledgeProductSave(id: confirmation.id)
        }
        return reguertaDialog(
            type: .info,
            title: l10n(presentation.title),
            message: l10n(presentation.message),
            primaryAction: ReguertaDialogAction(
                title: AccessL10nKey.commonAccept,
                accessibilityIdentifier: presentation.acceptIdentifier,
                action: close
            ),
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, close)
        .id(confirmation.id)
    }

    @MainActor
    private func productFailureDialog(titleKey: String, close: @escaping () -> Void) -> some View {
        reguertaDialog(
            type: .error,
            title: l10n(titleKey),
            message: l10n(AccessL10nKey.productsFailureRetryMessage),
            primaryAction: ReguertaDialogAction(title: AccessL10nKey.commonClose, action: close),
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, close)
    }

    @MainActor
    private func productPhotoUploadFailureDialog(close: @escaping () -> Void) -> some View {
        reguertaDialog(
            type: .error,
            title: l10n(AccessL10nKey.productsPhotoUploadFailureTitle),
            message: l10n(AccessL10nKey.productsPhotoUploadFailureMessage),
            primaryAction: ReguertaDialogAction(
                title: AccessL10nKey.commonAccept,
                accessibilityIdentifier: "products.photoUpload.dismiss",
                action: close
            ),
            keepsContentInsideSafeArea: true
        )
        .accessibilityAction(.escape, close)
    }
}
