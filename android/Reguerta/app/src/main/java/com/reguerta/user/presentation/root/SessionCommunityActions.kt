package com.reguerta.user.presentation.root

import android.net.Uri
import com.reguerta.user.R
import com.reguerta.user.data.media.ImagePipelineManager
import com.reguerta.user.data.media.ImageUploadNamespace
import com.reguerta.user.data.media.ImageUploadResult
import com.reguerta.user.domain.news.NewsArticle
import com.reguerta.user.domain.news.NewsRepository
import com.reguerta.user.domain.notifications.NotificationEvent
import com.reguerta.user.domain.notifications.NotificationContentPolicy
import com.reguerta.user.domain.notifications.NotificationRepository
import com.reguerta.user.domain.notifications.PushNotificationPermissionProvider
import com.reguerta.user.domain.notifications.ShiftNotificationDetailRepository
import com.reguerta.user.domain.profiles.SharedProfile
import com.reguerta.user.domain.profiles.SharedProfileRepository
import com.reguerta.user.domain.access.AccessCapability
import com.reguerta.user.domain.access.MemberPermissionMatrix
import com.reguerta.user.domain.access.MemberRole
import com.reguerta.user.domain.access.canPublishNews
import com.reguerta.user.domain.access.canSendAdminNotifications
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class SessionCommunityActions(
    private val uiState: MutableStateFlow<SessionUiState>,
    private val scope: CoroutineScope,
    private val newsRepository: NewsRepository,
    private val notificationRepository: NotificationRepository,
    private val shiftNotificationDetailRepository: ShiftNotificationDetailRepository,
    private val sharedProfileRepository: SharedProfileRepository,
    private val imagePipelineManager: ImagePipelineManager,
    private val nowMillisProvider: () -> Long,
    private val emitMessage: (Int) -> Unit,
    private val emitEvent: (SessionUiEvent) -> Unit,
    private val pushNotificationPermissionProvider: PushNotificationPermissionProvider,
    private val runtimeEnvironmentProvider: () -> String?,
    private val automaticLoadRetryDelayMillis: Long? = HOME_LOAD_AUTOMATIC_RETRY_DELAY_MILLIS,
) {
    init {
        require(automaticLoadRetryDelayMillis == null || automaticLoadRetryDelayMillis > 0L) {
            "Automatic load retry delay must be positive"
        }
    }

    private var nextProfileMutationToken = 0L
    private var activeProfileMutation: ActiveProfileMutation? = null
    private var nextProfileUploadToken = 0L
    private var activeProfileUpload: ActiveProfileUpload? = null
    private var nextNewsRefreshToken = 0L
    private var activeNewsRefresh: ActiveCommunityOperation? = null
    private var newsRetryJob: Job? = null
    private var nextNotificationsRefreshToken = 0L
    private var activeNotificationsRefresh: ActiveCommunityOperation? = null
    private var notificationsRetry: NotificationsRetry? = null
    private var nextNotificationDetailToken = 0L
    private var activeNotificationDetail: ActiveCommunityOperation? = null
    private var notificationsInboxVisit: NotificationsInboxVisit? = null
    private var nextNewsMutationToken = 0L
    private var activeNewsMutation: ActiveNewsMutation? = null
    private var nextNotificationMutationToken = 0L
    private var activeNotificationMutation: ActiveNotificationMutation? = null
    private var nextNewsUploadToken = 0L
    private var activeNewsUpload: ActiveNewsUpload? = null

    private var latestSharedProfilesReadToken = 0L

    fun refreshSharedProfiles(onLoaded: () -> Unit = {}, onFailure: () -> Boolean = { false }): Job? {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return null
        val context = ProfileSessionContext.from(initialState, mode)
        val editorRevision = initialState.sharedProfileEditorRevision
        val profilesRevision = initialState.sharedProfilesRevision
        return scope.launch {
            if (!updateProfileStateIfCurrent(context) { it.copy(isLoadingSharedProfiles = true) }) return@launch
            val readToken = ++latestSharedProfilesReadToken
            val profiles = try {
                sharedProfileRepository.getAllSharedProfiles()
                    .also { currentCoroutineContext().ensureActive() }
            } catch (cancellation: CancellationException) {
                if (readToken == latestSharedProfilesReadToken) {
                    updateProfileStateIfCurrent(context) { it.copy(isLoadingSharedProfiles = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (readToken != latestSharedProfilesReadToken) return@launch
                val applied = updateProfileStateIfCurrent(context) { it.copy(isLoadingSharedProfiles = false) }
                currentCoroutineContext().ensureActive()
                if (applied && !onFailure()) {
                    emitMessage(R.string.feedback_unable_load_data)
                }
                return@launch
            }
            if (readToken != latestSharedProfilesReadToken) return@launch
            val applied = updateProfileStateIfCurrent(context) { state ->
                val canApplyProfiles = state.sharedProfilesRevision == profilesRevision
                val canApplyDraft = canApplyProfiles &&
                    state.sharedProfileEditorRevision == editorRevision
                val ownProfile = profiles.firstOrNull { it.userId == mode.member.id }
                state.copy(
                    sharedProfiles = if (canApplyProfiles) {
                        profiles.filter(SharedProfile::hasVisibleContent)
                    } else {
                        state.sharedProfiles
                    },
                    sharedProfileDraft = if (canApplyDraft) {
                        ownProfile?.toDraft() ?: SharedProfileDraft()
                    } else {
                        state.sharedProfileDraft
                    },
                    sharedProfileEditorRevision = if (canApplyDraft) {
                        state.sharedProfileEditorRevision + 1
                    } else {
                        state.sharedProfileEditorRevision
                    },
                    isLoadingSharedProfiles = false,
                )
            }
            if (applied) onLoaded()
        }
    }

    fun saveSharedProfile(onFailure: () -> Boolean = { false }, onSuccess: () -> Unit = {}) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = ProfileSessionContext.from(initialState, mode)
        if (initialState.isUploadingSharedProfileImage ||
            initialState.isSavingSharedProfile ||
            initialState.isDeletingSharedProfile
        ) return
        val draft = initialState.sharedProfileDraft.normalized()
        if (!draft.hasVisibleContent) {
            emitMessage(R.string.feedback_shared_profile_content_required)
            return
        }
        val editorRevision = initialState.sharedProfileEditorRevision

        scope.launch {
            val token = beginProfileMutation(context, isDelete = false) ?: return@launch
            val saved = try {
                sharedProfileRepository.upsertSharedProfile(
                    SharedProfile(
                        userId = mode.member.id,
                        familyNames = draft.familyNames,
                        photoUrl = draft.photoUrl.ifBlank { null },
                        about = draft.about,
                        updatedAtMillis = nowMillisProvider(),
                    ),
                )
                    .also { currentCoroutineContext().ensureActive() }
            } catch (cancellation: CancellationException) {
                finishProfileMutation(context, token)
                throw cancellation
            } catch (_: Exception) {
                finishProfileMutation(context, token)
                currentCoroutineContext().ensureActive()
                if (isCurrentProfileEditor(context, editorRevision) && !onFailure()) {
                    emitMessage(R.string.feedback_unable_save_changes)
                }
                return@launch
            }
            if (!isCurrentProfileMutation(context, token)) return@launch
            val editorIsCurrent = isCurrentProfileEditor(context, editorRevision)
            updateProfileStateIfCurrent(context) { state ->
                val updatedProfiles = buildList {
                    addAll(state.sharedProfiles.filterNot { it.userId == saved.userId })
                    if (saved.hasVisibleContent) add(saved)
                }.sortedByDescending(SharedProfile::updatedAtMillis)
                state.copy(
                    sharedProfiles = updatedProfiles,
                    sharedProfileDraft = if (editorIsCurrent) saved.toDraft() else state.sharedProfileDraft,
                    sharedProfileEditorRevision = if (editorIsCurrent) {
                        state.sharedProfileEditorRevision + 1
                    } else {
                        state.sharedProfileEditorRevision
                    },
                    sharedProfilesRevision = state.sharedProfilesRevision + 1,
                )
            }
            finishProfileMutation(context, token)
            if (editorIsCurrent) onSuccess()
        }
    }

    fun deleteSharedProfile(
        expectedMemberId: String? = null,
        expectedSessionEpoch: Long? = null,
        onResult: (SharedProfileDeletionResult) -> Boolean = { false },
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        if (expectedMemberId != null && mode.member.id != expectedMemberId) return
        if (expectedSessionEpoch != null && initialState.sessionEpoch != expectedSessionEpoch) return
        val context = ProfileSessionContext.from(initialState, mode)
        if (initialState.isUploadingSharedProfileImage ||
            initialState.isSavingSharedProfile ||
            initialState.isDeletingSharedProfile
        ) return
        val editorRevision = initialState.sharedProfileEditorRevision
        scope.launch {
            val token = beginProfileMutation(context, isDelete = true) ?: return@launch
            val deleted = try {
                sharedProfileRepository.deleteSharedProfile(mode.member.id)
                    .also { currentCoroutineContext().ensureActive() }
            } catch (cancellation: CancellationException) {
                finishProfileMutation(context, token)
                throw cancellation
            } catch (_: Exception) {
                false
            }
            if (!isCurrentProfileMutation(context, token)) {
                finishProfileMutation(context, token)
                return@launch
            }
            if (!deleted) {
                finishProfileMutation(context, token)
                if (isCurrentProfileSession(context) && !onResult(SharedProfileDeletionResult.FAILED)) {
                    emitMessage(R.string.feedback_shared_profile_delete_failed)
                }
                return@launch
            }
            val editorIsCurrent = isCurrentProfileEditor(context, editorRevision)
            val didApply = updateProfileStateIfCurrent(context) { state ->
                state.copy(
                    sharedProfiles = state.sharedProfiles.filterNot { it.userId == mode.member.id },
                    sharedProfileDraft = if (editorIsCurrent) SharedProfileDraft() else state.sharedProfileDraft,
                    sharedProfileEditorRevision = if (editorIsCurrent) {
                        state.sharedProfileEditorRevision + 1
                    } else {
                        state.sharedProfileEditorRevision
                    },
                    sharedProfilesRevision = state.sharedProfilesRevision + 1,
                )
            }
            finishProfileMutation(context, token)
            if (didApply && isCurrentProfileSession(context) && !onResult(SharedProfileDeletionResult.DELETED)) {
                emitMessage(R.string.feedback_shared_profile_deleted)
            }
        }
    }

    fun refreshNews() = startNewsRefreshCycle(shouldEmitFailureFeedback = { true })

    fun refreshNewsForList(onTerminalFailure: (Long) -> Unit) = startNewsRefreshCycle(
        onTerminalFailure = onTerminalFailure,
        shouldEmitFailureFeedback = { true },
    )

    private fun startNewsRefreshCycle(
        onTerminalFailure: ((Long) -> Unit)? = null,
        shouldEmitFailureFeedback: (SessionUiState) -> Boolean,
    ) {
        newsRetryJob?.cancel()
        newsRetryJob = null
        refreshNewsAttempt(shouldEmitFailureFeedback, onTerminalFailure, retryOnFailure = true)
    }

    private fun refreshNewsAttempt(
        shouldEmitFailureFeedback: (SessionUiState) -> Boolean,
        onTerminalFailure: ((Long) -> Unit)?,
        retryOnFailure: Boolean,
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        val token = beginNewsRefresh(context) ?: return
        scope.launch {
            if (!isCurrentCommunitySession(context)) return@launch
            try {
                val allNews = newsRepository.getNewsFor(mode.member)
                currentCoroutineContext().ensureActive()
                val visibleNews = if (mode.member.canPublishNews) {
                    allNews
                } else {
                    allNews.filter { article -> article.active }
                }
                val latestActiveNews = allNews.filter(NewsArticle::active).take(3)
                completeNewsRefresh(context, token) {
                    it.copy(
                        latestNews = latestActiveNews,
                        newsFeed = visibleNews,
                        isLoadingNews = false,
                    )
                }
            } catch (cancellation: CancellationException) {
                finishNewsRefresh(context, token)
                throw cancellation
            } catch (_: Exception) {
                if (!finishNewsRefresh(context, token)) return@launch
                currentCoroutineContext().ensureActive()
                if (retryOnFailure && scheduleNewsRetry(context, shouldEmitFailureFeedback, onTerminalFailure)) return@launch
                if (shouldEmitFailureFeedback(uiState.value)) {
                    if (onTerminalFailure == null) emitMessage(R.string.feedback_unable_load_data)
                    else onTerminalFailure(token)
                }
            }
        }
    }

    fun refreshNotifications() {
        if (shouldDeferBackgroundNotificationsRefresh()) return
        startNotificationsRefreshCycle()
    }

    fun prepareNotificationsRoute(openingEventId: String? = null) {
        val state = uiState.value
        val mode = state.mode as? SessionMode.Authorized ?: return
        if (openingEventId == null && currentNotificationsInboxVisit() != null &&
            state.notificationInboxLoadState != NotificationInboxLoadState.IDLE
        ) return
        val visit = NotificationsInboxVisit(CommunitySessionContext.from(state, mode), openingEventId)
        notificationsInboxVisit = visit
        startNotificationsRefreshCycle(visit = visit)
    }

    fun retryNotificationsRoute() {
        val visit = currentNotificationsInboxVisit() ?: return
        if (uiState.value.notificationInboxLoadState != NotificationInboxLoadState.FAILED) return
        startNotificationsRefreshCycle(visit = visit, retryOnFailure = false)
    }

    fun toggleNotificationDetail(eventId: String) {
        val state = uiState.value
        if (
            state.loadingNotificationDetailEventId != eventId &&
            state.notificationShiftDetail?.eventId != eventId
        ) {
            openNotificationDetail(eventId)
            return
        }
        val mode = state.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(state, mode)
        if (!isCurrentCommunitySession(context)) return
        activeNotificationDetail = null
        updateCommunityStateIfCurrent(context) {
            it.copy(
                notificationShiftDetail = null,
                loadingNotificationDetailEventId = null,
                notificationDetailFailureToken = null,
            )
        }
    }

    fun dismissNotificationDetailFailure(token: Long) {
        uiState.update { state ->
            if (state.notificationDetailFailureToken == token) {
                state.copy(notificationDetailFailureToken = null)
            } else {
                state
            }
        }
    }

    fun openNotificationDetail(eventId: String) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        val event = initialState.notificationsFeed.firstOrNull { candidate ->
            candidate.id == eventId &&
                candidate.type == "shift_updated" &&
                candidate.target == "users" &&
                candidate.userIds == listOf(mode.member.id) &&
                candidate.contentPolicy == NotificationContentPolicy.AUTHORIZED_FETCH_REQUIRED &&
                candidate.isVisibleTo(mode.member)
        } ?: return
        nextNotificationDetailToken += 1
        val operation = ActiveCommunityOperation(context, nextNotificationDetailToken)
        activeNotificationDetail = operation
        if (!updateCommunityStateIfCurrent(context) {
                it.copy(
                    notificationShiftDetail = null,
                    loadingNotificationDetailEventId = event.id,
                    notificationDetailFailureToken = null,
                )
            }
        ) {
            if (activeNotificationDetail == operation) activeNotificationDetail = null
            return
        }
        scope.launch {
            if (activeNotificationDetail != operation || !isCurrentCommunitySession(context)) return@launch
            try {
                val detail = shiftNotificationDetailRepository.getCurrentDetail(
                    eventId = event.id,
                    memberId = mode.member.id,
                )
                currentCoroutineContext().ensureActive()
                if (activeNotificationDetail != operation) return@launch
                if (detail.eventId != event.id || mode.member.id !in detail.shift.assignedUserIds) {
                    finishNotificationDetail(operation)
                    return@launch
                }
                activeNotificationDetail = null
                updateCommunityStateIfCurrent(context) { state ->
                    val isStillGeneric = state.notificationsFeed.any { current ->
                        current.id == event.id &&
                            current.type == "shift_updated" &&
                            current.target == "users" &&
                            current.userIds == listOf(mode.member.id) &&
                            current.contentPolicy == NotificationContentPolicy.AUTHORIZED_FETCH_REQUIRED
                    }
                    if (isStillGeneric) {
                        state.copy(
                            notificationShiftDetail = detail,
                            loadingNotificationDetailEventId = null,
                        )
                    } else {
                        state.copy(
                            notificationShiftDetail = null,
                            loadingNotificationDetailEventId = null,
                        )
                    }
                }
            } catch (cancellation: CancellationException) {
                finishNotificationDetail(operation)
                throw cancellation
            } catch (_: Exception) {
                finishNotificationDetail(operation, failedEventId = event.id)
            }
        }
    }

    private fun startNotificationsRefreshCycle(
        visit: NotificationsInboxVisit? = null,
        shouldEmitFailureFeedback: (SessionUiState) -> Boolean = { true },
        retryOnFailure: Boolean = true,
    ) {
        notificationsRetry?.job?.cancel()
        notificationsRetry = null
        refreshNotificationsAttempt(visit, shouldEmitFailureFeedback, retryOnFailure)
    }

    private fun refreshNotificationsAttempt(
        visit: NotificationsInboxVisit?,
        shouldEmitFailureFeedback: (SessionUiState) -> Boolean,
        retryOnFailure: Boolean,
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        val readRevision = initialState.notificationReadRevision
        if (visit != null && !isCurrentNotificationsInboxVisit(visit, initialState)) return
        val token = beginNotificationsRefresh(context, visit) ?: return
        scope.launch {
            if (!isCurrentCommunitySession(context)) return@launch
            try {
                val allNotifications = notificationRepository.getNotificationsFor(mode.member)
                currentCoroutineContext().ensureActive()
                if (!isCurrentCommunitySession(context)) return@launch
                val readNotificationIds = notificationRepository.getReadNotificationIds(mode.member.id)
                currentCoroutineContext().ensureActive()
                if (!isCurrentCommunitySession(context)) return@launch
                val shouldCheckPermission = visit?.needsPermissionCheck == true && isCurrentNotificationsInboxVisit(visit)
                val isPermissionActive = if (shouldCheckPermission) {
                    pushNotificationPermissionProvider.isPushNotificationPermissionActive()
                } else {
                    null
                }
                currentCoroutineContext().ensureActive()
                val didComplete = completeNotificationsRefresh(context, token) { state ->
                    val hasCurrentInbox = currentNotificationsInboxVisit(state) != null
                    val inboxPermission = isPermissionActive.takeIf { isCurrentNotificationsInboxVisit(visit, state) }
                    val visibleNotifications = allNotifications.filter { event ->
                        event.isVisibleTo(mode.member)
                    }
                    val remoteNotificationIds = allNotifications.mapTo(mutableSetOf()) { it.id }
                    val pendingNotifications = state.pendingNotificationAcknowledgements
                        .filter { event ->
                            event.id !in remoteNotificationIds && event.isVisibleTo(mode.member)
                        }
                    val pendingReadIds = state.pendingReadNotificationIds - readNotificationIds
                    val effectiveReadIds = buildSet {
                        addAll(readNotificationIds)
                        addAll(pendingReadIds)
                        if (state.notificationReadRevision != readRevision) {
                            addAll(state.readNotificationIds)
                        }
                    }
                    state.copy(
                        notificationsFeed = buildList {
                            addAll(visibleNotifications)
                            addAll(pendingNotifications)
                        }.distinctBy(NotificationEvent::id)
                            .sortedByDescending(NotificationEvent::sentAtMillis),
                        readNotificationIds = effectiveReadIds,
                        pendingNotificationAcknowledgements = pendingNotifications,
                        pendingReadNotificationIds = pendingReadIds,
                        isLoadingNotifications = false,
                        notificationInboxLoadState = if (hasCurrentInbox) {
                            NotificationInboxLoadState.LOADED
                        } else {
                            state.notificationInboxLoadState
                        },
                        isPushNotificationPermissionActive = inboxPermission ?: state.isPushNotificationPermissionActive,
                        showPushNotificationPermissionDialog = inboxPermission?.not() ?: state.showPushNotificationPermissionDialog,
                    )
                }
                if (didComplete && visit != null && isCurrentNotificationsInboxVisit(visit)) {
                    val openingEventId = visit.openingEventId
                    visit.openingEventId = null
                    visit.needsPermissionCheck = false
                    openingEventId?.let(::openNotificationDetail)
                }
            } catch (cancellation: CancellationException) {
                finishCancelledNotificationsRefresh(context, token, visit)
                throw cancellation
            } catch (_: Exception) {
                if (!currentCoroutineContext().isActive) {
                    finishCancelledNotificationsRefresh(context, token, visit)
                    return@launch
                }
                val retryDelayMillis = automaticLoadRetryDelayMillis?.takeIf {
                    retryOnFailure && (visit == null || isCurrentNotificationsInboxVisit(visit))
                }
                val didFinish = completeNotificationsRefresh(context, token) { state ->
                    val isCurrentInbox = isCurrentNotificationsInboxVisit(visit, state)
                    state.copy(
                        isLoadingNotifications = isCurrentInbox && retryDelayMillis != null,
                        notificationInboxLoadState = if (isCurrentInbox && retryDelayMillis == null) {
                            NotificationInboxLoadState.FAILED
                        } else {
                            state.notificationInboxLoadState
                        },
                    )
                }
                if (!didFinish) return@launch
                if (retryDelayMillis != null) {
                    scheduleNotificationsRetry(context, visit, shouldEmitFailureFeedback, retryDelayMillis)
                } else if (visit == null && currentNotificationsInboxVisit() == null &&
                    shouldEmitFailureFeedback(uiState.value)
                ) {
                    emitMessage(R.string.feedback_unable_load_data)
                }
            }
        }
    }

    fun markVisibleNotificationsReadOnExit() {
        val initialState = uiState.value
        activeNotificationDetail = null
        val visit = currentNotificationsInboxVisit()
        val cancelsRetry = visit != null && notificationsRetry?.visit === visit
        notificationsInboxVisit = null
        if (cancelsRetry) {
            notificationsRetry?.job?.cancel()
            notificationsRetry = null
        }
        uiState.update {
            it.copy(
                notificationInboxLoadState = NotificationInboxLoadState.IDLE,
                isLoadingNotifications = it.isLoadingNotifications && !cancelsRetry,
                notificationShiftDetail = null,
                loadingNotificationDetailEventId = null,
                notificationDetailFailureToken = null,
            )
        }
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        if (!isCurrentCommunitySession(context)) return
        val unreadIds = initialState.notificationsFeed
            .filter { event -> event.isVisibleTo(mode.member) }
            .map { it.id }
            .filter { it !in initialState.readNotificationIds }
            .toSet()
        if (unreadIds.isEmpty()) return

        scope.launch {
            if (!isCurrentCommunitySession(context)) return@launch
            try {
                notificationRepository.markNotificationsRead(
                    memberId = mode.member.id,
                    notificationIds = unreadIds,
                    readAtMillis = nowMillisProvider(),
                )
                currentCoroutineContext().ensureActive()
                updateCommunityStateIfCurrent(context) {
                    it.copy(
                        readNotificationIds = it.readNotificationIds + unreadIds,
                        pendingReadNotificationIds = it.pendingReadNotificationIds + unreadIds,
                        notificationReadRevision = it.notificationReadRevision + 1,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                if (isCurrentCommunitySession(context)) {
                    emitMessage(R.string.feedback_unable_save_changes)
                }
            }
        }
    }

    fun dismissPushNotificationPermissionDialog() {
        uiState.update { it.copy(showPushNotificationPermissionDialog = false) }
    }

    fun openPushNotificationSettings() {
        uiState.update { it.copy(showPushNotificationPermissionDialog = false) }
        emitEvent(SessionUiEvent.OpenPushNotificationSettings)
    }

    fun saveNews(
        onFailure: ((EditorConfirmationIdentity) -> Unit)? = null,
        onSuccess: (NewsSaveResult) -> Unit = {},
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        if (!isCurrentCommunitySession(context)) return
        if (!mode.member.canPublishNews) {
            emitMessage(R.string.feedback_only_admin_publish_news)
            return
        }
        if (initialState.isUploadingNewsImage ||
            initialState.isSavingNews ||
            initialState.isDeletingNews
        ) {
            return
        }

        val draft = initialState.newsDraft
        if (!draft.hasRequiredFields) {
            emitMessage(R.string.feedback_news_title_body_required)
            return
        }
        val existing = initialState.newsFeed.firstOrNull { it.id == initialState.editingNewsId }
        val activeAtSubmit = existing?.active ?: draft.active
        val editorOwnership = NewsEditorOwnership(
            editingNewsId = initialState.editingNewsId,
            editorGeneration = initialState.newsEditorRevision,
            draftRevision = initialState.newsDraftRevision,
        )
        val operation = beginNewsMutation(
            context = context,
            kind = NewsMutationKind.SAVE,
            editorOwnership = editorOwnership,
        ) ?: return

        scope.launch {
            if (!isCurrentNewsMutation(operation)) return@launch
            val nowMillis = nowMillisProvider()
            val saved = try {
                newsRepository.upsertNews(
                    NewsArticle(
                        id = initialState.editingNewsId.orEmpty(),
                        title = draft.title.trim(),
                        body = draft.body.trim(),
                        active = activeAtSubmit,
                        publishedBy = existing?.publishedBy ?: mode.member.displayName,
                        publishedAtMillis = existing?.publishedAtMillis ?: nowMillis,
                        urlImage = draft.urlImage.trim().ifBlank { null },
                    ),
                    preserveVisibility = initialState.editingNewsId != null,
                ).also { currentCoroutineContext().ensureActive() }
            } catch (cancellation: CancellationException) {
                finishNewsMutation(operation)
                throw cancellation
            } catch (_: Exception) {
                val shouldEmitFeedback = isCurrentNewsMutationEditor(operation)
                finishNewsMutation(operation)
                if (shouldEmitFeedback) {
                    currentCoroutineContext().ensureActive()
                    if (onFailure == null) {
                        emitMessage(R.string.feedback_unable_save_changes)
                    } else {
                        onFailure(editorOwnership.toConfirmationIdentity())
                    }
                }
                return@launch
            }
            val isNew = existing == null
            if (!isCurrentNewsMutation(operation)) return@launch
            if (!invalidateNewsRefresh(context)) return@launch
            var editorWasCurrent = false
            var postAcknowledgementOwnership: NewsEditorOwnership? = null
            val applied = completeNewsMutation(operation) { state ->
                editorWasCurrent = editorOwnership.matches(state)
                val latestActive = state.newsFeed
                    .firstOrNull { it.id == initialState.editingNewsId }
                    ?.active
                    ?.takeIf { it != activeAtSubmit }
                val acknowledged = if (latestActive == null) saved else saved.copy(active = latestActive)
                val allNews = buildList {
                    addAll(state.newsFeed.filterNot { article -> article.id == saved.id })
                    add(acknowledged)
                }.sortedByDescending(NewsArticle::publishedAtMillis)
                state.copy(
                    latestNews = allNews.filter(NewsArticle::active).take(3),
                    newsFeed = if (mode.member.canPublishNews) {
                        allNews
                    } else {
                        allNews.filter(NewsArticle::active)
                    },
                    newsDraft = if (editorWasCurrent) {
                        NewsDraft(
                            title = saved.title,
                            body = saved.body,
                            urlImage = saved.urlImage.orEmpty(),
                            active = acknowledged.active,
                        )
                    } else {
                        state.newsDraft
                    },
                    editingNewsId = if (editorWasCurrent) saved.id else state.editingNewsId,
                    newsDraftRevision = if (editorWasCurrent) {
                        state.newsDraftRevision + 1
                    } else {
                        state.newsDraftRevision
                    },
                    newsImageRevision = if (editorWasCurrent) {
                        state.newsImageRevision + 1
                    } else {
                        state.newsImageRevision
                    },
                ).also { updatedState ->
                    if (editorWasCurrent) {
                        postAcknowledgementOwnership = NewsEditorOwnership(
                            editingNewsId = saved.id,
                            editorGeneration = updatedState.newsEditorRevision,
                            draftRevision = updatedState.newsDraftRevision,
                        )
                    }
                }
            }
            if (!applied) return@launch
            if (editorWasCurrent) {
                val confirmationIdentity = checkNotNull(postAcknowledgementOwnership)
                    .toConfirmationIdentity()
                onSuccess(
                    NewsSaveResult(
                        newsId = saved.id,
                        isNew = isNew,
                        confirmationIdentity = confirmationIdentity,
                    ),
                )
            }
            startNewsRefreshCycle { state ->
                postAcknowledgementOwnership?.matches(state) == true &&
                    isCurrentCommunitySession(context, state)
            }
        }
    }

    fun setNewsActive(request: NewsVisibilityRequest, onVisibilityOutcome: (NewsVisibilityOutcome) -> Unit) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        if (!mode.member.canPublishNews ||
            !request.matchesOrigin(initialState) ||
            !request.matchesSavedArticle(initialState)
        ) return
        val operation = beginNewsMutation(
            context = context,
            kind = NewsMutationKind.SAVE,
            editorOwnership = NewsEditorOwnership(
                initialState.editingNewsId, request.editorRevision, initialState.newsDraftRevision,
            ),
        ) ?: return

        scope.launch {
            val currentState = uiState.value
            if (!isCurrentNewsMutation(operation) ||
                !request.matchesOrigin(currentState) ||
                !request.matchesSavedArticle(currentState)
            ) {
                finishNewsMutation(operation)
                return@launch
            }

            val active = !request.expectedActive
            try {
                newsRepository.setNewsActive(request.newsId, active)
                currentCoroutineContext().ensureActive()
            } catch (cancellation: CancellationException) {
                finishNewsMutation(operation)
                throw cancellation
            } catch (_: Exception) {
                val shouldEmitFeedback = isCurrentNewsMutation(operation) && request.matchesOrigin(uiState.value)
                finishNewsMutation(operation)
                if (shouldEmitFeedback) {
                    onVisibilityOutcome(
                        if (active) NewsVisibilityOutcome.RESTORE_FAILED else NewsVisibilityOutcome.ARCHIVE_FAILED,
                    )
                }
                return@launch
            }

            if (!isCurrentNewsMutation(operation) || !invalidateNewsRefresh(context)) return@launch
            val applied = completeNewsMutation(operation) { state ->
                val allNews = state.newsFeed.map { article ->
                    if (article.id == request.newsId) article.copy(active = active) else article
                }
                val updateDraft = request.fromEditor && request.matchesOrigin(state) && state.newsDraft.active != active
                state.copy(
                    latestNews = allNews.filter(NewsArticle::active).take(3),
                    newsFeed = allNews,
                    newsDraft = if (updateDraft) state.newsDraft.copy(active = active) else state.newsDraft,
                    newsDraftRevision = if (updateDraft) state.newsDraftRevision + 1 else state.newsDraftRevision,
                )
            }
            if (!applied) return@launch
            if (request.matchesOrigin(uiState.value)) {
                onVisibilityOutcome(
                    if (active) NewsVisibilityOutcome.RESTORED else NewsVisibilityOutcome.ARCHIVED,
                )
            }
            startNewsRefreshCycle { state ->
                request.matchesOrigin(state) && isCurrentCommunitySession(context, state)
            }
        }
    }

    fun uploadNewsImageFromUri(sourceUri: Uri, editorRevision: Long, onFailure: () -> Unit) {
        uploadNewsImage(editorRevision, onFailure) { initialState, mode ->
            imagePipelineManager.processAndUpload(
                sourceUri = sourceUri,
                ownerId = mode.member.id,
                namespace = ImageUploadNamespace.NEWS,
                entityId = initialState.editingNewsId,
                nameHint = initialState.newsDraft.title,
            )
        }
    }

    internal fun uploadNewsImage(
        editorRevision: Long = uiState.value.newsEditorRevision,
        onFailure: () -> Unit = {},
        processAndUpload: suspend (SessionUiState, SessionMode.Authorized) -> ImageUploadResult?,
    ) {
        val initialState = uiState.value
        if (initialState.newsEditorRevision != editorRevision) return
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        val imageOwnership = NewsImageOwnership(
            editingNewsId = initialState.editingNewsId,
            editorGeneration = initialState.newsEditorRevision,
            imageRevision = initialState.newsImageRevision,
        )
        if (!isCurrentCommunitySession(context)) return
        if (!mode.member.canPublishNews) {
            emitMessage(R.string.feedback_only_admin_publish_news)
            return
        }
        if (initialState.isSavingNews || initialState.isDeletingNews) return
        val operation = beginNewsUpload(
            context = context,
            imageOwnership = imageOwnership,
        ) ?: return
        scope.launch {
            var failed = false
            try {
                if (!isCurrentNewsUpload(operation)) return@launch
                val uploaded = try {
                    processAndUpload(initialState, mode)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    null
                }
                currentCoroutineContext().ensureActive()
                if (uploaded == null) {
                    failed = true
                    return@launch
                }
                updateNewsImageIfCurrent(
                    context = context,
                    imageOwnership = imageOwnership,
                ) { state ->
                    state.copy(
                        newsDraft = state.newsDraft.copy(urlImage = uploaded.downloadUrl),
                        newsDraftRevision = state.newsDraftRevision + 1,
                        newsImageRevision = state.newsImageRevision + 1,
                        isUploadingNewsImage = false,
                    )
                }
            } finally {
                val finished = finishNewsUpload(operation)
                if (failed && finished && currentCoroutineContext().isActive) onFailure()
            }
        }
    }

    fun clearNewsImage() {
        uiState.update {
            it.copy(
                newsDraft = it.newsDraft.copy(urlImage = ""),
                newsDraftRevision = it.newsDraftRevision + 1,
                newsImageRevision = it.newsImageRevision + 1,
                isUploadingNewsImage = false,
            )
        }
    }

    fun uploadSharedProfileImageFromUri(sourceUri: Uri, onFailure: () -> Boolean) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = ProfileSessionContext.from(initialState, mode)
        if (initialState.isUploadingSharedProfileImage ||
            initialState.isSavingSharedProfile ||
            initialState.isDeletingSharedProfile
        ) return
        val editorRevision = initialState.sharedProfileEditorRevision
        scope.launch {
            val token = beginProfileUpload(context) ?: return@launch
            val uploaded = try {
                imagePipelineManager.processAndUpload(
                    sourceUri = sourceUri,
                    ownerId = mode.member.id,
                    namespace = ImageUploadNamespace.SHARED_PROFILES,
                    entityId = mode.member.id,
                    nameHint = mode.member.displayName,
                ).also { currentCoroutineContext().ensureActive() }
            } catch (cancellation: CancellationException) {
                finishProfileUpload(context, token)
                throw cancellation
            } catch (_: Exception) {
                null
            }
            if (!isCurrentProfileUpload(context, token, editorRevision)) {
                finishProfileUpload(context, token)
                return@launch
            }
            if (uploaded == null) {
                finishProfileUpload(context, token)
                currentCoroutineContext().ensureActive()
                if (!onFailure()) emitMessage(R.string.feedback_shared_profile_image_upload_failed)
                return@launch
            }
            updateProfileStateIfCurrent(context) {
                it.copy(
                    sharedProfileDraft = it.sharedProfileDraft.copy(photoUrl = uploaded.downloadUrl),
                    sharedProfileEditorRevision = it.sharedProfileEditorRevision + 1,
                )
            }
            finishProfileUpload(context, token)
            emitMessage(R.string.feedback_shared_profile_image_uploaded)
        }
    }

    fun clearSharedProfileImage() {
        uiState.update {
            it.copy(
                sharedProfileDraft = it.sharedProfileDraft.copy(photoUrl = ""),
                sharedProfileEditorRevision = it.sharedProfileEditorRevision + 1,
            )
        }
    }

    fun deleteNews(
        newsId: String,
        requestRevision: Long,
        onFailure: () -> Unit = {},
        onSuccess: () -> Unit = {},
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        if (!isCurrentCommunitySession(context)) return
        if (!mode.member.canPublishNews) {
            emitMessage(R.string.feedback_only_admin_delete_news)
            return
        }
        val deletionOwnership = NewsDeletionOwnership(
            newsId = newsId,
            requestRevision = requestRevision,
            editorRevision = initialState.newsDeletionEditorRevision,
        )
        if (!deletionOwnership.matchesRequest(initialState) ||
            !deletionOwnership.matchesOrigin(initialState) ||
            initialState.newsFeed.none { it.id == newsId }
        ) return
        val operation = beginNewsMutation(
            context = context,
            kind = NewsMutationKind.DELETE,
            deletionOwnership = deletionOwnership,
        ) ?: return

        scope.launch {
            if (!isCurrentNewsMutation(operation)) return@launch
            if (!isCurrentNewsDeletionRequest(operation) || uiState.value.newsFeed.none { it.id == newsId }) {
                finishNewsMutation(operation)
                return@launch
            }
            val deleted = try {
                newsRepository.deleteNews(newsId)
            } catch (cancellation: CancellationException) {
                finishNewsMutation(operation)
                throw cancellation
            } catch (_: Exception) {
                false
            }
            val operationContext = currentCoroutineContext()
            if (!operationContext.isActive) {
                finishNewsMutation(operation)
                operationContext.ensureActive()
            }
            if (!deleted) {
                var requestWasCurrent = false
                val applied = completeNewsMutation(operation) { state ->
                    requestWasCurrent = deletionOwnership.matchesRequest(state) && deletionOwnership.matchesOrigin(state)
                    if (requestWasCurrent) {
                        state.copy(pendingNewsDeletionId = null, newsDeletionEditorRevision = null)
                    } else {
                        state
                    }
                }
                if (applied && requestWasCurrent) onFailure()
                return@launch
            }
            if (!isCurrentNewsMutation(operation)) return@launch
            if (!invalidateNewsRefresh(context)) return@launch
            var requestWasCurrent = false
            var originWasCurrent = false
            val applied = completeNewsMutation(operation) { state ->
                requestWasCurrent = deletionOwnership.matchesRequest(state)
                originWasCurrent = deletionOwnership.matchesOrigin(state)
                val deletedArticleWasBeingEdited = deletionOwnership.editorRevision != null && originWasCurrent
                val remainingNews = state.newsFeed.filterNot { article -> article.id == newsId }
                state.copy(
                    latestNews = remainingNews.filter(NewsArticle::active).take(3),
                    newsFeed = remainingNews,
                    newsDraft = if (deletedArticleWasBeingEdited) NewsDraft() else state.newsDraft,
                    editingNewsId = if (deletedArticleWasBeingEdited) null else state.editingNewsId,
                    newsEditorRevision = if (deletedArticleWasBeingEdited) {
                        state.newsEditorRevision + 1
                    } else {
                        state.newsEditorRevision
                    },
                    newsDraftRevision = if (deletedArticleWasBeingEdited) {
                        state.newsDraftRevision + 1
                    } else {
                        state.newsDraftRevision
                    },
                    newsImageRevision = if (deletedArticleWasBeingEdited) {
                        state.newsImageRevision + 1
                    } else {
                        state.newsImageRevision
                    },
                    isUploadingNewsImage = if (deletedArticleWasBeingEdited) {
                        false
                    } else {
                        state.isUploadingNewsImage
                    },
                    pendingNewsDeletionId = if (requestWasCurrent) {
                        null
                    } else {
                        state.pendingNewsDeletionId
                    },
                    newsDeletionEditorRevision = if (requestWasCurrent) null else state.newsDeletionEditorRevision,
                )
            }
            if (!applied) return@launch
            if (requestWasCurrent && originWasCurrent) {
                onSuccess()
            }
            startNewsRefreshCycle { state ->
                originWasCurrent && deletionOwnership.matchesGeneration(state) &&
                    isCurrentCommunitySession(context, state)
            }
        }
    }

    fun sendNotification(
        onFailure: ((EditorConfirmationIdentity) -> Unit)? = null,
        onSuccess: (NotificationSendResult) -> Unit = {},
    ) {
        val initialState = uiState.value
        val mode = initialState.mode as? SessionMode.Authorized ?: return
        val context = CommunitySessionContext.from(initialState, mode)
        if (!isCurrentCommunitySession(context)) return
        if (!mode.member.canSendAdminNotifications) {
            emitMessage(R.string.feedback_only_admin_send_notification)
            return
        }

        if (initialState.isSendingNotification) return
        val draft = initialState.notificationDraft
        if (!draft.hasRequiredFields) return
        val editorOwnership = NotificationEditorOwnership(
            editorGeneration = initialState.notificationEditorRevision,
            draftRevision = initialState.notificationDraftRevision,
        )
        val operation = beginNotificationMutation(
            context = context,
            editorOwnership = editorOwnership,
        ) ?: return

        scope.launch {
            if (!isCurrentNotificationMutation(operation)) return@launch
            val sent = try {
                notificationRepository.sendNotification(
                    NotificationEvent(
                        id = "",
                        title = draft.title.trim(),
                        body = draft.body.trim(),
                        type = "admin_broadcast",
                        target = draft.audience.toTarget(),
                        userIds = emptyList(),
                        segmentType = draft.audience.toSegmentType(),
                        targetRole = draft.audience.toTargetRole(),
                        createdBy = mode.member.id,
                        sentAtMillis = nowMillisProvider(),
                        weekKey = null,
                    ),
                ).also { currentCoroutineContext().ensureActive() }
            } catch (cancellation: CancellationException) {
                finishNotificationMutation(operation)
                throw cancellation
            } catch (_: Exception) {
                val shouldEmitFeedback = isCurrentNotificationMutationEditor(operation)
                if (finishNotificationMutation(operation) && shouldEmitFeedback) {
                    currentCoroutineContext().ensureActive()
                    if (onFailure == null) {
                        emitMessage(R.string.feedback_unable_save_changes)
                    } else {
                        onFailure(editorOwnership.toConfirmationIdentity())
                    }
                }
                return@launch
            }
            if (!isCurrentNotificationMutation(operation)) return@launch
            if (!shouldDeferBackgroundNotificationsRefresh() && !invalidateNotificationsRefresh(context)) return@launch
            var editorWasCurrent = false
            var postAcknowledgementOwnership: NotificationEditorOwnership? = null
            val applied = completeNotificationMutation(operation) { state ->
                editorWasCurrent = editorOwnership.matches(state)
                val isVisible = sent.isVisibleTo(mode.member)
                val notifications = if (isVisible) {
                    buildList {
                        addAll(state.notificationsFeed.filterNot { event -> event.id == sent.id })
                        add(sent)
                    }.sortedByDescending(NotificationEvent::sentAtMillis)
                } else {
                    state.notificationsFeed
                }
                val pendingAcknowledgements = if (isVisible) {
                    buildList {
                        addAll(
                            state.pendingNotificationAcknowledgements.filterNot { event ->
                                event.id == sent.id
                            },
                        )
                        add(sent)
                    }.sortedByDescending(NotificationEvent::sentAtMillis)
                } else {
                    state.pendingNotificationAcknowledgements
                }
                state.copy(
                    notificationsFeed = notifications,
                    pendingNotificationAcknowledgements = pendingAcknowledgements,
                    notificationDraft = if (editorWasCurrent) {
                        NotificationDraft()
                    } else {
                        state.notificationDraft
                    },
                    notificationDraftRevision = if (editorWasCurrent) {
                        state.notificationDraftRevision + 1
                    } else {
                        state.notificationDraftRevision
                    },
                ).also { updatedState ->
                    if (editorWasCurrent) {
                        postAcknowledgementOwnership = NotificationEditorOwnership(
                            editorGeneration = updatedState.notificationEditorRevision,
                            draftRevision = updatedState.notificationDraftRevision,
                        )
                    }
                }
            }
            if (!applied) return@launch
            if (editorWasCurrent) {
                onSuccess(
                    NotificationSendResult(
                        confirmationIdentity = checkNotNull(postAcknowledgementOwnership)
                            .toConfirmationIdentity(),
                    ),
                )
            }
            if (!shouldDeferBackgroundNotificationsRefresh()) {
                startNotificationsRefreshCycle(
                    shouldEmitFailureFeedback = { state ->
                        postAcknowledgementOwnership?.matches(state) == true &&
                            isCurrentCommunitySession(context, state)
                    },
                )
            }
        }
    }

    private fun scheduleNewsRetry(
        context: CommunitySessionContext,
        shouldEmitFailureFeedback: (SessionUiState) -> Boolean,
        onTerminalFailure: ((Long) -> Unit)?,
    ): Boolean {
        val retryDelayMillis = automaticLoadRetryDelayMillis ?: return false
        lateinit var retryJob: Job
        retryJob = scope.launch(start = CoroutineStart.LAZY) {
            delay(retryDelayMillis)
            if (newsRetryJob !== retryJob) return@launch
            newsRetryJob = null
            if (!isCurrentCommunitySession(context)) return@launch
            refreshNewsAttempt(shouldEmitFailureFeedback, onTerminalFailure, retryOnFailure = false)
        }
        newsRetryJob?.cancel()
        newsRetryJob = retryJob
        retryJob.start()
        return true
    }

    private fun scheduleNotificationsRetry(
        context: CommunitySessionContext,
        visit: NotificationsInboxVisit?,
        shouldEmitFailureFeedback: (SessionUiState) -> Boolean,
        retryDelayMillis: Long,
    ) {
        lateinit var retryJob: Job
        retryJob = scope.launch(start = CoroutineStart.LAZY) {
            delay(retryDelayMillis)
            if (notificationsRetry?.job !== retryJob) return@launch
            notificationsRetry = null
            if (!isCurrentCommunitySession(context)) return@launch
            refreshNotificationsAttempt(visit, shouldEmitFailureFeedback, retryOnFailure = false)
        }
        notificationsRetry?.job?.cancel()
        notificationsRetry = NotificationsRetry(visit, retryJob)
        retryJob.start()
    }

    private fun beginNewsMutation(
        context: CommunitySessionContext,
        kind: NewsMutationKind,
        editorOwnership: NewsEditorOwnership? = null,
        deletionOwnership: NewsDeletionOwnership? = null,
    ): ActiveNewsMutation? {
        if (!isCurrentCommunitySession(context)) return null
        val ownsCurrentState = when (kind) {
            NewsMutationKind.SAVE -> editorOwnership?.matches(uiState.value) == true
            NewsMutationKind.DELETE -> deletionOwnership?.matchesRequest(uiState.value) == true
        }
        if (!ownsCurrentState) return null
        val activeMutation = activeNewsMutation
        if (activeMutation?.context == context ||
            (activeMutation == null &&
                (uiState.value.isSavingNews || uiState.value.isDeletingNews)) ||
            uiState.value.isUploadingNewsImage ||
            activeNewsUpload?.context == context
        ) return null

        nextNewsMutationToken += 1
        val operation = ActiveNewsMutation(
            context = context,
            token = nextNewsMutationToken,
            kind = kind,
            editorOwnership = editorOwnership,
            deletionOwnership = deletionOwnership,
        )
        activeNewsMutation = operation
        val began = when (kind) {
            NewsMutationKind.SAVE -> updateNewsEditorIfCurrent(
                context = context,
                editorOwnership = checkNotNull(editorOwnership),
            ) { it.copy(isSavingNews = true) }

            NewsMutationKind.DELETE -> updateNewsDeletionRequestIfCurrent(
                context = context,
                deletionOwnership = checkNotNull(deletionOwnership),
            ) {
                it.copy(isDeletingNews = true)
            }
        }
        if (!began) {
            if (activeNewsMutation == operation) activeNewsMutation = null
            return null
        }
        return operation
    }

    private fun isCurrentNewsMutation(operation: ActiveNewsMutation): Boolean =
        activeNewsMutation == operation && isCurrentCommunitySession(operation.context)

    private fun isCurrentNewsMutationEditor(operation: ActiveNewsMutation): Boolean =
        isCurrentNewsMutation(operation) && operation.editorOwnership?.matches(uiState.value) == true

    private fun isCurrentNewsDeletionRequest(operation: ActiveNewsMutation): Boolean =
        isCurrentNewsMutation(operation) &&
            operation.deletionOwnership?.let {
                it.matchesRequest(uiState.value) && it.matchesOrigin(uiState.value)
            } == true

    private fun completeNewsMutation(
        operation: ActiveNewsMutation,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentNewsMutation(operation)) return false
        activeNewsMutation = null
        return updateCommunityStateIfCurrent(operation.context) { state ->
            transform(state).copy(
                isSavingNews = false,
                isDeletingNews = false,
            )
        }
    }

    private fun finishNewsMutation(operation: ActiveNewsMutation): Boolean {
        if (activeNewsMutation != operation) return false
        activeNewsMutation = null
        return updateCommunityStateIfCurrent(operation.context) {
            it.copy(
                isSavingNews = false,
                isDeletingNews = false,
            )
        }
    }

    private fun beginNotificationMutation(
        context: CommunitySessionContext,
        editorOwnership: NotificationEditorOwnership,
    ): ActiveNotificationMutation? {
        if (!isCurrentNotificationEditor(context, editorOwnership)) return null
        val activeMutation = activeNotificationMutation
        if (activeMutation?.context == context ||
            (activeMutation == null && uiState.value.isSendingNotification)
        ) return null

        nextNotificationMutationToken += 1
        val operation = ActiveNotificationMutation(
            context = context,
            token = nextNotificationMutationToken,
            editorOwnership = editorOwnership,
        )
        activeNotificationMutation = operation
        if (!updateNotificationEditorIfCurrent(context, editorOwnership) {
                it.copy(isSendingNotification = true)
            }
        ) {
            if (activeNotificationMutation == operation) activeNotificationMutation = null
            return null
        }
        return operation
    }

    private fun isCurrentNotificationMutation(operation: ActiveNotificationMutation): Boolean =
        activeNotificationMutation == operation && isCurrentCommunitySession(operation.context)

    private fun isCurrentNotificationMutationEditor(operation: ActiveNotificationMutation): Boolean =
        isCurrentNotificationMutation(operation) && operation.editorOwnership.matches(uiState.value)

    private fun completeNotificationMutation(
        operation: ActiveNotificationMutation,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentNotificationMutation(operation)) return false
        activeNotificationMutation = null
        return updateCommunityStateIfCurrent(operation.context) { state ->
            transform(state).copy(isSendingNotification = false)
        }
    }

    private fun finishNotificationMutation(operation: ActiveNotificationMutation): Boolean {
        if (activeNotificationMutation != operation) return false
        activeNotificationMutation = null
        return updateCommunityStateIfCurrent(operation.context) {
            it.copy(isSendingNotification = false)
        }
    }

    private fun beginNewsRefresh(context: CommunitySessionContext): Long? {
        if (!isCurrentCommunitySession(context)) return null
        nextNewsRefreshToken += 1
        val operation = ActiveCommunityOperation(context, nextNewsRefreshToken)
        activeNewsRefresh = operation
        if (!updateCommunityStateIfCurrent(context) {
                it.copy(isLoadingNews = true, newsReadRevision = operation.token)
            }
        ) {
            if (activeNewsRefresh == operation) activeNewsRefresh = null
            return null
        }
        return operation.token
    }

    private fun completeNewsRefresh(
        context: CommunitySessionContext,
        token: Long,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        val operation = ActiveCommunityOperation(context, token)
        if (activeNewsRefresh != operation || !isCurrentCommunitySession(context)) return false
        activeNewsRefresh = null
        return updateCommunityStateIfCurrent(context, transform)
    }

    private fun finishNewsRefresh(context: CommunitySessionContext, token: Long): Boolean {
        val operation = ActiveCommunityOperation(context, token)
        if (activeNewsRefresh != operation) return false
        activeNewsRefresh = null
        return updateCommunityStateIfCurrent(context) { it.copy(isLoadingNews = false) }
    }

    private fun currentNotificationsInboxVisit(state: SessionUiState = uiState.value): NotificationsInboxVisit? =
        notificationsInboxVisit?.takeIf { isCurrentCommunitySession(it.context, state) }

    private fun shouldDeferBackgroundNotificationsRefresh(): Boolean {
        val state = uiState.value
        val visit = currentNotificationsInboxVisit(state) ?: return false
        // A background read must not replace a claimed load or consume a pending deep link.
        return state.notificationInboxLoadState == NotificationInboxLoadState.LOADING || visit.openingEventId != null
    }

    private fun isCurrentNotificationsInboxVisit(
        visit: NotificationsInboxVisit?,
        state: SessionUiState = uiState.value,
    ): Boolean = visit != null && notificationsInboxVisit === visit && isCurrentCommunitySession(visit.context, state)

    private fun beginNotificationsRefresh(
        context: CommunitySessionContext,
        visit: NotificationsInboxVisit?,
    ): Long? {
        if (!isCurrentCommunitySession(context)) return null
        nextNotificationsRefreshToken += 1
        if (visit != null || currentNotificationsInboxVisit() == null) activeNotificationDetail = null
        val operation = ActiveCommunityOperation(context, nextNotificationsRefreshToken)
        activeNotificationsRefresh = operation
        if (!updateCommunityStateIfCurrent(context) { state ->
                val keepInboxDetail = visit == null && currentNotificationsInboxVisit(state) != null
                state.copy(
                    isLoadingNotifications = true,
                    notificationInboxLoadState = if (isCurrentNotificationsInboxVisit(visit, state)) {
                        NotificationInboxLoadState.LOADING
                    } else {
                        state.notificationInboxLoadState
                    },
                    notificationShiftDetail = state.notificationShiftDetail.takeIf { keepInboxDetail },
                    loadingNotificationDetailEventId = state.loadingNotificationDetailEventId.takeIf { keepInboxDetail },
                    notificationDetailFailureToken = state.notificationDetailFailureToken.takeIf { keepInboxDetail },
                    showPushNotificationPermissionDialog = if (visit?.needsPermissionCheck == true) {
                        false
                    } else {
                        state.showPushNotificationPermissionDialog
                    },
                )
            }
        ) {
            if (activeNotificationsRefresh == operation) activeNotificationsRefresh = null
            return null
        }
        return operation.token
    }

    private fun completeNotificationsRefresh(
        context: CommunitySessionContext,
        token: Long,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        val operation = ActiveCommunityOperation(context, token)
        if (activeNotificationsRefresh != operation || !isCurrentCommunitySession(context)) return false
        activeNotificationsRefresh = null
        return updateCommunityStateIfCurrent(context, transform)
    }

    private fun finishCancelledNotificationsRefresh(
        context: CommunitySessionContext,
        token: Long,
        visit: NotificationsInboxVisit?,
    ) {
        completeNotificationsRefresh(context, token) { state ->
            state.copy(
                isLoadingNotifications = false,
                notificationInboxLoadState = if (isCurrentNotificationsInboxVisit(visit, state)) {
                    NotificationInboxLoadState.IDLE
                } else {
                    state.notificationInboxLoadState
                },
            )
        }
    }

    private fun finishNotificationDetail(operation: ActiveCommunityOperation, failedEventId: String? = null) {
        if (activeNotificationDetail != operation) return
        activeNotificationDetail = null
        updateCommunityStateIfCurrent(operation.context) { state ->
            val showsFailure = failedEventId != null && state.loadingNotificationDetailEventId == failedEventId
            state.copy(
                notificationShiftDetail = null,
                loadingNotificationDetailEventId = null,
                notificationDetailFailureToken = operation.token.takeIf { showsFailure },
            )
        }
    }

    private fun invalidateNewsRefresh(context: CommunitySessionContext): Boolean {
        if (!isCurrentCommunitySession(context)) return false
        if (activeNewsRefresh?.context == context) activeNewsRefresh = null
        return true
    }

    private fun invalidateNotificationsRefresh(context: CommunitySessionContext): Boolean {
        if (!isCurrentCommunitySession(context)) return false
        if (activeNotificationsRefresh?.context == context) activeNotificationsRefresh = null
        return true
    }

    private fun beginNewsUpload(
        context: CommunitySessionContext,
        imageOwnership: NewsImageOwnership,
    ): ActiveNewsUpload? {
        if (!isCurrentNewsImage(context, imageOwnership)) return null
        if (uiState.value.isUploadingNewsImage ||
            uiState.value.isSavingNews ||
            uiState.value.isDeletingNews ||
            activeNewsMutation?.context == context ||
            activeNewsUpload?.context == context
        ) return null
        nextNewsUploadToken += 1
        val operation = ActiveNewsUpload(
            context = context,
            token = nextNewsUploadToken,
            imageOwnership = imageOwnership,
        )
        activeNewsUpload = operation
        val began = updateNewsImageIfCurrent(context, imageOwnership) {
            it.copy(isUploadingNewsImage = true)
        }
        if (!began) {
            if (activeNewsUpload == operation) activeNewsUpload = null
            return null
        }
        return operation
    }

    private fun isCurrentNewsUpload(operation: ActiveNewsUpload): Boolean =
        activeNewsUpload == operation &&
            isCurrentNewsImage(operation.context, operation.imageOwnership)

    private fun finishNewsUpload(operation: ActiveNewsUpload): Boolean {
        if (activeNewsUpload != operation) return false
        activeNewsUpload = null
        return updateNewsImageIfCurrent(operation.context, operation.imageOwnership) {
            it.copy(isUploadingNewsImage = false)
        }
    }

    private fun isCurrentNewsImage(
        context: CommunitySessionContext,
        imageOwnership: NewsImageOwnership,
        state: SessionUiState = uiState.value,
    ): Boolean = isCurrentCommunitySession(context, state) && imageOwnership.matches(state)

    private fun updateNewsImageIfCurrent(
        context: CommunitySessionContext,
        imageOwnership: NewsImageOwnership,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentNewsImage(context, imageOwnership)) return false
        var didUpdate = false
        uiState.update { state ->
            if (isCurrentNewsImage(context, imageOwnership, state)) {
                didUpdate = true
                transform(state)
            } else {
                state
            }
        }
        return didUpdate
    }

    private fun isCurrentNewsEditor(
        context: CommunitySessionContext,
        editorOwnership: NewsEditorOwnership,
        state: SessionUiState = uiState.value,
    ): Boolean = isCurrentCommunitySession(context, state) && editorOwnership.matches(state)

    private fun updateNewsEditorIfCurrent(
        context: CommunitySessionContext,
        editorOwnership: NewsEditorOwnership,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentNewsEditor(context, editorOwnership)) return false
        var didUpdate = false
        uiState.update { state ->
            if (isCurrentNewsEditor(context, editorOwnership, state)) {
                didUpdate = true
                transform(state)
            } else {
                state
            }
        }
        return didUpdate
    }

    private fun updateNewsDeletionRequestIfCurrent(
        context: CommunitySessionContext,
        deletionOwnership: NewsDeletionOwnership,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentCommunitySession(context) ||
            !deletionOwnership.matchesRequest(uiState.value)
        ) return false
        var didUpdate = false
        uiState.update { state ->
            if (
                isCurrentCommunitySession(context, state) &&
                deletionOwnership.matchesRequest(state)
            ) {
                didUpdate = true
                transform(state)
            } else {
                state
            }
        }
        return didUpdate
    }

    private fun isCurrentNotificationEditor(
        context: CommunitySessionContext,
        editorOwnership: NotificationEditorOwnership,
        state: SessionUiState = uiState.value,
    ): Boolean = isCurrentCommunitySession(context, state) && editorOwnership.matches(state)

    private fun updateNotificationEditorIfCurrent(
        context: CommunitySessionContext,
        editorOwnership: NotificationEditorOwnership,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentNotificationEditor(context, editorOwnership)) return false
        var didUpdate = false
        uiState.update { state ->
            if (isCurrentNotificationEditor(context, editorOwnership, state)) {
                didUpdate = true
                transform(state)
            } else {
                state
            }
        }
        return didUpdate
    }

    private fun isCurrentCommunitySession(
        context: CommunitySessionContext,
        state: SessionUiState = uiState.value,
    ): Boolean {
        val currentMode = state.mode as? SessionMode.Authorized ?: return false
        return runtimeEnvironmentProvider() == context.environment &&
            CommunitySessionContext.from(state, currentMode) == context
    }

    private fun updateCommunityStateIfCurrent(
        context: CommunitySessionContext,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentCommunitySession(context)) return false
        var didUpdate = false
        uiState.update { state ->
            if (isCurrentCommunitySession(context, state)) {
                didUpdate = true
                transform(state)
            } else {
                state
            }
        }
        return didUpdate
    }

    private fun isCurrentProfileSession(
        context: ProfileSessionContext,
        state: SessionUiState = uiState.value,
    ): Boolean {
        val currentMode = state.mode as? SessionMode.Authorized ?: return false
        return state.sessionEpoch == context.epoch &&
            currentMode.principal.uid == context.principalUid &&
            currentMode.member.id == context.memberId
    }

    private fun isCurrentProfileEditor(
        context: ProfileSessionContext,
        editorRevision: Long,
        state: SessionUiState = uiState.value,
    ): Boolean = isCurrentProfileSession(context, state) &&
        state.sharedProfileEditorRevision == editorRevision

    private fun updateProfileStateIfCurrent(
        context: ProfileSessionContext,
        transform: (SessionUiState) -> SessionUiState,
    ): Boolean {
        if (!isCurrentProfileSession(context)) return false
        var didUpdate = false
        uiState.update { state ->
            if (isCurrentProfileSession(context, state)) {
                didUpdate = true
                transform(state)
            } else {
                state
            }
        }
        return didUpdate
    }

    private fun beginProfileMutation(context: ProfileSessionContext, isDelete: Boolean): Long? {
        if (!isCurrentProfileSession(context)) return null
        val activeMutation = activeProfileMutation
        if (activeMutation?.context == context ||
            (activeMutation == null &&
                (uiState.value.isSavingSharedProfile || uiState.value.isDeletingSharedProfile))
        ) return null
        if (uiState.value.isUploadingSharedProfileImage) return null

        nextProfileMutationToken += 1
        val token = nextProfileMutationToken
        activeProfileMutation = ActiveProfileMutation(context, token)
        val updated = updateProfileStateIfCurrent(context) {
            if (isDelete) {
                it.copy(isDeletingSharedProfile = true)
            } else {
                it.copy(isSavingSharedProfile = true)
            }
        }
        if (!updated) {
            activeProfileMutation = null
            return null
        }
        return token
    }

    private fun isCurrentProfileMutation(context: ProfileSessionContext, token: Long): Boolean =
        activeProfileMutation == ActiveProfileMutation(context, token) && isCurrentProfileSession(context)

    private fun finishProfileMutation(context: ProfileSessionContext, token: Long) {
        if (activeProfileMutation != ActiveProfileMutation(context, token)) return
        activeProfileMutation = null
        updateProfileStateIfCurrent(context) {
            it.copy(
                isSavingSharedProfile = false,
                isDeletingSharedProfile = false,
            )
        }
    }

    private fun beginProfileUpload(context: ProfileSessionContext): Long? {
        if (!isCurrentProfileSession(context)) return null
        val activeUpload = activeProfileUpload
        if (activeUpload?.context == context ||
            (activeUpload == null && uiState.value.isUploadingSharedProfileImage)
        ) return null
        if (uiState.value.isSavingSharedProfile || uiState.value.isDeletingSharedProfile) return null

        nextProfileUploadToken += 1
        val token = nextProfileUploadToken
        activeProfileUpload = ActiveProfileUpload(context, token)
        if (!updateProfileStateIfCurrent(context) { it.copy(isUploadingSharedProfileImage = true) }) {
            activeProfileUpload = null
            return null
        }
        return token
    }

    private fun isCurrentProfileUpload(
        context: ProfileSessionContext,
        token: Long,
        editorRevision: Long,
    ): Boolean = activeProfileUpload == ActiveProfileUpload(context, token) &&
        isCurrentProfileEditor(context, editorRevision)

    private fun finishProfileUpload(context: ProfileSessionContext, token: Long) {
        if (activeProfileUpload != ActiveProfileUpload(context, token)) return
        activeProfileUpload = null
        updateProfileStateIfCurrent(context) { it.copy(isUploadingSharedProfileImage = false) }
    }
}

