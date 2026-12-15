import Foundation

extension NewsNotificationsFeatureViewModel {
    func beginNewsListVisit() -> UUID? {
        guard captureAuthorizedSessionContext() != nil else { return nil }
        let visitID = UUID()
        newsListVisitID = visitID
        pendingNewsLoadFailureID = nil
        return visitID
    }

    func leaveNewsListRoute() {
        newsListVisitID = nil
        pendingNewsLoadFailureID = nil
        leaveNewsFeedbackRoute()
    }

    func leaveNewsFeedbackRoute() {
        newsFeedbackRouteRevision &+= 1
        pendingNewsImageUploadFailure = nil
        if let pendingNewsDeletion { clearPendingNewsDeletion(pendingNewsDeletion) }
        pendingNewsDeletionFeedback = nil
        pendingNewsPublicationFeedback = nil
    }

    func dismissNewsLoadFailure(id: UInt64) {
        guard pendingNewsLoadFailureID == id else { return }
        pendingNewsLoadFailureID = nil
    }

    func beginNotificationsInboxVisit() -> UUID {
        _ = captureAuthorizedSessionContext()
        let visitID = UUID()
        notificationsInboxVisitID = visitID
        notificationsInboxState = .awaitingSnapshot
        return visitID
    }

    func retryNotificationsInboxLoad(failedOperationID: UInt64) async {
        guard let visitID = notificationsInboxVisitID, notificationsInboxState == .failed(failedOperationID),
              !isLoadingNotifications else { return }
        await refreshNotifications(inboxVisitID: visitID, preservesNotificationDetail: true)
        guard notificationsInboxVisitID == visitID, notificationsInboxState == .loaded,
              let eventID = pendingNotificationsInboxPushEventID else { return }
        pendingNotificationsInboxPushEventID = nil
        await openNotificationDetail(eventID: eventID)
    }

    func canStartNotificationsRefresh(_ inboxVisitID: UUID?) -> Bool {
        if let inboxVisitID {
            notificationsInboxVisitID == inboxVisitID
        } else {
            activeNotificationsInboxRefreshOperationID == nil
        }
    }

    func isCurrentNotificationsRefresh(_ operationId: UInt64, context: SessionContext) -> Bool {
        activeNotificationsRefreshOperationId == operationId && isCurrentSession(context)
    }

    func reportNotificationsRefreshFailure(
        operationID: UInt64,
        context: SessionContext,
        inboxVisitID: UUID?,
        failureFeedbackOwnership: NotificationMutationEditorOwnership?
    ) {
        guard !Task.isCancelled, isCurrentNotificationsRefresh(operationID, context: context) else { return }
        if let inboxVisitID {
            guard notificationsInboxVisitID == inboxVisitID else { return }
            notificationsInboxState = .failed(operationID)
        } else if notificationsInboxVisitID == nil,
                  failureFeedbackOwnership.map(isCurrentNotificationMutationEditor(_:)) ?? true {
            feedbackCenter.show(AccessL10nKey.feedbackUnableLoadData)
        }
    }

    func applyNewsSnapshot(_ allNews: [NewsArticle], member: Member) {
        latestNews = Array(allNews.filter(\.active).prefix(3))
        newsFeed = member.canPublishNews ? allNews : allNews.filter(\.active)
        invalidateNewsPublicationChangeIfStale()
        if activeNewsMutationOperationId == nil, let pendingNewsDeletion,
           !newsFeed.contains(where: { $0.id == pendingNewsDeletion.newsID }) {
            clearPendingNewsDeletion(pendingNewsDeletion)
        }
    }

    func applyNotificationsSnapshot(
        _ allNotifications: [NotificationEvent],
        readNotificationIDs: Set<String>,
        member: Member
    ) {
        let serverNotificationIDs = Set(allNotifications.map(\.id))
        pendingConfirmedNotifications = pendingConfirmedNotifications.filter {
            !serverNotificationIDs.contains($0.key) && $0.value.isVisible(to: member)
        }
        var mergedNotifications = allNotifications.filter { $0.isVisible(to: member) }
        let mergedNotificationIDs = Set(mergedNotifications.map(\.id))
        mergedNotifications.append(
            contentsOf: pendingConfirmedNotifications.values.filter {
                !mergedNotificationIDs.contains($0.id)
            }
        )
        notificationsFeed = mergedNotifications.sorted {
            $0.sentAtMillis > $1.sentAtMillis
        }

        pendingConfirmedReadNotificationIds.subtract(readNotificationIDs)
        readNotificationIds = readNotificationIDs.union(
            pendingConfirmedReadNotificationIds
        )
        notificationsStateRevision &+= 1
    }

    func resetNewsFeed() {
        latestNews = []
        newsFeed = []
        isLoadingNews = false
        activeNewsRefreshOperationId = nil
        leaveNewsListRoute()
    }

    func resetNotificationsFeed() {
        clearNotificationShiftDetail()
        notificationsFeed = []
        readNotificationIds = []
        pendingConfirmedNotifications = [:]
        pendingConfirmedReadNotificationIds = []
        notificationsStateRevision &+= 1
        isLoadingNotifications = false
        activeNotificationsRefreshOperationId = nil
        activeNotificationsInboxRefreshOperationID = nil
        notificationsInboxVisitID = nil
        pendingNotificationsInboxPushEventID = nil
        notificationsInboxState = .awaitingSnapshot
        isPushNotificationPermissionActive = true
        showsPushNotificationPermissionDialog = false
        didDismissPushNotificationPermissionDialogForVisit = false
    }

    func leaveNotificationsRoute() {
        activeNotificationsRouteOperationId = nil
        activeNotificationsInboxRefreshOperationID = nil
        notificationsInboxVisitID = nil
        pendingNotificationsInboxPushEventID = nil
        notificationsInboxState = .awaitingSnapshot
        clearNotificationShiftDetail()
    }

    func clearNotificationShiftDetail() {
        notificationDetailFailure = nil
        notificationShiftDetail = nil
        loadingNotificationDetailEventID = nil
        activeNotificationDetailOperationId = nil
    }

    func upsertConfirmedNews(_ article: NewsArticle, member: Member) {
        var snapshot = newsFeed
        snapshot.removeAll { $0.id == article.id }
        snapshot.append(article)
        snapshot.sort { $0.publishedAtMillis > $1.publishedAtMillis }
        applyNewsSnapshot(snapshot, member: member)
    }

    func removeConfirmedNews(newsID: String) {
        newsFeed.removeAll { $0.id == newsID }
        latestNews = Array(
            newsFeed
                .filter(\.active)
                .sorted { $0.publishedAtMillis > $1.publishedAtMillis }
                .prefix(3)
        )
    }

    @discardableResult func upsertConfirmedNotification(_ event: NotificationEvent, member: Member) -> Bool {
        notificationsFeed.removeAll { $0.id == event.id }
        guard event.isVisible(to: member) else {
            pendingConfirmedNotifications[event.id] = nil
            notificationsStateRevision &+= 1
            return false
        }
        pendingConfirmedNotifications[event.id] = event
        notificationsFeed.append(event)
        notificationsFeed.sort { $0.sentAtMillis > $1.sentAtMillis }
        notificationsStateRevision &+= 1
        return true
    }
}
