package com.reguerta.user.presentation.home

import com.reguerta.user.presentation.shifts.ShiftSwapRequestStatusRoute
import com.reguerta.user.presentation.shifts.ShiftBoardSegment
import com.reguerta.user.presentation.shifts.ShiftSwapActionFeedback
import com.reguerta.user.presentation.shifts.ShiftSwapApplyFeedback
import com.reguerta.user.presentation.shifts.ShiftSwapCancellationFailure
import com.reguerta.user.presentation.root.AcknowledgedShiftSwapReadback
import com.reguerta.user.presentation.root.ShiftSwapApplication
import com.reguerta.user.presentation.root.ShiftSwapAvailabilityCheck
import com.reguerta.user.presentation.root.ShiftSwapResponseInFlight
import com.reguerta.user.presentation.root.ShiftSwapTarget
import com.reguerta.user.presentation.root.ShiftSwapCreateRejection
import com.reguerta.user.presentation.root.ShiftSwapSubmission
import com.reguerta.user.presentation.root.ShiftSwapSubmissionStatus
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapResponseRejection
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import com.reguerta.user.presentation.bylaws.BylawsRoute
import com.reguerta.user.presentation.news.NewsEditorRoute
import com.reguerta.user.presentation.news.NewsFeedRoute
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
import com.reguerta.user.presentation.sharedprofile.SharedProfileRoute
import com.reguerta.user.presentation.shifts.ShiftSwapRequestRoute
import com.reguerta.user.presentation.shifts.ShiftsRoute
import com.reguerta.user.presentation.users.UsersRoute
import com.reguerta.user.presentation.users.usersEditorTitleRes
import com.reguerta.user.presentation.root.BylawsAnswerResult
import com.reguerta.user.presentation.root.BylawsAnswerNotice
import com.reguerta.user.presentation.root.EditorConfirmationIdentity
import com.reguerta.user.presentation.root.MemberDraft
import com.reguerta.user.presentation.root.MyOrderFreshnessUiState
import com.reguerta.user.presentation.root.NewsDraft
import com.reguerta.user.presentation.root.NewsSaveResult
import com.reguerta.user.presentation.root.NotificationDraft
import com.reguerta.user.presentation.root.NotificationFeedItem
import com.reguerta.user.presentation.root.NotificationSendResult
import com.reguerta.user.domain.notifications.ShiftNotificationDetail
import com.reguerta.user.domain.notifications.ShiftNotificationPushReference
import com.reguerta.user.presentation.root.ProductDraft
import com.reguerta.user.presentation.root.SessionMode
import com.reguerta.user.presentation.root.SharedProfileDraft
import com.reguerta.user.presentation.root.ShiftSwapDraft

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.canAccessReceivedOrders
import com.reguerta.user.domain.access.canPublishNews
import com.reguerta.user.domain.bylaws.BylawsAssistantCapability
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.commitments.SeasonalCommitment
import com.reguerta.user.domain.news.NewsArticle
import com.reguerta.user.domain.profiles.SharedProfile
import com.reguerta.user.domain.products.EcoBasketPricingWeek
import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSession
import com.reguerta.user.presentation.shiftcoverage.CoverageRouteViewModel
import com.reguerta.user.presentation.shiftcoverage.CoverageScreen
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftPlanningCandidate
import com.reguerta.user.domain.shifts.ShiftPlanningRequestObservation
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaFlatButton
import com.reguerta.user.ui.theme.AppAppearance
import kotlinx.coroutines.delay

