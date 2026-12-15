package com.reguerta.user.data.news

import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.MemberRole
import com.reguerta.user.domain.news.NewsArticle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class InMemoryNewsRepositoryTest {
    @Test
    fun `archiving preserves content and a stale edit cannot republish the article`() = runTest {
        val repository = InMemoryNewsRepository()
        val regular = Member(
            id = "member",
            displayName = "Member",
            normalizedEmail = "member@reguerta.test",
            authUid = "auth_member",
            roles = setOf(MemberRole.MEMBER),
            isActive = true,
            producerCatalogEnabled = false,
        )
        val admin = regular.copy(
            id = "admin",
            displayName = "Ana Admin",
            roles = setOf(MemberRole.MEMBER, MemberRole.ADMIN),
        )
        val original = NewsArticle(
            id = "visibility",
            title = "Community update",
            body = "The next meeting is on Saturday.",
            active = true,
            publishedBy = admin.displayName,
            publishedAtMillis = 10,
            urlImage = "https://cdn.test/news.jpg",
        )
        val edited = original.copy(title = "Updated community news", body = "The next meeting is on Sunday.")
        repository.upsertNews(original)

        repository.setNewsActive(original.id, active = false)
        assertNull(repository.getNewsFor(regular).firstOrNull { it.id == original.id })
        assertEquals(original.copy(active = false), repository.getNewsFor(admin).first { it.id == original.id })

        assertFalse(repository.upsertNews(edited, preserveVisibility = true).active)
        assertNull(repository.getNewsFor(regular).firstOrNull { it.id == original.id })

        repository.setNewsActive(original.id, active = true)
        assertEquals(edited, repository.getNewsFor(regular).first { it.id == original.id })
    }
}
