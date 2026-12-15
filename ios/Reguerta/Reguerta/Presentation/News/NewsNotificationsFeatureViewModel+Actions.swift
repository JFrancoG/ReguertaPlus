import Foundation

struct NewsDeletionFeedback {
    enum Outcome: Equatable {
        case deleted
        case failed
    }

    let request: NewsNotificationsFeatureViewModel.NewsDeletionOwnership
    let outcome: Outcome
}

extension NewsNotificationsFeatureViewModel {
    func updateNewsDraft(
        _ update: (inout NewsDraft) -> Void
    ) {
        var draft = newsDraft
        update(&draft)
        guard draft != newsDraft else { return }
        newsDraft = draft
        newsDraftRevision &+= 1
        pendingNewsSaveFailureID = nil
    }

    func updateNotificationDraft(
        _ update: (inout NotificationDraft) -> Void
    ) {
        var draft = notificationDraft
        update(&draft)
        guard draft != notificationDraft else { return }
        notificationDraft = draft
        notificationDraftRevision &+= 1
        pendingNotificationSendFailureID = nil
    }

    @discardableResult func startCreatingNews() -> Bool {
        guard let context = captureAuthorizedSessionContext() else { return false }
        guard context.canPublishNews else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminPublishNews)
            return false
        }

        invalidateNewsImageUploadForEditorTransition()
        newsDraft = NewsDraft()
        editingNewsId = nil
        return true
    }

    @discardableResult func startEditingNews(newsId: String) -> Bool {
        guard let context = captureAuthorizedSessionContext() else { return false }
        guard context.canPublishNews else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminEditNews)
            return false
        }
        guard let article = newsFeed.first(where: { $0.id == newsId }) else {
            return false
        }

        invalidateNewsImageUploadForEditorTransition()
        newsDraft = article.toDraft()
        editingNewsId = article.id
        return true
    }

    func clearNewsEditor() {
        invalidateNewsImageUploadForEditorTransition()
        newsDraft = NewsDraft()
        editingNewsId = nil
    }

    @discardableResult func closeNewsSaveConfirmation() -> String? {
        guard let confirmation = pendingNewsSaveConfirmation else { return nil }
        pendingNewsSaveConfirmation = nil
        clearNewsEditor()
        highlightNews(confirmation.newsId)
        return confirmation.newsId
    }

    func dismissNewsSaveFailure(id: UInt64) {
        guard pendingNewsSaveFailureID == id else { return }
        pendingNewsSaveFailureID = nil
    }

    func leaveNewsSaveFailureRoute() {
        newsSaveFailureRouteRevision &+= 1
        pendingNewsSaveFailureID = nil
        leaveNewsFeedbackRoute()
    }

    @discardableResult func startCreatingNotification() -> Bool {
        guard let context = captureAuthorizedSessionContext() else { return false }
        guard context.canSendAdminNotifications else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminSendNotification)
            return false
        }

        invalidateNotificationEditorTransition()
        notificationDraft = NotificationDraft()
        return true
    }

    func clearNotificationEditor() {
        invalidateNotificationEditorTransition()
        notificationDraft = NotificationDraft()
    }

    func closeNotificationSendConfirmation() {
        guard isNotificationSendConfirmationPresented else { return }
        isNotificationSendConfirmationPresented = false
        clearNotificationEditor()
    }

    func dismissNotificationSendFailure(id: UInt64) {
        guard pendingNotificationSendFailureID == id else { return }
        pendingNotificationSendFailureID = nil
    }

    func dismissPushNotificationPermissionDialog() {
        showsPushNotificationPermissionDialog = false
        didDismissPushNotificationPermissionDialogForVisit = true
    }

    func openPushNotificationSettings() {
        showsPushNotificationPermissionDialog = false
        didDismissPushNotificationPermissionDialogForVisit = true
        pushNotificationPermissionProvider.openSettings()
    }

    func requestNewsDeletion(newsId: String, fromEditor: Bool = false) {
        guard let context = captureAuthorizedSessionContext() else { return }
        guard context.canPublishNews else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminDeleteNews)
            return
        }
        guard pendingNewsPublicationChange == nil, !isUploadingNewsImage, pendingNewsSaveConfirmation == nil,
              pendingNewsPublicationFeedback == nil, pendingNewsDeletionFeedback == nil,
              pendingNewsImageUploadFailure == nil,
              newsFeed.contains(where: { $0.id == newsId }), !fromEditor || editingNewsId == newsId else { return }
        newsDeletionRevision &+= 1
        pendingNewsDeletion = NewsDeletionOwnership(
            revision: newsDeletionRevision,
            routeRevision: newsFeedbackRouteRevision,
            newsID: newsId,
            context: context,
            editor: fromEditor ? captureNewsMutationEditorOwnership() : nil
        )
    }

    func clearPendingNewsDeletion(_ ownership: NewsDeletionOwnership? = nil) {
        if let ownership, pendingNewsDeletion != ownership {
            return
        }
        newsDeletionRevision &+= 1
        pendingNewsDeletion = nil
    }

    func saveNews() async -> Bool {
        guard let context = captureAuthorizedSessionContext() else { return false }
        guard context.canPublishNews else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminPublishNews)
            return false
        }
        let normalizedDraft = newsDraft.normalized
        guard !normalizedDraft.title.isEmpty, !normalizedDraft.body.isEmpty else {
            feedbackCenter.show(AccessL10nKey.feedbackNewsTitleBodyRequired)
            return false
        }
        guard pendingNewsSaveFailureID == nil, pendingNewsPublicationFeedback == nil,
              pendingNewsDeletionFeedback == nil, pendingNewsImageUploadFailure == nil, !isUploadingNewsImage,
              let mutationOperationId = beginNewsMutationOperation(isSaving: true) else {
            return false
        }
        defer { finishNewsMutationOperation(mutationOperationId) }

        let editorOwnership = captureNewsMutationEditorOwnership()
        let failureRouteRevision = newsSaveFailureRouteRevision
        let existing = newsFeed.first(where: { $0.id == editorOwnership.newsID })
        let article = newsArticleForSave(
            draft: normalizedDraft,
            existing: existing,
            editorNewsID: editorOwnership.newsID,
            context: context
        )
        let saved: NewsArticle
        do {
            let target = context.environment
            let isEdit = editorOwnership.newsID != nil
            saved = try await newsRepository.upsert(article: article, environment: target, preserveVisibility: isEdit)
            try Task.checkCancellation()
        } catch is CancellationError {
            return false
        } catch {
            if !Task.isCancelled, newsSaveFailureRouteRevision == failureRouteRevision,
               isCurrentNewsMutation(mutationOperationId, context: context),
               isCurrentNewsMutationEditor(editorOwnership) {
                pendingNewsSaveFailureID = mutationOperationId
            }
            return false
        }
        guard isCurrentNewsMutation(mutationOperationId, context: context) else { return false }

        return applyConfirmedNewsSave(
            saved,
            existing: existing,
            editorOwnership: editorOwnership,
            mutationOperationId: mutationOperationId,
            context: context
        )
    }

    @discardableResult
    func confirmNewsDeletion(_ ownership: NewsDeletionOwnership) async -> Bool {
        guard isCurrentNewsDeletion(ownership), !isUploadingNewsImage,
              newsFeed.contains(where: { $0.id == ownership.newsID }),
              let mutationOperationId = beginNewsMutationOperation(isSaving: false) else {
            return false
        }
        defer { finishNewsMutationOperation(mutationOperationId) }
        let context = ownership.context

        let deleted: Bool
        do {
            deleted = try await newsRepository.delete(newsId: ownership.newsID, environment: context.environment)
            try Task.checkCancellation()
        } catch is CancellationError {
            return false
        } catch {
            guard isCurrentNewsMutation(mutationOperationId, context: context) else { return false }
            showNewsDeletionFeedback(ownership, outcome: .failed)
            return false
        }
        guard isCurrentNewsMutation(mutationOperationId, context: context) else { return false }
        guard deleted else {
            showNewsDeletionFeedback(ownership, outcome: .failed)
            return false
        }

        invalidateNewsRefreshForConfirmedMutation()
        removeConfirmedNews(newsID: ownership.newsID)
        showNewsDeletionFeedback(ownership, outcome: .deleted)
        scheduleNewsConvergence(feedbackOwnership: .deletion(ownership))
        return true
    }

    private func showNewsDeletionFeedback(_ ownership: NewsDeletionOwnership, outcome: NewsDeletionFeedback.Outcome) {
        guard !Task.isCancelled, isCurrentNewsDeletion(ownership) else { return }
        pendingNewsDeletion = nil
        pendingNewsDeletionFeedback = NewsDeletionFeedback(request: ownership, outcome: outcome)
    }

    var isNotificationSendEnabled: Bool {
        !isSendingNotification && notificationDraft.normalizedForSending != nil
    }

    func sendNotification() async -> Bool {
        guard let context = captureAuthorizedSessionContext() else { return false }
        guard context.canSendAdminNotifications else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminSendNotification)
            return false
        }
        guard let normalizedDraft = notificationDraft.normalizedForSending else { return false }
        guard pendingNotificationSendFailureID == nil,
              let mutationOperationId = beginNotificationMutationOperation() else { return false }

        let editorOwnership = captureNotificationMutationEditorOwnership()
        let event = notificationEventForSend(draft: normalizedDraft, context: context)
        let sent: NotificationEvent
        do {
            sent = try await notificationRepository.send(
                event: event,
                environment: context.environment
            )
            try Task.checkCancellation()
        } catch is CancellationError {
            finishNotificationMutationOperation(mutationOperationId)
            return false
        } catch {
            if !Task.isCancelled, isCurrentNotificationMutation(mutationOperationId, context: context),
               isCurrentNotificationMutationEditor(editorOwnership) {
                pendingNotificationSendFailureID = mutationOperationId
            }
            finishNotificationMutationOperation(mutationOperationId)
            return false
        }
        guard isCurrentNotificationMutation(mutationOperationId, context: context) else {
            finishNotificationMutationOperation(mutationOperationId)
            return false
        }

        return applyConfirmedNotificationSend(
            sent,
            editorOwnership: editorOwnership,
            mutationOperationId: mutationOperationId,
            context: context
        )
    }

    func uploadNewsImage(_ imageData: Data) async {
        guard let context = captureAuthorizedSessionContext() else { return }
        guard context.canPublishNews else {
            feedbackCenter.show(AccessL10nKey.feedbackOnlyAdminPublishNews)
            return
        }
        guard canManageSavedNews, pendingNewsPublicationChange == nil, pendingNewsDeletion == nil,
              pendingNewsSaveFailureID == nil else { return }
        let editorRevision = newsEditorRevision
        let editorNewsID = editingNewsId
        let routeRevision = newsFeedbackRouteRevision
        guard let operationId = beginNewsImageUploadOperation() else { return }
        defer {
            finishNewsImageUploadOperation(operationId)
        }
        let entityId = editorNewsID?.isEmpty == false ? editorNewsID : nil
        let request = makeNewsImageUploadRequest(context: context, entityID: entityId)

        do {
            let uploaded = try await imagePipelineManager.processAndUpload(
                imageData: imageData,
                request: request
            )
            try Task.checkCancellation()
            guard newsFeedbackRouteRevision == routeRevision, isCurrentNewsImageUpload(
                operationId,
                editorRevision: editorRevision,
                editorNewsID: editorNewsID,
                context: context
            ) else {
                return
            }
            updateNewsDraft { $0.urlImage = uploaded.downloadURL }
        } catch is CancellationError {
            return
        } catch {
            guard !Task.isCancelled, newsFeedbackRouteRevision == routeRevision, isCurrentNewsImageUpload(
                operationId,
                editorRevision: editorRevision,
                editorNewsID: editorNewsID,
                context: context
            ) else { return }
            pendingNewsImageUploadFailure = NewsImageUploadFailure(
                operationId: operationId,
                routeRevision: routeRevision,
                context: context
            )
        }
    }

    private func makeNewsImageUploadRequest(context: SessionContext, entityID: String?) -> ImageUploadRequest {
        ImageUploadRequest(
            environment: context.environment,
            ownerId: context.memberID,
            namespace: .news,
            entityId: entityID,
            nameHint: newsDraft.title
        )
    }

    func clearNewsImage() {
        updateNewsDraft { draft in
            draft.urlImage = ""
        }
    }

    func reportImageSelectionFailed() {
        feedbackCenter.show(AccessL10nKey.feedbackUnableSaveChanges)
    }

    func reportCameraPermissionDenied() {
        feedbackCenter.show(AccessL10nKey.feedbackCameraPermissionRequired)
    }

    func reportCameraUnavailable() {
        feedbackCenter.show(AccessL10nKey.feedbackCameraUnavailable)
    }

    func highlightNews(_ newsId: String) {
        newsHighlightTask?.cancel()
        highlightedNewsId = newsId
        let clock = newsHighlightClock
        newsHighlightTask = Task { @MainActor [weak self, clock] in
            do {
                try await clock.sleep(.milliseconds(1_600))
                try Task.checkCancellation()
            } catch {
                return
            }
            guard let self, highlightedNewsId == newsId else { return }
            highlightedNewsId = nil
            newsHighlightTask = nil
        }
    }
}
