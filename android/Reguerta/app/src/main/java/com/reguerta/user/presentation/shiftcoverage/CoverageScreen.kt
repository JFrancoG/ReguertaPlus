package com.reguerta.user.presentation.shiftcoverage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reguerta.user.R
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageCommand.Action
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageFailure
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSnapshot
import com.reguerta.user.domain.shiftcoverage.ShiftCoverageSession
import com.reguerta.user.ui.components.ReguertaFeedbackCard
import com.reguerta.user.ui.components.ReguertaScreenHeader
import com.reguerta.user.ui.components.ReguertaScreenTitle
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun CoverageScreen(
    model: CoverageRouteViewModel,
    rehearsalNote: String? = null,
    expectedSession: ShiftCoverageSession? = null,
    showsOwnHeader: Boolean = true,
    onExit: (() -> Unit)? = null,
    onReturnToRehearsalSignIn: (() -> Unit)? = null,
) {
    val currentState by model.coverage.state.collectAsStateWithLifecycle()
    val state = if (!model.isRehearsal && currentState.session != expectedSession) currentState.copy(
        snapshot = null, administration = null, pendingCommand = null, pendingAdministration = null,
        administrationRecovery = null,
        overviewNotificationOpenFailed = false, detailRefresh = null, detailAccessWithdrawn = false,
        isLoadingEmptyOverview = false,
    ) else currentState
    val rehearsal = model as? CoverageRehearsalViewModel
    val caseId = model.selectedCaseId
    val showsOverview = caseId == null && !state.isAdministration
    val overviewActionsEnabled = !state.isBusy && !state.hasPendingMutation && !state.overviewNotificationOpenFailed
    val showsOverviewLoadFailure = showsOverview && state.canRetryOverviewRead &&
        (model.isRehearsal || model.isAvailableFor(expectedSession))
    val administrationRecovery = state.availableAdministrationRecovery.takeIf {
        caseId == null && (model.isRehearsal || model.isAvailableFor(expectedSession))
    }
    val backToRehearsalSignIn = onReturnToRehearsalSignIn.takeIf {
        showsOverview && rehearsal != null && state.session != null
    }
    val onBackWithinCoverage: (() -> Unit)? = when {
        state.detailAccessWithdrawn && !showsOwnHeader -> onExit
        showsOverview -> backToRehearsalSignIn
        else -> model::showOverview
    }
    val overviewListState = rememberLazyListState()
    val noticeScope = rememberCoroutineScope()
    val listState = if (showsOverview) overviewListState else key(caseId, state.isAdministration) {
        rememberLazyListState()
    }
    var tick by remember { mutableLongStateOf(0L) }
    DisposableEffect(model) {
        onDispose {
            model.coverage.dismissOverviewNotificationFailure()
            model.coverage.dismissDetailRefreshFailure()
        }
    }
    LaunchedEffect(state.session) { model.discardDraftsAfterSessionChange() }
    LaunchedEffect(model.readyPushEventId) { model.openPendingPush() }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    BackHandler(enabled = onBackWithinCoverage != null && model.draft == null && model.administrationDraft == null) {
        onBackWithinCoverage?.invoke()
    }
    val selected = state.snapshot?.cases?.firstOrNull { it.caseId == caseId }
    val detailActionsEnabled = !state.isBusy && state.detailRefresh == null
    val actions = remember(state, selected, tick) { selected?.let { model.coverage.displayedActions(it) }.orEmpty() }
    val now = remember(state, tick) { model.coverage.nowMillis }
    val cardColors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        disabledContainerColor = MaterialTheme.colorScheme.surface,
        disabledContentColor = MaterialTheme.colorScheme.onSurface,
    )
    Scaffold(topBar = {
        if (showsOwnHeader) {
            val onBack = onBackWithinCoverage ?: onExit
            val headerModifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .padding(horizontal = 16.dp)
            val title = stringResource(coverageTitleLabel(state.isAdministration))
            if (onBack == null) {
                ReguertaScreenTitle(title, headerModifier)
            } else {
                ReguertaScreenHeader(
                    title = title,
                    navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                    navigationContentDescription = stringResource(
                        if (backToRehearsalSignIn == null) R.string.common_action_back else R.string.coverage_back_to_rehearsal_sign_in,
                    ),
                    onNavigationClick = onBack,
                    modifier = headerModifier,
                    trailingContent = {
                        if (rehearsal == null || state.session != null) {
                            CoverageRefreshButton(model, enabled = !state.isBusy && !state.detailAccessWithdrawn)
                        }
                    },
                )
            }
        }
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.detailAccessWithdrawn) {
                item {
                    CoverageEmptyMessage(
                        message = stringResource(R.string.coverage_detail_access_withdrawn),
                        cardColors = cardColors,
                        modifier = Modifier.testTag("coverage.accessWithdrawn")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            state.failure?.takeUnless {
                state.detailAccessWithdrawn || showsOverviewLoadFailure || administrationRecovery != null ||
                    state.acceptanceRejectedBySession ||
                    (state.hasPendingMutation && (it == ShiftCoverageFailure.Unavailable || it == ShiftCoverageFailure.InvalidResponse))
            }?.let { failure ->
                item {
                    Text(
                        text = stringResource(coverageFailureLabel(failure)),
                        modifier = Modifier.testTag("coverage.failure").semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (model.isRehearsal && showsOverview) {
                item {
                    Text(stringResource(R.string.coverage_rehearsal), style = MaterialTheme.typography.titleMedium)
                    Text(rehearsalNote ?: stringResource(R.string.coverage_local_note))
                }
            }
            if (state.acceptanceRejectedBySession) {
                item {
                    ReguertaFeedbackCard(
                        title = stringResource(R.string.coverage_acceptance_rejected_title),
                        message = stringResource(R.string.coverage_acceptance_rejected_sign_in),
                        modifier = Modifier.testTag("coverage.failure"),
                    )
                }
            }
            if (showsOverviewLoadFailure) {
                item {
                    CoverageOverviewLoadFailure { model.retryOverviewRead(state.session) }
                }
            }
            if (administrationRecovery != null) {
                item {
                    val title = when (administrationRecovery) {
                        CoverageAdministrationRecovery.ReadFailed -> R.string.coverage_admin_load_failed
                        CoverageAdministrationRecovery.MemberDetailsChanged -> R.string.coverage_admin_member_details_changed
                        CoverageAdministrationRecovery.DeliveryProposalChanged -> R.string.coverage_admin_delivery_proposal_changed
                        CoverageAdministrationRecovery.SpacingAuthorizationReadFailed -> R.string.coverage_admin_spacing_authorized
                    }
                    val readFailed = administrationRecovery == CoverageAdministrationRecovery.ReadFailed
                    ReguertaFeedbackCard(
                        title = stringResource(title),
                        message = if (administrationRecovery == CoverageAdministrationRecovery.SpacingAuthorizationReadFailed) {
                            stringResource(R.string.coverage_admin_list_refresh_failed)
                        } else null,
                        modifier = Modifier.testTag("coverage.failure"),
                        actionsSpacing = ReguertaThemeTokens.spacing.xxl,
                    ) {
                        CoverageRetryButton(
                            modifier = Modifier.align(Alignment.CenterHorizontally).testTag(
                                if (readFailed) "coverage.retryAdministration" else "coverage.refreshAdministration",
                            ),
                            label = stringResource(if (readFailed) R.string.coverage_retry else R.string.coverage_refresh),
                            onRetry = { model.reloadAdministration(state.session, administrationRecovery) },
                        )
                    }
                }
            }
            if (!model.isRehearsal && expectedSession == null) {
                item { Text(stringResource(R.string.coverage_personal_session_required)) }
            }
            if (state.session == null && rehearsal != null) {
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        CoverageLogin(rehearsal)
                    }
                }
            } else {
                if (showsOverview && state.isLoadingEmptyOverview) {
                    item { CoverageOverviewLoadingCard(cardColors) }
                } else if (state.isBusy) {
                    item { CircularProgressIndicator() }
                } else if (state.hasPendingMutation) {
                    item { CoverageUnconfirmedSubmission(state.isAdministration, model::retryPending) }
                }
                if (state.isAdministration) {
                    state.administration?.let { coverageAdministration(it, model, !state.isBusy && !state.hasPendingMutation) }
                } else if (showsOverview) {
                    if (state.snapshot != null && !state.hasPendingMutation) item {
                        CoverageActionButton(
                            label = stringResource(R.string.coverage_action_open),
                            onClick = { model.present(Action.open) },
                            enabled = model.canOpen,
                            modifier = Modifier.testTag("coverage.open"),
                        )
                    }
                    if (state.snapshot?.isAdmin == true) item {
                        CoverageActionButton(
                            label = stringResource(R.string.coverage_admin_title),
                            onClick = model::openAdministration,
                            variant = ReguertaButtonVariant.SECONDARY,
                            enabled = overviewActionsEnabled,
                            modifier = Modifier.testTag("coverage.administration"),
                        )
                    }
                    state.snapshot?.let { snapshot ->
                        item { CoverageSectionHeading(stringResource(R.string.coverage_cases)) }
                        if (snapshot.cases.isEmpty()) item {
                            CoverageEmptyMessage(stringResource(R.string.coverage_empty), cardColors)
                        }
                        items(snapshot.cases, key = { "case.${it.caseId}" }) { item ->
                            Card(
                                onClick = {
                                    val latest = model.coverage.state.value
                                    if (!latest.isBusy && !latest.overviewNotificationOpenFailed) {
                                        model.selectedCaseId = item.caseId
                                    }
                                },
                                enabled = overviewActionsEnabled,
                                modifier = Modifier.fillMaxWidth().testTag("coverage.case.${item.caseId}"),
                                colors = cardColors,
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CoverageCaseHeading(item, isDetail = false, nowMillis = now)
                                    Text(stringResource(R.string.coverage_absent, model.coverage.memberName(item.absentUserId)))
                                }
                            }
                        }
                        item { CoverageSectionHeading(stringResource(R.string.coverage_notifications)) }
                        if (snapshot.notifications.isEmpty()) item {
                            CoverageEmptyMessage(stringResource(R.string.coverage_no_notifications), cardColors)
                        }
                        items(snapshot.notifications, key = { "notice.${it.eventId}" }) { notification ->
                            val title = if (notification.offerExpiresAtMillis?.let { it > now } == true) {
                                R.string.coverage_notification_view_offer
                            } else {
                                R.string.coverage_notification_title
                            }
                            Card(
                                onClick = { noticeScope.launch { model.openOverviewNotification(notification.eventId) } },
                                enabled = overviewActionsEnabled,
                                modifier = Modifier.fillMaxWidth().testTag("coverage.notification.${notification.eventId}"),
                                shape = RoundedCornerShape(ReguertaThemeTokens.radius.md),
                                colors = cardColors,
                            ) {
                                val spacing = ReguertaThemeTokens.spacing
                                Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                    Text(stringResource(title), style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = coverageDate(notification.sentAtMillis),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item { CoverageAccounting(snapshot, cardColors) }
                    }
                } else if (selected != null) {
                    val isAdmin = state.snapshot.isAdmin
                    val showsAdminOffer = isAdmin && selected.status == ShiftCoverageSnapshot.Status.offered
                    val showsRecipientOffer = !isAdmin && selected.status == ShiftCoverageSnapshot.Status.offered &&
                        selected.offer?.userId == state.snapshot.memberId
                    val matchesRecipientActionWidth = showsRecipientOffer &&
                        Action.accept in actions && Action.decline in actions
                    val isAdminOpen = isAdmin && selected.status == ShiftCoverageSnapshot.Status.open
                    val showsAdminReserve = isAdminOpen && selected.selectionPhase == ShiftCoverageSnapshot.Phase.reserve
                    val showsAdminVolunteers = isAdminOpen && selected.selectionPhase == ShiftCoverageSnapshot.Phase.volunteers
                    val showsAdminVerifiedDraw = isAdminOpen && selected.selectionPhase == ShiftCoverageSnapshot.Phase.draw
                    val showsAdminDraw = showsAdminVerifiedDraw ||
                        (isAdminOpen && selected.selectionPhase == ShiftCoverageSnapshot.Phase.drawRequired)
                    val showsAdminResolution = isAdminOpen && selected.selectionPhase == ShiftCoverageSnapshot.Phase.adminRequired
                    val usesWideSelectionActions = showsAdminVolunteers || showsAdminDraw || showsAdminResolution
                    val usesAdminSelectionLayout = showsAdminOffer || showsAdminReserve || usesWideSelectionActions
                    val matchesSelectionActionWidth = actions.size > 1 && usesWideSelectionActions
                    val fillsOwnerCancellation = !isAdmin && selected.openedByMe &&
                        selected.status == ShiftCoverageSnapshot.Status.open && actions.singleOrNull() == Action.cancel
                    val continuingSelectionHelp = when {
                        showsAdminVerifiedDraw -> R.string.coverage_offer_next_draw_help
                        showsAdminVolunteers && selected.phaseClosesAtMillis != null -> R.string.coverage_offer_next_volunteer_timed_help
                        showsAdminVolunteers -> R.string.coverage_offer_next_volunteer_fifo_help
                        else -> null
                    }
                    val pairedPrimaryAction = when {
                        showsAdminOffer && Action.expire in actions -> Action.expire
                        showsAdminReserve && Action.offerNext in actions -> Action.offerNext
                        else -> null
                    }.takeIf { Action.cancel in actions }
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = cardColors) {
                            CoverageDetail(
                                item = selected,
                                model = model,
                                drawAvailable = state.snapshot.policy.drawAvailable,
                                canReveal = Action.revealDraw in actions,
                                isAdmin = isAdmin,
                                usesAdminSelectionLayout = usesAdminSelectionLayout,
                                showsRecipientOffer = showsRecipientOffer,
                                nowMillis = now,
                                modifier = Modifier.padding(ReguertaThemeTokens.spacing.lg),
                            )
                        }
                    }
                    val primaryAction = actions.firstOrNull { action ->
                        action != Action.decline && action != Action.withdrawVolunteer && !action.isDestructiveCoverageAction()
                    }
                    items(actions, key = { "action.${it.name}" }) { action ->
                        val actionHelp = when {
                            action == Action.offerNext -> continuingSelectionHelp
                            action == Action.offerAdmin && showsAdminResolution -> R.string.coverage_offer_admin_help
                            action == Action.resumeAdmin -> R.string.coverage_resume_admin_help
                            else -> null
                        }
                        if (actionHelp != null) {
                            val spacing = ReguertaThemeTokens.spacing
                            Text(
                                text = stringResource(actionHelp),
                                modifier = Modifier.fillMaxWidth()
                                    .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.sm),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        val matchedActionWidth = when {
                            matchesSelectionActionWidth -> 224.dp
                            pairedPrimaryAction != null && (action == pairedPrimaryAction || action == Action.cancel) -> 196.dp
                            matchesRecipientActionWidth && (action == Action.accept || action == Action.decline) -> 196.dp
                            action == Action.resumeAdmin -> 196.dp
                            else -> null
                        }
                        CoverageDetailAction(
                            action = action,
                            isPrimary = action == primaryAction,
                            fillsDestructiveAction = action == Action.cancel &&
                                (usesAdminSelectionLayout || fillsOwnerCancellation),
                            matchedActionWidth = matchedActionWidth,
                            fullWidth = fillsOwnerCancellation,
                            enabled = detailActionsEnabled,
                        ) { model.present(action, selected) }
                    }
                }
            }
        }
    }
    if (model.isRehearsal || state.session == expectedSession && expectedSession != null) {
        model.draft?.let { CoverageCommandDialog(it, model) }
        if (state.session != null) model.administrationDraft?.let { CoverageAdministrationDialog(it, model) }
        val readFailureTitle = when {
            showsOverview && state.overviewNotificationOpenFailed -> R.string.coverage_notification_open_failure_title
            selected != null && state.detailRefresh == CoverageDetailRefresh.Failure -> R.string.coverage_detail_refresh_failure_title
            else -> null
        }
        if (!state.isBusy && readFailureTitle != null) {
            val dismiss = if (showsOverview) {
                model.coverage::dismissOverviewNotificationFailure
            } else {
                model.coverage::dismissDetailRefreshFailure
            }
            ReguertaDialog(
                type = ReguertaDialogType.ERROR,
                title = stringResource(readFailureTitle),
                message = stringResource(R.string.coverage_read_failure_message),
                primaryAction = ReguertaDialogAction(stringResource(R.string.common_action_close), dismiss),
                dismissible = true,
                onDismissRequest = dismiss,
            )
        }
    }
}

@Composable
private fun CoverageOverviewLoadingCard(cardColors: CardColors) {
    val spacing = ReguertaThemeTokens.spacing
    Card(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(ReguertaThemeTokens.radius.md),
        colors = cardColors,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp).clearAndSetSemantics {},
                strokeWidth = 2.dp,
            )
            Text(
                text = stringResource(R.string.coverage_loading),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CoverageEmptyMessage(message: String, cardColors: CardColors, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ReguertaThemeTokens.radius.md),
        colors = cardColors,
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(ReguertaThemeTokens.spacing.lg),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun CoverageOverviewLoadFailure(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag("coverage.failure"),
        verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xxl),
    ) {
        Text(
            text = stringResource(R.string.coverage_overview_load_failed),
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.titleMedium,
        )
        CoverageRetryButton(
            modifier = Modifier.align(Alignment.CenterHorizontally).testTag("coverage.retryOverview"),
            onRetry = onRetry,
        )
    }
}

@Composable
private fun CoverageRetryButton(
    modifier: Modifier,
    label: String = stringResource(R.string.coverage_retry),
    fillHalfScreenWidth: Boolean = true,
    onRetry: () -> Unit,
) {
    val buttonModifier = if (fillHalfScreenWidth) {
        modifier.width(LocalConfiguration.current.screenWidthDp.dp / 2)
    } else modifier
    CoverageActionButton(
        label = label,
        onClick = onRetry,
        modifier = buttonModifier,
        fullWidth = fillHalfScreenWidth,
    )
}

@Composable
private fun CoverageUnconfirmedSubmission(isAdministration: Boolean, onRetry: () -> Unit) {
    ReguertaFeedbackCard(
        title = stringResource(R.string.coverage_uncertain_title),
        message = stringResource(R.string.coverage_uncertain),
    ) {
        CoverageRetryButton(
            modifier = Modifier.align(Alignment.CenterHorizontally).testTag("coverage.retry"),
            fillHalfScreenWidth = isAdministration,
            onRetry = onRetry,
        )
    }
}

@Composable
internal fun CoverageRefreshButton(model: CoverageRouteViewModel, enabled: Boolean) {
    val scope = rememberCoroutineScope()
    IconButton(
        onClick = { scope.launch { model.refreshFromToolbar() } },
        enabled = enabled,
        modifier = Modifier.testTag("coverage.refresh"),
    ) {
        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.coverage_refresh))
    }
}

