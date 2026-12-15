import Foundation

struct NewsPublicationChange {
    let id = UUID()
    let article: NewsArticle
    let context: NewsNotificationsFeatureViewModel.SessionContext
    let editor: NewsNotificationsFeatureViewModel.NewsMutationEditorOwnership?
    let routeRevision: UInt64
}

struct NewsPublicationFeedback {
    enum Outcome: Equatable {
        case archived
        case archiveFailed
        case restored
        case restorationFailed
    }

    let change: NewsPublicationChange
    let outcome: Outcome
}

extension NewsNotificationsFeatureViewModel {
    var editedNewsArticle: NewsArticle? {
        guard let editingNewsId else { return nil }
        return newsFeed.first { $0.id == editingNewsId }
    }

    var canManageSavedNews: Bool {
        canPublishNews && !isSavingNews && !isUploadingNewsImage &&
            activeNewsMutationOperationId == nil && pendingNewsSaveConfirmation == nil &&
            pendingNewsPublicationFeedback == nil && pendingNewsDeletionFeedback == nil &&
            pendingNewsImageUploadFailure == nil
    }

    var newsPublicationConfirmation: NewsPublicationChange? {
        guard let pendingNewsPublicationChange, isCurrentNewsPublicationChange(pendingNewsPublicationChange) else {
            return nil
        }
        return pendingNewsPublicationChange
    }

    func requestNewsPublicationChange() {
        guard let editingNewsId else { return }
        requestNewsPublicationChange(newsId: editingNewsId, fromEditor: true)
    }

    func requestNewsPublicationChange(newsId: String, fromEditor: Bool = false) {
        guard let context = captureAuthorizedSessionContext(), context.canPublishNews,
              canManageSavedNews, pendingNewsDeletion == nil, !fromEditor || editingNewsId == newsId,
              let article = newsFeed.first(where: { $0.id == newsId }) else { return }
        pendingNewsPublicationChange = NewsPublicationChange(
            article: article,
            context: context,
            editor: fromEditor ? captureNewsMutationEditorOwnership() : nil,
            routeRevision: newsFeedbackRouteRevision
        )
    }

    func cancelNewsPublicationChange(id: UUID) {
        guard pendingNewsPublicationChange?.id == id else { return }
        pendingNewsPublicationChange = nil
    }

    func invalidateNewsPublicationChangeIfStale() {
        guard let pendingNewsPublicationChange, !isCurrentNewsPublicationChange(pendingNewsPublicationChange) else {
            return
        }
        self.pendingNewsPublicationChange = nil
    }

    func dismissNewsPublicationFeedback(id: UUID) {
        guard pendingNewsPublicationFeedback?.change.id == id else { return }
        pendingNewsPublicationFeedback = nil
    }

    func ownsNewsPublicationFeedback(_ change: NewsPublicationChange) -> Bool {
        change.routeRevision == newsFeedbackRouteRevision && isCurrentSession(change.context) &&
            (change.editor.map(ownsNewsEditor) ?? true)
    }

    func confirmNewsPublicationChange(id: UUID) async {
        guard let change = pendingNewsPublicationChange, change.id == id else { return }
        pendingNewsPublicationChange = nil
        guard canManageSavedNews, isCurrentNewsPublicationChange(change),
              let operationId = beginNewsMutationOperation(isSaving: true) else { return }
        defer { finishNewsMutationOperation(operationId) }

        let active = !change.article.active
        do {
            try await newsRepository.setActive(
                newsId: change.article.id,
                active: active,
                environment: change.context.environment
            )
            try Task.checkCancellation()
        } catch is CancellationError {
            return
        } catch {
            guard isCurrentNewsMutation(operationId, context: change.context) else { return }
            showPublicationFeedback(change, succeeded: false)
            return
        }

        guard isCurrentNewsMutation(operationId, context: change.context) else { return }
        invalidateNewsRefreshForConfirmedMutation()
        if let latest = newsFeed.first(where: { $0.id == change.article.id }) {
            upsertConfirmedNews(latest.withActive(active), member: change.context.session.member)
        }
        var convergenceEditor = change.editor
        if let editor = change.editor, ownsNewsEditor(editor) {
            updateNewsDraft { $0.active = active }
            convergenceEditor = captureNewsMutationEditorOwnership()
        }
        showPublicationFeedback(change, succeeded: true)
        scheduleNewsConvergence(feedbackOwnership: convergenceEditor.map { .editor($0) })
    }

    private func showPublicationFeedback(_ change: NewsPublicationChange, succeeded: Bool) {
        guard !Task.isCancelled, ownsNewsPublicationFeedback(change) else { return }
        let outcome: NewsPublicationFeedback.Outcome = if change.article.active {
            succeeded ? .archived : .archiveFailed
        } else {
            succeeded ? .restored : .restorationFailed
        }
        pendingNewsPublicationFeedback = NewsPublicationFeedback(change: change, outcome: outcome)
    }

    private func isCurrentNewsPublicationChange(_ change: NewsPublicationChange) -> Bool {
        change.routeRevision == newsFeedbackRouteRevision && isCurrentSession(change.context) &&
            (change.editor.map(isCurrentNewsMutationEditor) ?? true) &&
            newsFeed.first(where: { $0.id == change.article.id })?.active == change.article.active
    }
}
