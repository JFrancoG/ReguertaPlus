import Testing

@testable import Reguerta

@MainActor
@Suite(.timeLimit(.minutes(1)))
struct NotificationsInboxLoadingTests {
    @Test(arguments: [false, true])
    func inboxFailureCanRetryWithoutReplacingCachedContentPrematurely(usesCachedNotice: Bool) async {
        let repository = ReviewControlledNotificationRepository()
        let viewModel = makeSafetyViewModel(notificationRepository: repository)
        let cached = usesCachedNotice ? [reviewNotification(id: "cached")] : []
        viewModel.notificationsFeed = cached
        let visitID = viewModel.beginNotificationsInboxVisit()
        let opening = Task { await viewModel.prepareNotificationsRoute(inboxVisitID: visitID) }
        await waitForRead(repository, count: 1)
        #expect(viewModel.isLoadingNotifications)
        #expect(viewModel.notificationsInboxState == .awaitingSnapshot)

        await finishRead(repository, index: 0, with: .failure(.unavailable(resource: "notificationEvents")))
        await opening.value
        guard case let .failed(failedOperationID) = viewModel.notificationsInboxState else {
            Issue.record("The failed inbox read must expose a retry.")
            return
        }
        #expect(viewModel.notificationsFeed == cached)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        viewModel.didDismissPushNotificationPermissionDialogForVisit = true

        let retry = Task { await viewModel.retryNotificationsInboxLoad(failedOperationID: failedOperationID) }
        await waitForRead(repository, count: 2)
        #expect(viewModel.isLoadingNotifications)
        await viewModel.retryNotificationsInboxLoad(failedOperationID: failedOperationID)
        await viewModel.refreshNotifications()
        #expect(await repository.notificationRequestCount() == 2)
        #expect(viewModel.notificationsFeed == cached)

        let acknowledged = usesCachedNotice ? [reviewNotification(id: "fresh")] : []
        await finishRead(repository, index: 1, with: .success(acknowledged))
        await retry.value
        #expect(viewModel.notificationsInboxState == .loaded)
        #expect(viewModel.notificationsFeed == acknowledged)
        #expect(!viewModel.isLoadingNotifications)
        #expect(viewModel.didDismissPushNotificationPermissionDialogForVisit)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test
    func failedReadFromAbandonedInboxDoesNotPublishFeedback() async {
        let repository = ReviewControlledNotificationRepository()
        let viewModel = makeSafetyViewModel(notificationRepository: repository)
        let abandonedID = viewModel.beginNotificationsInboxVisit()
        let abandoned = Task { await viewModel.prepareNotificationsRoute(inboxVisitID: abandonedID) }
        await waitForRead(repository, count: 1)

        viewModel.leaveNotificationsRoute()
        await finishRead(repository, index: 0, with: .failure(.unavailable(resource: "notificationEvents")))
        await abandoned.value
        #expect(viewModel.notificationsInboxState == .awaitingSnapshot)
        #expect(!viewModel.isLoadingNotifications)
        #expect(viewModel.feedbackCenter.messageKey == nil)

        let newID = viewModel.beginNotificationsInboxVisit()
        let reopened = Task { await viewModel.prepareNotificationsRoute(inboxVisitID: newID) }
        await waitForRead(repository, count: 2)
        await finishRead(repository, index: 1, with: .success([]))
        await reopened.value
        #expect(viewModel.notificationsInboxState == .loaded)
        #expect(viewModel.notificationsFeed.isEmpty)
    }

    @Test
    func confirmedSendDoesNotInvalidateAnOwnedInboxRead() async {
        let repository = ReviewControlledNotificationRepository()
        let viewModel = makeSafetyViewModel(
            member: safetyMember(roles: [.member, .admin]),
            notificationRepository: repository
        )
        let visitID = viewModel.beginNotificationsInboxVisit()
        let opening = Task { await viewModel.prepareNotificationsRoute(inboxVisitID: visitID) }
        await waitForRead(repository, count: 1)
        #expect(viewModel.startCreatingNotification())
        viewModel.updateNotificationDraft {
            $0.title = "Sent"
            $0.body = "Body"
        }

        #expect(await viewModel.sendNotification())
        #expect(viewModel.isLoadingNotifications)
        #expect(viewModel.notificationsFeed.map(\.id) == ["sent"])
        await finishRead(repository, index: 0, with: .success([]))
        await opening.value

        #expect(viewModel.notificationsInboxState == .loaded)
        #expect(viewModel.notificationsFeed.map(\.id) == ["sent"])
        #expect(await repository.notificationRequestCount() == 1)
    }

    private func waitForRead(_ repository: ReviewControlledNotificationRepository, count: Int) async {
        await repository.waitForNotificationCount(count)
        await repository.waitForReadIDCount(count)
    }

    private func finishRead(
        _ repository: ReviewControlledNotificationRepository,
        index: Int,
        with result: Result<[NotificationEvent], RepositoryError>
    ) async {
        await repository.completeReadIDs(index, with: .success([]))
        await repository.completeNotification(index, with: result)
    }
}