private data class ProfileSessionContext(
    val epoch: Long,
    val principalUid: String,
    val memberId: String,
) {
    companion object {
        fun from(state: SessionUiState, mode: SessionMode.Authorized) = ProfileSessionContext(
            epoch = state.sessionEpoch,
            principalUid = mode.principal.uid,
            memberId = mode.member.id,
        )
    }
}

private class NotificationsInboxVisit(
    val context: CommunitySessionContext,
    var openingEventId: String?,
    var needsPermissionCheck: Boolean = true,
)

private data class NotificationsRetry(val visit: NotificationsInboxVisit?, val job: Job)

private data class CommunitySessionContext(
    val epoch: Long,
    val environment: String?,
    val principalUid: String,
    val authenticatedMemberId: String,
    val memberId: String,
    val capabilities: Set<AccessCapability>,
    val roles: Set<MemberRole>,
) {
    companion object {
        fun from(state: SessionUiState, mode: SessionMode.Authorized) = CommunitySessionContext(
            epoch = state.sessionEpoch,
            environment = state.sessionEnvironment,
            principalUid = mode.principal.uid,
            authenticatedMemberId = mode.authenticatedMember.id,
            memberId = mode.member.id,
            capabilities = MemberPermissionMatrix.capabilitiesFor(mode.member).toSet(),
            roles = mode.member.roles.toSet(),
        )
    }
}

