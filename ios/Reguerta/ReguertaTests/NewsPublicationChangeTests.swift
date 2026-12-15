import Testing

@testable import Reguerta

@MainActor
struct NewsPublicationChangeTests {
    @Test func archiveAndRestoreOnlyChangeSavedVisibilityAndKeepTheDraft() async throws {
        let original = publicationFixture(active: true)
        let repository = InMemoryNewsRepository(items: [original])
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        try #require(viewModel.startEditingNews(newsId: original.id))
        viewModel.updateNewsDraft {
            $0.title = "Local headline"
            $0.body = "Local body"
            $0.urlImage = "https://cdn.test/draft.jpg"
        }

        viewModel.requestNewsPublicationChange()
        let cancelled = try #require(viewModel.newsPublicationConfirmation)
        viewModel.cancelNewsPublicationChange(id: cancelled.id)
        await viewModel.confirmNewsPublicationChange(id: cancelled.id)
        #expect(await repository.allNews(environment: .develop) == [original])

        viewModel.requestNewsPublicationChange()
        let archive = try #require(viewModel.newsPublicationConfirmation)
        await viewModel.confirmNewsPublicationChange(id: archive.id)
        #expect(await repository.allNews(environment: .develop) == [publicationFixture(active: false)])
        #expect(viewModel.latestNews.isEmpty)
        #expect(viewModel.editingNewsId == original.id)
        #expect(viewModel.newsDraft == localDraft(active: false))
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: true) == .publication(archive.id, outcome: .archived))
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: false) == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.pendingNewsSaveConfirmation == nil)
        viewModel.dismissNewsPublicationFeedback(id: archive.id)
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: true) == nil)
        #expect(viewModel.editingNewsId == original.id && viewModel.newsDraft == localDraft(active: false))

        viewModel.requestNewsPublicationChange()
        let restore = try #require(viewModel.newsPublicationConfirmation)
        await viewModel.confirmNewsPublicationChange(id: restore.id)
        #expect(await repository.allNews(environment: .develop) == [original])
        #expect(viewModel.latestNews == [original])
        #expect(viewModel.newsDraft == localDraft(active: true))
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: true) == .publication(restore.id, outcome: .restored))
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: false) == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        viewModel.dismissNewsPublicationFeedback(id: restore.id)
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: true) == nil)
        #expect(viewModel.editingNewsId == original.id)
        #expect(viewModel.newsDraft == localDraft(active: true))
    }

    @Test func savedVisibilityDriftInvalidatesTheOpenConfirmation() async throws {
        let original = publicationFixture(active: true)
        let repository = InMemoryNewsRepository(items: [original])
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        try #require(viewModel.startEditingNews(newsId: original.id))
        viewModel.requestNewsPublicationChange()
        let confirmation = try #require(viewModel.newsPublicationConfirmation)

        try await repository.setActive(newsId: original.id, active: false, environment: .develop)
        await viewModel.refreshNews()
        #expect(viewModel.newsPublicationConfirmation == nil)
        try await repository.setActive(newsId: original.id, active: true, environment: .develop)
        await viewModel.refreshNews()
        await viewModel.confirmNewsPublicationChange(id: confirmation.id)
        #expect(await repository.allNews(environment: .develop) == [original])
    }

    @Test func listPublicationActionLeavesTheEditorDraftUntouched() async throws {
        let original = publicationFixture(active: true)
        let repository = InMemoryNewsRepository(items: [original])
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        try #require(viewModel.startEditingNews(newsId: original.id))
        viewModel.updateNewsDraft { $0.title = "Unsaved headline" }
        let draft = viewModel.newsDraft

        viewModel.requestNewsPublicationChange(newsId: original.id)
        let archive = try #require(viewModel.newsPublicationConfirmation)
        await viewModel.confirmNewsPublicationChange(id: archive.id)

        #expect(await repository.allNews(environment: .develop) == [publicationFixture(active: false)])
        #expect(viewModel.newsFeed == [publicationFixture(active: false)])
        #expect(viewModel.newsDraft == draft)
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: false) == .publication(archive.id, outcome: .archived))
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: true) == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        viewModel.dismissNewsPublicationFeedback(id: archive.id)
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: false) == nil)
        #expect(viewModel.newsDraft == draft)

        viewModel.requestNewsPublicationChange(newsId: original.id)
        let restore = try #require(viewModel.newsPublicationConfirmation)
        await viewModel.confirmNewsPublicationChange(id: restore.id)

        #expect(await repository.allNews(environment: .develop) == [original])
        #expect(viewModel.newsFeed == [original])
        #expect(viewModel.newsDraft == draft)
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: false) == .publication(restore.id, outcome: .restored))
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: true) == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        viewModel.leaveNewsListRoute()
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: false) == nil)
    }

    @Test(arguments: [false, true], [false, true])
    func restorationResultAfterRouteExitDoesNotReopenDialog(fromEditor: Bool, rejectsWrite: Bool) async throws {
        let archived = publicationFixture(active: false)
        let repository = SuspendedPublicationRepository(article: archived, rejectsFirstWrite: rejectsWrite)
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        if fromEditor {
            try #require(viewModel.startEditingNews(newsId: archived.id))
        }
        viewModel.requestNewsPublicationChange(newsId: archived.id, fromEditor: fromEditor)
        let confirmation = try #require(viewModel.newsPublicationConfirmation)

        let write = Task { await viewModel.confirmNewsPublicationChange(id: confirmation.id) }
        defer {
            write.cancel()
            repository.operation.cancelAll()
        }
        try await repository.operation.waitUntilStarted()
        if fromEditor {
            viewModel.leaveNewsSaveFailureRoute()
        } else {
            viewModel.leaveNewsListRoute()
            _ = viewModel.beginNewsListVisit()
        }
        repository.operation.complete()
        await write.value

        let saved = publicationFixture(active: !rejectsWrite)
        #expect(await repository.allNews(environment: .develop) == [saved])
        #expect(viewModel.newsFeed == [saved])
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: fromEditor) == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }

    @Test(arguments: [false, true], [false, true])
    func failedPublicationPreservesSavedArticleAndAllowsRetry(fromEditor: Bool, initiallyActive: Bool) async throws {
        let original = publicationFixture(active: initiallyActive)
        let repository = SuspendedPublicationRepository(article: original, rejectsFirstWrite: true)
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        if fromEditor {
            try #require(viewModel.startEditingNews(newsId: original.id))
            viewModel.updateNewsDraft { $0 = localDraft(active: initiallyActive) }
        }
        let draft = viewModel.newsDraft
        viewModel.requestNewsPublicationChange(newsId: original.id, fromEditor: fromEditor)
        let failed = try #require(viewModel.newsPublicationConfirmation)

        let write = Task { await viewModel.confirmNewsPublicationChange(id: failed.id) }
        defer {
            write.cancel()
            repository.operation.cancelAll()
        }
        try await repository.operation.waitUntilStarted()
        repository.operation.complete()
        await write.value

        let expectedFailure = NewsFeedbackDialog.publication(
            failed.id,
            outcome: initiallyActive ? .archiveFailed : .restorationFailed
        )
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: fromEditor) == expectedFailure)
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: !fromEditor) == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(viewModel.newsFeed == [original])
        #expect(viewModel.newsDraft == draft)
        viewModel.dismissNewsPublicationFeedback(id: failed.id)
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: fromEditor) == nil)
        #expect(await repository.visibilityWriteAttempts == 1)
        #expect(await repository.allNews(environment: .develop) == [original])
        #expect(viewModel.newsDraft == draft)

        viewModel.requestNewsPublicationChange(newsId: original.id, fromEditor: fromEditor)
        let retry = try #require(viewModel.newsPublicationConfirmation)
        await viewModel.confirmNewsPublicationChange(id: retry.id)
        let expectedSuccess = NewsFeedbackDialog.publication(retry.id, outcome: initiallyActive ? .archived : .restored)
        viewModel.dismissNewsPublicationFeedback(id: failed.id)
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: fromEditor) == expectedSuccess)
        #expect(await repository.visibilityWriteAttempts == 2)
        #expect(await repository.allNews(environment: .develop) == [publicationFixture(active: !initiallyActive)])
    }

    @Test(arguments: [false, true])
    func cancelledPublicationDoesNotPresentFeedback(initiallyActive: Bool) async throws {
        let original = publicationFixture(active: initiallyActive)
        let repository = SuspendedPublicationRepository(article: original)
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        viewModel.requestNewsPublicationChange(newsId: original.id)
        let confirmation = try #require(viewModel.newsPublicationConfirmation)

        let write = Task { await viewModel.confirmNewsPublicationChange(id: confirmation.id) }
        defer {
            write.cancel()
            repository.operation.cancelAll()
        }
        try await repository.operation.waitUntilStarted()
        write.cancel()
        await write.value

        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: false) == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
        #expect(await repository.allNews(environment: .develop) == [original])
    }

    @Test func reopeningNewsCannotConfirmRestorationFromThePreviousVisit() async throws {
        let archived = publicationFixture(active: false)
        let repository = InMemoryNewsRepository(items: [archived])
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        viewModel.requestNewsPublicationChange(newsId: archived.id)
        let confirmation = try #require(viewModel.newsPublicationConfirmation)

        viewModel.leaveNewsListRoute()
        _ = viewModel.beginNewsListVisit()

        #expect(viewModel.newsPublicationConfirmation == nil)
        await viewModel.confirmNewsPublicationChange(id: confirmation.id)
        #expect(await repository.allNews(environment: .develop) == [archived])
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: false) == nil)
    }

    @Test func publicationAcknowledgementKeepsDraftEditsMadeDuringTheWrite() async throws {
        let original = publicationFixture(active: true)
        let repository = SuspendedPublicationRepository(article: original)
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        try #require(viewModel.startEditingNews(newsId: original.id))
        viewModel.requestNewsPublicationChange()
        let confirmation = try #require(viewModel.newsPublicationConfirmation)

        let write = Task { await viewModel.confirmNewsPublicationChange(id: confirmation.id) }
        defer {
            write.cancel()
            repository.operation.cancelAll()
        }
        try await repository.operation.waitUntilStarted()
        viewModel.requestNewsPublicationChange()
        #expect(viewModel.newsPublicationConfirmation == nil)
        viewModel.updateNewsDraft {
            $0.title = "Local headline"
            $0.body = "Local body"
            $0.urlImage = "https://cdn.test/draft.jpg"
        }

        repository.operation.complete()
        await write.value
        #expect(await repository.allNews(environment: .develop) == [publicationFixture(active: false)])
        #expect(viewModel.newsDraft == localDraft(active: false))
    }

    @Test func contentSaveDoesNotReplaceNewerVisibilityWithAStaleAcknowledgement() async throws {
        let original = publicationFixture(active: true)
        let repository = ReviewControlledNewsWriteRepository()
        let admin = safetyMember(roles: [.admin])
        let viewModel = makeSafetyViewModel(member: admin, newsRepository: repository)
        viewModel.applyNewsSnapshot([original], member: admin)
        try #require(viewModel.startEditingNews(newsId: original.id))
        viewModel.updateNewsDraft { $0.title = "Updated headline" }

        let save = Task { await viewModel.saveNews() }
        await repository.waitForUpsertCount(1)
        viewModel.applyNewsSnapshot([publicationFixture(active: false)], member: admin)
        let acknowledgement = NewsArticle(
            id: original.id,
            title: "Updated headline",
            body: original.body,
            active: true,
            publishedBy: admin.displayName,
            publishedAtMillis: original.publishedAtMillis,
            urlImage: original.urlImage
        )
        await repository.completeUpsert(0, with: .success(acknowledgement))

        #expect(await save.value)
        #expect(viewModel.newsDraft.title == "Updated headline")
        #expect(viewModel.newsDraft.active == false)
        #expect(viewModel.newsFeed.first?.active == false)
        #expect(viewModel.latestNews.isEmpty)
    }

    private func localDraft(active: Bool) -> NewsDraft {
        NewsDraft(title: "Local headline", body: "Local body", urlImage: "https://cdn.test/draft.jpg", active: active)
    }

    private func publicationFixture(active: Bool) -> NewsArticle {
        NewsArticle(
            id: "welcome",
            title: "Published headline",
            body: "Published body",
            active: active,
            publishedBy: "Original author",
            publishedAtMillis: 10,
            urlImage: "https://cdn.test/published.jpg"
        )
    }
}

