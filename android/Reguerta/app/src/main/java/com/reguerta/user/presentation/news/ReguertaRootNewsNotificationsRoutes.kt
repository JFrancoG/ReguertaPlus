package com.reguerta.user.presentation.news

import com.reguerta.user.presentation.root.NewsDraft
import com.reguerta.user.presentation.root.NewsVisibilityOutcome
import com.reguerta.user.presentation.root.NotificationDraft
import com.reguerta.user.presentation.root.NotificationFeedItem
import com.reguerta.user.presentation.root.NotificationInboxLoadState
import com.reguerta.user.presentation.root.ReguertaImagePickerField
import com.reguerta.user.presentation.shifts.toNotificationDateLabel

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.news.NewsArticle
import com.reguerta.user.domain.notifications.NotificationAudience
import com.reguerta.user.domain.notifications.NotificationContentPolicy
import com.reguerta.user.domain.notifications.NotificationEvent
import com.reguerta.user.domain.notifications.ShiftNotificationDetail
import com.reguerta.user.presentation.shifts.labelRes
import com.reguerta.user.ui.components.ReguertaMessageCard
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaCard
import com.reguerta.user.ui.components.auth.ReguertaDeleteListActionButton
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaEditListActionButton
import com.reguerta.user.ui.components.auth.ReguertaInputField
import com.reguerta.user.ui.components.auth.ReguertaListActionIconButton
import com.reguerta.user.ui.components.auth.archiveActionButtonColors
import com.reguerta.user.ui.components.auth.ReguertaListItemCard
import com.reguerta.user.ui.theme.ReguertaThemeTokens

