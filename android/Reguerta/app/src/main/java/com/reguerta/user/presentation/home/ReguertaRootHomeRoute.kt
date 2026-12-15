package com.reguerta.user.presentation.home

import com.reguerta.user.presentation.bylaws.BylawsRoute
import com.reguerta.user.presentation.root.SharedProfileDeletionResult
import com.reguerta.user.presentation.news.NewsEditorArticleActions
import com.reguerta.user.presentation.news.NewsEditorRoute
import com.reguerta.user.presentation.news.NewsImageUploadFailureDialog
import com.reguerta.user.presentation.news.NewsFeedRoute
import com.reguerta.user.presentation.news.NewsDeletionOutcomeDialog
import com.reguerta.user.presentation.news.NewsVisibilityOutcomeDialog
import com.reguerta.user.presentation.news.NewsVisibilityDialog
import com.reguerta.user.presentation.news.NotificationEditorRoute
import com.reguerta.user.presentation.news.NotificationsFeedRoute
import com.reguerta.user.presentation.orders.MyOrderRoute
import com.reguerta.user.presentation.orders.MyOrdersHistoryRoute
import com.reguerta.user.presentation.orders.ReceivedOrdersHistoryRoute
import com.reguerta.user.presentation.orders.ReceivedOrdersRoute
import com.reguerta.user.presentation.products.ProductsRoute
import com.reguerta.user.presentation.products.isProductEditorOpen
import com.reguerta.user.presentation.products.productEditorTitleRes
import com.reguerta.user.presentation.settings.SettingsRoute
import com.reguerta.user.presentation.sharedprofile.SharedProfileDetailActions
import com.reguerta.user.presentation.sharedprofile.SharedProfileDetailToolbar
import com.reguerta.user.presentation.sharedprofile.SharedProfileRoute
import com.reguerta.user.presentation.shifts.ShiftSwapRequestRoute
import com.reguerta.user.presentation.shifts.ShiftSwapRequestStatusRoute
import com.reguerta.user.presentation.shifts.ShiftBoardSegment
import com.reguerta.user.presentation.shifts.ShiftsRoute
import com.reguerta.user.presentation.shifts.ShiftSwapActionFeedback
import com.reguerta.user.presentation.shifts.ShiftSwapApplyFeedback
import com.reguerta.user.presentation.shifts.ShiftSwapCancellationFailure
import com.reguerta.user.presentation.root.AcknowledgedShiftSwapReadback
import com.reguerta.user.presentation.root.ShiftSwapApplication
import com.reguerta.user.presentation.root.ShiftSwapAvailabilityCheck
import com.reguerta.user.presentation.root.ShiftSwapResponseInFlight
import com.reguerta.user.presentation.root.ShiftSwapTarget
import com.reguerta.user.presentation.users.UsersRoute
import com.reguerta.user.presentation.users.usersEditorTitleRes
import com.reguerta.user.presentation.root.BylawsAnswerResult
import com.reguerta.user.presentation.root.BylawsAnswerNotice
import com.reguerta.user.presentation.root.EditorConfirmationIdentity
import com.reguerta.user.presentation.root.MemberDraft
import com.reguerta.user.presentation.root.MyOrderFreshnessUiState
import com.reguerta.user.presentation.root.NewsDraft
import com.reguerta.user.presentation.root.NewsVisibilityOutcome
import com.reguerta.user.presentation.root.NewsSaveResult
import com.reguerta.user.presentation.root.NewsVisibilityRequest
import com.reguerta.user.presentation.root.NotificationDraft
import com.reguerta.user.presentation.root.NotificationFeedItem
import com.reguerta.user.presentation.root.NotificationInboxLoadState
import com.reguerta.user.presentation.root.NotificationSendResult
import com.reguerta.user.domain.notifications.ShiftNotificationDetail
import com.reguerta.user.domain.notifications.ShiftNotificationPushReference
import com.reguerta.user.presentation.root.ProductCatalogLoadState
import com.reguerta.user.presentation.root.ProductDraft
import com.reguerta.user.presentation.root.SessionMode
import com.reguerta.user.presentation.root.SharedProfileDraft
import com.reguerta.user.presentation.root.ShiftSwapCreateRejection
import com.reguerta.user.presentation.root.ShiftSwapDraft
import com.reguerta.user.presentation.root.ShiftSwapSubmission
import com.reguerta.user.presentation.root.ShiftSwapSubmissionStatus

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.canAccessReceivedOrders
import com.reguerta.user.domain.access.canPublishNews
import com.reguerta.user.domain.access.canSendAdminNotifications
import com.reguerta.user.domain.bylaws.BylawsAssistantCapability
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.commitments.SeasonalCommitment
import com.reguerta.user.domain.news.NewsArticle
import com.reguerta.user.domain.profiles.SharedProfile
import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.products.EcoBasketPricingWeek
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSession
import com.reguerta.user.presentation.shiftcoverage.CoverageRefreshButton
import com.reguerta.user.presentation.shiftcoverage.CoverageRouteViewModel
import com.reguerta.user.presentation.shiftcoverage.CoverageScreen
import com.reguerta.user.presentation.shiftcoverage.coverageTitleLabel
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftPlanningCandidate
import com.reguerta.user.domain.shifts.ShiftPlanningRequestObservation
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejection
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaFlatButton
import com.reguerta.user.ui.theme.AppAppearance
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

private const val HomeDrawerAnimationMillis = 400
private const val HomeDrawerWidthFraction = 304f / 390f
private const val HomeDrawerScrimAlpha = 0.15f
private const val HomeLogoutConfirmationDelayMillis = 80L

internal enum class HomeLogoutConfirmationPhase {
    IDLE,
    PENDING,
    VISIBLE,
}
private val HomeDestinationSaver = Saver<HomeDestination, String>(
    save = { destination -> restoredHomeDestination(destination.name).name },
    restore = ::restoredHomeDestination,
)