extension NewsPublicationChangeTests {
    @Test(arguments: [false, true], [false, true])
    func archiveResultAfterRouteExitDoesNotReplayFeedback(fromEditor: Bool, rejectsWrite: Bool) async throws {
        let active = publicationFixture(active: true)
        let repository = SuspendedPublicationRepository(article: active, rejectsFirstWrite: rejectsWrite)
        let viewModel = makeSafetyViewModel(member: safetyMember(roles: [.admin]), newsRepository: repository)
        await viewModel.refreshNews()
        if fromEditor {
            try #require(viewModel.startEditingNews(newsId: active.id))
        }
        viewModel.requestNewsPublicationChange(newsId: active.id, fromEditor: fromEditor)
        let confirmation = try #require(viewModel.newsPublicationConfirmation)

        let write = Task { await viewModel.confirmNewsPublicationChange(id: confirmation.id) }
        defer {
            write.cancel()
            repository.operation.cancelAll()
        }
        try await repository.operation.waitUntilStarted()
        if fromEditor {
            viewModel.leaveNewsSaveFailureRoute()
            viewModel.clearNewsEditor()
            try #require(viewModel.startEditingNews(newsId: active.id))
        } else {
            viewModel.leaveNewsListRoute()
            _ = viewModel.beginNewsListVisit()
        }
        repository.operation.complete()
        await write.value

        let saved = publicationFixture(active: rejectsWrite)
        #expect(await repository.allNews(environment: .develop) == [saved])
        #expect(viewModel.newsFeed == [saved])
        #expect(viewModel.newsPublicationFeedbackDialog(fromEditor: fromEditor) == nil)
        #expect(viewModel.feedbackCenter.messageKey == nil)
    }
}

