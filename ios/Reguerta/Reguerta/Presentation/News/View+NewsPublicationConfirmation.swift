import SwiftUI

extension NewsNotificationsFeatureViewModel {
    var newsPublicationHeaderAction: ReguertaHeaderAction? {
        guard canPublishNews, let article = editedNewsArticle else { return nil }
        let editor = captureNewsMutationEditorOwnership()
        return ReguertaHeaderAction(
            systemImageName: article.active ? "archivebox" : "arrow.uturn.backward",
            accessibilityLabel: .localized(
                article.active ? AccessL10nKey.newsArchiveTitle : AccessL10nKey.newsRestoreTitle
            ),
            accessibilityIdentifier: "news.editor.publicationButton",
            isEnabled: canManageSavedNews,
            isArchiveAction: article.active,
            action: { [weak self] in
                guard let self, ownsNewsEditor(editor) else { return }
                requestNewsPublicationChange()
            }
        )
    }

    var newsDeletionAction: ReguertaHeaderAction? {
        guard canPublishNews, let article = editedNewsArticle else { return nil }
        let editor = captureNewsMutationEditorOwnership()
        return ReguertaHeaderAction(
            systemImageName: "trash",
            accessibilityLabel: .localized(AccessL10nKey.newsDeleteAction),
            accessibilityIdentifier: "news.editor.deleteButton",
            isEnabled: canManageSavedNews,
            action: { [weak self] in
                guard let self, ownsNewsEditor(editor) else { return }
                requestNewsDeletion(newsId: article.id, fromEditor: true)
            }
        )
    }
}

extension View {
    @MainActor
    func newsPublicationConfirmation(
        viewModel: NewsNotificationsFeatureViewModel,
        isActive: @escaping @MainActor (Bool) -> Bool
    ) -> some View {
        let confirmation = viewModel.newsPublicationConfirmation.flatMap { isActive($0.editor != nil) ? $0 : nil }
        let showsConfirmation = confirmation != nil
        return allowsHitTesting(!showsConfirmation)
            .disabled(showsConfirmation)
            .accessibilityHidden(showsConfirmation)
            .overlay {
                if let confirmation {
                    let isArchiving = confirmation.article.active
                    let messageKey = isArchiving ? AccessL10nKey.newsArchiveMessage : AccessL10nKey.newsRestoreMessage
                    let actionKey = isArchiving ? AccessL10nKey.newsArchiveAction : AccessL10nKey.newsRestoreAction
                    let cancel = { viewModel.cancelNewsPublicationChange(id: confirmation.id) }
                    reguertaDialog(
                        type: isArchiving ? .error : .info,
                        title: l10n(isArchiving ? AccessL10nKey.newsArchiveTitle : AccessL10nKey.newsRestoreTitle),
                        message: l10n(messageKey),
                        primaryAction: ReguertaDialogAction(
                            title: l10n(actionKey),
                            accessibilityIdentifier: "news.editor.publicationConfirm",
                            buttonVariant: isArchiving ? .archive : nil
                        ) {
                            Task {
                                guard isActive(confirmation.editor != nil) else { return }
                                await viewModel.confirmNewsPublicationChange(id: confirmation.id)
                            }
                        },
                        secondaryAction: ReguertaDialogAction(
                            title: l10n(AccessL10nKey.commonActionCancel),
                            accessibilityIdentifier: "news.editor.publicationCancel",
                            action: cancel
                        ),
                        keepsSecondaryActionFirst: true,
                        keepsContentInsideSafeArea: true,
                        onDismiss: cancel
                    )
                    .accessibilityAction(.escape, cancel)
                    .id(confirmation.id)
                }
            }
    }
}
