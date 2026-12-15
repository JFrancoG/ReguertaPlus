import Testing

@testable import Reguerta

@MainActor
@Suite(.timeLimit(.minutes(1)))
struct NewsLoadFailureTests {
    @Test func listFailureKeepsCachedNewsAndDismissesWithoutGlobalFeedback() async throws {
        let repository = ControlledNewsRepository()
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.member, .admin]), newsRepository: repository)
        let cached = safetyNewsArticle(id: "cached")
        viewModel.newsFeed = [cached]
        let visitID = try #require(viewModel.beginNewsListVisit())
        let failedLoad = Task { await viewModel.refreshNews(listVisitID: visitID) }
        await repository.waitForReadCount(1)
        await repository.completeRead(0, with: .failure(.unavailable(resource: "news")))
        await failedLoad.value

        let failureID = try #require(viewModel.pendingNewsLoadFailureID)
        #expect(viewModel.newsLoadDialog == .loadFailure(failureID))
        #expect(viewModel.newsFeed == [cached])
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.isLoadingNews == false)

        viewModel.dismissNewsLoadFailure(id: failureID)
        #expect(viewModel.newsLoadDialog == nil)
        #expect(viewModel.newsFeed == [cached])
        #expect(viewModel.isLoadingNews == false)
    }

    @Test func abandonedListFailureIsSilentAndBackgroundFailureStillUsesGlobalFeedback() async throws {
        let repository = ControlledNewsRepository()
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.member, .admin]), newsRepository: repository)
        let oldVisit = try #require(viewModel.beginNewsListVisit())
        let abandoned = Task { await viewModel.refreshNews(listVisitID: oldVisit) }
        await repository.waitForReadCount(1)
        viewModel.leaveNewsListRoute()
        _ = try #require(viewModel.beginNewsListVisit())
        await repository.completeRead(0, with: .failure(.unavailable(resource: "news")))
        await abandoned.value
        #expect(viewModel.newsLoadDialog == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)

        let background = Task { await viewModel.refreshNews() }
        await repository.waitForReadCount(2)
        await repository.completeRead(1, with: .failure(.unavailable(resource: "news")))
        await background.value
        #expect(viewModel.newsLoadDialog == nil)
        #expect(viewModel.feedbackCenter.messageKey == AccessL10nKey.feedbackUnableLoadData)
    }
}