private actor SuspendedPublicationRepository: NewsRepository {
    let operation = SessionRevisionOperation()
    private var article: NewsArticle
    private var rejectsNextWrite: Bool
    private(set) var visibilityWriteAttempts = 0

    init(article: NewsArticle, rejectsFirstWrite: Bool = false) {
        self.article = article
        rejectsNextWrite = rejectsFirstWrite
    }

    func news(visibleTo _: Member, environment _: SessionEnvironment) async -> [NewsArticle] { [article] }
    func allNews(environment _: SessionEnvironment) async -> [NewsArticle] { [article] }

    func upsert(
        article _: NewsArticle,
        environment _: SessionEnvironment,
        preserveVisibility _: Bool
    ) async throws -> NewsArticle {
        throw RepositoryError.unavailable(resource: "news")
    }

    func setActive(newsId: String, active: Bool, environment _: SessionEnvironment) async throws {
        guard newsId == article.id else { throw RepositoryError.unavailable(resource: "news") }
        visibilityWriteAttempts += 1
        try await operation.suspend()
        if rejectsNextWrite {
            rejectsNextWrite = false
            throw RepositoryError.unavailable(resource: "news")
        }
        article = article.withActive(active)
    }

    func delete(newsId _: String, environment _: SessionEnvironment) async -> Bool { false }
}
