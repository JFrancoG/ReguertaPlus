package com.reguerta.user.presentation.root

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reguerta.user.data.bylaws.InMemoryBylawsKnowledgeSource
import com.reguerta.user.data.media.ImagePipelineManager
import com.reguerta.user.domain.access.AuthSessionProvider
import com.reguerta.user.domain.access.MemberRepository
import com.reguerta.user.domain.access.ResolveAuthorizedSessionUseCase
import com.reguerta.user.domain.access.NoOpSessionEnvironmentRouter
import com.reguerta.user.domain.access.SessionEnvironmentRouter
import com.reguerta.user.domain.access.SessionRefreshPolicy
import com.reguerta.user.domain.access.SessionRefreshTrigger
import com.reguerta.user.domain.access.UpsertMemberByAdminUseCase
import com.reguerta.user.domain.calendar.DeliveryCalendarRepository
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.bylaws.BylawsEvidenceRetriever
import com.reguerta.user.domain.bylaws.BylawsKnowledgeSource
import com.reguerta.user.domain.bylaws.BylawsOnDeviceAssistant
import com.reguerta.user.domain.bylaws.PdfOnlyBylawsOnDeviceAssistant
import com.reguerta.user.domain.commitments.SeasonalCommitmentRepository
import com.reguerta.user.domain.devices.AuthorizedDeviceRegistrar
import com.reguerta.user.domain.freshness.CriticalDataFreshnessLocalRepository
import com.reguerta.user.domain.freshness.ResolveCriticalDataFreshnessUseCase
import com.reguerta.user.domain.news.NewsRepository
import com.reguerta.user.domain.notifications.NotificationRepository
import com.reguerta.user.domain.notifications.PushNotificationPermissionProvider
import com.reguerta.user.domain.notifications.ShiftNotificationDetailRepository
import com.reguerta.user.domain.profiles.SharedProfileRepository
import com.reguerta.user.domain.products.ProductRepository
import com.reguerta.user.domain.products.EcoBasketPricingAdminSession
import com.reguerta.user.domain.products.EcoBasketPricingRepository
import com.reguerta.user.domain.products.EcoBasketPricingWeek
import com.reguerta.user.domain.shifts.ShiftPlanningRequest
import com.reguerta.user.domain.shifts.ShiftPlanningRequestRepository
import com.reguerta.user.domain.shifts.ShiftRepository
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapRequestRepository
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejection
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus
import com.reguerta.user.presentation.auth.SessionAuthActions
import com.reguerta.user.presentation.auth.clearCommunitySessionState
import com.reguerta.user.presentation.bylaws.SessionBylawsActions
import com.reguerta.user.presentation.products.SessionProductActions
import com.reguerta.user.presentation.shifts.SessionShiftActions
import com.reguerta.user.presentation.shifts.ShiftSwapApplyFeedback
import com.reguerta.user.presentation.shifts.ShiftSwapCancellationFailure
import com.reguerta.user.presentation.users.SessionMemberActions
import kotlinx.coroutines.flow.MutableSharedFlow
import com.reguerta.user.presentation.shiftcoverage.coverageSession
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class SessionViewModel internal constructor(
    private val repository: MemberRepository,
    private val newsRepository: NewsRepository,
    private val notificationRepository: NotificationRepository,
    private val productRepository: ProductRepository,
    private val seasonalCommitmentRepository: SeasonalCommitmentRepository,
    private val imagePipelineManager: ImagePipelineManager,
    private val sharedProfileRepository: SharedProfileRepository,
    private val shiftRepository: ShiftRepository,
    private val deliveryCalendarRepository: DeliveryCalendarRepository,
    private val shiftPlanningRequestRepository: ShiftPlanningRequestRepository = object : ShiftPlanningRequestRepository {
        override suspend fun submitShiftPlanningRequest(request: ShiftPlanningRequest): ShiftPlanningRequest = request
    },
    private val shiftSwapRequestRepository: ShiftSwapRequestRepository = object : ShiftSwapRequestRepository {
        override suspend fun getAllShiftSwapRequests() = emptyList<com.reguerta.user.domain.shifts.ShiftSwapRequest>()
        override suspend fun createShiftSwapRequest(requestedShiftId: String, reason: String): String = ""
        override suspend fun respondToShiftSwapRequest(
            requestId: String,
            candidateShiftId: String,
            response: ShiftSwapResponseStatus,
        ) = Unit
        override suspend fun cancelShiftSwapRequest(requestId: String) = Unit
        override suspend fun applyShiftSwapRequest(requestId: String, candidateShiftId: String) = Unit
    },
    private val authSessionProvider: AuthSessionProvider,
    private val resolveAuthorizedSession: ResolveAuthorizedSessionUseCase,
    private val upsertMemberByAdmin: UpsertMemberByAdminUseCase,
    private val authorizedDeviceRegistrar: AuthorizedDeviceRegistrar = AuthorizedDeviceRegistrar { _, _, _ -> },
    private val pushNotificationPermissionProvider: PushNotificationPermissionProvider = PushNotificationPermissionProvider { true },
    private val shiftNotificationDetailRepository: ShiftNotificationDetailRepository = object :
        ShiftNotificationDetailRepository {
        override suspend fun getCurrentDetail(
            eventId: String,
            memberId: String,
        ) = throw com.reguerta.user.domain.RepositoryException(
            com.reguerta.user.domain.RepositoryErrorKind.NOT_FOUND,
            "notifications.shiftDetail",
        )
    },
    private val resolveCriticalDataFreshness: ResolveCriticalDataFreshnessUseCase,
    private val criticalDataFreshnessLocalRepository: CriticalDataFreshnessLocalRepository,
    private val sessionEnvironmentRouter: SessionEnvironmentRouter = NoOpSessionEnvironmentRouter,
    private val bylawsKnowledgeSource: BylawsKnowledgeSource = InMemoryBylawsKnowledgeSource(),
    private val bylawsEvidenceRetriever: BylawsEvidenceRetriever = BylawsEvidenceRetriever(),
    private val bylawsOnDeviceAssistant: BylawsOnDeviceAssistant = PdfOnlyBylawsOnDeviceAssistant,
    private val sessionRefreshPolicy: SessionRefreshPolicy = SessionRefreshPolicy(),
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val feedbackClockMillisProvider: () -> Long = { System.nanoTime() / 1_000_000L },
    private val runtimeEnvironmentProvider: () -> String? = { null },
    private val developImpersonationEnabled: Boolean = false,
    initialNowOverrideMillis: Long? = null,
    shiftCoverageRepository: com.reguerta.user.domain.shiftcoverage.ShiftCoverageRepository? = null,
    private val ecoBasketPricingRepository: EcoBasketPricingRepository? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        SessionUiState(nowOverrideMillis = initialNowOverrideMillis),
    )
    val uiState: StateFlow<SessionUiState> = _uiState.asStateFlow()
    internal val coverageRoute = shiftCoverageRepository?.let {
        com.reguerta.user.presentation.shiftcoverage.CoverageRouteViewModel(it, viewModelScope)
    }

    internal fun currentCoverageSession() = _uiState.value.coverageSession()

    init {
        coverageRoute?.let { route ->
            viewModelScope.launch {
                uiState.map { it.coverageSession() }.distinctUntilChanged().collect { route.bindSession(it) }
            }
        }
    }

    private val _uiEvents = MutableSharedFlow<SessionUiEvent>(replay = 0)
    val uiEvents: SharedFlow<SessionUiEvent> = _uiEvents.asSharedFlow()
    private val feedbackPresentationPolicy = SessionFeedbackPresentationPolicy()

    private val isSessionRefreshInFlight = AtomicBoolean(false)
    private var lastSessionRefreshAtMillis: Long? = null

    private val formActions by lazy {
        SessionFormActions(
            uiState = _uiState,
            emitMessage = ::emitMessage,
        )
    }

    private val productActions by lazy {
        SessionProductActions(
            uiState = _uiState,
            scope = viewModelScope,
            memberRepository = repository,
            productRepository = productRepository,
            seasonalCommitmentRepository = seasonalCommitmentRepository,
            imagePipelineManager = imagePipelineManager,
            nowMillisProvider = nowMillisProvider,
            emitMessage = ::emitMessage,
            ecoBasketPricingRepository = ecoBasketPricingRepository,
        )
    }

    private val communityActions by lazy {
        SessionCommunityActions(
            uiState = _uiState,
            scope = viewModelScope,
            newsRepository = newsRepository,
            notificationRepository = notificationRepository,
            shiftNotificationDetailRepository = shiftNotificationDetailRepository,
            sharedProfileRepository = sharedProfileRepository,
            imagePipelineManager = imagePipelineManager,
            nowMillisProvider = nowMillisProvider,
            emitMessage = ::emitMessage,
            emitEvent = ::emitEvent,
            pushNotificationPermissionProvider = pushNotificationPermissionProvider,
            runtimeEnvironmentProvider = runtimeEnvironmentProvider,
        )
    }

    private val shiftActions by lazy {
        SessionShiftActions(
            uiState = _uiState,
            scope = viewModelScope,
            shiftRepository = shiftRepository,
            deliveryCalendarRepository = deliveryCalendarRepository,
            shiftPlanningRequestRepository = shiftPlanningRequestRepository,
            shiftSwapRequestRepository = shiftSwapRequestRepository,
            nowMillisProvider = nowMillisProvider,
            emitMessage = ::emitMessage,
        )
    }

    private val authActions by lazy {
        SessionAuthActions(
            uiState = _uiState,
            scope = viewModelScope,
            memberRepository = repository,
            productRepository = productRepository,
            sharedProfileRepository = sharedProfileRepository,
            authSessionProvider = authSessionProvider,
            resolveAuthorizedSession = resolveAuthorizedSession,
            authorizedDeviceRegistrar = authorizedDeviceRegistrar,
            resolveCriticalDataFreshness = resolveCriticalDataFreshness,
            criticalDataFreshnessLocalRepository = criticalDataFreshnessLocalRepository,
            sessionEnvironmentRouter = sessionEnvironmentRouter,
            sessionRefreshPolicy = sessionRefreshPolicy,
            isSessionRefreshInFlight = isSessionRefreshInFlight,
            getLastSessionRefreshAtMillis = { lastSessionRefreshAtMillis },
            setLastSessionRefreshAtMillis = { lastSessionRefreshAtMillis = it },
            nowMillisProvider = nowMillisProvider,
            refreshNews = { communityActions.refreshNews() },
            refreshNotifications = { communityActions.refreshNotifications() },
            refreshShifts = { shiftActions.refreshShifts() },
            refreshDeliveryCalendar = { shiftActions.refreshDeliveryCalendar() },
            refreshMyOrderConsumer = { payload, additionalFence ->
                productActions.refreshMyOrderProductsForFreshness(
                    prefetchedPayload = payload,
                    additionalFence = additionalFence,
                )
            },
        )
    }

    private val memberActions by lazy {
        SessionMemberActions(
            uiState = _uiState,
            scope = viewModelScope,
            memberRepository = repository,
            upsertMemberByAdmin = upsertMemberByAdmin,
            emitMessage = ::emitMessage,
        )
    }

    private val bylawsActions by lazy {
        SessionBylawsActions(
            uiState = _uiState,
            scope = viewModelScope,
            knowledgeSource = bylawsKnowledgeSource,
            evidenceRetriever = bylawsEvidenceRetriever,
            onDeviceAssistant = bylawsOnDeviceAssistant,
            emitMessage = ::emitMessage,
        )
    }

    val isDevelopImpersonationEnabled: Boolean
        get() = developImpersonationEnabled

    fun impersonateMember(memberId: String) {
        if (!developImpersonationEnabled) return
        val mode = _uiState.value.mode as? SessionMode.Authorized ?: return
        val target = mode.members.firstOrNull { it.id == memberId && it.isActive } ?: return
        _uiState.update {
            it.clearCommunitySessionState().copy(
                sessionEpoch = it.sessionEpoch + 1,
                mode = mode.copy(member = target),
                productsFeed = emptyList(),
                productCatalogLoadState = ProductCatalogLoadState.IDLE,
                shiftsFeed = emptyList(),
                deliveryCalendarOverrides = emptyList(),
                defaultDeliveryDayOfWeek = null,
                shiftSwapRequests = emptyList(),
                dismissedShiftSwapRequestIds = emptySet(),
                acknowledgedShiftSwapRequestIds = emptySet(),
                acknowledgedShiftSwapCreates = emptyMap(),
                shiftSwapSubmissions = emptyMap(),
                shiftSwapDraft = ShiftSwapDraft(),
                shiftSwapCreateRejection = null,
                nextDeliveryShift = null,
                nextMarketShift = null,
                isLoadingShifts = false,
                hasShiftsLoadFailure = false,
                isLoadingDeliveryCalendar = false,
                isSavingDeliveryCalendar = false,
                isSubmittingShiftPlanningRequest = false,
                isUpdatingShiftSwapRequest = false,
            )
        }
        refreshNews()
        refreshNotifications()
        refreshProducts()
        refreshMyOrderProducts()
        refreshSharedProfiles()
        refreshShifts()
        refreshDeliveryCalendar()
    }

    fun clearImpersonation() {
        if (!developImpersonationEnabled) return
        val mode = _uiState.value.mode as? SessionMode.Authorized ?: return
        if (mode.member.id == mode.authenticatedMember.id) return
        _uiState.update {
            it.clearCommunitySessionState().copy(
                sessionEpoch = it.sessionEpoch + 1,
                mode = mode.copy(member = mode.authenticatedMember),
                productsFeed = emptyList(),
                productCatalogLoadState = ProductCatalogLoadState.IDLE,
                shiftsFeed = emptyList(),
                deliveryCalendarOverrides = emptyList(),
                defaultDeliveryDayOfWeek = null,
                shiftSwapRequests = emptyList(),
                dismissedShiftSwapRequestIds = emptySet(),
                acknowledgedShiftSwapRequestIds = emptySet(),
                acknowledgedShiftSwapCreates = emptyMap(),
                shiftSwapSubmissions = emptyMap(),
                shiftSwapDraft = ShiftSwapDraft(),
                shiftSwapCreateRejection = null,
                nextDeliveryShift = null,
                nextMarketShift = null,
                isLoadingShifts = false,
                hasShiftsLoadFailure = false,
                isLoadingDeliveryCalendar = false,
                isSavingDeliveryCalendar = false,
                isSubmittingShiftPlanningRequest = false,
                isUpdatingShiftSwapRequest = false,
            )
        }
        refreshNews()
        refreshNotifications()
        refreshProducts()
        refreshMyOrderProducts()
        refreshSharedProfiles()
        refreshShifts()
        refreshDeliveryCalendar()
    }

    fun setNowOverrideMillis(nowMillis: Long?) {
        DevelopmentTimeMachine.setOverrideNowMillis(nowMillis)
        _uiState.update { it.copy(nowOverrideMillis = nowMillis) }
        refreshProducts()
        refreshMyOrderProducts()
        refreshShifts()
        refreshDeliveryCalendar()
    }

    fun shiftNowByDays(days: Int) {
        val baseMillis = _uiState.value.nowOverrideMillis ?: System.currentTimeMillis()
        val shiftedMillis = baseMillis + (days * 24L * 60L * 60L * 1_000L)
        setNowOverrideMillis(shiftedMillis)
    }

    fun dismissShiftSwapActivity(requestId: String, expectedSessionEpoch: Long) {
        _uiState.update { state ->
            if (state.sessionEpoch == expectedSessionEpoch && state.mode is SessionMode.Authorized) {
                state.copy(dismissedShiftSwapRequestIds = state.dismissedShiftSwapRequestIds + requestId)
            } else {
                state
            }
        }
    }

    fun onEmailChanged(value: String) = formActions.onEmailChanged(value)

    fun onPasswordEdited() = formActions.onPasswordEdited()

    fun onRegisterEmailChanged(value: String) = formActions.onRegisterEmailChanged(value)

    fun onRegisterPasswordEdited() = formActions.onRegisterPasswordEdited()

    fun onRegisterRepeatPasswordEdited() = formActions.onRegisterRepeatPasswordEdited()

    fun onRecoverEmailChanged(value: String) = formActions.onRecoverEmailChanged(value)

    fun clearLoginForm() = formActions.clearLoginForm()

    fun invalidateLoginForm() = formActions.invalidateLoginForm()

    fun dismissLoginVerificationNotice(noticeId: Long) = formActions.dismissLoginVerificationNotice(noticeId)

    fun dismissLoginFailureNotice(noticeId: Long) = formActions.dismissLoginFailureNotice(noticeId)

    fun clearRegisterForm() = formActions.clearRegisterForm()

    fun dismissRegisterSuccessDialog() = formActions.dismissRegisterSuccessDialog()

    fun clearRecoverForm() = formActions.clearRecoverForm()

    fun dismissRecoverSuccessDialog() = formActions.dismissRecoverSuccessDialog()

    fun dismissRecoverNetworkFailureDialog() = formActions.dismissRecoverNetworkFailureDialog()

    fun dismissSessionExpiredDialog() = formActions.dismissSessionExpiredDialog()

    fun dismissUnauthorizedDialog() = formActions.dismissUnauthorizedDialog()

    fun onNewsDraftChanged(newDraft: NewsDraft) = formActions.onNewsDraftChanged(newDraft)

    fun onNotificationDraftChanged(newDraft: NotificationDraft) = formActions.onNotificationDraftChanged(newDraft)

    fun onProductDraftChanged(newDraft: ProductDraft) = formActions.onProductDraftChanged(newDraft)

    fun startCreatingNews() = formActions.startCreatingNews()

    fun startEditingNews(newsId: String) = formActions.startEditingNews(newsId)

    fun clearNewsEditor() = formActions.clearNewsEditor()

    fun clearNewsEditorIfCurrent(identity: EditorConfirmationIdentity): Boolean =
        formActions.clearNewsEditorIfCurrent(identity)

    fun startCreatingNotification() = formActions.startCreatingNotification()

    fun clearNotificationEditor() = formActions.clearNotificationEditor()

    fun clearNotificationEditorIfCurrent(identity: EditorConfirmationIdentity): Boolean =
        formActions.clearNotificationEditorIfCurrent(identity)

    fun requestNewsDeletion(newsId: String, editorRevision: Long?) =
        formActions.requestNewsDeletion(newsId, editorRevision)

    fun clearNewsDeletionRequest(requestRevision: Long) =
        formActions.clearNewsDeletionRequest(requestRevision)

    fun refreshProducts() = productActions.refreshProducts()

    fun refreshMyOrderProducts() = productActions.refreshMyOrderProducts()

    fun startCreatingProduct() = formActions.startCreatingProduct()

    fun startEditingProduct(productId: String) = formActions.startEditingProduct(productId)

    fun clearProductEditor() = formActions.clearProductEditor()

    fun uploadProductImageFromUri(sourceUri: Uri, onFailure: (Long) -> Unit, onSuccess: (Long) -> Unit) =
        productActions.uploadProductImageFromUri(sourceUri, onFailure, onSuccess)

    fun clearProductImage() = productActions.clearProductImage()

    fun saveProduct(
        onFailure: (() -> Unit)? = null,
        onSuccess: ((String) -> Unit)? = null,
    ) = productActions.saveProduct(onFailure, onSuccess)

    internal suspend fun loadEcoBasketPrice(): Double? = productActions.loadEcoBasketPrice()

    internal suspend fun loadEcoBasketPricingWeeks(): List<EcoBasketPricingWeek> =
        withEcoBasketPriceAdministration { repository, session -> repository.getEligibleWeeks(session) }

    internal suspend fun scheduleEcoBasketPrice(weekKey: String, priceCents: Long): List<EcoBasketPricingWeek> =
        withEcoBasketPriceAdministration { repository, session -> repository.schedule(session, weekKey, priceCents) }

    private suspend fun withEcoBasketPriceAdministration(
        operation: suspend (EcoBasketPricingRepository, EcoBasketPricingAdminSession) -> List<EcoBasketPricingWeek>,
    ): List<EcoBasketPricingWeek> {
        val initialState = uiState.value
        val mode = checkNotNull(initialState.mode as? SessionMode.Authorized)
        check(mode.member.id == mode.authenticatedMember.id && mode.authenticatedMember.isAdmin)
        val session = EcoBasketPricingAdminSession(mode.principal.uid, checkNotNull(runtimeEnvironmentProvider())) {
            val current = uiState.value
            val currentMode = current.mode as? SessionMode.Authorized
            check(current.sessionEpoch == initialState.sessionEpoch &&
                currentMode?.principal?.uid == mode.principal.uid && currentMode.member.id == mode.member.id &&
                currentMode.authenticatedMember.id == mode.authenticatedMember.id && currentMode.authenticatedMember.isAdmin)
        }
        return operation(checkNotNull(ecoBasketPricingRepository), session)
    }

    fun archiveProduct(
        productId: String,
        onFailure: (() -> Unit)? = null,
        onSuccess: () -> Unit = {},
    ) = productActions.archiveProduct(productId, onFailure, onSuccess)

    fun setOwnProducerCatalogVisibility(
        isEnabled: Boolean,
        onFailure: (() -> Boolean)? = null,
        onSuccess: () -> Unit = {},
    ) = productActions.setOwnProducerCatalogVisibility(isEnabled, onFailure, onSuccess)

    fun onSharedProfileDraftChanged(draft: SharedProfileDraft) = formActions.onSharedProfileDraftChanged(draft)

    fun onShiftSwapDraftChanged(draft: ShiftSwapDraft) = formActions.onShiftSwapDraftChanged(draft)

    fun onBylawsQueryChanged(value: String) = bylawsActions.onBylawsQueryChanged(value)

    fun prepareBylawsRoute() = bylawsActions.prepareBylawsRoute()

    fun prepareBylawsModel() = bylawsActions.prepareBylawsModel()

    fun cancelBylawsConsultation() = bylawsActions.cancelBylawsConsultation()

    fun clearBylawsResult() = bylawsActions.clearBylawsResult()

    fun dismissBylawsAnswerNotice(notice: BylawsAnswerNotice) = bylawsActions.dismissBylawsAnswerNotice(notice)

    fun startCreatingShiftSwap(shiftId: String, expectedSessionEpoch: Long) =
        formActions.startCreatingShiftSwap(shiftId, expectedSessionEpoch)

    fun clearShiftSwapDraft() = formActions.clearShiftSwapDraft()

    fun dismissShiftSwapCreateRejection(id: Long) = formActions.dismissShiftSwapCreateRejection(id)

    fun refreshSharedProfiles(onLoaded: () -> Unit = {}, onFailure: () -> Boolean = { false }) =
        communityActions.refreshSharedProfiles(onLoaded, onFailure)

    fun refreshShifts() = shiftActions.refreshShifts()

    fun refreshShiftBoard(reuseInFlightRead: Boolean = false, retryOnFailure: Boolean = true) =
        shiftActions.refreshShiftBoard(reuseInFlightRead, retryOnFailure)

    fun refreshDeliveryCalendar(onReadFailure: ((Long) -> Boolean)? = null) = shiftActions.refreshDeliveryCalendar(onReadFailure)

    fun saveDeliveryCalendarOverride(
        weekKey: String,
        weekday: DeliveryWeekday,
        updatedByUserId: String,
        onSuccess: () -> Unit = {},
    ) = shiftActions.saveDeliveryCalendarOverride(weekKey, weekday, updatedByUserId, onSuccess)

    fun submitShiftPlanningRequest(
        deliveryTargetSeasonStartYear: Int,
        marketTargetSeasonStartYear: Int,
        onSuccess: () -> Unit = {},
    ) = shiftActions.submitShiftPlanningRequest(
        deliveryTargetSeasonStartYear,
        marketTargetSeasonStartYear,
        onSuccess,
    )

    fun stageLatestShiftPlanningPreview(onSuccess: () -> Unit = {}) =
        shiftActions.stageLatestShiftPlanningPreview(onSuccess)

    fun saveSharedProfile(onFailure: () -> Boolean, onSuccess: () -> Unit) =
        communityActions.saveSharedProfile(onFailure = onFailure, onSuccess = onSuccess)

    internal fun deleteSharedProfile(
        expectedMemberId: String,
        expectedSessionEpoch: Long,
        onResult: (SharedProfileDeletionResult) -> Boolean,
    ) = communityActions.deleteSharedProfile(expectedMemberId, expectedSessionEpoch, onResult)

    fun uploadNewsImageFromUri(sourceUri: Uri, editorRevision: Long, onFailure: () -> Unit) =
        communityActions.uploadNewsImageFromUri(sourceUri, editorRevision, onFailure)

    fun clearNewsImage() = communityActions.clearNewsImage()

    fun uploadSharedProfileImageFromUri(sourceUri: Uri, onFailure: () -> Boolean) =
        communityActions.uploadSharedProfileImageFromUri(sourceUri, onFailure)

    fun clearSharedProfileImage() = communityActions.clearSharedProfileImage()

    fun refreshNews() = communityActions.refreshNews()

    fun refreshNewsForList(onTerminalFailure: (Long) -> Unit) =
        communityActions.refreshNewsForList(onTerminalFailure)

    fun refreshNotifications() = communityActions.refreshNotifications()

    fun prepareNotificationsRoute(openingEventId: String? = null) =
        communityActions.prepareNotificationsRoute(openingEventId)

    fun retryNotificationsRoute() = communityActions.retryNotificationsRoute()

    fun toggleNotificationDetail(eventId: String) = communityActions.toggleNotificationDetail(eventId)
    fun dismissNotificationDetailFailure(token: Long) = communityActions.dismissNotificationDetailFailure(token)

    fun markVisibleNotificationsReadOnExit() = communityActions.markVisibleNotificationsReadOnExit()

    fun dismissPushNotificationPermissionDialog() = communityActions.dismissPushNotificationPermissionDialog()

    fun openPushNotificationSettings() = communityActions.openPushNotificationSettings()

    fun saveNews(
        onFailure: ((EditorConfirmationIdentity) -> Unit)? = null,
        onSuccess: (NewsSaveResult) -> Unit = {},
    ) = communityActions.saveNews(onFailure = onFailure, onSuccess = onSuccess)

    internal fun setNewsActive(request: NewsVisibilityRequest, onVisibilityOutcome: (NewsVisibilityOutcome) -> Unit) =
        communityActions.setNewsActive(request, onVisibilityOutcome)

    fun deleteNews(
        newsId: String,
        requestRevision: Long,
        onFailure: () -> Unit = {},
        onSuccess: () -> Unit = {},
    ) = communityActions.deleteNews(newsId, requestRevision, onFailure, onSuccess)

    fun sendNotification(
        onFailure: ((EditorConfirmationIdentity) -> Unit)? = null,
        onSuccess: (NotificationSendResult) -> Unit = {},
    ) = communityActions.sendNotification(onFailure = onFailure, onSuccess = onSuccess)

    fun saveShiftSwapRequest(onSuccess: () -> Unit = {}) = shiftActions.saveShiftSwapRequest(onSuccess)

    fun checkShiftSwapSubmission(shiftId: String, receiptId: Long) =
        shiftActions.checkShiftSwapSubmission(shiftId, receiptId)

    internal fun acceptShiftSwapRequest(
        requestId: String,
        candidateShiftId: String,
        onResponseRejected: (ShiftSwapResponseRejection) -> Unit,
        onUnconfirmed: (ShiftSwapAvailabilityCheck) -> Unit,
        onAcknowledged: () -> Unit,
    ) = shiftActions.acceptShiftSwapRequest(requestId, candidateShiftId, onResponseRejected, onUnconfirmed, onAcknowledged)

    internal fun rejectShiftSwapRequest(
        requestId: String,
        candidateShiftId: String,
        onResponseRejected: (ShiftSwapResponseRejection) -> Unit,
        onUnconfirmed: (ShiftSwapAvailabilityCheck) -> Unit,
    ) = shiftActions.rejectShiftSwapRequest(requestId, candidateShiftId, onResponseRejected, onUnconfirmed)

    internal fun cancelShiftSwapRequest(requestId: String, onFailure: (ShiftSwapCancellationFailure) -> Unit) =
        shiftActions.cancelShiftSwapRequest(requestId, onFailure)

    internal fun confirmShiftSwapRequest(
        requestId: String,
        candidate: ShiftSwapCandidate,
        onUnconfirmed: () -> Unit,
        onApplyFeedback: (ShiftSwapApplyFeedback) -> Unit,
    ) = shiftActions.confirmShiftSwapRequest(requestId, candidate, onUnconfirmed, onApplyFeedback)

    fun askBylawsQuestion() = bylawsActions.askBylawsQuestion()

    fun signIn(password: String, onRejectedCredentials: (String) -> Unit): Boolean =
        authActions.signIn(password, onRejectedCredentials)

    fun signUp(password: String, repeatedPassword: String): Boolean =
        authActions.signUp(password, repeatedPassword)

    fun sendPasswordReset() = authActions.sendPasswordReset()

    fun signOut() {
        feedbackPresentationPolicy.reset()
        authActions.signOut()
    }

    fun refreshSession(trigger: SessionRefreshTrigger) = authActions.refreshSession(trigger)

    fun refreshMyOrderFreshness(): Long? = authActions.refreshMyOrderFreshness()

    fun isMyOrderFreshnessReceiptCurrent(generation: Long?): Boolean {
        val state = _uiState.value
        val receipt = state.myOrderFreshnessConsumerReceipt ?: return false
        return generation != null &&
            state.myOrderFreshnessGeneration == generation &&
            state.myOrderFreshnessState == MyOrderFreshnessUiState.Ready &&
            state.matchesCriticalDataRefreshConsumerReceipt(receipt)
    }

    fun onMemberDraftChanged(newDraft: MemberDraft) = formActions.onMemberDraftChanged(newDraft)

    fun createAuthorizedMember() = memberActions.createAuthorizedMember()

    fun saveMemberDraft(
        editingMemberId: String?,
        onDuplicateEmail: (() -> Unit)? = null,
        onSaveFailure: (() -> Unit)? = null,
        onSuccess: (String) -> Unit = {},
    ) = memberActions.saveMemberDraft(editingMemberId, onDuplicateEmail, onSaveFailure, onSuccess)

    fun refreshMembersForList(onFailure: () -> Unit) = memberActions.refreshMembers(onListFailure = onFailure)

    fun toggleAdmin(memberId: String) = memberActions.toggleAdmin(memberId)

    fun toggleActive(
        memberId: String,
        onSaveFailure: (() -> Unit)? = null,
        onSuccess: (String) -> Unit = {},
    ) = memberActions.toggleActive(memberId, onSaveFailure, onSuccess)

    private fun emitMessage(@StringRes messageRes: Int) {
        if (!feedbackPresentationPolicy.shouldPresent(messageRes, feedbackClockMillisProvider())) return
        emitEvent(SessionUiEvent.ShowMessage(messageRes))
    }

    private fun emitEvent(event: SessionUiEvent) {
        viewModelScope.launch {
            _uiEvents.emit(event)
        }
    }

    override fun onCleared() {
        coverageRoute?.bindSession(null)
        bylawsOnDeviceAssistant.close()
    }
}
