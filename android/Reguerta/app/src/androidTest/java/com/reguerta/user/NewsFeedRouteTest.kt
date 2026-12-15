package com.reguerta.user

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reguerta.user.domain.news.NewsArticle
import com.reguerta.user.presentation.news.NewsFeedRoute
import com.reguerta.user.ui.theme.ReguertaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NewsFeedRouteTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun adminNewsFeedShowsMetadataIconActionsAndCreateAction() {
        composeRule.setContent {
            ReguertaTheme {
                NewsFeedRoute(
                    articles = listOf(newsArticle(active = false)),
                    isLoading = false,
                    isAdmin = true,
                    onCreateNews = {},
                    onEditNews = {},
                    onRequestNewsVisibilityChange = {},
                    onRequestDeleteNews = {},
                )
            }
        }

        composeRule.onNodeWithText("Published by Ana Admin").assertIsDisplayed()
        composeRule.onNodeWithText("Archived").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Edit news").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Restore article").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete news").assertIsDisplayed()
        composeRule.onNodeWithText("New news").assertIsDisplayed()
    }

    @Test
    fun memberNewsFeedHidesAdminActions() {
        composeRule.setContent {
            ReguertaTheme {
                NewsFeedRoute(
                    articles = listOf(newsArticle()),
                    isLoading = false,
                    isAdmin = false,
                    onCreateNews = {},
                    onEditNews = {},
                    onRequestNewsVisibilityChange = {},
                    onRequestDeleteNews = {},
                )
            }
        }

        composeRule.onAllNodesWithContentDescription("Edit news").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Archive article").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Delete news").assertCountEquals(0)
        composeRule.onAllNodesWithText("New news").assertCountEquals(0)
    }

    @Test
    fun refreshKeepsLoadedNewsVisibleWithoutEnablingItsActions() {
        val article = newsArticle(active = false)
        var articles by mutableStateOf(emptyList<NewsArticle>())
        var isLoading by mutableStateOf(true)
        composeRule.setContent {
            ReguertaTheme {
                NewsFeedRoute(
                    articles = articles,
                    isLoading = isLoading,
                    isAdmin = true,
                    onCreateNews = {},
                    onEditNews = {},
                    onRequestNewsVisibilityChange = {},
                    onRequestDeleteNews = {},
                )
            }
        }

        composeRule.onNodeWithText("Loading news…").assertIsDisplayed()
        composeRule.runOnIdle {
            articles = listOf(article)
            isLoading = false
        }
        composeRule.onNodeWithContentDescription("Edit news").assertIsEnabled()

        composeRule.runOnIdle { isLoading = true }
        composeRule.onNodeWithText(article.title).assertIsDisplayed()
        composeRule.onAllNodesWithText("Loading news…").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Edit news").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Restore article").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Delete news").assertIsNotEnabled()
        composeRule.onNodeWithText("New news").assertIsEnabled()

        composeRule.runOnIdle { isLoading = false }
        composeRule.onNodeWithContentDescription("Edit news").assertIsEnabled()
    }

    private fun newsArticle(active: Boolean = true): NewsArticle =
        NewsArticle(
            id = "news_1",
            title = "Assembly update",
            body = "Remember to bring crates.",
            active = active,
            publishedBy = "Ana Admin",
            publishedAtMillis = 1_000,
            urlImage = null,
        )
}