@Composable
internal fun HomeRoute(
    modifier: Modifier = Modifier,
    mode: SessionMode,
    sessionEpoch: Long,
    appAppearance: AppAppearance,
    myOrderFreshnessState: MyOrderFreshnessUiState,
    myOrderFreshnessGeneration: Long?,
    myOrderFreshnessReceiptIsCurrent: Boolean,
    draft: MemberDraft,
    latestNews: List<NewsArticle>,
    newsFeed: List<NewsArticle>,
    newsDraft: NewsDraft,
    newsEditorRevision: Long,
    newsDraftRevision: Long,
    pendingNewsDeletionId: String?,
    newsDeletionRequestRevision: Long,
    newsDeletionEditorRevision: Long?,
    notificationFeedItems: List<NotificationFeedItem>,
    notificationShiftDetail: ShiftNotificationDetail?,
    loadingNotificationDetailEventId: String?,
    notificationDetailFailureToken: Long?,
    hasUnreadNotifications: Boolean,
    notificationDraft: NotificationDraft,
    notificationEditorRevision: Long,
    notificationDraftRevision: Long,
    productsFeed: List<Product>,
    myOrderProductsFeed: List<Product>,
    myOrderSeasonalCommitmentsFeed: List<SeasonalCommitment>,
    productDraft: ProductDraft,
    productEditorRevision: Long,
    sharedProfiles: List<SharedProfile>,
    sharedProfileDraft: SharedProfileDraft,
    shiftsFeed: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
    shiftSwapRequests: List<ShiftSwapRequest>,
    dismissedShiftSwapRequestIds: Set<String>,
    pendingShiftSwapAvailabilityChecks: Set<ShiftSwapAvailabilityCheck> = emptySet(),
    ineligibleShiftSwapTargets: Set<ShiftSwapTarget> = emptySet(),
    closedShiftSwapRequestIds: Set<String> = emptySet(),
    pendingShiftSwapApplicationChecks: Set<String> = emptySet(),
    acknowledgedShiftSwapCreates: Map<String, String>,
    shiftSwapSubmissions: Map<String, ShiftSwapSubmission>,
    shiftSwapDraft: ShiftSwapDraft,
    shiftSwapCreateRejection: ShiftSwapCreateRejection?,
    bylawsQueryInput: String,
    bylawsAssistantCapability: BylawsAssistantCapability,
    bylawsAnswerResult: BylawsAnswerResult?,
    nextDeliveryShift: ShiftAssignment?,
    nextMarketShift: ShiftAssignment?,
    editingProductId: String?,
    editingNewsId: String?,
    isLoadingNews: Boolean,
    newsReadRevision: Long,
    isSavingNews: Boolean,
    isDeletingNews: Boolean,
    isUploadingNewsImage: Boolean,
    notificationInboxLoadState: NotificationInboxLoadState,
    isSendingNotification: Boolean,
    showPushNotificationPermissionDialog: Boolean,
    pendingShiftNotificationPush: ShiftNotificationPushReference?,
    productCatalogLoadState: ProductCatalogLoadState,
    isLoadingMyOrderProducts: Boolean,
    isSavingProduct: Boolean,
    isUploadingProductImage: Boolean,
    isUpdatingProducerCatalogVisibility: Boolean,
    isLoadingSharedProfiles: Boolean,
    isSavingSharedProfile: Boolean,
    isUploadingSharedProfileImage: Boolean,
    isDeletingSharedProfile: Boolean,
    isLoadingShifts: Boolean,
    hasShiftsLoadFailure: Boolean,
    shiftSwapReadbackFailure: AcknowledgedShiftSwapReadback? = null,
    isLoadingDeliveryCalendar: Boolean,
    deliveryCalendarReadRevision: Long,
    isSavingDeliveryCalendar: Boolean,
    isSubmittingShiftPlanningRequest: Boolean,
    activeShiftPlanningPreviewRequestId: String?,
    shiftPlanningObservation: ShiftPlanningRequestObservation?,
    shiftPlanningCandidate: ShiftPlanningCandidate?,
    isLoadingShiftPlanningCandidate: Boolean,
    isRefreshingShiftsAfterActivation: Boolean,
    updatedShiftBoardActivationRequestId: String?,
    isSavingShiftSwapRequest: Boolean,
    isUpdatingShiftSwapRequest: Boolean,
    cancellingShiftSwapRequestId: String?,
    confirmingShiftSwapApplication: ShiftSwapApplication? = null,
    sendingShiftSwapResponse: ShiftSwapResponseInFlight? = null,
    isAskingBylaws: Boolean,
    nowOverrideMillis: Long?,
    onAppAppearanceChanged: (AppAppearance) -> Unit,
    onDraftChanged: (MemberDraft) -> Unit,
    onNewsDraftChanged: (NewsDraft) -> Unit,
    onNotificationDraftChanged: (NotificationDraft) -> Unit,
    onProductDraftChanged: (ProductDraft) -> Unit,
    onSharedProfileDraftChanged: (SharedProfileDraft) -> Unit,
    onShiftSwapDraftChanged: (ShiftSwapDraft) -> Unit,
    onBylawsQueryChanged: (String) -> Unit,
    onToggleAdmin: (String) -> Unit,
    onToggleActive: (
        String,
        onSaveFailure: () -> Unit,
        onSuccess: (String) -> Unit,
    ) -> Unit,
    onCreateMember: () -> Unit,
    onSaveMemberDraft: (
        String?,
        onDuplicateEmail: (() -> Unit)?,
        onSaveFailure: (() -> Unit)?,
        onSuccess: (String) -> Unit,
    ) -> Unit,
    onStartCreatingNews: () -> Unit,
    onStartCreatingNotification: () -> Unit,
    onPrepareNotificationsRoute: (String?) -> Unit,
    onRetryNotificationsRoute: () -> Unit,
    onConsumeShiftNotificationPush: (ShiftNotificationPushReference) -> Unit,
    onToggleNotificationDetail: (String) -> Unit,
    onDismissNotificationDetailFailure: (Long) -> Unit,
    onPrepareBylawsRoute: () -> Unit,
    onCancelBylawsConsultation: () -> Unit,
    onMarkVisibleNotificationsReadOnExit: () -> Unit,
    onDismissPushNotificationPermissionDialog: () -> Unit,
    onOpenPushNotificationSettings: () -> Unit,
    onStartCreatingProduct: () -> Unit,
    onStartEditingNews: (String) -> Unit,
    onStartEditingProduct: (String) -> Unit,
    onUploadProductImageFromUri: (Uri, onFailure: (Long) -> Unit, onSuccess: (Long) -> Unit) -> Unit,
    onClearProductImage: () -> Unit,
    onUploadNewsImageFromUri: (Uri, editorRevision: Long, onFailure: () -> Unit) -> Unit,
    onClearNewsImage: () -> Unit,
    onUploadSharedProfileImageFromUri: (Uri, onFailure: () -> Boolean) -> Unit,
    onClearSharedProfileImage: () -> Unit,
    onSaveNews: (onFailure: (EditorConfirmationIdentity) -> Unit, onSuccess: (NewsSaveResult) -> Unit) -> Unit,
    onSetNewsActive: (NewsVisibilityRequest, onVisibilityOutcome: (NewsVisibilityOutcome) -> Unit) -> Unit,
    onSaveProduct: (onFailure: () -> Unit, onSuccess: (String) -> Unit) -> Unit,
    onSetProducerCatalogVisibility: (Boolean, onFailure: () -> Boolean, onSuccess: () -> Unit) -> Unit,
    onSendNotification: (
        onFailure: (EditorConfirmationIdentity) -> Unit,
        onSuccess: (NotificationSendResult) -> Unit,
    ) -> Unit,
    onRequestDeleteNews: (String, Long?) -> Unit,
    onClearNewsDeletionRequest: (Long) -> Unit,
    onDeleteNews: (String, Long, onFailure: () -> Unit, onSuccess: () -> Unit) -> Unit,
    onArchiveProduct: (String, onFailure: () -> Unit, onSuccess: () -> Unit) -> Unit,
    onRefreshNewsForList: (onTerminalFailure: (Long) -> Unit) -> Unit,
    onRefreshProducts: () -> Unit,
    onRefreshMyOrderProducts: () -> Unit,
    onRefreshSharedProfiles: (onLoaded: () -> Unit, onFailure: () -> Boolean) -> Job?,
    onRefreshMembersForList: (onFailure: () -> Unit) -> Unit,
    onRefreshShifts: () -> Unit,
    onRefreshDeliveryCalendar: ((Long) -> Boolean) -> Unit,
    onClearNewsEditor: () -> Unit,
    onClearNotificationEditor: () -> Unit,
    onClearNewsEditorIfCurrent: (EditorConfirmationIdentity) -> Boolean,
    onClearNotificationEditorIfCurrent: (EditorConfirmationIdentity) -> Boolean,
    onClearProductEditor: () -> Unit,
    onStartCreatingShiftSwap: (String, Long) -> Boolean,
    onClearShiftSwapDraft: () -> Unit,
    onDismissShiftSwapCreateRejection: (Long) -> Unit,
    onSaveShiftSwapRequest: (onSuccess: () -> Unit) -> Unit,
    onCheckShiftSwapSubmission: (String, Long) -> Unit,
    onAcceptShiftSwapRequest: (String, String, (ShiftSwapResponseRejection) -> Unit, (ShiftSwapAvailabilityCheck) -> Unit, () -> Unit) -> Unit,
    onRejectShiftSwapRequest: (String, String, (ShiftSwapResponseRejection) -> Unit, (ShiftSwapAvailabilityCheck) -> Unit) -> Unit,
    onCancelShiftSwapRequest: (String, (ShiftSwapCancellationFailure) -> Unit) -> Unit,
    onConfirmShiftSwapRequest: (String, ShiftSwapCandidate, () -> Unit, (ShiftSwapApplyFeedback) -> Unit) -> Unit,
    onAskBylawsQuestion: () -> Unit,
    onPrepareBylawsModel: () -> Unit,
    onClearBylawsResult: () -> Unit,
    onDismissShiftSwapActivity: (String, Long) -> Unit,
    onSaveSharedProfile: (onFailure: () -> Boolean, onSuccess: () -> Unit) -> Unit,
    onDeleteSharedProfile: (memberId: String, sessionEpoch: Long, onResult: (SharedProfileDeletionResult) -> Boolean) -> Unit,
    onSaveDeliveryCalendarOverride: (String, DeliveryWeekday, String, onSuccess: () -> Unit) -> Unit,
    onSubmitShiftPlanningRequest: (Int, Int, onSuccess: () -> Unit) -> Unit,
    onStageShiftPlanningPreview: (onSuccess: () -> Unit) -> Unit,
    onRetryMyOrderFreshness: () -> Long?,
    onValidateMyOrderFreshnessReceipt: (Long?) -> Boolean,
    onOpenProducts: () -> Unit,
    onRefreshShiftBoard: (reuseInFlightRead: Boolean, retryOnFailure: Boolean) -> Unit,
    onImpersonateMember: (String) -> Unit,
    onClearImpersonation: () -> Unit,
    onSetNowOverrideMillis: (Long?) -> Unit,
    onShiftNowByDays: (Int) -> Unit,
    isDevelopImpersonationEnabled: Boolean,
    onSignOut: () -> Unit,
    installedVersion: String,
    coverageModel: CoverageRouteViewModel? = null,
    coverageSession: ShiftCoverageSession? = null,
    bylawsAnswerNotice: BylawsAnswerNotice? = null,
    onDismissBylawsAnswerNotice: (BylawsAnswerNotice) -> Unit = {},
    onLoadEcoBasketPrice: (suspend () -> Double?)? = null,
    onLoadEcoBasketPricingWeeks: (suspend () -> List<EcoBasketPricingWeek>)? = null,
    onScheduleEcoBasketPrice: (suspend (String, Long) -> List<EcoBasketPricingWeek>)? = null,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val homeWeekLabel = stringResource(R.string.home_dashboard_week)
    val homePendingLabel = stringResource(R.string.home_dashboard_pending)
    var isDrawerOpen by rememberSaveable { mutableStateOf(false) }
    val logoutConfirmation = rememberSaveable { mutableStateOf(HomeLogoutConfirmationPhase.IDLE) }
    var currentDestination by rememberSaveable(stateSaver = HomeDestinationSaver) {
        mutableStateOf(HomeDestination.DASHBOARD)
    }
    var shiftSwapStatusShiftId by rememberSaveable { mutableStateOf<String?>(null) }
    val shiftSwapStatusSubmission = shiftSwapStatusShiftId?.let(shiftSwapSubmissions::get)
    var pendingSavedNewsId by remember { mutableStateOf<String?>(null) }
    var pendingSavedNewsWasNew by remember { mutableStateOf(false) }
    var pendingSavedNewsEditorGeneration by remember { mutableStateOf<Long?>(null) }
    var pendingSavedNewsDraftRevision by remember { mutableStateOf<Long?>(null) }
    var pendingNewsVisibility by remember(sessionEpoch) { mutableStateOf<NewsVisibilityRequest?>(null) }
    var pendingNotificationEditorGeneration by remember { mutableStateOf<Long?>(null) }
    var pendingNotificationDraftRevision by remember { mutableStateOf<Long?>(null) }
    var highlightedNewsId by rememberSaveable { mutableStateOf<String?>(null) }
    var myOrderCartUnits by rememberSaveable { mutableIntStateOf(0) }
    var myOrderCartOpenRequests by rememberSaveable { mutableIntStateOf(0) }
    var myOrderRouteEntryRequests by rememberSaveable { mutableIntStateOf(0) }
    var pendingMyOrderEntryGeneration by remember { mutableStateOf<Long?>(null) }
    var isMyOrderReadOnlyMode by rememberSaveable { mutableStateOf(false) }
    var isMyOrderCartVisible by rememberSaveable { mutableStateOf(false) }
    var editConfirmedMyOrder by remember(sessionEpoch) { mutableStateOf<(() -> Unit)?>(null) }
    var returnToConfirmedMyOrder by remember(sessionEpoch) { mutableStateOf<(() -> Boolean)?>(null) }
    var sharedProfileTitleOverride by rememberSaveable { mutableStateOf<String?>(null) }
    var isUsersEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingMemberId by rememberSaveable { mutableStateOf<String?>(null) }
    val member = when (mode) {
        is SessionMode.Authorized -> mode.member
        SessionMode.SignedOut,
        is SessionMode.Unauthorized,
            -> null
    }
    val shiftBoardSegment = rememberShiftBoardSegment(member?.id, sessionEpoch)
    var shiftBoardVisit by remember(member?.id, sessionEpoch) { mutableStateOf(HomeRouteVisit()) }
    val shiftsVisit = shiftBoardVisit
    DisposableEffect(shiftsVisit) {
        onDispose { shiftsVisit.isActive = false }
    }
    fun isCurrentShiftsVisit(): Boolean =
        shiftsVisit.isActive && shiftBoardVisit === shiftsVisit && currentDestination == HomeDestination.SHIFTS

    var newsFeedbackVisit by remember(currentDestination, member?.id, member?.canPublishNews, sessionEpoch, newsEditorRevision) {
        mutableStateOf(NewsFeedbackVisit())
    }
    val feedbackVisit = newsFeedbackVisit
    DisposableEffect(feedbackVisit) {
        onDispose { feedbackVisit.isActive = false }
    }
    fun isCurrentNewsFeedbackVisit(origin: HomeDestination): Boolean =
        feedbackVisit.isActive && newsFeedbackVisit === feedbackVisit && currentDestination == origin

    val latestNewsDeletionRequestRevision by rememberUpdatedState(newsDeletionRequestRevision)
    var deletedNewsNotice by remember(member?.id, member?.canPublishNews, sessionEpoch) {
        mutableStateOf<NewsDeletionNotice?>(null)
    }
    var newsFeedRead by remember(member?.id, sessionEpoch) { mutableStateOf<NewsFeedRead?>(null) }
    var usersDirectoryRead by remember(member?.id, member?.roles, member?.isActive, sessionEpoch) {
        mutableStateOf<UsersDirectoryRead?>(null)
    }
    var sharedProfileDetailActions by remember(member?.id, sessionEpoch) {
        mutableStateOf<SharedProfileDetailActions?>(null)
    }
    val currentSharedProfile = sharedProfiles.firstOrNull { profile -> profile.userId == member?.id }
    val effectiveNowMillis = nowOverrideMillis ?: System.currentTimeMillis()

    fun clearPendingNewsConfirmation() {
        pendingSavedNewsId = null
        pendingSavedNewsWasNew = false
        pendingSavedNewsEditorGeneration = null
        pendingSavedNewsDraftRevision = null
    }

    fun clearPendingNotificationConfirmation() {
        pendingNotificationEditorGeneration = null
        pendingNotificationDraftRevision = null
    }

    fun pendingNewsConfirmationIdentity(): EditorConfirmationIdentity? {
        val editorGeneration = pendingSavedNewsEditorGeneration ?: return null
        val draftRevision = pendingSavedNewsDraftRevision ?: return null
        return EditorConfirmationIdentity(editorGeneration, draftRevision)
    }

    fun pendingNotificationConfirmationIdentity(): EditorConfirmationIdentity? {
        val editorGeneration = pendingNotificationEditorGeneration ?: return null
        val draftRevision = pendingNotificationDraftRevision ?: return null
        return EditorConfirmationIdentity(editorGeneration, draftRevision)
    }

    val showNewsSavedDialog = pendingSavedNewsId != null && pendingNewsConfirmationIdentity()?.let { identity ->
        editorConfirmationMatches(identity, newsEditorRevision, newsDraftRevision)
    } == true
    val showNotificationSentDialog = pendingNotificationConfirmationIdentity()?.let { identity ->
        editorConfirmationMatches(identity, notificationEditorRevision, notificationDraftRevision)
    } == true
    val canManageNews = member?.canPublishNews == true
    val visibilityOutcome = feedbackVisit.outcome.takeIf { canManageNews }
    val deletionNotice = feedbackVisit.deletionFailure ?: deletedNewsNotice.takeIf { currentDestination == HomeDestination.NEWS }
    val deletionNoticeToShow = deletionNotice?.takeIf { canManageNews && it.requestRevision == newsDeletionRequestRevision }
    val savedNewsInEditor = if (currentDestination == HomeDestination.PUBLISH_NEWS && canManageNews) {
        newsFeed.firstOrNull { it.id == editingNewsId }
    } else null
    val visibilityRequest = pendingNewsVisibility
    val pendingNewsVisibilityToShow = visibilityRequest?.takeIf { request ->
        canManageNews && pendingNewsDeletionId == null && request.editorRevision == newsEditorRevision &&
            if (request.fromEditor) {
                savedNewsInEditor?.let { it.id == request.newsId && it.active == request.expectedActive } == true
            } else {
                currentDestination == HomeDestination.NEWS &&
                    newsFeed.any { it.id == request.newsId && it.active == request.expectedActive }
            }
    }
    val pendingNewsArticleToDelete = when {
        !canManageNews -> null
        newsDeletionEditorRevision == null && currentDestination == HomeDestination.NEWS ->
            newsFeed.firstOrNull { it.id == pendingNewsDeletionId }
        newsDeletionEditorRevision == newsEditorRevision ->
            savedNewsInEditor?.takeIf { it.id == pendingNewsDeletionId }
        else -> null
    }
    val newsActionsEnabled = canManageNews && !isSavingNews && !isDeletingNews &&
        !isUploadingNewsImage && !showNewsSavedDialog && visibilityOutcome == null && deletionNoticeToShow == null
    val canRequestNewsAction = newsActionsEnabled && pendingNewsVisibility == null && pendingNewsDeletionId == null

    LaunchedEffect(newsReadRevision) {
        newsFeedRead?.let { read ->
            if (read.failureRevision?.let { it < newsReadRevision } == true) {
                read.failureRevision = null
            }
        }
    }

    LaunchedEffect(visibilityRequest, pendingNewsVisibilityToShow) {
        if (pendingNewsVisibilityToShow == null && pendingNewsVisibility === visibilityRequest) {
            pendingNewsVisibility = null
        }
    }
    LaunchedEffect(pendingNewsDeletionId, newsDeletionRequestRevision, pendingNewsArticleToDelete) {
        if (pendingNewsDeletionId != null && pendingNewsArticleToDelete == null) {
            onClearNewsDeletionRequest(newsDeletionRequestRevision)
        }
    }

    fun requestNewsVisibilityChange(newsId: String, fromEditor: Boolean) {
        if (!canRequestNewsAction || pendingNewsVisibility != null) return
        val saved = newsFeed.firstOrNull { it.id == newsId } ?: return
        pendingNewsVisibility = NewsVisibilityRequest(
            newsId = saved.id,
            sessionEpoch = sessionEpoch,
            editorRevision = newsEditorRevision,
            expectedActive = saved.active,
            fromEditor = fromEditor,
        )
    }

    fun requestNewsDeletion(newsId: String, editorRevision: Long?) {
        if (canRequestNewsAction && pendingNewsVisibility == null) onRequestDeleteNews(newsId, editorRevision)
    }

    LaunchedEffect(highlightedNewsId) {
        val currentHighlightedNewsId = highlightedNewsId ?: return@LaunchedEffect
        delay(1_600)
        if (highlightedNewsId == currentHighlightedNewsId) {
            highlightedNewsId = null
        }
    }

    LaunchedEffect(
        newsEditorRevision,
        newsDraftRevision,
        pendingSavedNewsEditorGeneration,
        pendingSavedNewsDraftRevision,
    ) {
        val identity = pendingNewsConfirmationIdentity() ?: return@LaunchedEffect
        if (editorConfirmationIsSuperseded(identity, newsEditorRevision, newsDraftRevision)) {
            clearPendingNewsConfirmation()
        }
    }

    LaunchedEffect(
        notificationEditorRevision,
        notificationDraftRevision,
        pendingNotificationEditorGeneration,
        pendingNotificationDraftRevision,
    ) {
        val identity = pendingNotificationConfirmationIdentity() ?: return@LaunchedEffect
        if (
            editorConfirmationIsSuperseded(
                identity,
                notificationEditorRevision,
                notificationDraftRevision,
            )
        ) {
            clearPendingNotificationConfirmation()
        }
    }

    LaunchedEffect(currentDestination, sessionEpoch) {
        if (currentDestination == HomeDestination.BYLAWS) {
            onPrepareBylawsRoute()
        }
        if (currentDestination == HomeDestination.NOTIFICATIONS &&
            notificationInboxLoadState == NotificationInboxLoadState.IDLE
        ) {
            onPrepareNotificationsRoute(null)
        }
    }

    fun closeDrawer() {
        isDrawerOpen = false
    }

    fun navigateHome(
        destination: HomeDestination,
        openingNotificationEventId: String? = null,
    ) {
        val previousDestination = currentDestination
        if (previousDestination != destination) {
            if (previousDestination == HomeDestination.NEWS) {
                newsFeedRead = null
                deletedNewsNotice = null
            }
            if (previousDestination == HomeDestination.USERS) usersDirectoryRead = null
            if (previousDestination == HomeDestination.SHIFTS) {
                shiftsVisit.isActive = false
                shiftBoardVisit = HomeRouteVisit()
            }
            if (previousDestination == HomeDestination.NEWS || previousDestination == HomeDestination.PUBLISH_NEWS) {
                feedbackVisit.isActive = false
                newsFeedbackVisit = NewsFeedbackVisit()
            }
            pendingNewsVisibility = null
            if (pendingNewsDeletionId != null) onClearNewsDeletionRequest(newsDeletionRequestRevision)
        }
        if (previousDestination == HomeDestination.NOTIFICATIONS && destination != HomeDestination.NOTIFICATIONS) {
            onMarkVisibleNotificationsReadOnExit()
        }
        if (previousDestination == HomeDestination.SHIFT_SWAP_REQUEST && destination != HomeDestination.SHIFT_SWAP_REQUEST) {
            shiftSwapStatusShiftId = null
            onClearShiftSwapDraft()
        }
        if (destination != HomeDestination.MY_ORDER) {
            isMyOrderCartVisible = false
        } else {
            myOrderRouteEntryRequests += 1
            isMyOrderCartVisible = false
        }
        if (destination != HomeDestination.PROFILE) {
            sharedProfileTitleOverride = null
        }
        if (destination != HomeDestination.USERS) {
            isUsersEditorOpen = false
            editingMemberId = null
            onDraftChanged(MemberDraft())
        }

        currentDestination = destination

        if (destination == HomeDestination.NEWS) {
            val read = NewsFeedRead()
            newsFeedRead = read
            onRefreshNewsForList { revision ->
                if (newsFeedRead === read && currentDestination == HomeDestination.NEWS) {
                    read.failureRevision = revision
                }
            }
        } else if (destination == HomeDestination.NOTIFICATIONS) {
            onPrepareNotificationsRoute(openingNotificationEventId)
        } else if (destination == HomeDestination.PRODUCTS) {
            onRefreshProducts()
        } else if (destination == HomeDestination.USERS) {
            val read = UsersDirectoryRead()
            usersDirectoryRead = read
            onRefreshMembersForList {
                if (usersDirectoryRead === read && currentDestination == HomeDestination.USERS && !isUsersEditorOpen) {
                    read.failed = true
                }
            }
        } else if (destination == HomeDestination.SHIFTS) {
            onRefreshShiftBoard(false, true)
            coverageModel?.refreshAvailability()
        } else if (destination == HomeDestination.SHIFT_COVERAGE) {
            coverageModel?.bindSession(coverageSession)
            if (previousDestination != HomeDestination.SHIFT_COVERAGE) coverageModel?.coverage?.startNewVisit()
            if (openingNotificationEventId == null) coverageModel?.refresh()
        } else if (destination == HomeDestination.SHIFT_SWAP_REQUEST && shiftSwapStatusShiftId == null) {
            onRefreshShifts()
        } else if (destination == HomeDestination.ADMIN_BROADCAST) {
            onStartCreatingNotification()
        }
    }

    LaunchedEffect(currentDestination, shiftSwapStatusShiftId, shiftSwapStatusSubmission == null) {
        if (currentDestination == HomeDestination.SHIFT_SWAP_REQUEST &&
            shiftSwapStatusShiftId != null && shiftSwapStatusSubmission == null
        ) {
            navigateHome(HomeDestination.SHIFTS)
        }
    }

    LaunchedEffect(pendingShiftNotificationPush, coverageSession) {
        val reference = pendingShiftNotificationPush ?: return@LaunchedEffect
        if (reference.isCoverage) {
            if (coverageModel == null || coverageSession == null) return@LaunchedEffect
            coverageModel.bindSession(coverageSession)
            coverageModel.acceptPush(reference)
            navigateHome(HomeDestination.SHIFT_COVERAGE, reference.eventId)
        } else {
            navigateHome(HomeDestination.NOTIFICATIONS, reference.eventId)
        }
        onConsumeShiftNotificationPush(reference)
    }

    fun requestMyOrderEntry() {
        onRetryMyOrderFreshness()?.let { generation ->
            pendingMyOrderEntryGeneration = generation
        }
    }

    LaunchedEffect(
        myOrderFreshnessState,
        myOrderFreshnessGeneration,
        myOrderFreshnessReceiptIsCurrent,
        pendingMyOrderEntryGeneration,
    ) {
        if (
            shouldNavigateToMyOrder(
                pendingGeneration = pendingMyOrderEntryGeneration,
                completedGeneration = myOrderFreshnessGeneration,
                freshnessState = myOrderFreshnessState,
                receiptIsCurrent = myOrderFreshnessReceiptIsCurrent &&
                    onValidateMyOrderFreshnessReceipt(myOrderFreshnessGeneration),
            )
        ) {
            pendingMyOrderEntryGeneration = null
            navigateHome(HomeDestination.MY_ORDER)
        }
    }

    fun closeNewsSaveDialog() {
        val savedNewsId = pendingSavedNewsId ?: return
        val identity = pendingNewsConfirmationIdentity() ?: return
        clearPendingNewsConfirmation()
        if (!editorConfirmationMatches(identity, newsEditorRevision, newsDraftRevision)) return
        if (!onClearNewsEditorIfCurrent(identity)) return
        highlightedNewsId = savedNewsId
        navigateHome(HomeDestination.NEWS)
    }

    fun closeNotificationSentDialog() {
        val identity = pendingNotificationConfirmationIdentity() ?: return
        clearPendingNotificationConfirmation()
        if (
            !editorConfirmationMatches(
                identity,
                notificationEditorRevision,
                notificationDraftRevision,
            )
        ) return
        if (!onClearNotificationEditorIfCurrent(identity)) return
        navigateHome(HomeDestination.NOTIFICATIONS)
    }

    fun handleDrawerNavigation(destination: HomeDestination) {
        if (destination == HomeDestination.PUBLISH_NEWS) {
            onStartCreatingNews()
        }
        navigateHome(destination)
        closeDrawer()
    }

    BackHandler(enabled = isDrawerOpen) {
        closeDrawer()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val drawerWidth = maxWidth * HomeDrawerWidthFraction
        val drawerAnimationSpec = tween<Dp>(
            durationMillis = HomeDrawerAnimationMillis,
            easing = FastOutSlowInEasing,
        )
        val homeOffset by animateDpAsState(
            targetValue = if (isDrawerOpen) drawerWidth else 0.dp,
            animationSpec = drawerAnimationSpec,
            label = "homeDrawerOffset",
        )
        val homeElevation by animateDpAsState(
            targetValue = if (isDrawerOpen) 12.dp else 0.dp,
            animationSpec = drawerAnimationSpec,
            label = "homeDrawerElevation",
        )
        val isHomeShifted = isDrawerOpen || homeOffset > 0.dp

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(drawerWidth)
                        .clipToBounds(),
                ) {
                    HomeDrawerContentWithLogoutConfirmation(
                        member = member,
                        sharedProfile = currentSharedProfile,
                        currentDestination = currentDestination,
                        installedVersion = installedVersion,
                        isDevelopBuild = isDevelopImpersonationEnabled,
                        onNavigate = ::handleDrawerNavigation,
                        onCloseDrawer = ::closeDrawer,
                        onSignOut = onSignOut,
                        confirmation = logoutConfirmation,
                        isOpen = isDrawerOpen,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(homeOffset.roundToPx(), 0) }
                .shadow(homeElevation, clip = false)
                .zIndex(1f),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                val usesRouteScroll =
                    currentDestination != HomeDestination.MY_ORDER &&
                        currentDestination != HomeDestination.MY_ORDERS &&
                        currentDestination != HomeDestination.RECEIVED_ORDERS &&
                        currentDestination != HomeDestination.RECEIVED_ORDERS_HISTORY &&
                        currentDestination != HomeDestination.PRODUCTS &&
                        currentDestination != HomeDestination.USERS &&
                        currentDestination != HomeDestination.NEWS &&
                        currentDestination != HomeDestination.PUBLISH_NEWS &&
                        currentDestination != HomeDestination.ADMIN_BROADCAST &&
                        currentDestination != HomeDestination.PROFILE &&
                        currentDestination != HomeDestination.SHIFTS &&
                        currentDestination != HomeDestination.SHIFT_COVERAGE
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                            ),
                        )
                        .imePadding()
                        .padding(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val showsMyOrderCartAction = currentDestination == HomeDestination.MY_ORDER && !isMyOrderReadOnlyMode
                    val myOrderEditAction = editConfirmedMyOrder.takeIf { currentDestination == HomeDestination.MY_ORDER }
                    val profileActions = sharedProfileDetailActions.takeIf { currentDestination == HomeDestination.PROFILE }
                    val coverageState = if (currentDestination == HomeDestination.SHIFT_COVERAGE && coverageModel != null) {
                        coverageModel.coverage.state.collectAsStateWithLifecycle().value
                    } else {
                        null
                    }
                    val homeShellTitle = when {
                        coverageState != null -> stringResource(coverageTitleLabel(coverageState.isAdministration))
                        currentDestination == HomeDestination.SHIFT_SWAP_REQUEST && shiftSwapStatusShiftId != null ->
                            stringResource(R.string.shift_swap_request_status_title)
                        currentDestination == HomeDestination.DASHBOARD -> formatHomeTopBarDate(
                            nowMillis = effectiveNowMillis,
                            locale = locale,
                        )
                        currentDestination == HomeDestination.MY_ORDER && isMyOrderCartVisible && !isMyOrderReadOnlyMode -> {
                            stringResource(R.string.my_order_cart_title)
                        }
                        myOrderEditAction != null -> stringResource(R.string.module_my_order)
                        shouldHideHomeShellTitle(
                            destination = currentDestination,
                            isMyOrderCartVisible = isMyOrderCartVisible,
                            isMyOrderReadOnlyMode = isMyOrderReadOnlyMode,
                        ) -> ""
                        currentDestination == HomeDestination.PRODUCTS && isProductEditorOpen(editingProductId) -> {
                            stringResource(productEditorTitleRes(editingProductId))
                        }
                        currentDestination == HomeDestination.USERS -> {
                            stringResource(usersEditorTitleRes(isUsersEditorOpen, editingMemberId))
                        }
                        currentDestination == HomeDestination.PUBLISH_NEWS && editingNewsId != null -> {
                            stringResource(R.string.news_editor_title_edit)
                        }
                        currentDestination == HomeDestination.PROFILE && !sharedProfileTitleOverride.isNullOrBlank() -> {
                            sharedProfileTitleOverride.orEmpty()
                        }
                        currentDestination == HomeDestination.RECEIVED_ORDERS_HISTORY -> {
                            stringResource(R.string.received_orders_history_title_label)
                        }
                        else -> stringResource(currentDestination.titleRes())
                    }
                    HomeShellTopBar(
                        title = homeShellTitle,
                        canNavigateBack = currentDestination != HomeDestination.DASHBOARD,
                        showsNotificationsAction = currentDestination == HomeDestination.DASHBOARD,
                        hasNotificationIndicator = hasUnreadNotifications,
                        showsCartAction = showsMyOrderCartAction,
                        cartUnits = myOrderCartUnits,
                        onBack = {
                            if (coverageModel != null && coverageState != null && !coverageState.detailAccessWithdrawn &&
                                (coverageModel.selectedCaseId != null || coverageState.isAdministration)
                            ) {
                                coverageModel.showOverview()
                            } else if (currentDestination == HomeDestination.PRODUCTS && isProductEditorOpen(editingProductId)) {
                                onClearProductEditor()
                            } else if (currentDestination == HomeDestination.USERS && isUsersEditorOpen) {
                                isUsersEditorOpen = false
                                editingMemberId = null
                                onDraftChanged(MemberDraft())
                            } else if (currentDestination == HomeDestination.MY_ORDER && returnToConfirmedMyOrder?.invoke() == true) {
                                isMyOrderCartVisible = false
                            } else {
                                if (currentDestination == HomeDestination.PUBLISH_NEWS) {
                                    onClearNewsEditor()
                                } else if (currentDestination == HomeDestination.ADMIN_BROADCAST) {
                                    onClearNotificationEditor()
                                } else if (currentDestination == HomeDestination.PRODUCTS) {
                                    onClearProductEditor()
                                } else if (currentDestination == HomeDestination.MY_ORDER) {
                                    isMyOrderCartVisible = false
                                }
                                navigateHome(currentDestination.backDestination())
                            }
                        },
                        onOpenMenu = {
                            isDrawerOpen = true
                        },
                        onOpenNotifications = {
                            navigateHome(HomeDestination.NOTIFICATIONS)
                        },
                        onOpenCart = {
                            myOrderCartOpenRequests += 1
                        },
                        trailingContent = if (coverageModel != null && coverageState != null) {
                            {
                                CoverageRefreshButton(
                                    coverageModel,
                                    enabled = !coverageState.isBusy && !coverageState.detailAccessWithdrawn,
                                )
                            }
                        } else if (myOrderEditAction != null) {
                            { MyOrderEditToolbarButton(onClick = myOrderEditAction) }
                        } else if (profileActions != null) {
                            { SharedProfileDetailToolbar(profileActions) }
                        } else if (savedNewsInEditor != null) {
                            {
                                NewsEditorArticleActions(
                                    isActive = savedNewsInEditor.active,
                                    enabled = canRequestNewsAction,
                                    onRequestVisibilityChange = {
                                        requestNewsVisibilityChange(savedNewsInEditor.id, fromEditor = true)
                                    },
                                    onRequestDelete = { requestNewsDeletion(savedNewsInEditor.id, newsEditorRevision) },
                                )
                            }
                        } else null,
                    )
                    Column(
                        modifier = if (usesRouteScroll) {
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        },
                        verticalArrangement = if (usesRouteScroll) {
                            Arrangement.spacedBy(16.dp)
                        } else {
                            Arrangement.Top
                        },
                    ) {
                when (currentDestination) {
                    HomeDestination.DASHBOARD -> {
                    when (mode) {
                        is SessionMode.Unauthorized -> Unit
                        is SessionMode.Authorized -> {
                            val members = mode.members
                            val baselineSummary = resolveHomeWeeklySummaryDisplay(
                                nowMillis = effectiveNowMillis,
                                defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
                                deliveryCalendarOverrides = deliveryCalendarOverrides,
                                shifts = shiftsFeed,
                                members = members,
                                currentMemberId = mode.member.id,
                                orderState = HomeOrderStateDisplay.NOT_STARTED,
                                locale = locale,
                                weekLabel = homeWeekLabel,
                                pendingLabel = homePendingLabel,
                            )
                            val weeklySummary = baselineSummary.copy(
                                orderState = resolveHomeDisplayedOrderState(
                                    isConsultaPhase = baselineSummary.isConsultaPhase,
                                    orderState = resolveHomeOrderState(
                                        context = context,
                                        memberId = mode.member.id,
                                        weekKey = baselineSummary.orderWeekKey,
                                    ),
                                ),
                            )
                            AuthorizedHome(
                                mode = mode,
                                myOrderFreshnessState = myOrderFreshnessState,
                                weeklySummaryDisplay = weeklySummary,
                                onOpenMyOrder = ::requestMyOrderEntry,
                                onOpenReceivedOrders = {
                                    navigateHome(HomeDestination.RECEIVED_ORDERS)
                                },
                            )
                        }

                        SessionMode.SignedOut -> {
                            Card {
                                Text(
                                    text = stringResource(R.string.access_signed_out_hint),
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    LatestNewsCard(
                        news = latestNews,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp),
                    )
                    }

                    HomeDestination.NEWS -> NewsFeedRoute(
                    articles = newsFeed,
                    isLoading = isLoadingNews,
                    isAdmin = member?.canPublishNews == true,
                    actionsEnabled = canRequestNewsAction,
                    highlightedNewsId = highlightedNewsId,
                    onCreateNews = {
                        onStartCreatingNews()
                        navigateHome(HomeDestination.PUBLISH_NEWS)
                    },
                    onEditNews = { newsId ->
                        onStartEditingNews(newsId)
                        navigateHome(HomeDestination.PUBLISH_NEWS)
                    },
                    onRequestNewsVisibilityChange = { requestNewsVisibilityChange(it, fromEditor = false) },
                    onRequestDeleteNews = { requestNewsDeletion(it, editorRevision = null) },
                    )

                    HomeDestination.PUBLISH_NEWS -> {
                        val visit = remember(member?.id, member?.canPublishNews, sessionEpoch, newsEditorRevision) {
                            HomeRouteVisit()
                        }
                        var saveFailure by remember(visit) { mutableStateOf<EditorConfirmationIdentity?>(null) }
                        var imageUploadAttempt by remember(visit) { mutableStateOf<Any?>(null) }
                        var imageUploadFailure by remember(visit) { mutableStateOf<Any?>(null) }
                        DisposableEffect(visit) {
                            onDispose { visit.isActive = false }
                        }
                        val visibleFailure = saveFailure?.takeIf { identity ->
                            canManageNews && editorConfirmationMatches(identity, newsEditorRevision, newsDraftRevision)
                        }
                        fun ownsEditorResult(): Boolean = canManageNews && visit.isActive &&
                            currentDestination == HomeDestination.PUBLISH_NEWS

                        fun canShowEditorResult(): Boolean = ownsEditorResult() && !isDrawerOpen &&
                            logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE

                        key(member?.id, member?.canPublishNews, sessionEpoch, newsEditorRevision) {
                            NewsEditorRoute(
                                draft = newsDraft,
                                isSaving = isSavingNews,
                                isUploadingImage = isUploadingNewsImage,
                                isEditing = editingNewsId != null,
                                isDeleting = isDeletingNews,
                                onPickImage = { sourceUri ->
                                    if (ownsEditorResult() && !isUploadingNewsImage && imageUploadFailure == null) {
                                        val attempt = Any()
                                        imageUploadAttempt = attempt
                                        onUploadNewsImageFromUri(sourceUri, newsEditorRevision) {
                                            if (ownsEditorResult() && imageUploadAttempt === attempt) {
                                                imageUploadAttempt = null
                                                imageUploadFailure = attempt
                                            }
                                        }
                                    }
                                },
                                onClearImage = {
                                    imageUploadAttempt = null
                                    onClearNewsImage()
                                },
                                onDraftChanged = onNewsDraftChanged,
                                onSave = {
                                    val pendingFailure = saveFailure
                                    if (pendingFailure == null ||
                                        !editorConfirmationMatches(pendingFailure, newsEditorRevision, newsDraftRevision)
                                    ) {
                                        onSaveNews({ identity ->
                                            if (canShowEditorResult()) {
                                                saveFailure = identity
                                            }
                                        }) { result ->
                                            pendingSavedNewsId = result.newsId
                                            pendingSavedNewsWasNew = result.isNew
                                            pendingSavedNewsEditorGeneration =
                                                result.confirmationIdentity.editorGeneration
                                            pendingSavedNewsDraftRevision =
                                                result.confirmationIdentity.draftRevision
                                        }
                                    }
                                },
                            )
                        }
                        if (visibleFailure != null) {
                            ReguertaDialog(
                                type = ReguertaDialogType.ERROR,
                                title = stringResource(R.string.news_save_failure_dialog_title),
                                message = stringResource(R.string.feedback_unable_save_changes),
                                primaryAction = ReguertaDialogAction(
                                    label = stringResource(R.string.common_action_close),
                                    onClick = { if (saveFailure === visibleFailure) saveFailure = null },
                                ),
                            )
                        }
                        val uploadFailure = imageUploadFailure
                        if (uploadFailure != null && visibleFailure == null && !showNewsSavedDialog &&
                            visibilityOutcome == null && deletionNoticeToShow == null &&
                            pendingNewsVisibilityToShow == null && pendingNewsArticleToDelete == null &&
                            canShowEditorResult()
                        ) {
                            NewsImageUploadFailureDialog {
                                if (imageUploadFailure === uploadFailure) imageUploadFailure = null
                            }
                        }
                    }

                    HomeDestination.NOTIFICATIONS -> NotificationsFeedRoute(
                        notificationItems = notificationFeedItems,
                        shiftDetail = notificationShiftDetail,
                        loadingDetailEventId = loadingNotificationDetailEventId,
                        detailFailureToken = notificationDetailFailureToken.takeUnless {
                            showPushNotificationPermissionDialog
                        },
                        members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                        loadState = notificationInboxLoadState,
                        onRetry = {
                            if (currentDestination == HomeDestination.NOTIFICATIONS) onRetryNotificationsRoute()
                        },
                        onToggleDetail = onToggleNotificationDetail,
                        onDismissDetailFailure = onDismissNotificationDetailFailure,
                    )

                    HomeDestination.ADMIN_BROADCAST -> {
                        val visit = remember(member?.id, sessionEpoch, notificationEditorRevision) { HomeRouteVisit() }
                        var sendFailure by remember(visit) { mutableStateOf<EditorConfirmationIdentity?>(null) }
                        DisposableEffect(visit) {
                            onDispose { visit.isActive = false }
                        }
                        val currentFailure = sendFailure?.takeIf { identity ->
                            editorConfirmationMatches(identity, notificationEditorRevision, notificationDraftRevision)
                        }
                        NotificationEditorRoute(
                            draft = notificationDraft,
                            isSending = isSendingNotification,
                            onDraftChanged = onNotificationDraftChanged,
                            onSend = {
                                val pendingFailure = sendFailure
                                if (pendingFailure == null ||
                                    !editorConfirmationMatches(pendingFailure, notificationEditorRevision, notificationDraftRevision)
                                ) {
                                    onSendNotification({ failure ->
                                        if (visit.isActive && currentDestination == HomeDestination.ADMIN_BROADCAST) {
                                            sendFailure = failure
                                        }
                                    }) { result ->
                                        pendingNotificationEditorGeneration =
                                            result.confirmationIdentity.editorGeneration
                                        pendingNotificationDraftRevision =
                                            result.confirmationIdentity.draftRevision
                                    }
                                }
                            },
                        )
                        if (currentFailure != null && member?.canSendAdminNotifications == true &&
                            !showNotificationSentDialog &&
                            !isDrawerOpen && logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE
                        ) {
                            ReguertaDialog(
                                type = ReguertaDialogType.ERROR,
                                title = stringResource(R.string.notifications_send_failure_dialog_title),
                                message = stringResource(R.string.notifications_send_failure_dialog_message),
                                primaryAction = ReguertaDialogAction(
                                    label = stringResource(R.string.common_action_close),
                                    onClick = { if (sendFailure === currentFailure) sendFailure = null },
                                ),
                            )
                        }
                    }

                    HomeDestination.PRODUCTS -> ProductsRoute(
                    currentMember = member,
                    sessionEpoch = sessionEpoch,
                    products = productsFeed,
                    draft = productDraft,
                    editingProductId = editingProductId,
                    editorRevision = productEditorRevision,
                    loadState = productCatalogLoadState,
                    isSaving = isSavingProduct,
                    isUploadingImage = isUploadingProductImage,
                    onRefresh = onRefreshProducts,
                    onDraftChanged = onProductDraftChanged,
                    onCreateProduct = onStartCreatingProduct,
                    onEditProduct = onStartEditingProduct,
                    onPickImage = onUploadProductImageFromUri,
                    onClearImage = onClearProductImage,
                    onCancelEditor = onClearProductEditor,
                    onSaveProduct = onSaveProduct,
                    onArchiveProduct = onArchiveProduct,
                    onLoadEcoBasketPrice = onLoadEcoBasketPrice,
                    )

                    HomeDestination.MY_ORDER -> MyOrderRoute(
                    modifier = Modifier.fillMaxSize(),
                    currentMember = member,
                    members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                    catalogProducts = myOrderProductsFeed,
                    seasonalCommitments = myOrderSeasonalCommitmentsFeed,
                    defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
                    deliveryCalendarOverrides = deliveryCalendarOverrides,
                    nowOverrideMillis = nowOverrideMillis,
                    sessionEpoch = sessionEpoch,
                    isLoading = isLoadingMyOrderProducts,
                    cartOpenRequests = myOrderCartOpenRequests,
                    routeEntryRequests = myOrderRouteEntryRequests,
                    onRefresh = onRefreshMyOrderProducts,
                    onCartUnitsChange = { units -> myOrderCartUnits = units },
                    onReadOnlyModeChange = { isReadOnly -> isMyOrderReadOnlyMode = isReadOnly },
                    onCartVisibilityChange = { isVisible -> isMyOrderCartVisible = isVisible },
                    onEditConfirmedOrderActionChange = { editConfirmedMyOrder = it },
                    onReturnToConfirmedOrderActionChange = { returnToConfirmedMyOrder = it },
                    onCheckoutSuccessAcknowledge = {
                        navigateHome(HomeDestination.DASHBOARD)
                        isMyOrderCartVisible = false
                    },
                    )

                    HomeDestination.MY_ORDERS -> MyOrdersHistoryRoute(
                    modifier = Modifier.fillMaxSize(),
                    currentMember = member,
                    nowOverrideMillis = nowOverrideMillis,
                    )

                    HomeDestination.RECEIVED_ORDERS -> ReceivedOrdersRoute(
                    modifier = Modifier.fillMaxSize(),
                    currentMember = member,
                    shifts = shiftsFeed,
                    defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
                    deliveryCalendarOverrides = deliveryCalendarOverrides,
                    nowOverrideMillis = nowOverrideMillis,
                    sessionEpoch = sessionEpoch,
                    )

                    HomeDestination.RECEIVED_ORDERS_HISTORY -> ReceivedOrdersHistoryRoute(
                    modifier = Modifier.fillMaxSize(),
                    currentMember = member,
                    nowOverrideMillis = nowOverrideMillis,
                    )

                    HomeDestination.PROFILE -> SharedProfileRoute(
                    currentMember = member,
                    sessionEpoch = sessionEpoch,
                    members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                    profiles = sharedProfiles,
                    draft = sharedProfileDraft,
                    isLoading = isLoadingSharedProfiles,
                    isSaving = isSavingSharedProfile,
                    isUploadingImage = isUploadingSharedProfileImage,
                    isDeleting = isDeletingSharedProfile,
                    onLoad = { onLoaded, onFailure ->
                        onRefreshSharedProfiles(onLoaded) {
                            currentDestination == HomeDestination.PROFILE && !isDrawerOpen &&
                                logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE && onFailure()
                        }
                    },
                    onDraftChanged = onSharedProfileDraftChanged,
                    onPickImage = { sourceUri, onFailure ->
                        onUploadSharedProfileImageFromUri(sourceUri) {
                            currentDestination == HomeDestination.PROFILE && !isDrawerOpen &&
                                logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE && onFailure()
                        }
                    },
                    onClearImage = onClearSharedProfileImage,
                    onSave = { onFailure, onSuccess ->
                        val showFailure = {
                            currentDestination == HomeDestination.PROFILE && !isDrawerOpen &&
                                logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE && onFailure()
                        }
                        onSaveSharedProfile(showFailure) {
                            if (currentDestination == HomeDestination.PROFILE && onSuccess()) {
                                navigateHome(HomeDestination.PROFILE)
                            }
                        }
                    },
                    onDelete = { memberId, expectedSessionEpoch, onResult ->
                        if (currentDestination == HomeDestination.PROFILE) {
                            onDeleteSharedProfile(memberId, expectedSessionEpoch) { result ->
                                val canShowFailure = !isDrawerOpen &&
                                    logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE
                                currentDestination == HomeDestination.PROFILE &&
                                    (result != SharedProfileDeletionResult.FAILED || canShowFailure) &&
                                    onResult(result)
                            }
                        }
                    },
                    onTitleChanged = { titleOverride ->
                        sharedProfileTitleOverride = titleOverride
                    },
                    onDetailActionsChanged = { sharedProfileDetailActions = it },
                    )

                    HomeDestination.SHIFTS -> ShiftSwapActionFeedback(
                        visitKey = shiftsVisit,
                        allowDialogs = {
                            !isDrawerOpen && logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE &&
                                !showNewsSavedDialog && pendingNewsDeletionId == null && !showNotificationSentDialog
                        },
                        currentMemberId = member?.id,
                        shiftSwapRequests = shiftSwapRequests,
                        dismissedShiftSwapRequestIds = dismissedShiftSwapRequestIds,
                        isLoadingShifts = isLoadingShifts,
                        onAcceptShiftSwapRequest = { requestId, candidateShiftId, onResponseRejected, onUnconfirmed, onAcknowledged ->
                            onAcceptShiftSwapRequest(
                                requestId,
                                candidateShiftId,
                                { reason -> if (isCurrentShiftsVisit()) onResponseRejected(reason) },
                                { check -> if (isCurrentShiftsVisit()) onUnconfirmed(check) },
                                { if (isCurrentShiftsVisit()) onAcknowledged() },
                            )
                        },
                        onRejectShiftSwapRequest = { requestId, candidateShiftId, onResponseRejected, onUnconfirmed ->
                            onRejectShiftSwapRequest(
                                requestId,
                                candidateShiftId,
                                { reason -> if (isCurrentShiftsVisit()) onResponseRejected(reason) },
                                { check -> if (isCurrentShiftsVisit()) onUnconfirmed(check) },
                            )
                        },
                        onCancelShiftSwapRequest = { requestId, onFailure ->
                            onCancelShiftSwapRequest(requestId) { failure ->
                                if (isCurrentShiftsVisit()) onFailure(failure)
                            }
                        },
                        onConfirmShiftSwapRequest = { requestId, candidate, onUnconfirmed, onApplyFeedback ->
                            onConfirmShiftSwapRequest(
                                requestId,
                                candidate,
                                { if (isCurrentShiftsVisit()) onUnconfirmed() },
                                { reason -> if (isCurrentShiftsVisit()) onApplyFeedback(reason) },
                            )
                        },
                        onReadShiftBoard = { retryOnFailure ->
                            if (isCurrentShiftsVisit()) onRefreshShiftBoard(true, retryOnFailure)
                        },
                    ) { acceptShiftSwapRequest, rejectShiftSwapRequest, cancelShiftSwapRequest, confirmShiftSwapRequest, canShowApplied, appliedRequest ->
                        ShiftsRoute(
                            shifts = shiftsFeed,
                            shiftSwapRequests = shiftSwapRequests,
                            dismissedShiftSwapRequestIds = dismissedShiftSwapRequestIds,
                            pendingShiftSwapAvailabilityChecks = pendingShiftSwapAvailabilityChecks,
                            ineligibleShiftSwapTargets = ineligibleShiftSwapTargets,
                            closedShiftSwapRequestIds = closedShiftSwapRequestIds,
                            pendingShiftSwapApplicationChecks = pendingShiftSwapApplicationChecks,
                            acknowledgedShiftSwapCreates = acknowledgedShiftSwapCreates,
                            shiftSwapSubmissionStatuses = shiftSwapSubmissions.mapValues { (_, submission) -> submission.status },
                            deliveryCalendarOverrides = deliveryCalendarOverrides,
                            currentMember = member,
                            members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                            isLoading = isLoadingShifts,
                            hasLoadFailure = hasShiftsLoadFailure,
                            readbackFailure = shiftSwapReadbackFailure,
                            onRetryLoad = { onRefreshShiftBoard(false, true) },
                            isUpdatingShiftSwapRequest = isUpdatingShiftSwapRequest,
                            cancellingShiftSwapRequestId = cancellingShiftSwapRequestId,
                            confirmingShiftSwapApplication = confirmingShiftSwapApplication,
                            sendingShiftSwapResponse = sendingShiftSwapResponse,
                            nowMillis = effectiveNowMillis,
                            selectedSegment = shiftBoardSegment.value,
                            onSegmentSelected = { shiftBoardSegment.value = it },
                            readForegroundNowMillis = { nowOverrideMillis ?: System.currentTimeMillis() },
                            tracksShiftRequestClock = nowOverrideMillis == null,
                            onRequestShiftSwap = { shiftId ->
                                val submission = shiftSwapSubmissions[shiftId]
                                if (isCurrentShiftsVisit() && submission?.status != ShiftSwapSubmissionStatus.SENDING &&
                                    onStartCreatingShiftSwap(shiftId, sessionEpoch)
                                ) {
                                    shiftSwapStatusShiftId = shiftId.takeIf { submission != null }
                                    navigateHome(HomeDestination.SHIFT_SWAP_REQUEST)
                                }
                            },
                            onAcceptShiftSwapRequest = acceptShiftSwapRequest,
                            onRejectShiftSwapRequest = rejectShiftSwapRequest,
                            onCancelShiftSwapRequest = cancelShiftSwapRequest,
                            onConfirmShiftSwapRequest = confirmShiftSwapRequest,
                            onDismissShiftSwapActivity = { requestId -> onDismissShiftSwapActivity(requestId, sessionEpoch) },
                            showAppliedSwapConfirmation = canShowApplied,
                            preferredAppliedSwapRequest = appliedRequest,
                            onOpenCoverage = if (coverageModel?.isAvailableFor(coverageSession) == true) {
                                { navigateHome(HomeDestination.SHIFT_COVERAGE) }
                            } else null,
                        )
                    }

                    HomeDestination.SHIFT_COVERAGE -> coverageModel?.let {
                        CoverageScreen(
                            it,
                            expectedSession = coverageSession,
                            showsOwnHeader = false,
                            onExit = { navigateHome(HomeDestination.SHIFTS) },
                        )
                    }

                    HomeDestination.SHIFT_SWAP_REQUEST -> {
                        if (shiftSwapStatusShiftId == null) {
                            ShiftSwapRequestRoute(
                                draft = shiftSwapDraft,
                                createRejection = shiftSwapCreateRejection,
                                onDismissCreateRejection = onDismissShiftSwapCreateRejection,
                                submission = shiftSwapSubmissions[shiftSwapDraft.shiftId],
                                onCheckSubmission = { receiptId ->
                                    onCheckShiftSwapSubmission(shiftSwapDraft.shiftId, receiptId)
                                },
                                shifts = shiftsFeed,
                                deliveryCalendarOverrides = deliveryCalendarOverrides,
                                members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                                isSaving = isSavingShiftSwapRequest,
                                nowMillis = effectiveNowMillis,
                                tracksShiftRequestClock = nowOverrideMillis == null,
                                readNowMillis = { nowOverrideMillis ?: System.currentTimeMillis() },
                                onDraftChanged = onShiftSwapDraftChanged,
                                onSave = { onSaveShiftSwapRequest { navigateHome(HomeDestination.SHIFTS) } },
                            )
                        } else if (shiftSwapStatusSubmission != null) {
                            ShiftSwapRequestStatusRoute(
                                submission = shiftSwapStatusSubmission,
                                shifts = shiftsFeed,
                                deliveryCalendarOverrides = deliveryCalendarOverrides,
                                onCheck = { receiptId ->
                                    onCheckShiftSwapSubmission(shiftSwapStatusSubmission.draft.shiftId, receiptId)
                                },
                            )
                        }
                    }

                    HomeDestination.SETTINGS -> SettingsRoute(
                    appAppearance = appAppearance,
                    currentMember = member,
                    authenticatedMember = (mode as? SessionMode.Authorized)?.authenticatedMember,
                    members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                    shifts = shiftsFeed,
                    deliveryCalendarOverrides = deliveryCalendarOverrides,
                    defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
                    isLoadingDeliveryCalendar = isLoadingDeliveryCalendar,
                    deliveryCalendarReadRevision = deliveryCalendarReadRevision,
                    isSavingDeliveryCalendar = isSavingDeliveryCalendar,
                    isSubmittingShiftPlanningRequest = isSubmittingShiftPlanningRequest,
                    activeShiftPlanningPreviewRequestId = activeShiftPlanningPreviewRequestId,
                    shiftPlanningObservation = shiftPlanningObservation,
                    shiftPlanningCandidate = shiftPlanningCandidate,
                    isLoadingShiftPlanningCandidate = isLoadingShiftPlanningCandidate,
                    isRefreshingShiftsAfterActivation = isRefreshingShiftsAfterActivation,
                    updatedShiftBoardActivationRequestId = updatedShiftBoardActivationRequestId,
                    isUpdatingProducerCatalogVisibility = isUpdatingProducerCatalogVisibility,
                    isDevelopImpersonationEnabled = isDevelopImpersonationEnabled,
                    nowOverrideMillis = nowOverrideMillis,
                    onImpersonateMember = onImpersonateMember,
                    onClearImpersonation = onClearImpersonation,
                    onSetNowOverrideMillis = onSetNowOverrideMillis,
                    onShiftNowByDays = onShiftNowByDays,
                    onAppAppearanceChanged = onAppAppearanceChanged,
                    onSetProducerCatalogVisibility = onSetProducerCatalogVisibility,
                    onRefreshDeliveryCalendar = onRefreshDeliveryCalendar,
                    allowCalendarReadFailureDialog = !isDrawerOpen &&
                        logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE,
                    onSaveDeliveryCalendarOverride = onSaveDeliveryCalendarOverride,
                    onSubmitShiftPlanningRequest = onSubmitShiftPlanningRequest,
                    onStageShiftPlanningPreview = onStageShiftPlanningPreview,
                    sessionEpoch = sessionEpoch,
                    onLoadEcoBasketPricingWeeks = onLoadEcoBasketPricingWeeks,
                    onScheduleEcoBasketPrice = onScheduleEcoBasketPrice,
                    )

                    HomeDestination.USERS -> {
                        val failedRead = usersDirectoryRead?.takeIf {
                            it.failed && !isDrawerOpen && logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE
                        }
                        UsersRoute(
                            currentMember = member,
                            sessionEpoch = sessionEpoch,
                            members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                            draft = draft,
                            isEditorOpen = isUsersEditorOpen,
                            editingMemberId = editingMemberId,
                            onDraftChanged = onDraftChanged,
                            onEditorStateChanged = { isOpen, memberId ->
                                if (isOpen) usersDirectoryRead = null
                                isUsersEditorOpen = isOpen
                                editingMemberId = memberId
                            },
                            onSaveMemberDraft = onSaveMemberDraft,
                            onDismissDirectoryLoadFailure = failedRead?.let { read ->
                                { if (usersDirectoryRead === read) usersDirectoryRead = null }
                            },
                            onToggleActive = onToggleActive,
                        )
                    }

                    HomeDestination.BYLAWS -> BylawsRoute(
                        queryInput = bylawsQueryInput,
                        answerResult = bylawsAnswerResult,
                        assistantCapability = bylawsAssistantCapability,
                        isLoading = isAskingBylaws,
                        onQueryChanged = onBylawsQueryChanged,
                        onAsk = onAskBylawsQuestion,
                        onClear = onClearBylawsResult,
                        onCancel = onCancelBylawsConsultation,
                        onPrepareModel = onPrepareBylawsModel,
                        onRetryCapability = onPrepareBylawsRoute,
                        isDevelopBuild = isDevelopImpersonationEnabled,
                        answerNotice = bylawsAnswerNotice?.takeIf { it.sessionEpoch == sessionEpoch },
                        onDismissAnswerNotice = onDismissBylawsAnswerNotice,
                    )

                    }
                }
                }

                if (isHomeShifted) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = HomeDrawerScrimAlpha))
                            .clickable(onClick = ::closeDrawer),
                    )
                }

            }
        }

    }
    val failedNewsRead = newsFeedRead
    if (failedNewsRead != null && failedNewsRead.failureRevision == newsReadRevision &&
        currentDestination == HomeDestination.NEWS && !isLoadingNews &&
        !isDrawerOpen && logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE &&
        !showNewsSavedDialog && visibilityOutcome == null && deletionNoticeToShow == null &&
        pendingNewsVisibilityToShow == null && pendingNewsArticleToDelete == null
    ) {
        ReguertaDialog(
            type = ReguertaDialogType.ERROR,
            title = stringResource(R.string.feedback_load_error_title),
            message = stringResource(R.string.feedback_unable_load_data),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_close),
                onClick = {
                    if (newsFeedRead === failedNewsRead) failedNewsRead.failureRevision = null
                },
            ),
        )
    }

    if (showNewsSavedDialog) {
        ReguertaDialog(
            type = ReguertaDialogType.INFO,
            title = stringResource(
                if (pendingSavedNewsWasNew) {
                    R.string.news_save_created_dialog_title
                } else {
                    R.string.news_save_updated_dialog_title
                },
            ),
            message = stringResource(
                if (pendingSavedNewsWasNew) {
                    R.string.news_save_created_dialog_message
                } else {
                    R.string.news_save_updated_dialog_message
                },
            ),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_close),
                onClick = ::closeNewsSaveDialog,
            ),
            onDismissRequest = ::closeNewsSaveDialog,
        )
    }

    if (visibilityOutcome != null && !showNewsSavedDialog && !isDrawerOpen &&
        logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE &&
        pendingNewsVisibilityToShow == null && pendingNewsArticleToDelete == null
    ) {
        NewsVisibilityOutcomeDialog(visibilityOutcome, onClose = { feedbackVisit.outcome = null })
    }

    if (deletionNoticeToShow != null && !showNewsSavedDialog && visibilityOutcome == null && !isDrawerOpen &&
        logoutConfirmation.value == HomeLogoutConfirmationPhase.IDLE &&
        pendingNewsVisibilityToShow == null && pendingNewsArticleToDelete == null
    ) {
        NewsDeletionOutcomeDialog(failed = deletionNoticeToShow.failed) {
            if (feedbackVisit.deletionFailure === deletionNoticeToShow) feedbackVisit.deletionFailure = null
            if (deletedNewsNotice === deletionNoticeToShow) deletedNewsNotice = null
        }
    }

    pendingNewsVisibilityToShow?.let { request ->
        NewsVisibilityDialog(
            isArchiving = request.expectedActive,
            enabled = newsActionsEnabled && pendingNewsDeletionId == null,
            onConfirm = {
                if (pendingNewsVisibility === request) {
                    pendingNewsVisibility = null
                    val origin = currentDestination
                    onSetNewsActive(request) { outcome ->
                        if (isCurrentNewsFeedbackVisit(origin)) feedbackVisit.outcome = outcome
                    }
                }
            },
            onDismiss = {
                if (pendingNewsVisibility === request) pendingNewsVisibility = null
            },
        )
    }

    pendingNewsArticleToDelete?.let { article ->
        val pendingRequestRevision = newsDeletionRequestRevision
        val deletesFromEditor = newsDeletionEditorRevision != null
        ReguertaDialog(
            type = ReguertaDialogType.ERROR,
            title = stringResource(R.string.news_delete_dialog_title),
            message = stringResource(R.string.news_delete_dialog_message, article.title),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.news_delete_action_confirm),
                enabled = newsActionsEnabled,
                onClick = {
                    val origin = currentDestination
                    fun ownsOutcome() = isCurrentNewsFeedbackVisit(origin) &&
                        latestNewsDeletionRequestRevision == pendingRequestRevision

                    onDeleteNews(
                        article.id,
                        pendingRequestRevision,
                        {
                            if (ownsOutcome()) {
                                feedbackVisit.deletionFailure = NewsDeletionNotice(pendingRequestRevision, failed = true)
                            }
                        },
                        {
                            if (ownsOutcome()) {
                                deletedNewsNotice = NewsDeletionNotice(pendingRequestRevision, failed = false)
                                if (deletesFromEditor) currentDestination = HomeDestination.NEWS
                            }
                        },
                    )
                },
            ),
            secondaryAction = ReguertaDialogAction(
                label = stringResource(R.string.news_delete_action_cancel),
                enabled = !isDeletingNews,
                onClick = { onClearNewsDeletionRequest(pendingRequestRevision) },
            ),
            dismissible = !isDeletingNews,
            equalWidthActionsAtStandardTextSize = true,
            onDismissRequest = { onClearNewsDeletionRequest(pendingRequestRevision) },
        )
    }

    if (showNotificationSentDialog) {
        ReguertaDialog(
            type = ReguertaDialogType.INFO,
            title = stringResource(R.string.notifications_send_success_dialog_title),
            message = stringResource(R.string.notifications_send_success_dialog_message),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_close),
                onClick = ::closeNotificationSentDialog,
            ),
            onDismissRequest = ::closeNotificationSentDialog,
        )
    }

    if (showPushNotificationPermissionDialog && currentDestination == HomeDestination.NOTIFICATIONS) {
        ReguertaDialog(
            type = ReguertaDialogType.INFO,
            title = stringResource(R.string.notifications_push_permission_dialog_title),
            message = stringResource(R.string.notifications_push_permission_dialog_message),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.notifications_push_permission_dialog_settings),
                onClick = onOpenPushNotificationSettings,
            ),
            secondaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_close),
                onClick = onDismissPushNotificationPermissionDialog,
            ),
            equalWidthActionsAtStandardTextSize = true,
            onDismissRequest = onDismissPushNotificationPermissionDialog,
        )
    }
}
}

