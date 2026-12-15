import Testing

@testable import Reguerta

@MainActor
@Suite(.timeLimit(.minutes(1)))
struct NotificationSendFailureTests {
    @Test func rejectedSendPreservesDraftAndDismissesWithoutSending() async throws {
        let repository = ReviewControlledNotificationWriteRepository()
        let viewModel = makeSafetyViewModel(
            member: safetyMember(roles: [.member, .admin]),
            notificationRepository: repository
        )
        let draft = NotificationDraft(title: "Delivery notice", body: "Check the schedule.", audience: .producers)
        try #require(viewModel.startCreatingNotification())
        viewModel.updateNotificationDraft { $0 = draft }

        let send = Task { await viewModel.sendNotification() }
        await repository.waitForSendCount(1)
        await repository.completeSend(0, with: .failure(.unavailable(resource: "notificationEvents")))
        #expect(await send.value == false)

        let failureID = try #require(viewModel.pendingNotificationSendFailureID)
        #expect(viewModel.notificationDraft == draft)
        #expect(viewModel.notificationsFeed.isEmpty)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(!viewModel.isNotificationSendConfirmationPresented)
        #expect(!viewModel.isSendingNotification)

        viewModel.dismissNotificationSendFailure(id: failureID)
        #expect(viewModel.pendingNotificationSendFailureID == nil)
        #expect(viewModel.notificationDraft == draft)
        #expect(await repository.sendCount() == 1)
    }
}