private const val HomeDrawerAnimationMillis = 400
private const val HomeDrawerWidthFraction = 304f / 390f
private const val HomeDrawerScrimAlpha = 0.15f
private const val HomeLogoutConfirmationDelayMillis = 80L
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
    notificationFeedItems: List<NotificationFeedItem>,
    notificationShiftDetail: ShiftNotificationDetail?,
    loadingNotificationDetailEventId: String?,
    hasUnreadNotifications: Boolean,
    notificationDraft: NotificationDraft,
    notificationEditorRevision: Long,
    notificationDraftRevision: Long,
    productsFeed: List<Product>,
    myOrderProductsFeed: List<Product>,
    myOrderSeasonalCommitmentsFeed: List<SeasonalCommitment>,
    productDraft: ProductDraft,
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
    isSavingNews: Boolean,
    isUploadingNewsImage: Boolean,
    isLoadingNotifications: Boolean,
    isSendingNotification: Boolean,
    showPushNotificationPermissionDialog: Boolean,
    pendingShiftNotificationPush: ShiftNotificationPushReference?,
    isLoadingProducts: Boolean,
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
    isSavingDeliveryCalendar: Boolean,
    isSubmittingShiftPlanningRequest: Boolean,
    shiftPlanningObservation: ShiftPlanningRequestObservation?,
    shiftPlanningCandidate: ShiftPlanningCandidate?,
    isLoadingShiftPlanningCandidate: Boolean,
    isRefreshingShiftsAfterActivation: Boolean,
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
    onToggleActive: (String) -> Unit,
    onCreateMember: () -> Unit,
    onSaveMemberDraft: (String?, onSuccess: (String) -> Unit) -> Unit,
    onStartCreatingNews: () -> Unit,
    onStartCreatingNotification: () -> Unit,
    onPrepareNotificationsRoute: (String?) -> Unit,
    onConsumeShiftNotificationPush: (ShiftNotificationPushReference) -> Unit,
    onOpenNotificationDetail: (String) -> Unit,
    onPrepareBylawsRoute: () -> Unit,
    onCancelBylawsConsultation: () -> Unit,
    onMarkVisibleNotificationsReadOnExit: () -> Unit,
    onDismissPushNotificationPermissionDialog: () -> Unit,
    onOpenPushNotificationSettings: () -> Unit,
    onStartCreatingProduct: () -> Unit,
    onStartEditingNews: (String) -> Unit,
    onStartEditingProduct: (String) -> Unit,
    onUploadProductImageFromUri: (Uri) -> Unit,
    onClearProductImage: () -> Unit,
    onUploadNewsImageFromUri: (Uri) -> Unit,
    onClearNewsImage: () -> Unit,
    onUploadSharedProfileImageFromUri: (Uri) -> Unit,
    onClearSharedProfileImage: () -> Unit,
    onSaveNews: (onSuccess: (NewsSaveResult) -> Unit) -> Unit,
    onSaveProduct: (onSuccess: (String) -> Unit) -> Unit,
    onSetProducerCatalogVisibility: (Boolean, onSuccess: () -> Unit) -> Unit,
    onSendNotification: (onSuccess: (NotificationSendResult) -> Unit) -> Unit,
    onRequestDeleteNews: (String) -> Unit,
    onClearNewsDeletionRequest: (Long) -> Unit,
    onDeleteNews: (String, Long, () -> Unit) -> Unit,
    onArchiveProduct: (String, onSuccess: () -> Unit) -> Unit,
    onRefreshNews: () -> Unit,
    onRefreshProducts: () -> Unit,
    onRefreshMyOrderProducts: () -> Unit,
    onRefreshSharedProfiles: () -> Unit,
    onRefreshMembers: () -> Unit,
    onRefreshShifts: () -> Unit,
    onRefreshDeliveryCalendar: () -> Unit,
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
    onSaveSharedProfile: (onSuccess: () -> Unit) -> Unit,
    onDeleteSharedProfile: (onSuccess: () -> Unit) -> Unit,
    onDismissShiftSwapActivity: (String, Long) -> Unit,
    onSaveDeliveryCalendarOverride: (String, DeliveryWeekday, String, onSuccess: () -> Unit) -> Unit,
    onSubmitShiftPlanningRequest: (Int, Int, onSuccess: () -> Unit) -> Unit,
    onStageShiftPlanningPreview: (onSuccess: () -> Unit) -> Unit,
    onRetryMyOrderFreshness: () -> Long?,
    onValidateMyOrderFreshnessReceipt: (Long?) -> Boolean,
    onOpenProducts: () -> Unit,
    onOpenShifts: () -> Unit,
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
    var currentDestination by rememberSaveable(stateSaver = HomeDestinationSaver) {
        mutableStateOf(HomeDestination.DASHBOARD)
    }
    var shiftSwapStatusShiftId by rememberSaveable { mutableStateOf<String?>(null) }
    val shiftSwapStatusSubmission = shiftSwapStatusShiftId?.let(shiftSwapSubmissions::get)
    var pendingSavedNewsId by remember { mutableStateOf<String?>(null) }
    var pendingSavedNewsWasNew by remember { mutableStateOf(false) }
    var pendingSavedNewsEditorGeneration by remember { mutableStateOf<Long?>(null) }
    var pendingSavedNewsDraftRevision by remember { mutableStateOf<Long?>(null) }
    var pendingNotificationEditorGeneration by remember { mutableStateOf<Long?>(null) }
    var pendingNotificationDraftRevision by remember { mutableStateOf<Long?>(null) }
    var highlightedNewsId by rememberSaveable { mutableStateOf<String?>(null) }
    var myOrderCartUnits by rememberSaveable { mutableIntStateOf(0) }
    var myOrderCartOpenRequests by rememberSaveable { mutableIntStateOf(0) }
    var myOrderRouteEntryRequests by rememberSaveable { mutableIntStateOf(0) }
    var pendingMyOrderEntryGeneration by remember { mutableStateOf<Long?>(null) }
    var isMyOrderReadOnlyMode by rememberSaveable { mutableStateOf(false) }
    var isMyOrderCartVisible by rememberSaveable { mutableStateOf(false) }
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
    }

    fun closeDrawer() {
        isDrawerOpen = false
    }

    fun navigateHome(destination: HomeDestination, openingNotificationEventId: String? = null) {
        val previousDestination = currentDestination
        if (previousDestination == HomeDestination.SHIFTS && previousDestination != destination) {
            shiftsVisit.isActive = false
            shiftBoardVisit = HomeRouteVisit()
        }
        if (previousDestination == HomeDestination.SHIFT_SWAP_REQUEST && destination != HomeDestination.SHIFT_SWAP_REQUEST) {
            shiftSwapStatusShiftId = null
            onClearShiftSwapDraft()
        }
        if (previousDestination == HomeDestination.NOTIFICATIONS && destination != HomeDestination.NOTIFICATIONS) {
            onMarkVisibleNotificationsReadOnExit()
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
            onRefreshNews()
        } else if (destination == HomeDestination.NOTIFICATIONS) {
            onPrepareNotificationsRoute(openingNotificationEventId)
        } else if (destination == HomeDestination.PRODUCTS) {
            onRefreshProducts()
        } else if (destination == HomeDestination.PROFILE) {
            onRefreshSharedProfiles()
        } else if (destination == HomeDestination.USERS) {
            onRefreshMembers()
        } else if (destination == HomeDestination.SHIFTS) {
            onRefreshShiftBoard(false, true)
            coverageModel?.refreshAvailability()
        } else if (destination == HomeDestination.SHIFT_COVERAGE) {
            coverageModel?.bindSession(coverageSession)
            if (openingNotificationEventId == null) coverageModel?.refresh()
        } else if (destination == HomeDestination.SHIFT_SWAP_REQUEST && shiftSwapStatusShiftId == null) {
            onRefreshShifts()
        } else if (destination == HomeDestination.ADMIN_BROADCAST) {
            onStartCreatingNotification()
        } else if (destination == HomeDestination.SETTINGS) {
            onRefreshDeliveryCalendar()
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
                    val homeShellTitle = when {
                        currentDestination == HomeDestination.SHIFT_SWAP_REQUEST && shiftSwapStatusShiftId != null ->
                            stringResource(R.string.shift_swap_request_status_title)
                        currentDestination == HomeDestination.DASHBOARD -> formatHomeTopBarDate(
                            nowMillis = effectiveNowMillis,
                            locale = locale,
                        )
                        currentDestination == HomeDestination.MY_ORDER && isMyOrderCartVisible && !isMyOrderReadOnlyMode -> {
                            stringResource(R.string.my_order_cart_title)
                        }
                        shouldHideHomeShellTitle(
                            destination = currentDestination,
                            isMyOrderCartVisible = isMyOrderCartVisible,
                            isMyOrderReadOnlyMode = isMyOrderReadOnlyMode,
                        ) -> ""
                        currentDestination == HomeDestination.MY_ORDERS -> ""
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
                            if (currentDestination == HomeDestination.MY_ORDER && returnToConfirmedMyOrder?.invoke() == true) {
                                isMyOrderCartVisible = false
                            } else if (currentDestination == HomeDestination.PRODUCTS && isProductEditorOpen(editingProductId)) {
                                onClearProductEditor()
                            } else if (currentDestination == HomeDestination.USERS && isUsersEditorOpen) {
                                isUsersEditorOpen = false
                                editingMemberId = null
                                onDraftChanged(MemberDraft())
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
                    highlightedNewsId = highlightedNewsId,
                    onCreateNews = {
                        onStartCreatingNews()
                        navigateHome(HomeDestination.PUBLISH_NEWS)
                    },
                    onEditNews = { newsId ->
                        onStartEditingNews(newsId)
                        navigateHome(HomeDestination.PUBLISH_NEWS)
                    },
                    onRequestDeleteNews = { newsId ->
                        onRequestDeleteNews(newsId)
                    },
                    )

                    HomeDestination.PUBLISH_NEWS -> NewsEditorRoute(
                    draft = newsDraft,
                    isSaving = isSavingNews,
                    isUploadingImage = isUploadingNewsImage,
                    isEditing = editingNewsId != null,
                    onPickImage = onUploadNewsImageFromUri,
                    onClearImage = onClearNewsImage,
                    onDraftChanged = onNewsDraftChanged,
                    onSave = {
                        onSaveNews { result ->
                            pendingSavedNewsId = result.newsId
                            pendingSavedNewsWasNew = result.isNew
                            pendingSavedNewsEditorGeneration =
                                result.confirmationIdentity.editorGeneration
                            pendingSavedNewsDraftRevision =
                                result.confirmationIdentity.draftRevision
                        }
                    },
                    )

                    HomeDestination.NOTIFICATIONS -> NotificationsFeedRoute(
                        notificationItems = notificationFeedItems,
                        shiftDetail = notificationShiftDetail,
                        loadingDetailEventId = loadingNotificationDetailEventId,
                        members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                        isLoading = isLoadingNotifications,
                        onOpenDetail = onOpenNotificationDetail,
                    )

                    HomeDestination.ADMIN_BROADCAST -> NotificationEditorRoute(
                    draft = notificationDraft,
                    isSending = isSendingNotification,
                    onDraftChanged = onNotificationDraftChanged,
                    onSend = {
                        onSendNotification { result ->
                            pendingNotificationEditorGeneration =
                                result.confirmationIdentity.editorGeneration
                            pendingNotificationDraftRevision =
                                result.confirmationIdentity.draftRevision
                        }
                    },
                    )

                    HomeDestination.PRODUCTS -> ProductsRoute(
                    currentMember = member,
                    products = productsFeed,
                    draft = productDraft,
                    editingProductId = editingProductId,
                    isLoading = isLoadingProducts,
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
                    sessionEpoch = sessionEpoch,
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
                    isLoading = isLoadingMyOrderProducts,
                    cartOpenRequests = myOrderCartOpenRequests,
                    routeEntryRequests = myOrderRouteEntryRequests,
                    sessionEpoch = sessionEpoch,
                    onRefresh = onRefreshMyOrderProducts,
                    onCartUnitsChange = { units -> myOrderCartUnits = units },
                    onReadOnlyModeChange = { isReadOnly -> isMyOrderReadOnlyMode = isReadOnly },
                    onCartVisibilityChange = { isVisible -> isMyOrderCartVisible = isVisible },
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
                    members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                    profiles = sharedProfiles,
                    draft = sharedProfileDraft,
                    isLoading = isLoadingSharedProfiles,
                    isSaving = isSavingSharedProfile,
                    isUploadingImage = isUploadingSharedProfileImage,
                    isDeleting = isDeletingSharedProfile,
                    onDraftChanged = onSharedProfileDraftChanged,
                    onPickImage = onUploadSharedProfileImageFromUri,
                    onClearImage = onClearSharedProfileImage,
                    onSave = { onSuccess ->
                        onSaveSharedProfile {
                            onSuccess()
                            navigateHome(HomeDestination.PROFILE)
                        }
                    },
                    onDelete = {
                        onDeleteSharedProfile {
                            navigateHome(HomeDestination.PROFILE)
                        }
                    },
                    onTitleChanged = { titleOverride ->
                        sharedProfileTitleOverride = titleOverride
                    },
                    )

                    HomeDestination.SHIFTS -> ShiftSwapActionFeedback(
                        visitKey = shiftsVisit,
                        allowDialogs = {
                            !isDrawerOpen && pendingSavedNewsId == null && pendingNewsDeletionId == null &&
                                pendingNotificationEditorGeneration == null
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
                        CoverageScreen(it, expectedSession = coverageSession)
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
                    isSavingDeliveryCalendar = isSavingDeliveryCalendar,
                    isSubmittingShiftPlanningRequest = isSubmittingShiftPlanningRequest,
                    shiftPlanningObservation = shiftPlanningObservation,
                    shiftPlanningCandidate = shiftPlanningCandidate,
                    isLoadingShiftPlanningCandidate = isLoadingShiftPlanningCandidate,
                    isRefreshingShiftsAfterActivation = isRefreshingShiftsAfterActivation,
                    isUpdatingProducerCatalogVisibility = isUpdatingProducerCatalogVisibility,
                    isDevelopImpersonationEnabled = isDevelopImpersonationEnabled,
                    nowOverrideMillis = nowOverrideMillis,
                    onImpersonateMember = onImpersonateMember,
                    onClearImpersonation = onClearImpersonation,
                    onSetNowOverrideMillis = onSetNowOverrideMillis,
                    onShiftNowByDays = onShiftNowByDays,
                    onAppAppearanceChanged = onAppAppearanceChanged,
                    onSetProducerCatalogVisibility = onSetProducerCatalogVisibility,
                    onSaveDeliveryCalendarOverride = onSaveDeliveryCalendarOverride,
                    onSubmitShiftPlanningRequest = onSubmitShiftPlanningRequest,
                    onStageShiftPlanningPreview = onStageShiftPlanningPreview,
                    sessionEpoch = sessionEpoch,
                    onLoadEcoBasketPricingWeeks = onLoadEcoBasketPricingWeeks,
                    onScheduleEcoBasketPrice = onScheduleEcoBasketPrice,
                    )

                    HomeDestination.USERS -> UsersRoute(
                    currentMember = member,
                    members = (mode as? SessionMode.Authorized)?.members.orEmpty(),
                    draft = draft,
                    isEditorOpen = isUsersEditorOpen,
                    editingMemberId = editingMemberId,
                    onDraftChanged = onDraftChanged,
                    onEditorStateChanged = { isOpen, memberId ->
                        isUsersEditorOpen = isOpen
                        editingMemberId = memberId
                    },
                    onSaveMemberDraft = onSaveMemberDraft,
                    onRefreshMembers = onRefreshMembers,
                    onToggleActive = onToggleActive,
                    )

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
    val savedNewsId = pendingSavedNewsId
    val savedNewsIdentity = pendingNewsConfirmationIdentity()
    if (
        savedNewsId != null &&
        savedNewsIdentity != null &&
        editorConfirmationMatches(savedNewsIdentity, newsEditorRevision, newsDraftRevision)
    ) {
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

    pendingNewsDeletionId?.let { pendingId ->
        val pendingRequestRevision = newsDeletionRequestRevision
        val title = newsFeed.firstOrNull { it.id == pendingId }?.title.orEmpty()
        ReguertaDialog(
            type = ReguertaDialogType.ERROR,
            title = stringResource(R.string.news_delete_dialog_title),
            message = stringResource(R.string.news_delete_dialog_message, title),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.news_delete_action_confirm),
                onClick = {
                    onDeleteNews(pendingId, pendingRequestRevision) {}
                },
            ),
            secondaryAction = ReguertaDialogAction(
                label = stringResource(R.string.news_delete_action_cancel),
                onClick = { onClearNewsDeletionRequest(pendingRequestRevision) },
            ),
            onDismissRequest = { onClearNewsDeletionRequest(pendingRequestRevision) },
        )
    }

    val notificationConfirmationIdentity = pendingNotificationConfirmationIdentity()
    if (
        notificationConfirmationIdentity != null &&
        editorConfirmationMatches(
            notificationConfirmationIdentity,
            notificationEditorRevision,
            notificationDraftRevision,
        )
    ) {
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
fun HomeDrawerContentWithLogoutConfirmation(
    member: Member?,
    sharedProfile: SharedProfile?,
    currentDestination: HomeDestination,
    installedVersion: String,
    isDevelopBuild: Boolean,
    onNavigate: (HomeDestination) -> Unit,
    onCloseDrawer: () -> Unit,
    onSignOut: () -> Unit,
) {
    var showLogoutConfirmationDialog by rememberSaveable { mutableStateOf(false) }
    var logoutConfirmationRequestCount by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(logoutConfirmationRequestCount) {
        if (logoutConfirmationRequestCount == 0) {
            return@LaunchedEffect
        }
        delay(HomeLogoutConfirmationDelayMillis)
        showLogoutConfirmationDialog = true
    }

    fun dismissLogoutConfirmation() {
        showLogoutConfirmationDialog = false
    }

    HomeDrawerContent(
        member = member,
        sharedProfile = sharedProfile,
        currentDestination = currentDestination,
        installedVersion = installedVersion,
        isDevelopBuild = isDevelopBuild,
        onNavigate = onNavigate,
        onCloseDrawer = onCloseDrawer,
        onSignOut = {
            onCloseDrawer()
            showLogoutConfirmationDialog = false
            logoutConfirmationRequestCount += 1
        },
    )

    if (showLogoutConfirmationDialog) {
        HomeLogoutConfirmationDialog(
            onConfirmSignOut = {
                showLogoutConfirmationDialog = false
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
        onDismissRequest = onDismiss,
    )
}
