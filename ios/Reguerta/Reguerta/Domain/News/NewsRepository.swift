import Foundation

protocol NewsRepository: Sendable {
    func news(visibleTo member: Member, environment: SessionEnvironment) async throws -> [NewsArticle]
    func allNews(environment: SessionEnvironment) async throws -> [NewsArticle]
    /// With `preserveVisibility`, updates an existing article without writing its publication state.
    /// The returned publication state can reflect the caller's last known value until the next read.
    func upsert(
        article: NewsArticle,
        environment: SessionEnvironment,
        preserveVisibility: Bool
    ) async throws -> NewsArticle

    /// Changes only the publication state and fails if the article no longer exists.
    func setActive(newsId: String, active: Bool, environment: SessionEnvironment) async throws
    func delete(newsId: String, environment: SessionEnvironment) async throws -> Bool
}

extension NewsRepository {
    func upsert(article: NewsArticle, environment: SessionEnvironment) async throws -> NewsArticle {
        try await upsert(article: article, environment: environment, preserveVisibility: false)
    }
}
