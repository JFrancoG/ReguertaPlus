import Testing

@testable import Reguerta

@MainActor
struct NewsSaveFailureTests {
    @Test(arguments: [false, true])
    func rejectedNewsSaveKeepsDraftAndClosesWithoutWriting(isEditing: Bool) async throws {
        let repository = ReviewControlledNewsWriteRepository()
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.member, .admin]), newsRepository: repository)
        let initialArticles = isEditing ? [safetyNewsArticle(id: "published")] : []
        viewModel.newsFeed = initialArticles
        if let edited = initialArticles.first {
            #expect(viewModel.startEditingNews(newsId: edited.id))
            viewModel.updateNewsDraft { $0.title = "Updated draft" }
        } else {
            #expect(viewModel.startCreatingNews())
            viewModel.updateNewsDraft {
                $0.title = "New draft"
                $0.body = "Body"
            }
        }
        let draft = viewModel.newsDraft
        let save = Task { await viewModel.saveNews() }
        await repository.waitForUpsertCount(1)
        await repository.completeUpsert(0, with: .failure(.unavailable(resource: "news")))
        #expect(await save.value == false)

        let failureID = try #require(viewModel.pendingNewsSaveFailureID)
        #expect(viewModel.newsDraft == draft)
        #expect(viewModel.newsFeed == initialArticles)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.newsSaveDialog == .failure(failureID))
        viewModel.dismissNewsSaveFailure(id: failureID)
        #expect(await repository.upsertCount() == 1)
        #expect(viewModel.newsSaveDialog == nil)
        #expect(viewModel.isSavingNews == false)
        #expect(viewModel.newsDraft == draft)
        #expect(viewModel.editingNewsId == initialArticles.first?.id)
    }

    @Test func failureAfterLeavingNewsEditorDoesNotPresentOnTheNextVisit() async {
        let repository = ReviewControlledNewsWriteRepository()
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.member, .admin]), newsRepository: repository)
        #expect(viewModel.startCreatingNews())
        viewModel.updateNewsDraft {
            $0.title = "Draft before returning to News"
            $0.body = "Changes remain local"
        }
        let draft = viewModel.newsDraft
        let save = Task { await viewModel.saveNews() }
        await repository.waitForUpsertCount(1)
        viewModel.leaveNewsSaveFailureRoute()
        await repository.completeUpsert(0, with: .failure(.unavailable(resource: "news")))
        #expect(await save.value == false)
        #expect(viewModel.newsDraft == draft)
        #expect(viewModel.newsSaveDialog == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.isSavingNews == false)
    }
}
