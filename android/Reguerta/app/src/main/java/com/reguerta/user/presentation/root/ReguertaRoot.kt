package com.reguerta.user.presentation.root

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.firestore.FirebaseFirestore
import com.reguerta.user.BuildConfig
import com.reguerta.user.R
import com.reguerta.user.data.startup.FirestoreStartupVersionPolicyRepository
import com.reguerta.user.domain.access.SessionRefreshTrigger
import com.reguerta.user.domain.startup.ResolveStartupVersionGateUseCase
import com.reguerta.user.domain.startup.StartupPlatform
import com.reguerta.user.presentation.auth.AuthShellAction
import com.reguerta.user.presentation.auth.AuthShellRoute
import com.reguerta.user.presentation.auth.AuthShellState
import com.reguerta.user.presentation.auth.LoginRoute
import com.reguerta.user.presentation.auth.RecoverPasswordRoute
import com.reguerta.user.presentation.auth.RegisterRoute
import com.reguerta.user.presentation.auth.WelcomeRoute
import com.reguerta.user.presentation.auth.reduceAuthShell
import com.reguerta.user.presentation.home.HomeRoute
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.theme.AppAppearance
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import kotlin.time.Duration.Companion.milliseconds

private val StartupPolicyFetchTimeout = 2_500.milliseconds

