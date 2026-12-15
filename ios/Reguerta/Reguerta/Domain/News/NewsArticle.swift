import Foundation

struct NewsArticle: Identifiable, Equatable {
    let id: String
    let title: String
    let body: String
    let active: Bool
    let publishedBy: String
    let publishedAtMillis: Int64
    let urlImage: String?

    func withActive(_ active: Bool) -> NewsArticle {
        NewsArticle(
            id: id,
            title: title,
            body: body,
            active: active,
            publishedBy: publishedBy,
            publishedAtMillis: publishedAtMillis,
            urlImage: urlImage
        )
    }
}
