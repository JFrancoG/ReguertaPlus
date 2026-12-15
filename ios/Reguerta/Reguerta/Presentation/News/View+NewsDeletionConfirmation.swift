import SwiftUI

extension View {
    @MainActor
    func newsDeletionConfirmation(
        viewModel: NewsNotificationsFeatureViewModel,
        isActive: @escaping @MainActor (Bool) -> Bool,
        onDeleted: @escaping @MainActor (NewsNotificationsFeatureViewModel.NewsDeletionOwnership) -> Void
    ) -> some View {
        let request = viewModel.pendingNewsDeletion.flatMap {
            isActive($0.editor != nil) && viewModel.isCurrentNewsDeletion($0) ? $0 : nil
        }
        let article = request.flatMap { deletion in viewModel.newsFeed.first { $0.id == deletion.newsID } }
        let showsConfirmation = article != nil
        return allowsHitTesting(!showsConfirmation)
            .disabled(showsConfirmation)
            .accessibilityHidden(showsConfirmation)
            .overlay {
                if let request, let article {
                    newsDeletionDialog(article: article, request: request, viewModel: viewModel) {
                        guard isActive(request.editor != nil), await viewModel.confirmNewsDeletion(request) else {
                            return
                        }
                        onDeleted(request)
                    }
                }
            }
    }

    @MainActor
    private func newsDeletionDialog(
        article: NewsArticle,
        request: NewsNotificationsFeatureViewModel.NewsDeletionOwnership,
        viewModel: NewsNotificationsFeatureViewModel,
        confirm: @escaping @MainActor () async -> Void
    ) -> some View {
        let canAct = viewModel.canManageSavedNews
        let cancel = {
            guard viewModel.activeNewsMutationOperationId == nil else { return }
            viewModel.clearPendingNewsDeletion(request)
        }
        return reguertaDialog(
            type: .error,
            title: l10n(AccessL10nKey.newsDeleteDialogTitle),
            message: l10n(AccessL10nKey.newsDeleteDialogMessage, article.title),
            primaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.newsDeleteActionConfirm),
                accessibilityIdentifier: "news.delete.confirm",
                isEnabled: canAct
            ) {
                Task { await confirm() }
            },
            secondaryAction: ReguertaDialogAction(
                title: l10n(AccessL10nKey.newsDeleteActionCancel),
                accessibilityIdentifier: "news.delete.cancel",
                isEnabled: viewModel.activeNewsMutationOperationId == nil,
                action: cancel
            ),
            dismissible: viewModel.activeNewsMutationOperationId == nil,
            onDismiss: cancel
        )
        .accessibilityAction(.escape, cancel)
        .id(request.revision)
    }
}