@Composable
@SuppressLint("LocalContextGetResourceValueCall")
fun ReguertaRoot(
    viewModel: SessionViewModel,
    rootStateViewModel: ReguertaRootActivityStateViewModel,
    modifier: Modifier = Modifier,
    appAppearance: AppAppearance = AppAppearance.SYSTEM,
    onAppAppearanceChanged: (AppAppearance) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val spacing = ReguertaThemeTokens.spacing
    val installedVersion = remember { BuildConfig.VERSION_NAME }
    val startupVersionGateResolver = remember {
        ResolveStartupVersionGateUseCase(
            repository = FirestoreStartupVersionPolicyRepository(firestore = FirebaseFirestore.getInstance()),
        )
    }

    var shellState by rootStateViewModel.shellState
    var splashAnimationFinished by rootStateViewModel.splashAnimationFinished
    var startupGateState by rootStateViewModel.startupGateState
    var startupGateRetryGeneration by rootStateViewModel.startupGateRetryGeneration
    var sessionStartupRefreshRequested by rootStateViewModel.sessionStartupRefreshRequested
    var pendingShiftNotificationPush by rootStateViewModel.pendingShiftNotificationPush
    val isAuthenticatedSession = (
        state.mode is SessionMode.Authorized || state.mode is SessionMode.Unauthorized
    )

    LaunchedEffect(startupVersionGateResolver, startupGateRetryGeneration) {
        if (startupGateState != StartupGateUiState.Checking) {
            return@LaunchedEffect
        }
        startupGateState = resolveStartupGateUiState(timeout = StartupPolicyFetchTimeout) {
            startupVersionGateResolver(
                platform = StartupPlatform.ANDROID,
                installedVersion = installedVersion,
            )
        }
    }

    LaunchedEffect(viewModel) {
        if (!sessionStartupRefreshRequested) {
            sessionStartupRefreshRequested = true
            viewModel.refreshSession(SessionRefreshTrigger.STARTUP)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is SessionUiEvent.ShowMessage -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
                SessionUiEvent.OpenPushNotificationSettings -> openNotificationSettings(context)
            }
        }
    }

    LaunchedEffect(state.mode) {
        if (isAuthenticatedSession && shellState.currentRoute != AuthShellRoute.SPLASH) {
            when (shellState.currentRoute) {
                AuthShellRoute.LOGIN -> viewModel.invalidateLoginForm()
                AuthShellRoute.RECOVER_PASSWORD -> viewModel.clearRecoverForm()
                else -> Unit
            }
            shellState = reduceAuthShell(
                state = shellState,
                action = AuthShellAction.SessionAuthenticated,
            )
        } else if (state.mode is SessionMode.SignedOut && shellState.currentRoute == AuthShellRoute.HOME) {
            shellState = reduceAuthShell(
                state = shellState,
                action = AuthShellAction.SignedOut,
            )
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.refreshSession(SessionRefreshTrigger.FOREGROUND)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(
        shellState.currentRoute,
        splashAnimationFinished,
        startupGateState,
        isAuthenticatedSession,
    ) {
        if (shellState.currentRoute != AuthShellRoute.SPLASH) {
            return@LaunchedEffect
        }
        if (!splashAnimationFinished) {
            return@LaunchedEffect
        }
        if (!startupGateState.allowsContinuation) {
            return@LaunchedEffect
        }

        shellState = reduceAuthShell(
            state = shellState,
            action = AuthShellAction.SplashCompleted(isAuthenticated = isAuthenticatedSession),
        )
    }

    val clearRouteForm: (AuthShellRoute) -> Unit = { route ->
        when (route) {
            AuthShellRoute.LOGIN -> viewModel.clearLoginForm()
            AuthShellRoute.REGISTER -> viewModel.clearRegisterForm()
            AuthShellRoute.RECOVER_PASSWORD -> viewModel.clearRecoverForm()
            AuthShellRoute.SPLASH,
            AuthShellRoute.WELCOME,
            AuthShellRoute.HOME,
                -> Unit
        }
    }
    val routeToReauthentication = {
        viewModel.dismissSessionExpiredDialog()
        viewModel.clearLoginForm()
        shellState = reduceAuthShell(
            state = shellState,
            action = AuthShellAction.Reauthenticate,
        )
    }
    val signOutAndRoute = {
        viewModel.signOut()
        shellState = reduceAuthShell(
            state = shellState,
            action = AuthShellAction.SignedOut,
        )
    }

    BackHandler(enabled = shellState.canGoBack) {
        clearRouteForm(shellState.currentRoute)
        shellState = reduceAuthShell(state = shellState, action = AuthShellAction.Back)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        if (shellState.currentRoute == AuthShellRoute.HOME) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
            ) {
                HomeRoute(
                    modifier = Modifier.fillMaxSize(),
                    mode = state.mode,
                    sessionEpoch = state.sessionEpoch,
                    appAppearance = appAppearance,
                    myOrderFreshnessState = state.myOrderFreshnessState,
                    myOrderFreshnessGeneration = state.myOrderFreshnessGeneration,
                    myOrderFreshnessReceiptIsCurrent = state.myOrderFreshnessConsumerReceipt
                        ?.let(state::matchesCriticalDataRefreshConsumerReceipt) == true,
                    draft = state.memberDraft,
                    latestNews = state.latestNews,
                    newsFeed = state.newsFeed,
                    newsDraft = state.newsDraft,
                    newsEditorRevision = state.newsEditorRevision,
                    newsDraftRevision = state.newsDraftRevision,
                    pendingNewsDeletionId = state.pendingNewsDeletionId,
                    newsDeletionRequestRevision = state.newsDeletionRequestRevision,
                    newsDeletionEditorRevision = state.newsDeletionEditorRevision,
                    notificationFeedItems = state.notificationFeedItems,
                    notificationShiftDetail = state.notificationShiftDetail,
                    loadingNotificationDetailEventId = state.loadingNotificationDetailEventId,
                    notificationDetailFailureToken = state.notificationDetailFailureToken,
                    hasUnreadNotifications = state.hasUnreadNotifications,
                    notificationDraft = state.notificationDraft,
                    notificationEditorRevision = state.notificationEditorRevision,
                    notificationDraftRevision = state.notificationDraftRevision,
                    productsFeed = state.productsFeed,
                    myOrderProductsFeed = state.myOrderProductsFeed,
                    myOrderSeasonalCommitmentsFeed = state.myOrderSeasonalCommitmentsFeed,
                    productDraft = state.productDraft,
                    productEditorRevision = state.productEditorRevision,
                    sharedProfiles = state.sharedProfiles,
                    sharedProfileDraft = state.sharedProfileDraft,
                    shiftsFeed = state.shiftsFeed,
                    deliveryCalendarOverrides = state.deliveryCalendarOverrides,
                    defaultDeliveryDayOfWeek = state.defaultDeliveryDayOfWeek,
                    shiftSwapRequests = state.shiftSwapRequests.filterNot { request ->
                        request.id in state.acknowledgedShiftSwapRequestIds
                    },
                    dismissedShiftSwapRequestIds = state.dismissedShiftSwapRequestIds,
                    pendingShiftSwapAvailabilityChecks = state.pendingShiftSwapAvailabilityChecks,
                    ineligibleShiftSwapTargets = state.ineligibleShiftSwapTargets,
                    closedShiftSwapRequestIds = state.closedShiftSwapRequestIds,
                    pendingShiftSwapApplicationChecks = state.pendingShiftSwapApplicationChecks,
                    acknowledgedShiftSwapCreates = state.acknowledgedShiftSwapCreates,
                    shiftSwapSubmissions = state.shiftSwapSubmissions,
                    shiftSwapDraft = state.shiftSwapDraft,
                    shiftSwapCreateRejection = state.shiftSwapCreateRejection,
                    bylawsQueryInput = state.bylawsQueryInput,
                    bylawsAssistantCapability = state.bylawsAssistantCapability,
                    bylawsAnswerResult = state.bylawsAnswerResult,
                    bylawsAnswerNotice = state.bylawsAnswerNotice,
                    nextDeliveryShift = state.nextDeliveryShift,
                    nextMarketShift = state.nextMarketShift,
                    editingProductId = state.editingProductId,
                    editingNewsId = state.editingNewsId,
                    isLoadingNews = state.isLoadingNews,
                    newsReadRevision = state.newsReadRevision,
                    isSavingNews = state.isSavingNews,
                    isDeletingNews = state.isDeletingNews,
                    isUploadingNewsImage = state.isUploadingNewsImage,
                    notificationInboxLoadState = state.notificationInboxLoadState,
                    isSendingNotification = state.isSendingNotification,
                    showPushNotificationPermissionDialog = state.showPushNotificationPermissionDialog,
                    pendingShiftNotificationPush = pendingShiftNotificationPush,
                    productCatalogLoadState = state.productCatalogLoadState,
                    isLoadingMyOrderProducts = state.isLoadingMyOrderProducts,
                    isSavingProduct = state.isSavingProduct,
                    isUploadingProductImage = state.isUploadingProductImage,
                    isUpdatingProducerCatalogVisibility = state.isUpdatingProducerCatalogVisibility,
                    isLoadingSharedProfiles = state.isLoadingSharedProfiles,
                    isSavingSharedProfile = state.isSavingSharedProfile,
                    isUploadingSharedProfileImage = state.isUploadingSharedProfileImage,
                    isDeletingSharedProfile = state.isDeletingSharedProfile,
                    isLoadingShifts = state.isLoadingShifts,
                    hasShiftsLoadFailure = state.hasShiftsLoadFailure,
                    shiftSwapReadbackFailure = state.shiftSwapReadbackFailure,
                    isLoadingDeliveryCalendar = state.isLoadingDeliveryCalendar,
                    deliveryCalendarReadRevision = state.deliveryCalendarReadRevision,
                    isSavingDeliveryCalendar = state.isSavingDeliveryCalendar,
                    isSubmittingShiftPlanningRequest = state.isSubmittingShiftPlanningRequest,
                    activeShiftPlanningPreviewRequestId = state.activeShiftPlanningPreviewRequestId,
                    shiftPlanningObservation = state.shiftPlanningObservation,
                    shiftPlanningCandidate = state.shiftPlanningCandidate,
                    isLoadingShiftPlanningCandidate = state.isLoadingShiftPlanningCandidate,
                    isRefreshingShiftsAfterActivation = state.isRefreshingShiftsAfterActivation,
                    updatedShiftBoardActivationRequestId = state.updatedShiftBoardActivationRequestId,
                    isSavingShiftSwapRequest = state.isSavingShiftSwapRequest,
                    isUpdatingShiftSwapRequest = state.isUpdatingShiftSwapRequest,
                    cancellingShiftSwapRequestId = state.cancellingShiftSwapRequestId,
                    confirmingShiftSwapApplication = state.confirmingShiftSwapApplication,
                    sendingShiftSwapResponse = state.sendingShiftSwapResponse,
                    isAskingBylaws = state.isAskingBylaws,
                    nowOverrideMillis = state.nowOverrideMillis,
                    onAppAppearanceChanged = onAppAppearanceChanged,
                    onDraftChanged = viewModel::onMemberDraftChanged,
                    onNewsDraftChanged = viewModel::onNewsDraftChanged,
                    onNotificationDraftChanged = viewModel::onNotificationDraftChanged,
                    onProductDraftChanged = viewModel::onProductDraftChanged,
                    onSharedProfileDraftChanged = viewModel::onSharedProfileDraftChanged,
                    onShiftSwapDraftChanged = viewModel::onShiftSwapDraftChanged,
                    onBylawsQueryChanged = viewModel::onBylawsQueryChanged,
                    onToggleAdmin = viewModel::toggleAdmin,
                    onToggleActive = viewModel::toggleActive,
                    onCreateMember = viewModel::createAuthorizedMember,
                    onSaveMemberDraft = viewModel::saveMemberDraft,
                    onStartCreatingNews = viewModel::startCreatingNews,
                    onStartCreatingNotification = viewModel::startCreatingNotification,
                    onPrepareNotificationsRoute = viewModel::prepareNotificationsRoute,
                    onRetryNotificationsRoute = viewModel::retryNotificationsRoute,
                    onConsumeShiftNotificationPush = rootStateViewModel::consumeShiftNotificationPush,
                    onToggleNotificationDetail = { eventId ->
                        val reference = com.reguerta.user.domain.notifications.ShiftNotificationPushReference.validated(
                            eventId, "shift_updated", "users",
                        )
                        if (reference?.isCoverage == true) rootStateViewModel.acceptShiftNotificationPush(reference)
                        else viewModel.toggleNotificationDetail(eventId)
                    },
                    onDismissNotificationDetailFailure = viewModel::dismissNotificationDetailFailure,
                    onPrepareBylawsRoute = viewModel::prepareBylawsRoute,
                    onCancelBylawsConsultation = viewModel::cancelBylawsConsultation,
                    onMarkVisibleNotificationsReadOnExit = viewModel::markVisibleNotificationsReadOnExit,
                    onDismissPushNotificationPermissionDialog = viewModel::dismissPushNotificationPermissionDialog,
                    onOpenPushNotificationSettings = viewModel::openPushNotificationSettings,
                    onStartCreatingProduct = viewModel::startCreatingProduct,
                    onStartEditingNews = viewModel::startEditingNews,
                    onStartEditingProduct = viewModel::startEditingProduct,
                    onUploadProductImageFromUri = viewModel::uploadProductImageFromUri,
                    onClearProductImage = viewModel::clearProductImage,
                    onUploadNewsImageFromUri = viewModel::uploadNewsImageFromUri,
                    onClearNewsImage = viewModel::clearNewsImage,
                    onUploadSharedProfileImageFromUri = viewModel::uploadSharedProfileImageFromUri,
                    onClearSharedProfileImage = viewModel::clearSharedProfileImage,
                    onSaveNews = viewModel::saveNews,
                    onSetNewsActive = viewModel::setNewsActive,
                    onSaveProduct = viewModel::saveProduct,
                    onSetProducerCatalogVisibility = viewModel::setOwnProducerCatalogVisibility,
                    onSendNotification = viewModel::sendNotification,
                    onRequestDeleteNews = viewModel::requestNewsDeletion,
                    onClearNewsDeletionRequest = viewModel::clearNewsDeletionRequest,
                    onDeleteNews = viewModel::deleteNews,
                    onArchiveProduct = viewModel::archiveProduct,
                    onRefreshNewsForList = viewModel::refreshNewsForList,
                    onRefreshProducts = viewModel::refreshProducts,
                    onRefreshMyOrderProducts = viewModel::refreshMyOrderProducts,
                    onRefreshSharedProfiles = viewModel::refreshSharedProfiles,
                    onRefreshMembersForList = viewModel::refreshMembersForList,
                    onRefreshShifts = viewModel::refreshShifts,
                    onRefreshDeliveryCalendar = viewModel::refreshDeliveryCalendar,
                    onClearNewsEditor = viewModel::clearNewsEditor,
                    onClearNotificationEditor = viewModel::clearNotificationEditor,
                    onClearNewsEditorIfCurrent = viewModel::clearNewsEditorIfCurrent,
                    onClearNotificationEditorIfCurrent = viewModel::clearNotificationEditorIfCurrent,
                    onClearProductEditor = viewModel::clearProductEditor,
                    onStartCreatingShiftSwap = viewModel::startCreatingShiftSwap,
                    onClearShiftSwapDraft = viewModel::clearShiftSwapDraft,
                    onDismissShiftSwapCreateRejection = viewModel::dismissShiftSwapCreateRejection,
                    onSaveShiftSwapRequest = viewModel::saveShiftSwapRequest,
                    onCheckShiftSwapSubmission = viewModel::checkShiftSwapSubmission,
                    onAcceptShiftSwapRequest = viewModel::acceptShiftSwapRequest,
                    onRejectShiftSwapRequest = viewModel::rejectShiftSwapRequest,
                    onCancelShiftSwapRequest = viewModel::cancelShiftSwapRequest,
                    onConfirmShiftSwapRequest = viewModel::confirmShiftSwapRequest,
                    onAskBylawsQuestion = viewModel::askBylawsQuestion,
                    onPrepareBylawsModel = viewModel::prepareBylawsModel,
                    onClearBylawsResult = viewModel::clearBylawsResult,
                    onDismissBylawsAnswerNotice = viewModel::dismissBylawsAnswerNotice,
                    onDismissShiftSwapActivity = viewModel::dismissShiftSwapActivity,
                    onSaveSharedProfile = viewModel::saveSharedProfile,
                    onDeleteSharedProfile = viewModel::deleteSharedProfile,
                    onSaveDeliveryCalendarOverride = viewModel::saveDeliveryCalendarOverride,
                    onSubmitShiftPlanningRequest = viewModel::submitShiftPlanningRequest,
                    onStageShiftPlanningPreview = viewModel::stageLatestShiftPlanningPreview,
                    onRetryMyOrderFreshness = viewModel::refreshMyOrderFreshness,
                    onValidateMyOrderFreshnessReceipt = viewModel::isMyOrderFreshnessReceiptCurrent,
                    onOpenProducts = viewModel::refreshProducts,
                    onRefreshShiftBoard = viewModel::refreshShiftBoard,
                    coverageModel = viewModel.coverageRoute,
                    onLoadEcoBasketPrice = viewModel::loadEcoBasketPrice,
                    onLoadEcoBasketPricingWeeks = viewModel::loadEcoBasketPricingWeeks,
                    onScheduleEcoBasketPrice = viewModel::scheduleEcoBasketPrice,
                    coverageSession = viewModel.currentCoverageSession(),
                    onImpersonateMember = viewModel::impersonateMember,
                    onClearImpersonation = viewModel::clearImpersonation,
                    onSetNowOverrideMillis = viewModel::setNowOverrideMillis,
                    onShiftNowByDays = viewModel::shiftNowByDays,
                    isDevelopImpersonationEnabled = viewModel.isDevelopImpersonationEnabled,
                    onSignOut = signOutAndRoute,
                    installedVersion = installedVersion,
                )

                if (state.showUnauthorizedDialog) {
                    ReguertaDialog(
                        type = ReguertaDialogType.INFO,
                        title = stringResource(R.string.unauthorized_dialog_title),
                        message = stringResource(R.string.unauthorized_dialog_message),
                        primaryAction = ReguertaDialogAction(
                            label = stringResource(R.string.unauthorized_dialog_action),
                            onClick = signOutAndRoute,
                        ),
                        dismissible = false,
                    ) {}
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.lg),
            ) {
                when (shellState.currentRoute) {
                    AuthShellRoute.SPLASH -> SplashRoute(
                        animationFinished = splashAnimationFinished,
                        onAnimationFinished = {
                            splashAnimationFinished = true
                        },
                    )

                    AuthShellRoute.WELCOME -> WelcomeRoute(
                        onContinue = {
                            viewModel.clearLoginForm()
                            shellState = reduceAuthShell(
                                state = shellState,
                                action = AuthShellAction.ContinueFromWelcome,
                            )
                        },
                        onOpenRegister = {
                            viewModel.clearRegisterForm()
                            shellState = reduceAuthShell(
                                state = shellState,
                                action = AuthShellAction.OpenRegisterFromWelcome,
                            )
                        },
                    )

                    AuthShellRoute.LOGIN -> LoginRoute(
                        state = state,
                        onSignIn = viewModel::signIn,
                        onDismissLoginVerificationNotice = viewModel::dismissLoginVerificationNotice,
                        onDismissLoginFailureNotice = viewModel::dismissLoginFailureNotice,
                        onBack = {
                            clearRouteForm(AuthShellRoute.LOGIN)
                            shellState = reduceAuthShell(
                                state = shellState,
                                action = AuthShellAction.Back,
                            )
                        },
                        onOpenRecover = {
                            viewModel.invalidateLoginForm()
                            viewModel.clearRecoverForm()
                            shellState = reduceAuthShell(
                                state = shellState,
                                action = AuthShellAction.OpenRecoverFromLogin,
                            )
                        },
                        onEmailChanged = viewModel::onEmailChanged,
                        onPasswordEdited = viewModel::onPasswordEdited,
                    )

                    AuthShellRoute.REGISTER -> RegisterRoute(
                        state = state,
                        onSignUp = viewModel::signUp,
                        onDismissRegisterSuccessDialog = viewModel::dismissRegisterSuccessDialog,
                        onEmailChanged = viewModel::onRegisterEmailChanged,
                        onPasswordEdited = viewModel::onRegisterPasswordEdited,
                        onRepeatPasswordEdited = viewModel::onRegisterRepeatPasswordEdited,
                        onBack = {
                            clearRouteForm(AuthShellRoute.REGISTER)
                            shellState = reduceAuthShell(
                                state = shellState,
                                action = AuthShellAction.Back,
                            )
                        },
                    )

                    AuthShellRoute.RECOVER_PASSWORD -> RecoverPasswordRoute(
                        state = state,
                        onEmailChanged = viewModel::onRecoverEmailChanged,
                        onSendReset = viewModel::sendPasswordReset,
                        onDismissNetworkFailure = viewModel::dismissRecoverNetworkFailureDialog,
                        onResetEmailDialogAccepted = {
                            viewModel.dismissRecoverSuccessDialog()
                            clearRouteForm(AuthShellRoute.RECOVER_PASSWORD)
                            shellState = AuthShellState(backStack = listOf(AuthShellRoute.WELCOME))
                        },
                        onBack = {
                            clearRouteForm(AuthShellRoute.RECOVER_PASSWORD)
                            shellState = reduceAuthShell(
                                state = shellState,
                                action = AuthShellAction.Back,
                            )
                        },
                    )

                    AuthShellRoute.HOME -> Unit
                }

                if (shellState.currentRoute == AuthShellRoute.SPLASH) {
                    StartupVersionGateDialog(
                        state = startupGateState,
                        onUpdateNow = { storeUrl ->
                            openStoreUrl(context = context, storeUrl = storeUrl)
                        },
                        onDismissOptional = {
                            startupGateState = StartupGateUiState.Ready
                        },
                        onRetry = {
                            rootStateViewModel.retryStartupGate()
                        },
                        onContinue = {
                            startupGateState = StartupGateUiState.Ready
                        },
                    )
                }

                if (state.showSessionExpiredDialog) {
                    ReguertaDialog(
                        type = ReguertaDialogType.ERROR,
                        title = stringResource(R.string.session_expired_dialog_title),
                        message = stringResource(R.string.session_expired_dialog_message),
                        primaryAction = ReguertaDialogAction(
                            label = stringResource(R.string.session_expired_dialog_action),
                            onClick = routeToReauthentication,
                        ),
                        onDismissRequest = routeToReauthentication,
                    )
                }
            }
        }
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
