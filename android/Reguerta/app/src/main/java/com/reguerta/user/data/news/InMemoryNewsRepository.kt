package com.reguerta.user.data.news

import com.reguerta.user.domain.RepositoryErrorKind
import com.reguerta.user.domain.RepositoryException
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.news.NewsArticle
import com.reguerta.user.domain.news.NewsRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InMemoryNewsRepository : NewsRepository {
    private val mutex = Mutex()
    private val news = mutableMapOf(
        "news_welcome_001" to NewsArticle(
            id = "news_welcome_001",
            title = "Bienvenida a La Reguerta",
            body = "Este espacio ya esta preparado para compartir avisos semanales y novedades de la comunidad.",
            active = true,
            publishedBy = "Ana Admin",
            publishedAtMillis = 1_711_849_600_000,
            urlImage = null,
        ),
    )

    override suspend fun getNewsFor(member: Member): List<NewsArticle> = mutex.withLock {
        news.values
            .filter { article -> article.active || member.isAdmin }
            .sortedByDescending { it.publishedAtMillis }
    }

    override suspend fun upsertNews(article: NewsArticle, preserveVisibility: Boolean): NewsArticle = mutex.withLock {
        val persisted = if (preserveVisibility) {
            if (article.id.isBlank()) throw RepositoryException(RepositoryErrorKind.INVALID_DATA, "news")
            val existing = news[article.id]
                ?: throw RepositoryException(RepositoryErrorKind.NOT_FOUND, "news/${article.id}")
            article.copy(active = existing.active)
        } else {
            article
        }
        news[article.id] = persisted
        persisted
    }

    override suspend fun setNewsActive(newsId: String, active: Boolean) = mutex.withLock {
        val article = news[newsId] ?: throw RepositoryException(RepositoryErrorKind.NOT_FOUND, "news/$newsId")
        news[newsId] = article.copy(active = active)
    }

    override suspend fun deleteNews(newsId: String): Boolean = mutex.withLock {
        news.remove(newsId) != null
    }
}