@Composable
internal fun rememberShiftBoardSegment(memberId: String?, sessionEpoch: Long): MutableState<ShiftBoardSegment> =
    key(memberId, sessionEpoch) {
        rememberSaveable { mutableStateOf(ShiftBoardSegment.DELIVERY) }
    }

private class HomeRouteVisit {
    var isActive = true
}

private class NewsFeedbackVisit {
    var isActive = true
    var outcome by mutableStateOf<NewsVisibilityOutcome?>(null)
    var deletionFailure by mutableStateOf<NewsDeletionNotice?>(null)
}

private class NewsDeletionNotice(val requestRevision: Long, val failed: Boolean)

private class NewsFeedRead {
    var failureRevision by mutableStateOf<Long?>(null)
}

private class UsersDirectoryRead {
    var failed by mutableStateOf(false)
}

internal fun editorConfirmationMatches(
    identity: EditorConfirmationIdentity,
    editorGeneration: Long,
    draftRevision: Long,
): Boolean = identity.editorGeneration == editorGeneration &&
    identity.draftRevision == draftRevision

internal fun editorConfirmationIsSuperseded(
    identity: EditorConfirmationIdentity,
    editorGeneration: Long,
    draftRevision: Long,
): Boolean = editorGeneration > identity.editorGeneration ||
    (
        editorGeneration == identity.editorGeneration &&
            draftRevision > identity.draftRevision
        )