@Composable
internal fun CoverageActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ReguertaButtonVariant = ReguertaButtonVariant.PRIMARY,
    enabled: Boolean = true,
    fullWidth: Boolean = true,
    disabledContainerColor: Color? = null,
) {
    ReguertaButton(
        label = label,
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        variant = variant,
        textStyle = MaterialTheme.typography.titleMedium,
        horizontalPadding = ReguertaThemeTokens.spacing.lg,
        verticalPadding = ReguertaThemeTokens.spacing.sm,
        enabled = enabled,
        fullWidth = fullWidth,
        disabledContainerColor = disabledContainerColor,
    )
}

@Composable
private fun CoverageSectionHeading(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun CoverageCaseHeading(
    item: ShiftCoverageSnapshot.Case,
    isDetail: Boolean,
    nowMillis: Long,
    emphasizeStatus: Boolean = false,
) {
    val title = stringResource(coverageKindLabel(item.type))
    val statusModifier = if (isDetail) Modifier.testTag("coverage.status") else Modifier
    val isOfferExpired = item.status == ShiftCoverageSnapshot.Status.offered &&
        item.offer?.let { it.expiresAtMillis <= nowMillis } == true
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (isDetail) CoverageSectionHeading(title) else Text(title, style = MaterialTheme.typography.titleMedium)
        Text(coverageShiftDate(item.scheduledAtMillis), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(if (isOfferExpired) R.string.coverage_offer_expired else coverageStatusLabel(item.status)),
            modifier = statusModifier,
            style = if (emphasizeStatus) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CoverageDetailAction(
    action: Action,
    isPrimary: Boolean,
    fillsDestructiveAction: Boolean,
    matchedActionWidth: Dp?,
    fullWidth: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(coverageActionLabel(action))
    val modifier = Modifier.testTag("coverage.action.${action.name}")
    val variant = when {
        fillsDestructiveAction -> ReguertaButtonVariant.DESTRUCTIVE
        isPrimary -> ReguertaButtonVariant.PRIMARY
        else -> ReguertaButtonVariant.SECONDARY
    }
    if (fillsDestructiveAction || matchedActionWidth != null) {
        val centeredModifier = matchedActionWidth?.let {
            modifier.widthIn(max = it * LocalDensity.current.fontScale.coerceAtLeast(1f))
        } ?: modifier
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CoverageActionButton(
                label = label,
                onClick = onClick,
                modifier = centeredModifier,
                variant = variant,
                fullWidth = fullWidth || matchedActionWidth != null,
                enabled = enabled,
            )
        }
    } else if (action.isDestructiveCoverageAction()) {
        TextButton(onClick = onClick, modifier = modifier, enabled = enabled, colors = ButtonDefaults.textButtonColors(
            contentColor = MaterialTheme.colorScheme.error,
        )) { Text(label, style = MaterialTheme.typography.titleMedium) }
    } else {
        CoverageActionButton(
            label = label,
            onClick = onClick,
            variant = variant,
            modifier = modifier,
            enabled = enabled,
        )
    }
}

@Composable
private fun CoverageLogin(model: CoverageRehearsalViewModel) {
    Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(model.email, { model.email = it }, modifier = Modifier.fillMaxWidth().testTag("coverage.email"),
            label = { Text(stringResource(R.string.coverage_email)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        OutlinedTextField(model.password, { model.password = it }, modifier = Modifier.fillMaxWidth().testTag("coverage.password"),
            label = { Text(stringResource(R.string.coverage_password)) }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        CoverageActionButton(
            label = stringResource(R.string.coverage_sign_in),
            onClick = model::signIn,
            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(0.5f).testTag("coverage.signIn"),
            enabled = model.canSignIn,
            fullWidth = false,
        )
        if (model.isSigningIn) Text(stringResource(R.string.coverage_loading))
        if (model.loginFailed) Text(stringResource(R.string.coverage_login_failed))
    }
}

@Composable
private fun CoverageDetail(
    item: ShiftCoverageSnapshot.Case,
    model: CoverageRouteViewModel,
    drawAvailable: Boolean,
    canReveal: Boolean,
    isAdmin: Boolean,
    usesAdminSelectionLayout: Boolean,
    showsRecipientOffer: Boolean,
    nowMillis: Long,
    modifier: Modifier = Modifier,
) {
    val isAccepted = item.status == ShiftCoverageSnapshot.Status.accepted
    val hasCompletionOutcome = item.status == ShiftCoverageSnapshot.Status.completed ||
        item.status == ShiftCoverageSnapshot.Status.failed
    val usesAssignmentLayout = isAccepted || hasCompletionOutcome
    val isCancelled = item.status == ShiftCoverageSnapshot.Status.cancelled
    val usesOutcomeLayout = usesAssignmentLayout || isCancelled
    val usesSelectionLayout = usesAdminSelectionLayout || showsRecipientOffer || usesOutcomeLayout
    val showsAdministrativeOffer = usesSelectionLayout &&
        item.status == ShiftCoverageSnapshot.Status.offered &&
        item.selectionPhase == ShiftCoverageSnapshot.Phase.adminRequired
    val outcomeAfterVolunteering = hasCompletionOutcome && when (item.selectionPhase) {
        ShiftCoverageSnapshot.Phase.draw, ShiftCoverageSnapshot.Phase.adminRequired -> true
        // The legacy volunteer queue only made offers after registration closed.
        ShiftCoverageSnapshot.Phase.volunteers -> item.phaseClosesAtMillis == null
        else -> false
    }
    val closedVolunteeringAt = when {
        showsAdministrativeOffer -> item.volunteerClosesAtMillis
        isAccepted || outcomeAfterVolunteering || isCancelled ->
            item.volunteerClosesAtMillis?.takeIf { it <= item.updatedAtMillis }
        else -> null
    }
    val administration = item.administration.takeUnless { showsRecipientOffer || (usesOutcomeLayout && !isAdmin) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CoverageCaseHeading(item, isDetail = true, nowMillis = nowMillis, emphasizeStatus = usesSelectionLayout)
        if (usesSelectionLayout) {
            CoverageSelectionDetails(item, model, usesAssignmentLayout, nowMillis)
            if (!item.writable) Text(stringResource(R.string.coverage_read_only))
        } else {
            Text(stringResource(R.string.coverage_absent, model.coverage.memberName(item.absentUserId)))
            item.acceptedUserId?.let { Text(stringResource(R.string.coverage_replacement, model.coverage.memberName(it))) }
            coverageDetailPhaseLabel(item)?.let { Text(stringResource(it)) }
            if (!item.writable) Text(stringResource(R.string.coverage_read_only))
            item.offer?.takeIf { item.status == ShiftCoverageSnapshot.Status.offered }?.let {
                Text(stringResource(R.string.coverage_offered_to, model.coverage.memberName(it.userId)))
                Text(stringResource(R.string.coverage_offer_deadline_format, coverageDate(it.expiresAtMillis)))
            }
        }
        if (!usesOutcomeLayout && !showsAdministrativeOffer &&
            (!usesSelectionLayout || item.status != ShiftCoverageSnapshot.Status.open)
        ) {
            CoverageDetailDeadline(item, nowMillis)
        }
        administration?.let {
            val label = stringResource(if (isCancelled || item.status == ShiftCoverageSnapshot.Status.failed) {
                R.string.coverage_absence_reason
            } else {
                R.string.coverage_reason
            })
            if (usesAdminSelectionLayout || usesOutcomeLayout) {
                CoverageDetailField(label = label, value = it.reason)
            } else {
                Text("$label: ${it.reason}")
            }
        }
        closedVolunteeringAt?.let { deadline ->
            CoverageDetailField(
                label = stringResource(R.string.coverage_volunteering_closed),
                value = coverageDate(deadline),
            )
        }
        val drawFailure = administration?.drawFailure
        if (item.status == ShiftCoverageSnapshot.Status.open && drawFailure != null) {
            val cause = drawFailureLabel(drawFailure.code)
            cause?.let { Text(stringResource(it)) }
            when (item.selectionPhase) {
                ShiftCoverageSnapshot.Phase.drawRequired -> if (canReveal) Text(stringResource(R.string.coverage_draw_retry))
                ShiftCoverageSnapshot.Phase.adminRequired -> if (cause != R.string.coverage_draw_commit_too_late &&
                    cause != R.string.coverage_draw_window_too_short) {
                    Text(stringResource(R.string.coverage_draw_admin_resolution))
                }
                else -> Unit
            }
        }
        if (item.selectionPhase == ShiftCoverageSnapshot.Phase.drawRequired && !drawAvailable) {
            Text(stringResource(R.string.coverage_draw_unavailable))
        }
    }
}

@Composable
private fun CoverageSelectionDetails(
    item: ShiftCoverageSnapshot.Case,
    model: CoverageRouteViewModel,
    usesAssignmentLayout: Boolean,
    nowMillis: Long,
) {
    val spacing = ReguertaThemeTokens.spacing
    if (usesAssignmentLayout) {
        item.acceptedUserId?.let { memberId ->
            val label = if (item.status == ShiftCoverageSnapshot.Status.failed) {
                R.string.coverage_assigned_member_label
            } else {
                R.string.coverage_replacement_label
            }
            CoverageDetailPanel {
                CoverageDetailField(
                    label = stringResource(label),
                    value = model.coverage.memberName(memberId),
                    emphasizeValue = true,
                )
            }
        }
    }
    item.offer?.takeIf { item.status == ShiftCoverageSnapshot.Status.offered }?.let { offer ->
        CoverageDetailPanel {
            CoverageDetailField(
                label = stringResource(R.string.coverage_offered_to_label),
                value = model.coverage.memberName(offer.userId),
                emphasizeValue = true,
            )
            CoverageDetailField(
                label = stringResource(R.string.coverage_offer_deadline),
                value = coverageDate(offer.expiresAtMillis),
                emphasizeValue = true,
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        coverageDetailPhaseLabel(item)?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
        if (item.status == ShiftCoverageSnapshot.Status.open) {
            CoverageDetailDeadline(item, nowMillis, inPanel = true)
        }
        CoverageDetailField(
            label = stringResource(R.string.coverage_absent_label),
            value = model.coverage.memberName(item.absentUserId),
        )
        if (!usesAssignmentLayout && item.status != ShiftCoverageSnapshot.Status.cancelled) {
            item.acceptedUserId?.let { Text(stringResource(R.string.coverage_replacement, model.coverage.memberName(it))) }
        }
    }
}

@Composable
private fun CoverageDetailDeadline(item: ShiftCoverageSnapshot.Case, nowMillis: Long, inPanel: Boolean = false) {
    val deadline = coverageDetailDeadline(item, nowMillis) ?: return
    val label = stringResource(deadline.label)
    val date = coverageDate(deadline.millis)
    when {
        inPanel -> CoverageDetailPanel {
            CoverageDetailField(label = label, value = date, emphasizeValue = true)
        }
        deadline.label == R.string.coverage_volunteering_closed -> CoverageDetailField(label = label, value = date)
        else -> Text("$label: $date")
    }
}

@Composable
private fun CoverageDetailPanel(content: @Composable ColumnScope.() -> Unit) {
    val spacing = ReguertaThemeTokens.spacing
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ReguertaThemeTokens.radius.sm),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.sm), content = content)
    }
}

@Composable
private fun CoverageDetailField(label: String, value: String, emphasizeValue: Boolean = false) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasizeValue) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun CoverageAccounting(snapshot: ShiftCoverageSnapshot, cardColors: CardColors) {
    Column(verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.md)) {
        CoverageSectionHeading(stringResource(R.string.coverage_accounting))
        CoverageAccountingGroup(stringResource(R.string.coverage_credits_heading), cardColors) {
            if (snapshot.credits.isEmpty()) Text(stringResource(R.string.coverage_no_credits))
            snapshot.credits.forEach { credit ->
                CoverageAccountingRow(
                    type = stringResource(coverageKindLabel(credit.type)),
                    state = stringResource(coverageCreditStateLabel(credit.state)),
                )
            }
        }
        CoverageAccountingGroup(stringResource(R.string.coverage_reserves_heading), cardColors) {
            if (snapshot.reserves.isEmpty()) Text(stringResource(R.string.coverage_no_reserves))
            snapshot.reserves.forEach { reserve ->
                CoverageAccountingRow(
                    type = stringResource(coverageKindLabel(reserve.type)),
                    state = stringResource(
                        if (reserve.active) R.string.coverage_reserve_active else R.string.coverage_reserve_inactive,
                    ),
                )
            }
        }
    }
}

@Composable
private fun CoverageAccountingGroup(title: String, cardColors: CardColors, content: @Composable () -> Unit) {
    val spacing = ReguertaThemeTokens.spacing
    Card(modifier = Modifier.fillMaxWidth(), colors = cardColors) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun CoverageAccountingRow(type: String, state: String) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
    ) {
        Text(type, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        Text(state, style = MaterialTheme.typography.bodyMedium)
    }
}

internal fun coverageCreditStateLabel(state: ShiftCoverageSnapshot.CreditState): Int = when (state) {
    ShiftCoverageSnapshot.CreditState.pending -> R.string.coverage_credit_pending
    ShiftCoverageSnapshot.CreditState.consumed -> R.string.coverage_credit_consumed
    ShiftCoverageSnapshot.CreditState.cancelled -> R.string.coverage_credit_cancelled
}

internal fun coverageDate(millis: Long): String = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    .withLocale(Locale.getDefault()).withZone(ZoneId.of("Europe/Madrid")).format(Instant.ofEpochMilli(millis))

internal fun coverageFailureLabel(failure: ShiftCoverageFailure): Int = when (failure) {
    ShiftCoverageFailure.SessionChanged -> R.string.coverage_access_lost
    is ShiftCoverageFailure.Rejected -> when (failure.status) {
        401, 403 -> R.string.coverage_access_lost
        409 -> drawFailureLabel(failure.code) ?: R.string.coverage_conflict
        else -> R.string.coverage_conflict
    }
    ShiftCoverageFailure.LocalOnly -> R.string.coverage_local_note
    ShiftCoverageFailure.Disabled -> R.string.coverage_feature_disabled
    ShiftCoverageFailure.InvalidResponse, ShiftCoverageFailure.Unavailable -> R.string.coverage_unavailable
}

private fun drawFailureLabel(code: String): Int? = when (code) {
    "coverage_draw_provider_unavailable" -> R.string.coverage_draw_provider_unavailable
    "coverage_draw_provider_invalid" -> R.string.coverage_draw_provider_invalid
    "coverage_draw_commit_too_late" -> R.string.coverage_draw_commit_too_late
    "coverage_draw_window_too_short" -> R.string.coverage_draw_window_too_short
    else -> null
}

internal fun coverageShiftDate(millis: Long): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    .withLocale(Locale.getDefault()).withZone(ZoneId.of("Europe/Madrid")).format(Instant.ofEpochMilli(millis))