private data class ActiveCommunityOperation(
    val context: CommunitySessionContext,
    val token: Long,
)

private enum class NewsMutationKind {
    SAVE,
    DELETE,
}

private data class ActiveNewsMutation(
    val context: CommunitySessionContext,
    val token: Long,
    val kind: NewsMutationKind,
    val editorOwnership: NewsEditorOwnership?,
    val deletionOwnership: NewsDeletionOwnership?,
)

private data class ActiveNotificationMutation(
    val context: CommunitySessionContext,
    val token: Long,
    val editorOwnership: NotificationEditorOwnership,
)

private data class ActiveNewsUpload(
    val context: CommunitySessionContext,
    val token: Long,
    val imageOwnership: NewsImageOwnership,
)

private data class NewsEditorOwnership(
    val editingNewsId: String?,
    val editorGeneration: Long,
    val draftRevision: Long,
) {
    fun matches(state: SessionUiState): Boolean = state.editingNewsId == editingNewsId &&
        state.newsEditorRevision == editorGeneration &&
        state.newsDraftRevision == draftRevision

    fun toConfirmationIdentity() = EditorConfirmationIdentity(
        editorGeneration = editorGeneration,
        draftRevision = draftRevision,
    )
}

private data class NewsImageOwnership(
    val editingNewsId: String?,
    val editorGeneration: Long,
    val imageRevision: Long,
) {
    fun matches(state: SessionUiState): Boolean = state.editingNewsId == editingNewsId &&
        state.newsEditorRevision == editorGeneration &&
        state.newsImageRevision == imageRevision
}

private data class NotificationEditorOwnership(
    val editorGeneration: Long,
    val draftRevision: Long,
) {
    fun matches(state: SessionUiState): Boolean =
        state.notificationEditorRevision == editorGeneration &&
            state.notificationDraftRevision == draftRevision

    fun toConfirmationIdentity() = EditorConfirmationIdentity(
        editorGeneration = editorGeneration,
        draftRevision = draftRevision,
    )
}

private data class NewsDeletionOwnership(
    val newsId: String,
    val requestRevision: Long,
    val editorRevision: Long?,
) {
    fun matchesRequest(state: SessionUiState): Boolean =
        state.pendingNewsDeletionId == newsId &&
            state.newsDeletionRequestRevision == requestRevision

    fun matchesGeneration(state: SessionUiState): Boolean =
        state.newsDeletionRequestRevision == requestRevision

    fun matchesOrigin(state: SessionUiState): Boolean =
        editorRevision == null || (state.editingNewsId == newsId && state.newsEditorRevision == editorRevision)
}

private data class ActiveProfileMutation(
    val context: ProfileSessionContext,
    val token: Long,
)

private data class ActiveProfileUpload(
    val context: ProfileSessionContext,
    val token: Long,
)
