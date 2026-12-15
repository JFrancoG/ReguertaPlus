import SwiftUI

extension View {
    @MainActor
    func sharedProfileFeedbackDialog(viewModel: SharedProfileFeatureViewModel, isActive: Bool) -> some View {
        let dialog = isActive ? viewModel.visibleProfileFeedbackDialog : nil
        return allowsHitTesting(dialog == nil)
            .disabled(dialog != nil)
            .accessibilityHidden(dialog != nil)
            .overlay {
                if let dialog {
                    let presentation = dialog.outcome.presentation
                    let allowsPassiveDismissal = presentation.type == .info
                    let dismiss = { viewModel.dismissProfileFeedbackDialog(id: dialog.id) }
                    let content = reguertaDialog(
                        type: presentation.type,
                        title: l10n(presentation.titleKey),
                        message: l10n(presentation.messageKey),
                        primaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.commonAccept),
                            accessibilityIdentifier: presentation.acceptID,
                            action: dismiss
                        ),
                        keepsContentInsideSafeArea: true,
                        onDismiss: allowsPassiveDismissal ? dismiss : nil
                    )
                    Group {
                        if allowsPassiveDismissal {
                            content.accessibilityAction(.escape, dismiss)
                        } else {
                            content
                        }
                    }
                    .id(dialog.id)
                }
            }
    }
}

private struct SharedProfileDialogPresentation {
    let type: ReguertaDialogType
    let titleKey: String
    let messageKey: String
    let acceptID: String
}

private extension SharedProfileFeedbackDialog.Outcome {
    var presentation: SharedProfileDialogPresentation {
        switch self {
        case .saved:
            SharedProfileDialogPresentation(
                type: .info,
                titleKey: AccessL10nKey.profileSharedSavedDialogTitle,
                messageKey: AccessL10nKey.profileSharedSavedDialogMessage,
                acceptID: "profile.success.accept"
            )
        case .deleted:
            SharedProfileDialogPresentation(
                type: .info,
                titleKey: AccessL10nKey.profileSharedDeletedDialogTitle,
                messageKey: AccessL10nKey.feedbackSharedProfileDeleted,
                acceptID: "profile.success.accept"
            )
        case .loadFailed:
            SharedProfileDialogPresentation(
                type: .error,
                titleKey: AccessL10nKey.feedbackLoadFailureTitle,
                messageKey: AccessL10nKey.feedbackUnableLoadData,
                acceptID: "profile.load.failure.accept"
            )
        case .saveFailed:
            SharedProfileDialogPresentation(
                type: .error,
                titleKey: AccessL10nKey.profileSharedSaveFailedDialogTitle,
                messageKey: AccessL10nKey.feedbackUnableSaveChanges,
                acceptID: "profile.save.failure.accept"
            )
        case .uploadFailed:
            SharedProfileDialogPresentation(
                type: .error,
                titleKey: AccessL10nKey.profileSharedPhotoUploadFailedTitle,
                messageKey: AccessL10nKey.profileSharedPhotoUploadFailedMessage,
                acceptID: "profile.photo.upload.failure.accept"
            )
        case .deletionFailed:
            SharedProfileDialogPresentation(
                type: .error,
                titleKey: AccessL10nKey.profileSharedDeleteFailedDialogTitle,
                messageKey: AccessL10nKey.feedbackSharedProfileDeleteFailed,
                acceptID: "profile.delete.failure.accept"
            )
        }
    }
}

extension AccessRootViewModel {
    var hidesGlobalFeedbackForSharedProfileDialog: Bool {
        guard canPresentSharedProfileDialog, let dialog = sharedProfileViewModel.visibleProfileFeedbackDialog else {
            return false
        }
        switch dialog.outcome {
        case .loadFailed, .uploadFailed: return true
        default: return false
        }
    }
}