@Composable
fun NewsFeedRoute(
    articles: List<NewsArticle>,
    isLoading: Boolean,
    isAdmin: Boolean,
    actionsEnabled: Boolean = true,
    highlightedNewsId: String? = null,
    onCreateNews: () -> Unit,
    onEditNews: (String) -> Unit,
    onRequestNewsVisibilityChange: (String) -> Unit,
    onRequestDeleteNews: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val spacing = ReguertaThemeTokens.spacing
    var createButtonHeight by remember(isAdmin) { mutableIntStateOf(0) }
    val trailingSpace = if (isAdmin) {
        with(LocalDensity.current) { createButtonHeight.toDp() } + spacing.xs
    } else {
        0.dp
    }

    LaunchedEffect(highlightedNewsId, articles) {
        val targetIndex = articles.indexOfFirst { article -> article.id == highlightedNewsId }
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = trailingSpace),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (isLoading && articles.isEmpty()) {
                item {
                    ReguertaCard(modifier = Modifier.padding(top = spacing.xs)) {
                        Text(
                            text = stringResource(R.string.news_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (articles.isEmpty()) {
                item {
                    ReguertaMessageCard(stringResource(R.string.news_empty_state))
                }
            } else {
                itemsIndexed(
                    items = articles,
                    key = { _, article -> article.id },
                ) { index, article ->
                    ReguertaListItemCard(
                        isHighlighted = highlightedNewsId == article.id,
                        outlineHighlightOnly = true,
                    ) {
                        NewsArticleSummaryRow(
                            article = article,
                            index = index,
                            metaText = stringResource(R.string.news_meta_format, article.publishedBy),
                            isAdmin = isAdmin,
                            actionsEnabled = actionsEnabled && !isLoading,
                            bodyMaxLines = Int.MAX_VALUE,
                            onEditNews = onEditNews,
                            onRequestNewsVisibilityChange = onRequestNewsVisibilityChange,
                            onRequestDeleteNews = onRequestDeleteNews,
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            ReguertaButton(
                label = stringResource(R.string.news_create_action),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { createButtonHeight = it.height }
                    .navigationBarsPadding()
                    .padding(start = 28.dp, end = 28.dp, bottom = 8.dp)
                    .heightIn(min = 48.dp),
                variant = ReguertaButtonVariant.PRIMARY,
                verticalPadding = spacing.sm,
                onClick = onCreateNews,
            )
        }
    }
}

@Composable
private fun NewsArticleSummaryRow(
    article: NewsArticle,
    index: Int,
    metaText: String?,
    isAdmin: Boolean,
    actionsEnabled: Boolean = true,
    bodyMaxLines: Int,
    onEditNews: (String) -> Unit,
    onRequestNewsVisibilityChange: (String) -> Unit,
    onRequestDeleteNews: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val imageUrl = article.urlImage?.trim().orEmpty()
    val imageOnStart = index % 2 == 1
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (imageOnStart && imageUrl.isNotBlank()) {
                NewsArticleImage(imageUrl = imageUrl)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                metaText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!article.active) {
                    Text(
                        text = stringResource(R.string.news_inactive_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = article.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = bodyMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!imageOnStart && imageUrl.isNotBlank()) {
                NewsArticleImage(imageUrl = imageUrl)
            }
        }

        if (isAdmin) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReguertaEditListActionButton(
                    contentDescription = stringResource(R.string.news_edit_action),
                    onClick = { onEditNews(article.id) },
                    enabled = actionsEnabled,
                )
                val archiveColors = archiveActionButtonColors()
                ReguertaListActionIconButton(
                    icon = if (article.active) Icons.Filled.Archive else Icons.Filled.Unarchive,
                    contentDescription = stringResource(newsVisibilityTitleRes(article.active)),
                    containerColor = if (article.active) archiveColors.containerColor else MaterialTheme.colorScheme.tertiary,
                    contentColor = if (article.active) archiveColors.contentColor else MaterialTheme.colorScheme.surface,
                    onClick = { onRequestNewsVisibilityChange(article.id) },
                    enabled = actionsEnabled,
                )
                ReguertaDeleteListActionButton(
                    contentDescription = stringResource(R.string.news_delete_action),
                    onClick = { onRequestDeleteNews(article.id) },
                    enabled = actionsEnabled,
                )
            }
        }
    }
}

@Composable
private fun NewsArticleImage(imageUrl: String) {
    AsyncImage(
        model = imageUrl,
        contentDescription = null,
        modifier = Modifier
            .size(112.dp)
            .clip(MaterialTheme.shapes.medium),
        contentScale = ContentScale.Crop,
    )
}

@Composable
fun LatestNewsSummaryRows(
    news: List<NewsArticle>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        news.forEachIndexed { index, article ->
            ReguertaListItemCard {
                NewsArticleSummaryRow(
                    article = article,
                    index = index,
                    metaText = null,
                    isAdmin = false,
                    bodyMaxLines = 3,
                    onEditNews = {},
                    onRequestNewsVisibilityChange = {},
                    onRequestDeleteNews = {},
                )
            }
        }
    }
}

@Composable
internal fun NewsEditorArticleActions(
    isActive: Boolean,
    enabled: Boolean,
    onRequestVisibilityChange: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    Row {
        val visibilityActionColors = if (isActive) {
            val archiveColors = archiveActionButtonColors()
            IconButtonDefaults.iconButtonColors(
                containerColor = archiveColors.containerColor,
                contentColor = archiveColors.contentColor,
                disabledContainerColor = archiveColors.disabledContainerColor,
                disabledContentColor = archiveColors.disabledContentColor,
            )
        } else {
            IconButtonDefaults.iconButtonColors()
        }
        IconButton(onClick = onRequestVisibilityChange, enabled = enabled, colors = visibilityActionColors) {
            Icon(
                imageVector = if (isActive) Icons.Filled.Archive else Icons.Filled.Unarchive,
                contentDescription = stringResource(newsVisibilityTitleRes(isActive)),
            )
        }
        IconButton(onClick = onRequestDelete, enabled = enabled) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.news_delete_action),
            )
        }
    }
}

@Composable
internal fun NewsVisibilityDialog(
    isArchiving: Boolean,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ReguertaDialog(
        type = if (isArchiving) ReguertaDialogType.ERROR else ReguertaDialogType.INFO,
        title = stringResource(newsVisibilityTitleRes(isArchiving)),
        message = stringResource(if (isArchiving) R.string.news_archive_message else R.string.news_restore_message),
        primaryAction = ReguertaDialogAction(
            label = stringResource(if (isArchiving) R.string.news_archive_action else R.string.news_restore_action),
            enabled = enabled,
            onClick = onConfirm,
        ),
        secondaryAction = ReguertaDialogAction(
            label = stringResource(R.string.common_action_cancel),
            onClick = onDismiss,
        ),
        equalWidthActionsAtStandardTextSize = true,
        primaryActionColors = if (isArchiving) archiveActionButtonColors() else null,
        onDismissRequest = onDismiss,
    )
}

@Composable
internal fun NewsVisibilityOutcomeDialog(outcome: NewsVisibilityOutcome, onClose: () -> Unit) {
    val (title, message) = when (outcome) {
        NewsVisibilityOutcome.ARCHIVED -> R.string.feedback_news_archived to R.string.news_archived_dialog_message
        NewsVisibilityOutcome.RESTORED -> R.string.feedback_news_restored to R.string.news_restored_dialog_message
        NewsVisibilityOutcome.ARCHIVE_FAILED -> R.string.news_archive_failure_title to R.string.news_action_failure_message
        NewsVisibilityOutcome.RESTORE_FAILED -> R.string.news_restore_failure_title to R.string.news_action_failure_message
    }
    val type = when (outcome) {
        NewsVisibilityOutcome.ARCHIVED, NewsVisibilityOutcome.RESTORED -> ReguertaDialogType.INFO
        NewsVisibilityOutcome.ARCHIVE_FAILED, NewsVisibilityOutcome.RESTORE_FAILED -> ReguertaDialogType.ERROR
    }
    ReguertaDialog(
        type = type,
        title = stringResource(title),
        message = stringResource(message),
        primaryAction = ReguertaDialogAction(label = stringResource(R.string.common_action_close), onClick = onClose),
        onDismissRequest = onClose,
    )
}

@Composable
internal fun NewsDeletionOutcomeDialog(failed: Boolean, onClose: () -> Unit) {
    ReguertaDialog(
        type = if (failed) ReguertaDialogType.ERROR else ReguertaDialogType.INFO,
        title = stringResource(if (failed) R.string.news_delete_failure_title else R.string.feedback_news_deleted),
        message = stringResource(
            if (failed) R.string.news_action_failure_message else R.string.news_deleted_dialog_message,
        ),
        primaryAction = ReguertaDialogAction(label = stringResource(R.string.common_action_close), onClick = onClose),
        onDismissRequest = onClose,
    )
}

@Composable
internal fun NewsImageUploadFailureDialog(onClose: () -> Unit) {
    ReguertaDialog(
        type = ReguertaDialogType.ERROR,
        title = stringResource(R.string.news_image_upload_failure_title),
        message = stringResource(R.string.news_action_failure_message),
        primaryAction = ReguertaDialogAction(label = stringResource(R.string.common_action_close), onClick = onClose),
        onDismissRequest = onClose,
    )
}

private fun newsVisibilityTitleRes(isActive: Boolean): Int =
    if (isActive) R.string.news_archive_title else R.string.news_restore_title

@Composable
fun NewsEditorRoute(
    draft: NewsDraft,
    isSaving: Boolean,
    isUploadingImage: Boolean,
    isEditing: Boolean,
    isDeleting: Boolean = false,
    onPickImage: (Uri) -> Unit,
    onClearImage: () -> Unit,
    onDraftChanged: (NewsDraft) -> Unit,
    onSave: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val titleLabel = stringResource(R.string.news_field_title)
    val bodyLabel = stringResource(R.string.news_field_body)
    val colorScheme = MaterialTheme.colorScheme
    val spacing = ReguertaThemeTokens.spacing
    val bodyBackground = if (colorScheme.surface.luminance() > 0.5f) Color.White else colorScheme.surfaceContainerHigh
    @OptIn(ExperimentalLayoutApi::class)
    val isKeyboardVisible = WindowInsets.isImeVisible

    Column(
        modifier = Modifier.fillMaxSize().imePadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            ReguertaInputField(
                label = titleLabel,
                value = draft.title,
                onValueChange = { onDraftChanged(draft.copy(title = it)) },
                enabled = !isSaving && !isDeleting,
                uppercaseLabel = false,
                compactValueHeight = 32.dp,
                inputAccessibilityLabel = titleLabel,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = bodyLabel,
                    modifier = Modifier.semantics { hideFromAccessibility() },
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = draft.body,
                    onValueChange = { onDraftChanged(draft.copy(body = it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = bodyLabel },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = bodyBackground,
                        unfocusedContainerColor = bodyBackground,
                        disabledContainerColor = bodyBackground,
                    ),
                    minLines = 5,
                    enabled = !isSaving && !isDeleting,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = stringResource(R.string.news_editor_image_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                ReguertaImagePickerField(
                    imageUrl = draft.urlImage,
                    isUploading = isUploadingImage,
                    onPickImage = onPickImage,
                    onClearImage = onClearImage,
                    placeholderIcon = Icons.Default.Image,
                    usesIconControls = true,
                    overlaysControlsOnImage = true,
                    selectsImageOnPreviewTap = true,
                    previewSize = 144,
                    previewContentScale = ContentScale.Fit,
                    controlSize = 48,
                    centersOverlayActions = true,
                )
            }
        }
        if (!isKeyboardVisible) {
            ReguertaButton(
                label = stringResource(
                    if (isSaving) {
                        R.string.news_save_action_saving
                    } else if (isEditing) {
                        R.string.news_save_action_update
                    } else {
                        R.string.news_save_action_create
                    },
                ),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .navigationBarsPadding()
                    .padding(start = 28.dp, end = 28.dp, bottom = 8.dp),
                variant = ReguertaButtonVariant.PRIMARY,
                onClick = {
                    focusManager.clearFocus(force = true)
                    onSave()
                },
                enabled = !isSaving && !isUploadingImage && !isDeleting && (isEditing || draft.hasRequiredFields),
                loading = isSaving,
            )
        }
    }
}

@Composable
fun NotificationsFeedRoute(
    notificationItems: List<NotificationFeedItem>,
    shiftDetail: ShiftNotificationDetail?,
    loadingDetailEventId: String?,
    detailFailureToken: Long?,
    members: List<Member>,
    loadState: NotificationInboxLoadState,
    onRetry: () -> Unit,
    onToggleDetail: (String) -> Unit,
    onDismissDetailFailure: (Long) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (loadState) {
            NotificationInboxLoadState.LOADING -> ReguertaCard(
                modifier = Modifier.padding(top = ReguertaThemeTokens.spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.notifications_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NotificationInboxLoadState.FAILED -> ReguertaMessageCard(
                message = stringResource(R.string.notifications_load_failed),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ReguertaButton(
                        label = stringResource(R.string.notifications_retry),
                        onClick = onRetry,
                        modifier = Modifier.widthIn(min = maxWidth / 2),
                        fullWidth = LocalDensity.current.fontScale >= 1.3f,
                    )
                }
            }
            NotificationInboxLoadState.LOADED -> if (notificationItems.isEmpty()) {
                ReguertaMessageCard(stringResource(R.string.notifications_empty_state))
            }
            NotificationInboxLoadState.IDLE -> Unit
        }
        notificationItems.forEach { item ->
            NotificationFeedItemCard(
                item = item,
                shiftDetail = shiftDetail?.takeIf { detail ->
                    detail.eventId == item.notification.id
                },
                isLoadingDetail = loadingDetailEventId == item.notification.id,
                members = members,
                onToggleDetail = onToggleDetail,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (detailFailureToken != null) {
        val dismiss = { onDismissDetailFailure(detailFailureToken) }
        ReguertaDialog(
            type = ReguertaDialogType.ERROR,
            title = stringResource(R.string.notifications_shift_detail_failure_title),
            message = stringResource(R.string.feedback_unable_load_data),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.shift_swap_request_acknowledge),
                onClick = dismiss,
            ),
            dismissible = true,
            onDismissRequest = dismiss,
        )
    }
}

@Composable
private fun NotificationFeedItemCard(
    item: NotificationFeedItem,
    shiftDetail: ShiftNotificationDetail?,
    isLoadingDetail: Boolean,
    members: List<Member>,
    onToggleDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val event = item.notification
    val canOpenShiftDetail = event.type == "shift_updated" &&
        event.contentPolicy == NotificationContentPolicy.AUTHORIZED_FETCH_REQUIRED
    val colorScheme = MaterialTheme.colorScheme
    val colors = CardDefaults.cardColors(
        containerColor = if (item.isRead) colorScheme.surface else colorScheme.surfaceContainerHigh,
        contentColor = colorScheme.onSurface,
    )
    val shape = RoundedCornerShape(ReguertaThemeTokens.radius.md)
    val border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.55f))
    val readStateDescription = stringResource(
        if (item.isRead) R.string.notifications_status_read else R.string.notifications_status_unread,
    )
    Card(
        modifier = modifier,
        shape = shape,
        colors = colors,
        border = border,
    ) {
        val spacing = ReguertaThemeTokens.spacing
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            NotificationFeedItemContent(
                event = event,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    stateDescription = readStateDescription
                },
            )
            if (canOpenShiftDetail) {
                NotificationShiftDetailButton(
                    isExpanded = isLoadingDetail || shiftDetail != null,
                    onClick = { onToggleDetail(event.id) },
                )
                when {
                    isLoadingDetail -> Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.notifications_shift_detail_loading),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    shiftDetail != null -> NotificationShiftDetailContent(
                        detail = shiftDetail,
                        members = members,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationFeedItemContent(event: NotificationEvent, modifier: Modifier = Modifier) {
    val spacing = ReguertaThemeTokens.spacing
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = event.sentAtMillis.toNotificationDateLabel(),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = event.notificationIcon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = event.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NotificationShiftDetailButton(isExpanded: Boolean, onClick: () -> Unit) {
    val spacing = ReguertaThemeTokens.spacing
    val detailStateDescription = stringResource(
        if (isExpanded) R.string.notifications_shift_detail_expanded else R.string.notifications_shift_detail_collapsed,
    )
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { stateDescription = detailStateDescription },
        contentPadding = PaddingValues(vertical = spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.notifications_shift_detail_action),
            modifier = Modifier
                .weight(1f)
                .padding(end = spacing.sm),
            style = MaterialTheme.typography.labelMedium,
        )
        Icon(
            imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
        )
    }
}

@Composable
private fun NotificationShiftDetailContent(
    detail: ShiftNotificationDetail,
    members: List<Member>,
) {
    val shift = detail.shift
    val names = shift.assignedUserIds.joinToString(", ") { memberId ->
        members.firstOrNull { member -> member.id == memberId }?.displayName ?: memberId
    }
    Text(
        text = stringResource(
            R.string.notifications_shift_detail_summary,
            stringResource(shift.type.labelRes()),
            shift.dateMillis.toNotificationDateLabel(),
        ),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = stringResource(R.string.notifications_shift_detail_people, names),
        style = MaterialTheme.typography.bodyMedium,
    )
    shift.helperUserId?.let { helperUserId ->
        val helperName = members.firstOrNull { member -> member.id == helperUserId }?.displayName ?: helperUserId
        Text(
            text = stringResource(R.string.notifications_shift_detail_helper, helperName),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun NotificationEvent.notificationIcon(): ImageVector =
    when (type) {
        "order_reminder", "order_auto_generated" -> Icons.Filled.ShoppingCart
        "shift_swap_requested", "shift_swap_accepted", "shift_swap_applied" -> Icons.Filled.SwapHoriz
        "shift_updated" -> Icons.Filled.CalendarToday
        "news_published" -> Icons.AutoMirrored.Filled.Article
        "admin_broadcast" -> Icons.Filled.Campaign
        else -> Icons.Filled.Notifications
    }

@Composable
fun NotificationEditorRoute(
    draft: NotificationDraft,
    isSending: Boolean,
    onDraftChanged: (NotificationDraft) -> Unit,
    onSend: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val titleLabel = stringResource(R.string.notifications_field_title)
    val bodyLabel = stringResource(R.string.notifications_field_body)
    val colorScheme = MaterialTheme.colorScheme
    val spacing = ReguertaThemeTokens.spacing
    val bodyBackground = if (colorScheme.surface.luminance() > 0.5f) Color.White else colorScheme.surfaceContainerHigh

    Column(
        modifier = Modifier.fillMaxSize().imePadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            ReguertaInputField(
                label = titleLabel,
                value = draft.title,
                onValueChange = { onDraftChanged(draft.copy(title = it)) },
                enabled = !isSending,
                uppercaseLabel = false,
                compactValueHeight = 32.dp,
                inputAccessibilityLabel = titleLabel,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = bodyLabel,
                    modifier = Modifier.semantics { hideFromAccessibility() },
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = draft.body,
                    onValueChange = { onDraftChanged(draft.copy(body = it)) },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = bodyLabel },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = bodyBackground,
                        unfocusedContainerColor = bodyBackground,
                        disabledContainerColor = bodyBackground,
                    ),
                    minLines = 5,
                    enabled = !isSending,
                )
            }
            NotificationAudiencePicker(
                selectedAudience = draft.audience,
                enabled = !isSending,
                onAudienceSelected = { audience -> onDraftChanged(draft.copy(audience = audience)) },
            )
        }
        ReguertaButton(
            label = stringResource(
                if (isSending) R.string.notifications_send_action_sending else R.string.notifications_send_action_send,
            ),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, bottom = 8.dp),
            variant = ReguertaButtonVariant.PRIMARY,
            onClick = {
                focusManager.clearFocus(force = true)
                onSend()
            },
            enabled = !isSending && draft.hasRequiredFields,
            loading = isSending,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationAudiencePicker(
    selectedAudience: NotificationAudience,
    enabled: Boolean,
    onAudienceSelected: (NotificationAudience) -> Unit,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val audienceLabel = stringResource(R.string.notifications_field_audience)
    Column(verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs)) {
        Text(
            text = audienceLabel,
            modifier = Modifier.semantics { hideFromAccessibility() },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExposedDropdownMenuBox(
            expanded = isExpanded,
            onExpandedChange = {
                if (enabled) {
                    isExpanded = !isExpanded
                }
            },
        ) {
            OutlinedTextField(
                value = stringResource(selectedAudience.labelRes()),
                onValueChange = {},
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .semantics { contentDescription = audienceLabel },
                textStyle = MaterialTheme.typography.bodyLarge,
                readOnly = true,
                enabled = enabled,
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded)
                },
            )
            ExposedDropdownMenu(
                expanded = isExpanded,
                onDismissRequest = { isExpanded = false },
            ) {
                NotificationAudience.values().forEach { audience ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(audience.labelRes()),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        },
                        onClick = {
                            onAudienceSelected(audience)
                            isExpanded = false
                        },
                    )
                }
            }
        }
    }
}
