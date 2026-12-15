package com.reguerta.user.domain.news

import com.reguerta.user.domain.access.Member

interface NewsRepository {
    suspend fun getNewsFor(member: Member): List<NewsArticle>

    /**
     * With [preserveVisibility], updates an existing article without writing its publication state.
     * The returned publication state can reflect the caller's last known value until the next read.
     */
    suspend fun upsertNews(article: NewsArticle, preserveVisibility: Boolean = false): NewsArticle

    /** Changes only the publication state and fails if the article no longer exists. */
    suspend fun setNewsActive(newsId: String, active: Boolean)

    suspend fun deleteNews(newsId: String): Boolean
}