@Composable
internal fun HomeDrawerContentWithLogoutConfirmation(
    member: Member?,
    sharedProfile: SharedProfile?,
    currentDestination: HomeDestination,
    installedVersion: String,
    isDevelopBuild: Boolean,
    onNavigate: (HomeDestination) -> Unit,
    onCloseDrawer: () -> Unit,
    onSignOut: () -> Unit,
    confirmation: MutableState<HomeLogoutConfirmationPhase> = rememberSaveable {
        mutableStateOf(HomeLogoutConfirmationPhase.IDLE)
    },
    isOpen: Boolean = true,
) {
    LaunchedEffect(confirmation.value) {
        if (confirmation.value != HomeLogoutConfirmationPhase.PENDING) return@LaunchedEffect
        delay(HomeLogoutConfirmationDelayMillis)
        confirmation.value = HomeLogoutConfirmationPhase.VISIBLE
    }

    fun dismissLogoutConfirmation() {
        confirmation.value = HomeLogoutConfirmationPhase.IDLE
    }

    HomeDrawerContent(
        member = member,
        sharedProfile = sharedProfile,
        currentDestination = currentDestination,
        installedVersion = installedVersion,
        isDevelopBuild = isDevelopBuild,
        onNavigate = onNavigate,
        onCloseDrawer = onCloseDrawer,
        isOpen = isOpen,
        onSignOut = {
            confirmation.value = HomeLogoutConfirmationPhase.PENDING
            onCloseDrawer()
        },
    )

    if (confirmation.value == HomeLogoutConfirmationPhase.VISIBLE) {
        HomeLogoutConfirmationDialog(
            onConfirmSignOut = {
                dismissLogoutConfirmation()
                onSignOut()
            },
            onDismiss = ::dismissLogoutConfirmation,
        )
    }
}

@Composable
private fun HomeLogoutConfirmationDialog(
    onConfirmSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    ReguertaDialog(
        type = ReguertaDialogType.INFO,
        title = stringResource(R.string.access_action_sign_out),
        message = stringResource(R.string.access_action_sign_out_confirm_message),
        primaryAction = ReguertaDialogAction(
            label = stringResource(R.string.common_action_confirm),
            onClick = onConfirmSignOut,
        ),
        secondaryAction = ReguertaDialogAction(
            label = stringResource(R.string.common_action_back),
            onClick = onDismiss,
        ),
        equalWidthActionsAtStandardTextSize = true,
        onDismissRequest = onDismiss,
    )
}
