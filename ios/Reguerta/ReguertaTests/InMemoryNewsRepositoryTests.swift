import Testing

@testable import Reguerta

struct InMemoryNewsRepositoryTests {
    @Test func archiveAndRestorePreserveContentAndAllowEditsWithoutChangingVisibility() async throws {
        let admin = newsTestMember(id: "admin", roles: [.member, .admin])
        let regular = newsTestMember(id: "member", roles: [.member])
        let original = NewsArticle(
            id: "visibility",
            title: "Community update",
            body: "The next meeting is on Saturday.",
            active: true,
            publishedBy: "Ana Admin",
            publishedAtMillis: 10,
            urlImage: "https://cdn.test/news.jpg"
        )
        let repository = InMemoryNewsRepository(items: [original])
        let edited = NewsArticle(
            id: original.id,
            title: "Updated community news",
            body: "The next meeting is on Sunday.",
            active: true,
            publishedBy: original.publishedBy,
            publishedAtMillis: original.publishedAtMillis,
            urlImage: original.urlImage
        )

        try await repository.setActive(newsId: original.id, active: false, environment: .develop)
        #expect(try await repository.news(visibleTo: regular, environment: .develop).isEmpty)
        let archived = try #require(try await repository.news(visibleTo: admin, environment: .develop).first)
        #expect(!archived.active)
        #expect(archived.id == original.id)
        #expect(archived.title == original.title)
        #expect(archived.body == original.body)
        #expect(archived.publishedBy == original.publishedBy)
        #expect(archived.publishedAtMillis == original.publishedAtMillis)
        #expect(archived.urlImage == original.urlImage)

        let saved = try await repository.upsert(article: edited, environment: .develop, preserveVisibility: true)
        #expect(!saved.active)
        #expect(try await repository.news(visibleTo: regular, environment: .develop).isEmpty)

        try await repository.setActive(newsId: original.id, active: true, environment: .develop)
        #expect(try await repository.news(visibleTo: regular, environment: .develop) == [edited])
    }
}

private func newsTestMember(id: String, roles: Set<MemberRole>) -> Member {
    Member(
        id: id,
        displayName: id,
        normalizedEmail: "\(id)@reguerta.test",
        authUid: "auth_\(id)",
        roles: roles,
        isActive: true,
        producerCatalogEnabled: false
    )
}
